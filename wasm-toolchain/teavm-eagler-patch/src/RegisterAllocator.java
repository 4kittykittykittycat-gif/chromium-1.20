/*
 *  Copyright 2014 Alexey Andreev.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.teavm.model.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.teavm.common.DisjointSet;
import java.util.BitSet;
import org.teavm.common.Graph;
import org.teavm.common.GraphBuilder;
import org.teavm.hppc.IntHashSet;
import org.teavm.model.BasicBlock;
import org.teavm.model.Incoming;
import org.teavm.model.Instruction;
import org.teavm.model.MethodReference;
import org.teavm.model.Phi;
import org.teavm.model.Program;
import org.teavm.model.ProgramReader;
import org.teavm.model.TextLocation;
import org.teavm.model.Variable;
import org.teavm.model.instructions.AssignInstruction;
import org.teavm.model.instructions.JumpInstruction;

public class RegisterAllocator {
    private VariableCategoryProvider variableCategoryProvider;

    public RegisterAllocator(VariableCategoryProvider variableCategoryProvider) {
        this.variableCategoryProvider = variableCategoryProvider;
    }

    public void allocateRegisters(MethodReference method, Program program, boolean debuggerFriendly) {
        var categories = variableCategoryProvider.getCategories(program, method);
        var categoryList = new ArrayList<>(Arrays.asList(categories));
        insertPhiArgumentsCopies(program, categoryList);
        categories = categoryList.toArray();
        LivenessAnalyzer liveness = new LivenessAnalyzer();
        liveness.analyze(program, method.getDescriptor());
        // EAGLER memory patch: the interference graph is kept as int sets (about 10 bytes per edge)
        // instead of MutableGraphNode/MutableGraphEdge objects in LinkedHashMaps (about 130 bytes per
        // edge). Mega-methods (BlockStateData.bootstrap3_2: 19,000 variables) made the object graph the
        // biggest single allocation of the whole link. Same graph, same merges, same colouring.
        CompactInterference interferenceGraph = CompactInterference.build(program, method.parameterCount(),
                liveness);
        liveness = null;
        DisjointSet congruenceClasses = buildPhiCongruenceClasses(program);
        joinClassNodes(interferenceGraph, congruenceClasses);
        removeRedundantCopies(program, interferenceGraph, congruenceClasses, categories);
        int[] classArray = congruenceClasses.pack(program.variableCount());
        renameVariables(program, classArray);
        int[] colors = new int[program.variableCount()];
        Arrays.fill(colors, -1);
        for (int i = 0; i <= method.parameterCount(); ++i) {
            colors[i] = i;
        }
        renameInterferenceGraph(interferenceGraph, congruenceClasses, classArray);
        GraphColorer colorer = new GraphColorer();

        int maxClass = 0;
        for (int cls : classArray) {
            maxClass = Math.max(maxClass, cls + 1);
        }
        String[] names = getVariableNames(program, debuggerFriendly);
        var newCategories = new Object[categories.length];
        for (int i = 0; i < categories.length; ++i) {
            var cls = classArray[i];
            newCategories[cls] = categories[i];
        }
        categories = newCategories;
        colorer.colorize(interferenceGraph.toGraph(), colors, categories, names);
        interferenceGraph = null;

        int maxColor = 0;
        for (int i = 0; i < colors.length; ++i) {
            program.variableAt(i).setRegister(colors[i]);
            maxColor = Math.max(maxColor, colors[i] + 1);
        }

        String[] namesByRegister = new String[maxColor];
        for (int i = 0; i < program.variableCount(); ++i) {
            Variable var = program.variableAt(i);
            if (var.getDebugName() != null && var.getRegister() >= 0) {
                namesByRegister[var.getRegister()] = names[i];
            }
        }
        for (int i = 0; i < program.variableCount(); ++i) {
            Variable var = program.variableAt(i);
            if (var.getRegister() >= 0) {
                var.setDebugName(namesByRegister[var.getRegister()]);
            }
        }

        for (int i = 0; i < program.basicBlockCount(); ++i) {
            program.basicBlockAt(i).getPhis().clear();
        }
    }

    private String[] getVariableNames(ProgramReader program, boolean debuggerFriendly) {
        String[] names = new String[program.variableCount()];
        for (int i = 0; i < names.length; ++i) {
            names[i] = program.variableAt(i).getDebugName();
            if (debuggerFriendly && names[i] == null) {
                names[i] = "";
            }
        }
        return names;
    }

    private static void joinClassNodes(CompactInterference graph, DisjointSet classes) {
        int sz = graph.size();
        for (int i = 0; i < sz; ++i) {
            int cls = classes.find(i);
            while (cls >= graph.size()) {
                graph.addNode();
            }
            if (cls != i) {
                graph.merge(graph.node(i), graph.node(cls));
                graph.setNode(i, graph.node(cls));
            }
        }
    }

    private void insertPhiArgumentsCopies(Program program, List<Object> categories) {
        List<List<Incoming>> catchIncomingsByVariable = new ArrayList<>(
                Collections.nCopies(program.variableCount(), null));

        int sz = program.basicBlockCount();
        for (int i = 0; i < sz; ++i) {
            BasicBlock block = program.basicBlockAt(i);
            Map<BasicBlock, BasicBlock> blockMap = new HashMap<>();
            List<Incoming> incomingsToRepeat = new ArrayList<>();
            for (Phi phi : block.getPhis()) {
                for (Incoming incoming : phi.getIncomings()) {
                    boolean fromTry = incoming.getSource().getTryCatchBlocks().stream()
                            .anyMatch(tryCatch -> tryCatch.getHandler() == incoming.getPhi().getBasicBlock());
                    if (fromTry) {
                        int valueIndex = incoming.getValue().getIndex();
                        List<Incoming> catchIncomings = catchIncomingsByVariable.get(valueIndex);
                        if (catchIncomings == null) {
                            catchIncomings = new ArrayList<>(1);
                            catchIncomingsByVariable.set(valueIndex, catchIncomings);
                        }
                        catchIncomings.add(incoming);
                    } else {
                        insertCopy(incoming, blockMap, categories);
                        incomingsToRepeat.add(incoming);
                    }
                }
            }

            for (Incoming incoming : incomingsToRepeat) {
                insertCopy(incoming, blockMap, categories);
            }
        }

        DefinitionExtractor definitionExtractor = new DefinitionExtractor();
        List<Instruction> nextInstructions = new ArrayList<>();
        for (BasicBlock block : program.getBasicBlocks()) {
            for (Phi phi : block.getPhis()) {
                addExceptionHandlingCopies(catchIncomingsByVariable, phi.getReceiver(), block,
                        program, block.getFirstInstruction().getLocation(), nextInstructions, categories);
            }

            if (!nextInstructions.isEmpty()) {
                block.addFirstAll(nextInstructions);
                nextInstructions.clear();
            }

            for (Instruction instruction : block) {
                instruction.acceptVisitor(definitionExtractor);
                Variable[] definedVariables = definitionExtractor.getDefinedVariables();
                for (Variable definedVariable : definedVariables) {
                    addExceptionHandlingCopies(catchIncomingsByVariable, definedVariable, block,
                            program, instruction.getLocation(), nextInstructions, categories);
                }

                if (!nextInstructions.isEmpty()) {
                    instruction.insertNextAll(nextInstructions);
                    nextInstructions.clear();
                }
            }
        }

        for (List<Incoming> remainingIncomings : catchIncomingsByVariable) {
            if (remainingIncomings == null) {
                continue;
            }
            for (Incoming incoming : remainingIncomings) {
                BasicBlock block = incoming.getSource();

                Variable copy = program.createVariable();
                categories.add(categories.get(incoming.getPhi().getReceiver().getIndex()));
                copy.setLabel(incoming.getPhi().getReceiver().getLabel());
                copy.setDebugName(incoming.getPhi().getReceiver().getDebugName());

                AssignInstruction copyInstruction = new AssignInstruction();
                copyInstruction.setReceiver(copy);
                copyInstruction.setAssignee(incoming.getValue());
                copyInstruction.setLocation(block.getFirstInstruction().getLocation());
                incoming.setValue(copy);

                block.addFirst(copyInstruction);
            }
        }
    }

    private void addExceptionHandlingCopies(List<List<Incoming>> catchIncomingsByVariable, Variable definedVariable,
            BasicBlock block, Program program, TextLocation location, List<Instruction> nextInstructions,
            List<Object> categories) {
        if (definedVariable.getIndex() >= catchIncomingsByVariable.size()) {
            return;
        }
        List<Incoming> catchIncomings = catchIncomingsByVariable.get(definedVariable.getIndex());
        if (catchIncomings == null) {
            return;
        }

        for (Iterator<Incoming> iter = catchIncomings.iterator(); iter.hasNext();) {
            Incoming incoming = iter.next();
            if (incoming.getSource() == block) {
                Variable copy = program.createVariable();
                copy.setLabel(incoming.getPhi().getReceiver().getLabel());
                copy.setDebugName(incoming.getPhi().getReceiver().getDebugName());
                categories.add(categories.get(incoming.getPhi().getReceiver().getIndex()));

                AssignInstruction copyInstruction = new AssignInstruction();
                copyInstruction.setReceiver(copy);
                copyInstruction.setAssignee(incoming.getValue());
                copyInstruction.setLocation(location);

                incoming.setValue(copy);
                nextInstructions.add(copyInstruction);

                iter.remove();
            }
        }
    }

    private void insertCopy(Incoming incoming, Map<BasicBlock, BasicBlock> blockMap, List<Object> categories) {
        Phi phi = incoming.getPhi();
        Program program = phi.getBasicBlock().getProgram();
        AssignInstruction copyInstruction = new AssignInstruction();
        Variable firstCopy = program.createVariable();
        categories.add(categories.get(phi.getReceiver().getIndex()));
        firstCopy.setLabel(phi.getReceiver().getLabel());
        firstCopy.setDebugName(phi.getReceiver().getDebugName());
        copyInstruction.setReceiver(firstCopy);
        copyInstruction.setAssignee(incoming.getValue());
        BasicBlock source = blockMap.get(incoming.getSource());
        if (source == null) {
            source = incoming.getSource();
        } else {
            incoming.setSource(source);
        }
        if (!(incoming.getSource().getLastInstruction() instanceof JumpInstruction)) {
            BasicBlock copyBlock = program.createBasicBlock();
            JumpInstruction jumpInstruction = new JumpInstruction();
            jumpInstruction.setLocation(incoming.getSource().getLastInstruction().getLocation());
            jumpInstruction.setTarget(phi.getBasicBlock());
            copyBlock.add(jumpInstruction);
            incoming.getSource().getLastInstruction().acceptVisitor(new BasicBlockMapper((int block) ->
                    block == phi.getBasicBlock().getIndex() ? copyBlock.getIndex() : block));
            blockMap.put(source, copyBlock);
            incoming.setSource(copyBlock);
            source = copyBlock;
        }
        source.getLastInstruction().insertPrevious(copyInstruction);
        incoming.setValue(copyInstruction.getReceiver());
    }

    private void removeRedundantCopies(Program program, CompactInterference interferenceGraph,
            DisjointSet congruenceClasses, Object[] categories) {
        for (int i = 0; i < program.basicBlockCount(); ++i) {
            BasicBlock block = program.basicBlockAt(i);
            Instruction nextInsn;
            for (Instruction insn = block.getFirstInstruction(); insn != null; insn = nextInsn) {
                nextInsn = insn.getNext();
                if (!(insn instanceof AssignInstruction)) {
                    continue;
                }
                AssignInstruction assignment = (AssignInstruction) insn;
                boolean interfere = false;
                int copyClass = congruenceClasses.find(assignment.getReceiver().getIndex());
                int origClass = congruenceClasses.find(assignment.getAssignee().getIndex());
                int origNode = interferenceGraph.node(origClass);
                IntHashSet neighbours = interferenceGraph.adjacent(origNode);
                if (neighbours != null) {
                    int[] keys = neighbours.keys;
                    for (int k = 0; k < keys.length; ++k) {
                        int other = keys[k];
                        if (other == 0 && !neighbours.contains(0)) {
                            continue;
                        }
                        if (other == origNode) {
                            continue;
                        }
                        int neighbour = congruenceClasses.find(interferenceGraph.tag(other));
                        if (neighbour == copyClass || neighbour == origClass) {
                            interfere = true;
                            break;
                        }
                    }
                }
                if (!interfere && Objects.equals(categories[assignment.getReceiver().getIndex()],
                        categories[assignment.getAssignee().getIndex()])) {
                    int newClass = congruenceClasses.union(copyClass, origClass);
                    insn.delete();
                    if (newClass == interferenceGraph.size()) {
                        interferenceGraph.addNode();
                    }
                    interferenceGraph.merge(interferenceGraph.node(origClass), interferenceGraph.node(newClass));
                    interferenceGraph.merge(interferenceGraph.node(copyClass), interferenceGraph.node(newClass));
                    interferenceGraph.setNode(copyClass, interferenceGraph.node(newClass));
                    interferenceGraph.setNode(origClass, interferenceGraph.node(newClass));
                }
            }
        }
    }

    private void renameVariables(Program program, int[] varMap) {
        InstructionVariableMapper mapper = new InstructionVariableMapper(var ->
                program.variableAt(varMap[var.getIndex()]));
        for (int i = 0; i < program.basicBlockCount(); ++i) {
            BasicBlock block = program.basicBlockAt(i);
            mapper.apply(block);
        }
        String[] originalNames = getVariableNames(program, false);
        for (int i = 0; i < program.variableCount(); ++i) {
            program.variableAt(i).setDebugName(null);
        }
        for (int i = 0; i < program.variableCount(); ++i) {
            Variable var = program.variableAt(varMap[i]);
            if (originalNames[i] != null) {
                var.setDebugName(originalNames[i]);
            }
        }
    }

    private void renameInterferenceGraph(CompactInterference graph, DisjointSet classes, final int[] varMap) {
        int[] newNodes = new int[0];
        int newSize = 0;
        for (int i = 0; i < graph.size(); ++i) {
            int mapped = varMap[i];
            if (mapped >= newNodes.length) {
                int old = newNodes.length;
                newNodes = Arrays.copyOf(newNodes, Math.max(mapped + 1, old * 2));
                Arrays.fill(newNodes, old, newNodes.length, -1);
            }
            newSize = Math.max(newSize, mapped + 1);
            if (newNodes[mapped] < 0) {
                int cls = classes.find(i);
                newNodes[mapped] = graph.node(cls);
                graph.setTag(graph.node(cls), mapped);
            }
        }
        graph.replaceNodes(Arrays.copyOf(newNodes, newSize));
    }

    private DisjointSet buildPhiCongruenceClasses(Program program) {
        DisjointSet classes = new DisjointSet();
        for (int i = 0; i < program.variableCount(); ++i) {
            classes.create();
        }
        for (int i = 0; i < program.basicBlockCount(); ++i) {
            BasicBlock block = program.basicBlockAt(i);
            for (Phi phi : block.getPhis()) {
                for (Incoming incoming : phi.getIncomings()) {
                    classes.union(phi.getReceiver().getIndex(), incoming.getValue().getIndex());
                }
            }
        }
        return classes;
    }

    /**
     * EAGLER memory patch: an undirected interference graph over integer node ids, with self-loops.
     * "index -> node" (node()) mirrors the List<MutableGraphNode> of stock TeaVM, including several
     * indices sharing one node after merges; tag() mirrors MutableGraphNode.getTag(). Merging node a into
     * node n gives n every neighbour of a (a itself becoming n), exactly what the stock
     * MutableGraphEdge.setFirst/setSecond juggling ends up with.
     */
    static final class CompactInterference {
        private IntHashSet[] adjacency;
        private int[] tags;
        private int nodeCount;
        private int[] indexToNode;
        private int indexCount;

        CompactInterference(int n) {
            adjacency = new IntHashSet[Math.max(n, 1)];
            tags = new int[Math.max(n, 1)];
            indexToNode = new int[Math.max(n, 1)];
            for (int i = 0; i < n; ++i) {
                tags[i] = i;
                indexToNode[i] = i;
            }
            nodeCount = n;
            indexCount = n;
        }

        static CompactInterference build(Program program, int paramCount, LivenessAnalyzer liveness) {
            CompactInterference graph = new CompactInterference(program.variableCount());
            UsageExtractor useExtractor = new UsageExtractor();
            DefinitionExtractor defExtractor = new DefinitionExtractor();
            for (int i = 0; i < program.basicBlockCount(); ++i) {
                BasicBlock block = program.basicBlockAt(i);
                BitSet live = liveness.liveOut(i);
                for (Instruction insn = block.getLastInstruction(); insn != null; insn = insn.getPrevious()) {
                    insn.acceptVisitor(useExtractor);
                    insn.acceptVisitor(defExtractor);
                    for (Variable var : defExtractor.getDefinedVariables()) {
                        graph.connectAll(var.getIndex(), live);
                    }
                    for (Variable var : defExtractor.getDefinedVariables()) {
                        live.clear(var.getIndex());
                    }
                    for (Variable var : useExtractor.getUsedVariables()) {
                        live.set(var.getIndex());
                    }
                }
                if (block.getExceptionVariable() != null) {
                    graph.connectAll(block.getExceptionVariable().getIndex(), live);
                    live.clear(block.getExceptionVariable().getIndex());
                }
                if (block.getIndex() == 0) {
                    for (int j = 0; j <= paramCount; ++j) {
                        graph.connectAll(j, live);
                    }
                }
                for (Phi phi : block.getPhis()) {
                    graph.connectAll(phi.getReceiver().getIndex(), live);
                }
            }
            return graph;
        }

        int size() {
            return indexCount;
        }

        int node(int index) {
            return indexToNode[index];
        }

        void setNode(int index, int node) {
            indexToNode[index] = node;
        }

        int tag(int node) {
            return tags[node];
        }

        void setTag(int node, int tag) {
            tags[node] = tag;
        }

        IntHashSet adjacent(int node) {
            return adjacency[node];
        }

        /** A new node at the next index (stock: graph.add(new MutableGraphNode(graph.size()))). */
        void addNode() {
            int node = nodeCount++;
            if (node >= adjacency.length) {
                int cap = Math.max(node + 1, adjacency.length * 2);
                adjacency = Arrays.copyOf(adjacency, cap);
                tags = Arrays.copyOf(tags, cap);
            }
            tags[node] = indexCount;
            if (indexCount >= indexToNode.length) {
                indexToNode = Arrays.copyOf(indexToNode, Math.max(indexCount + 1, indexToNode.length * 2));
            }
            indexToNode[indexCount++] = node;
        }

        private IntHashSet set(int node) {
            IntHashSet s = adjacency[node];
            if (s == null) {
                s = new IntHashSet(4);
                adjacency[node] = s;
            }
            return s;
        }

        private void connectAll(int from, BitSet to) {
            int fromNode = indexToNode[from];
            for (int i = to.nextSetBit(0); i >= 0; i = to.nextSetBit(i + 1)) {
                int other = indexToNode[i];
                set(fromNode).add(other);
                set(other).add(fromNode);
            }
        }

        void merge(int a, int n) {
            if (a == n) {
                return;
            }
            IntHashSet fromA = adjacency[a];
            adjacency[a] = null;
            if (fromA == null) {
                return;
            }
            int[] keys = fromA.toArray();
            for (int x : keys) {
                if (x == a) {
                    set(n).add(n);
                    continue;
                }
                IntHashSet xs = adjacency[x];
                if (xs != null) {
                    xs.remove(a);
                }
                set(x).add(n);
                set(n).add(x);
            }
        }

        void replaceNodes(int[] newIndexToNode) {
            indexToNode = newIndexToNode;
            indexCount = newIndexToNode.length;
        }

        Graph toGraph() {
            for (int i = 0; i < indexCount; ++i) {
                tags[indexToNode[i]] = i;
            }
            GraphBuilder builder = new GraphBuilder(indexCount);
            for (int i = 0; i < indexCount; ++i) {
                IntHashSet s = adjacency[indexToNode[i]];
                if (s == null) {
                    continue;
                }
                for (int x : s.toArray()) {
                    builder.addEdge(i, tags[x]);
                }
            }
            adjacency = null;
            return builder.build();
        }
    }
}

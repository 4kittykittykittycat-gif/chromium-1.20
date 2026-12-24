/*
 *  Replaces org.teavm.model.optimization.ClassInitElimination of TeaVM 0.13.1 (Apache License 2.0).
 */
package org.teavm.model.optimization;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import org.teavm.common.DominatorTree;
import org.teavm.common.Graph;
import org.teavm.common.GraphUtils;
import org.teavm.model.ElementModifier;
import org.teavm.model.Instruction;
import org.teavm.model.Program;
import org.teavm.model.instructions.InitClassInstruction;
import org.teavm.model.instructions.InvokeInstruction;
import org.teavm.model.util.ProgramUtils;

/** Leaves out "make sure class X is initialized" where that has surely happened before. */
public class ClassInitElimination implements MethodOptimization {
    @Override
    public boolean optimize(MethodOptimizationContext context, Program program) {
        Graph graph = ProgramUtils.buildControlFlowGraph(program);
        DominatorTree dom = GraphUtils.buildDominatorTree(graph);
        Graph domGraph = GraphUtils.buildDominatorGraph(dom, program.basicBlockCount());
        Deque<Step> stack = new ArrayDeque<>();
        stack.push(new Step(0));
        while (!stack.isEmpty()) {
            Step step = stack.pop();
            Instruction next;
            for (Instruction insn = program.basicBlockAt(step.node).getFirstInstruction(); insn != null; insn = next) {
                next = insn.getNext();
                if (insn instanceof InitClassInstruction) {
                    if (!step.initialized.add(((InitClassInstruction) insn).getClassName())) {
                        insn.delete();
                    }
                } else if (insn instanceof InvokeInstruction) {
                    // Eaglercraft Online: calling a method of a class means the class is initialized. Of an interface it doesn't:
                    // only the object's class is, and an interface's constants stay empty until one of them is used.
                    String name = ((InvokeInstruction) insn).getMethod().getClassName();
                    if (!isInterface(context, name)) {
                        step.initialized.add(name);
                    }
                }
            }
            for (int node : domGraph.outgoingEdges(step.node)) {
                Step child = new Step(node);
                child.initialized.addAll(step.initialized);
                stack.push(child);
            }
        }
        return false;
    }

    private static boolean isInterface(MethodOptimizationContext context, String name) {
        var cls = context.getClassSource().get(name);
        return cls == null || cls.hasModifier(ElementModifier.INTERFACE);
    }

    private static class Step {
        final int node;
        final Set<String> initialized = new HashSet<>();

        Step(int node) {
            this.node = node;
        }
    }
}

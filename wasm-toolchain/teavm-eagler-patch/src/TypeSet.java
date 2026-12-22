/*
 *  Copyright 2018 Alexey Andreev.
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
package org.teavm.dependency;

import org.teavm.hppc.ObjectArrayList;
import org.teavm.hppc.cursors.ObjectCursor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

class TypeSet {
    private static final int SMALL_TYPES_THRESHOLD = 3;
    // EAGLER memory patch: stock TeaVM switched a set with 4+ types to a BitSet sized for TWICE the number of types
    // in the whole program (~15 KB each; 280,000 of them were 4.4 GB of the client link's peak). Sets of 4..15 types
    // are now a sorted int array (iterated in the same ascending order as the BitSet), and bigger sets use a BitSet
    // that only grows as far as its highest type. Same types, same order, same results.
    private static final int MEDIUM_TYPES_THRESHOLD = 15;
    private int[] mediumTypes;
    static final DependencyType[] EMPTY_TYPES = new DependencyType[0];
    private DependencyAnalyzer dependencyAnalyzer;
    DependencyNode origin;
    private int[] smallTypes;
    private Bits types;
    private int typesCount;

    private Object domain;
    ObjectArrayList<Transition> transitions;
    ArrayList<ConsumerWithNode> consumers;

    TypeSet(DependencyAnalyzer dependencyAnalyzer, DependencyNode origin) {
        this.dependencyAnalyzer = dependencyAnalyzer;
        this.origin = origin;
        domain = origin;
    }

    void addType(DependencyType type) {
        if (types == null && mediumTypes == null) {
            if (smallTypes == null) {
                smallTypes = new int[] { type.index };
                return;
            }
        }
        if (smallTypes != null) {
            if (smallTypes.length == SMALL_TYPES_THRESHOLD) {
                int[] sorted = Arrays.copyOf(smallTypes, smallTypes.length);
                Arrays.sort(sorted);
                mediumTypes = sorted;
                typesCount = sorted.length;
                smallTypes = null;
            } else {
                smallTypes = Arrays.copyOf(smallTypes, smallTypes.length + 1);
                smallTypes[smallTypes.length - 1] = type.index;
                return;
            }
        }
        if (mediumTypes != null) {
            if (mediumTypes.length < MEDIUM_TYPES_THRESHOLD) {
                // like BitSet.set: adding a type that is already there changes nothing but the count
                int at = Arrays.binarySearch(mediumTypes, type.index);
                if (at < 0) {
                    int ins = -at - 1;
                    int[] next = new int[mediumTypes.length + 1];
                    System.arraycopy(mediumTypes, 0, next, 0, ins);
                    next[ins] = type.index;
                    System.arraycopy(mediumTypes, ins, next, ins + 1, mediumTypes.length - ins);
                    mediumTypes = next;
                }
                typesCount++;
                return;
            }
            types = new Bits();
            for (int existingType : mediumTypes) {
                types.set(existingType);
            }
            mediumTypes = null;
        }
        types.set(type.index);
        typesCount++;
    }

    DependencyType[] getTypes() {
        if (this.mediumTypes != null) {
            DependencyType[] types = new DependencyType[mediumTypes.length];
            for (int i = 0; i < types.length; ++i) {
                types[i] = dependencyAnalyzer.types.get(mediumTypes[i]);
            }
            return types;
        }
        if (this.types != null) {
            DependencyType[] types = new DependencyType[this.types.cardinality()];
            int j = 0;
            for (int index = this.types.nextSetBit(0); index >= 0; index = this.types.nextSetBit(index + 1)) {
                DependencyType type = dependencyAnalyzer.types.get(index);
                types[j++] = type;
            }
            return types;
        } else if (this.smallTypes != null) {
            DependencyType[] types = new DependencyType[smallTypes.length];
            for (int i = 0; i < types.length; ++i) {
                DependencyType type = dependencyAnalyzer.types.get(smallTypes[i]);
                types[i] = type;
            }
            return types;
        } else {
            return EMPTY_TYPES;
        }
    }

    boolean hasMoreTypesThan(int limit, Predicate<DependencyType> filter) {
        if (this.mediumTypes != null) {
            if (filter == null) {
                return mediumTypes.length > limit;
            }
            for (int index : mediumTypes) {
                if (filter.test(dependencyAnalyzer.types.get(index))) {
                    if (--limit < 0) {
                        return true;
                    }
                }
            }
            return false;
        }
        if (this.types != null) {
            if (filter == null) {
                return this.types.cardinality() > limit;
            }
            for (int index = this.types.nextSetBit(0); index >= 0; index = this.types.nextSetBit(index + 1)) {
                DependencyType type = dependencyAnalyzer.types.get(index);
                if (filter.test(type)) {
                    if (--limit < 0) {
                        return true;
                    }
                }
            }
            return false;
        } else if (this.smallTypes != null) {
            if (this.smallTypes.length <= limit) {
                return false;
            }
            if (filter == null) {
                return true;
            }
            for (int i = 0; i < smallTypes.length; ++i) {
                DependencyType type = dependencyAnalyzer.types.get(smallTypes[i]);
                if (filter.test(type)) {
                    if (--limit < 0) {
                        return true;
                    }
                }
            }
            return false;
        } else {
            return false;
        }
    }

    DependencyType[] getTypesForNode(DependencyNode sourceNode, DependencyNode targetNode,
            DependencyTypeFilter filter) {
        int j = 0;
        DependencyType[] types;
        if (this.mediumTypes != null && typesCount > 15) {
            // stock TeaVM asks the filters to narrow a set it counts as 16+ (adding a type twice counts twice):
            // do exactly the same, with the BitSet stock TeaVM would have had
            BitSet asBits = new BitSet();
            for (int index : mediumTypes) {
                asBits.set(index);
            }
            int[] filteredTypes = filter != null ? filter.tryExtract(asBits) : null;
            if (filteredTypes == null) {
                filteredTypes = sourceNode.getFilter().tryExtract(asBits);
            }
            if (filteredTypes == null) {
                filteredTypes = targetNode.getFilter().tryExtract(asBits);
            }
            int[] source = filteredTypes != null ? filteredTypes : mediumTypes;
            types = new DependencyType[filteredTypes != null ? filteredTypes.length : typesCount];
            for (int index : source) {
                DependencyType type = dependencyAnalyzer.types.get(index);
                if (sourceNode.filter(type) && !targetNode.hasType(type) && targetNode.filter(type)
                        && (filter == null || filter.match(type))) {
                    types[j++] = type;
                }
            }
        } else if (this.mediumTypes != null) {
            // typesCount <= 15 here, where stock TeaVM never used the filters' tryExtract either
            types = new DependencyType[typesCount];
            for (int index : mediumTypes) {
                DependencyType type = dependencyAnalyzer.types.get(index);
                if (sourceNode.filter(type) && !targetNode.hasType(type) && targetNode.filter(type)
                        && (filter == null || filter.match(type))) {
                    types[j++] = type;
                }
            }
        } else if (this.types != null) {
            int[] filteredTypes = null;
            if (typesCount > 15) {
                // the filters take a java.util.BitSet: a temporary one, dropped right after
                BitSet asBits = this.types.toBitSet();
                filteredTypes = filter != null ? filter.tryExtract(asBits) : null;
                if (filteredTypes == null) {
                    filteredTypes = sourceNode.getFilter().tryExtract(asBits);
                }
                if (filteredTypes == null) {
                    filteredTypes = targetNode.getFilter().tryExtract(asBits);
                }
            }
            if (filteredTypes != null) {
                types = new DependencyType[filteredTypes.length];
                for (int index : filteredTypes) {
                    DependencyType type = dependencyAnalyzer.types.get(index);
                    if (sourceNode.filter(type) && !targetNode.hasType(type) && targetNode.filter(type)
                            && (filter == null || filter.match(type))) {
                        types[j++] = type;
                    }
                }
            } else {
                types = new DependencyType[typesCount];
                for (int index = this.types.nextSetBit(0); index >= 0; index = this.types.nextSetBit(index + 1)) {
                    DependencyType type = dependencyAnalyzer.types.get(index);
                    if (sourceNode.filter(type) && !targetNode.hasType(type) && targetNode.filter(type)
                            && (filter == null || filter.match(type))) {
                        types[j++] = type;
                    }
                }
            }
        } else if (this.smallTypes != null) {
            types = new DependencyType[smallTypes.length];
            for (int i = 0; i < types.length; ++i) {
                DependencyType type = dependencyAnalyzer.types.get(smallTypes[i]);
                if (sourceNode.filter(type) && !targetNode.hasType(type) && targetNode.filter(type)
                        && (filter == null || filter.match(type))) {
                    types[j++] = type;
                }
            }
        } else {
            return EMPTY_TYPES;
        }

        if (j == 0) {
            return EMPTY_TYPES;
        }
        if (j < types.length) {
            types = Arrays.copyOf(types, j);
        }
        return types;
    }

    boolean hasType(DependencyType type) {
        if (mediumTypes != null) {
            return Arrays.binarySearch(mediumTypes, type.index) >= 0;
        }
        if (smallTypes != null) {
            for (int i = 0; i < smallTypes.length; ++i) {
                if (smallTypes[i] == type.index) {
                    return true;
                }
            }
            return false;
        }
        return types != null && types.get(type.index);
    }

    boolean hasAnyType() {
        return types != null || smallTypes != null || mediumTypes != null;
    }

    TypeSet copy(DependencyNode origin) {
        TypeSet result = new TypeSet(dependencyAnalyzer, origin);
        result.types = types != null ? types.copy() : null;
        result.smallTypes = smallTypes;
        result.mediumTypes = mediumTypes;
        result.typesCount = typesCount;
        return result;
    }

    void invalidate() {
        transitions = null;
        consumers = null;
    }

    Set<? extends DependencyNode> domain() {
        if (domain == null) {
            return Set.of();
        } else if (domain instanceof DependencyNode) {
            return Set.of((DependencyNode) domain);
        } else {
            //noinspection unchecked
            return (Set<? extends DependencyNode>) domain;
        }
    }

    void addDomain(DependencyNode node) {
        if (domain == null) {
            domain = node;
        } else if (domain instanceof DependencyNode) {
            if (domain == node) {
                return;
            }
            domain = new HashSet<>(Set.of((DependencyNode) domain));
        }
        @SuppressWarnings("unchecked")
        var set = (Set<DependencyNode>) domain;
        set.add(node);
    }

    void addDomain(Collection<? extends DependencyNode> nodes) {
        if (nodes.isEmpty()) {
            return;
        }
        if (domain == null) {
            if (nodes.size() == 1) {
                domain = nodes.iterator().next();
            }
            return;
        } else if (domain instanceof DependencyNode) {
            if (nodes.contains(domain) && nodes.size() == 1) {
                return;
            }
            domain = new HashSet<>(Set.of((DependencyNode) domain));
        }
        @SuppressWarnings("unchecked")
        var set = (Set<DependencyNode>) domain;
        set.addAll(nodes);
    }

    void removeDomain(Collection<? extends DependencyNode> nodes) {
        if (domain == null || nodes.isEmpty()) {
            return;
        }
        if (domain instanceof DependencyNode) {
            if (nodes.contains(domain)) {
                domain = null;
            }
            return;
        }

        @SuppressWarnings("unchecked")
        var set = (Set<DependencyNode>) domain;
        set.removeAll(nodes);
        if (set.isEmpty()) {
            domain = null;
        } else if (set.size() == 1) {
            domain = set.iterator().next();
        }
    }

    ObjectArrayList<Transition> getTransitions() {
        if (transitions == null) {
            transitions = new ObjectArrayList<>();
            for (DependencyNode node : domain()) {
                if (node.transitions != null) {
                    for (ObjectCursor<Transition> cursor : node.transitionList) {
                        Transition transition = cursor.value;
                        if (transition.filter != null || transition.destination.typeSet != this) {
                            transitions.add(transition);
                        }
                    }
                }
            }
        }
        return transitions;
    }

    List<ConsumerWithNode> getConsumers() {
        if (domain == null) {
            return List.of();
        } else if (domain instanceof DependencyNode) {
            var node = (DependencyNode) domain;
            if (node.followers == null) {
                return List.of();
            } else {
                return List.of(new ConsumerWithNode(node.followers.toArray(new DependencyConsumer[0]), node));
            }
        } else {
            if (consumers == null) {
                consumers = new ArrayList<>();
                for (var node : domain()) {
                    if (node.followers != null) {
                        consumers.add(new ConsumerWithNode(node.followers.toArray(new DependencyConsumer[0]), node));
                    }
                }
                consumers.trimToSize();
            }
            return consumers;
        }
    }

    int typeCount() {
        return smallTypes != null ? smallTypes.length : mediumTypes != null || types != null ? typesCount : 0;
    }

    void cleanup() {
        origin = null;
        domain = null;
        transitions = null;
        consumers = null;
    }

    /**
     * EAGLER memory patch (153): a type set with 16+ types. A java.util.BitSet here grew to the set's highest type
     * index, and in the client link most were ~15 KB (271,000 of them: 4 GB, the biggest thing in the link's
     * memory). This keeps only the 512-type blocks that have a type in them, and turns into one flat block array
     * when that would be smaller. Same types, same ascending order, same answers as the BitSet.
     */
    static final class Bits {
        private static final int SHIFT = 9; // 512 types a block
        private static final int WORDS = 1 << (SHIFT - 6);
        private int[] ids = new int[4];
        private long[][] blocks = new long[4][];
        private int count;
        private long[] flat; // when dense: one plain bit array

        void set(int index) {
            if (flat != null) {
                int w = index >>> 6;
                if (w >= flat.length) {
                    flat = java.util.Arrays.copyOf(flat, Math.max(w + 1, flat.length + (flat.length >> 1)));
                }
                flat[w] |= 1L << index;
                return;
            }
            int id = index >>> SHIFT;
            int at = java.util.Arrays.binarySearch(ids, 0, count, id);
            if (at < 0) {
                at = -at - 1;
                if (count == ids.length) {
                    // as big as a flat array would be? switch (blocks cost their 64 bytes + ~28 of overhead)
                    int maxId = Math.max(id, ids[count - 1]);
                    long flatBytes = ((long) (maxId + 1) << (SHIFT - 3));
                    long blockBytes = (long) (count + 1) * ((WORDS << 3) + 28);
                    if (blockBytes >= flatBytes) {
                        toFlat(maxId);
                        set(index);
                        return;
                    }
                    int n = count + (count >> 1) + 1;
                    ids = java.util.Arrays.copyOf(ids, n);
                    blocks = java.util.Arrays.copyOf(blocks, n);
                }
                System.arraycopy(ids, at, ids, at + 1, count - at);
                System.arraycopy(blocks, at, blocks, at + 1, count - at);
                ids[at] = id;
                blocks[at] = new long[WORDS];
                count++;
            }
            blocks[at][(index >>> 6) & (WORDS - 1)] |= 1L << index;
        }

        private void toFlat(int maxId) {
            long[] f = new long[(maxId + 1) * WORDS];
            for (int i = 0; i < count; i++) {
                System.arraycopy(blocks[i], 0, f, ids[i] * WORDS, WORDS);
            }
            flat = f;
            ids = null;
            blocks = null;
            count = 0;
        }

        boolean get(int index) {
            if (flat != null) {
                int w = index >>> 6;
                return w < flat.length && (flat[w] & (1L << index)) != 0;
            }
            int at = java.util.Arrays.binarySearch(ids, 0, count, index >>> SHIFT);
            return at >= 0 && (blocks[at][(index >>> 6) & (WORDS - 1)] & (1L << index)) != 0;
        }

        int nextSetBit(int from) {
            if (from < 0) {
                from = 0;
            }
            if (flat != null) {
                int w = from >>> 6;
                if (w >= flat.length) {
                    return -1;
                }
                long word = flat[w] & (-1L << from);
                while (true) {
                    if (word != 0) {
                        return (w << 6) + Long.numberOfTrailingZeros(word);
                    }
                    if (++w == flat.length) {
                        return -1;
                    }
                    word = flat[w];
                }
            }
            int id = from >>> SHIFT;
            int at = java.util.Arrays.binarySearch(ids, 0, count, id);
            int start;
            if (at < 0) {
                at = -at - 1;
                start = 0;
            } else {
                start = (from >>> 6) & (WORDS - 1);
            }
            for (; at < count; at++) {
                long[] b = blocks[at];
                int base = ids[at] << SHIFT;
                for (int w = (ids[at] == id ? start : 0); w < WORDS; w++) {
                    long word = b[w];
                    if (ids[at] == id && w == start) {
                        word &= -1L << from;
                    }
                    if (word != 0) {
                        return base + (w << 6) + Long.numberOfTrailingZeros(word);
                    }
                }
            }
            return -1;
        }

        int cardinality() {
            int n = 0;
            if (flat != null) {
                for (long w : flat) {
                    n += Long.bitCount(w);
                }
                return n;
            }
            for (int i = 0; i < count; i++) {
                for (long w : blocks[i]) {
                    n += Long.bitCount(w);
                }
            }
            return n;
        }

        Bits copy() {
            Bits b = new Bits();
            if (flat != null) {
                b.flat = flat.clone();
                b.ids = null;
                b.blocks = null;
                return b;
            }
            b.ids = java.util.Arrays.copyOf(ids, Math.max(count, 1));
            b.blocks = new long[Math.max(count, 1)][];
            for (int i = 0; i < count; i++) {
                b.blocks[i] = blocks[i].clone();
            }
            b.count = count;
            return b;
        }

        BitSet toBitSet() {
            if (flat != null) {
                return BitSet.valueOf(flat);
            }
            BitSet s = new BitSet();
            for (int i = nextSetBit(0); i >= 0; i = nextSetBit(i + 1)) {
                s.set(i);
            }
            return s;
        }
    }
}

package org.teavm.dependency;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.teavm.hppc.cursors.ObjectCursor;
import org.teavm.model.FieldReference;
import org.teavm.model.MethodReference;
import org.teavm.vm.spi.TeaVMHost;
import org.teavm.vm.spi.TeaVMPlugin;

/**
 * Looks over TeaVM's shoulder. TeaVM works out which kinds of objects can be in every field and variable. Where nothing can be,
 * it leaves the code out and throws a NullPointerException instead. This goes along every way an object can take, when TeaVM
 * says it is done, and prints the ways on which a kind of object got lost.
 */
public class FlowCheck implements TeaVMPlugin, DependencyListener {
    @Override
    public void install(TeaVMHost host) {
        host.add(this);
    }

    @Override
    public void completing(DependencyAgent agent) {
        long start = System.currentTimeMillis();
        try {
            check(agent);
        } catch (RuntimeException | LinkageError e) {
            System.out.println("[flow] the check itself failed: " + e);
            e.printStackTrace(System.out);
        }
        System.out.println("[flow] took " + (System.currentTimeMillis() - start) + " ms");
    }

    private interface Place {
        void at(DependencyNode node, String kind, int index, Object owner);
    }

    /** Everything TeaVM can tell us about: fields, variables, results and errors of methods. */
    private static void places(DependencyAgent agent, Place place) {
        for (FieldReference ref : agent.getReachableFields()) {
            if (agent.getField(ref) instanceof FieldDependency field) {
                place.at(field.value, "field ", -1, ref);
            }
        }
        for (MethodReference ref : agent.getReachableMethods()) {
            if (agent.getMethod(ref) instanceof MethodDependency method) {
                place.at(method.resultNode, "result of ", -1, ref);
                place.at(method.thrown, "thrown by ", -1, ref);
                for (int i = 0; method.variableNodes != null && i < method.variableNodes.length; i++) {
                    place.at(method.variableNodes[i], "variable ", i, ref);
                }
            }
        }
    }

    private static DependencyNode inside(DependencyNode node) {
        try {
            return (DependencyNode) INSIDE.get(node); // getArrayItem() would make one
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final java.lang.reflect.Field INSIDE;

    static {
        try {
            INSIDE = DependencyNode.class.getDeclaredField("arrayItemNode");
            INSIDE.setAccessible(true);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final int TELL = 300;

    private static void check(DependencyAgent agent) {
        Set<DependencyNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<DependencyNode> todo = new ArrayDeque<>();
        places(agent, (node, kind, index, owner) -> add(seen, todo, node));
        long ways = 0, lost = 0, waiting = 0;
        List<Transition> losers = new ArrayList<>();
        while (!todo.isEmpty()) {
            DependencyNode node = todo.poll();
            if (node.transitionList == null) {
                continue;
            }
            DependencyType[] types = null;
            for (ObjectCursor<Transition> cursor : node.transitionList) {
                Transition way = cursor.value;
                DependencyNode to = way.destination;
                add(seen, todo, to);
                ways++;
                waiting += way.pendingTypes != null ? 1 : 0;
                if (to.typeSet == node.typeSet && way.filter == null) {
                    continue;
                }
                types = types == null ? node.getTypesInternal() : types;
                for (DependencyType type : types) {
                    if (!to.hasType(type) && to.filter(type) && (way.filter == null || way.filter.match(type))) {
                        lost++;
                        if (losers.size() < TELL) {
                            losers.add(way);
                        }
                        break;
                    }
                }
            }
        }
        System.out.println("[flow] " + seen.size() + " places, " + ways + " ways, " + lost + " lose something, " + waiting + " still have something to bring");
        Map<DependencyNode, String> names = new IdentityHashMap<>();
        losers.forEach(way -> {
            names.put(way.source, "?");
            names.put(way.destination, "?");
        });
        String look = System.getProperty("flow.look");
        places(agent, (node, kind, index, owner) -> {
            String name = kind + (index < 0 ? "" : index + " of ") + owner;
            int depth = 0;
            for (DependencyNode n = node; n != null && depth < 4; n = inside(n), depth++) { // an array can hold itself
                if (names.containsKey(n)) {
                    names.put(n, name);
                }
                name = "inside " + name;
            }
            if (look != null && node != null && (name.contains(look))) {
                System.out.println("[flow] " + name + ": " + node.getTypes().length + " " + java.util.Arrays.stream(node.getTypes()).limit(12).toList());
            }
        });
        for (Transition way : losers) {
            int missing = 0;
            DependencyType first = null;
            for (DependencyType type : way.source.getTypesInternal()) {
                if (!way.destination.hasType(type) && way.destination.filter(type) && (way.filter == null || way.filter.match(type))) {
                    first = first == null ? type : first;
                    missing++;
                }
            }
            System.out.println("[flow] LOST " + missing + " like " + first.getValueType() + (way.destination.typeSet.hasAnyType() ? "" : ", nothing left")
                    + ": " + names.get(way.source) + " -> " + names.get(way.destination));
        }
    }

    private static void add(Set<DependencyNode> seen, ArrayDeque<DependencyNode> todo, DependencyNode node) {
        for (DependencyNode n = node; n != null && n.typeSet != null && seen.add(n); n = inside(n)) {
            todo.add(n);
        }
    }

    @Override
    public void started(DependencyAgent agent) {
    }

    @Override
    public void classReached(DependencyAgent agent, String className) {
    }

    @Override
    public void methodReached(DependencyAgent agent, MethodDependency method) {
    }

    @Override
    public void fieldReached(DependencyAgent agent, FieldDependency field) {
    }

    @Override
    public void complete() {
    }
}

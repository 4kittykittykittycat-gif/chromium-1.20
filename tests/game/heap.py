"""What fills the memory: reads heap snapshots of Chrome and says which kinds of objects are new, and what holds on to them."""
import collections, json, re

import numpy as np


def take(cdp, path):
    """Writes a snapshot of the page to a file."""
    with open(path, "w") as f:
        def chunk(e):
            f.write(e["chunk"])

        cdp.on("HeapProfiler.addHeapSnapshotChunk", chunk)
        cdp.send("HeapProfiler.enable")
        cdp.send("HeapProfiler.takeHeapSnapshot", {"reportProgress": False, "captureNumericValue": False})
        cdp.remove_listener("HeapProfiler.addHeapSnapshotChunk", chunk)


class Snapshot:

    def __init__(self, path):
        text = open(path, "rb").read()

        def numbers(name):
            a = text.index(b'"' + name + b'":[', text.index(b'"trace_function_count"')) + len(name) + 4
            return np.fromstring(text[a:text.index(b"]", a)].replace(b"\n", b""), dtype=np.int64, sep=",")

        head = json.loads(text[text.index(b"{"):text.index(b'"nodes":[', text.index(b'"trace_function_count"'))].rstrip().rstrip(b",") + b"}")
        meta = head["snapshot"]["meta"]
        fields, self.edge_fields = meta["node_fields"], meta["edge_fields"]
        self.edge_types = meta["edge_types"][0]
        nodes = numbers(b"nodes").reshape(-1, len(fields))
        self.name, self.id, self.size, self.count = (nodes[:, fields.index(f)] for f in ("name", "id", "self_size", "edge_count"))
        self.width = len(fields)
        edges = numbers(b"edges").reshape(-1, len(self.edge_fields))
        self.edge_type, self.edge_name, self.to = edges[:, 0], edges[:, 1], edges[:, 2] // self.width
        self.strings = json.loads(text[text.rindex(b'"strings":[') + 10:text.rindex(b"]") + 1], strict=False)

    def kinds(self, which=None):
        """kind -> (how many, bytes)"""
        name, size = (self.name, self.size) if which is None else (self.name[which], self.size[which])
        many = np.bincount(name, minlength=len(self.strings))
        whole = np.bincount(name, weights=size, minlength=len(self.strings))
        return {self.short(self.strings[i]): (int(many[i]), int(whole[i])) for i in np.nonzero(many)[0]}

    @staticmethod
    def short(name):
        return re.sub(r"\s+", " ", name)[:110]

    def parents(self):
        """For every object the one that reaches it on the shortest way from the start, and by which field."""
        n = len(self.name)
        first = np.concatenate(([0], np.cumsum(self.count)))
        weak = self.edge_types.index("weak")
        parent, by = np.full(n, -1), np.full(n, -1)
        parent[0] = 0
        front = np.array([0])
        while len(front):
            counts = self.count[front]
            total = counts.sum()
            if not total:
                break
            e = np.repeat(first[front] - np.concatenate(([0], np.cumsum(counts)[:-1])), counts) + np.arange(total)
            who = np.repeat(front, counts)
            keep = (self.edge_type[e] != weak) & (parent[self.to[e]] < 0)
            e, who = e[keep], who[keep]
            to, at = np.unique(self.to[e], return_index=True)
            parent[to], by[to] = who[at], e[at]
            front = to
        return parent, by

    def way(self, node, parent, by):
        steps = []
        while node and parent[node] >= 0 and len(steps) < 400:
            e = by[node]
            field = self.strings[self.edge_name[e]] if self.edge_types[self.edge_type[e]] not in ("element", "hidden") else "[]"
            steps.append(f"{self.short(self.strings[self.name[node]])[:60]} <-{field[:30]}")
            node = parent[node]
        # a chain of the same thing is one step
        return [s for i, s in enumerate(steps) if i == 0 or s != steps[i - 1]]


def compare(before, after, out, many=60):
    """Writes what is in the second snapshot and wasn't in the first."""
    a = Snapshot(before)
    last, old = a.id.max(), a.kinds()
    del a
    b = Snapshot(after)
    new = b.id > last
    with open(out, "a") as f:
        f.write(f"==== {len(b.name)} objects, {b.size.sum() / 1048576:.0f} MB, new: {new.sum()} objects, {b.size[new].sum() / 1048576:.0f} MB\n")
        now = b.kinds()
        f.write("---- more than before: MB, objects, kind\n")
        more = {k: (m - old.get(k, (0, 0))[0], s - old.get(k, (0, 0))[1]) for k, (m, s) in now.items()}
        for k, (m, s) in sorted(more.items(), key=lambda x: -x[1][1])[:many]:
            f.write(f"{s / 1048576:8.2f} {m:9d}  {k}\n")
        f.write("---- everything: MB, objects, kind\n")
        for k, (m, s) in sorted(now.items(), key=lambda x: -x[1][1])[:many]:
            f.write(f"{s / 1048576:8.2f} {m:9d}  {k}\n")
        parent, by = b.parents()
        chosen = np.nonzero(new & (parent >= 0) & (b.size > 0))[0]
        if not len(chosen):
            return
        share = b.size[chosen] / b.size[chosen].sum()
        some = np.random.default_rng(1).choice(chosen, 3000, p=share)
        holders, ways = collections.Counter(), {}
        for node in some:
            w = b.way(int(node), parent, by)
            for step in set(w):
                holders[step] += 1
            ways.setdefault(tuple(w[-9:]), [0, w])[0] += 1
        f.write("---- new memory, held by (percent of it)\n")
        for step, n in holders.most_common(150):
            f.write(f"{n / 30:6.1f}%  {step}\n")
        f.write("---- the most common ways\n")
        for n, w in sorted(ways.values(), key=lambda x: -x[0])[:25]:
            f.write(f"{n / 30:6.1f}%  " + "\n           ".join(w[:14] + (["..."] if len(w) > 26 else []) + w[-12:] if len(w) > 26 else w) + "\n")

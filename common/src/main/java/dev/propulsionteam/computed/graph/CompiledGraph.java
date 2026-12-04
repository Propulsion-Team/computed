package dev.propulsionteam.computed.graph;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CompiledGraph {
    public static final int SIDES = 6;

    private final int[] ids;
    private final NodeType[] types;
    private final Object[][] fields;
    private final int[][] sourceNode;
    private final int[][] sourcePort;
    private final Object[][] inputs;
    private final Object[][] outputs;
    private final Object[][] outputDefaults;
    private final NodeIO[] ios;
    private final SignalWorld signals = new SignalWorld();
    private World world = World.NONE;

    private CompiledGraph(int count) {
        ids = new int[count];
        types = new NodeType[count];
        fields = new Object[count][];
        sourceNode = new int[count][];
        sourcePort = new int[count][];
        inputs = new Object[count][];
        outputs = new Object[count][];
        outputDefaults = new Object[count][];
        ios = new NodeIO[count];
    }

    public static CompiledGraph compile(Graph graph, boolean pruneUnreachable) {
        List<NodeData> nodes = graph.nodes();
        int total = nodes.size();
        Map<Integer, Integer> index = new HashMap<>(total * 2);
        for (int i = 0; i < total; i++) {
            index.put(nodes.get(i).id, i);
        }
        int[][] srcNode = new int[total][];
        int[][] srcPort = new int[total][];
        for (int i = 0; i < total; i++) {
            int inputCount = nodes.get(i).type.inputs().size();
            srcNode[i] = new int[inputCount];
            srcPort[i] = new int[inputCount];
            java.util.Arrays.fill(srcNode[i], -1);
        }
        for (Connection c : graph.connections()) {
            Integer from = index.get(c.fromNode());
            Integer to = index.get(c.toNode());
            if (from == null || to == null || c.toPort() >= srcNode[to].length) {
                continue;
            }
            srcNode[to][c.toPort()] = from;
            srcPort[to][c.toPort()] = c.fromPort();
        }

        boolean[] keep = new boolean[total];
        if (pruneUnreachable) {
            ArrayDeque<Integer> stack = new ArrayDeque<>();
            for (int i = 0; i < total; i++) {
                if (nodes.get(i).type.isSink()) {
                    keep[i] = true;
                    stack.push(i);
                }
            }
            while (!stack.isEmpty()) {
                int n = stack.pop();
                for (int src : srcNode[n]) {
                    if (src >= 0 && !keep[src]) {
                        keep[src] = true;
                        stack.push(src);
                    }
                }
            }
        } else {
            java.util.Arrays.fill(keep, true);
        }

        int[] indegree = new int[total];
        int[] consumerCount = new int[total];
        for (int i = 0; i < total; i++) {
            if (!keep[i]) {
                continue;
            }
            for (int src : srcNode[i]) {
                if (src >= 0) {
                    indegree[i]++;
                    consumerCount[src]++;
                }
            }
        }
        int[][] consumers = new int[total][];
        for (int i = 0; i < total; i++) {
            consumers[i] = new int[consumerCount[i]];
            consumerCount[i] = 0;
        }
        for (int i = 0; i < total; i++) {
            if (!keep[i]) {
                continue;
            }
            for (int src : srcNode[i]) {
                if (src >= 0) {
                    consumers[src][consumerCount[src]++] = i;
                }
            }
        }

        int[] order = new int[total];
        int kept = 0;
        int head = 0;
        for (int i = 0; i < total; i++) {
            if (keep[i] && indegree[i] == 0) {
                order[kept++] = i;
            }
        }
        while (head < kept) {
            int n = order[head++];
            for (int consumer : consumers[n]) {
                if (--indegree[consumer] == 0) {
                    order[kept++] = consumer;
                }
            }
        }

        int[] position = new int[total];
        java.util.Arrays.fill(position, -1);
        for (int p = 0; p < kept; p++) {
            position[order[p]] = p;
        }

        CompiledGraph compiled = new CompiledGraph(kept);
        for (int p = 0; p < kept; p++) {
            NodeData node = nodes.get(order[p]);
            NodeType type = node.type;
            compiled.ids[p] = node.id;
            compiled.types[p] = type;
            compiled.fields[p] = node.fields.clone();
            int inCount = type.inputs().size();
            int outCount = type.outputs().size();
            compiled.sourceNode[p] = new int[inCount];
            compiled.sourcePort[p] = new int[inCount];
            for (int k = 0; k < inCount; k++) {
                int src = srcNode[order[p]][k];
                int mapped = src < 0 ? -1 : position[src];
                int port = srcPort[order[p]][k];
                if (src >= 0 && port >= nodes.get(src).type.outputs().size()) {
                    mapped = -1;
                }
                compiled.sourceNode[p][k] = mapped;
                compiled.sourcePort[p][k] = port;
            }
            compiled.inputs[p] = new Object[inCount];
            compiled.outputs[p] = new Object[outCount];
            compiled.outputDefaults[p] = new Object[outCount];
            for (int k = 0; k < outCount; k++) {
                compiled.outputDefaults[p][k] = type.outputs().get(k).type().defaultValue();
            }
            compiled.ios[p] = new NodeIO(compiled.inputs[p], compiled.fields[p], compiled.outputs[p], compiled.signals);
        }
        return compiled;
    }

    public int nodeCount() {
        return types.length;
    }

    public void run(World world) {
        this.world = world;
        for (int n = 0; n < types.length; n++) {
            NodeType type = types[n];
            List<NodeType.Port> ins = type.inputs();
            Object[] in = inputs[n];
            for (int k = 0; k < in.length; k++) {
                int src = sourceNode[n][k];
                Object value = src < 0 ? null : outputs[src][sourcePort[n][k]];
                in[k] = value != null ? value : ins.get(k).type().defaultValue();
            }
            System.arraycopy(outputDefaults[n], 0, outputs[n], 0, outputs[n].length);
            type.run(ios[n]);
        }
        this.world = World.NONE;
    }

    public void run(int[] signalsIn, int[] signalsOut) {
        java.util.Arrays.fill(signalsOut, 0);
        signals.in = signalsIn;
        signals.out = signalsOut;
        try {
            run(signals);
        } finally {
            signals.in = null;
            signals.out = null;
        }
    }

    public Map<Integer, NodeValues> values() {
        Map<Integer, NodeValues> result = new HashMap<>(types.length * 2);
        for (int n = 0; n < types.length; n++) {
            result.put(ids[n], new NodeValues(inputs[n].clone(), outputs[n].clone()));
        }
        return result;
    }

    private final class SignalWorld implements World {
        private int[] in;
        private int[] out;

        @Override
        public int signalIn(int side) {
            if (in != null) {
                return in[side];
            }
            return world.signalIn(side);
        }

        @Override
        public void signalOut(int side, int level) {
            if (out != null) {
                out[side] = Math.max(out[side], level);
            } else {
                world.signalOut(side, level);
            }
        }
    }
}

package dev.propulsionteam.computed.graph;

import java.util.Map;

public final class GraphEvaluator {
    private GraphEvaluator() {}

    public static Map<Integer, NodeValues> evaluate(Graph graph) {
        CompiledGraph compiled = CompiledGraph.compile(graph, false);
        compiled.run(World.NONE);
        return compiled.values();
    }
}

package dev.propulsionteam.computed.graph;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.propulsionteam.computed.graph.nodes.constants.BoolNode;
import dev.propulsionteam.computed.graph.nodes.constants.NumberNode;
import dev.propulsionteam.computed.graph.nodes.constants.TextNode;
import dev.propulsionteam.computed.graph.nodes.displays.BoolViewNode;
import dev.propulsionteam.computed.graph.nodes.displays.NumberViewNode;
import dev.propulsionteam.computed.graph.nodes.displays.TextViewNode;
import dev.propulsionteam.computed.graph.nodes.logic.AndNode;
import dev.propulsionteam.computed.graph.nodes.logic.EqualNode;
import dev.propulsionteam.computed.graph.nodes.logic.GreaterNode;
import dev.propulsionteam.computed.graph.nodes.logic.LessNode;
import dev.propulsionteam.computed.graph.nodes.logic.NotNode;
import dev.propulsionteam.computed.graph.nodes.logic.OrNode;
import dev.propulsionteam.computed.graph.nodes.math.AddNode;
import dev.propulsionteam.computed.graph.nodes.redstone.RedstoneInputNode;
import dev.propulsionteam.computed.graph.nodes.redstone.RedstoneOutputNode;
import dev.propulsionteam.computed.graph.nodes.math.DivideNode;
import dev.propulsionteam.computed.graph.nodes.math.MultiplyNode;
import dev.propulsionteam.computed.graph.nodes.math.SubtractNode;

public final class NodeRegistry {
    private static final Map<String, NodeType> BY_ID = new LinkedHashMap<>();

    static {
        register(new NumberNode());
        register(new BoolNode());
        register(new TextNode());

        register(new AndNode());
        register(new OrNode());
        register(new EqualNode());
        register(new NotNode());
        register(new GreaterNode());
        register(new LessNode());

        register(new AddNode());
        register(new SubtractNode());
        register(new MultiplyNode());
        register(new DivideNode());

        register(new RedstoneInputNode());
        register(new RedstoneOutputNode());

        register(new NumberViewNode());
        register(new BoolViewNode());
        register(new TextViewNode());
    }

    private NodeRegistry() {}

    private static void register(NodeType type) {
        if (BY_ID.put(type.id(), type) != null) {
            throw new IllegalStateException("Duplicate node id " + type.id());
        }
    }

    public static NodeType get(String id) {
        return BY_ID.get(id);
    }

    public static List<NodeType> inCategory(Category category) {
        List<NodeType> result = new ArrayList<>();
        for (NodeType t : BY_ID.values()) {
            if (t.category() == category) {
                result.add(t);
            }
        }
        return Collections.unmodifiableList(result);
    }
}

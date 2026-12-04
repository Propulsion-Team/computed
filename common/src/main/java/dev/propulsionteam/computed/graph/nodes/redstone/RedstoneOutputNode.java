package dev.propulsionteam.computed.graph.nodes.redstone;

import static dev.propulsionteam.computed.graph.PortType.*;

import dev.propulsionteam.computed.graph.Category;
import dev.propulsionteam.computed.graph.NodeIO;
import dev.propulsionteam.computed.graph.NodeType;

public final class RedstoneOutputNode extends NodeType {
    public RedstoneOutputNode() {
        super("redstone_output", "Redstone Output", Category.REDSTONE);
        choice("side", RedstoneFaces.NAMES);
        input("level", NUMBER);
        sink();
    }

    @Override
    protected void evaluate(NodeIO io) {
        int level = (int) Math.max(0, Math.min(15, Math.round(io.number(0))));
        io.signalOut(io.fieldChoice(0), level);
    }
}

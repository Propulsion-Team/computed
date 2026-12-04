package dev.propulsionteam.computed.graph.nodes.redstone;

import static dev.propulsionteam.computed.graph.PortType.*;

import dev.propulsionteam.computed.graph.Category;
import dev.propulsionteam.computed.graph.NodeIO;
import dev.propulsionteam.computed.graph.NodeType;

public final class RedstoneInputNode extends NodeType {
    public RedstoneInputNode() {
        super("redstone_input", "Redstone Input", Category.REDSTONE);
        choice("side", RedstoneFaces.NAMES);
        output("level", NUMBER);
    }

    @Override
    protected void evaluate(NodeIO io) {
        io.set(0, (double) io.signalIn(io.fieldChoice(0)));
    }
}

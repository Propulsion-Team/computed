package dev.propulsionteam.computed.graph;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class NodeType {
    public record Port(String name, PortType type) {}

    public record Field(String name, PortType type, Object defaultValue, List<String> options) {
        public boolean isChoice() {
            return !options.isEmpty();
        }

        public int clampChoice(double value) {
            return (int) Math.max(0, Math.min(options.size() - 1, Math.round(value)));
        }
    }

    private final String id;
    private final String title;
    private final Category category;
    private final List<Port> inputs = new ArrayList<>();
    private final List<Port> outputs = new ArrayList<>();
    private final List<Field> fields = new ArrayList<>();
    private boolean constant;
    private boolean view;
    private boolean sink;

    protected NodeType(String id, String title, Category category) {
        this.id = id;
        this.title = title;
        this.category = category;
    }

    protected final void input(String name, PortType type) {
        inputs.add(new Port(name, type));
    }

    protected final void output(String name, PortType type) {
        outputs.add(new Port(name, type));
    }

    protected final void field(String name, PortType type) {
        fields.add(new Field(name, type, type.defaultValue(), List.of()));
    }

    protected final void choice(String name, List<String> options) {
        fields.add(new Field(name, PortType.NUMBER, 0.0, List.copyOf(options)));
    }

    protected final void constant(PortType type) {
        field("value", type);
        output("value", type);
        constant = true;
    }

    protected final void view(PortType type) {
        input("value", type);
        view = true;
    }

    protected final void sink() {
        sink = true;
    }

    protected void evaluate(NodeIO io) {
        if (constant) {
            io.passField(0, 0);
        }
    }

    final void run(NodeIO io) {
        evaluate(io);
    }

    public final String id() {
        return id;
    }

    public final String title() {
        return title;
    }

    public final Category category() {
        return category;
    }

    public final List<Port> inputs() {
        return Collections.unmodifiableList(inputs);
    }

    public final List<Port> outputs() {
        return Collections.unmodifiableList(outputs);
    }

    public final List<Field> fields() {
        return Collections.unmodifiableList(fields);
    }

    public final boolean isSink() {
        return sink;
    }

    public final boolean isView() {
        return view;
    }
}

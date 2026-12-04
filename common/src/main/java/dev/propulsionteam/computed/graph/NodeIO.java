package dev.propulsionteam.computed.graph;

public final class NodeIO {
    private final Object[] inputs;
    private final Object[] fields;
    private final Object[] outputs;
    private final World world;

    NodeIO(Object[] inputs, Object[] fields, Object[] outputs, World world) {
        this.inputs = inputs;
        this.fields = fields;
        this.outputs = outputs;
        this.world = world;
    }

    public double number(int input) {
        return (Double) inputs[input];
    }

    public boolean bool(int input) {
        return (Boolean) inputs[input];
    }

    public String text(int input) {
        return (String) inputs[input];
    }

    public double fieldNumber(int field) {
        return (Double) fields[field];
    }

    public int fieldChoice(int field) {
        return (int) Math.round((Double) fields[field]);
    }

    public int signalIn(int side) {
        return world.signalIn(side);
    }

    public void signalOut(int side, int level) {
        world.signalOut(side, level);
    }

    public void set(int output, double value) {
        outputs[output] = value;
    }

    public void set(int output, boolean value) {
        outputs[output] = value;
    }

    public void set(int output, String value) {
        outputs[output] = value;
    }

    void passField(int field, int output) {
        outputs[output] = fields[field];
    }
}

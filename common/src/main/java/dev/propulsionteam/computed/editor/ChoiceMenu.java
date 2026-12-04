package dev.propulsionteam.computed.editor;

import static dev.propulsionteam.computed.editor.EditorTheme.*;

import dev.propulsionteam.computed.graph.Graph;
import dev.propulsionteam.computed.graph.NodeData;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Font;
import io.github.humbleui.types.RRect;
import java.util.List;

final class ChoiceMenu {
    static final float ROW_H = 13f;
    static final float PAD = 2.5f;
    private static final float GAP = 2f;
    private static final float RADIUS = 3f;
    private static final float ROLL_RATE = 15f;
    private static final int LED_OFF = 0xFF0E0F11;

    private NodeData node;
    private int field;
    private boolean open;

    private NodeData rollNode;
    private int rollField;
    private int rollFrom;
    private int rollDir;
    private float rollT = 1f;

    boolean isOpen() {
        return open;
    }

    boolean isOpen(NodeData n, int f) {
        return open && node == n && field == f;
    }

    NodeData node() {
        return node;
    }

    int field() {
        return field;
    }

    void open(NodeData n, int f) {
        if (node != n || field != f) {
            node = n;
            field = f;
        }
        open = true;
    }

    void close() {
        open = false;
        node = null;
    }

    void validate(Graph graph) {
        if (node != null && graph.node(node.id) != node) {
            node = null;
            open = false;
        }
        if (rollNode != null && graph.node(rollNode.id) != rollNode) {
            rollNode = null;
        }
    }

    void changed(NodeData n, int f, int from, int to) {
        if (from == to) {
            return;
        }
        rollNode = n;
        rollField = f;
        rollFrom = from;
        rollDir = to > from ? 1 : -1;
        rollT = 0f;
    }

    float rollT(NodeData n, int f) {
        return rollNode == n && rollField == f ? ease(rollT) : 1f;
    }

    int rollFrom() {
        return rollFrom;
    }

    int rollDir() {
        return rollDir;
    }

    void tick(float dt) {
        if (rollNode != null) {
            rollT = approach(rollT, 1f, ROLL_RATE, dt);
            if (rollT > 0.995f) {
                rollT = 1f;
                rollNode = null;
            }
        }
    }

    private static float approach(float value, float target, float rate, float dt) {
        float next = value + (target - value) * (1f - (float) Math.exp(-rate * dt));
        return Math.abs(target - next) < 0.001f ? target : next;
    }

    private static float ease(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private List<String> options() {
        return node.type.fields().get(field).options();
    }

    private int selected() {
        return node.type.fields().get(field).clampChoice((Double) node.fields[field]);
    }

    NodeLayout.Box box() {
        NodeLayout.Box f = NodeLayout.fieldBox(node, field);
        return new NodeLayout.Box(f.x(), f.y() + f.h() + GAP, f.w(), options().size() * ROW_H + PAD * 2);
    }

    int rowAt(double wx, double wy) {
        if (node == null || !open || !box().contains(wx, wy)) {
            return -1;
        }
        int row = (int) ((wy - box().y() - PAD) / ROW_H);
        return row >= 0 && row < options().size() ? row : -1;
    }

    void select(int row) {
        int from = selected();
        node.fields[field] = (double) row;
        changed(node, field, from, selected());
    }

    void paint(Draw d, Canvas c, Font font, double wx, double wy) {
        if (node == null) {
            return;
        }
        NodeLayout.Box b = box();
        List<String> options = options();
        int selected = selected();
        int hover = rowAt(wx, wy);

        d.shadow(c, b.x(), b.y() + 2f, b.w(), b.h(), RADIUS, 0xB0000000);
        c.save();
        c.clipRRect(RRect.makeXYWH(b.x(), b.y(), b.w(), b.h(), RADIUS), true);
        d.fillRect(c, b.x(), b.y(), b.w(), b.h(), SIDEBAR_BASE);
        d.brushed(c, b.x(), b.y(), b.w(), b.h(), 0.8f);
        c.restore();
        d.hairlineRRect(c, b.x(), b.y(), b.w(), b.h(), RADIUS, 0xCC000000);

        for (int i = 0; i < options.size(); i++) {
            float ry = b.y() + PAD + i * ROW_H;
            float cy = ry + ROW_H / 2f;
            if (i == hover) {
                d.well(c, b.x() + 2f, ry + 0.5f, b.w() - 4f, ROW_H - 1f, 3f, ROW_WELL);
            }
            float ledX = b.x() + PAD + 6.5f;
            d.circle(c, ledX, cy + 0.35f, 2.3f, 0x12FFFFFF, false, 0);
            d.circle(c, ledX, cy, 2.3f, LED_OFF, false, 0);
            if (i == selected) {
                d.shadow(c, ledX - 2.2f, cy - 2.2f, 4.4f, 4.4f, 2.2f, Draw.withAlpha(LED_GREEN, 0.55f));
                d.circle(c, ledX, cy, 1.6f, LED_GREEN, false, 0);
                d.circle(c, ledX - 0.5f, cy - 0.55f, 0.55f, 0xA0FFFFFF, false, 0);
            }
            d.text(c, options.get(i), font, b.x() + PAD + 13f, cy, i == hover ? TEXT : NODE_TEXT, false);
        }
    }
}

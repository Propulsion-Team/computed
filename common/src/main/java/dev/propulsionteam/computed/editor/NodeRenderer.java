package dev.propulsionteam.computed.editor;

import static dev.propulsionteam.computed.editor.EditorTheme.*;

import dev.propulsionteam.computed.graph.Connection;
import dev.propulsionteam.computed.graph.Graph;
import dev.propulsionteam.computed.graph.NodeData;
import dev.propulsionteam.computed.graph.NodeType;
import dev.propulsionteam.computed.graph.NodeValues;
import dev.propulsionteam.computed.graph.PortType;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Font;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.PaintMode;
import io.github.humbleui.skija.PaintStrokeCap;
import io.github.humbleui.skija.PaintStrokeJoin;
import io.github.humbleui.skija.Path;
import io.github.humbleui.types.Point;
import io.github.humbleui.types.RRect;
import io.github.humbleui.types.Rect;

final class NodeRenderer {
    private static final int BOX = 0xFF14161A;
    private static final int GOOD = 0xFF7BE08A;
    private static final int BAD = 0xFFE5606E;

    private NodeRenderer() {}

    static void draw(Draw d, Canvas c, Font font, Graph graph, NodeData n, NodeValues live, boolean selected,
            FieldEditor editor, ChoiceMenu menu, float alpha) {
        NodeType type = n.type;
        float w = NodeLayout.WIDTH;
        float h = NodeLayout.height(type);
        float pad = NodeLayout.PAD;
        float r = NODE_RADIUS;

        // Key cap face; a selected key reads as pressed, so its face is a touch darker.
        int faceTop = selected ? NODE_FACE_PRESSED : NODE_FACE_TOP;
        d.gradientRRect(c, n.x, n.y, w, h, r,
                new int[] {Draw.withAlpha(faceTop, alpha), Draw.withAlpha(NODE_FACE_BOTTOM, alpha)}, null);
        c.save();
        c.clipRRect(RRect.makeXYWH(n.x, n.y, w, h, r), true);
        int cat = type.category().color();
        d.gradientRect(c, n.x, n.y, w, CELL, n.x, n.y, n.x, n.y + CELL,
                new int[] {Draw.withAlpha(Draw.lighten(cat, 0.14f), alpha), Draw.withAlpha(cat, alpha)});
        d.line(c, n.x, n.y + 0.25f, n.x + w, n.y + 0.25f, Draw.withAlpha(0x30FFFFFF, alpha), 0.5f, true);
        d.line(c, n.x, n.y + CELL - 0.25f, n.x + w, n.y + CELL - 0.25f, Draw.withAlpha(0x80000000, alpha), 0.5f, true);
        c.restore();
        if (selected) {
            d.strokeRRect(c, n.x, n.y, w, h, r, NODE_SELECTED, 1f);
        } else {
            d.hairlineRRect(c, n.x, n.y, w, h, r, Draw.withAlpha(NODE_BORDER, alpha));
        }
        d.text(c, type.title(), font, n.x + pad, n.y + CELL / 2f, Draw.withAlpha(0xFFFFFFFF, alpha), false);

        int text = Draw.withAlpha(NODE_TEXT, alpha);
        for (int i = 0; i < type.inputs().size(); i++) {
            float y = NodeLayout.portY(n, i);
            port(d, c, NodeLayout.inputX(n), y, type.inputs().get(i).type(),
                    graph != null && graph.connectionTo(n.id, i) != null, alpha);
            d.text(c, type.inputs().get(i).name(), font, n.x + pad, y, text, false);
        }
        for (int i = 0; i < type.outputs().size(); i++) {
            float y = NodeLayout.portY(n, i);
            port(d, c, NodeLayout.outputX(n), y, type.outputs().get(i).type(), hasOutputWire(graph, n, i), alpha);
            d.text(c, type.outputs().get(i).name(), font, n.x + w - pad, y, text, true);
        }
        for (int i = 0; i < type.fields().size(); i++) {
            d.text(c, type.fields().get(i).name(), font, n.x + pad, NodeLayout.fieldCenterY(n, i), text, false);
            field(d, c, font, n, i, editor, menu, alpha);
        }
        if (type.isView()) {
            NodeLayout.Box box = NodeLayout.viewBox(n);
            recess(d, c, box, alpha);
            Object value = live == null ? null : live.inputs()[0];
            PortType pt = type.inputs().get(0).type();
            String shown = value == null ? "-" : pt.format(value);
            clippedText(d, c, font, box, shown, valueColor(pt, value, alpha), box.x() + 4);
        }
    }

    /**
     * Drop shadow and selection glow. Drawn for every node before any node body, so shadows
     * only ever fall on the canvas, never on another node.
     */
    static void drawShadow(Draw d, Canvas c, NodeData n, boolean selected, float alpha) {
        float w = NodeLayout.WIDTH;
        float h = NodeLayout.height(n.type);
        float r = NODE_RADIUS;
        if (selected) {
            d.shadow(c, n.x - 1, n.y - 1, w + 2, h + 2, r + 1, Draw.withAlpha(SELECT_GLOW, alpha));
        }
        d.shadow(c, n.x, n.y + 2f, w, h, r, Draw.withAlpha(NODE_SHADOW, alpha));
    }

    private static boolean hasOutputWire(Graph graph, NodeData n, int port) {
        if (graph == null) {
            return false;
        }
        for (Connection conn : graph.connections()) {
            if (conn.fromNode() == n.id && conn.fromPort() == port) {
                return true;
            }
        }
        return false;
    }

    private static int valueColor(PortType type, Object value, float alpha) {
        int color = NODE_TEXT;
        if (value instanceof Boolean b) {
            color = b ? GOOD : BAD;
        } else if (value != null) {
            color = 0xFFFFFFFF;
        }
        return Draw.withAlpha(color, alpha);
    }

    private static void field(Draw d, Canvas c, Font font, NodeData n, int index, FieldEditor editor,
            ChoiceMenu menu, float alpha) {
        NodeLayout.Box box = NodeLayout.fieldBox(n, index);
        NodeType.Field declared = n.type.fields().get(index);
        PortType type = declared.type();
        if (declared.isChoice()) {
            choiceField(d, c, font, n, index, declared, menu, alpha);
            return;
        }
        boolean editing = editor != null && editor.isEditing(n, index);
        recess(d, c, box, alpha);
        if (editing) {
            d.strokeRRect(c, box.x(), box.y(), box.w(), box.h(), 2f, ACCENT, 1f);
            float offset = editor.scrollOffset(font, box);
            c.save();
            c.clipRect(Rect.makeXYWH(box.x() + 1, box.y() + 1, box.w() - 2, box.h() - 2));
            float left = box.x() + 3 + offset;
            String text = editor.text();
            if (editor.selStart() != editor.selEnd()) {
                float a = font.measureTextWidth(text.substring(0, editor.selStart()));
                float b = font.measureTextWidth(text.substring(0, editor.selEnd()));
                d.fillRect(c, left + a, box.y() + 2, b - a, box.h() - 4, 0x663A8EDA);
            }
            d.text(c, text, font, left, box.y() + box.h() / 2f, 0xFFFFFFFF, false);
            float cx = left + font.measureTextWidth(text.substring(0, editor.caret()));
            d.fillRect(c, cx, box.y() + 2, 1f, box.h() - 4, 0xFFFFFFFF);
            c.restore();
            return;
        }
        Object value = n.fields[index];
        clippedText(d, c, font, box, type.format(value), valueColor(type, value, alpha), box.x() + 4);
    }

    private static void choiceField(Draw d, Canvas c, Font font, NodeData n, int index, NodeType.Field declared,
            ChoiceMenu menu, float alpha) {
        NodeLayout.Box box = NodeLayout.fieldBox(n, index);
        boolean open = menu != null && menu.isOpen(n, index);
        recess(d, c, box, alpha);
        if (open) {
            d.strokeRRect(c, box.x(), box.y(), box.w(), box.h(), 2f, Draw.withAlpha(ACCENT, alpha), 1f);
        }

        float capW = 11f;
        float divX = Math.round(box.x() + box.w() - capW) + 0.5f;
        d.line(c, divX - 0.5f, box.y() + 2.5f, divX - 0.5f, box.y() + box.h() - 2.5f,
                Draw.withAlpha(0x99000000, alpha), 0.5f, true);
        d.line(c, divX, box.y() + 2.5f, divX, box.y() + box.h() - 2.5f, Draw.withAlpha(0x14FFFFFF, alpha), 0.5f,
                true);

        float cx = divX + capW / 2f - 0.5f;
        float cy = box.y() + box.h() / 2f;
        float s = 2.2f;
        c.save();
        c.translate(cx, cy);
        c.rotate(open ? 180f : 0f);
        int arrow = Draw.withAlpha(open ? ACCENT : NODE_TEXT, alpha);
        try (Path chevron = Path.makePolygon(new Point[] {
                new Point(-s, -s / 2f), new Point(0, s / 2f), new Point(s, -s / 2f)}, false);
                Paint paint = new Paint()) {
            paint.setAntiAlias(true);
            paint.setMode(PaintMode.STROKE);
            paint.setStrokeWidth(1.3f);
            paint.setStrokeCap(PaintStrokeCap.ROUND);
            paint.setStrokeJoin(PaintStrokeJoin.ROUND);
            paint.setColor(arrow);
            c.drawPath(chevron, paint);
        }
        c.restore();

        int current = declared.clampChoice((Double) n.fields[index]);
        NodeLayout.Box textBox = new NodeLayout.Box(box.x(), box.y(), divX - box.x() - 1f, box.h());
        int color = Draw.withAlpha(0xFFFFFFFF, alpha);
        float roll = menu == null ? 1f : menu.rollT(n, index);
        if (roll >= 1f) {
            clippedText(d, c, font, textBox, declared.options().get(current), color, box.x() + 4);
            return;
        }
        float travel = box.h() * 0.8f * menu.rollDir();
        String from = declared.options().get(declared.clampChoice(menu.rollFrom()));
        c.save();
        c.clipRect(Rect.makeXYWH(textBox.x() + 1, textBox.y() + 1, textBox.w() - 2, textBox.h() - 2));
        d.text(c, from, font, box.x() + 4, cy - travel * roll, Draw.withAlpha(0xFFFFFFFF, alpha * (1f - roll)),
                false);
        d.text(c, declared.options().get(current), font, box.x() + 4, cy + travel * (1f - roll),
                Draw.withAlpha(0xFFFFFFFF, alpha * roll), false);
        c.restore();
    }

    private static void recess(Draw d, Canvas c, NodeLayout.Box box, float alpha) {
        if (alpha >= 1f) {
            d.well(c, box.x(), box.y(), box.w(), box.h(), 2f, BOX);
        } else {
            d.fillRRect(c, box.x(), box.y(), box.w(), box.h(), 2f, Draw.withAlpha(BOX, alpha));
        }
    }

    private static void clippedText(Draw d, Canvas c, Font font, NodeLayout.Box box, String text, int color, float x) {
        c.save();
        c.clipRect(Rect.makeXYWH(box.x() + 1, box.y(), box.w() - 2, box.h()));
        d.text(c, text, font, x, box.y() + box.h() / 2f, color, false);
        c.restore();
    }

    static void port(Draw d, Canvas c, float x, float y, PortType type, boolean connected, float alpha) {
        int color = Draw.withAlpha(type.color(), alpha);
        if (connected) {
            d.circle(c, x, y, 3.5f, color, false, 0);
        } else {
            d.circle(c, x, y, 3.5f, Draw.withAlpha(NODE_FACE_BOTTOM, alpha), false, 0);
            d.circle(c, x, y, 3.2f, color, true, 1.2f);
        }
    }
}

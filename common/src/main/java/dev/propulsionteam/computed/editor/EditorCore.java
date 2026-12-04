package dev.propulsionteam.computed.editor;

import static dev.propulsionteam.computed.editor.EditorTheme.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import dev.propulsionteam.computed.graph.Category;
import dev.propulsionteam.computed.graph.Connection;
import dev.propulsionteam.computed.graph.Graph;
import dev.propulsionteam.computed.graph.GraphCodec;
import dev.propulsionteam.computed.graph.GraphEvaluator;
import dev.propulsionteam.computed.graph.NodeData;
import dev.propulsionteam.computed.graph.NodeRegistry;
import dev.propulsionteam.computed.graph.NodeType;
import dev.propulsionteam.computed.graph.NodeValues;
import dev.propulsionteam.computed.graph.PortType;
import dev.propulsionteam.computed.graph.Wiring;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Font;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.PaintMode;
import io.github.humbleui.skija.PaintStrokeCap;
import io.github.humbleui.skija.Path;
import io.github.humbleui.types.Point;
import io.github.humbleui.types.RRect;
import io.github.humbleui.types.Rect;

public class EditorCore implements AutoCloseable {
    private static final float MIN_ZOOM = 0.25f;
    private static final float MAX_ZOOM = 3f;
    private static final float BTN_H = 15f;
    private static final float ICON = 9f;
    private static final float TITLE_H = 16f;
    private static final float HEADER_H = 14f;
    private static final float ENTRY_H = 12f;
    private static final float GRILL_STEP = 3.5f;
    private static final float SCROLL_GUTTER = 10f;
    private static final float TRACK_W = 3f;
    private static final float THUMB_W = 6f;
    private static final float THUMB_MIN_H = 16f;
    private static final float ARROW_W = 10f;
    private static final float ARROW_H = 32f;
    private static final float SEARCH_H = 14f;
    private static final float SEARCH_ICON = 8f;
    private static final float SEARCH_CLEAR_W = 11f;
    private static final int SEARCH_HIGHLIGHT = 0xFFFFD27A;
    private static final int KEY_F = 70;
    private static final float AUTO_W = 25f;
    private static final float AUTO_ICON = 10f;
    private static final long AUTO_SAVE_INTERVAL_NANOS = 300_000_000L;
    private static final int KEY_ESCAPE = 256;
    private static final int KEY_DELETE = 261;
    private static final int KEY_BACKSPACE = 259;
    private static final int KEY_C = 67;
    private static final int KEY_V = 86;
    private static final int KEY_X = 88;
    private static final int KEY_Y = 89;
    private static final int KEY_Z = 90;
    private static final int MOD_SHIFT = 1;
    private static final int MOD_CTRL = 2;
    private static final int MOD_SUPER = 8;
    private static final int HISTORY_LIMIT = 64;
    private static final String CLIPBOARD_PREFIX = "computed-nodes:";

    private enum Mode { NONE, PAN, MOVE, MARQUEE, WIRE, NEW_NODE, SCROLL }

    private record Row(Category category, NodeType type, float x, float y, float w, float h, boolean last, int match) {
        boolean isHeader() {
            return type == null;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Font font;
    private final Font titleFont;
    private final Consumer<byte[]> onSave;
    private final Runnable onClose;
    private final Draw draw = new Draw();
    private final Icons icons = new Icons();
    private final Toasts toasts = new Toasts();
    private final FieldEditor editor = new FieldEditor();
    private final ChoiceMenu menu = new ChoiceMenu();
    private NodeData choiceScrollTarget;
    private int choiceScrollField;
    private double choiceScrollAccum;
    private final SearchField search = new SearchField();
    private String lastQuery = "";

    private Graph graph;
    private byte[] savedState;
    private Map<Integer, NodeValues> live = new HashMap<>();
    private boolean unsaved;
    private Clipboard clipboard = Clipboard.inMemory();
    private boolean pasteHeld;
    private String lastPasted;
    private int pasteCount;

    private byte[] historyBase;
    private byte[] historyKey;
    private final java.util.ArrayDeque<byte[]> undoStack = new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<byte[]> redoStack = new java.util.ArrayDeque<>();
    private int encodedSize;
    private float unsavedT;
    private int pressedKey;
    private static boolean autoSave;
    private byte[] autoSaveFailed;
    private long lastAutoSaveNanos;

    private float width;
    private float height;
    private final Set<String> collapsed = new HashSet<>();
    private final Set<Integer> selection = new LinkedHashSet<>();

    private float panX = 60;
    private float panY = 60;
    private float zoom = 1f;

    private boolean sidebarOpen = true;
    private float sidebarT = 1f;
    private float sidebarScroll;
    private float scrollGrab;
    private long lastFrameNanos;

    private Mode mode = Mode.NONE;
    private float mouseX;
    private float mouseY;

    private float moveStartX;
    private float moveStartY;
    private final Map<Integer, float[]> moveOrigins = new HashMap<>();
    private boolean moved;
    private NodeData clickedNode;
    private boolean clickedWasSelected;

    private float marqueeX;
    private float marqueeY;
    private final Set<Integer> marqueeBase = new LinkedHashSet<>();

    private int wireNode;
    private int wirePort;
    private boolean wireFromOutput;

    private NodeType dragType;

    public EditorCore(Font font, Font titleFont, byte[] initialGraph, Consumer<byte[]> onSave, Runnable onClose) {
        this.font = font;
        this.titleFont = titleFont;
        this.onSave = onSave;
        this.onClose = onClose;
        try {
            graph = GraphCodec.decode(initialGraph);
        } catch (IOException | RuntimeException e) {
            graph = new Graph();
            toasts.error("Couldn't read saved graph", "Started with an empty one");
        }
        savedState = GraphCodec.encode(graph);
        historyBase = savedState;
        historyKey = GraphCodec.encodeCanonical(graph);
    }

    public void setClipboard(Clipboard clipboard) {
        this.clipboard = clipboard;
    }

    public void setSize(float width, float height) {
        this.width = width;
        this.height = height;
    }

    /** Toast notifications shown in the bottom-right corner of the editor. */
    public Toasts toasts() {
        return toasts;
    }

    @Override
    public void close() {
        icons.close();
        draw.close();
    }

    private float sidebarVisibleW() {
        float t = sidebarT;
        return SIDEBAR_W * (t * t * (3f - 2f * t));
    }

    private float worldX(float sx) {
        return (sx - panX) / zoom;
    }

    private float worldY(float sy) {
        return (sy - panY) / zoom;
    }

    private static float snap(float v) {
        return Math.round(v / CELL) * CELL;
    }

    private float arrowX() {
        return sidebarVisibleW();
    }

    private float arrowY() {
        return TOPBAR_H + (height - TOPBAR_H) / 2f - ARROW_H / 2f;
    }

    private boolean inArrow(double mx, double my) {
        return inRect(mx, my, arrowX(), arrowY(), ARROW_W, ARROW_H);
    }

    private float btnW() {
        return 6f + Math.max(font.measureTextWidth("Save"), font.measureTextWidth("Close")) + 4f + ICON + 6f;
    }

    private float closeX() {
        return width - 6 - btnW();
    }

    private float saveX() {
        return closeX() - 5 - btnW();
    }

    private float autoSaveX() {
        return saveX() - 5 - AUTO_W;
    }

    private float pillY() {
        return (TOPBAR_H - BTN_H) / 2f;
    }

    private static boolean inRect(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean inSidebar(double mx, double my) {
        return my >= TOPBAR_H && mx < sidebarVisibleW();
    }

    private float searchX() {
        return sidebarVisibleW() - SIDEBAR_W + 5;
    }

    private float searchY() {
        return TOPBAR_H + 5;
    }

    private float searchW() {
        return SIDEBAR_W - 10;
    }

    private boolean inSearch(double mx, double my) {
        return inRect(mx, my, searchX(), searchY(), searchW(), SEARCH_H);
    }

    private boolean inSearchClear(double mx, double my) {
        return !search.text().isEmpty()
                && inRect(mx, my, searchX() + searchW() - SEARCH_CLEAR_W, searchY(), SEARCH_CLEAR_W, SEARCH_H);
    }

    private float searchTextX() {
        return searchX() + 5 + SEARCH_ICON + 3;
    }

    private float searchTextW() {
        return searchX() + searchW() - (search.text().isEmpty() ? 6 : SEARCH_CLEAR_W) - searchTextX();
    }

    private float listTop() {
        return searchY() + SEARCH_H + 4;
    }

    private static int matchIndex(String title, String query) {
        return query.isEmpty() ? -1 : title.toLowerCase(java.util.Locale.ROOT).indexOf(query);
    }

    private List<Row> sidebarRows() {
        List<Row> rows = new ArrayList<>();
        String query = search.query();
        boolean searching = !query.isEmpty();
        float x = sidebarVisibleW() - SIDEBAR_W;
        float w = SIDEBAR_W - SCROLL_GUTTER;
        float y = listTop() + 1 - sidebarScroll;
        for (Category cat : Category.values()) {
            int catMatch = matchIndex(cat.title(), query);
            List<NodeType> types = new ArrayList<>();
            List<Integer> matches = new ArrayList<>();
            if (searching || !collapsed.contains(cat.name())) {
                for (NodeType type : NodeRegistry.inCategory(cat)) {
                    int m = matchIndex(type.title(), query);
                    if (!searching || m >= 0 || catMatch >= 0) {
                        types.add(type);
                        matches.add(m);
                    }
                }
            }
            if (searching && types.isEmpty()) {
                continue;
            }
            rows.add(new Row(cat, null, x, y, w, HEADER_H, false, catMatch));
            y += HEADER_H;
            for (int i = 0; i < types.size(); i++) {
                rows.add(new Row(cat, types.get(i), x, y, w, ENTRY_H, i == types.size() - 1, matches.get(i)));
                y += ENTRY_H;
            }
            y += 3;
        }
        return rows;
    }

    private float sidebarContentHeight() {
        List<Row> rows = sidebarRows();
        if (rows.isEmpty()) {
            return 0;
        }
        Row last = rows.get(rows.size() - 1);
        return last.y() + last.h() + sidebarScroll + 4 - listTop();
    }

    private float maxSidebarScroll() {
        return Math.max(0, sidebarContentHeight() - (height - listTop()));
    }

    private float trackCenterX() {
        return sidebarVisibleW() - SCROLL_GUTTER / 2f - 0.5f;
    }

    private float trackTop() {
        return listTop() + 1;
    }

    private float trackH() {
        return height - trackTop() - 5;
    }

    private float thumbH() {
        float content = sidebarContentHeight();
        float view = height - listTop();
        if (content <= view) {
            return trackH();
        }
        return Math.max(THUMB_MIN_H, trackH() * view / content);
    }

    private float thumbY() {
        float max = maxSidebarScroll();
        return trackTop() + (max <= 0 ? 0 : (trackH() - thumbH()) * sidebarScroll / max);
    }

    private boolean inScrollbar(double mx, double my) {
        return inRect(mx, my, sidebarVisibleW() - SCROLL_GUTTER, trackTop(), SCROLL_GUTTER - 1, trackH());
    }

    private void dragThumb(float my) {
        float max = maxSidebarScroll();
        float range = trackH() - thumbH();
        if (max <= 0 || range <= 0) {
            sidebarScroll = 0;
            return;
        }
        float t = (my - scrollGrab - trackTop()) / range;
        sidebarScroll = Math.max(0, Math.min(max, t * max));
    }

    public void paint(Canvas canvas, float mouseX, float mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0f : Math.min(0.1f, (now - lastFrameNanos) / 1.0e9f);
        lastFrameNanos = now;
        float target = sidebarOpen ? 1f : 0f;
        float step = dt / 0.18f;
        sidebarT = sidebarT < target ? Math.min(target, sidebarT + step) : Math.max(target, sidebarT - step);

        String query = search.query();
        if (!query.equals(lastQuery)) {
            lastQuery = query;
            sidebarScroll = 0;
        }
        sidebarScroll = Math.min(sidebarScroll, maxSidebarScroll());
        live = GraphEvaluator.evaluate(graph);
        byte[] encoded = GraphCodec.encode(graph);
        encodedSize = encoded.length;
        unsaved = !Arrays.equals(encoded, savedState);
        if (mode == Mode.NONE && !editor.isActive()) {
            checkpoint(encoded);
        }
        autoSaveIfDue(encoded);
        float uTarget = unsaved ? 1f : 0f;
        float uStep = dt / 0.28f;
        unsavedT = unsavedT < uTarget ? Math.min(uTarget, unsavedT + uStep) : Math.max(uTarget, unsavedT - uStep);
        menu.validate(graph);
        menu.tick(dt);

        drawCanvasArea(canvas);
        drawCapacity(canvas);
        drawSidebar(canvas);
        drawTopbar(canvas);
        drawDragGhost(canvas);
        toasts.paint(canvas, draw, icons, titleFont, font, width, height, mouseX, mouseY, dt);
    }

    private void drawCanvasArea(Canvas c) {
        c.save();
        c.clipRect(Rect.makeXYWH(0, TOPBAR_H, width, height - TOPBAR_H));
        draw.fillRect(c, 0, TOPBAR_H, width, height - TOPBAR_H, CANVAS_BG);
        drawGrid(c);

        c.save();
        c.translate(panX, panY);
        c.scale(zoom, zoom);
        float phase = WireRenderer.phase(System.currentTimeMillis());
        for (Connection conn : graph.connections()) {
            NodeData from = graph.node(conn.fromNode());
            NodeData to = graph.node(conn.toNode());
            WireRenderer.draw(draw, c, NodeLayout.outputX(from), NodeLayout.portY(from, conn.fromPort()),
                    NodeLayout.inputX(to), NodeLayout.portY(to, conn.toPort()),
                    from.type.outputs().get(conn.fromPort()).type().color(), phase, true);
        }
        if (mode == Mode.WIRE) {
            drawPendingWire(c);
        }
        for (NodeData n : graph.nodes()) {
            NodeRenderer.drawShadow(draw, c, n, selection.contains(n.id), 1f);
        }
        for (NodeData n : graph.nodes()) {
            NodeRenderer.draw(draw, c, font, graph, n, live.get(n.id), selection.contains(n.id), editor, menu, 1f);
        }
        menu.validate(graph);
        menu.paint(draw, c, font, worldX(mouseX), worldY(mouseY));
        if (mode == Mode.MARQUEE) {
            float x0 = Math.min(marqueeX, worldX(mouseX));
            float y0 = Math.min(marqueeY, worldY(mouseY));
            float x1 = Math.max(marqueeX, worldX(mouseX));
            float y1 = Math.max(marqueeY, worldY(mouseY));
            draw.fillRect(c, x0, y0, x1 - x0, y1 - y0, 0x223A8EDA);
            draw.strokeRect(c, x0, y0, x1 - x0, y1 - y0, 0xAA5CC8FF, 1f / zoom);
        }
        c.restore();

        // The canvas is a screen set into the deck: the bezel casts shadow onto its top and left edges.
        float left = sidebarVisibleW();
        draw.gradientRect(c, left, TOPBAR_H, width - left, 7, 0, TOPBAR_H, 0, TOPBAR_H + 7,
                new int[] {0x99000000, 0x00000000});
        draw.gradientRect(c, left, TOPBAR_H, 7, height - TOPBAR_H, left, 0, left + 7, 0,
                new int[] {0x99000000, 0x00000000});
        c.restore();
    }

    private void drawCapacity(Canvas c) {
        int nodes = graph.nodes().size();
        String nodeText = nodes + " / " + GraphCodec.MAX_NODES + " Nodes";
        String sizeText = formatKiB(encodedSize) + " / " + (GraphCodec.MAX_ENCODED_BYTES / 1024) + " KiB";
        int nodeColor = capacityColor((float) nodes / GraphCodec.MAX_NODES);
        int sizeColor = capacityColor((float) encodedSize / GraphCodec.MAX_ENCODED_BYTES);

        float pad = 3f;
        float wellH = 11f;
        float icon = 8f;
        float textX = 4f + icon + 3f;
        float nodeW = textX + font.measureTextWidth(nodeText) + 5f;
        float sizeW = textX + font.measureTextWidth(sizeText) + 5f;
        float plateW = pad + nodeW + pad + sizeW + pad;
        float plateH = wellH + pad * 2;
        float x = sidebarVisibleW() + 10f;
        float y = height - 10f - plateH;

        draw.shadow(c, x, y + 2f, plateW, plateH, 4f, 0x99000000);
        draw.fillRRect(c, x, y, plateW, plateH, 4f, SIDEBAR_BASE);
        draw.brushed(c, x, y, plateW, plateH, 0.8f);
        draw.hairlineRRect(c, x, y, plateW, plateH, 4f, 0x99000000);
        draw.line(c, x + 4f, y + 0.6f, x + plateW - 4f, y + 0.6f, 0x1CFFFFFF, 0.5f, true);

        float wy = y + pad;
        float nx = x + pad;
        draw.well(c, nx, wy, nodeW, wellH, 2.5f, TITLE_WELL);
        float iy = wy + (wellH - icon) / 2f;
        draw.paint.reset();
        draw.paint.setAntiAlias(true);
        draw.paint.setColor(nodeColor);
        icons.nodes(c, draw.paint, nx + 4f, iy, icon);
        draw.text(c, nodeText, font, nx + textX, wy + wellH / 2f + 0.3f, nodeColor, false);
        float sx = nx + nodeW + pad;
        draw.well(c, sx, wy, sizeW, wellH, 2.5f, TITLE_WELL);
        draw.paint.reset();
        draw.paint.setAntiAlias(true);
        draw.paint.setColor(sizeColor);
        icons.size(c, draw.paint, sx + 4f, iy, icon);
        draw.text(c, sizeText, font, sx + textX, wy + wellH / 2f + 0.3f, sizeColor, false);
    }

    private static int capacityColor(float used) {
        if (used > 1f) {
            return 0xFFE5606E;
        }
        if (used >= 0.8f) {
            return LED_AMBER;
        }
        return NODE_TEXT;
    }

    private static String formatKiB(int bytes) {
        float kib = bytes / 1024f;
        if (bytes == 0) {
            return "0";
        }
        return kib < 10f ? String.format(java.util.Locale.ROOT, "%.1f", kib)
                : String.valueOf(Math.round(kib));
    }

    private void drawPendingWire(Canvas c) {
        NodeData anchor = graph.node(wireNode);
        if (anchor == null) {
            return;
        }
        float mx = worldX(mouseX);
        float my = worldY(mouseY);
        PortType type = wireFromOutput ? anchor.type.outputs().get(wirePort).type()
                : anchor.type.inputs().get(wirePort).type();
        float ax = wireFromOutput ? NodeLayout.outputX(anchor) : NodeLayout.inputX(anchor);
        float ay = NodeLayout.portY(anchor, wirePort);
        if (wireFromOutput) {
            WireRenderer.draw(draw, c, ax, ay, mx, my, type.color(), 0f, false);
        } else {
            WireRenderer.draw(draw, c, mx, my, ax, ay, type.color(), 0f, false);
        }
    }

    private void drawGrid(Canvas c) {
        float cell = CELL * zoom;
        boolean showMinor = cell >= 6f;
        boolean showMedium = cell * GROUP >= 6f;
        boolean showMajor = cell * GROUP * GROUP >= 6f;
        if (showMinor) {
            gridLines(c, cell, GRID_MINOR, 1f, showMedium);
        }
        if (showMedium) {
            gridLines(c, cell * GROUP, GRID_MEDIUM, 1f, showMajor);
        }
        if (showMajor) {
            gridLines(c, cell * GROUP * GROUP, GRID_MAJOR, 1.5f, false);
        }
    }

    private void gridLines(Canvas c, float spacing, int color, float stroke, boolean skipGroup) {
        int first = (int) Math.floor(-panX / spacing);
        int last = (int) Math.ceil((width - panX) / spacing);
        for (int i = first; i <= last; i++) {
            if (skipGroup && Math.floorMod(i, GROUP) == 0) {
                continue;
            }
            float x = Math.round(panX + i * spacing);
            draw.line(c, x, TOPBAR_H, x, height, color, stroke, false);
        }
        first = (int) Math.floor((TOPBAR_H - panY) / spacing);
        last = (int) Math.ceil((height - panY) / spacing);
        for (int i = first; i <= last; i++) {
            if (skipGroup && Math.floorMod(i, GROUP) == 0) {
                continue;
            }
            float y = Math.round(panY + i * spacing);
            draw.line(c, 0, y, width, y, color, stroke, false);
        }
    }

    private void drawSidebar(Canvas c) {
        float vis = sidebarVisibleW();
        drawArrowTab(c);
        if (vis > 0.5f) {
            float sx = vis - SIDEBAR_W;
            c.save();
            c.clipRect(Rect.makeXYWH(0, TOPBAR_H, vis, height - TOPBAR_H));
            draw.fillRect(c, sx, TOPBAR_H, SIDEBAR_W, height - TOPBAR_H, SIDEBAR_BASE);
            draw.brushed(c, sx, TOPBAR_H, SIDEBAR_W, height - TOPBAR_H, 0.8f);
            boolean searching = !search.query().isEmpty();
            List<Row> rows = sidebarRows();
            c.save();
            c.clipRect(Rect.makeXYWH(0, listTop(), vis, height - listTop()));
            float lineX = 0;
            float lineTop = 0;
            for (Row row : rows) {
                boolean hover = row.contains(mouseX, mouseY) && mouseY >= listTop() && mode == Mode.NONE;
                if (hover) {
                    draw.well(c, row.x() + 2, row.y() + 0.5f, row.w() - 3, row.h() - 1, 3f, ROW_WELL);
                }
                float cy = row.y() + row.h() / 2f;
                if (row.isHeader()) {
                    int tint = Draw.lighten(row.category().color(), 0.45f);
                    float iy = row.y() + (row.h() - ICON) / 2f;
                    draw.paint.reset();
                    draw.paint.setAntiAlias(true);
                    draw.paint.setColor(tint);
                    icons.category(c, draw.paint, row.category(), row.x() + 4, iy, ICON);
                    drawMatched(c, row.category().title(), titleFont, row.x() + 17, cy, TEXT, row.match());
                    if (!searching) {
                        boolean closed = collapsed.contains(row.category().name());
                        chevron(c, row.x() + row.w() - 7, cy, closed ? -90f : 0f, TEXT_DIM);
                    }
                    lineX = Math.round(row.x() + 4 + ICON / 2f) + 0.5f;
                    lineTop = Math.round(iy + ICON);
                } else {
                    float branchEnd = row.x() + 17;
                    draw.dashedLine(c, lineX, Math.round(cy) + 0.5f, branchEnd, Math.round(cy) + 0.5f, TREE_LINE, 1f, 1f);
                    if (row.last()) {
                        draw.dashedLine(c, lineX, lineTop, lineX, Math.round(cy) + 1f, TREE_LINE, 1f, 1f);
                    }
                    drawMatched(c, row.type().title(), font, row.x() + 20, cy, hover ? TEXT : NODE_TEXT, row.match());
                }
            }
            if (rows.isEmpty()) {
                draw.text(c, "No matching nodes", font, sx + (SIDEBAR_W - SCROLL_GUTTER) / 2f, listTop() + 12,
                        TEXT_DIM, true);
            }
            c.restore();
            drawSearch(c);
            drawScrollbar(c);
            c.restore();
            // Single groove where the palm rest meets the screen.
            draw.line(c, vis - 1f, TOPBAR_H, vis - 1f, height, 0xFF0A0B0D, 1f, false);
            draw.line(c, vis, TOPBAR_H, vis, height, 0x14FFFFFF, 1f, false);
        }
    }

    private void drawMatched(Canvas c, String text, Font f, float x, float cy, int color, int match) {
        int len = lastQuery.length();
        if (match < 0 || len == 0 || match + len > text.length()) {
            draw.text(c, text, f, x, cy, color, false);
            return;
        }
        String before = text.substring(0, match);
        String hit = text.substring(match, match + len);
        float hx = x + f.measureTextWidth(before);
        float ax = hx + f.measureTextWidth(hit);
        draw.text(c, before, f, x, cy, color, false);
        draw.text(c, hit, f, hx, cy, SEARCH_HIGHLIGHT, false);
        draw.text(c, text.substring(match + len), f, ax, cy, color, false);
    }

    private void drawSearch(Canvas c) {
        float x = searchX();
        float y = searchY();
        float w = searchW();
        float r = SEARCH_H / 2f;
        boolean focused = search.isFocused();
        boolean hover = inSearch(mouseX, mouseY) && mode == Mode.NONE;
        draw.well(c, x, y, w, SEARCH_H, r, TITLE_WELL);
        if (focused) {
            draw.strokeRRect(c, x + 0.5f, y + 0.5f, w - 1, SEARCH_H - 1, r - 0.5f, 0x996FA4F0, 1f);
        }

        draw.paint.reset();
        draw.paint.setAntiAlias(true);
        draw.paint.setColor(focused || hover ? TEXT : TEXT_DIM);
        icons.search(c, draw.paint, x + 5, y + (SEARCH_H - SEARCH_ICON) / 2f, SEARCH_ICON);

        String text = search.text();
        float tx = searchTextX();
        float tw = searchTextW();
        float cy = y + SEARCH_H / 2f;
        c.save();
        c.clipRect(Rect.makeXYWH(tx - 1, y + 1, tw + 2, SEARCH_H - 2));
        if (text.isEmpty()) {
            draw.text(c, "Search nodes", font, tx, cy, 0x80FFFFFF & TEXT_DIM, false);
        }
        float left = tx + (focused ? search.scrollOffset(font, tw) : 0);
        if (focused && search.selStart() != search.selEnd()) {
            float a = font.measureTextWidth(text.substring(0, search.selStart()));
            float b = font.measureTextWidth(text.substring(0, search.selEnd()));
            draw.fillRect(c, left + a, y + 3, b - a, SEARCH_H - 6, 0x663A8EDA);
        }
        draw.text(c, text, font, left, cy, TEXT, false);
        if (focused && search.caretVisible()) {
            float cx = left + font.measureTextWidth(text.substring(0, search.caret()));
            draw.fillRect(c, cx, y + 3, 1f, SEARCH_H - 6, 0xFFFFFFFF);
        }
        c.restore();

        if (!text.isEmpty()) {
            float ccx = x + w - SEARCH_CLEAR_W / 2f - 1;
            float s = 2f;
            int col = inSearchClear(mouseX, mouseY) ? TEXT : TEXT_DIM;
            draw.line(c, ccx - s, cy - s, ccx + s, cy + s, col, 1.2f, true);
            draw.line(c, ccx - s, cy + s, ccx + s, cy - s, col, 1.2f, true);
        }
    }

    /** Recessed slot with a ridged key-cap thumb riding in it. */
    private void drawScrollbar(Canvas c) {
        float cx = trackCenterX();
        draw.well(c, cx - TRACK_W / 2f, trackTop(), TRACK_W, trackH(), TRACK_W / 2f, 0xFF0B0C0E);

        boolean scrollable = maxSidebarScroll() > 0;
        float h = thumbH();
        float y = thumbY();
        float x = cx - THUMB_W / 2f;
        float r = THUMB_W / 2f;
        boolean active = mode == Mode.SCROLL
                || (mode == Mode.NONE && inRect(mouseX, mouseY, x - 2, y, THUMB_W + 4, h));
        draw.fillRRect(c, x, y + 1f, THUMB_W, h, r, 0x80000000);
        int top = !scrollable ? 0xFF3E4046 : active ? 0xFF62666F : 0xFF51545C;
        int bottom = !scrollable ? 0xFF303237 : active ? 0xFF45484F : 0xFF393B41;
        draw.gradientRRect(c, x, y, THUMB_W, h, r, new int[] {top, bottom}, null);
        draw.hairlineRRect(c, x, y, THUMB_W, h, r, 0x99000000);
        draw.line(c, x + r, y + 0.6f, x + THUMB_W - r, y + 0.6f, 0x26FFFFFF, 0.5f, true);

        // Grip ridges across the middle of the thumb.
        float mid = Math.round(y + h / 2f);
        for (int i = -2; i <= 2; i++) {
            float ry = mid + i * 1.6f;
            draw.line(c, x + 1.3f, ry - 0.25f, x + THUMB_W - 1.3f, ry - 0.25f, 0x99000000, 0.5f, true);
            draw.line(c, x + 1.3f, ry + 0.25f, x + THUMB_W - 1.3f, ry + 0.25f, 0x24FFFFFF, 0.5f, true);
        }
    }

    /** Sidebar toggle: a palm-rest tab on the sidebar edge, drawn beneath the sidebar. */
    private void drawArrowTab(Canvas c) {
        float x = arrowX();
        float y = arrowY();
        boolean hover = inArrow(mouseX, mouseY);
        draw.shadow(c, x - 2, y + 1, ARROW_W + 2, ARROW_H, 4, 0x80000000);
        draw.fillRRect(c, x - 6, y, ARROW_W + 6, ARROW_H, 4, SIDEBAR_BASE);
        draw.brushed(c, x, y, ARROW_W, ARROW_H, 0.8f);
        draw.hairlineRRect(c, x - 6, y, ARROW_W + 6, ARROW_H, 4, 0xCC000000);
        if (!hover) {
            draw.line(c, x, y + 0.75f, x + ARROW_W - 3, y + 0.75f, 0x14FFFFFF, 0.5f, true);
        }
        chevron(c, x + ARROW_W / 2f - 1, y + ARROW_H / 2f, sidebarOpen ? 90f : -90f, hover ? TEXT : TEXT_DIM);
    }

    private void chevron(Canvas c, float cx, float cy, float angle, int color) {
        float s = 2.6f;
        Point[] pts = {new Point(-s, -s / 2), new Point(0, s / 2), new Point(s, -s / 2)};
        c.save();
        c.translate(cx, cy);
        c.rotate(angle);
        try (Path p = Path.makePolygon(pts, false); Paint paint = new Paint()) {
            paint.setAntiAlias(true);
            paint.setMode(PaintMode.STROKE);
            paint.setStrokeWidth(1.6f);
            paint.setStrokeCap(PaintStrokeCap.ROUND);
            paint.setColor(color);
            c.drawPath(p, paint);
        }
        c.restore();
    }

    private void drawTopbar(Canvas c) {
        draw.fillRect(c, 0, 0, width, TOPBAR_H, TOPBAR_BASE);
        draw.brushed(c, 0, 0, width, TOPBAR_H, 1f);
        drawGrill(c);
        draw.line(c, 0, TOPBAR_H - 0.5f, width, TOPBAR_H - 0.5f, 0xFF050506, 1f, false);
        draw.line(c, 0, TOPBAR_H + 0.5f, width, TOPBAR_H + 0.5f, PANEL_BORDER, 1f, false);

        drawTitlePill(c);
        drawAutoSaveKey(c);
        drawKey(c, saveX(), "Save", 1);
        drawKey(c, closeX(), "Close", 2);
    }

    /** Dot grid of speaker holes, each with a faint lower-right lip catching light. */
    private void drawGrill(Canvas c) {
        int cols = (int) (width / GRILL_STEP);
        int rows = (int) ((TOPBAR_H - 1) / GRILL_STEP);
        float ox = (width - (cols - 1) * GRILL_STEP) / 2f;
        float oy = (TOPBAR_H - (rows - 1) * GRILL_STEP) / 2f;
        for (int r = 0; r < rows; r++) {
            float y = oy + r * GRILL_STEP;
            for (int col = 0; col < cols; col++) {
                float x = ox + col * GRILL_STEP;
                draw.circle(c, x + 0.25f, y + 0.4f, 0.8f, 0x1CFFFFFF, false, 0f);
                draw.circle(c, x, y, 0.75f, 0xFF050607, false, 0f);
            }
        }
    }

    private void drawTitlePill(Canvas c) {
        String title = "Computer";
        float tw = titleFont.measureTextWidth(title);
        float led = 9f;
        float w = 10f + led + tw + 11f;
        float h = TITLE_H;
        float x = Math.round(width / 2f - w / 2f);
        float y = (TOPBAR_H - h) / 2f - 0.5f;
        float r = h / 2f;

        draw.well(c, x, y, w, h, r, TITLE_WELL);
        float cy = y + h / 2f + 0.3f;
        drawLed(c, x + 10f, y + h / 2f);
        draw.text(c, title, titleFont, x + 10f + led, cy, TEXT, false);
    }

    /** Status light: amber while there are unsaved changes, green once saved. */
    private void drawLed(Canvas c, float cx, float cy) {
        float e = unsavedT * unsavedT * (3f - 2f * unsavedT);
        int color = lerpColor(LED_GREEN, LED_AMBER, e);
        float pulse = unsaved ? 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 380.0) : 0.6f;
        draw.circle(c, cx, cy + 0.4f, 2.6f, 0x14FFFFFF, false, 0f);
        draw.circle(c, cx, cy, 2.6f, 0xFF050506, false, 0f);
        draw.shadow(c, cx - 2.5f, cy - 2.5f, 5f, 5f, 2.5f, Draw.withAlpha(color, 0.55f * pulse));
        draw.circle(c, cx, cy, 1.8f, lerpColor(0xFF000000, color, 0.55f + 0.45f * pulse), false, 0f);
        draw.circle(c, cx - 0.5f, cy - 0.6f, 0.6f, 0x90FFFFFF, false, 0f);
    }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int r = ar + Math.round((((b >> 16) & 0xFF) - ar) * t);
        int g = ag + Math.round((((b >> 8) & 0xFF) - ag) * t);
        int bl = ab + Math.round(((b & 0xFF) - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Laptop-style key cap with a label on the left and its glyph on the right. */
    private void drawKey(Canvas c, float x, String label, int id) {
        float w = btnW();
        float h = BTN_H;
        float y = drawKeyCap(c, x, w, pressedKey == id);

        float cy = y + h / 2f;
        draw.text(c, label, font, x + 6, cy, TEXT, false);
        float ix = x + w - 6 - ICON;
        float iy = cy - ICON / 2f;
        draw.paint.reset();
        draw.paint.setAntiAlias(true);
        draw.paint.setColor(TEXT);
        if (id == 1) {
            icons.save(c, draw.paint, ix, iy, ICON);
        } else {
            icons.close(c, draw.paint, ix, iy, ICON);
        }
    }

    private void drawAutoSaveKey(Canvas c) {
        float x = autoSaveX();
        boolean latched = autoSave || pressedKey == 3;
        float y = drawKeyCap(c, x, AUTO_W, latched);
        float cy = y + BTN_H / 2f;
        boolean hover = inRect(mouseX, mouseY, x, pillY(), AUTO_W, BTN_H);
        draw.paint.reset();
        draw.paint.setAntiAlias(true);
        draw.paint.setColor(autoSave || hover ? TEXT : TEXT_DIM);
        icons.autosave(c, draw.paint, x + 5, cy - AUTO_ICON / 2f, AUTO_ICON);

        float lx = x + AUTO_W - 6f;
        draw.circle(c, lx, cy + 0.3f, 1.7f, 0x14FFFFFF, false, 0f);
        draw.circle(c, lx, cy, 1.7f, 0xFF050506, false, 0f);
        if (autoSave) {
            draw.shadow(c, lx - 2f, cy - 2f, 4f, 4f, 2f, Draw.withAlpha(LED_GREEN, 0.6f));
            draw.circle(c, lx, cy, 1.1f, LED_GREEN, false, 0f);
            draw.circle(c, lx - 0.35f, cy - 0.4f, 0.4f, 0x90FFFFFF, false, 0f);
        } else {
            draw.circle(c, lx, cy, 1.1f, 0xFF1E2A22, false, 0f);
        }
    }

    private float drawKeyCap(Canvas c, float x, float w, boolean down) {
        float h = BTN_H;
        boolean hover = inRect(mouseX, mouseY, x, pillY(), w, h);
        float y = pillY() + (down ? 1f : 0f);
        float r = 3.5f;

        draw.fillRRect(c, x, pillY() + 1f, w, h, r, 0x99000000);
        int top = hover ? 0xFF5D616A : 0xFF4E5159;
        int bottom = hover ? 0xFF43464D : 0xFF35373D;
        if (down) {
            int t = top;
            top = bottom;
            bottom = t;
        }
        draw.gradientRRect(c, x, y, w, h, r, new int[] {top, bottom}, null);
        draw.hairlineRRect(c, x, y, w, h, r, 0x80000000);
        if (!down) {
            draw.line(c, x + r, y + 0.5f, x + w - r, y + 0.5f, 0x26FFFFFF, 0.5f, true);
        }
        return y;
    }

    private void drawDragGhost(Canvas c) {
        if (mode != Mode.NEW_NODE || dragType == null) {
            return;
        }
        c.save();
        c.translate(mouseX, mouseY);
        c.scale(zoom, zoom);
        NodeData ghost = new NodeData(-1, dragType, -NodeLayout.WIDTH / 2f, -CELL / 2f);
        NodeRenderer.drawShadow(draw, c, ghost, false, 0.75f);
        NodeRenderer.draw(draw, c, font, null, ghost, null, false, null, null, 0.75f);
        c.restore();
    }

    private NodeData nodeAt(double wx, double wy) {
        List<NodeData> nodes = graph.nodes();
        for (int i = nodes.size() - 1; i >= 0; i--) {
            if (NodeLayout.contains(nodes.get(i), wx, wy)) {
                return nodes.get(i);
            }
        }
        return null;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (toasts.contains(mx, my)) {
            if (button == 0) {
                toasts.mouseClicked(mx, my);
            }
            return true;
        }
        if (editor.isActive() && !(button == 0 && clickInActiveField(mx, my))) {
            editor.commit();
        } else if (editor.isActive()) {
            return true;
        }
        if (menu.isOpen() && menuClicked(mx, my, button)) {
            return true;
        }
        if (my < TOPBAR_H) {
            if (button == 0) {
                if (inRect(mx, my, closeX(), pillY(), btnW(), BTN_H)) {
                    pressedKey = 2;
                    if (autoSave && !save(true)) {
                        return true;
                    }
                    onClose.run();
                } else if (inRect(mx, my, saveX(), pillY(), btnW(), BTN_H)) {
                    pressedKey = 1;
                    save(false);
                } else if (inRect(mx, my, autoSaveX(), pillY(), AUTO_W, BTN_H)) {
                    pressedKey = 3;
                    autoSave = !autoSave;
                    autoSaveFailed = null;
                }
            }
            return true;
        }
        if (button == 0 && inArrow(mx, my)) {
            sidebarOpen = !sidebarOpen;
            search.blur();
            return true;
        }
        if (inSidebar(mx, my) && inSearch(mx, my)) {
            if (button == 0) {
                editor.commit();
                if (inSearchClear(mx, my)) {
                    search.clear();
                    search.focus(false);
                } else {
                    boolean extend = search.isFocused() && shiftDown;
                    search.focus(false);
                    search.setCaretAt(font, searchTextX() + search.scrollOffset(font, searchTextW()), mx, extend);
                }
            }
            return true;
        }
        search.blur();
        if (inSidebar(mx, my)) {
            if (my < listTop()) {
                return true;
            }
            if (button == 0 && inScrollbar(mx, my)) {
                float ty = thumbY();
                float th = thumbH();
                // Grab the thumb where pressed; a press on the bare track centres the thumb there.
                scrollGrab = my >= ty && my < ty + th ? (float) my - ty : th / 2f;
                mode = Mode.SCROLL;
                dragThumb((float) my);
                return true;
            }
            if (button == 0) {
                for (Row row : sidebarRows()) {
                    if (!row.contains(mx, my)) {
                        continue;
                    }
                    if (row.isHeader()) {
                        if (!search.query().isEmpty()) {
                            break;
                        }
                        String name = row.category().name();
                        if (!collapsed.remove(name)) {
                            collapsed.add(name);
                        }
                    } else {
                        mode = Mode.NEW_NODE;
                        dragType = row.type();
                    }
                    break;
                }
            }
            return true;
        }
        if (button == 1 || button == 2) {
            mode = Mode.PAN;
            return true;
        }
        if (button != 0) {
            return false;
        }
        return canvasPressed((float) mx, (float) my);
    }

    private boolean menuClicked(double mx, double my, int button) {
        menu.validate(graph);
        if (!menu.isOpen()) {
            return false;
        }
        boolean overCanvas = my > TOPBAR_H && mx > sidebarVisibleW();
        double wx = worldX((float) mx);
        double wy = worldY((float) my);
        if (button == 0 && overCanvas) {
            int row = menu.rowAt(wx, wy);
            if (row >= 0) {
                menu.select(row);
                menu.close();
                return true;
            }
            if (NodeLayout.fieldBox(menu.node(), menu.field()).contains(wx, wy)) {
                menu.close();
                return true;
            }
        }
        menu.close();
        return false;
    }

    private boolean scrollChoice(double mx, double my, double scrollY) {
        menu.validate(graph);
        double wx = worldX((float) mx);
        double wy = worldY((float) my);
        NodeData target = null;
        int field = -1;
        if (menu.isOpen() && menu.rowAt(wx, wy) >= 0) {
            target = menu.node();
            field = menu.field();
        } else {
            NodeData hit = nodeAt(wx, wy);
            int f = hit == null ? -1 : NodeLayout.fieldAt(hit, wx, wy);
            if (f >= 0 && hit.type.fields().get(f).isChoice()) {
                target = hit;
                field = f;
            }
        }
        if (target == null) {
            choiceScrollTarget = null;
            return false;
        }
        if (menu.isOpen() && !menu.isOpen(target, field)) {
            menu.close();
        }
        if (target != choiceScrollTarget || field != choiceScrollField) {
            choiceScrollTarget = target;
            choiceScrollField = field;
            choiceScrollAccum = 0;
        }
        choiceScrollAccum += scrollY;
        int steps = (int) choiceScrollAccum;
        choiceScrollAccum -= steps;
        if (steps != 0) {
            NodeType.Field declared = target.type.fields().get(field);
            int current = declared.clampChoice((Double) target.fields[field]);
            target.fields[field] = (double) declared.clampChoice(current - steps);
            menu.changed(target, field, current, declared.clampChoice(current - steps));
        }
        return true;
    }

    private boolean clickInActiveField(double mx, double my) {
        double wx = worldX((float) mx);
        double wy = worldY((float) my);
        for (NodeData n : graph.nodes()) {
            for (int i = 0; i < n.type.fields().size(); i++) {
                if (editor.isEditing(n, i)) {
                    NodeLayout.Box box = NodeLayout.fieldBox(n, i);
                    if (box.contains(wx, wy)) {
                        editor.setCaretAt(font, box, wx);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean canvasPressed(float mx, float my) {
        float wx = worldX(mx);
        float wy = worldY(my);
        boolean shift = shiftDown;
        List<NodeData> nodes = graph.nodes();
        for (int i = nodes.size() - 1; i >= 0; i--) {
            NodeData n = nodes.get(i);
            int out = NodeLayout.outputAt(n, wx, wy);
            if (out >= 0) {
                startWire(n.id, out, true);
                return true;
            }
            int in = NodeLayout.inputAt(n, wx, wy);
            if (in >= 0) {
                Connection existing = graph.connectionTo(n.id, in);
                if (existing != null) {

                    Wiring.disconnect(graph, existing);
                    startWire(existing.fromNode(), existing.fromPort(), true);
                } else {
                    startWire(n.id, in, false);
                }
                return true;
            }
        }
        NodeData hit = nodeAt(wx, wy);
        if (hit != null) {
            int field = NodeLayout.fieldAt(hit, wx, wy);
            if (field >= 0) {
                selection.clear();
                selection.add(hit.id);
                if (hit.type.fields().get(field).isChoice()) {
                    menu.open(hit, field);
                } else if (hit.type.fields().get(field).type() == PortType.BOOL) {
                    hit.fields[field] = !(Boolean) hit.fields[field];
                } else {
                    editor.begin(hit, field);
                }
                return true;
            }
            clickedNode = hit;
            clickedWasSelected = selection.contains(hit.id);
            if (shift) {
                if (!selection.remove(hit.id)) {
                    selection.add(hit.id);
                }
            } else if (!clickedWasSelected) {
                selection.clear();
                selection.add(hit.id);
            }
            if (selection.contains(hit.id)) {
                graph.bringToFront(hit);
                beginMove(wx, wy);
            }
            return true;
        }
        marqueeBase.clear();
        if (shift) {
            marqueeBase.addAll(selection);
        } else {
            selection.clear();
        }
        marqueeX = wx;
        marqueeY = wy;
        mode = Mode.MARQUEE;
        return true;
    }

    private void beginMove(float wx, float wy) {
        mode = Mode.MOVE;
        moved = false;
        moveStartX = wx;
        moveStartY = wy;
        moveOrigins.clear();
        for (int id : selection) {
            NodeData n = graph.node(id);
            if (n != null) {
                moveOrigins.put(id, new float[] {n.x, n.y});
            }
        }
    }

    private void startWire(int node, int port, boolean fromOutput) {
        mode = Mode.WIRE;
        wireNode = node;
        wirePort = port;
        wireFromOutput = fromOutput;
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        mouseX = (float) mx;
        mouseY = (float) my;
        if (toasts.isDragging()) {
            toasts.mouseDragged(mx);
            return true;
        }
        switch (mode) {
            case PAN -> {
                panX += (float) dx;
                panY += (float) dy;
            }
            case MOVE -> {
                float ddx = worldX((float) mx) - moveStartX;
                float ddy = worldY((float) my) - moveStartY;
                if (!moved && Math.abs(ddx) + Math.abs(ddy) < 2f / zoom) {
                    break;
                }
                moved = true;
                for (var e : moveOrigins.entrySet()) {
                    NodeData n = graph.node(e.getKey());
                    if (n != null) {
                        n.x = snap(e.getValue()[0] + ddx);
                        n.y = snap(e.getValue()[1] + ddy);
                    }
                }
            }
            case MARQUEE -> updateMarquee();
            case SCROLL -> dragThumb((float) my);
            default -> {
            }
        }
        return mode != Mode.NONE;
    }

    private void updateMarquee() {
        float x0 = Math.min(marqueeX, worldX(mouseX));
        float y0 = Math.min(marqueeY, worldY(mouseY));
        float x1 = Math.max(marqueeX, worldX(mouseX));
        float y1 = Math.max(marqueeY, worldY(mouseY));
        selection.clear();
        selection.addAll(marqueeBase);
        for (NodeData n : graph.nodes()) {
            if (NodeLayout.intersects(n, x0, y0, x1, y1)) {
                selection.add(n.id);
            }
        }
    }

    public boolean mouseReleased(double mx, double my, int button) {
        pressedKey = 0;
        if (toasts.mouseReleased(mx)) {
            return true;
        }
        float wx = worldX((float) mx);
        float wy = worldY((float) my);
        switch (mode) {
            case NEW_NODE -> {
                if (my > TOPBAR_H && mx > sidebarVisibleW() && graph.nodes().size() >= GraphCodec.MAX_NODES) {
                    toasts.error("Node limit reached", "A computer holds at most " + GraphCodec.MAX_NODES + " nodes");
                } else if (my > TOPBAR_H && mx > sidebarVisibleW()) {
                    NodeData placed = graph.add(dragType, snap(wx - NodeLayout.WIDTH / 2f), snap(wy - CELL / 2f));
                    selection.clear();
                    selection.add(placed.id);
                }
            }
            case WIRE -> finishWire(wx, wy);
            case MOVE -> {
                if (!moved && clickedNode != null && !shiftDown && clickedWasSelected) {
                    selection.clear();
                    selection.add(clickedNode.id);
                }
            }
            default -> {
            }
        }
        boolean was = mode != Mode.NONE;
        mode = Mode.NONE;
        dragType = null;
        clickedNode = null;
        return was;
    }

    private void finishWire(float wx, float wy) {
        List<NodeData> nodes = graph.nodes();
        for (int i = nodes.size() - 1; i >= 0; i--) {
            NodeData n = nodes.get(i);
            if (wireFromOutput) {
                int in = NodeLayout.inputAt(n, wx, wy);
                if (in >= 0) {
                    connect(wireNode, wirePort, n.id, in);
                    return;
                }
            } else {
                int out = NodeLayout.outputAt(n, wx, wy);
                if (out >= 0) {
                    connect(n.id, out, wireNode, wirePort);
                    return;
                }
            }
        }
    }

    /** Wires two ports, unless that would add a connection past the limit (replacing an input's wire is always fine). */
    private void connect(int fromNode, int fromPort, int toNode, int toPort) {
        if (graph.connections().size() >= GraphCodec.MAX_CONNECTIONS
                && graph.connectionTo(toNode, toPort) == null
                && Wiring.canConnect(graph, fromNode, fromPort, toNode, toPort)) {
            toasts.error("Connection limit reached",
                    "A computer holds at most " + GraphCodec.MAX_CONNECTIONS + " connections");
            return;
        }
        Wiring.connect(graph, fromNode, fromPort, toNode, toPort);
    }

    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (toasts.contains(mx, my)) {
            return true;
        }
        if (my < TOPBAR_H) {
            return false;
        }
        if (inSidebar(mx, my)) {
            float max = maxSidebarScroll();
            sidebarScroll = Math.max(0, Math.min(max, sidebarScroll - (float) scrollY * 16f));
            return true;
        }
        if (scrollChoice(mx, my, scrollY)) {
            return true;
        }
        menu.close();
        float next = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * (float) Math.pow(1.12, scrollY)));
        panX = (float) mx - (((float) mx - panX) * next / zoom);
        panY = (float) my - (((float) my - panY) * next / zoom);
        zoom = next;
        return true;
    }

    private boolean shiftDown;

    public boolean keyPressed(int key, int modifiers) {
        if (menu.isOpen() && key == KEY_ESCAPE) {
            menu.close();
            return true;
        }
        if (editor.isActive()) {
            return editor.keyPressed(key, modifiers, clipboard);
        }
        if (search.isFocused()) {
            return search.keyPressed(key, modifiers, clipboard);
        }
        if (key == KEY_DELETE || key == KEY_BACKSPACE) {
            if (!selection.isEmpty()) {
                deleteSelection();
                return true;
            }
        }
        if ((modifiers & (MOD_CTRL | MOD_SUPER)) != 0 && mode == Mode.NONE) {
            boolean shift = (modifiers & MOD_SHIFT) != 0;
            switch (key) {
                case KEY_C -> copySelection();
                case KEY_X -> {
                    if (copySelection()) {
                        deleteSelection();
                    }
                }
                case KEY_V -> {
                    if (!pasteHeld) {
                        pasteHeld = true;
                        paste();
                    }
                }
                case KEY_Z -> {
                    if (shift) {
                        redo();
                    } else {
                        undo();
                    }
                }
                case KEY_Y -> redo();
                case KEY_F -> {
                    sidebarOpen = true;
                    search.focus(true);
                }
                default -> {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    public void keyReleased(int key) {
        if (key == KEY_V) {
            pasteHeld = false;
        }
    }

    private void deleteSelection() {
        for (int id : new ArrayList<>(selection)) {
            NodeData n = graph.node(id);
            if (n != null) {
                graph.remove(n);
            }
        }
        selection.clear();
    }

    // ---- history -----------------------------------------------------------------------------

    private void checkpoint(byte[] encoded) {
        if (Arrays.equals(encoded, historyBase)) {
            return;
        }
        byte[] key = GraphCodec.encodeCanonical(graph);
        if (!Arrays.equals(key, historyKey)) {
            undoStack.push(historyBase);
            while (undoStack.size() > HISTORY_LIMIT) {
                undoStack.removeLast();
            }
            redoStack.clear();
            historyKey = key;
        }
        historyBase = encoded;
    }

    private void undo() {
        travel(undoStack, redoStack);
    }

    private void redo() {
        travel(redoStack, undoStack);
    }

    private void travel(java.util.ArrayDeque<byte[]> from, java.util.ArrayDeque<byte[]> to) {
        if (from.isEmpty()) {
            return;
        }
        Graph restored;
        try {
            restored = GraphCodec.decode(from.peek());
        } catch (IOException | RuntimeException e) {
            toasts.error("Couldn't restore that step");
            from.pop();
            return;
        }
        to.push(historyBase);
        while (to.size() > HISTORY_LIMIT) {
            to.removeLast();
        }
        historyBase = from.pop();
        graph = restored;
        historyKey = GraphCodec.encodeCanonical(graph);
        selection.clear();
    }

    // ---- clipboard ---------------------------------------------------------------------------

    private boolean copySelection() {
        if (selection.isEmpty()) {
            return false;
        }
        Graph sub = new Graph();
        Map<Integer, Integer> ids = new HashMap<>();
        for (NodeData n : graph.nodes()) {
            if (selection.contains(n.id)) {
                NodeData copy = sub.add(n.type, n.x, n.y);
                System.arraycopy(n.fields, 0, copy.fields, 0, n.fields.length);
                ids.put(n.id, copy.id);
            }
        }
        for (Connection conn : graph.connections()) {
            Integer from = ids.get(conn.fromNode());
            Integer to = ids.get(conn.toNode());
            if (from != null && to != null) {
                Wiring.connect(sub, from, conn.fromPort(), to, conn.toPort());
            }
        }
        clipboard.set(CLIPBOARD_PREFIX + java.util.Base64.getEncoder().encodeToString(GraphCodec.encode(sub)));
        lastPasted = null;
        pasteCount = 0;
        int count = sub.nodes().size();
        toasts.info("Copied " + count + (count == 1 ? " node" : " nodes"));
        return true;
    }

    private void paste() {
        String text = clipboard.get();
        Graph source;
        try {
            if (text == null || !text.strip().startsWith(CLIPBOARD_PREFIX)) {
                throw new IOException("Not a node clipboard");
            }
            String payload = text.strip().substring(CLIPBOARD_PREFIX.length());
            source = GraphCodec.decode(java.util.Base64.getDecoder().decode(payload));
        } catch (IOException | RuntimeException e) {
            toasts.warning("Nothing to paste", "The clipboard doesn't hold copied nodes");
            return;
        }
        if (source.nodes().isEmpty()) {
            return;
        }
        if (graph.nodes().size() + source.nodes().size() > GraphCodec.MAX_NODES) {
            toasts.error("Node limit reached", "A computer holds at most " + GraphCodec.MAX_NODES + " nodes");
            return;
        }
        pasteCount = text.equals(lastPasted) ? pasteCount + 1 : 1;
        lastPasted = text;
        float offset = CELL * pasteCount;

        selection.clear();
        Map<Integer, Integer> ids = new HashMap<>();
        for (NodeData n : source.nodes()) {
            NodeData placed = graph.add(n.type, snap(n.x + offset), snap(n.y + offset));
            System.arraycopy(n.fields, 0, placed.fields, 0, n.fields.length);
            ids.put(n.id, placed.id);
            selection.add(placed.id);
        }
        for (Connection conn : source.connections()) {
            Wiring.connect(graph, ids.get(conn.fromNode()), conn.fromPort(), ids.get(conn.toNode()), conn.toPort());
        }
    }

    public void setShiftDown(boolean down) {
        shiftDown = down;
    }

    public boolean charTyped(char c) {
        return editor.charTyped(c) || search.charTyped(c);
    }

    private void autoSaveIfDue(byte[] encoded) {
        if (!autoSave || !unsaved || mode != Mode.NONE || editor.isActive()
                || Arrays.equals(encoded, autoSaveFailed)
                || System.nanoTime() - lastAutoSaveNanos < AUTO_SAVE_INTERVAL_NANOS) {
            return;
        }
        lastAutoSaveNanos = System.nanoTime();
        if (save(true)) {
            unsaved = false;
        } else {
            autoSaveFailed = encoded;
        }
    }

    private boolean save(boolean auto) {
        editor.commit();
        if (graph.nodes().size() > GraphCodec.MAX_NODES) {
            toasts.error("Can't save: too many nodes",
                    graph.nodes().size() + " of " + GraphCodec.MAX_NODES + " allowed");
            return false;
        }
        if (graph.connections().size() > GraphCodec.MAX_CONNECTIONS) {
            toasts.error("Can't save: too many connections",
                    graph.connections().size() + " of " + GraphCodec.MAX_CONNECTIONS + " allowed");
            return false;
        }
        byte[] data = GraphCodec.encode(graph);
        if (data.length > GraphCodec.MAX_ENCODED_BYTES) {
            toasts.error("Can't save: graph too large",
                    (data.length / 1024) + " KiB of " + (GraphCodec.MAX_ENCODED_BYTES / 1024) + " KiB allowed");
            return false;
        }
        if (!Arrays.equals(data, savedState)) {
            onSave.accept(data);
            savedState = data;
        }
        if (!auto) {
            toasts.success("Saved", "Graph written to the computer");
        }
        return true;
    }
}

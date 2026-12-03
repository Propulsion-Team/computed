package dev.propulsionteam.computed.editor;

import static dev.propulsionteam.computed.editor.EditorTheme.*;

import java.util.ArrayList;
import java.util.List;

import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Font;
import io.github.humbleui.types.RRect;

public final class Toasts {
    public enum Type {
        SUCCESS(LED_GREEN),
        INFO(0xFF6FA4F0),
        WARNING(LED_AMBER),
        ERROR(0xFFE5606E);

        final int color;

        Type(int color) {
            this.color = color;
        }
    }

    public static final long DEFAULT_DURATION_MS = 4000;

    private static final int VISIBLE = 3;
    private static final float WIDTH = 160f;
    private static final float OFFSET = 10f;
    private static final float GAP = 6f;
    private static final float PAD = 6f;
    private static final float ICON = 10f;
    private static final float RADIUS = 4f;
    private static final float LINE_H = 10f;
    private static final float SCALE_STEP = 0.05f;
    private static final float SWIPE_THRESHOLD = 18f;
    private static final float SWIPE_VELOCITY = 0.11f;
    private static final float RATE = 11f;

    private static final class Toast {
        final long id;
        final Type type;
        final String title;
        final String description;
        final float naturalH;
        float remainingMs;

        float y;
        float x;
        float alpha;
        float scale = 1f;
        float height;
        float content = 1f;

        boolean removing;
        float exitY;
        float exitX;

        Toast(long id, Type type, String title, String description, long durationMs) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.description = description;
            this.remainingMs = durationMs;
            this.naturalH = description == null ? PAD * 2 + LINE_H : PAD * 2 + LINE_H * 2;
            this.height = naturalH;
            this.y = -naturalH;
        }
    }

    private final List<Toast> toasts = new ArrayList<>();
    private long nextId = 1;
    private boolean expanded;

    private Toast dragging;
    private float dragStartX;
    private long dragStartNanos;

    private float right;
    private float bottom;

    public synchronized long show(Type type, String title, String description, long durationMs) {
        Toast t = new Toast(nextId++, type, title, description, durationMs);
        toasts.add(0, t);
        return t.id;
    }

    public long success(String title) {
        return show(Type.SUCCESS, title, null, DEFAULT_DURATION_MS);
    }

    public long success(String title, String description) {
        return show(Type.SUCCESS, title, description, DEFAULT_DURATION_MS);
    }

    public long info(String title) {
        return show(Type.INFO, title, null, DEFAULT_DURATION_MS);
    }

    public long info(String title, String description) {
        return show(Type.INFO, title, description, DEFAULT_DURATION_MS);
    }

    public long warning(String title) {
        return show(Type.WARNING, title, null, DEFAULT_DURATION_MS);
    }

    public long warning(String title, String description) {
        return show(Type.WARNING, title, description, DEFAULT_DURATION_MS);
    }

    public long error(String title) {
        return show(Type.ERROR, title, null, DEFAULT_DURATION_MS);
    }

    public long error(String title, String description) {
        return show(Type.ERROR, title, description, DEFAULT_DURATION_MS);
    }

    public synchronized void dismiss(long id) {
        for (Toast t : toasts) {
            if (t.id == id) {
                remove(t, false);
                return;
            }
        }
    }

    public synchronized void dismissAll() {
        for (Toast t : toasts) {
            remove(t, false);
        }
    }

    private List<Toast> active() {
        List<Toast> out = new ArrayList<>();
        for (Toast t : toasts) {
            if (!t.removing) {
                out.add(t);
            }
        }
        return out;
    }

    private void remove(Toast t, boolean swiped) {
        if (t.removing) {
            return;
        }
        int index = active().indexOf(t);
        t.removing = true;
        if (swiped) {
            t.exitX = WIDTH + OFFSET + 20f;
            t.exitY = t.y;
        } else {
            // Front (or fanned-out) toasts drop by their own height; buried ones sink a little.
            t.exitX = t.x;
            t.exitY = t.y - t.height * (index == 0 || expanded ? 1f : 0.4f);
        }
        if (dragging == t) {
            dragging = null;
        }
    }

    // ---- input -------------------------------------------------------------------------------

    synchronized boolean contains(double mx, double my) {
        float top = Float.MAX_VALUE;
        float bot = -Float.MAX_VALUE;
        boolean any = false;
        for (Toast t : toasts) {
            if (t.removing || t.alpha < 0.05f) {
                continue;
            }
            float b = bottom - OFFSET - t.y;
            top = Math.min(top, b - t.height);
            bot = Math.max(bot, b);
            any = true;
        }
        float left = right - OFFSET - WIDTH;
        return any && mx >= left && mx < left + WIDTH && my >= top && my < bot;
    }

    synchronized boolean mouseClicked(double mx, double my) {
        if (!contains(mx, my)) {
            return false;
        }
        for (Toast t : active()) {
            float b = bottom - OFFSET - t.y;
            if (my >= b - t.height && my < b) {
                dragging = t;
                dragStartX = (float) mx;
                dragStartNanos = System.nanoTime();
                break;
            }
        }
        return true;
    }

    synchronized boolean isDragging() {
        return dragging != null;
    }

    synchronized void mouseDragged(double mx) {
        if (dragging != null) {
            float dx = (float) mx - dragStartX;
            dragging.x = dx > 0 ? dx : dx * 0.15f;
        }
    }

    synchronized boolean mouseReleased(double mx) {
        if (dragging == null) {
            return false;
        }
        Toast t = dragging;
        dragging = null;
        float dx = (float) mx - dragStartX;
        float elapsedMs = Math.max(1f, (System.nanoTime() - dragStartNanos) / 1.0e6f);
        if (dx >= SWIPE_THRESHOLD || (dx > 0 && dx / elapsedMs > SWIPE_VELOCITY)) {
            remove(t, true);
        }
        return true;
    }

    // ---- animation and drawing ---------------------------------------------------------------

    private static float approach(float v, float target, float k) {
        return v + (target - v) * k;
    }

    synchronized void paint(Canvas c, Draw d, Icons icons, Font titleFont, Font font, float right, float bottom,
            float mouseX, float mouseY, float dt) {
        this.right = right;
        this.bottom = bottom;
        expanded = dragging != null || contains(mouseX, mouseY);
        float k = 1f - (float) Math.exp(-RATE * dt);

        List<Toast> active = active();
        float frontH = active.isEmpty() ? 0f : active.get(0).naturalH;
        float before = 0f;
        for (int i = 0; i < active.size(); i++) {
            Toast t = active.get(i);
            if (!expanded && i < VISIBLE) {
                t.remainingMs -= dt * 1000f;
                if (t.remainingMs <= 0) {
                    remove(t, false);
                    continue;
                }
            }
            float ty;
            float ts;
            float th;
            float tc;
            if (expanded) {
                ty = before + i * GAP;
                ts = 1f;
                th = t.naturalH;
                tc = 1f;
            } else {
                ty = i * GAP;
                ts = 1f - i * SCALE_STEP;
                th = i == 0 ? t.naturalH : frontH;
                tc = i == 0 ? 1f : 0f;
            }
            before += t.naturalH;
            t.y = approach(t.y, ty, k);
            t.scale = approach(t.scale, ts, k);
            t.height = approach(t.height, th, k);
            t.content = approach(t.content, tc, k);
            t.alpha = approach(t.alpha, i < VISIBLE ? 1f : 0f, k);
            if (t != dragging) {
                t.x = approach(t.x, 0f, k);
            }
        }
        for (Toast t : toasts) {
            if (t.removing) {
                t.y = approach(t.y, t.exitY, k);
                t.x = approach(t.x, t.exitX, k);
                t.alpha = approach(t.alpha, 0f, Math.min(1f, k * 1.6f));
            }
        }
        toasts.removeIf(t -> t.removing && t.alpha < 0.02f);

        for (int i = toasts.size() - 1; i >= 0; i--) {
            drawToast(c, d, icons, titleFont, font, toasts.get(i));
        }
    }

    private void drawToast(Canvas c, Draw d, Icons icons, Font titleFont, Font font, Toast t) {
        float a = Math.max(0f, Math.min(1f, t.alpha));
        if (a < 0.01f) {
            return;
        }
        float w = WIDTH;
        float h = t.height;
        float x = right - OFFSET - w + t.x;
        float top = bottom - OFFSET - t.y - h;

        c.save();
        c.translate(x + w / 2f, top + h / 2f);
        c.scale(t.scale, t.scale);
        c.translate(-(x + w / 2f), -(top + h / 2f));

        d.shadow(c, x, top + 2f, w, h, RADIUS, Draw.withAlpha(0x99000000, a));
        d.gradientRRect(c, x, top, w, h, RADIUS,
                new int[] {Draw.withAlpha(NODE_FACE_TOP, a), Draw.withAlpha(NODE_FACE_BOTTOM, a)}, null);
        d.hairlineRRect(c, x, top, w, h, RADIUS, Draw.withAlpha(0x99000000, a));
        d.line(c, x + RADIUS, top + 0.6f, x + w - RADIUS, top + 0.6f, Draw.withAlpha(0x26FFFFFF, a), 0.5f, true);

        float ca = a * Math.max(0f, Math.min(1f, t.content));
        if (ca > 0.01f) {
            c.save();
            c.clipRRect(RRect.makeXYWH(x, top, w, h, RADIUS), true);
            float titleCy = t.description == null ? top + h / 2f : top + PAD + LINE_H / 2f;
            float tx = x + PAD + ICON + 5f;
            float maxW = x + w - PAD - tx;

            d.shadow(c, x + PAD + 1f, titleCy - ICON / 2f + 1f, ICON - 2f, ICON - 2f, ICON / 2f,
                    Draw.withAlpha(t.type.color, 0.35f * ca));
            d.paint.reset();
            d.paint.setAntiAlias(true);
            d.paint.setColor(Draw.withAlpha(t.type.color, ca));
            icons.toast(c, d.paint, t.type, x + PAD, titleCy - ICON / 2f, ICON);

            d.text(c, ellipsize(t.title, titleFont, maxW), titleFont, tx, titleCy, Draw.withAlpha(TEXT, ca), false);
            if (t.description != null) {
                d.text(c, ellipsize(t.description, font, maxW), font, tx, titleCy + LINE_H,
                        Draw.withAlpha(TEXT_DIM, ca), false);
            }
            c.restore();
        }
        c.restore();
    }

    private static String ellipsize(String text, Font font, float maxW) {
        if (font.measureTextWidth(text) <= maxW) {
            return text;
        }
        String dots = "...";
        int end = text.length();
        while (end > 0 && font.measureTextWidth(text.substring(0, end) + dots) > maxW) {
            end--;
        }
        return text.substring(0, end).stripTrailing() + dots;
    }
}

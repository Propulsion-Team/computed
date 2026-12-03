package dev.propulsionteam.computed.editor;

import java.util.EnumMap;
import java.util.Map;

import dev.propulsionteam.computed.graph.Category;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.Path;

/** Material-style 24x24 vector icons, parsed once from SVG path data. */
final class Icons implements AutoCloseable {
    private static final String SAVE = "M9,18L3,12L9,6l1.4,1.4L6.8,11H19V7h2v6H6.8l3.6,3.6L9,18Z";
    private static final String CLOSE = "M11.4,16L14,13.4L16.6,16L18,14.6L15.4,12L18,9.4L16.6,8L14,10.6L11.4,8L10,9.4L12.6,12L10,14.6L11.4,16ZM9,20q-0.47,0-0.9-0.21Q7.68,19.58 7.4,19.2L2,12L7.4,4.8Q7.68,4.42 8.1,4.21Q8.53,4 9,4H20q0.83,0 1.41,0.59Q22,5.18 22,6V18q0,0.82-0.59,1.41T20,20H9ZM4.5,12L9,18H20V6H9L4.5,12Zm10,0Z";
    private static final String CONSTANTS = "M6,20l1-4H3l0.5-2h4l1-4h-4L5,8H9l1-4h2L11,8h4l1-4h2L17,8h4l-0.5,2h-4l-1,4h4L19,16H15l-1,4H12l1-4H9L8,20H6Zm3.5-6h4l1-4h-4l-1,4Z";
    private static final String DISPLAYS = "M5,21q-0.83,0-1.41-0.59T3,19V5Q3,4.17 3.59,3.59T5,3H19q0.83,0 1.41,0.59T21,5V19q0,0.82-0.59,1.41T19,21H5Zm0-2H19V7H5V19Zm3.34-3.11Q6.73,14.78 6,13q0.73-1.78 2.34-2.89T12,9t3.66,1.11Q17.28,11.23 18,13q-0.72,1.78-2.34,2.89T12,17T8.34,15.89Zm6.21-1.05q1.15-0.66 1.8-1.84q-0.65-1.18-1.8-1.84T12,10.5T9.45,11.16T7.65,13q0.65,1.17 1.8,1.84T12,15.5t2.55-0.66ZM12,13Zm1.06,1.06Q13.5,13.63 13.5,13t-0.44-1.06T12,11.5t-1.06,0.44T10.5,13t0.44,1.06T12,14.5t1.06-0.44Z";
    private static final String LOGIC = "M15,20V18H11V13H9v2H2V9H9v2h2V6h4V4h7v6H15V8H13v8h2V14h7v6H15Zm2-2h3V16H17v2ZM4,13H7V11H4v2ZM17,8h3V6H17V8Zm0,10V16v2ZM7,13V11v2ZM17,8V6V8Z";
    private static final String MATH = "M8,18H9.5V16h2V14.5h-2v-2H8v2H6V16H8v2Zm5-0.75h5v-1.5H13v1.5Zm0-2.5h5v-1.5H13v1.5Zm1.1-3.8l1.4-1.4l1.4,1.4L17.95,9.9l-1.4-1.45l1.4-1.4L16.9,6L15.5,7.4L14.1,6L13.05,7.05l1.4,1.4L13.05,9.9l1.05,1.05ZM6.25,9.2h5V7.7h-5V9.2ZM5,21q-0.83,0-1.41-0.59T3,19V5Q3,4.17 3.59,3.59T5,3H19q0.83,0 1.41,0.59T21,5V19q0,0.82-0.59,1.41T19,21H5Zm0-2H19V5H5V19ZM5,5V19V5Z";

    private final Path save = Path.makeFromSVGString(SAVE);
    private final Path close = Path.makeFromSVGString(CLOSE);
    private final Map<Category, Path> categories = new EnumMap<>(Category.class);

    Icons() {
        categories.put(Category.CONSTANTS, Path.makeFromSVGString(CONSTANTS));
        categories.put(Category.DISPLAYS, Path.makeFromSVGString(DISPLAYS));
        categories.put(Category.LOGIC, Path.makeFromSVGString(LOGIC));
        categories.put(Category.MATH, Path.makeFromSVGString(MATH));
    }

    void save(Canvas c, Paint paint, float x, float y, float size) {
        draw(c, save, paint, x, y, size);
    }

    void close(Canvas c, Paint paint, float x, float y, float size) {
        draw(c, close, paint, x, y, size);
    }

    void category(Canvas c, Paint paint, Category cat, float x, float y, float size) {
        draw(c, categories.get(cat), paint, x, y, size);
    }

    private static void draw(Canvas c, Path path, Paint paint, float x, float y, float size) {
        c.save();
        c.translate(x, y);
        float s = size / 24f;
        c.scale(s, s);
        c.drawPath(path, paint);
        c.restore();
    }

    @Override
    public void close() {
        save.close();
        close.close();
        categories.values().forEach(Path::close);
    }
}

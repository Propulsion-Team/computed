package dev.propulsionteam.computed.editor;

import java.util.EnumMap;
import java.util.Map;

import dev.propulsionteam.computed.graph.Category;
import io.github.humbleui.skija.Canvas;
import io.github.humbleui.skija.Paint;
import io.github.humbleui.skija.Path;

final class Icons implements AutoCloseable {
    private static final String SAVE = "M9,18L3,12L9,6l1.4,1.4L6.8,11H19V7h2v6H6.8l3.6,3.6L9,18Z";
    private static final String CLOSE = "M11.4,16L14,13.4L16.6,16L18,14.6L15.4,12L18,9.4L16.6,8L14,10.6L11.4,8L10,9.4L12.6,12L10,14.6L11.4,16ZM9,20q-0.47,0-0.9-0.21Q7.68,19.58 7.4,19.2L2,12L7.4,4.8Q7.68,4.42 8.1,4.21Q8.53,4 9,4H20q0.83,0 1.41,0.59Q22,5.18 22,6V18q0,0.82-0.59,1.41T20,20H9ZM4.5,12L9,18H20V6H9L4.5,12Zm10,0Z";
    private static final String CONSTANTS = "M6,20l1-4H3l0.5-2h4l1-4h-4L5,8H9l1-4h2L11,8h4l1-4h2L17,8h4l-0.5,2h-4l-1,4h4L19,16H15l-1,4H12l1-4H9L8,20H6Zm3.5-6h4l1-4h-4l-1,4Z";
    private static final String DISPLAYS = "M5,21q-0.83,0-1.41-0.59T3,19V5Q3,4.17 3.59,3.59T5,3H19q0.83,0 1.41,0.59T21,5V19q0,0.82-0.59,1.41T19,21H5Zm0-2H19V7H5V19Zm3.34-3.11Q6.73,14.78 6,13q0.73-1.78 2.34-2.89T12,9t3.66,1.11Q17.28,11.23 18,13q-0.72,1.78-2.34,2.89T12,17T8.34,15.89Zm6.21-1.05q1.15-0.66 1.8-1.84q-0.65-1.18-1.8-1.84T12,10.5T9.45,11.16T7.65,13q0.65,1.17 1.8,1.84T12,15.5t2.55-0.66ZM12,13Zm1.06,1.06Q13.5,13.63 13.5,13t-0.44-1.06T12,11.5t-1.06,0.44T10.5,13t0.44,1.06T12,14.5t1.06-0.44Z";
    private static final String LOGIC = "M15,20V18H11V13H9v2H2V9H9v2h2V6h4V4h7v6H15V8H13v8h2V14h7v6H15Zm2-2h3V16H17v2ZM4,13H7V11H4v2ZM17,8h3V6H17V8Zm0,10V16v2ZM7,13V11v2ZM17,8V6V8Z";
    private static final String MATH = "M8,18H9.5V16h2V14.5h-2v-2H8v2H6V16H8v2Zm5-0.75h5v-1.5H13v1.5Zm0-2.5h5v-1.5H13v1.5Zm1.1-3.8l1.4-1.4l1.4,1.4L17.95,9.9l-1.4-1.45l1.4-1.4L16.9,6L15.5,7.4L14.1,6L13.05,7.05l1.4,1.4L13.05,9.9l1.05,1.05ZM6.25,9.2h5V7.7h-5V9.2ZM5,21q-0.83,0-1.41-0.59T3,19V5Q3,4.17 3.59,3.59T5,3H19q0.83,0 1.41,0.59T21,5V19q0,0.82-0.59,1.41T19,21H5Zm0-2H19V5H5V19ZM5,5V19V5Z";
    private static final String REDSTONE = "M11.3,20l5-9.75H12.8V4l-5,9.75h3.5V20ZM12,22q-2.07,0-3.9-0.79q-1.82-0.79-3.17-2.14Q3.58,17.73 2.79,15.9T2,12Q2,9.92 2.79,8.1Q3.58,6.27 4.93,4.93Q6.28,3.57 8.1,2.79Q9.93,2 12,2t3.9,0.79t3.17,2.14q1.35,1.35 2.14,3.17Q22,9.92 22,12t-0.79,3.9t-2.14,3.17q-1.35,1.35-3.17,2.14T12,22Zm0-10Zm5.66,5.66Q20,15.33 20,12q0-3.33-2.34-5.66T12,4Q8.68,4 6.34,6.34T4,12t2.34,5.66T12,20t5.66-2.34Z";
    private static final String SUCCESS = "M10.6,16.6l7.05-7.05l-1.4-1.4L10.6,13.8L7.75,10.95l-1.4,1.4L10.6,16.6ZM12,22q-2.07,0-3.9-0.79q-1.82-0.79-3.17-2.14Q3.58,17.73 2.79,15.9T2,12Q2,9.92 2.79,8.1Q3.58,6.27 4.93,4.93Q6.28,3.57 8.1,2.79Q9.93,2 12,2t3.9,0.79t3.17,2.14q1.35,1.35 2.14,3.17Q22,9.92 22,12t-0.79,3.9t-2.14,3.17q-1.35,1.35-3.17,2.14T12,22Zm0-2q3.35,0 5.68-2.32T20,12T17.68,6.32T12,4T6.33,6.32T4,12t2.33,5.68T12,20Zm0-8Z";
    private static final String INFO = "M11,17h2V11H11v6Zm1.71-8.29Q13,8.42 13,8q0-0.43-0.29-0.71T12,7T11.29,7.29T11,8q0,0.42 0.29,0.71T12,9t0.71-0.29ZM12,22q-2.07,0-3.9-0.79q-1.82-0.79-3.17-2.14Q3.58,17.73 2.79,15.9T2,12Q2,9.92 2.79,8.1Q3.58,6.27 4.93,4.93Q6.28,3.57 8.1,2.79Q9.93,2 12,2t3.9,0.79t3.17,2.14q1.35,1.35 2.14,3.17Q22,9.92 22,12t-0.79,3.9t-2.14,3.17q-1.35,1.35-3.17,2.14T12,22Zm0-2q3.35,0 5.68-2.32T20,12T17.68,6.32T12,4T6.33,6.32T4,12t2.33,5.68T12,20Zm0-8Z";
    private static final String WARNING = "M1,21L12,2L23,21H1Zm3.45-2h15.1L12,6L4.45,19Zm8.26-1.29Q13,17.43 13,17t-0.29-0.71T12,16t-0.71,0.29T11,17t0.29,0.71T12,18t0.71-0.29ZM11,15h2V10H11v5Zm1-2.5Z";
    private static final String ERROR = "M12.71,16.71Q13,16.43 13,16t-0.29-0.71T12,15t-0.71,0.29T11,16t0.29,0.71T12,17t0.71-0.29ZM11,13h2V7H11v6Zm1,9q-2.07,0-3.9-0.79q-1.82-0.79-3.17-2.14Q3.58,17.73 2.79,15.9T2,12Q2,9.92 2.79,8.1Q3.58,6.27 4.93,4.93Q6.28,3.57 8.1,2.79Q9.93,2 12,2t3.9,0.79t3.17,2.14q1.35,1.35 2.14,3.17Q22,9.92 22,12t-0.79,3.9t-2.14,3.17q-1.35,1.35-3.17,2.14T12,22Zm0-2q3.35,0 5.68-2.32T20,12T17.68,6.32T12,4T6.33,6.32T4,12t2.33,5.68T12,20Zm0-8Z";
    private static final String NODES = "M3,22V15H6V11h5V9H8V2h8V9H13v2h5v4h3v7H13V15h3V13H8v2h3v7H3ZM10,7h4V4H10V7ZM5,20H9V17H5v3Zm10,0h4V17H15v3ZM12,7ZM9,17Zm6,0Z";
    private static final String SIZE = "M12,21q-3.78,0-6.39-1.16Q3,18.68 3,17V7Q3,5.35 5.64,4.17T12,3t6.36,1.17T21,7V17q0,1.68-2.61,2.84Q15.78,21 12,21ZM12,9.02q2.23,0 4.48-0.64T19,7.02Q18.73,6.3 16.49,5.65T12,5Q9.73,5 7.54,5.64T5,7.02Q5.35,7.77 7.54,8.4T12,9.02ZM12,14q1.05,0 2.03-0.1t1.86-0.29t1.67-0.46q0.79-0.27 1.44-0.63v-3q-0.65,0.35-1.44,0.63q-0.79,0.28-1.67,0.46T14.03,10.9T12,11T9.95,10.9T8.06,10.61Q7.18,10.43 6.4,10.15Q5.63,9.88 5,9.52v3q0.63,0.35 1.4,0.63q0.78,0.28 1.66,0.46T9.95,13.9T12,14Zm0,5q1.15,0 2.34-0.18t2.19-0.46t1.67-0.65q0.68-0.36 0.8-0.74V14.53q-0.65,0.35-1.44,0.63q-0.79,0.27-1.67,0.46T14.03,15.9T12,16T9.95,15.9T8.06,15.61Q7.18,15.43 6.4,15.15T5,14.53V17q0.13,0.38 0.79,0.73t1.66,0.64t2.2,0.46T12,19Z";

    private final Path save = Path.makeFromSVGString(SAVE);
    private final Path close = Path.makeFromSVGString(CLOSE);
    private final Path nodes = Path.makeFromSVGString(NODES);
    private static final String SEARCH = "M19.6,21l-6.3-6.3q-0.75,0.6-1.72,0.95T9.5,16q-2.72,0-4.61-1.89Q3,12.23 3,9.5Q3,6.77 4.89,4.89T9.5,3t4.61,1.89T16,9.5q0,1.1-0.35,2.07T14.7,13.3L21,19.6L19.6,21ZM9.5,14q1.88,0 3.19-1.31T14,9.5T12.69,6.31T9.5,5T6.31,6.31T5,9.5t1.31,3.19T9.5,14Z";

    private final Path size = Path.makeFromSVGString(SIZE);
    private static final String AUTOSAVE = "M5,19V5V7.85v2.23q0-0.05 0-0.06T5,10t0,2.04t0,4.94Q5,17.5 5,18t0,1Zm0,2q-0.83,0-1.41-0.59T3,19V5Q3,4.17 3.59,3.59T5,3H17l4,4v3.67q-0.47-0.22-0.97-0.38T19,10.07V7.85L16.15,5H5V19h6.3q0.18,0.55 0.41,1.05T12.28,21H5Zm6.05-3.15q-0.03-0.23-0.04-0.44T11,16.98q0-1.35 0.5-2.6t1.45-2.23q-0.22-0.07-0.46-0.11T12,12q-1.25,0-2.13,0.88T9,15q0,0.97 0.56,1.76t1.49,1.09Zm3.41,2.69Q13,19.08 13,17t1.46-3.54T18,12t3.54,1.46Q23,14.93 23,17t-1.46,3.54T18,22q-2.07,0-3.54-1.46ZM18.5,16.8V14h-1v3.2l2.18,2.18l0.7-0.7L18.5,16.8ZM6,10h9V6H6v4Z";

    private final Path search = Path.makeFromSVGString(SEARCH);
    private final Path autosave = Path.makeFromSVGString(AUTOSAVE);
    private final Map<Category, Path> categories = new EnumMap<>(Category.class);
    private final Map<Toasts.Type, Path> toastIcons = new EnumMap<>(Toasts.Type.class);

    Icons() {
        categories.put(Category.CONSTANTS, Path.makeFromSVGString(CONSTANTS));
        categories.put(Category.DISPLAYS, Path.makeFromSVGString(DISPLAYS));
        categories.put(Category.LOGIC, Path.makeFromSVGString(LOGIC));
        categories.put(Category.MATH, Path.makeFromSVGString(MATH));
        categories.put(Category.REDSTONE, Path.makeFromSVGString(REDSTONE));
        toastIcons.put(Toasts.Type.SUCCESS, Path.makeFromSVGString(SUCCESS));
        toastIcons.put(Toasts.Type.INFO, Path.makeFromSVGString(INFO));
        toastIcons.put(Toasts.Type.WARNING, Path.makeFromSVGString(WARNING));
        toastIcons.put(Toasts.Type.ERROR, Path.makeFromSVGString(ERROR));
    }

    void save(Canvas c, Paint paint, float x, float y, float size) {
        draw(c, save, paint, x, y, size);
    }

    void close(Canvas c, Paint paint, float x, float y, float size) {
        draw(c, close, paint, x, y, size);
    }

    void nodes(Canvas c, Paint paint, float x, float y, float s) {
        draw(c, nodes, paint, x, y, s);
    }

    void size(Canvas c, Paint paint, float x, float y, float s) {
        draw(c, size, paint, x, y, s);
    }

    void search(Canvas c, Paint paint, float x, float y, float s) {
        draw(c, search, paint, x, y, s);
    }

    void autosave(Canvas c, Paint paint, float x, float y, float s) {
        draw(c, autosave, paint, x, y, s);
    }

    void category(Canvas c, Paint paint, Category cat, float x, float y, float size) {
        draw(c, categories.get(cat), paint, x, y, size);
    }

    void toast(Canvas c, Paint paint, Toasts.Type type, float x, float y, float size) {
        draw(c, toastIcons.get(type), paint, x, y, size);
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
        nodes.close();
        size.close();
        search.close();
        autosave.close();
        categories.values().forEach(Path::close);
        toastIcons.values().forEach(Path::close);
    }
}

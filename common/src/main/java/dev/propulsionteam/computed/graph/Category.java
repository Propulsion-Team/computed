package dev.propulsionteam.computed.graph;

public enum Category {
    CONSTANTS("Constants", 0xFF5A6B7A),
    LOGIC("Logic", 0xFF7A4FA3),
    MATH("Math", 0xFF2F6DA3),
    REDSTONE("Redstone", 0xFFA33A3A),
    DISPLAYS("Displays", 0xFF3F8A4F);

    private final String title;
    private final int color;

    Category(String title, int color) {
        this.title = title;
        this.color = color;
    }

    public String title() {
        return title;
    }

    public int color() {
        return color;
    }
}

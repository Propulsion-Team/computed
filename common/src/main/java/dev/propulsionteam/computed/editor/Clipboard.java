package dev.propulsionteam.computed.editor;

public interface Clipboard {
    String get();

    void set(String text);

    static Clipboard inMemory() {
        return new Clipboard() {
            private String text = "";

            @Override
            public String get() {
                return text;
            }

            @Override
            public void set(String text) {
                this.text = text;
            }
        };
    }
}

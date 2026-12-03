package dev.propulsionteam.computed.client.editor;

import dev.propulsionteam.computed.client.skia.SkiaFonts;
import dev.propulsionteam.computed.client.skia.SkiaLayer;
import dev.propulsionteam.computed.editor.Clipboard;
import dev.propulsionteam.computed.editor.EditorCore;
import io.github.humbleui.skija.Font;
import io.github.humbleui.skija.Typeface;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ComputerEditorScreen extends Screen {
    private SkiaLayer layer;
    private Typeface typeface;
    private Font font;
    private Font titleFont;
    private EditorCore core;

    private final byte[] graphData;
    private final Consumer<byte[]> onSave;

    public ComputerEditorScreen(byte[] graphData, Consumer<byte[]> onSave) {
        super(Component.translatable("block.computed.computer"));
        this.graphData = graphData;
        this.onSave = onSave;
    }

    @Override
    protected void init() {
        if (layer == null) {
            layer = new SkiaLayer();
            typeface = SkiaFonts.loadTypeface();
            font = SkiaFonts.create(typeface, 7.5f);
            titleFont = SkiaFonts.create(typeface, 8.5f);
            core = new EditorCore(font, titleFont, graphData, onSave, this::onClose);
            core.setClipboard(new Clipboard() {
                @Override
                public String get() {
                    return Minecraft.getInstance().keyboardHandler.getClipboard();
                }

                @Override
                public void set(String text) {
                    Minecraft.getInstance().keyboardHandler.setClipboard(text);
                }
            });
        }
        core.setSize(width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (layer == null) {
            return;
        }
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        layer.resize(Math.round(width * scale), Math.round(height * scale));
        layer.paint(canvas -> {
            canvas.scale(scale, scale);
            core.paint(canvas, mouseX, mouseY);
        });
        layer.blit(graphics, width, height);
    }

    @Override
    public void removed() {
        if (core != null) {
            core.close();
            core = null;
        }
        if (layer != null) {
            layer.close();
            layer = null;
        }
        if (font != null) {
            font.close();
            titleFont.close();
            font = null;
            titleFont = null;
        }
        if (typeface != null) {
            typeface.close();
            typeface = null;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        core.setShiftDown(hasShiftDown());
        return core.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return core.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        core.setShiftDown(hasShiftDown());
        return core.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        return core.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        return core.keyPressed(key, modifiers) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        core.keyReleased(key);
        return super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return core.charTyped(codePoint) || super.charTyped(codePoint, modifiers);
    }
}

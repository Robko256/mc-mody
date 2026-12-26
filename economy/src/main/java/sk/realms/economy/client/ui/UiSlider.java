package sk.realms.economy.client.ui;

import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Jazdec spoločného vzhľadu: plochá koľajnica, výplň vo farbe miesta a biely úchyt. Hodnota sa hlási pri každom pohybe, uloží ju až tlačidlo okna. */
public class UiSlider extends AbstractWidget {
    private final long min, max, step;
    private final LongConsumer moved;
    private final IntSupplier color;
    private long value;

    public UiSlider(int x, int y, int w, Component name, long min, long max, long step, long value, IntSupplier color, LongConsumer moved) {
        super(x, y, w, 14, name);
        this.min = min;
        this.max = max;
        this.step = step;
        this.moved = moved;
        this.color = color;
        this.value = value;
    }

    /** Kde na koľajnici (0–1) leží hodnota; nad koncom stupnice ostane úchyt na konci. */
    public static double at(long v, long min, long max) { return Math.max(0, Math.min(1, (v - min) / (double) (max - min))); }

    private void set(double part) {
        long v = min + Math.round(Math.max(0, Math.min(1, part)) * (max - min) / step) * step;
        if (v == value) return;
        value = v;
        moved.accept(v);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int x = getX(), y = getY() + 5, at = x + (int) Math.round(at(value, min, max) * (getWidth() - 3));
        g.fill(x, y, x + getWidth(), y + 5, Ui.tone(Ui.RAIL));
        g.fill(x, y, at, y + 5, color.getAsInt());
        g.fill(at, y - 3, at + 3, y + 8, isHoveredOrFocused() ? 0xFFFFFFFF : Ui.INK);
    }

    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { set((event.x() - getX() - 1) / (getWidth() - 3)); }

    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { set((event.x() - getX() - 1) / (getWidth() - 3)); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isFocused() || !event.isLeft() && !event.isRight()) return false;
        set(at(value + (event.isLeft() ? -step : step), min, max));
        return true;
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}

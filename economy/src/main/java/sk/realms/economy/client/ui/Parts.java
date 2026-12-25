package sk.realms.economy.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Drobné časti okien v štýle „Čistá tma“ navyše k {@link Ui}: voľby v rade, posuvník, hlavné tlačidlo a krivka. */
public final class Parts {
    private static final int TRACK = 0x2CFFFFFF;

    private Parts() {
    }

    public static int tone(long v) { return v > 0 ? Ui.GREEN : v < 0 ? Ui.RED : Ui.INK_SOFT; }

    /** Hlavné tlačidlo; jedno na obrazovku. */
    public static void button(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int w, boolean active, boolean hot) {
        g.fill(x, y, x + w, y + 18, active ? hot ? 0xFFFFFFFF : Ui.INK : TRACK);
        String s = Ui.fit(font, text.getString(), w - 8, Ui.BOLD);
        g.text(font, Ui.in(Ui.BOLD, s), x + (w - Ui.width(font, s, Ui.BOLD)) / 2, y + 5, active ? Ui.OUTLINE : Ui.INK_DISABLED, false);
    }

    /** Voľba v rade: vybraná je biela s červenou linkou. Vráti šírku. */
    public static int choice(GuiGraphicsExtractor g, Font font, Component text, int x, int y, boolean on, boolean hot, int accent) {
        int w = Ui.width(font, text.getString(), on ? Ui.BOLD : Ui.BODY);
        g.text(font, Ui.in(on ? Ui.BOLD : Ui.BODY, text), x, y, on || hot ? Ui.INK : Ui.INK_SOFT, false);
        if (on) g.fill(x, y + 12, x + w, y + 13, accent);
        return w;
    }

    public static void bar(GuiGraphicsExtractor g, int x0, int x1, int y, double part, int color) {
        g.fill(x0, y, x1, y + 3, TRACK);
        g.fill(x0, y, x0 + (int) Math.round((x1 - x0) * Math.max(0, Math.min(1, part))), y + 3, color);
    }

    /** Posuvník; {@code part} 0 až 1. */
    public static void slider(GuiGraphicsExtractor g, int x0, int x1, int y, double part) {
        int k = x0 + (int) Math.round((x1 - x0 - 4) * Math.max(0, Math.min(1, part)));
        g.fill(x0, y, x1, y + 2, TRACK);
        g.fill(x0, y, k, y + 2, Ui.INK);
        g.fill(k, y - 5, k + 4, y + 7, Ui.INK);
    }

    /** Čiara vývoja s nulovou osou, keď hodnoty prechádzajú cez nulu. */
    public static void line(GuiGraphicsExtractor g, java.util.List<Long> v, int x0, int y0, int x1, int y1, int color) {
        if (v.isEmpty()) return;
        long lo = Math.min(0, v.stream().mapToLong(Long::longValue).min().orElse(0)), hi = Math.max(0, v.stream().mapToLong(Long::longValue).max().orElse(0));
        curve(g, v, x0, y0, x1, y1, lo, hi, color);
        Ui.rule(g, x0, x1, y0 + (int) (hi * (y1 - y0) / Math.max(1, hi - lo)));
    }

    public static void curve(GuiGraphicsExtractor g, java.util.List<Long> v, int x0, int y0, int x1, int y1, long lo, long hi, int color) {
        int px = -1, py = 0;
        for (int i = 0; i < v.size(); i++) {
            int x = v.size() == 1 ? x1 - 3 : x0 + i * (x1 - x0 - 3) / (v.size() - 1), y = y0 + (int) ((hi - v.get(i)) * (y1 - y0) / Math.max(1, hi - lo));
            if (px >= 0) Ui.segment(g, px, py, x, y, color);
            px = x;
            py = y;
        }
        if (px >= 0) g.fill(px - 1, py - 1, px + 3, py + 3, color);
    }
}

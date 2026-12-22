package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import sk.realms.economy.client.ui.Ui;

/** Rytiny na titulke novín podľa druhu správy; všetko sú len obdĺžniky v troch hnedých. */
final class Engraving {
    private static final int SKY = 0xFFDDD2B6, HATCH = 0xFFCFC2A2, LAND = 0xFFB79A6A, MID = 0xFF6A4A2C, DARK = 0xFF4A3218, BLACK = 0xFF2A1D10, LIGHT = 0xFFEDE4CC, SUN = 0xFFEFD48A;

    private final GuiGraphicsExtractor g;
    private final int x0, y0, x1, y1;

    private Engraving(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.g = g;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
    }

    static void draw(GuiGraphicsExtractor g, String type, String topic, int x0, int y0, int x1, int y1) {
        Engraving e = new Engraving(g, x0, y0, x1, y1);
        e.paper();
        if (type.equals("event.drought")) e.field();
        else if (type.contains("fire")) e.fire();
        else if (type.contains("feast")) e.feast();
        else if (type.contains("vein")) e.mine();
        else if (type.startsWith("npc_bank") || type.startsWith("bank") || type.startsWith("rate") || type.startsWith("loan") || type.startsWith("fate_bank")) e.bank();
        else if (type.startsWith("magnate") || type.startsWith("takeover")) e.magnate();
        else if (type.startsWith("price") || type.startsWith("event") || topic.equals("market")) e.market();
        else if (topic.equals("exchange")) e.chart(!type.contains("crisis") && !type.contains("bankrupt") && !type.contains("loss") && !type.contains("distress") && !type.endsWith("_down"));
        else e.town();
    }

    private void f(int ax, int ay, int bx, int by, int c) { g.fill(x0 + ax, y0 + ay, x0 + bx, y0 + by, c); }

    private int w() { return x1 - x0; }
    private int h() { return y1 - y0; }

    private void paper() {
        g.fill(x0, y0, x1, y1, Ui.INK);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, SKY);
        for (int y = 3; y < h() - 22; y += 3) f(1, y, w() - 1, y + 1, HATCH);
    }

    private void land() { f(1, h() - 14, w() - 1, h() - 1, LAND); for (int i = 0; i < 12; i++) f(5 + i * 15 % (w() - 14), h() - 11 + i * 5 % 9, 12 + i * 15 % (w() - 14), h() - 10 + i * 5 % 9, MID); }

    /** Slnko nad vyschnutým poľom, vľavo mlyn. */
    private void field() {
        int cx = w() - 40, cy = 17;
        for (int i = -10; i <= 10; i++) {
            int r = (int) Math.sqrt(100 - i * i);
            f(cx - r, cy + i, cx + r, cy + i + 1, MID);
            if (Math.abs(i) < 9) f(cx - r + 2, cy + i, cx + r - 2, cy + i + 1, SUN);
        }
        for (int a = 0; a < 12; a++) for (int r = 13; r < 18; r++) {
            int px = cx + (int) Math.round(r * Math.cos(a * Math.PI / 6)), py = cy + (int) Math.round(r * Math.sin(a * Math.PI / 6));
            if (py > 1) f(px, py, px + 1, py + 1, MID);
        }
        int b = h();
        f(1, b - 20, w() - 1, b - 1, LAND);
        for (int i = 0; i < 9; i++) f(6 + i * 19, b - 20 + i % 3, 7 + i * 19, b - 3, MID);
        for (int i = 0; i < 21; i++) {
            int px = 6 + i * 8, h = 8 + i * 5 % 7, base = b - 6 - i % 3 * 3;
            f(px, base - h, px + 1, base, DARK);
            f(px + 1, base - h, px + 4, base - h + 2, DARK);
            f(px + 3, base - h + 2, px + 4, base - h + 5, DARK);
        }
        int mx = 30, my = b - 21;
        f(mx - 7, my - 16, mx + 7, my + 1, MID);
        f(mx - 5, my - 14, mx + 5, my, LIGHT);
        for (int i = 0; i < 7; i++) f(mx - 8 + i, my - 17 - i, mx + 8 - i, my - 16 - i, DARK);
        for (int i = -11; i <= 11; i++) {
            f(mx + i, my - 11 + i, mx + i + 2, my - 9 + i, BLACK);
            f(mx + i, my - 11 - i, mx + i + 2, my - 9 - i, BLACK);
        }
    }

    private void house(int x, int w, int tall, boolean burnt) {
        int b = h() - 12;
        f(x, b - tall, x + w, b, MID);
        f(x + 2, b - tall + 1, x + w - 2, b, burnt ? DARK : LIGHT);
        for (int i = 0; i < w / 2 + 2; i++) f(x - 3 + i, b - tall - i / 2 - 1, x + w + 3 - i, b - tall - i / 2, DARK);
        for (int i = 0; i + 8 < w; i += 9) f(x + 4 + i, b - tall + 5, x + 8 + i, b - tall + 10, burnt ? SUN : MID);
        f(x + w / 2 - 2, b - 8, x + w / 2 + 3, b, DARK);
    }

    private void town() {
        land();
        house(8, 24, 14, false);
        house(38, 20, 18, false);
        house(112, 26, 14, false);
        house(144, 22, 17, false);
        int b = h() - 12;
        f(74, b - 32, 90, b, MID);
        f(76, b - 30, 88, b, LIGHT);
        for (int i = 0; i < 9; i++) f(73 + i, b - 33 - i, 91 - i, b - 32 - i, DARK);
        f(79, b - 26, 85, b - 20, BLACK);
        f(80, b - 25, 84, b - 21, SUN);
        f(79, b - 9, 85, b, DARK);
    }

    private void fire() {
        land();
        house(16, 26, 15, false);
        house(74, 32, 18, true);
        int b = h() - 12;
        for (int i = 0; i < 8; i++) {
            int x = 74 + i * 4, t = 10 + i * 7 % 13;
            f(x, b - 22 - t, x + 3, b - 16, MID);
            f(x + 1, b - 19 - t / 2, x + 2, b - 17, SUN);
        }
        for (int i = 0; i < 6; i++) f(100 + i * 9, 6 + i * 2 % 5, 114 + i * 9, 10 + i * 2 % 5, HATCH - 0x101010);
        for (int i = 0; i < 3; i++) {
            f(126 + i * 14, b - 11, 130 + i * 14, b, DARK);
            f(126 + i * 14, b - 15, 130 + i * 14, b - 11, MID);
            f(121 + i * 14, b - 9, 126 + i * 14, b - 5, BLACK);
        }
    }

    private void feast() {
        land();
        for (int i = 0; i < 16; i++) {
            int y = 6 + (int) (Math.sin(i * Math.PI / 5) * 3 + 3);
            f(4 + i * 11, y, 15 + i * 11 > w() - 1 ? w() - 1 : 15 + i * 11, y + 1, BLACK);
            for (int k = 0; k < 5; k++) f(6 + i * 11 + k / 2, y + 1 + k, Math.min(w() - 1, 12 + i * 11 - k / 2), y + 2 + k, i % 2 == 0 ? MID : SUN);
        }
        int b = h() - 12;
        f(30, b - 12, 80, b - 9, DARK);
        f(34, b - 9, 37, b, MID);
        f(73, b - 9, 76, b, MID);
        for (int i = 0; i < 4; i++) { f(36 + i * 11, b - 18, 42 + i * 11, b - 12, MID); f(37 + i * 11, b - 19, 41 + i * 11, b - 17, LIGHT); }
        for (int i = 0; i < 5; i++) { f(98 + i * 14, b - 12, 104 + i * 14, b, i % 2 == 0 ? DARK : MID); f(99 + i * 14, b - 17, 103 + i * 14, b - 12, LIGHT); f(104 + i * 14, b - 15, 107 + i * 14, b - 13, BLACK); }
    }

    private void mine() {
        for (int i = 0; i < 34; i++) f(20 + i, h() - 14 - i, w() - 20 - i * 2, h() - 13 - i, i % 4 == 0 ? DARK : MID);
        land();
        int b = h() - 12;
        f(72, b - 20, 100, b, DARK);
        f(75, b - 17, 97, b, BLACK);
        f(110, b - 9, 134, b - 2, DARK);
        for (int i = 0; i < 5; i++) f(112 + i * 4, b - 12 - i % 2, 115 + i * 4, b - 9, SUN);
        f(113, b - 2, 117, b + 1, BLACK);
        f(127, b - 2, 131, b + 1, BLACK);
        for (int i = 0; i < 6; i++) f(40 + i * 19, b - 26 + i * 7 % 13, 43 + i * 19, b - 23 + i * 7 % 13, SUN);
    }

    private void bank() {
        land();
        int b = h() - 12, m = w() / 2;
        f(m - 42, b - 4, m + 42, b, DARK);
        f(m - 38, b - 26, m + 38, b - 23, DARK);
        f(m - 36, b - 23, m + 36, b - 4, LIGHT);
        for (int i = 0; i < 6; i++) { f(m - 35 + i * 13, b - 23, m - 30 + i * 13, b - 4, MID); f(m - 34 + i * 13, b - 23, m - 33 + i * 13, b - 4, SUN); }
        for (int i = 0; i < 12; i++) f(m - 40 + i * 3, b - 27 - i, m + 40 - i * 3, b - 26 - i, i % 3 == 0 ? DARK : MID);
        f(m - 3, b - 33, m + 3, b - 28, SUN);
        for (int i = 0; i < 6; i++) { int x = i < 3 ? 8 + i * 11 : w() - 44 + (i - 3) * 11; f(x, b - 10, x + 5, b, i % 2 == 0 ? DARK : MID); f(x + 1, b - 14, x + 4, b - 10, LIGHT); }
    }

    private void market() {
        land();
        int b = h() - 12;
        for (int s = 0; s < 3; s++) {
            int x = 14 + s * 52;
            f(x, b - 24, x + 2, b, DARK);
            f(x + 38, b - 24, x + 40, b, DARK);
            for (int i = 0; i < 10; i++) f(x - 3 + i * 5, b - 31, x + 2 + i * 5 - (i == 9 ? 1 : 0), b - 23, i % 2 == 0 ? MID : LIGHT);
            f(x - 1, b - 11, x + 41, b - 8, DARK);
            f(x + 1, b - 8, x + 39, b, MID);
            for (int i = 0; i < 4; i++) f(x + 4 + i * 9, b - 15 - (i + s) % 2, x + 10 + i * 9, b - 11, (i + s) % 2 == 0 ? SUN : LIGHT);
        }
    }

    private void chart(boolean up) {
        int b = h() - 6;
        f(10, 6, 12, b, DARK);
        f(10, b - 2, w() - 10, b, DARK);
        int[] y = {8, 12, 10, 17, 15, 22, 20, 28, 26, 34};
        for (int i = 0; i < y.length; i++) {
            int t = up ? y[i] : y[y.length - 1 - i], x = 18 + i * 15;
            f(x, b - 2 - t, x + 9, b - 2, i % 2 == 0 ? MID : LAND);
            f(x, b - 3 - t, x + 9, b - 2 - t, BLACK);
        }
    }

    /** Muž v cylindri pred kočom. */
    private void magnate() {
        land();
        int b = h() - 12;
        f(70, b - 27, 122, b - 8, DARK);
        f(72, b - 25, 120, b - 16, MID);
        f(78, b - 23, 90, b - 15, LIGHT);
        f(101, b - 23, 113, b - 15, LIGHT);
        f(66, b - 30, 126, b - 27, BLACK);
        for (int c : new int[]{78, 114}) for (int i = -7; i <= 7; i++) { int r = (int) Math.sqrt(49 - i * i); f(c - r, b - 5 + i, c + r, b - 4 + i, Math.abs(i) < 2 ? SUN : BLACK); }
        f(132, b - 14, 160, b - 6, MID);
        f(156, b - 24, 163, b - 12, MID);
        f(161, b - 24, 169, b - 19, MID);
        for (int x : new int[]{134, 140, 152, 157}) f(x, b - 6, x + 2, b + 1, MID);
        f(30, b - 18, 44, b + 1, BLACK);
        f(35, b - 17, 39, b - 8, LIGHT);
        f(33, b - 27, 41, b - 18, LIGHT);
        f(30, b - 29, 44, b - 27, BLACK);
        f(33, b - 38, 41, b - 28, BLACK);
        f(46, b - 14, 47, b + 1, DARK);
    }
}

package sk.realms.economy.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Miesto, ku ktorému okno patrí. Vzhľad „Čistá tma“ (Šimon 25.12.) je pre všetky okná rovnaký: bez rámu a ozdôb, svet vidno za
 * textom, biele hlavné tlačidlo. Miesta sa líšia jedinou farbou {@link #accent()} – je na otvorenej záložke, vybranom riadku a dôležitých číslach.
 */
public enum Skin {
    BOOK(0xFFD8B46A), BANK(0xFFD8B46A), ATM(0xFF8FB4CC), TERMINAL(0xFFC9B79A), BOARD(0xFFD39A6A), MARKET(0xFFE08A6A), CITY(0xFF8AA9DC), EXCHANGE(0xFFE3B34C),
    INSURANCE(0xFF86AEE0), HOLDING(0xFFD9A05B), REGISTER(0xFFCDA27A), TRADE(0xFFD9A860), PRESS(0xFFC9C6BC), INFLUENCE(0xFFBE96D6), FX(0xFF6FBFC4), SHOP(0xFFE0A878),
    STATE(0xFFE07F86), COURT(0xFFC2A6D8), SHADOW(0xFF9AA6C0), WORLD(0xFF72B4CC), UNREST(0xFFE58E62), WAR(0xFFB5BE7A), VELVET(0xFFDC7F9C),
    ELITE(0xFFAE8CF0), GRAVE_RED(0xFFE8616B), GRAVE_TEAL(0xFF45CDC0), RIFT(0xFF7AA2F5), MASK(0xFFC9C7D2), OATH(0xFFE2B95C), MIND(0xFF5FD0C6), PACK(0xFFFF8A3C), CASINO(0xFFE8B84A), SUPREME(0xFFF6E3A6);

    private final int accent;

    Skin(int accent) { this.accent = accent; }

    // ---------------------------------------------------------------- farby

    /** Plný tmavý podklad tam, kde okno zakrýva svet (veľká mapa). */
    public int paper() { return Ui.PAPER; }

    public int ink() { return Ui.INK; }

    public int inkSoft() { return Ui.INK_SOFT; }

    public int inkOff() { return Ui.INK_DISABLED; }

    /** Jediná farba miesta (otvorená záložka, vybraný riadok, dôležité číslo). */
    public int accent() { return accent; }

    public int ruleColor() { return Ui.RULE; }

    /** Karta priamo nad svetom (koleso, ukazovateľ počas hry), kde pod ňou nie je stmavené okno. */
    public void panel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean on) {
        g.fill(x0, y0, x1, y1, 0xC80B0B10);
        card(g, x0, y0, x1, y1, on);
    }

    /** Karta v zozname: jemná plocha bez okraja; {@code lit} ju zosvetlí a dá jej pásik vo farbe miesta. */
    public void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean lit) {
        g.fill(x0, y0, x1, y1, lit ? Ui.LIT : Ui.VEIL);
        if (lit) g.fill(x0, y0, x0 + 2, y1, accent);
    }

    // ---------------------------------------------------------------- okno

    /** Stmavenie sveta cez celú obrazovku: pod textom vľavo a vpravo hustejšie, v strede svet presvitá. */
    public static final int EDGE = 0xEE, MIDDLE = 0xD2;

    /** Podklad okna: stmavenie s hustotou (0–255) na okrajoch a v strede obrazovky. */
    public void frame(GuiGraphicsExtractor g, int edge, int middle) {
        Ui.accent = accent;
        int w = g.guiWidth(), h = g.guiHeight(), parts = 48;
        for (int i = 0; i < parts; i++) {
            double away = Math.abs((i + 0.5) / parts * 2 - 1), t = Math.min(1, away / 0.55);
            int alpha = (int) Math.round(middle + (edge - middle) * t * t * (3 - 2 * t));
            g.fill(w * i / parts, 0, w * (i + 1) / parts, h, alpha << 24 | Ui.NIGHT);
        }
    }

    /** Záložka je len text; otvorená je biela a podčiarknutá farbou miesta. */
    public void tab(GuiGraphicsExtractor g, Font font, int x0, int y0, int x1, int y1, boolean selected, boolean hot, String text) {
        String s = Ui.fit(font, text, x1 - x0, Ui.BOLD);
        g.text(font, Ui.in(Ui.BOLD, s), x0, y0 + 3, selected || hot ? Ui.INK : Ui.INK_SOFT, false);
        if (selected) g.fill(x0, y1 - 2, x0 + Ui.width(font, s, Ui.BOLD), y1, accent);
    }

    // ---------------------------------------------------------------- drobné značky

    public static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color, int light) {
        for (int i = -r; i <= r; i++) {
            int w = r - Math.abs(i);
            g.fill(cx - w, cy + i, cx + w + 1, cy + i + 1, i < 0 ? light : color);
        }
    }
}

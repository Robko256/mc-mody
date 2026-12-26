package sk.realms.economy.client.ui;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Vzhľad REALMS „Čistá tma“ (zvolený zakladateľom 25.12.2026, predtým „Kniha“): okno nemá rám, svet je za ním stmavený,
 * vľavo zoznam alebo prehľad, vpravo detail a jedna biela hlavná akcia, sekcie sú text s podčiarknutím hore.
 * Písmo: Inter (licencia OFL v {@code economy/licenses}).
 * Toto je JEDINÉ miesto, kde sa určujú farby, písma a rozmery – obrazovky ich len používajú.
 * Všetky súradnice sú v bodoch GUI, relatívne k ľavému hornému rohu okna.
 */
public final class Ui {
    private Ui() {
    }

    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final Set<String> CUT = ConcurrentHashMap.newKeySet();

    // ---------------------------------------------------------------- písma
    public static final FontDescription BODY = font("body");
    public static final FontDescription BOLD = font("bold");
    public static final FontDescription BIG = font("big");
    public static final FontDescription TITLE = font("title");
    public static final FontDescription LABEL = font("label");

    private static FontDescription font(String name) {
        return new FontDescription.Resource(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, name));
    }

    // ---------------------------------------------------------------- tlač
    /** Na čo sa práve kreslí: okno, papier novín, alebo čierna tajná strana novín. */
    public enum Print { NONE, PAPER, NIGHT }

    /** Mení ho len {@link FramedScreen} na čas kreslenia obsahu; noviny tak používajú tie isté funkcie, len s iným písmom a atramentom. */
    static Print print = Print.NONE;
    private static final FontDescription PRESS_BODY = font("press_body"), PRESS_BOLD = font("press_bold"), PRESS_BIG = font("press_big"), PRESS_TITLE = font("press_title"), PRESS_LABEL = font("press_label");
    /** Názov novín v hlavičke titulky. */
    public static final FontDescription MASTHEAD = font("press_mast");
    public static final int SHEET = 0xFFE8DFC8, SHEET_INK = 0xFF1C1813;

    private static FontDescription face(FontDescription f) {
        if (print == Print.NONE) return f;
        return f == BODY ? PRESS_BODY : f == BOLD ? PRESS_BOLD : f == BIG ? PRESS_BIG : f == TITLE ? PRESS_TITLE : f == LABEL ? PRESS_LABEL : f;
    }

    /** Farba okna prevedená na atrament, keď sa kreslí na papier. */
    public static int tone(int color) {
        if (print != Print.PAPER) return color;
        return switch (color) {
            case INK -> SHEET_INK;
            case INK_SOFT -> 0xFF5C5345;
            case INK_DISABLED -> 0xFF948A79;
            case RULE -> 0xFF8F8573;
            case RAIL -> 0xFFD3C8AD;
            case GREEN -> 0xFF2C6637;
            case RED -> 0xFF9C2B22;
            case STAMP -> 0xFF7C2A1C;
            case LIT -> 0x24000000;
            case HOVER, VEIL -> 0x12000000;
            default -> color;
        };
    }

    public static MutableComponent in(FontDescription face, Component c) {
        FontDescription f = face(face);
        return c.copy().withStyle(s -> s.withFont(f));
    }

    public static MutableComponent in(FontDescription face, String s) {
        FontDescription f = face(face);
        return Component.literal(s).withStyle(st -> st.withFont(f));
    }

    /** Šedá nápoveda v prázdnom políčku. */
    public static MutableComponent hint(Component c) {
        return in(BODY, c).withStyle(st -> st.withColor(INK_SOFT & 0xFFFFFF).withoutShadow());
    }

    public static int width(Font font, String s, FontDescription f) {
        return font.width(in(f, s));
    }

    public static int width(Font font, String s) {
        return width(font, s, BODY);
    }

    // ---------------------------------------------------------------- farby
    /** Farba noci pod textom (bez priehľadnosti) a dve jemné plochy na nej: karta a vybraný riadok. */
    public static final int NIGHT = 0x0B0C0F;
    public static final int VEIL = 0x12FFFFFF;
    public static final int LIT = 0x26FFFFFF;
    /** Riadok pod myšou a každý druhý riadok zoznamu. */
    public static final int HOVER = 0x16FFFFFF;
    public static final int ZEBRA = 0x0AFFFFFF;

    /** Plné tmavé plochy: podklad, políčko, karta. */
    public static final int PAPER = 0xFF121317;
    public static final int PAPER_HI = 0xFF2A2C32;
    public static final int PAPER_DIM = 0xFF17181C;
    public static final int PAPER_CARD = 0xFF1D1F24;
    public static final int RULE = 0xFF3B3E46;
    public static final int CARD_EDGE = 0xFF3B3E46;
    public static final int RAIL = 0xFF2A2C32;
    public static final int ROW_SELECTED = LIT;
    /** Písmo na tme: hlavné, vedľajšie a vypnuté. */
    public static final int INK = 0xFFF1F1EE;
    public static final int INK_SOFT = 0xFFA9ADB5;
    public static final int INK_DISABLED = 0xFF6D7179;
    public static final int HEADER_TEXT = INK;
    /** Farba miesta, ktorého okno sa práve kreslí ({@link Skin#accent()}); nastaví ju {@link Skin#frame}. */
    static int accent = 0xFFD8B46A;
    /** Tmavý obrys a písmo na svetlom obrázku (mapa, plán, erb). */
    public static final int OUTLINE = 0xFF16171B;
    /** Zvýraznenie spoločné pre všetky okná (odkaz, značka „teraz“). */
    public static final int STAMP = 0xFFD8B46A;
    public static final int BRASS = 0xFFD8B46A;
    public static final int BRASS_LIGHT = 0xFFF0D9A0;
    public static final int BRASS_DARK = 0xFFB9975A;
    public static final int GREEN = 0xFFFFCB5C;
    public static final int GREEN_CHIP = 0xFFFFCB5C;
    public static final int RED = 0xFFF08A8A;
    public static final int RED_CHIP = 0xFFF08A8A;

    // ---------------------------------------------------------------- rozmery okna
    /** Okno 400 × 240, hore pás so záložkami (14). Zmestí sa aj pri predvolenej mierke GUI (480 × 270). */
    public static final int W = 400;
    public static final int H = 240;
    public static final int BOOK_Y = 14;
    public static final int SPINE = 200;
    /** Ľavá strana (zoznam, prehľad) a pravá strana (detail, akcia). */
    public static final int LX0 = 14;
    public static final int LX1 = 190;
    public static final int RX0 = 210;
    public static final int RX1 = 386;
    public static final int PAGE_W = LX1 - LX0;
    /** Ľavá strana: drobný nadpis bloku, nadpis sekcie, linka, začiatok obsahu. */
    public static final int SUB_Y = 21;
    public static final int HEAD_Y = 32;
    public static final int RULE_Y = 47;
    public static final int TOP = 53;
    /** Pravá strana: začiatok obsahu. */
    public static final int RTOP = 23;
    /** Hlavná akcia vpravo dole a riadok so správou pod ňou. */
    public static final int ACTION_Y = 200;
    public static final int ACTION_H = 16;
    public static final int STATUS_Y = 223;
    public static final int BOTTOM = 196;
    /** Inventár hráča na pravej strane (zhodné s menu). */
    public static final int INVENTORY_X = 217;
    public static final int INVENTORY_Y = 118;
    public static final int MAX_TABS = 6;
    /** Výška riadku textu. */
    public static final int LINE = 11;

    /** Spodný okraj lístka širokého {@code w} v pravom dolnom rohu obrazovky. Na úzkej obrazovke stojí nad výbavou, životmi a jedlom, nie cez ne. */
    public static int corner(GuiGraphicsExtractor g, int w) {
        return g.guiHeight() - (g.guiWidth() - w - 4 < g.guiWidth() / 2 + 95 ? 54 : 4);
    }

    // ---------------------------------------------------------------- text
    /** Skráti text na šírku s „…“ (nič nepreteká). Skrátenie zapíše do logu kvôli kontrole screenshotov. */
    public static String fit(Font font, String s, int maxWidth, FontDescription f) {
        if (maxWidth <= 0) return "";
        if (width(font, s, f) <= maxWidth) return s;
        if (CUT.add(s)) LOG.info("[review] skrátený text ({} bodov): {}", maxWidth, s);
        String cut = font.substrByWidth(in(f, s), Math.max(0, maxWidth - width(font, "…", f))).getString();
        return cut + "…";
    }

    public static String fit(Font font, String s, int maxWidth) {
        return fit(font, s, maxWidth, BODY);
    }

    /** Text na stred; čo sa nezmestí, sa najprv zmenší (najviac na 60 %), až potom skráti. */
    public static void snug(GuiGraphicsExtractor g, Font font, String s, int center, int y, int maxWidth, int color, FontDescription f) {
        int w = width(font, s, f);
        if (w <= maxWidth) {
            g.text(font, in(f, s), center - w / 2, y, color, false);
            return;
        }
        float k = Math.max(0.6F, maxWidth / (float) w);
        String label = fit(font, s, (int) Math.ceil(maxWidth / k), f);
        g.pose().pushMatrix();
        g.pose().translate(center - width(font, label, f) * k / 2, y + 4.5F * (1 - k));
        g.pose().scale(k, k);
        g.text(font, in(f, label), 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Text zľava; čo sa nezmestí, sa najprv zmenší (najviac na 70 %), až potom skráti. */
    public static void tight(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color, FontDescription f) {
        int w = width(font, s, f);
        float k = w <= maxWidth ? 1 : Math.max(0.7F, maxWidth / (float) w);
        if (k == 1) {
            g.text(font, in(f, s), x, y, tone(color), false);
            return;
        }
        String label = fit(font, s, (int) Math.ceil(maxWidth / k), f);
        g.pose().pushMatrix();
        g.pose().translate(x, y + 4.5F * (1 - k));
        g.pose().scale(k, k);
        g.text(font, in(f, label), 0, 0, tone(color), false);
        g.pose().popMatrix();
    }

    /** Bežný text. */
    public static void text(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(BODY, fit(font, c.getString(), maxWidth, BODY)), x, y, tone(color), false);
    }

    public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        g.text(font, in(BODY, fit(font, s, maxWidth, BODY)), x, y, tone(color), false);
    }

    public static void bold(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(BOLD, fit(font, c.getString(), maxWidth, BOLD)), x, y, tone(color), false);
    }

    public static void textRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(BODY, s), right - width(font, s), y, tone(color), false);
    }

    public static void boldRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(BOLD, s), right - width(font, s, BOLD), y, tone(color), false);
    }

    /** Drobný štítok (hlavičky stĺpcov, popisy). */
    public static void label(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(LABEL, fit(font, c.getString(), maxWidth, LABEL)), x, y - 1, tone(color), false);
    }

    public static void labelRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(LABEL, s), right - width(font, s, LABEL), y - 1, tone(color), false);
    }

    /** Nadpis. */
    public static void title(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(TITLE, fit(font, c.getString(), maxWidth, TITLE)), x, y, tone(color), false);
    }

    /** Veľké číslo. Vráti šírku v bodoch GUI. */
    public static int big(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        String t = fit(font, s, maxWidth, BIG);
        g.text(font, in(BIG, t), x, y, tone(color), false);
        return width(font, t, BIG);
    }

    /** Zalomený text. Vráti výšku. */
    public static int wrap(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int w, int color, int maxLines) {
        // Číslo sa nesmie na konci riadka odtrhnúť od svojej jednotky („8 / %“, „1 / 500 €“).
        String whole = c.getString(), joined = whole.replaceAll("(?<=\\d) (?=[\\d%€])", "\u00a0");
        var lines = font.split(in(BODY, joined.equals(whole) ? c : Component.literal(joined)), w);
        int n = Math.min(lines.size(), maxLines);
        if (lines.size() > maxLines && CUT.add(c.getString())) LOG.info("[review] skrátený text ({} riadkov): {}", maxLines, c.getString());
        for (int i = 0; i < n; i++) g.text(font, lines.get(i), x, y + i * LINE, tone(color), false);
        return n * LINE;
    }

    // ---------------------------------------------------------------- tvary
    /** Zvolený riadok zoznamu: svetlejšia plocha a pásik vľavo, aby bolo na prvý pohľad vidno, čo je vybrané. */
    public static void selected(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0 - 4, y0, x1, y1, tone(LIT));
        g.fill(x0 - 4, y0, x0 - 2, y1, print == Print.PAPER ? SHEET_INK : accent);
    }

    /** Karta: jemná svetlejšia plocha bez okraja. */
    public static void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) { g.fill(x0, y0, x1, y1, tone(VEIL)); }

    /** Tenká linka. */
    public static void rule(GuiGraphicsExtractor g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 1, tone(RULE));
    }

    /** Ukazovateľ (napr. denný limit): plochá koľajnica a výplň. */
    public static void bar(GuiGraphicsExtractor g, int x0, int y0, int w, int h, double fraction, int color) {
        g.fill(x0, y0, x0 + w, y0 + h, tone(RAIL));
        int fw = (int) Math.round(w * Math.max(0, Math.min(1, fraction)));
        if (fw > 0) g.fill(x0, y0, x0 + fw, y0 + h, tone(color));
    }

    /** Úsečka grafu hrúbky 2 px (čiarový graf je jednotný pre všetky obrazovky). */
    public static void segment(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / steps;
            int y = y0 + (y1 - y0) * i / steps;
            g.fill(x, y, x + 2, y + 2, color);
        }
    }

    /**
     * Čiarový graf hodnôt v obdĺžniku (x0, y0)–(x1, y1): bodkované pomocné čiary, čiara, posledný bod zvýraznený.
     * Pri {@code zero} je os na nule a body pod nulou sú červené (zisk/strata), inak sa rozsah prispôsobí hodnotám.
     */
    public static void lineChart(GuiGraphicsExtractor g, java.util.List<Long> values, int x0, int y0, int x1, int y1, int color, boolean zero) {
        for (int x = x0; x < x1; x += 4) {
            g.fill(x, y0, x + 2, y0 + 1, RULE);
            g.fill(x, (y0 + y1) / 2, x + 2, (y0 + y1) / 2 + 1, RULE);
        }
        int n = values.size();
        if (n == 0) {
            rule(g, x0, x1, y1);
            return;
        }
        long min = values.stream().mapToLong(Long::longValue).min().orElse(0);
        long max = values.stream().mapToLong(Long::longValue).max().orElse(1);
        long lo;
        long hi;
        if (zero) {
            long m = Math.max(1, Math.max(Math.abs(min), Math.abs(max)));
            lo = -m;
            hi = m;
        } else {
            long pad = Math.max(1, (max - min) / 4);
            lo = Math.max(0, min - pad);
            hi = max + pad;
        }
        long span = Math.max(1, hi - lo);
        int h = y1 - y0 - 2;
        int base = zero ? y0 + (int) ((hi) * h / span) : y1;
        g.fill(x0, base, x1, base + 1, zero ? INK_SOFT : RULE);
        int px = -1;
        int py = -1;
        for (int i = 0; i < n; i++) {
            int x = n == 1 ? (x0 + x1) / 2 : x0 + i * (x1 - x0 - 2) / (n - 1);
            int y = y0 + (int) ((hi - values.get(i)) * h / span);
            if (px >= 0) segment(g, px, py, x, y, color);
            px = x;
            py = y;
        }
        for (int i = 0; i < n; i++) {
            int x = n == 1 ? (x0 + x1) / 2 : x0 + i * (x1 - x0 - 2) / (n - 1);
            int y = y0 + (int) ((hi - values.get(i)) * h / span);
            boolean last = i == n - 1;
            if (zero || last) {
                int c = zero ? (values.get(i) >= 0 ? GREEN : RED) : color;
                g.fill(x - 1, y - 1, x + 3, y + 3, last ? INK : c);
                g.fill(x, y, x + 2, y + 2, c);
            }
        }
    }

    /** Slot predmetu: tmavšia priehradka s tenkou hranou. */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, RULE);
        g.fill(x, y, x + 16, y + 16, PAPER_DIM);
    }

    /** Kruh alebo medzikružie z vodorovných pásov (kolesá mocí). */
    public static void disc(GuiGraphicsExtractor g, int cx, int cy, int out, int in, int color) {
        for (int y = -out; y <= out; y++) {
            int a = (int) Math.sqrt(out * out - y * y), b = Math.abs(y) < in ? (int) Math.sqrt(in * in - y * y) : 0;
            if (b == 0) g.fill(cx - a, cy + y, cx + a, cy + y + 1, color);
            else {
                g.fill(cx - a, cy + y, cx - b, cy + y + 1, color);
                g.fill(cx + b, cy + y, cx + a, cy + y + 1, color);
            }
        }
    }
}

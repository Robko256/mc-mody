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
 * Vzhľad REALMS „Kniha“ (zvolený zakladateľom 21.12.2026, variant písma 3 – kupecká):
 * otvorená účtovná kniha, vľavo zoznam/prehľad, vpravo detail a akcia, sekcie ako stužky nad knihou.
 * Písmo: text, sumy a nadpisy Source Serif 4, drobné štítky písmom Minecraftu (licencie OFL v {@code economy/licenses}).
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

    public static MutableComponent in(FontDescription f, Component c) {
        return c.copy().withStyle(s -> s.withFont(f));
    }

    public static MutableComponent in(FontDescription f, String s) {
        return Component.literal(s).withStyle(st -> st.withFont(f));
    }

    public static int width(Font font, String s, FontDescription f) {
        return font.width(in(f, s));
    }

    public static int width(Font font, String s) {
        return width(font, s, BODY);
    }

    // ---------------------------------------------------------------- farby
    public static final int LEATHER = 0xFF4A2C18;
    public static final int LEATHER_HI = 0xFF6B4527;
    public static final int LEATHER_DARK = 0xFF2E1A0D;
    public static final int PAGE = 0xFFF4E7C7;
    public static final int PAGE_EDGE = 0xFFE3D1A6;
    public static final int METAL = 0xFF8F7A52;
    public static final int METAL_HI = 0xFFD8C99C;
    public static final int METAL_DARK = 0xFF4F3F22;

    public static final int WOOD = LEATHER;
    public static final int WOOD_SOFT = 0xFF8A6A3A;
    public static final int PAPER = PAGE;
    public static final int PAPER_HI = 0xFFFBF2DA;
    public static final int PAPER_DIM = 0xFFEADBB4;
    public static final int PAPER_CARD = 0xFFFAF1DC;
    public static final int RULE = 0xFFC2A473;
    public static final int CARD_EDGE = 0xFFB99A66;
    public static final int RAIL = 0xFFE2CFA4;
    public static final int ROW_SELECTED = 0xFFE4BE8C;
    public static final int INK = 0xFF2A1D10;
    public static final int INK_DARK = 0xFF1E140A;
    public static final int INK_SOFT = 0xFF7A5C33;
    public static final int INK_DISABLED = 0xFF9C8E76;
    public static final int HEADER_TEXT = 0xFFF1E2BC;
    public static final int CHIP = 0xD0241910;
    public static final int STAMP = 0xFF7B2A20;
    public static final int STAMP_HI = 0xFF92352A;
    public static final int STAMP_DARK = 0xFF4A1610;
    public static final int BRASS = 0xFFD9A92B;
    public static final int BRASS_LIGHT = 0xFFF3D36B;
    public static final int BRASS_DARK = 0xFF9A7318;
    public static final int DISABLED = 0xFFD6CBB2;
    public static final int GREEN = 0xFF2F5D2A;
    public static final int GREEN_CHIP = 0xFF9FD39A;
    public static final int RED = 0xFF9B2C1F;
    public static final int RED_CHIP = 0xFFE7A39B;
    /** Farby stužiek (sekcie) v poradí. */
    public static final int[] RIBBON = {0xFF7B2A20, 0xFF2F4F2A, 0xFF2B3F5C, 0xFF7A5A1A, 0xFF4E2F5C, 0xFF1F4F52};

    // ---------------------------------------------------------------- rozmery knihy
    /** Okno: kniha 400 × 226 a nad ňou pás so stužkami (14). Zmestí sa aj pri predvolenej mierke GUI (480 × 270). */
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
    public static final int HEAD_Y = 31;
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

    /** Text písmom knihy (Source Serif 4). */
    public static void text(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(BODY, fit(font, c.getString(), maxWidth, BODY)), x, y, color, false);
    }

    public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        g.text(font, in(BODY, fit(font, s, maxWidth, BODY)), x, y, color, false);
    }

    public static void bold(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(BOLD, fit(font, c.getString(), maxWidth, BOLD)), x, y, color, false);
    }

    public static void textRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(BODY, s), right - width(font, s), y, color, false);
    }

    public static void boldRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(BOLD, s), right - width(font, s, BOLD), y, color, false);
    }

    /** Drobný pixelový štítok (hlavičky stĺpcov, popisy) – kúsok Minecraftu v knihe. */
    public static void label(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(LABEL, fit(font, c.getString(), maxWidth, LABEL)), x, y, color, false);
    }

    public static void labelRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, in(LABEL, s), right - width(font, s, LABEL), y, color, false);
    }

    /** Nadpis (Source Serif 4, tučné). */
    public static void title(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, in(TITLE, fit(font, c.getString(), maxWidth, TITLE)), x, y, color, false);
    }

    /** Veľké číslo. Vráti šírku v bodoch GUI. */
    public static int big(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        String t = fit(font, s, maxWidth, BIG);
        g.text(font, in(BIG, t), x, y, color, false);
        return width(font, t, BIG);
    }

    /** Zalomený text písmom knihy. Vráti výšku. */
    public static int wrap(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int w, int color, int maxLines) {
        // Číslo sa nesmie na konci riadka odtrhnúť od svojej jednotky („8 / %“, „1 / 500 €“).
        String whole = c.getString(), joined = whole.replaceAll("(?<=\\d) (?=[\\d%€])", "\u00a0");
        var lines = font.split(in(BODY, joined.equals(whole) ? c : Component.literal(joined)), w);
        int n = Math.min(lines.size(), maxLines);
        if (lines.size() > maxLines && CUT.add(c.getString())) LOG.info("[review] skrátený text ({} riadkov): {}", maxLines, c.getString());
        for (int i = 0; i < n; i++) g.text(font, lines.get(i), x, y + i * LINE, color, false);
        return n * LINE;
    }

    // ---------------------------------------------------------------- tvary
    /** Zvolený riadok zoznamu: tmavšie pozadie a červený pás vľavo, aby bolo na prvý pohľad vidno, čo je vybrané. */
    public static void selected(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, ROW_SELECTED);
        g.fill(x0, y0, x0 + 2, y1, STAMP);
    }

    /** Otvorená kniha REALMS (väzba, strany, chrbát, kovania) s ľavým horným rohom okna v {@code left, top}. */
    public static void book(GuiGraphicsExtractor g, int left, int top) {
        int x = left;
        int y = top + BOOK_Y;
        int x1 = left + W;
        int y1 = top + H;
        // Väzba z kože, okraje strán (vrstvy papiera), strany, chrbát.
        g.fill(x, y, x1, y1, LEATHER_DARK);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, LEATHER);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, LEATHER_HI);
        g.fill(x + 4, y + 3, x1 - 4, y1 - 2, PAGE_EDGE);
        g.fill(x + 5, y + 3, x1 - 5, y1 - 4, 0xFFCDB88A);
        g.fill(x + 6, y + 3, x + SPINE - 1, y1 - 5, PAGE);
        g.fill(x + SPINE + 1, y + 3, x1 - 6, y1 - 5, PAGE);
        int[] shade = {0x30000000, 0x22000000, 0x18000000, 0x10000000, 0x0A000000, 0x05000000};
        for (int i = 0; i < shade.length; i++) {
            g.fill(x + SPINE - 2 - i * 2, y + 3, x + SPINE - i * 2, y1 - 5, shade[i]);
            g.fill(x + SPINE + 1 + i * 2, y + 3, x + SPINE + 3 + i * 2, y1 - 5, shade[i]);
        }
        g.fill(x + SPINE - 1, y + 2, x + SPINE + 1, y1 - 3, LEATHER_DARK);
        corner(g, x, y, 1, 1);
        corner(g, x1, y, -1, 1);
        corner(g, x, y1, 1, -1);
        corner(g, x1, y1, -1, -1);
        // Linka pod nadpisom ľavej strany.
        g.fill(left + LX0, top + RULE_Y, left + LX1, top + RULE_Y + 1, RULE);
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

    /** Karta: svetlejší papier s tenkým okrajom. */
    public static void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, CARD_EDGE);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, PAPER_CARD);
    }

    /** Linka v knihe. */
    public static void rule(GuiGraphicsExtractor g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 1, RULE);
    }

    /** Ukazovateľ (napr. denný limit) s pixelovým okrajom. */
    public static void bar(GuiGraphicsExtractor g, int x0, int y0, int w, int h, double fraction, int color) {
        g.fill(x0, y0, x0 + w, y0 + h, METAL_DARK);
        g.fill(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1, RAIL);
        int fw = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fw > 0) {
            g.fill(x0 + 1, y0 + 1, x0 + 1 + fw, y0 + h - 1, color);
            g.fill(x0 + 1, y0 + 1, x0 + 1 + fw, y0 + 2, 0x40FFFFFF);
        }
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
        g.fill(x0, base, x1, base + 1, zero ? WOOD_SOFT : RULE);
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
                int c = zero ? (values.get(i) >= 0 ? GREEN : RED) : BRASS_DARK;
                g.fill(x - 1, y - 1, x + 3, y + 3, last ? INK_DARK : c);
                g.fill(x, y, x + 2, y + 2, c);
            }
        }
    }

    /** Slot predmetu – vtlačený do papiera. */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, METAL_DARK);
        g.fill(x, y, x + 17, y + 17, PAPER_HI);
        g.fill(x, y, x + 16, y + 16, 0xFFD9C79C);
    }

    /** Pixelové kovanie rohu knihy v tvare L; (x, y) je vonkajší roh, dx/dy smer dovnútra (+1/−1). */
    public static void corner(GuiGraphicsExtractor g, int x, int y, int dx, int dy) {
        int s = 10;
        int t = 4;
        int x0 = dx > 0 ? x : x - s;
        int y0 = dy > 0 ? y : y - s;
        int hx0 = x0;
        int hy0 = dy > 0 ? y : y - t;
        int vx0 = dx > 0 ? x : x - t;
        int vy0 = y0;
        g.fill(hx0, hy0, hx0 + s, hy0 + t, METAL);
        g.fill(vx0, vy0, vx0 + t, vy0 + s, METAL);
        g.fill(hx0, hy0, hx0 + s, hy0 + 1, METAL_HI);
        g.fill(vx0, vy0, vx0 + 1, vy0 + s, METAL_HI);
        g.fill(hx0, hy0 + t - 1, hx0 + s, hy0 + t, METAL_DARK);
        g.fill(vx0 + t - 1, vy0, vx0 + t, vy0 + s, METAL_DARK);
    }

    /** Pixelová minca (ikona stužky), 6 × 6. */
    public static void coin(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 1, y, x + 5, y + 6, BRASS);
        g.fill(x, y + 1, x + 6, y + 5, BRASS);
        g.fill(x + 1, y + 1, x + 3, y + 2, BRASS_LIGHT);
        g.fill(x + 1, y + 1, x + 2, y + 3, BRASS_LIGHT);
        g.fill(x + 3, y + 5, x + 5, y + 6, BRASS_DARK);
        g.fill(x + 5, y + 3, x + 6, y + 5, BRASS_DARK);
    }
}

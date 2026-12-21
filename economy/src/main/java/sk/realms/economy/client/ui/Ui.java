package sk.realms.economy.client.ui;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Spoločné farby, rozmery a kresliace pomôcky jednotného rámca REALMS (návrh „Jeden rámec pre všetky obrazovky“).
 * Všetky súradnice sú v bodoch GUI.
 */
public final class Ui {
    private Ui() {
    }

    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final Set<String> CUT = ConcurrentHashMap.newKeySet();

    // Farby: pergamen, drevo, mosadz (štýl, ktorý zakladateľ schválil), plus význam (zelená/červená).
    public static final int WOOD = 0xFF5A3A1E;
    public static final int WOOD_SOFT = 0xFF8A6A3A;
    public static final int PAPER = 0xFFEFE1BD;
    public static final int PAPER_HI = 0xFFF8EDD2;
    public static final int PAPER_DIM = 0xFFDCCDA6;
    public static final int PAPER_CARD = 0xFFF6EAD0;
    public static final int RULE = 0xFFC9A96B;
    public static final int CARD_EDGE = 0xFFB8945A;
    public static final int RAIL = 0xFFD9C290;
    public static final int TAB = 0xFFC4A86E;
    public static final int TAB_HI = 0xFFD3B983;
    public static final int ROW_SELECTED = 0xFFE2C98F;
    public static final int INK = 0xFF3B2A14;
    public static final int INK_DARK = 0xFF2B1D0C;
    public static final int INK_SOFT = 0xFF7A5C33;
    public static final int INK_DISABLED = 0xFF8F8270;
    public static final int HEADER_TEXT = 0xFFF6E7C1;
    public static final int CHIP = 0xFF3B2610;
    public static final int BRASS = 0xFFD9A92B;
    public static final int BRASS_HI = 0xFFE8BC45;
    public static final int BRASS_LIGHT = 0xFFF3D36B;
    public static final int BRASS_DARK = 0xFF9A7318;
    public static final int DISABLED = 0xFFC9BFA8;
    public static final int GREEN = 0xFF2F6B2A;
    public static final int GREEN_CHIP = 0xFF9FD39A;
    public static final int RED = 0xFFA8332A;
    public static final int RED_HI = 0xFFBF4136;
    public static final int RED_DARK = 0xFF6E1F19;
    public static final int RED_CHIP = 0xFFE7A39B;

    // Kostra okna 320 × 200 (s inventárom + 84).
    public static final int W = 320;
    public static final int BODY_H = 200;
    public static final int INVENTORY_H = 84;
    public static final int HEADER_H = 16;
    public static final int RAIL_X0 = 2;
    public static final int RAIL_X1 = 69;
    public static final int TAB_X = 3;
    public static final int TAB_Y = 20;
    public static final int TAB_W = 66;
    public static final int TAB_H = 18;
    public static final int TAB_STEP = 21;
    public static final int MAX_TABS = 5;
    /** Obsah: ľavý a pravý okraj, horný a dolný okraj (nad riadkom so správou). */
    public static final int CX0 = 72;
    public static final int CX1 = 312;
    public static final int CY0 = 22;
    public static final int CY1 = 182;
    public static final int STATUS_Y = 186;
    /** Spodný rad tlačidiel obsahu (hlavná akcia). */
    public static final int ACTION_Y = 162;
    public static final int ACTION_H = 18;
    /** Inventár hráča v paneli pod rámom (zarovnaný na stred). */
    public static final int INVENTORY_X = 80;
    public static final int INVENTORY_Y = BODY_H + 6;

    /** Skráti text na šírku s „…“ (pravidlo 7: nič nepreteká). */
    public static String fit(Font font, String s, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(s) <= maxWidth) return s;
        // Kontrola pri snímaní screenshotov: každý skrátený text raz do logu (grep „[review] skrátený text“).
        if (CUT.add(s)) LOG.info("[review] skrátený text ({} bodov): {}", maxWidth, s);
        return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("…"))) + "…";
    }

    public static void text(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, fit(font, c.getString(), maxWidth), x, y, color, false);
    }

    public static void textRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int color) {
        g.text(font, s, right - font.width(s), y, color, false);
    }

    /** Veľké číslo (dvojnásobná veľkosť písma). Vráti šírku v bodoch GUI. */
    public static int big(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        String t = fit(font, s, maxWidth / 2);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(2.0F, 2.0F);
        g.text(font, t, 0, 0, color, false);
        g.pose().popMatrix();
        return font.width(t) * 2;
    }

    /** Karta: svetlý pergamen s okrajom. */
    public static void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, CARD_EDGE);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, PAPER_CARD);
    }

    /** Ukazovateľ (napr. denný limit). */
    public static void bar(GuiGraphicsExtractor g, int x0, int y0, int w, int h, double fraction, int color) {
        g.fill(x0, y0, x0 + w, y0 + h, WOOD_SOFT);
        g.fill(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1, RAIL);
        int fw = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fw > 0) g.fill(x0 + 1, y0 + 1, x0 + 1 + fw, y0 + h - 1, color);
    }

    /** Pozadie slotu v štýle vanilla (tmavý ľavý horný okraj, svetlý pravý dolný). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }
}

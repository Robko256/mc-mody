package sk.realms.economy.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Vzhľad miesta (Šimon 21.12.: „banka nemôže vyzerať ako kniha, terminál ako kniha…“). Rozloženie je pre všetky
 * rovnaké (dve svetlé plochy {@link Ui#LX0}…{@link Ui#RX1}, záložky hore, čipy vpravo hore), mení sa len to, čo je
 * okolo: rám, stredový predel, ozdoby a tvar záložiek. Obsah obrazoviek sa tým nemení.
 * <ul>
 *   <li>{@link #BOOK} – kniha (register firiem),</li>
 *   <li>{@link #BANK} – kamenný pult s mosadznou mriežkou (prepážka, pokladňa CB),</li>
 *   <li>{@link #ATM} – oceľová skriňa s dvoma displejmi a klávesnicou (bankomat),</li>
 *   <li>{@link #TERMINAL} – tmavé zariadenie s pokladničným bločkom (platobný terminál),</li>
 *   <li>{@link #BOARD} – drevený rám s korkom a pripnutými listami (nástenka),</li>
 *   <li>{@link #MARKET} – drevený stánok s pruhovanou markízou (trhovisko),</li>
 *   <li>{@link #CITY} – úradná listina s modrým rámom a zlatou pečaťou (Ekonomika mesta),</li>
 *   <li>{@link #STATE} – trónna sieň: karmínový záves so zlatými strapcami a korunou (Governance),</li>
 *   <li>{@link #COURT} – súdna sieň: zelený mramor, stĺpy a váhy (Governance),</li>
 *   <li>{@link #WORLD} – mapová sieň: modré steny s poludníkmi, glóbusy a zástavy (Governance).</li>
 *   <li>{@link #SHADOW} – nočná kancelária: tmavé obloženie, žalúzie a zelená lampa (Governance),</li>
 *   <li>{@link #UNREST} – strážna veža za súmraku: cimburie, fakle a poplašný zvon (Governance).</li>
 *   <li>{@link #VELVET} – salón: tmavočervený zamat s mosadzou (Civilization, kamenný palác).</li>
 *   <li>{@link #WAR} – vojnový stan: plátno, drevené žrde, zástavy a kopije (Governance).</li>
 *   <li>{@link #ELITE} – sieň Elity: čierna tehla, svetlý kameň, hviezdne okná a vitráž mory; jediný tmavý vzhľad, rám je maľovaný obrázok (Elite).
 *   <li>{@link #GRAVE_RED}, {@link #GRAVE_TEAL} – krypta Nekromanta: čierne železo, kostená chrbtica a svietiace kryštály, okolo stúpajú duše (Elite).</li>
 *   <li>{@link #RIFT} – Medzipriestor Dimenzionistu: nočná obloha, strieborný rám rozrezaný a posunutý, hore prstenec brány (Elite).</li>
 *   <li>{@link #MASK} – zákulisie Prízraka: čierny lak, strieborná niť, dym a biela maska nad oknom (Elite).</li>
 *   <li>{@link #OATH} – súdna sieň Sudcu: čierny mramor so zlatými žilami, kanelované stĺpy, reťaz a váhy nad oknom (Elite).</li>
 *   <li>{@link #MIND} – mesto mysle Architekta: vľavo porcelán a tyrkys (vedomie), vpravo bronz a jantár (podvedomie), dole to isté mesto prevrátené (Elite).</li>
 * </ul>
 */
public enum Skin {
    BOOK, BANK, ATM, TERMINAL, BOARD, MARKET, CITY, EXCHANGE, INSURANCE, HOLDING, REGISTER, TRADE, PRESS, INFLUENCE, FX, SHOP, STATE, COURT, SHADOW, WORLD, UNREST, WAR, VELVET, ELITE, GRAVE_RED, GRAVE_TEAL, RIFT, MASK, OATH, MIND;

    /** Farba plochy, na ktorej je text (do nej „splýva“ vybraná záložka). */
    public int paper() {
        return switch (this) {
            case ATM -> 0xFFDDE6D6;
            case TERMINAL -> 0xFFFAF8F2;
            case BANK -> 0xFFF2EEE6;
            case BOARD -> 0xFFF6EFDC;
            case MARKET -> 0xFFEEDDB8;
            case CITY -> 0xFFF3E9D2;
            case EXCHANGE -> 0xFFF2EADB;
            case INSURANCE -> 0xFFEFF0E4;
            case HOLDING -> 0xFFF5EEDC;
            case REGISTER -> 0xFFF3EDDD;
            case TRADE -> 0xFFF0E3C6;
            case PRESS -> 0xFFF1EDE1;
            case INFLUENCE -> 0xFFF1E8D6;
            case FX -> 0xFFEDF1EA;
            case SHOP -> 0xFFF7EBD2;
            case STATE -> 0xFFF6ECD6;
            case COURT -> 0xFFEFF0E6;
            case SHADOW -> 0xFFEFE7D3;
            case WORLD -> 0xFFF1EBD6;
            case UNREST -> 0xFFF3E8D6;
            case WAR -> 0xFFF0E6CB;
            case VELVET -> 0xFFF6EADB;
            case ELITE -> 0xFF1A1024;
            case GRAVE_RED, GRAVE_TEAL -> 0xFF17131A;
            case RIFT -> 0xFF0E1430;
            case MASK -> 0xFF17151C;
            case OATH -> 0xFF16151A;
            case MIND -> 0xFF10222A;
            default -> Ui.PAGE;
        };
    }

    // ---------------------------------------------------------------- farby písma a kariet

    /** Tmavý vzhľad: svetlé písmo na tmavej ploche. Obrazovka berie farby odtiaľto, nie z {@link Ui}. */
    public boolean dark() { return this == ELITE || this == RIFT || this == MASK || this == OATH || this == MIND || grave(); }

    private boolean grave() { return this == GRAVE_RED || this == GRAVE_TEAL; }

    /** Z troch tmavých vzhľadov vyberie farbu toho svojho. */
    int tone(int elite, int red, int teal) { return this == GRAVE_RED ? red : this == GRAVE_TEAL ? teal : this == RIFT ? cobalt(teal) : this == MASK ? silver(teal) : this == OATH ? gold(teal) : this == MIND ? teal : elite; }

    /** Prízrak nemá vlastnú farbu, len čierny lak, dym a striebro. */
    private static int silver(int c) {
        int v = Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
        return c & 0xFF000000 | v * 96 / 100 << 16 | v * 94 / 100 << 8 | v;
    }

    /** Sudca má čierny mramor, slonovinu a zlato; čím sýtejší tón krypty, tým sýtejšie zlato. */
    private static int gold(int c) {
        int v = Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255)), spread = v - (c >> 16 & 255);
        return c & 0xFF000000 | v << 16 | Math.max(0, v - spread * 24 / 100) << 8 | Math.max(0, v - spread * 78 / 100);
    }

    /** Medzipriestor má tie isté tóny ako tyrkysová krypta, len posunuté do kobaltovej. */
    private static int cobalt(int c) {
        int r = c >> 16 & 255, green = c >> 8 & 255, b = c & 255, spread = Math.max(green, b) - r;
        return c & 0xFF000000 | Math.min(255, r + spread * 15 / 100) << 16 | Math.min(255, r + spread * 49 / 100) << 8 | Math.min(255, Math.max(green, b) * 11 / 10);
    }

    public int ink() { return dark() ? tone(0xFFEDE3FF, 0xFFF0E8DC, 0xFFF0E8DC) : Ui.INK; }

    public int inkSoft() { return dark() ? tone(0xFFA98FD6, 0xFFB5A79C, 0xFFA3B3AE) : Ui.INK_SOFT; }

    public int inkOff() { return dark() ? tone(0xFF6B5A88, 0xFF6E6260, 0xFF5F6C6B) : Ui.INK_DISABLED; }

    /** Hlavná farba miesta (zvýraznenie, čísla poradia). */
    public int accent() { return dark() ? tone(0xFFB57BFF, 0xFFFF4A62, 0xFF35E6D5) : Ui.STAMP; }

    public int ruleColor() { return dark() ? tone(0xFF5B2DA8, 0xFF5E2430, 0xFF1F5656) : Ui.RULE; }

    /** Karta v zozname; {@code lit} ju zvýrazní (obsadené miesto, vybraný riadok). */
    public void card(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean lit) {
        if (!dark()) {
            Ui.card(g, x0, y0, x1, y1);
            return;
        }
        if (this != ELITE) {
            g.fill(x0, y0, x1, y1, lit ? tone(0, 0xFFB02338, 0xFF14938A) : tone(0, 0xFF443A40, 0xFF38434A));
            g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, lit ? tone(0, 0xFF2E1319, 0xFF0F2A2C) : tone(0, 0xFF211B22, 0xFF1C2127));
            g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x18FFFFFF);
            if (lit) g.fill(x0, y0, x0 + 2, y1, tone(0, 0xFFF0E8DC, 0xFFF0E8DC));
            return;
        }
        // Lakovaná doštička so zrezanými rohmi: strieborná hrana, vnútri fialový prechod; zvýraznená svieti.
        int edge = lit ? 0xFFA56CFF : 0xFF564A6C;
        g.fill(x0 + 1, y0, x1 - 1, y1, edge);
        g.fill(x0, y0 + 1, x1, y1 - 1, edge);
        g.fillGradient(x0 + 1, y0 + 1, x1 - 1, y1 - 1, lit ? 0xFF43207A : 0xFF241A34, lit ? 0xFF221038 : 0xFF150E20);
        g.fill(x0 + 2, y0 + 1, x1 - 2, y0 + 2, lit ? 0x60E2C9FF : 0x22FFFFFF);
        if (lit) {
            g.fill(x0 - 1, y0 + 2, x0, y1 - 2, 0x50A56CFF);
            g.fill(x1, y0 + 2, x1 + 1, y1 - 2, 0x50A56CFF);
            g.fill(x0 + 1, y0 + 2, x0 + 3, y1 - 2, 0xFFFF5CC0);
        }
    }

    // ---------------------------------------------------------------- rám

    /** Nakreslí celý rám s dvoma plochami; (left, top) je ľavý horný roh okna. */
    public void frame(GuiGraphicsExtractor g, int left, int top) {
        int x = left;
        int y = top + Ui.BOOK_Y;
        int x1 = left + Ui.W;
        int y1 = top + Ui.H;
        outer(g, x, top, x1, y1);
        switch (this) {
            case BOOK -> Ui.book(g, left, top);
            case BANK -> bank(g, x, y, x1, y1);
            case ATM -> atm(g, x, y, x1, y1);
            case TERMINAL -> terminal(g, x, y, x1, y1);
            case BOARD -> board(g, x, y, x1, y1);
            case MARKET -> market(g, x, y, x1, y1);
            case CITY -> city(g, x, y, x1, y1);
            case EXCHANGE -> exchange(g, x, y, x1, y1);
            case INSURANCE -> plate(g, x, y, x1, y1, 0xFF22365C, 0xFF16233E, Ui.BRASS, 0xFF22365C);
            case HOLDING -> plate(g, x, y, x1, y1, 0xFF1F3B2C, 0xFF12241B, Ui.BRASS_LIGHT, 0xFF1F3B2C);
            case REGISTER -> plate(g, x, y, x1, y1, 0xFF52372A, 0xFF22160E, Ui.BRASS_DARK, 0xFF2E1F16);
            case TRADE -> plate(g, x, y, x1, y1, 0xFF9E7A48, 0xFF4A3218, 0xFF6E4E2A, 0xFFB03A30);
            case PRESS -> plate(g, x, y, x1, y1, 0xFF2B2A2C, 0xFF111012, 0xFFB9B2A2, 0xFF2B2A2C);
            case INFLUENCE -> plate(g, x, y, x1, y1, 0xFF43204A, 0xFF1E0D22, Ui.BRASS_LIGHT, 0xFF43204A);
            case FX -> plate(g, x, y, x1, y1, 0xFF24606C, 0xFF12343B, Ui.BRASS, 0xFF24606C);
            case SHOP -> plate(g, x, y, x1, y1, 0xFFB98A55, 0xFF5E3F1F, 0xFF7A5530, 0xFF7A5530);
            case STATE -> plate(g, x, y, x1, y1, 0xFF7E1F2B, 0xFF3A0C14, Ui.BRASS, 0xFF7E1F2B);
            case COURT -> plate(g, x, y, x1, y1, 0xFF2F4F45, 0xFF14251F, Ui.BRASS_DARK, 0xFF2F4F45);
            case SHADOW -> plate(g, x, y, x1, y1, 0xFF2A2F3A, 0xFF10131A, Ui.BRASS_DARK, 0xFF2A2F3A);
            case WORLD -> plate(g, x, y, x1, y1, 0xFF1F4E5F, 0xFF0D2731, Ui.BRASS, 0xFF1F4E5F);
            case UNREST -> plate(g, x, y, x1, y1, 0xFF6E3320, 0xFF2E140C, Ui.BRASS_DARK, 0xFF6E3320);
            case WAR -> plate(g, x, y, x1, y1, 0xFF6B4A2B, 0xFF33220F, Ui.BRASS_DARK, 0xFF6B4A2B);
            case VELVET -> plate(g, x, y, x1, y1, 0xFF65152F, 0xFF2A0713, Ui.BRASS_LIGHT, 0xFF65152F);
            case GRAVE_RED, GRAVE_TEAL -> grave(g, x, y, x1, y1);
            case RIFT -> rift(g, x, y, x1, y1);
            case MASK -> lacquer(g, x, y, x1, y1);
            case OATH -> tablets(g, x, y, x1, y1);
            case MIND -> layers(g, x, y, x1, y1);
            case ELITE -> { }
        }
        if (this != BOOK) g.fill(left + Ui.LX0, top + Ui.RULE_Y, left + Ui.LX1, top + Ui.RULE_Y + 1, ruleColor());
    }

    /** Ľavá a pravá plocha (rovnaké miesta ako strany knihy). */
    private void panels(GuiGraphicsExtractor g, int x, int y, int x1, int y1, int color) {
        g.fill(x + 6, y + 3, x + Ui.SPINE - 1, y1 - 5, color);
        g.fill(x + Ui.SPINE + 1, y + 3, x1 - 6, y1 - 5, color);
    }

    private static void rivet(GuiGraphicsExtractor g, int x, int y, int face, int hi, int dark) {
        g.fill(x, y, x + 3, y + 3, face);
        g.fill(x, y, x + 2, y + 1, hi);
        g.fill(x, y, x + 1, y + 2, hi);
        g.fill(x + 1, y + 2, x + 3, y + 3, dark);
        g.fill(x + 2, y + 1, x + 3, y + 3, dark);
    }

    private void bank(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Kamenný pult: kvádre so škárami, mosadzná lišta, dve svetlé dosky, medzi nimi mosadzná mriežka.
        int stone = 0xFF8C877D;
        g.fill(x, y, x1, y1, 0xFF4A4741);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, stone);
        for (int row = 0; y + 1 + row * 12 < y1 - 1; row++) {
            int ry = y + 1 + row * 12;
            g.fill(x + 1, ry, x1 - 1, ry + 1, 0xFF77726A);
            for (int bx = x + 1 + (row % 2) * 16; bx < x1 - 1; bx += 32) g.fill(bx, ry, bx + 1, Math.min(y1 - 1, ry + 12), 0xFF77726A);
            g.fill(x + 1, ry + 1, x1 - 1, ry + 2, 0x18FFFFFF);
        }
        g.fill(x + 3, y + 1, x1 - 3, y + 3, Ui.BRASS_DARK);
        g.fill(x + 3, y + 1, x1 - 3, y + 2, Ui.BRASS);
        // Dosky s mosadzným lemom.
        lip(g, x + 5, y + 2, x + Ui.SPINE, y1 - 4);
        lip(g, x + Ui.SPINE, y + 2, x1 - 5, y1 - 4);
        panels(g, x, y, x1, y1, paper());
        // Mriežka priehradky medzi doskami.
        g.fill(x + Ui.SPINE - 2, y + 2, x + Ui.SPINE + 2, y1 - 4, 0xFF4A4741);
        for (int by = y + 6; by < y1 - 8; by += 14) {
            g.fill(x + Ui.SPINE - 3, by, x + Ui.SPINE + 3, by + 2, Ui.BRASS);
            g.fill(x + Ui.SPINE - 3, by + 1, x + Ui.SPINE + 3, by + 2, Ui.BRASS_DARK);
        }
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 4, Ui.BRASS_DARK);
        int[][] r = {{x + 2, y + 5}, {x1 - 5, y + 5}, {x + 2, y1 - 8}, {x1 - 5, y1 - 8}};
        for (int[] p : r) rivet(g, p[0], p[1], Ui.BRASS, Ui.BRASS_LIGHT, Ui.BRASS_DARK);
    }

    private static void lip(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, Ui.BRASS_DARK);
        g.fill(x0, y0, x1, y0 + 1, Ui.BRASS);
    }

    private void atm(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Oceľová skriňa s nitmi, dva displeje v tmavom ráme, uprostred klávesnica a štrbina na kartu.
        g.fill(x, y, x1, y1, 0xFF1C2229);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xFF4B5763);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, 0xFF7C8A97);
        g.fill(x + 1, y + 1, x + 2, y1 - 1, 0xFF6A7784);
        for (int sy = y + 8; sy < y1 - 4; sy += 3) g.fill(x1 - 4, sy, x1 - 2, sy + 1, 0xFF3A444E);
        g.fill(x + 4, y + 1, x + Ui.SPINE + 1, y1 - 3, 0xFF15191E);
        g.fill(x + Ui.SPINE - 1, y + 1, x1 - 4, y1 - 3, 0xFF15191E);
        panels(g, x, y, x1, y1, paper());
        // Jemné riadkovanie displeja.
        for (int sy = y + 4; sy < y1 - 5; sy += 4) {
            g.fill(x + 6, sy, x + Ui.SPINE - 1, sy + 1, 0x08000000);
            g.fill(x + Ui.SPINE + 1, sy, x1 - 6, sy + 1, 0x08000000);
        }
        // Klávesnica 3 × 4 a štrbina na kartu v strednom stĺpiku.
        int cx = x + Ui.SPINE;
        g.fill(cx - 1, y + 1, cx + 1, y1 - 3, 0xFF2B333B);
        int ky = y1 - 70;
        for (int r = 0; r < 4; r++) {
            g.fill(cx - 1, ky + r * 8, cx + 1, ky + r * 8 + 6, 0xFF9AA6B1);
        }
        g.fill(cx - 1, y + 20, cx + 1, y + 44, Ui.BRASS);
        int[][] r = {{x + 2, y + 3}, {x1 - 5, y + 3}, {x + 2, y1 - 6}, {x1 - 5, y1 - 6}};
        for (int[] p : r) rivet(g, p[0], p[1], 0xFF9AA6B1, 0xFFD8E0E7, 0xFF2B333B);
    }

    private void terminal(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Tmavé zariadenie so zrezanými rohmi; vľavo bloček s ozubeným okrajom, vpravo displej.
        int body = 0xFF26292E;
        g.fill(x + 3, y, x1 - 3, y1, body);
        g.fill(x, y + 3, x1, y1 - 3, body);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, body);
        g.fill(x + 3, y, x1 - 3, y + 1, 0xFF4A4F57);
        g.fill(x + 3, y1 - 1, x1 - 3, y1, 0xFF0E0F11);
        // Dva displeje s tmavým rámom.
        g.fill(x + 4, y + 1, x + Ui.SPINE, y1 - 3, 0xFF0E0F11);
        g.fill(x + Ui.SPINE, y + 1, x1 - 4, y1 - 3, 0xFF0E0F11);
        panels(g, x, y, x1, y1, paper());
        // Ozubený dolný okraj bločku.
        for (int zx = x + 6; zx < x + Ui.SPINE - 1; zx += 4) g.fill(zx, y1 - 6, zx + 2, y1 - 5, 0xFF0E0F11);
        // Štrbina na kartu a kontrolky v strede.
        g.fill(x + Ui.SPINE - 1, y + 10, x + Ui.SPINE + 1, y + 50, 0xFF050506);
        g.fill(x + Ui.SPINE - 1, y1 - 30, x + Ui.SPINE + 1, y1 - 27, 0xFF3FAF4A);
        g.fill(x + Ui.SPINE - 1, y1 - 24, x + Ui.SPINE + 1, y1 - 21, 0xFFD9A92B);
        g.fill(x + Ui.SPINE - 1, y1 - 18, x + Ui.SPINE + 1, y1 - 15, 0xFFB8322A);
    }

    private void board(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Dubový rám s letokruhmi, korok s bodkami, dva pripnuté listy s tieňom.
        int oak = 0xFF7A5230;
        g.fill(x, y, x1, y1, 0xFF3D2814);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, oak);
        for (int gy = y + 2; gy < y1 - 1; gy += 5) g.fill(x + 1, gy, x1 - 1, gy + 1, 0xFF6C4728);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, 0xFF9A6B40);
        int cork = 0xFFB88A55;
        g.fill(x + 4, y + 1, x1 - 4, y1 - 3, cork);
        int seed = 7;
        for (int i = 0; i < 260; i++) {
            seed = seed * 1103515245 + 12345;
            int px = x + 5 + Math.floorMod(seed >> 8, Ui.W - 10);
            int py = y + 2 + Math.floorMod(seed >> 3, y1 - y - 6);
            g.fill(px, py, px + 1, py + 1, (seed & 1) == 0 ? 0xFF9C7140 : 0xFFCDA16A);
        }
        // Listy: tieň, papier, špendlíky.
        g.fill(x + 8, y + 5, x + Ui.SPINE + 1, y1 - 3, 0x40000000);
        g.fill(x + Ui.SPINE + 3, y + 5, x1 - 4, y1 - 3, 0x40000000);
        panels(g, x, y, x1, y1, paper());
        pin(g, x + 12, y + 4, 0xFFB8322A);
        pin(g, x + Ui.SPINE - 8, y + 4, 0xFF2B5FA8);
        pin(g, x + Ui.SPINE + 7, y + 4, 0xFF3F8F3A);
        pin(g, x1 - 13, y + 4, 0xFFB8322A);
    }

    private static void pin(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 4, y + 4, color);
        g.fill(x, y, x + 2, y + 1, 0x80FFFFFF);
        g.fill(x + 1, y + 4, x + 3, y + 5, 0x60000000);
    }

    private void market(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Stánok: drevené dosky, hore pruhovaná markíza so zúbkami, dve svetlé dosky pultu.
        g.fill(x, y, x1, y1, 0xFF3D2814);
        for (int py = y + 1; py < y1 - 1; py += 8) {
            g.fill(x + 1, py, x1 - 1, Math.min(y1 - 1, py + 8), (py / 8) % 2 == 0 ? 0xFF8B6234 : 0xFF835B2F);
            g.fill(x + 1, py, x1 - 1, py + 1, 0xFF5E3F1F);
        }
        panels(g, x, y, x1, y1, paper());
        for (int py = y + 18; py < y1 - 6; py += 18) {
            g.fill(x + 6, py, x + Ui.SPINE - 1, py + 1, 0x14603A10);
            g.fill(x + Ui.SPINE + 1, py, x1 - 6, py + 1, 0x14603A10);
        }
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 4, 0xFF5E3F1F);
        // Markíza cez celý stánok (nad plochami je len 3 px, preto zúbky siahajú do okraja).
        int stripe = 10;
        for (int sx = x; sx < x1; sx += stripe) {
            int c = (sx - x) / stripe % 2 == 0 ? 0xFFB8322A : 0xFFF1E4C4;
            g.fill(sx, y - 3, Math.min(x1, sx + stripe), y + 3, c);
            g.fill(sx + 2, y + 3, Math.min(x1, sx + stripe - 2), y + 5, c);
        }
        g.fill(x, y - 3, x1, y - 2, 0x40FFFFFF);
        // Klince v rohoch dosiek.
        int[][] r = {{x + 2, y + 8}, {x1 - 5, y + 8}, {x + 2, y1 - 6}, {x1 - 5, y1 - 6}};
        for (int[] p : r) rivet(g, p[0], p[1], 0xFF6E6A63, 0xFFB0ABA2, 0xFF3A3834);
    }

    private void city(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Úradná listina: modrý rám so zlatým dvojitým lemom a pečať v strede dole.
        int navy = 0xFF1F2E44;
        g.fill(x, y, x1, y1, 0xFF0F1724);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, navy);
        g.fill(x + 2, y + 2, x1 - 2, y + 3, Ui.BRASS_DARK);
        g.fill(x + 2, y1 - 3, x1 - 2, y1 - 2, Ui.BRASS_DARK);
        g.fill(x + 2, y + 2, x + 3, y1 - 2, Ui.BRASS_DARK);
        g.fill(x1 - 3, y + 2, x1 - 2, y1 - 2, Ui.BRASS_DARK);
        g.fill(x + 4, y + 1, x + Ui.SPINE, y1 - 3, Ui.BRASS);
        g.fill(x + Ui.SPINE, y + 1, x1 - 4, y1 - 3, Ui.BRASS);
        panels(g, x, y, x1, y1, paper());
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 4, navy);
        // Pečať: červený vosk so zlatým stredom.
        int sx = x + Ui.SPINE - 6;
        int sy = y1 - 16;
        g.fill(sx + 2, sy, sx + 10, sy + 12, 0xFF9B2C1F);
        g.fill(sx, sy + 2, sx + 12, sy + 10, 0xFF9B2C1F);
        g.fill(sx + 4, sy + 4, sx + 8, sy + 8, Ui.BRASS);
        g.fill(sx + 2, sy + 2, sx + 4, sy + 3, 0x50FFFFFF);
    }

    private void plate(GuiGraphicsExtractor g, int x, int y, int x1, int y1, int face, int dark, int lip, int spine) {
        g.fill(x, y, x1, y1, dark);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, face);
        g.fill(x + 5, y + 2, x + Ui.SPINE, y1 - 4, lip);
        g.fill(x + Ui.SPINE, y + 2, x1 - 5, y1 - 4, lip);
        panels(g, x, y, x1, y1, paper());
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 4, spine);
    }

    // ---------------------------------------------------------------- Elita

    private static final int E_BLACK = 0xFF0B0810, E_LACQUER = 0xFF140D1D, E_SILVER = 0xFFCFCCDC, E_SILVER_DARK = 0xFF6E6C7C, E_VIOLET = 0xFF8A3FF0, E_VIOLET_HI = 0xFFC9A2FF, E_PINK = 0xFFFF4FB8;
    /** Presah maľovaného rámu okolo okna; rovnaké čísla má tools/art/elite/gui.py. */
    private static final int ELITE_X = 40, ELITE_TOP = 50, ELITE_BOTTOM = 22;

    private static net.minecraft.resources.Identifier eliteTexture(String name) { return net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.economy.RealmsEconomy.MODID, "textures/gui/elite/" + name + ".png"); }

    /** Hmyz zhora z obrázka pravej polovice (telo vľavo); druhá polovica sa zrkadlí, {@code flap} 0..1 krídla sklápa. */
    public static void wings(GuiGraphicsExtractor g, net.minecraft.resources.Identifier half, int cx, int cy, int size, double flap) {
        int w = (int) Math.max(2, Math.round(size * flap)), y0 = cy - size / 2;
        g.blit(half, cx, y0, cx + w, y0 + size, 0, 1, 0, 1);
        g.blit(half, cx - w, y0, cx, y0 + size, 1, 0, 0, 1);
    }

    /** Miesto pre ikonu na ľavej strane záložky. */
    public static final int TAB_ICON = 18;

    public static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color, int light) {
        for (int i = -r; i <= r; i++) {
            int w = r - Math.abs(i);
            g.fill(cx - w, cy + i, cx + w + 1, cy + i + 1, i < 0 ? light : color);
        }
        g.fill(cx, cy - r + 1, cx + 1, cy, 0xFFFFFFFF);
    }


    // ---------------------------------------------------------------- krypta Nekromanta

    private static final int G_IRON = 0xFF1B181E, G_IRON_HI = 0xFF3C3740, G_BONE = 0xFFD9CFBB, G_BONE_DARK = 0xFF8F8472;

    /** Plamienok duše s dvoma očami; {@code s} je veľkosť bodu. */
    public static void soul(GuiGraphicsExtractor g, int cx, int cy, int s, int main, int light, double wave) {
        int[] rows = {1, 1, 2, 2, 3, 3, 3, 3, 2};
        for (int i = 0; i < rows.length; i++) {
            int bend = (int) Math.round(wave * (4 - i) * 0.4) * s;
            if (i > 4) bend = 0;
            int y = cy + (i - 5) * s, w = rows[i];
            g.fill(cx + bend - w * s, y, cx + bend + w * s, y + s, main);
            if (w > 1) g.fill(cx + bend - (w - 1) * s, y, cx + bend + (w - 1) * s, y + s, light);
        }
        g.fill(cx - 2 * s, cy, cx - s, cy + 2 * s, 0xFF120C12);
        g.fill(cx + s, cy, cx + 2 * s, cy + 2 * s, 0xFF120C12);
    }

    /** Lebka 11 x 11 bodov, z ktorej očí svieti farba Nekromanta. */
    private void skull(GuiGraphicsExtractor g, int cx, int cy, int s) {
        int[] rows = {3, 4, 5, 5, 5, 5, 4, 3, 3, 3};
        for (int i = 0; i < rows.length; i++) {
            int y = cy + (i - 5) * s;
            g.fill(cx - rows[i] * s, y, cx + rows[i] * s, y + s, G_BONE_DARK);
            g.fill(cx - (rows[i] - 1) * s, y, cx + rows[i] * s - (i < 6 ? 2 : 1) * s, y + s, i < 3 ? 0xFFF1E9D8 : G_BONE);
        }
        for (int side = -1; side <= 1; side += 2) {
            int ex = cx + (side < 0 ? -4 : 1) * s;
            g.fill(ex, cy - 2 * s, ex + 3 * s, cy + s, 0xFF120C12);
            g.fill(ex + s, cy - s, ex + 2 * s, cy, accent());
        }
        g.fill(cx - s / 2 - 1, cy + s, cx + s / 2 + 1, cy + 2 * s, 0xFF120C12);
        for (int k = -2; k <= 2; k += 2) g.fill(cx + k * s - s / 2, cy + 3 * s, cx + k * s + s - s / 2 - 1, cy + 5 * s, 0xFF3A3028);
    }

    private void grave(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Čierne železo s nitmi, dve bridlicové dosky v tmavom leme, medzi nimi kostená chrbtica.
        g.fill(x, y, x1, y1, 0xFF09070A);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, G_IRON);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, G_IRON_HI);
        g.fill(x + 1, y + 1, x + 2, y1 - 1, G_IRON_HI);
        int lip = tone(0, 0xFF6A1626, 0xFF10605C);
        g.fill(x + 5, y + 2, x + Ui.SPINE, y1 - 4, lip);
        g.fill(x + Ui.SPINE, y + 2, x1 - 5, y1 - 4, lip);
        panels(g, x, y, x1, y1, paper());
        for (int half = 0; half < 2; half++) {
            int a = half == 0 ? x + 6 : x + Ui.SPINE + 1, b = half == 0 ? x + Ui.SPINE - 1 : x1 - 6;
            g.fill(a, y + 3, b, y + 4, 0x30FFFFFF);
            // Žiara hrobu zdola.
            for (int i = 0; i < 14; i++) g.fill(a, y1 - 6 - i, b, y1 - 5 - i, (0x20 - i * 2) << 24 | accent() & 0xFFFFFF);
        }
        for (int vy = y + 5; vy < y1 - 10; vy += 9) {
            int cx = x + Ui.SPINE;
            g.fill(cx - 1, vy, cx + 1, vy + 9, G_BONE_DARK);
            g.fill(cx - 3, vy + 1, cx + 3, vy + 6, G_BONE_DARK);
            g.fill(cx - 3, vy + 1, cx + 2, vy + 5, G_BONE);
            g.fill(cx - 5, vy + 2, cx - 3, vy + 4, G_BONE_DARK);
            g.fill(cx + 3, vy + 2, cx + 5, vy + 4, G_BONE_DARK);
            g.fill(cx - 1, vy + 2, cx + 1, vy + 4, accent());
        }
        int[][] r = {{x + 2, y + 4}, {x1 - 5, y + 4}, {x + 2, y1 - 8}, {x1 - 5, y1 - 8}};
        for (int[] p : r) rivet(g, p[0], p[1], 0xFF5A5460, 0xFF8E8794, 0xFF0B090C);
    }

    private void rift(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Dva nočné pláty v striebornom ráme. Predel je rez: horná a dolná polovica na seba nesedia a medzi nimi svieti priestor.
        g.fill(x, y, x1, y1, 0xFF060812);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xFF8D9BBD);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, 0xFFEEF2FC);
        g.fill(x + 3, y + 2, x1 - 3, y1 - 3, 0xFF16224E);
        panels(g, x, y, x1, y1, paper());
        int cx = x + Ui.SPINE, mid = (y + y1) / 2;
        for (int half = 0; half < 2; half++) {
            int a = half == 0 ? x + 6 : cx + 1, b = half == 0 ? cx - 1 : x1 - 6;
            for (int i = 0; i < 16; i++) g.fill(a, y1 - 6 - i, b, y1 - 5 - i, 0x22 - i * 2 << 24 | 0x2450E0);
            for (int i = 0; i < 34; i++) {
                int sx = a + 2 + Math.floorMod(i * 7919 + half * 331, b - a - 4), sy = y + 6 + Math.floorMod(i * 5407 + half * 97, y1 - y - 14);
                g.fill(sx, sy, sx + 1, sy + 1, i % 5 == 0 ? 0x66D3E4FF : 0x384F86FF);
            }
        }
        for (int vy = y + 4; vy < y1 - 6; vy++) {
            int off = vy < mid - 4 ? -2 : vy > mid + 4 ? 2 : (vy - mid) / 2;
            g.fill(cx - 4 + off, vy, cx + 4 + off, vy + 1, 0xFF0A0F24);
            g.fill(cx - 4 + off, vy, cx - 3 + off, vy + 1, 0xFF8D9BBD);
            g.fill(cx + 3 + off, vy, cx + 4 + off, vy + 1, 0xFF8D9BBD);
            g.fill(cx - 1 + off, vy, cx + 1 + off, vy + 1, vy % 11 < 2 ? 0xFFEEF2FC : 0xFF4F86FF);
        }
        for (int i = -9; i <= 9; i++) g.fill(cx + i - 1, mid - i / 3, cx + i + 1, mid - i / 3 + 1, 0xFFFFFFFF);
    }

    /** Dve lakované dosky v striebornej niti; medzi nimi stúpa dym. */
    private void lacquer(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        g.fill(x, y, x1, y1, 0xFF08070A);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xFF8C8798);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, 0xFFF1EFF5);
        g.fill(x + 3, y + 2, x1 - 3, y1 - 3, 0xFF0E0C12);
        panels(g, x, y, x1, y1, paper());
        int cx = x + Ui.SPINE;
        double now = (System.currentTimeMillis() % 100000L) / 1000.0;
        for (int half = 0; half < 2; half++) {
            int a = half == 0 ? x + 6 : cx + 1, b = half == 0 ? cx - 1 : x1 - 6;
            for (int i = 0; i < 26; i++) g.fill(a, y1 - 6 - i, b, y1 - 5 - i, 0x1C - i * 2 / 3 << 24 | 0xB9B4C6);
        }
        g.fill(cx - 5, y + 3, cx + 5, y1 - 5, 0xFF0E0C12);
        for (int i = 0; i < 26; i++) {
            int size = 2 + i % 3 * 2, py = y1 - 8 - (int) ((now * 9 + i * 41) % (y1 - y - 16)), px = cx - size / 2 + (int) Math.round(Math.sin(now * 0.8 + i * 1.9) * 3);
            g.fill(px, Math.max(y + 3, py - size), px + size, py, i % 4 == 0 ? 0x90D9D5E2 : 0x705B5666);
        }
    }

    /** Zákulisie: čierna opona so záhybmi, strieborný rám, nad oknom biela maska a po stranách dym. */
    private void backstage(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        int ax = x - 26, ay = top - 20, bx = x1 + 26, by = y1 + 14, mx = (x + x1) / 2;
        double now = (System.currentTimeMillis() % 100000L) / 1000.0;
        g.fill(ax, ay, bx, by, 0xFF08070A);
        int[] fold = {0xFF1A1820, 0xFF211E28, 0xFF2A2733, 0xFF211E28, 0xFF17151C, 0xFF121016};
        for (int i = ax + 1; i < bx - 1; i += 2) g.fill(i, ay + 1, Math.min(i + 2, bx - 1), by - 1, fold[(i - ax) / 2 % fold.length]);
        bar(g, ax, ay, bx, ay + 3, 0xFFF1EFF5, 0xFF8C8798);
        bar(g, ax, by - 3, bx, by, 0xFF8C8798, 0xFF45414F);
        bar(g, ax, ay, ax + 3, by, 0xFFF1EFF5, 0xFF8C8798);
        bar(g, bx - 3, ay, bx, by, 0xFF8C8798, 0xFF45414F);
        for (int i = 0; i < 34; i++) {
            boolean left = i % 2 == 0;
            int size = 3 + i % 4 * 2, py = by - (int) ((now * 7 + i * 53) % (by - ay + 20)), px = (left ? ax - 2 : bx - 6) + (int) Math.round(Math.sin(now * 0.6 + i * 2.1) * 9);
            g.fill(px, py - size, px + size, py, i % 5 == 0 ? 0x70D9D5E2 : 0x604A4655);
        }
        int cy = ay + 1;
        for (int dy = -16; dy <= 18; dy++) {
            int half = dy < 2 ? 13 : 13 - (dy - 2) * (dy - 2) / 22, y0 = cy + dy;
            if (dy < -13) half = 13 - (-13 - dy) * 3;
            g.fill(mx - half - 1, y0, mx + half + 1, y0 + 1, 0xFF08070A);
            g.fill(mx - half, y0, mx + half, y0 + 1, 0xFFF1EFF5);
            g.fill(mx + half - 3, y0, mx + half, y0 + 1, 0xFFC2BDCE);
        }
        for (int s = -1; s <= 1; s += 2) {
            int ex = mx + s * 6;
            g.fill(ex - 4, cy - 4, ex + 4, cy - 1, 0xFF100E14);
            g.fill(ex - 3, cy - 1, ex + 3, cy, 0xFF100E14);
            g.fill(ex - 4, cy - 8, ex + 4, cy - 7, 0xFF8C8798);
        }
        g.fill(mx - 1, cy + 1, mx + 1, cy + 6, 0xFFC2BDCE);
        g.fill(mx - 4, cy + 10, mx + 4, cy + 11, 0xFF100E14);
    }

    /** Dve dosky z čierneho mramoru v zlatom ráme, spojené reťazou s pečaťou. */
    private void tablets(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        g.fill(x, y, x1, y1, 0xFF0B0A0D);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xFF8A6526);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, 0xFFF2CF7A);
        g.fill(x + 1, y + 1, x + 2, y1 - 1, 0xFFC99A3A);
        g.fill(x + 3, y + 2, x1 - 3, y1 - 3, 0xFF0B0A0D);
        panels(g, x, y, x1, y1, paper());
        int cx = x + Ui.SPINE;
        // Žily v mramore: každá ide po svojej lomenej čiare.
        for (int half = 0; half < 2; half++) {
            int a = half == 0 ? x + 6 : cx + 1, b = half == 0 ? cx - 1 : x1 - 6;
            for (int v = 0; v < 5; v++) {
                double px = a + (b - a) * (0.1 + v * 0.21);
                for (int py = y + 3; py < y1 - 5; py++) {
                    px += Math.sin(py * 0.09 + v * 2.1 + half) * 0.7 + Math.sin(py * 0.31 + v) * 0.35 + (v % 2 == 0 ? 0.18 : -0.18);
                    if (px >= a && px < b - 1) g.fill((int) px, py, (int) px + 1, py + 1, (py + v * 17) % 23 < 5 ? 0x26F2CF7A : 0x0EFFF3D8);
                }
            }
            // Vysekané rohy so zlatom.
            for (int c = 0; c < 2; c++) for (int r = 0; r < 2; r++) {
                int ox = c == 0 ? a + 1 : b - 8, oy = r == 0 ? y + 4 : y1 - 13;
                g.fill(ox, r == 0 ? oy : oy + 6, ox + 7, r == 0 ? oy + 1 : oy + 7, 0xFF8A6526);
                g.fill(c == 0 ? ox : ox + 6, oy, c == 0 ? ox + 1 : ox + 7, oy + 7, 0xFF8A6526);
            }
        }
        g.fill(cx - 5, y + 3, cx + 5, y1 - 5, 0xFF0B0A0D);
        for (int py = y + 5, n = 0; py < y1 - 12; py += 7, n++) {
            if (n % 2 == 0) {
                g.fill(cx - 3, py, cx + 3, py + 8, 0xFFC99A3A);
                g.fill(cx - 3, py, cx + 3, py + 1, 0xFFF2CF7A);
                g.fill(cx - 3, py, cx - 2, py + 8, 0xFFF2CF7A);
                g.fill(cx - 1, py + 2, cx + 1, py + 6, 0xFF0B0A0D);
            } else g.fill(cx - 1, py - 1, cx + 1, py + 9, 0xFFE0B458);
        }
        seal(g, cx, (y + y1) / 2, 9);
    }

    /** Okrúhla pečať s vyrytými váhami. */
    /** Dve vrstvy mysle: vľavo svetlý porcelánový rám s tyrkysom, vpravo bronz s jantárom; medzi nimi šev s cestou bludiska. */
    private void layers(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        int cx = x + Ui.SPINE;
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0;
        g.fill(x, y, x1, y1, 0xFF071216);
        g.fill(x + 1, y + 1, cx, y1 - 1, 0xFFD8D0C0);
        g.fill(x + 1, y + 1, cx, y + 2, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 2, y1 - 1, 0xFFFFFFFF);
        g.fill(cx, y + 1, x1 - 1, y1 - 1, 0xFF5E3A22);
        g.fill(cx, y + 1, x1 - 1, y + 2, 0xFFC98A55);
        g.fill(x + 4, y + 2, cx, y1 - 4, 0xFF35DCD6);
        g.fill(cx, y + 2, x1 - 4, y1 - 4, 0xFFFFA24A);
        panels(g, x, y, x1, y1, paper());
        g.fill(cx + 1, y + 3, x1 - 6, y1 - 5, 0xFF1C1412);
        // Pôdorys bludiska v pozadí: rovnaké chodby na oboch stranách, len inej farby.
        for (int half = 0; half < 2; half++) {
            int a = half == 0 ? x + 6 : cx + 1, b = half == 0 ? cx - 1 : x1 - 6, c = half == 0 ? 0x1435DCD6 : 0x14FFA24A;
            for (int row = 0; row < 14; row++) for (int col = 0; col < 13; col++) {
                int px = a + 3 + col * 15, py = y + 6 + row * 15, turn = Math.floorMod(row * 7 + col * 13 + row * col * 3, 4);
                if (turn < 2) g.fill(px, py, Math.min(b, px + 15), py + 1, c);
                else if (turn == 2) g.fill(px, py, px + 1, Math.min(y1 - 5, py + 15), c);
            }
            for (int i = 0; i < 12; i++) g.fill(a, y1 - 6 - i, b, y1 - 5 - i, 0x1C - i * 2 << 24 | (half == 0 ? 0x35DCD6 : 0xFFA24A));
        }
        g.fill(cx - 5, y + 3, cx + 5, y1 - 5, 0xFF071216);
        g.fill(cx - 4, y + 3, cx - 3, y1 - 5, 0xFFF3EEE3);
        g.fill(cx + 3, y + 3, cx + 4, y1 - 5, 0xFF8D5A35);
        // Meander, po ktorom beží myšlienka zhora dolu.
        int len = y1 - y - 14;
        for (int i = 0; i < len; i++) {
            int step = i % 12, off = step < 6 ? -2 : 1;
            double lit = Math.max(0, 1 - Math.floorMod((int) (now * 40) - i, 90) / 26.0);
            int c = i < len / 2 ? 0x35DCD6 : 0xFFA24A;
            g.fill(cx + (step == 0 || step == 6 ? -2 : off), y + 5 + i, cx + (step == 0 || step == 6 ? 2 : off + 1), y + 6 + i, 90 + (int) (165 * lit) << 24 | c);
        }
    }

    /** Porcelánová veža s medenou strechou; {@code dir} −1 rastie nahor, +1 je jej odraz v podvedomí. */
    private static void spire(GuiGraphicsExtractor g, int cx, int base, int w, int h, int dir, double now) {
        boolean warm = dir > 0;
        int wall = warm ? 0xFF4A3022 : 0xFFF3EEE3, shade = warm ? 0xFF2B1A14 : 0xFFB3A994, soft = warm ? 0xFF3A251A : 0xFFD8D0C0, light = warm ? 0xFFA24A : 0x35DCD6;
        int y0 = dir < 0 ? base - h : base, a = cx - w / 2, b = a + w;
        g.fill(a - 1, y0, b + 1, y0 + h, 0xFF071216);
        g.fill(a, y0, b, y0 + h, wall);
        g.fill(b - Math.max(2, w / 4), y0, b, y0 + h, shade);
        for (int k = 0; k < h; k += 7) {
            int py = dir < 0 ? base - k - 1 : base + k;
            g.fill(a, py, b - Math.max(2, w / 4), py + 1, soft);
        }
        for (int k = 5, n = 0; k + 8 < h; k += 13, n++) {
            int py = dir < 0 ? base - k - 7 : base + k, glow = 150 + (int) (105 * Math.max(0, Math.sin(now * 0.8 + cx * 0.7 + n * 1.9)));
            for (int wx = a + 2; wx + 2 <= b - Math.max(2, w / 4); wx += 5) {
                g.fill(wx, py, wx + 2, py + 6, 0xFF071216);
                g.fill(wx, py, wx + 2, py + 6, glow << 24 | light);
            }
        }
        int tip = dir < 0 ? y0 : y0 + h;
        g.fill(a - 2, dir < 0 ? tip - 2 : tip, b + 2, dir < 0 ? tip : tip + 2, 0xFF8D5A35);
        for (int k = 0; w / 2 + 2 - k * 2 / 3 > 0; k++) {
            int half = w / 2 + 2 - k * 2 / 3, py = dir < 0 ? tip - 3 - k : tip + 2 + k;
            g.fill(cx - half - 1, py, cx + half + 1, py + 1, 0xFF071216);
            g.fill(cx - half, py, cx + half, py + 1, k % 3 == 0 ? 0xFF5E3A22 : 0xFFC98A55);
            g.fill(cx + half / 2, py, cx + half, py + 1, 0xFF8D5A35);
        }
    }

    /** Mesto mysle okolo okna: hore biele veže, dole to isté mesto prevrátené v bronze; po bokoch jeden sa mení na druhé. */
    private void mirrored(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0;
        int mid = (top + y1) / 2, mx = (x + x1) / 2;
        int[][] side = {{-9, 14, 82}, {-24, 11, 52}, {-35, 7, 26}};
        for (int s = -1; s <= 1; s += 2) for (int[] t : side) {
            int cx = s < 0 ? x + t[0] : x1 - t[0];
            spire(g, cx, mid, t[1], t[2], -1, now);
            spire(g, cx, mid, t[1], t[2], 1, now);
        }
        for (int s = 0; s < 2; s++) {
            int a = s == 0 ? x - 42 : x1 - 2, b = s == 0 ? x + 2 : x1 + 42;
            bar(g, a, mid - 4, b, mid, 0xFFFFFFFF, 0xFFD8D0C0);
            bar(g, a, mid, b, mid + 4, 0xFFC98A55, 0xFF5E3A22);
        }
        int[][] row = {{0, 18, 14}, {-17, 11, 7}, {17, 11, 7}, {-31, 8, 3}, {31, 8, 3}};
        for (int i = row.length - 1; i >= 0; i--) {
            spire(g, mx + row[i][0], top + 2, row[i][1], row[i][2], -1, now);
            spire(g, mx + row[i][0], y1 - 2, row[i][1], row[i][2], 1, now);
        }
        // Myšlienky letia oblúkom z prostrednej veže do bočných.
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 26; i++) {
            double k = (i + now * 1.6 % 1) / 26;
            int px = mx + (int) (s * (30 + k * (x1 - mx - 22))), py = top - 4 - (int) (Math.sin(k * Math.PI) * 13) + (int) (k * 12);
            boolean big = (i + (int) (now * 1.6)) % 5 == 0;
            g.fill(px, py, px + (big ? 2 : 1), py + (big ? 2 : 1), big ? 0xFFD8FFFB : 0xA035DCD6);
        }
    }

    private static void seal(GuiGraphicsExtractor g, int cx, int cy, int r) {
        Ui.disc(g, cx, cy, r + 1, 0, 0xFF0B0A0D);
        Ui.disc(g, cx, cy, r, 0, 0xFFC99A3A);
        Ui.disc(g, cx, cy, r, r - 1, 0xFFF2CF7A);
        Ui.disc(g, cx, cy, r - 3, r - 4, 0xFF8A6526);
        int w = r / 2;
        g.fill(cx - 1, cy - w, cx + 1, cy + w, 0xFF5E431A);
        g.fill(cx - w, cy - w + 1, cx + w, cy - w + 2, 0xFF5E431A);
        g.fill(cx - w - 1, cy + 1, cx - w + 2, cy + 2, 0xFF5E431A);
        g.fill(cx + w - 2, cy + 1, cx + w + 1, cy + 2, 0xFF5E431A);
    }

    /** Súdna sieň: stupne, kanelované stĺpy z čierneho mramoru so zlatými hlavicami, preklad a váhy, ktoré sa pomaly vyvažujú. */
    private void courthouse(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        int ax = x - 28, ay = top - 14, bx = x1 + 28, by = y1 + 4, mx = (x + x1) / 2;
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0;
        g.fill(ax + 4, ay, bx - 4, by, 0xFF0B0A0D);
        g.fillGradient(ax + 5, ay, bx - 5, by, 0xFF1D1B22, 0xFF121116);
        for (int k = 0; k < 3; k++) {
            int out = k * 5, sy = by + k * 5;
            g.fill(ax - out, sy, bx + out, sy + 6, 0xFF0B0A0D);
            g.fill(ax - out + 1, sy, bx + out - 1, sy + 5, 0xFF2A282F);
            g.fill(ax - out + 1, sy, bx + out - 1, sy + 1, 0xFFC99A3A);
        }
        for (int s = 0; s < 2; s++) {
            int cx = s == 0 ? ax + 1 : bx - 23;
            g.fill(cx, ay + 8, cx + 22, by, 0xFF0B0A0D);
            int[] flute = {0xFF1B1A20, 0xFF35333C, 0xFF4A4853, 0xFF2B2931};
            for (int i = 0; i < 20; i++) g.fill(cx + 1 + i, ay + 18, cx + 2 + i, by - 8, flute[i % 4]);
            for (int k = 0; k < 3; k++) {
                bar(g, cx - k, ay + 8 + (2 - k) * 4, cx + 22 + k, ay + 12 + (2 - k) * 4, 0xFFF2CF7A, k == 1 ? 0xFF8A6526 : 0xFFC99A3A);
            }
            bar(g, cx - 1, by - 8, cx + 23, by - 4, 0xFFF2CF7A, 0xFFC99A3A);
            bar(g, cx - 2, by - 4, cx + 24, by, 0xFFC99A3A, 0xFF8A6526);
            // Vyryté riadky zákona, vždy jeden sa rozsvieti.
            for (int k = 0; k < 9; k++) {
                int ly = ay + 34 + k * (by - ay - 60) / 9, w = 6 + Math.floorMod(k * 5 + s * 3, 9);
                double lit = Math.max(0, Math.sin(now * 0.9 - k * 0.7 + s * 2));
                g.fill(cx + 11 - w / 2, ly, cx + 11 + w / 2, ly + 2, (int) (70 + 170 * lit) << 24 | 0xFFB52E);
            }
        }
        g.fill(ax - 6, ay - 4, bx + 6, ay + 8, 0xFF0B0A0D);
        g.fill(ax - 5, ay - 3, bx + 5, ay + 7, 0xFF2A282F);
        bar(g, ax - 5, ay - 3, bx + 5, ay, 0xFFF2CF7A, 0xFFC99A3A);
        g.fill(ax - 5, ay + 6, bx + 5, ay + 7, 0xFF8A6526);
        for (int i = ax + 2; i < bx - 4; i += 9) if (Math.abs(i + 2 - mx) > 24) g.fill(i, ay + 2, i + 4, ay + 5, 0xFF8A6526);
        // Váhy nad prekladom.
        double tilt = Math.sin(now * 0.7) * 0.10;
        int cy = ay - 20;
        g.fill(mx - 3, cy - 3, mx + 3, ay + 1, 0xFF0B0A0D);
        g.fill(mx - 2, cy - 2, mx + 2, ay, 0xFFC99A3A);
        g.fill(mx - 2, cy - 2, mx - 1, ay, 0xFFF2CF7A);
        bar(g, mx - 16, ay - 6, mx + 16, ay - 2, 0xFFF2CF7A, 0xFF8A6526);
        for (int i = -58; i <= 58; i++) {
            int py = cy + (int) Math.round(i * tilt), thick = Math.abs(i) < 20 ? 3 : 2;
            g.fill(mx + i, py - 1, mx + i + 1, py + thick + 1, 0xFF0B0A0D);
            g.fill(mx + i, py, mx + i + 1, py + thick, 0xFFC99A3A);
            g.fill(mx + i, py, mx + i + 1, py + 1, 0xFFF2CF7A);
        }
        for (int s = -1; s <= 1; s += 2) {
            int px = mx + s * 56, py = cy + (int) Math.round(s * 56 * tilt) + 2;
            for (int k = 0; k < 12; k++) for (int d = -1; d <= 1; d += 2) g.fill(px + d * k * 11 / 12, py + k, px + d * k * 11 / 12 + 1, py + k + 1, k % 3 == 2 ? 0xFF8A6526 : 0xFFE0B458);
            for (int k = 0; k < 5; k++) g.fill(px - 13 + k * k / 2, py + 12 + k, px + 14 - k * k / 2, py + 13 + k, k == 0 ? 0xFFF2CF7A : k < 3 ? 0xFFC99A3A : 0xFF8A6526);
        }
        seal(g, mx, cy + 1, 8);
    }

    /** Okolie Medzipriestoru: hviezdna noc v striebornom ráme, ktorého rohy sa odlomili a vznášajú sa; hore prstenec brány. */
    private void between(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        int ax = x - 28, ay = top - 22, bx = x1 + 28, by = y1 + 16, mx = (x + x1) / 2;
        double now = (System.currentTimeMillis() % 100000L) / 1000.0;
        g.fill(ax, ay, bx, by, 0xFF050710);
        g.fillGradient(ax + 1, ay + 1, bx - 1, by - 1, 0xFF0A0F24, 0xFF16224E);
        for (int i = 0; i < 90; i++) {
            int sx = ax + 4 + Math.floorMod(i * 7867, bx - ax - 8), sy = ay + 4 + Math.floorMod(i * 4517, by - ay - 8);
            int on = (int) (90 + 90 * Math.sin(now * 1.3 + i));
            g.fill(sx, sy, sx + (i % 9 == 0 ? 2 : 1), sy + (i % 9 == 0 ? 2 : 1), Math.max(30, on) << 24 | (i % 3 == 0 ? 0xD3E4FF : 0x5A86FF));
        }
        // Rám sa v dvoch miestach pretne: kusy sú posunuté o štyri body.
        int silver = 0xFF93A3C9, light = 0xFFEEF2FC, cut1 = ax + (bx - ax) / 3, cut2 = bx - (bx - ax) / 4;
        bar(g, ax, ay, cut1 - 3, ay + 4, light, silver);
        bar(g, cut1 + 2, ay - 4, bx, ay, light, silver);
        bar(g, ax, by - 4, cut2 - 3, by, silver, 0xFF3B4156);
        bar(g, cut2 + 2, by, bx, by + 4, silver, 0xFF3B4156);
        int left = ay + (by - ay) * 2 / 3, right = ay + (by - ay) * 2 / 5;
        bar(g, ax, ay, ax + 4, left - 3, light, silver);
        bar(g, ax - 4, left + 2, ax, by, light, silver);
        bar(g, bx - 4, right + 2, bx, by, silver, 0xFF3B4156);
        bar(g, bx, ay - 4, bx + 4, right - 3, silver, 0xFF3B4156);
        for (int[] c : new int[][]{{cut1, ay, 0}, {cut2, by, 0}, {ax, left, 1}, {bx, right, 1}}) for (int i = -5; i <= 5; i++) {
            int px = c[2] == 0 ? c[0] - i / 2 : c[0] + i, py = c[2] == 0 ? c[1] + i : c[1] + i / 2;
            g.fill(px - 1, py, px + 1, py + 1, 0xFF4F86FF);
        }
        // Úlomky rámu sa vznášajú okolo rohov.
        for (int i = 0; i < 18; i++) {
            boolean r = i % 2 == 0;
            int px = (r ? bx + 6 : ax - 9) + (r ? 1 : -1) * (i * 5 % 13), py = ay + 10 + i * (by - ay - 20) / 18 + (int) Math.round(Math.sin(now + i * 1.7) * 3), s = 1 + i % 3;
            g.fill(px, py, px + s + 1, py + s + 1, 0xFF060812);
            g.fill(px, py, px + s, py + s, i % 4 == 0 ? 0xFF4F86FF : i % 3 == 0 ? light : silver);
        }
        // Prstenec brány nad oknom; zámky sa pomaly otáčajú.
        int cy = ay - 1;
        for (int dy = -21; dy <= 21; dy++) for (int dx = -21; dx <= 21; dx++) {
            double q = Math.hypot(dx, dy);
            if (q > 21) continue;
            int c = q > 19.6 ? light : q > 18 ? silver : q > 16.6 ? 0xFF262B3D : q > 15.4 ? silver : q > 14.2 ? 0xFFD3E4FF : 0;
            if (c == 0) {
                int star = Math.floorMod(dx * 31 + dy * 57 + dx * dy, 41);
                c = star == 0 ? 0xFFD3E4FF : star < 3 ? 0xFF5A86FF : q < 8 ? 0xFF1B3FA8 : 0xFF16224E;
            }
            g.fill(mx + dx, cy + dy, mx + dx + 1, cy + dy + 1, c);
        }
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + now * 0.15;
            diamond(g, mx + (int) Math.round(Math.cos(a) * 24), cy + (int) Math.round(Math.sin(a) * 24), 3, silver, light);
        }
        diamond(g, mx, cy, 6, 0xFF4F86FF, 0xFFEEF2FC);
    }

    private static void bar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int light, int dark) {
        g.fill(x0, y0, x1, y1, 0xFF060812);
        g.fill(x0, y0, x1 - 1, y1 - 1, dark);
        g.fill(x0, y0, x1 - 1, y0 + 1, light);
        g.fill(x0, y0, x0 + 1, y1 - 1, light);
    }

    /** Strieborná linka so zárezmi v rohoch (rám v ráme). */
    private static void filigree(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0 + 4, y0, x1 - 4, y0 + 1, c);
        g.fill(x0 + 4, y1 - 1, x1 - 4, y1, c);
        g.fill(x0, y0 + 4, x0 + 1, y1 - 4, c);
        g.fill(x1 - 1, y0 + 4, x1, y1 - 4, c);
        int[][] corners = {{x0, y0, 1, 1}, {x1 - 1, y0, -1, 1}, {x0, y1 - 1, 1, -1}, {x1 - 1, y1 - 1, -1, -1}};
        for (int[] k : corners) for (int i = 1; i < 4; i++) g.fill(k[0] + k[2] * i, k[1] + k[3] * (4 - i), k[0] + k[2] * i + 1, k[1] + k[3] * (4 - i) + 1, c);
    }

    /** Okolie krypty: železné pole s mrežou, náhrobné hroty hore, lebka so znakom Kosy a stúpajúce duše. */
    private void crypt(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        int ax = x - 30, ay = top - 24, bx = x1 + 30, by = y1 + 18, main = accent(), light = tone(0, 0xFFFFA8B2, 0xFFC4FFF8);
        g.fill(ax, ay, bx, by, 0xFF060406);
        g.fill(ax + 1, ay + 1, bx - 1, by - 1, 0xFF100D12);
        // Kamenné kvádre krypty.
        for (int row = 0; ay + 2 + row * 13 < by - 2; row++) {
            int ry = ay + 2 + row * 13;
            g.fill(ax + 2, ry, bx - 2, ry + 1, 0xFF1C171F);
            for (int cx = ax + 2 + row % 2 * 13; cx < bx - 2; cx += 26) g.fill(cx, ry, cx + 1, Math.min(by - 2, ry + 13), 0xFF1C171F);
        }
        for (int i = 0; i < 16; i++) g.fill(ax + 1, by - 2 - i, bx - 1, by - 1 - i, (0x38 - i * 3) << 24 | main & 0xFFFFFF);
        filigree(g, ax + 3, ay + 3, bx - 3, by - 3, G_IRON_HI);
        // Železné hroty na hornom okraji.
        for (int cx = ax + 12; cx < bx - 8; cx += 16) {
            if (Math.abs(cx - (x + x1) / 2) < 34) continue;
            g.fill(cx - 1, ay - 7, cx + 1, ay + 3, G_IRON_HI);
            g.fill(cx - 2, ay - 4, cx + 2, ay - 2, 0xFF5A5460);
            g.fill(cx - 1, ay - 9, cx, ay - 7, 0xFF8E8794);
        }
        int[][] corners = {{ax + 9, ay + 9}, {bx - 10, ay + 9}, {ax + 9, by - 10}, {bx - 10, by - 10}};
        for (int[] k : corners) diamond(g, k[0], k[1], 3, main, light);
        // Lebka nad oknom, za ňou skrížené čepele.
        int mx = (x + x1) / 2, my = ay + 9;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 46; i++) {
                int h = Math.max(1, 6 - i / 9), py = my - 6 + (int) Math.round(i * i * 0.006), px = mx + side * (12 + i);
                g.fill(px, py, px + 1, py + h, 0xFF8E8794);
                g.fill(px, py + h - 1, px + 1, py + h, main);
            }
        }
        skull(g, mx, my, 2);
        double now = (System.currentTimeMillis() % 100000L) / 1000.0;
        int[][] spots = {{ax + 14, 0, 2}, {bx - 15, 40, 1}, {ax + 17, 95, 1}, {bx - 13, 130, 2}, {ax + 12, 165, 1}, {bx - 17, 200, 1}};
        int span = by - ay - 44;
        for (int i = 0; i < spots.length; i++) {
            double up = (spots[i][1] + now * (7 + i % 3 * 2)) % span;
            int py = by - 20 - (int) up, px = spots[i][0] + (int) Math.round(Math.sin(now * 1.1 + i * 2.1) * 3);
            soul(g, px, py, spots[i][2], main, light, Math.sin(now * 3 + i));
        }
    }

    private static void block(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y1, 0xFF1A120B);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, c);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x40FFFFFF);
    }

    private void exchange(GuiGraphicsExtractor g, int x, int y, int x1, int y1) {
        // Maklérsky pult: bordová koža s prešívaním a klincami, dva listy v mosadznom leme, uprostred zelené súkno.
        g.fill(x, y, x1, y1, 0xFF2A0C12);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xFF6B1E28);
        for (int ny = y + 8; ny < y1 - 4; ny += 9) {
            g.fill(x + 2, ny, x + 4, ny + 2, Ui.BRASS);
            g.fill(x1 - 4, ny, x1 - 2, ny + 2, Ui.BRASS);
        }
        lip(g, x + 5, y + 2, x + Ui.SPINE, y1 - 4);
        lip(g, x + Ui.SPINE, y + 2, x1 - 5, y1 - 4);
        panels(g, x, y, x1, y1, paper());
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 4, 0xFF22543A);
    }

    // ---------------------------------------------------------------- obrys mimo okna

    /** Výrazný obrys miesta mimo okna (stĺpy, skriňa, markíza…), aby sa miesta na prvý pohľad líšili. */
    private void outer(GuiGraphicsExtractor g, int x, int top, int x1, int y1) {
        int y = top + Ui.BOOK_Y;
        switch (this) {
            case BANK -> {
                // Dva kamenné stĺpy s hlavicou a pätkou, pod knihou mramorová doska pultu.
                column(g, x - 16, top - 6, y1 + 4);
                column(g, x1 + 2, top - 6, y1 + 4);
                g.fill(x - 20, y1 - 2, x1 + 20, y1 + 10, 0xFF4A4741);
                g.fill(x - 19, y1 - 1, x1 + 19, y1 + 9, 0xFFD8D3C9);
                g.fill(x - 19, y1 - 1, x1 + 19, y1, 0xFFF4F1EA);
                g.fill(x - 19, y1 + 6, x1 + 19, y1 + 9, 0xFFA9A398);
                g.fill(x - 19, y1 - 1, x1 + 19, y1 + 1, Ui.BRASS);
            }
            case ATM -> {
                // Oceľová skriňa okolo celého okna, hore svietiaci štít, dole výdaj bankoviek.
                g.fill(x - 12, top - 16, x1 + 12, y1 + 22, 0xFF1C2229);
                g.fill(x - 11, top - 15, x1 + 11, y1 + 21, 0xFF56636F);
                g.fill(x - 11, top - 15, x1 + 11, top - 14, 0xFF8C9AA7);
                g.fill(x - 11, top - 15, x - 10, y1 + 21, 0xFF7C8A97);
                g.fill(x + 120, top - 13, x1 - 120, top - 3, 0xFF0E2A1A);
                g.fill(x + 121, top - 12, x1 - 121, top - 4, 0xFF2F8F4A);
                var font = net.minecraft.client.Minecraft.getInstance().font;
                String sign = net.minecraft.client.resources.language.I18n.get("realms_economy.ui.atm.sign");
                g.text(font, Ui.in(Ui.LABEL, sign), (x + x1 - Ui.width(font, sign, Ui.LABEL)) / 2, top - 12, 0xFFD8FFD0, false);
                g.fill(x + 140, y1 + 6, x1 - 140, y1 + 12, 0xFF0E1114);
                g.fill(x + 142, y1 + 8, x1 - 142, y1 + 10, 0xFF3A444E);
                rivet(g, x - 9, top - 13, 0xFF9AA6B1, 0xFFD8E0E7, 0xFF2B333B);
                rivet(g, x1 + 6, top - 13, 0xFF9AA6B1, 0xFFD8E0E7, 0xFF2B333B);
                rivet(g, x - 9, y1 + 16, 0xFF9AA6B1, 0xFFD8E0E7, 0xFF2B333B);
                rivet(g, x1 + 6, y1 + 16, 0xFF9AA6B1, 0xFFD8E0E7, 0xFF2B333B);
            }
            case TERMINAL -> {
                // Telo zariadenia so zaoblenými rohmi a radom tlačidiel pod displejmi.
                int body = 0xFF26292E;
                g.fill(x - 8, top - 4, x1 + 8, y1 + 26, body);
                g.fill(x - 12, top, x1 + 12, y1 + 22, body);
                g.fill(x - 8, top - 4, x1 + 8, top - 3, 0xFF4A4F57);
                int[] keys = {0xFF3FAF4A, 0xFFD9A92B, 0xFFB8322A, 0xFF4A4F57, 0xFF4A4F57, 0xFF4A4F57};
                for (int i = 0; i < keys.length; i++) {
                    int kx = x + 90 + i * 38;
                    g.fill(kx, y1 + 6, kx + 30, y1 + 16, 0xFF0E0F11);
                    g.fill(kx + 1, y1 + 6, kx + 29, y1 + 15, keys[i]);
                    g.fill(kx + 1, y1 + 6, kx + 29, y1 + 7, 0x50FFFFFF);
                }
            }
            case BOARD -> {
                // Hrubý dubový rám s rohovými spojmi a dve nohy stojana.
                g.fill(x - 12, top - 4, x1 + 12, y1 + 12, 0xFF3D2814);
                g.fill(x - 11, top - 3, x1 + 11, y1 + 11, 0xFF8A5E36);
                for (int gy = top - 1; gy < y1 + 10; gy += 4) g.fill(x - 11, gy, x1 + 11, gy + 1, 0xFF7A5230);
                g.fill(x - 11, top - 3, x1 + 11, top - 2, 0xFFAA7A4C);
                int[][] c = {{x - 11, top - 3}, {x1 + 3, top - 3}, {x - 11, y1 + 3}, {x1 + 3, y1 + 3}};
                for (int[] p : c) {
                    g.fill(p[0], p[1], p[0] + 8, p[1] + 8, 0xFF5E3F1F);
                    rivet(g, p[0] + 2, p[1] + 2, 0xFF8C877D, 0xFFC9C4BA, 0xFF3A3834);
                }
                g.fill(x + 30, y1 + 12, x + 40, y1 + 24, 0xFF5E3F1F);
                g.fill(x1 - 40, y1 + 12, x1 - 30, y1 + 24, 0xFF5E3F1F);
            }
            case MARKET -> {
                // Drevené stĺpiky po stranách a veľká pruhovaná markíza nad stužkami.
                g.fill(x - 10, top - 18, x - 2, y1 + 12, 0xFF5E3F1F);
                g.fill(x - 9, top - 18, x - 3, y1 + 12, 0xFF8B6234);
                g.fill(x1 + 2, top - 18, x1 + 10, y1 + 12, 0xFF5E3F1F);
                g.fill(x1 + 3, top - 18, x1 + 9, y1 + 12, 0xFF8B6234);
                int stripe = 14;
                for (int sx = x - 16; sx < x1 + 16; sx += stripe) {
                    int col = ((sx - x + 16) / stripe) % 2 == 0 ? 0xFFB8322A : 0xFFF1E4C4;
                    int e = Math.min(x1 + 16, sx + stripe);
                    g.fill(sx, top - 30, e, top - 10, col);
                    g.fill(sx + 2, top - 10, e - 2, top - 7, col);
                    g.fill(sx + 4, top - 7, e - 4, top - 5, col);
                }
                g.fill(x - 16, top - 30, x1 + 16, top - 29, 0x60FFFFFF);
                g.fill(x - 16, top - 12, x1 + 16, top - 10, 0x30000000);
                g.fill(x - 20, y1 + 6, x1 + 20, y1 + 14, 0xFF5E3F1F);
                g.fill(x - 19, y1 + 7, x1 + 19, y1 + 13, 0xFF9C7140);
            }
            case EXCHANGE -> {
                // Kurzová tabuľa: bridlica s kriedovým grafom v orechovom ráme, hore zvon, dole mosadzná lišta pultu.
                g.fill(x - 12, top - 30, x1 + 12, y1 + 12, 0xFF22160E);
                g.fill(x - 11, top - 29, x1 + 11, y1 + 11, 0xFF52372A);
                g.fill(x - 11, top - 29, x1 + 11, top - 28, 0xFF7C573C);
                g.fill(x - 6, top - 25, x1 + 6, top - 4, Ui.BRASS_DARK);
                g.fill(x - 5, top - 24, x1 + 5, top - 5, 0xFF262E34);
                for (int gy = top - 20; gy < top - 6; gy += 5) {
                    for (int gx = x - 3; gx < x1 + 3; gx += 6) g.fill(gx, gy, gx + 2, gy + 1, 0xFF3C484F);
                }
                int[] h = {4, 6, 5, 8, 7, 5, 9, 11, 9, 12, 10, 7, 8, 11, 13, 12, 14};
                int step = (x1 - x - 4) / (h.length - 1);
                for (int i = 1; i < h.length; i++) {
                    Ui.segment(g, x + (i - 1) * step, top - 8 - h[i - 1], x + i * step, top - 8 - h[i], h[i] >= h[i - 1] ? 0xFF74C878 : 0xFFE06858);
                }
                int bx = (x + x1) / 2;
                g.fill(bx - 1, top - 38, bx + 1, top - 35, Ui.BRASS_DARK);
                g.fill(bx - 4, top - 36, bx + 4, top - 33, Ui.BRASS_LIGHT);
                g.fill(bx - 6, top - 33, bx + 6, top - 30, Ui.BRASS);
                g.fill(bx - 8, top - 30, bx + 8, top - 28, Ui.BRASS_DARK);
                g.fill(x - 11, y1 + 6, x1 + 11, y1 + 9, Ui.BRASS);
                g.fill(x - 11, y1 + 8, x1 + 11, y1 + 9, Ui.BRASS_DARK);
            }
            case INSURANCE -> {
                // Mapový stôl: mestečko strieškami nad oknom, poistené domy s vlajkou, jeden horí.
                block(g, x - 12, top - 4, x1 + 12, y1 + 12, 0xFF52372A);
                g.fill(x - 8, top - 2, x1 + 8, top, Ui.BRASS);
                g.fill(x - 8, y1 + 7, x1 + 8, y1 + 9, Ui.BRASS);
                int[] w = {22, 30, 18, 26, 34, 20, 28, 24, 32, 18, 26, 30};
                int hx = x + 2;
                for (int i = 0; i < w.length && hx + w[i] < x1; i++) {
                    int h = 10 + w[i] * 7 % 9, by = top - 4, wall = i % 3 == 0 ? 0xFFD8CBAA : i % 3 == 1 ? 0xFFC4B08A : 0xFFE6DCC2;
                    int roof = i == 7 ? 0xFF3A2C26 : i % 2 == 0 ? 0xFF8C3A2E : 0xFF46587A;
                    g.fill(hx, by - h, hx + w[i], by, wall);
                    for (int k = 0; k < w[i] / 2; k += 2) g.fill(hx - 2 + k, by - h - 1 - k / 2, hx + w[i] + 2 - k, by - h - k / 2, roof);
                    g.fill(hx + 4, by - h + 4, hx + 8, by - h + 8, 0xFFF3D36B);
                    g.fill(hx + w[i] - 8, by - 6, hx + w[i] - 4, by, 0xFF4A3218);
                    int tip = by - h - w[i] / 4;
                    if (i == 7) {
                        g.fill(hx + 6, tip - 6, hx + 16, tip + 4, 0xFFE0642A);
                        g.fill(hx + 8, tip - 10, hx + 13, tip + 2, 0xFFF6B23C);
                        g.fill(hx + 10, tip - 13, hx + 12, tip - 4, 0xFFFFE28A);
                    } else if (i % 3 != 1) {
                        g.fill(hx + w[i] / 2, tip - 10, hx + w[i] / 2 + 1, tip, Ui.BRASS_DARK);
                        g.fill(hx + w[i] / 2 + 1, tip - 10, hx + w[i] / 2 + 8, tip - 5, 0xFF3F8F3A);
                    }
                    hx += w[i] + 9;
                }
            }
            case HOLDING -> {
                // Zlatý strom: vetvy s listami rastú z rámu na obe strany, hore koruna.
                block(g, x - 10, top - 4, x1 + 10, y1 + 10, 0xFF1F3B2C);
                g.fill(x - 7, top - 1, x1 + 7, top, Ui.BRASS);
                g.fill(x - 7, y1 + 6, x1 + 7, y1 + 7, Ui.BRASS);
                int cx = (x + x1) / 2;
                g.fill(x + 20, top - 10, x1 - 20, top - 6, Ui.BRASS);
                g.fill(x + 20, top - 7, x1 - 20, top - 6, Ui.BRASS_DARK);
                int[] leaf = {0xFF4E8F46, 0xFF6BAA52, 0xFF3F7A3C};
                for (int i = 0; i < 26; i++) {
                    int lx = x + 18 + i * 14, up = 8 + i * 5 % 9;
                    boolean sick = i >= 19 && i <= 21, dead = i >= 23;
                    g.fill(lx + 4, top - 10 - up / 2, lx + 6, top - 9, Ui.BRASS_DARK);
                    if (dead) continue;
                    g.fill(lx, top - 12 - up, lx + 11, top - 6 - up / 2, sick ? 0xFFC9A03A : leaf[i % 3]);
                    g.fill(lx + 2, top - 14 - up, lx + 8, top - 10 - up, sick ? 0xFFDDBB58 : leaf[(i + 1) % 3]);
                }
                g.fill(cx - 12, top - 26, cx + 12, top - 16, Ui.BRASS);
                g.fill(cx - 12, top - 32, cx - 8, top - 26, Ui.BRASS_LIGHT);
                g.fill(cx - 2, top - 34, cx + 2, top - 26, Ui.BRASS_LIGHT);
                g.fill(cx + 8, top - 32, cx + 12, top - 26, Ui.BRASS_LIGHT);
            }
            case REGISTER -> {
                // Kartotéka: rad zásuviek nad oknom aj pod ním.
                block(g, x - 14, top - 30, x1 + 14, y1 + 26, 0xFF3E2A1C);
                for (int i = 0; i < 10; i++) {
                    for (int row = 0; row < 2; row++) {
                        int dx = x - 8 + i * 42, dy = row == 0 ? top - 26 : y1 + 4;
                        block(g, dx, dy, dx + 38, dy + 18, i == 6 && row == 0 ? 0xFF8A5E3C : 0xFF66452E);
                        g.fill(dx + 9, dy + 4, dx + 29, dy + 10, Ui.PAPER_HI);
                        g.fill(dx + 12, dy + 6, dx + 26, dy + 7, Ui.INK_SOFT);
                        g.fill(dx + 16, dy + 12, dx + 22, dy + 15, Ui.BRASS);
                        if (row == 0 && i == 6) for (int k = 0; k < 6; k++) g.fill(dx + 3 + k * 5, dy - 7 - k % 2 * 2, dx + 7 + k * 5, dy + 1, k == 3 ? 0xFFB8322A : 0xFFE8D9B0);
                    }
                }
            }
            case PRESS -> {
                // Tlačiarenský lis: čierny rám, hore šnúra so sušiacimi sa výtlačkami.
                block(g, x - 12, top - 4, x1 + 12, y1 + 12, 0xFF3A3130);
                g.fill(x - 8, y1 + 7, x1 + 8, y1 + 9, 0xFF8A8478);
                g.fill(x - 4, top - 33, x - 1, top - 4, 0xFF5E3F1F);
                g.fill(x1 + 1, top - 33, x1 + 4, top - 4, 0xFF5E3F1F);
                g.fill(x - 4, top - 31, x1 + 4, top - 30, 0xFFCDBB92);
                for (int i = 0; i < 9; i++) {
                    int px = x + 10 + i * 43, h = i % 3 == 1 ? 25 : 23;
                    block(g, px, top - 30, px + 32, top - 30 + h, 0xFFF1EDE1);
                    g.fill(px + 3, top - 27, px + 29, top - 24, 0xFF2A1D10);
                    g.fill(px + 3, top - 22, px + 14, top - 14, i % 2 == 0 ? 0xFF8C3A2E : 0xFF46587A);
                    for (int k = 0; k < 4; k++) g.fill(px + 17, top - 22 + k * 3, px + 29 - k % 2 * 3, top - 21 + k * 3, 0xFFA89C84);
                    g.fill(px + 6, top - 32, px + 8, top - 28, 0xFFB08A54);
                    g.fill(px + 24, top - 32, px + 26, top - 28, 0xFFB08A54);
                }
            }
            case INFLUENCE -> {
                // Šachovnica okolo okna, nad ním figúrky: veža banky, dom firmy, kráľ s korunou.
                block(g, x - 14, top - 5, x1 + 14, y1 + 14, 0xFF2A1420);
                for (int i = 0; i * 10 < x1 - x + 20; i++) {
                    int px = x - 10 + i * 10;
                    g.fill(px, top - 4, Math.min(px + 10, x1 + 10), top + 1, i % 2 == 0 ? 0xFFE6D8B4 : 0xFF6A4630);
                    g.fill(px, y1 + 6, Math.min(px + 10, x1 + 10), y1 + 12, i % 2 == 1 ? 0xFFE6D8B4 : 0xFF6A4630);
                }
                for (int i = 0; i < 9; i++) {
                    int cx = x + 26 + i * 43, b = top - 5, c = i < 5 ? 0xFFE8C468 : 0xFF8C8092, d = i < 5 ? 0xFFB98A2E : 0xFF5E5466;
                    g.fill(cx - 9, b - 3, cx + 9, b, d);
                    if (i == 4) {
                        g.fill(cx - 5, b - 20, cx + 5, b - 3, c);
                        g.fill(cx - 8, b - 24, cx + 8, b - 19, c);
                        for (int k = -8; k <= 6; k += 7) g.fill(cx + k, b - 29, cx + k + 3, b - 23, Ui.BRASS_LIGHT);
                        g.fill(cx - 1, b - 22, cx + 1, b - 20, 0xFF9B2C1F);
                    } else if (i % 3 == 0) {
                        for (int k = -7; k <= 5; k += 4) g.fill(cx + k, b - 13, cx + k + 2, b - 3, c);
                        g.fill(cx - 9, b - 16, cx + 9, b - 13, c);
                        for (int k = 0; k < 5; k++) g.fill(cx - 8 + k * 2, b - 17 - k, cx + 8 - k * 2, b - 16 - k, c);
                    } else if (i % 3 == 1) {
                        g.fill(cx - 3, b - 12, cx + 3, b - 3, c);
                        g.fill(cx - 5, b - 19, cx + 5, b - 12, c);
                        g.fill(cx - 7, b - 20, cx + 7, b - 18, d);
                        g.fill(cx - 4, b - 24, cx + 4, b - 19, d);
                    } else {
                        g.fill(cx - 6, b - 11, cx + 6, b - 3, c);
                        for (int k = 0; k < 6; k++) g.fill(cx - 8 + k, b - 12 - k, cx + 8 - k, b - 11 - k, d);
                    }
                }
            }
            case FX -> {
                // Zmenáreň: mosadzná mreža nad pultom, za ňou bankovky troch mien.
                block(g, x - 12, top - 4, x1 + 12, y1 + 12, 0xFF52372A);
                g.fill(x - 8, y1 + 7, x1 + 8, y1 + 9, Ui.BRASS);
                block(g, x + 4, top - 32, x1 - 4, top - 4, 0xFF1D2A2C);
                int[] note = {0xFF7FA070, 0xFF469AA6, 0xFF9A704A}, hi = {0xFFC6DCB6, 0xFFB6E2E6, 0xFFE6C898};
                for (int i = 0; i < 9; i++) for (int k = 0; k < 2 + i % 3; k++) {
                    int px = x + 14 + i * 41, py = top - 13 - k * 5;
                    block(g, px + k % 2 * 2, py, px + 30 + k % 2 * 2, py + 9, note[i % 3]);
                    g.fill(px + 13 + k % 2 * 2, py + 3, px + 17 + k % 2 * 2, py + 7, hi[i % 3]);
                }
                for (int bx = x + 10; bx < x1 - 8; bx += 14) g.fill(bx, top - 31, bx + 2, top - 5, Ui.BRASS_DARK);
                g.fill(x + 2, top - 34, x1 - 2, top - 30, Ui.BRASS);
                g.fill(x + 2, top - 31, x1 - 2, top - 30, Ui.BRASS_DARK);
            }
            case SHOP -> {
                // Predajňa: polica s chlebom, koláčmi a fľašami nad pultom.
                block(g, x - 12, top - 4, x1 + 12, y1 + 12, 0xFF8B6234);
                for (int gy = top + 6; gy < y1 + 10; gy += 12) g.fill(x - 11, gy, x1 + 11, gy + 1, 0xFF6E4E2A);
                block(g, x - 6, top - 9, x1 + 6, top - 4, 0xFF7A5530);
                for (int bx : new int[]{x + 40, x1 - 48}) block(g, bx, top - 4, bx + 8, top + 2, 0xFF5E3F1F);
                for (int i = 0; i < 12; i++) {
                    int px = x + 6 + i * 32, b = top - 9;
                    if (i % 4 == 0 || i % 4 == 1) {
                        block(g, px, b - 10, px + 25, b, 0xFFC98A42);
                        g.fill(px + 2, b - 12, px + 23, b - 9, 0xFFDDA45A);
                        for (int k = 0; k < 3; k++) g.fill(px + 5 + k * 6, b - 11, px + 7 + k * 6, b - 6, 0xFF8C5A28);
                    } else if (i % 4 == 2) {
                        block(g, px + 2, b - 12, px + 22, b, 0xFF9A5A34);
                        g.fill(px + 2, b - 14, px + 22, b - 8, 0xFFFBF2DA);
                        for (int k = 0; k < 3; k++) g.fill(px + 5 + k * 6, b - 16, px + 8 + k * 6, b - 13, 0xFFB8322A);
                    } else for (int k = 0; k < 2; k++) {
                        block(g, px + 2 + k * 12, b - 14, px + 12 + k * 12, b, k == 0 ? 0xFFE0A030 : 0xFF6BAA52);
                        g.fill(px + 5 + k * 12, b - 18, px + 9 + k * 12, b - 14, 0xFFCDBB92);
                    }
                }
            }
            case TRADE -> {
                // Voz: plachta nad oknom, korba okolo neho, dole kolesá.
                int cx = (x + x1) / 2;
                for (int i = 0; i < 26; i++) {
                    int half = (int) ((x1 - x) / 2.0 * Math.sqrt(1 - Math.pow((26 - i) / 28.0, 2))) + 6;
                    g.fill(cx - half, top - 30 + i, cx + half, top - 29 + i, i < 2 ? 0xFFF6EFDC : 0xFFE2D7B8);
                }
                for (int i = 0; i < 7; i++) {
                    int rx = x + 14 + i * 61, d = Math.abs(rx - cx);
                    int ry = top - 4 - (int) (28 * Math.sqrt(Math.max(0, 1 - Math.pow(d / 206.0, 2)))) + 2;
                    g.fill(rx, ry, rx + 4, top - 4, 0xFFB03A30);
                }
                block(g, x - 12, top - 5, x1 + 12, y1 + 8, 0xFF8B6234);
                for (int gy = top + 4; gy < y1 + 6; gy += 11) g.fill(x - 11, gy, x1 + 11, gy + 1, 0xFF6E4E2A);
                for (int c : new int[]{x + 50, x1 - 50}) {
                    for (int i = 0; i < 28; i++) {
                        int half = (int) Math.sqrt(196 - (i - 13.5) * (i - 13.5));
                        g.fill(c - half, y1 + 2 + i, c + half, y1 + 3 + i, i < 3 || i > 24 ? 0xFF4A3218 : 0xFF6E4E2A);
                    }
                    g.fill(c - 11, y1 + 14, c + 11, y1 + 18, 0xFFB08A54);
                    g.fill(c - 2, y1 + 5, c + 2, y1 + 27, 0xFFB08A54);
                    g.fill(c - 4, y1 + 12, c + 4, y1 + 20, 0xFF3A3834);
                }
            }
            case CITY -> {
                // Široký modrý okraj listiny so zlatými rohovými ozdobami.
                g.fill(x - 10, top - 4, x1 + 10, y1 + 10, 0xFF0F1724);
                g.fill(x - 9, top - 3, x1 + 9, y1 + 9, 0xFF1F2E44);
                g.fill(x - 7, top - 1, x1 + 7, top, Ui.BRASS_DARK);
                g.fill(x - 7, y1 + 6, x1 + 7, y1 + 7, Ui.BRASS_DARK);
                int[][] c = {{x - 8, top - 2}, {x1 - 4, top - 2}, {x - 8, y1 + 2}, {x1 - 4, y1 + 2}};
                for (int[] p : c) {
                    g.fill(p[0], p[1], p[0] + 12, p[1] + 2, Ui.BRASS);
                    g.fill(p[0], p[1], p[0] + 2, p[1] + 6, Ui.BRASS);
                    g.fill(p[0] + 10, p[1], p[0] + 12, p[1] + 6, Ui.BRASS);
                    g.fill(p[0] + 4, p[1] + 3, p[0] + 8, p[1] + 5, Ui.BRASS_LIGHT);
                }
            }
            case STATE -> {
                // Trónna sieň: karmínový záves v záhyboch, zlatá garniža so strapcami a koruna.
                block(g, x - 16, top - 4, x1 + 16, y1 + 12, 0xFF5A141E);
                for (int cx = x - 15; cx < x1 + 15; cx += 6) {
                    g.fill(cx, top - 3, cx + 3, y1 + 11, 0xFF8E2432);
                    g.fill(cx + 3, top - 3, cx + 4, y1 + 11, 0xFF6E1A26);
                }
                g.fill(x - 20, top - 9, x1 + 20, top - 3, Ui.BRASS_DARK);
                g.fill(x - 20, top - 9, x1 + 20, top - 7, Ui.BRASS_LIGHT);
                g.fill(x - 24, top - 11, x - 18, top - 1, Ui.BRASS);
                g.fill(x1 + 18, top - 11, x1 + 24, top - 1, Ui.BRASS);
                g.fill(x - 16, y1 + 8, x1 + 16, y1 + 11, Ui.BRASS);
                for (int cx = x - 14; cx < x1 + 14; cx += 8) g.fill(cx, y1 + 11, cx + 4, y1 + 16, Ui.BRASS_DARK);
                int mx = (x + x1) / 2;
                g.fill(mx - 16, top - 15, mx + 16, top - 9, Ui.BRASS);
                g.fill(mx - 16, top - 11, mx + 16, top - 9, Ui.BRASS_DARK);
                for (int k = -2; k <= 2; k++) {
                    int px = mx + k * 7, h = k == 0 ? 12 : Math.abs(k) == 1 ? 7 : 10;
                    g.fill(px - 2, top - 15 - h, px + 2, top - 15, Ui.BRASS);
                    g.fill(px - 2, top - 15 - h, px - 1, top - 15, Ui.BRASS_LIGHT);
                    g.fill(px - 2, top - 18 - h, px + 2, top - 15 - h, k == 0 ? 0xFFB8322A : k % 2 == 0 ? 0xFF2F6FA8 : 0xFF3F8F4A);
                }
            }
            case ELITE -> {
                // Sieň Elity (tools/art/elite/gui.py): čierna tehla, svetlý kameň, vitráž mory; okolo veží lieta hmyz.
                g.blit(eliteTexture("frame"), x - ELITE_X, top - ELITE_TOP, x1 + ELITE_X, y1 + ELITE_BOTTOM, 0, 1, 0, 1);
                double now = (System.currentTimeMillis() % 100000L) / 1000.0;
                int[][] spots = {{x - 52, top + 40, 18}, {x1 + 54, top + 74, 16}, {x - 50, top + 150, 13}, {x1 + 50, top + 176, 19}, {x + 44, top - 26, 12}, {x1 - 40, top - 28, 14}};
                for (int i = 0; i < spots.length; i++) {
                    boolean moth = i % 2 == 0;
                    double flap = 0.74 + 0.26 * Math.sin(now * (moth ? 8 : 5) + i * 1.9);
                    int px = spots[i][0] + (int) Math.round(Math.sin(now * 0.7 + i * 2.3) * 4), py = spots[i][1] + (int) Math.round(Math.cos(now * 0.9 + i * 1.3) * 6);
                    wings(g, eliteTexture("wing_" + i % 4), px, py, spots[i][2], flap);
                }
            }
            case GRAVE_RED, GRAVE_TEAL -> crypt(g, x, top, x1, y1);
            case RIFT -> between(g, x, top, x1, y1);
            case MASK -> backstage(g, x, top, x1, y1);
            case OATH -> courthouse(g, x, top, x1, y1);
            case MIND -> mirrored(g, x, top, x1, y1);
            case VELVET -> {
                // Salón: zamatové závesy po stranách, nariasená opona s mosadzným lemom a dva červené lampáše.
                block(g, x - 16, top - 4, x1 + 16, y1 + 12, 0xFF2A0713);
                for (int cx = x - 15; cx < x1 + 15; cx += 5) g.fill(cx, top - 3, cx + 3, y1 + 11, (cx - x) / 5 % 2 == 0 ? 0xFF7A1B3A : 0xFF65152F);
                for (int k = 0; k < 8; k++) {
                    int a = x - 14 + k * (x1 - x + 28) / 8, b = x - 14 + (k + 1) * (x1 - x + 28) / 8;
                    for (int cx = a; cx < b; cx += 2) {
                        double t = (cx - a) / (double) (b - a) * 2 - 1;
                        int drop = top - 8 + (int) Math.round(8 * (1 - t * t));
                        g.fill(cx, top - 16, cx + 2, drop, (cx - a) / 4 % 2 == 0 ? 0xFF8E2346 : 0xFF74193A);
                        g.fill(cx, drop, cx + 2, drop + 2, Ui.BRASS);
                    }
                    g.fill(a - 1, top - 16, a + 1, top - 3, Ui.BRASS_DARK);
                }
                g.fill(x - 20, top - 19, x1 + 20, top - 15, Ui.BRASS_DARK);
                g.fill(x - 20, top - 19, x1 + 20, top - 17, Ui.BRASS_LIGHT);
                g.fill(x - 16, y1 + 8, x1 + 16, y1 + 11, Ui.BRASS);
                for (int lx : new int[]{x - 11, x1 + 3}) {
                    g.fill(lx + 3, top - 3, lx + 5, top + 12, Ui.BRASS_DARK);
                    g.fill(lx - 2, top + 9, lx + 10, top + 31, 0x30FF5030);
                    g.fill(lx, top + 12, lx + 8, top + 28, 0xFFD23A28);
                    g.fill(lx + 2, top + 14, lx + 6, top + 26, 0xFFFFB060);
                    g.fill(lx - 1, top + 11, lx + 9, top + 13, Ui.BRASS);
                    g.fill(lx - 1, top + 27, lx + 9, top + 29, Ui.BRASS);
                }
            }
            case COURT -> {
                // Súdna sieň: mramorový štít na dvoch stĺpoch, v ňom váhy.
                column(g, x - 16, top - 6, y1 + 4);
                column(g, x1 + 2, top - 6, y1 + 4);
                g.fill(x - 20, y1 - 2, x1 + 20, y1 + 10, 0xFF14251F);
                g.fill(x - 19, y1 - 1, x1 + 19, y1 + 9, 0xFFD8D3C9);
                g.fill(x - 19, y1 + 6, x1 + 19, y1 + 9, 0xFFA9A398);
                g.fill(x - 22, top - 12, x1 + 22, top - 5, 0xFF4A4741);
                g.fill(x - 21, top - 11, x1 + 21, top - 6, 0xFFD8D3C9);
                int mx = (x + x1) / 2, half = (x1 - x) / 2 + 18;
                for (int k = 0; k < 18; k++) {
                    int w = half - k * half / 18;
                    g.fill(mx - w, top - 13 - k, mx + w, top - 12 - k, 0xFFA9A398);
                    if (w > 14 && k > 0) g.fill(mx - w + 12, top - 13 - k, mx + w - 12, top - 12 - k, 0xFF2F4F45);
                }
                g.fill(mx - 1, top - 27, mx + 1, top - 13, Ui.BRASS_LIGHT);
                g.fill(mx - 14, top - 25, mx + 14, top - 23, Ui.BRASS);
                for (int side = -13; side <= 12; side += 25) {
                    g.fill(mx + side, top - 23, mx + side + 1, top - 18, Ui.BRASS_DARK);
                    g.fill(mx + side - 4, top - 18, mx + side + 5, top - 16, Ui.BRASS_LIGHT);
                }
                g.fill(mx - 5, top - 14, mx + 5, top - 12, Ui.BRASS);
            }
            case WORLD -> {
                // Mapová sieň: modrá stena so sieťou poludníkov, po stranách glóbusy na stojanoch, hore rozvinutá mapa medzi zástavami.
                block(g, x - 24, top - 8, x1 + 24, y1 + 10, 0xFF17394A);
                for (int k = 0; k < 12; k++) {
                    int ly = top + 8 + k * 20;
                    if (ly < y1) for (int side : new int[]{x - 23, x1 + 1}) g.fill(side, ly, side + 22, ly + 1, 0xFF2B5F73);
                }
                for (int side : new int[]{x - 12, x1 + 12}) g.fill(side, top - 6, side + 1, y1 + 8, 0xFF2B5F73);
                g.fill(x - 24, top - 10, x1 + 24, top - 7, Ui.BRASS_DARK);
                g.fill(x - 24, top - 10, x1 + 24, top - 9, Ui.BRASS_LIGHT);
                for (int cx : new int[]{x - 12, x1 + 12}) {
                    int cy = y1 - 40;
                    for (int dy = -9; dy <= 9; dy++) {
                        int w = (int) Math.sqrt(81 - dy * dy);
                        g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, 0xFF3F86A0);
                        if (dy > -7 && dy < 4) g.fill(cx - w / 2 - 1, cy + dy, cx + (dy % 3 == 0 ? 3 : 1), cy + dy + 1, 0xFF7C9A4A);
                        if (dy > 0 && dy < 8) g.fill(cx + 2, cy + dy, cx + 2 + w / 2, cy + dy + 1, 0xFFB99A55);
                    }
                    g.fill(cx - 10, cy - 1, cx + 11, cy, Ui.BRASS_LIGHT);
                    g.fill(cx - 1, cy + 9, cx + 2, cy + 30, Ui.BRASS_DARK);
                    g.fill(cx - 8, cy + 30, cx + 9, cy + 33, Ui.BRASS);
                }
                int mx = (x + x1) / 2;
                g.fill(mx - 46, top - 32, mx + 46, top - 10, 0xFF6E5A38);
                g.fill(mx - 45, top - 31, mx + 45, top - 11, 0xFFE8D9AE);
                for (int k = 0; k < 40; k++) {
                    int land = (int) (5 + 4 * Math.sin(k / 3.0) + 2 * Math.sin(k * 1.3));
                    g.fill(mx - 40 + k * 2, top - 12 - land, mx - 38 + k * 2, top - 12, k < 24 ? 0xFF8FA65E : 0xFF6FA0AE);
                }
                g.fill(mx - 49, top - 34, mx - 45, top - 8, Ui.BRASS_DARK);
                g.fill(mx + 45, top - 34, mx + 49, top - 8, Ui.BRASS_DARK);
                int[] flags = {0xFFA8322E, 0xFF2E5E8C, 0xFF3F7A4A, 0xFFD9A92B};
                for (int k = 0; k < 4; k++) {
                    int px = mx + (k < 2 ? -110 + k * 32 : 60 + (k - 2) * 32);
                    g.fill(px, top - 34, px + 2, top - 9, 0xFF6E4E2A);
                    g.fill(px + 2, top - 33, px + 20, top - 21, flags[k]);
                    g.fill(px + 2, top - 28, px + 20, top - 25, 0xFFF1EBD6);
                }
            }
            case WAR -> {
                // Vojnový stan: plátená strecha s cípmi, pruhované steny, žrde, kopije a zástavky.
                int cx = (x + x1) / 2, half = (x1 - x) / 2 + 26;
                for (int k = 0; k < 28; k++) {
                    int wide = half * (k + 6) / 34;
                    g.fill(cx - wide, top - 36 + k, cx + wide, top - 35 + k, k % 9 == 0 ? 0xFFB9A77E : 0xFFD9C9A0);
                    for (int s = -4; s <= 4; s += 2) g.fill(cx + wide * s / 5 - wide / 12, top - 36 + k, cx + wide * s / 5 + wide / 12, top - 35 + k, 0xFF7C2F2A);
                }
                for (int k = 0; k < 2 * half; k += 14) {
                    int c = k / 14 % 2 == 0 ? 0xFF7C2F2A : 0xFFD9C9A0, e = Math.min(cx - half + k + 14, cx + half);
                    g.fill(cx - half + k, top - 8, e, top - 2, c);
                    g.fill(cx - half + k + 3, top - 2, e - 3, top + 1, c);
                }
                for (int side : new int[]{x - 22, x1}) {
                    for (int k = 0; k < 22; k += 5) g.fill(side + k, top - 1, Math.min(side + k + 5, side + 22), y1 + 8, k / 5 % 2 == 0 ? 0xFFCDBB90 : 0xFFBFAC80);
                    g.fill(side, top - 1, side + 22, top + 2, 0x50000000);
                    g.fill(side + 9, top - 4, side + 13, y1 + 10, 0xFF6B4A2B);
                    g.fill(side + 9, top - 4, side + 10, y1 + 10, 0xFF8B6234);
                    // Štít na žrdi a opretá kopija.
                    int sy = top + 46;
                    g.fill(side + 3, sy, side + 19, sy + 12, 0xFF2A3B24);
                    g.fill(side + 5, sy + 12, side + 17, sy + 17, 0xFF2A3B24);
                    g.fill(side + 8, sy + 17, side + 14, sy + 20, 0xFF2A3B24);
                    g.fill(side + 4, sy + 1, side + 18, sy + 11, 0xFF56683A);
                    g.fill(side + 10, sy + 1, side + 12, sy + 18, Ui.BRASS);
                    g.fill(side + 4, sy + 5, side + 18, sy + 7, Ui.BRASS);
                    g.fill(side + 17, top + 90, side + 19, y1 + 8, 0xFF8B6234);
                    g.fill(side + 16, top + 82, side + 20, top + 90, 0xFF9AA0A6);
                    g.fill(side + 17, top + 78, side + 19, top + 82, 0xFFC9CED2);
                }
                g.fill(cx - 1, top - 50, cx + 1, top - 35, 0xFF6B4A2B);
                g.fill(cx + 1, top - 50, cx + 16, top - 42, 0xFF7C2F2A);
                g.fill(cx + 12, top - 48, cx + 16, top - 44, 0xFFD9C9A0);
            }
            case UNREST -> {
                // Strážna veža za súmraku: kamenné múry s fakľami po stranách, hore cimburie a poplašný zvon v drevenej stolici.
                for (int k = 0; k < 6; k++) g.fill(x - 24, top - 34 + k * 5, x1 + 24, top - 29 + k * 5, new int[]{0xFF2A2036, 0xFF46283C, 0xFF6E3338, 0xFF9A4630, 0xFFC46A33, 0xFFDD9444}[k]);
                block(g, x - 24, top - 8, x1 + 24, y1 + 10, 0xFF57525A);
                for (int k = 0; x - 24 + k * 22 < x1 + 24; k++) {
                    int mx = x - 24 + k * 22, me = Math.min(mx + 13, x1 + 24);
                    g.fill(mx, top - 19, me, top - 8, 0xFF57525A);
                    g.fill(mx, top - 19, me, top - 17, 0xFF7D7780);
                    g.fill(me - 1, top - 17, me, top - 8, 0xFF3A363E);
                }
                g.fill(x - 24, top - 8, x1 + 24, top - 7, 0xFF7D7780);
                for (int side : new int[]{x - 24, x1}) for (int k = 0; top + k * 11 < y1 + 8; k++) {
                    int by = top + k * 11;
                    g.fill(side, by, side + 24, by + 1, 0xFF3A363E);
                    g.fill(side + (k % 2 == 0 ? 8 : 16), by, side + (k % 2 == 0 ? 9 : 17), Math.min(by + 11, y1 + 10), 0xFF3A363E);
                }
                for (int cx : new int[]{x - 13, x1 + 13}) for (int cy : new int[]{top + 34, y1 - 60}) {
                    // Žiara na múre, držiak a plameň.
                    g.fill(cx - 9, cy - 18, cx + 9, cy + 6, 0x30FFB040);
                    g.fill(cx - 6, cy - 14, cx + 6, cy + 2, 0x40FFB040);
                    g.fill(cx - 1, cy, cx + 2, cy + 16, 0xFF5E4024);
                    g.fill(cx - 3, cy + 5, cx + 4, cy + 7, 0xFF2B2A2E);
                    g.fill(cx - 3, cy - 6, cx + 4, cy + 1, 0xFFD9621E);
                    g.fill(cx - 2, cy - 10, cx + 3, cy, 0xFFF0A02E);
                    g.fill(cx, cy - 13, cx + 1, cy - 1, 0xFFFFE08A);
                }
                int mx = (x + x1) / 2;
                g.fill(mx - 24, top - 38, mx + 24, top - 34, 0xFF5E4024);
                g.fill(mx - 24, top - 38, mx + 24, top - 37, 0xFF8B6234);
                for (int px : new int[]{mx - 21, mx + 17}) g.fill(px, top - 34, px + 4, top - 8, 0xFF5E4024);
                g.fill(mx - 1, top - 34, mx + 2, top - 31, Ui.BRASS_DARK);
                int[] bell = {3, 5, 6, 6, 7, 7, 8, 8, 9, 10, 12, 13};
                for (int k = 0; k < bell.length; k++) {
                    int by = top - 31 + k * 3 / 2;
                    g.fill(mx - bell[k], by, mx + bell[k] + 1, by + 2, Ui.BRASS);
                    g.fill(mx - bell[k] + 2, by, mx - bell[k] / 3, by + 2, Ui.BRASS_LIGHT);
                    g.fill(mx + bell[k] - 1, by, mx + bell[k] + 1, by + 2, Ui.BRASS_DARK);
                }
                g.fill(mx - 2, top - 13, mx + 3, top - 9, 0xFF2B2A2E);
            }
            case SHADOW -> {
                // Nočná kancelária: tmavé obloženie, po stranách okná so žalúziami, hore lampa so zeleným tienidlom.
                block(g, x - 22, top - 8, x1 + 22, y1 + 10, 0xFF191D26);
                g.fill(x - 22, top - 10, x1 + 22, top - 7, 0xFF3A2A1C);
                g.fill(x - 22, top - 10, x1 + 22, top - 9, 0xFF5E4630);
                for (int wx : new int[]{x - 18, x1 + 4}) {
                    g.fill(wx, top + 4, wx + 14, y1 - 30, 0xFF3A2A1C);
                    g.fill(wx + 1, top + 5, wx + 13, y1 - 31, 0xFF33507A);
                    for (int ly = top + 6; ly < y1 - 34; ly += 5) {
                        g.fill(wx + 1, ly, wx + 13, ly + 3, 0xFFB9A98A);
                        g.fill(wx + 1, ly + 2, wx + 13, ly + 3, 0xFF7E7058);
                    }
                    // Zväzky spisov pod oknom.
                    for (int k = 0; k < 4; k++) {
                        int fy = y1 - 6 - k * 5, off = k % 2;
                        g.fill(wx + off, fy, wx + 13 + off, fy + 4, k % 2 == 0 ? 0xFFC9B486 : 0xFFA8322E);
                        g.fill(wx + off, fy + 3, wx + 13 + off, fy + 4, 0xFF6E5A38);
                    }
                }
                int mx = (x + x1) / 2;
                g.fill(mx - 60, top - 9, mx + 60, top - 7, 0xFF8F7A3A);
                g.fill(mx - 2, top - 34, mx + 2, top - 26, Ui.BRASS_DARK);
                g.fill(mx - 8, top - 36, mx + 8, top - 33, Ui.BRASS);
                for (int k = 0; k < 9; k++) {
                    int w = 18 + k * 3;
                    g.fill(mx - w, top - 26 + k, mx + w, top - 25 + k, k == 0 ? 0xFF5FA377 : 0xFF2E6B47);
                    g.fill(mx - w, top - 26 + k, mx - w + 8, top - 25 + k, 0xFF4C9468);
                }
                g.fill(mx - 42, top - 17, mx + 42, top - 15, Ui.BRASS);
                g.fill(mx - 8, top - 15, mx + 8, top - 11, 0xFFFFE9A8);
            }
            default -> {
            }
        }
    }

    private static void column(GuiGraphicsExtractor g, int x, int y0, int y1) {
        // Kamenný stĺp: hlavica, driek s kanelúrami, pätka.
        g.fill(x - 2, y0, x + 16, y0 + 6, 0xFF4A4741);
        g.fill(x - 1, y0 + 1, x + 15, y0 + 5, 0xFFD8D3C9);
        g.fill(x, y0 + 6, x + 14, y1 - 6, 0xFF4A4741);
        g.fill(x + 1, y0 + 6, x + 13, y1 - 6, 0xFFC9C4BA);
        for (int fx = x + 3; fx < x + 13; fx += 3) g.fill(fx, y0 + 8, fx + 1, y1 - 8, 0xFFA9A398);
        g.fill(x + 1, y0 + 6, x + 2, y1 - 6, 0xFFE8E4DC);
        g.fill(x - 2, y1 - 6, x + 16, y1, 0xFF4A4741);
        g.fill(x - 1, y1 - 5, x + 15, y1 - 1, 0xFFD8D3C9);
    }

    // ---------------------------------------------------------------- záložky

    /** Záložka nad rámom v tvare podľa miesta. Vybraná siaha nižšie a splýva s plochou. */
    public void tab(GuiGraphicsExtractor g, Font font, int x0, int y0, int x1, int y1, boolean selected, boolean hot,
                    int color, String text) {
        int bottom = y1 + (selected ? ordinal() >= EXCHANGE.ordinal() ? 2 : 6 : 0);
        int label;
        int left = x0;
        switch (this) {
            case BANK, ATM, TERMINAL -> {
                // Kovová tabuľka s nitmi.
                boolean brass = this == BANK;
                int face = brass ? (selected ? Ui.BRASS_LIGHT : hot ? 0xFFE6BE4E : Ui.BRASS) : (selected ? 0xFFD8E0E7 : hot ? 0xFFB8C3CD : 0xFF9AA6B1);
                int dark = brass ? Ui.BRASS_DARK : 0xFF2B333B;
                g.fill(x0, y0, x1, bottom, dark);
                g.fill(x0 + 1, y0 + 1, x1 - 1, bottom, face);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x60FFFFFF);
                g.fill(x0 + 3, y0 + 6, x0 + 5, y0 + 8, dark);
                g.fill(x1 - 5, y0 + 6, x1 - 3, y0 + 8, dark);
                label = 0xFF1E140A;
                x0 += 4;
            }
            case BOARD -> {
                // Lístok pripnutý špendlíkom.
                int face = selected ? Ui.PAGE : hot ? 0xFFF8EED4 : 0xFFE9DDBB;
                g.fill(x0 + 1, y0 + 2, x1 + 1, bottom + 1, 0x40000000);
                g.fill(x0, y0 + 1, x1, bottom, face);
                pin(g, (x0 + x1) / 2 - 2, y0, color);
                label = Ui.INK;
                x0 += 4;
            }
            case MARKET -> {
                // Látková vlajka so zúbkami.
                int c = hot && !selected ? lighten(color) : color;
                g.fill(x0, y0, x1, bottom, c);
                g.fill(x0, y0, x1, y0 + 1, lighten(c));
                if (!selected) {
                    for (int zx = x0; zx < x1; zx += 6) g.fill(zx + 2, bottom, Math.min(x1, zx + 4), bottom + 2, c);
                }
                label = 0xFFF4E6C6;
                x0 += 4;
            }
            case EXCHANGE -> {
                // Bridlicová tabuľka s kriedovým nápisom.
                int c = selected ? 0xFF3E4B53 : hot ? 0xFF36424A : 0xFF262E34;
                g.fill(x0, y0, x1, bottom, Ui.BRASS_DARK);
                g.fill(x0 + 1, y0 + 1, x1 - 1, bottom, c);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, selected ? Ui.BRASS_LIGHT : Ui.BRASS);
                label = 0xFFE2E6DE;
                x0 += 4;
            }
            case INSURANCE, HOLDING, REGISTER, TRADE, PRESS, INFLUENCE, FX, SHOP, STATE, COURT, SHADOW, WORLD, UNREST, WAR, VELVET -> {
                int base = this == INSURANCE ? 0xFF22365C : this == HOLDING ? 0xFF1F3B2C : this == REGISTER ? 0xFF66452E
                        : this == PRESS ? 0xFF3A393D : this == INFLUENCE ? 0xFF54295C : this == FX ? 0xFF24606C : this == STATE ? 0xFF7E1F2B
                        : this == COURT ? 0xFF2F4F45 : this == SHADOW ? 0xFF2F3644 : this == WORLD ? 0xFF1F4E5F : this == UNREST ? 0xFF8A3F22 : this == WAR ? 0xFF56683A : this == VELVET ? 0xFF65152F : 0xFF8B6234;
                int c = selected || hot ? lighten(base) : base;
                g.fill(x0, y0, x1, bottom, Ui.BRASS_DARK);
                g.fill(x0 + 1, y0 + 1, x1 - 1, bottom, c);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, selected ? Ui.BRASS_LIGHT : Ui.BRASS);
                label = 0xFFF4E6C6;
                x0 += 4;
            }
            case ELITE -> {
                // Zástava zo siene: svetlý kameň okolo skla, hrot dole; otvorená svieti a dotýka sa strany.
                int up = selected ? y0 - 3 : y0, stone = selected ? 0xFFEFE4E4 : hot ? 0xFFB8A9B4 : 0xFF6B6074;
                g.fill(x0 + 1, up, x1 - 1, bottom, stone);
                g.fill(x0, up + 1, x1, bottom, stone);
                g.fillGradient(x0 + 1, up + 1, x1 - 1, bottom, selected ? 0xFF8A45F5 : hot ? 0xFF43207A : 0xFF2A1A40, selected ? 0xFF3F128C : 0xFF150D21);
                g.fill(x0 + 2, up + 1, x1 - 2, up + 2, selected ? 0xA0FFFFFF : 0x30FFFFFF);
                if (selected) {
                    g.fill(x0 + 1, bottom - 1, x1 - 1, bottom, 0xFFFF5CC0);
                    diamond(g, (x0 + x1) / 2, up - 1, 2, E_PINK, 0xFFFFC0E6);
                }
                String es = Ui.fit(font, text, x1 - x0 - TAB_ICON - 4, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, es), x0 + TAB_ICON, up + 5, selected ? 0xFFFFFFFF : 0xFFC4B4DE, true);
                return;
            }
            case GRAVE_RED, GRAVE_TEAL -> {
                // Náhrobná doska so skosenými rohmi; otvorená svieti a má kostenú hranu.
                int c = selected ? tone(0, 0xFF8A1A2C, 0xFF0F6E69) : hot ? 0xFF37303A : 0xFF241F27, rim = selected ? G_BONE : 0xFF5A5460;
                g.fill(x0 + 2, y0, x1 - 2, bottom, rim);
                g.fill(x0, y0 + 2, x1, bottom, rim);
                g.fill(x0 + 2, y0 + 1, x1 - 2, bottom, c);
                g.fill(x0 + 1, y0 + 2, x1 - 1, bottom, c);
                g.fill(x0 + 2, y0 + 1, x1 - 2, y0 + 2, 0x30FFFFFF);
                if (selected) diamond(g, x0 + 7, y0 + 8, 2, accent(), 0xFFFFFFFF);
                String gs = Ui.fit(font, text, x1 - x0 - 16, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, gs), x0 + (selected ? 13 : 6), y0 + 4, selected ? 0xFFFFFFFF : 0xFFB5A79C, false);
                return;
            }
            case RIFT -> {
                // Biely plát posunutý oproti rámu; otvorený svieti a hranou sa dotýka strany.
                int up = selected ? y0 - 2 : y0, c = selected ? 0xFFEEF2FC : hot ? 0xFF2B48A8 : 0xFF1B2650;
                g.fill(x0 + 2, up + 2, x1 + 2, bottom, 0xFF060812);
                g.fill(x0, up, x1 - 3, bottom, selected ? 0xFF4F86FF : 0xFF8D9BBD);
                g.fill(x1 - 3, up + 3, x1, bottom, selected ? 0xFF4F86FF : 0xFF8D9BBD);
                g.fill(x0 + 1, up + 1, x1 - 4, bottom, c);
                g.fill(x1 - 4, up + 4, x1 - 1, bottom, c);
                String rs = Ui.fit(font, text, x1 - x0 - 12, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, rs), x0 + 6, up + 4, selected ? 0xFF141C3C : 0xFFD3E4FF, false);
                return;
            }
            case MASK -> {
                // Lakovaná doštička so striebornou niťou; otvorená je biela ako maska.
                int up = selected ? y0 - 2 : y0, c = selected ? 0xFFF1EFF5 : hot ? 0xFF3C3846 : 0xFF24212B;
                g.fill(x0 + 1, up, x1 - 1, bottom, selected ? 0xFFFFFFFF : 0xFF8C8798);
                g.fill(x0, up + 1, x1, bottom, selected ? 0xFFFFFFFF : 0xFF8C8798);
                g.fill(x0 + 1, up + 1, x1 - 1, bottom, c);
                String ms = Ui.fit(font, text, x1 - x0 - 12, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, ms), x0 + 6, up + 4, selected ? 0xFF1B1820 : 0xFFD9D5E2, false);
                return;
            }
            case OATH -> {
                // Doska z čierneho mramoru so zlatou hranou; otvorená je slonovinová ako zvitok zákona.
                int up = selected ? y0 - 2 : y0;
                g.fill(x0, up, x1, bottom, 0xFF0B0A0D);
                g.fill(x0 + 1, up + 1, x1 - 1, bottom, selected ? 0xFFEFE6D0 : hot ? 0xFF3D3527 : 0xFF25232A);
                g.fill(x0, up, x1, up + 2, selected ? 0xFFF2CF7A : 0xFFC99A3A);
                g.fill(x0, up + 2, x0 + 1, bottom, 0xFF8A6526);
                g.fill(x1 - 1, up + 2, x1, bottom, 0xFF8A6526);
                String os = Ui.fit(font, text, x1 - x0 - 12, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, os), x0 + 6, up + 4, selected ? 0xFF2A2115 : 0xFFE8D9B8, false);
                return;
            }
            case MIND -> {
                // Porcelánová doštička so svietiacim pásom; otvorená je biela, ostatné sú v tieni.
                int up = selected ? y0 - 2 : y0;
                g.fill(x0, up + 1, x1, bottom, 0xFF071216);
                g.fill(x0 + 1, up, x1 - 1, bottom, 0xFF071216);
                g.fill(x0 + 1, up + 1, x1 - 1, bottom, selected ? 0xFFF3EEE3 : hot ? 0xFF2A4A53 : 0xFF1A323A);
                g.fill(x0 + 1, up + 1, x1 - 1, up + 2, selected ? 0xFFFFFFFF : 0xFFC98A55);
                g.fill(x0 + 1, bottom - 1, x1 - 1, bottom, selected ? 0xFF35DCD6 : 0xFF16777A);
                String ns = Ui.fit(font, text, x1 - x0 - 10, Ui.LABEL);
                g.text(font, Ui.in(Ui.LABEL, ns), x0 + 5, up + 4, selected ? 0xFF13262D : 0xFFD8E8E4, false);
                return;
            }
            case CITY -> {
                int c = selected ? 0xFF2D4466 : hot ? 0xFF2A3D5C : 0xFF1F2E44;
                g.fill(x0, y0, x1, bottom, Ui.BRASS_DARK);
                g.fill(x0 + 1, y0 + 1, x1 - 1, bottom, c);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, Ui.BRASS);
                label = Ui.BRASS_LIGHT;
                x0 += 4;
            }
            default -> {
                // Stužka knihy so stupňovitým výrezom a mincou.
                int c = hot && !selected ? lighten(color) : color;
                g.fill(x0, y0, x1, bottom, c);
                g.fill(x0, y0, x1, y0 + 1, lighten(c));
                g.fill(x0, y0, x0 + 1, bottom, lighten(c));
                g.fill(x1 - 1, y0, x1, bottom, 0x40000000);
                int mid = (x0 + x1) / 2;
                g.fill(mid - 4, bottom - 2, mid + 4, bottom, paper());
                g.fill(mid - 2, bottom - 4, mid + 2, bottom - 2, paper());
                Ui.coin(g, x0 + 5, y0 + 5);
                label = 0xFFF4E6C6;
                x0 += 10;
            }
        }
        String s = Ui.fit(font, text, x1 - x0 - 4, Ui.LABEL);
        g.text(font, Ui.in(Ui.LABEL, s), x0 + 4, y0 + 4, label, false);
        // V každom vzhľade rovnako: otvorená záložka má svetlý pás hore, ostatné sú stlmené.
        if (selected) g.fill(left, y0 - 2, x1, y0, Ui.BRASS_LIGHT);
        else if (!hot) g.fill(left, y0, x1, bottom, 0x50000000);
    }

    static int lighten(int c) {
        int r = Math.min(255, ((c >> 16) & 0xFF) + 24);
        int gg = Math.min(255, ((c >> 8) & 0xFF) + 24);
        int b = Math.min(255, (c & 0xFF) + 24);
        return (c & 0xFF000000) | (r << 16) | (gg << 8) | b;
    }
}

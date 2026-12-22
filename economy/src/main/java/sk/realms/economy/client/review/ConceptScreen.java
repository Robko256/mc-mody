package sk.realms.economy.client.review;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.ExchangeMenu;

/** Návrhy obrazoviek míľnika 2 s ukážkovými číslami (len na snímky, nič nerobia). */
public final class ConceptScreen extends FramedScreen<ExchangeMenu> {
    private static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, PW = Ui.PAGE_W;
    private final int page;
    private static final String[][] TABS = {
            {"Poistiť", "Zmluvy", "Škody", "Moja poisťovňa"}, {"Poistiť", "Zmluvy", "Škody", "Moja poisťovňa"},
            {"Skupina", "Peniaze", "Presuny"}, {"Skupina", "Peniaze", "Presuny"},
            {"Môj záznam", "Overiť", "Poplatok"}, {"Úvery", "Upomienky", "Klienti"},
            {"Ceny", "Poslať", "Na ceste"}, {"Ceny", "Poslať", "Na ceste"},
            {"Poistiť", "Zmluvy", "Škody", "Moja poisťovňa"}, {"Môj záznam", "Overiť", "Poplatok"}, {"Ceny", "Poslať", "Na ceste"}};
    private static final int[] TAB = {0, 3, 0, 2, 1, 1, 0, 1, 2, 0, 2};
    private static final Skin[] SKIN = {Skin.INSURANCE, Skin.INSURANCE, Skin.HOLDING, Skin.HOLDING, Skin.REGISTER, Skin.BANK, Skin.TRADE, Skin.TRADE, Skin.INSURANCE, Skin.REGISTER, Skin.TRADE};
    private static final String[] TITLE = {"Poisťovňa", "Šimonova poisťovňa", "Šimon Holding", "Šimon Holding", "Úverový register", "Šimonova banka", "Obchodná stanica", "Obchodná stanica", "Poisťovňa", "Úverový register", "Obchodná stanica"};

    public ConceptScreen(Inventory inv, int page) {
        super(ExchangeMenu.remote(0, inv), inv, Component.literal(TITLE[page]), false);
        this.page = page;
    }

    private boolean opened;

    /** Záložku treba nastaviť až po init, inak by sa tlačidlá vytvorili bez polohy okna. */
    @Override
    protected void init() {
        super.init();
        if (opened) return;
        opened = true;
        selectTab(TAB[page]);
    }

    private static Component t(String s) { return Component.literal(s); }

    @Override
    protected List<Component> tabs() { return java.util.Arrays.stream(TABS[page]).map(s -> (Component) t(s)).toList(); }

    @Override
    protected Skin skin() { return SKIN[page]; }

    @Override
    protected List<Chip> chips() { return List.of(new Chip(t("84 250 €"), Ui.HEADER_TEXT)); }

    private void main(int w, String s) { primary(w, t(s), () -> { }); }

    private void small(int x, int y, int w, String s, boolean on) { button(x, y, w, 16, t(s), on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> { }); }

    @Override
    protected void initTab(int tab) {
        switch (page) {
            case 0 -> main(176, "Poistiť za 350 € na 7 dní");
            case 1 -> {
                small(LX0 + 100, 180, 76, "Uložiť", true);
                small(RX0, 122, 56, "Oprava", true);
                small(RX0 + 60, 122, 56, "Peniaze", false);
                small(RX0 + 120, 122, 56, "Oboje", false);
            }
            case 2 -> {
                String[] goals = {"Expanzia", "Zisk", "Rast", "Udržať"};
                for (int i = 0; i < 4; i++) small(RX0 + i % 2 * 90, 60 + i / 2 * 19, 86, goals[i], i == 1);
                main(110, "Uložiť vedenie");
                button(RX0 + 114, Ui.ACTION_Y, 62, 16, t("Účet"), UiButton.Kind.SECONDARY, () -> { });
            }
            case 3 -> main(176, "Presunúť 5 000 €");
            case 4 -> main(176, "Nahliadnuť za 5 €");
            case 5 -> {
                main(110, "Poslať 2. upomienku");
                button(RX0 + 114, Ui.ACTION_Y, 62, 16, t("Odpustiť"), UiButton.Kind.SECONDARY, () -> { });
            }
            case 6 -> main(176, "Poslať tovar sem");
            case 7 -> main(176, "Naložiť voz a poslať");
            case 8 -> main(176, "Súhlasím, začnite opravu");
            case 9 -> main(176, "Splatiť 260 € teraz");
            default -> main(176, "Poslať ďalší voz");
        }
    }

    private void kv(GuiGraphicsExtractor g, String k, String v, int x0, int x1, int y, int color) {
        Ui.text(g, font, k, x0, y, x1 - x0 - Ui.width(font, v, Ui.BOLD) - 5, Ui.INK_SOFT);
        Ui.boldRight(g, font, v, x1, y, color);
    }

    private void check(GuiGraphicsExtractor g, int x, int y, String s, boolean on) {
        g.fill(x + 1, y + 1, x + 8, y + 8, Ui.INK_SOFT);
        g.fill(x + 2, y + 2, x + 7, y + 7, Ui.PAPER_HI);
        if (on) g.fill(x + 3, y + 3, x + 6, y + 6, Ui.STAMP);
        Ui.text(g, font, s, x + 12, y, 164, on ? Ui.INK : Ui.INK_SOFT);
    }

    private void lab(GuiGraphicsExtractor g, String s, int x, int y) { Ui.label(g, font, t(s), x, y, 176, Ui.INK_SOFT); }

    private void field(GuiGraphicsExtractor g, String s, int x, int y, int w) {
        g.fill(x, y, x + w, y + 16, Ui.PAPER_HI);
        g.fill(x, y + 15, x + w, y + 16, Ui.INK_SOFT);
        g.text(font, Ui.in(Ui.LABEL, s), x + 4, y + 4, Ui.INK, false);
    }

    private void sel(GuiGraphicsExtractor g, int x, int y, int h) { g.fill(x - 2, y - 1, x + PW + 2, y + h - 1, Ui.ROW_SELECTED); }

    private void two(GuiGraphicsExtractor g, int y, String a, String b, String ra, String rb, int ca, int cb, boolean on) {
        if (on) sel(g, LX0, y, 24);
        Ui.bold(g, font, t(a), LX0, y, PW - Ui.width(font, ra, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, ra, LX1, y, ca);
        Ui.text(g, font, b, LX0, y + 11, PW - Ui.width(font, rb) - 5, Ui.INK_SOFT);
        Ui.textRight(g, font, rb, LX1, y + 11, cb);
    }

    /** Známka A–E, vybraná je väčšia. */
    private void grades(GuiGraphicsExtractor g, int on) {
        int[] c = {0xFF2F6B2E, 0xFF7C9A35, 0xFFD9A92B, 0xFFC9682C, 0xFF9B2C1F};
        for (int i = 0; i < 5; i++) {
            int x = RX0 + i * 35, up = i == on ? 5 : 0;
            g.fill(x, 54 - up, x + 32, 74 + up, Ui.INK);
            g.fill(x + 1, 55 - up, x + 31, 73 + up, i == on ? c[i] : (c[i] & 0xFFFFFF) | 0x70000000);
            Ui.big(g, font, "ABCDE".substring(i, i + 1), x + 11, 57, 20, i == on ? Ui.INK : 0xFFF4E7C7);
        }
    }

    /** Mapa ciest: domov v strede, Horné mesto v horách, Prístavné pri mori, vozy na trase podľa dňa. */
    private void map(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, Ui.INK_SOFT);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFFDDC996);
        for (int y = y0 + 1; y < y1 - 1; y++) {
            int sea = x1 - 52 + (int) (7 * Math.sin(y / 9.0) + 4 * Math.sin(y / 4.0)) + Math.max(0, 70 - (y - y0)) / 2;
            if (sea < x1 - 1) {
                g.fill(sea, y, x1 - 1, y + 1, 0xFF7FA9B5);
                g.fill(sea, y, sea + 2, y + 1, 0xFF4F7C8C);
            }
        }
        for (int[] w : new int[][]{{150, 100}, {158, 128}, {146, 152}, {160, 80}}) g.fill(x0 + w[0], y0 + w[1], x0 + w[0] + 9, y0 + w[1] + 1, 0xFFB9D4D8);
        int[][] hills = {{14, 34, 13}, {34, 26, 17}, {60, 32, 14}, {82, 24, 12}, {20, 58, 9}, {96, 40, 9}};
        for (int[] h : hills) for (int i = 0; i < h[2]; i++) {
            int y = y0 + h[1] - h[2] + i + 6;
            g.fill(x0 + h[0] - i, y, x0 + h[0] + i + 1, y + 1, i < h[2] / 3 ? 0xFFF4EEDC : 0xFF9A8258);
            g.fill(x0 + h[0], y, x0 + h[0] + i + 1, y + 1, i < h[2] / 3 ? 0xFFD9CFB6 : 0xFF7D6743);
        }
        for (int[] tr : new int[][]{{72, 132}, {84, 144}, {14, 152}, {34, 156}, {64, 150}, {96, 128}, {104, 146}, {22, 84}, {90, 80}, {102, 88}}) {
            g.fill(x0 + tr[0], y0 + tr[1], x0 + tr[0] + 7, y0 + tr[1] + 6, 0xFF5E7A42);
            g.fill(x0 + tr[0] + 1, y0 + tr[1] - 2, x0 + tr[0] + 6, y0 + tr[1], 0xFF7A9656);
            g.fill(x0 + tr[0] + 3, y0 + tr[1] + 6, x0 + tr[0] + 4, y0 + tr[1] + 8, 0xFF5E3F1F);
        }
        int hx = x0 + 38, hy = y0 + 126, ax = x0 + 50, ay = y0 + 46, bx = x0 + 124, by = y0 + 92;
        road(g, hx, hy, ax, ay);
        road(g, hx, hy, bx, by);
        town(g, ax, ay, 0xFF46587A, "Horné mesto", "4 dni");
        town(g, bx, by, 0xFF2F7A86, "Prístavné", "3 dni");
        town(g, hx, hy, 0xFF8C3A2E, "Moje mesto", "");
        cart(g, hx + (bx - hx) * 2 / 3 - 2, hy + (by - hy) * 2 / 3 + 1, true);
        cart(g, hx + (ax - hx) / 2, hy + (ay - hy) / 2, false);
        cart(g, hx + (bx - hx) / 3 + 2, hy + (by - hy) / 3 + 2, false);
    }

    private void road(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        for (int i = 0; i <= 20; i++) if (i % 2 == 0) {
            int x = x0 + (x1 - x0) * i / 20, y = y0 + (y1 - y0) * i / 20;
            g.fill(x - 1, y - 1, x + 2, y + 1, Ui.STAMP);
        }
    }

    private void town(GuiGraphicsExtractor g, int x, int y, int roof, String name, String days) {
        for (int k = 0; k < 3; k++) {
            int hx = x - 13 + k * 9, hy = y - (k == 1 ? 5 : 0), h = k == 1 ? 9 : 6;
            g.fill(hx - 1, hy - h - 1, hx + 9, hy + 1, Ui.INK);
            g.fill(hx, hy - h, hx + 8, hy, 0xFFF0E4C6);
            for (int i = 0; i < 5; i++) g.fill(hx - 1 + i, hy - h - 1 - i, hx + 9 - i, hy - h - i, roof);
            g.fill(hx + 3, hy - 4, hx + 5, hy, Ui.INK);
        }
        String s = days.isEmpty() ? name : name + " · " + days;
        int w = Ui.width(font, s) + 6, lx = Math.max(RX0 + 3, Math.min(RX1 - 3 - w, x - w / 2));
        int ly = name.startsWith("Prí") ? y - 34 : y + 4;
        g.fill(lx, ly, lx + w, ly + 12, 0xE0FBF2DA);
        Ui.text(g, font, s, lx + 3, ly + 1, w, Ui.INK);
    }

    private void cart(GuiGraphicsExtractor g, int x, int y, boolean on) {
        g.fill(x - 7, y - 8, x + 8, y + 1, Ui.INK);
        g.fill(x - 6, y - 7, x + 7, y - 2, on ? 0xFFF3D36B : 0xFFFBF2DA);
        g.fill(x - 6, y - 2, x + 7, y, 0xFF8B6234);
        g.fill(x - 5, y, x - 1, y + 4, Ui.INK);
        g.fill(x + 2, y, x + 6, y + 4, Ui.INK);
        g.fill(x - 2, y - 7, x, y - 2, Ui.STAMP);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        switch (page) {
            case 0 -> {
                lab(g, "Čo poisťujem", LX0, Ui.TOP);
                two(g, 64, "Dom", "12 × 9, výška 8", "18 400 €", "", Ui.INK, Ui.INK, true);
                two(g, 89, "Sklad", "10 × 8, výška 5", "9 600 €", "", Ui.INK, Ui.INK, false);
                Ui.text(g, font, "+ Pridať ďalšiu časť domu", LX0, 114, PW, Ui.STAMP);
                Ui.rule(g, LX0, LX1, 128);
                lab(g, "Čo obhliadka našla", LX0, 133);
                kv(g, "Drevená strecha", "+20 %", LX0, LX1, 145, Ui.RED);
                kv(g, "Tma v sklade", "+15 %", LX0, LX1, 157, Ui.RED);
                kv(g, "Studňa pri dome", "−10 %", LX0, LX1, 169, Ui.GREEN);
                Ui.wrap(g, font, t("Zavesením lampášov ušetríš 42 € týždenne."), LX0, 187, PW, Ui.INK_SOFT, 3);
                lab(g, "Poisťovateľ", RX0, 23);
                Ui.title(g, font, t("Mestská poisťovňa"), RX0, 33, PW, Ui.INK);
                int w = Ui.big(g, font, "350 €", RX0, 49, PW, Ui.INK);
                Ui.text(g, font, "za 7 dní", RX0 + w + 7, 55, 80, Ui.INK_SOFT);
                kv(g, "Základ 1 % z 28 000 €", "280 €", RX0, RX1, 78, Ui.INK);
                kv(g, "Prirážky a zľavy +25 %", "70 €", RX0, RX1, 90, Ui.INK);
                Ui.rule(g, RX0, RX1, 104);
                kv(g, "Škodu uhradí", "opravou blokov", RX0, RX1, 110, Ui.STAMP);
                kv(g, "Moja spoluúčasť", "10 %", RX0, RX1, 122, Ui.INK);
                kv(g, "Platí od", "2. dňa", RX0, RX1, 134, Ui.INK);
                Ui.wrap(g, font, t("Kryté: oheň, blesk, výbuch, príšery, iný hráč. Nekryté: škoda, ktorú si urobíš sám."), RX0, 152, PW, Ui.INK_SOFT, 4);
            }
            case 1 -> {
                lab(g, "Prirážky a zľavy určuješ ty", LX0, Ui.TOP);
                String[][] r = {{"Základná sadzba", "1,00 %"}, {"Drevená strecha", "+20 %"}, {"Tma vnútri", "+15 %"}, {"Láva do 8 blokov", "+40 %"}, {"Voda nablízku", "−10 %"}, {"Po každej škode", "+25 %"}, {"Spoluúčasť klienta", "10 %"}};
                for (int i = 0; i < r.length; i++) {
                    if (i == 3) sel(g, LX0, 65 + i * 12, 12);
                    kv(g, r[i][0], r[i][1], LX0, LX1, 65 + i * 12, r[i][1].startsWith("−") ? Ui.GREEN : Ui.INK);
                }
                lab(g, "Láva do 8 blokov (%)", LX0, 169);
                field(g, "40", LX0, 180, 92);
                Ui.text(g, font, "Lacná láva pritiahne zlé domy.", LX0, 204, PW, Ui.INK_SOFT);
                lab(g, "Posledných 7 dní", RX0, 23);
                int w = Ui.big(g, font, "+1 720 €", RX0, 33, PW, Ui.GREEN);
                Ui.text(g, font, "zisk", RX0 + w + 7, 39, 60, Ui.INK_SOFT);
                kv(g, "Poistné od 14 klientov", "3 860 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Vyplatené škody", "−2 140 €", RX0, RX1, 70, Ui.RED);
                kv(g, "Kapitál poisťovne", "162 000 €", RX0, RX1, 82, Ui.INK);
                kv(g, "Poistené spolu", "386 000 €", RX0, RX1, 94, Ui.INK);
                lab(g, "Ako platíš škody", RX0, 111);
                Ui.wrap(g, font, t("Oprava: stavbári vrátia bloky a podvod sa neoplatí. Peniaze: rýchle, ale klient si môže dom podpáliť."), RX0, 144, PW, Ui.INK_SOFT, 4);
                check(g, RX0, 196, "Zaistenie: 40 % poistného", true);
                Ui.text(g, font, "NPC zaisťovňa platí 40 % škôd", RX0 + 12, 207, 160, Ui.INK_SOFT);
            }
            case 2 -> {
                two(g, 53, "Tehelňa Šimon", "100 %, vedie manažér", "+2 400 €", "darí sa", Ui.GREEN, Ui.GREEN, true);
                two(g, 79, "Pekáreň U Šimona", "100 %, vediem sám", "+310 €", "stagnuje", Ui.GREEN, Ui.BRASS_DARK, false);
                two(g, 105, "Zvolen Invest", "100 %, vediem sám", "+1 150 €", "darí sa", Ui.GREEN, Ui.GREEN, false);
                two(g, 131, "Rybárske cechy", "51 %, vedie manažér", "−620 €", "prerába", Ui.RED, Ui.RED, false);
                Ui.rule(g, LX0, LX1, 159);
                kv(g, "Zisk skupiny za 7 dní", "+3 240 €", LX0, LX1, 165, Ui.GREEN);
                kv(g, "Hotovosť skupiny", "146 800 €", LX0, LX1, 177, Ui.INK);
                kv(g, "Dlh skupiny", "38 000 €", LX0, LX1, 189, Ui.RED);
                Ui.text(g, font, "Vzájomné platby sú bez poplatku.", LX0, 207, PW, Ui.INK_SOFT);
                lab(g, "Vedenie dcéry", RX0, 23);
                Ui.title(g, font, t("Tehelňa Šimon"), RX0, 33, PW, Ui.INK);
                lab(g, "Cieľ manažéra", RX0, 49);
                lab(g, "Manažér", RX0, 102);
                for (int i = 0; i < 5; i++) {
                    int x = RX0 + i * 20;
                    g.fill(x, 113, x + 17, 126, Ui.INK_SOFT);
                    g.fill(x + 1, 114, x + 16, 125, i < 3 ? Ui.BRASS : Ui.PAPER_HI);
                    Ui.bold(g, font, t("" + (i + 1)), x + 6, 115, 10, Ui.INK);
                }
                Ui.boldRight(g, font, "1 050 €", RX1, 110, Ui.INK);
                Ui.textRight(g, font, "za týždeň", RX1, 121, Ui.INK_SOFT);
                lab(g, "Toto si určujem sám", RX0, 137);
                check(g, RX0, 149, "Ceny", false);
                check(g, RX0 + 88, 149, "Mzdy", false);
                check(g, RX0, 162, "Dividendy", true);
                check(g, RX0 + 88, 162, "Úvery", true);
                Ui.text(g, font, "Vyššia úroveň = menej chýb.", RX0, 180, PW, Ui.INK_SOFT);
            }
            case 3 -> {
                lab(g, "Z ktorej dcéry", LX0, Ui.TOP);
                two(g, 64, "Rybárske cechy", "51 %, zvyšok menšina", "11 200 €", "na účte", Ui.INK, Ui.INK_SOFT, true);
                lab(g, "Akým spôsobom", LX0, 95);
                String[][] r = {{"Služby holdingu", "Dcéra platí prehnanú faktúru"}, {"Lacný predaj majetku", "Holding kúpi sklad pod cenu"}, {"Pôžička so zástavou", "Pri krachu berieš majetok prvý"}};
                for (int i = 0; i < 3; i++) {
                    if (i == 0) sel(g, LX0, 106, 24);
                    Ui.bold(g, font, t(r[i][0]), LX0, 106 + i * 26, PW, Ui.INK);
                    Ui.text(g, font, r[i][1], LX0, 117 + i * 26, PW, Ui.INK_SOFT);
                }
                lab(g, "Suma", LX0, 186);
                field(g, "5000", LX0, 197, 92);
                lab(g, "Do holdingu príde", RX0, 23);
                int w = Ui.big(g, font, "5 000 €", RX0, 33, PW, Ui.INK);
                Ui.text(g, font, "celá suma", RX0 + w + 7, 39, 80, Ui.INK_SOFT);
                kv(g, "Dividendou by prišlo", "2 550 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Ostatní vlastníci prídu o", "2 450 €", RX0, RX1, 70, Ui.RED);
                Ui.rule(g, RX0, RX1, 84);
                lab(g, "Podozrenie centrálnej banky", RX0, 89);
                Ui.bar(g, RX0, 101, PW, 11, .34, Ui.RED);
                kv(g, "Šanca kontroly tento týždeň", "12 %", RX0, RX1, 117, Ui.RED);
                kv(g, "Keď ťa chytia: vrátiš", "5 000 €", RX0, RX1, 129, Ui.INK);
                kv(g, "a pokuta", "2 500 €", RX0, RX1, 141, Ui.RED);
                Ui.wrap(g, font, t("Ďalší presun podozrenie zvýši, pokojný týždeň zníži. Odhalenie vyjde na nástenke."), RX0, 157, PW, Ui.INK_SOFT, 4);
            }
            case 4 -> {
                lab(g, "Kto žiada o úver", LX0, Ui.TOP);
                String[][] r = {{"Kupec Matej", "chce 8 000 €"}, {"Kováčsky cech", "chce 12 000 €"}, {"Modrá niť", "chce 5 500 €"}, {"Pekáreň U Dunaja", "chce 3 000 €"}};
                for (int i = 0; i < 4; i++) two(g, 64 + i * 26, r[i][0], r[i][1], i == 0 ? "C" : i == 2 ? "A" : "?", i == 0 || i == 2 ? "overené" : "neoverené", i == 0 ? Ui.BRASS_DARK : i == 2 ? Ui.GREEN : Ui.INK_SOFT, Ui.INK_SOFT, i == 0);
                Ui.rule(g, LX0, LX1, 172);
                Ui.wrap(g, font, t("Register vedie centrálna banka. Poplatok určuje mesto a ide do jeho pokladnice."), LX0, 178, PW, Ui.INK_SOFT, 4);
                lab(g, "Výpis z registra", RX0, 23);
                Ui.title(g, font, t("Kupec Matej"), RX0, 33, PW, Ui.INK);
                grades(g, 2);
                kv(g, "Splácané úvery", "2", RX0, RX1, 88, Ui.INK);
                kv(g, "Dlh spolu", "12 400 €", RX0, RX1, 100, Ui.INK);
                kv(g, "Najdlhšie meškanie", "4 dni", RX0, RX1, 112, Ui.RED);
                kv(g, "Tretie upomienky", "0", RX0, RX1, 124, Ui.INK);
                kv(g, "Krachy", "0", RX0, RX1, 136, Ui.INK);
                Ui.rule(g, RX0, RX1, 150);
                Ui.wrap(g, font, t("Známku si vie opraviť: 28 dní bez meškania ju zdvihne o stupeň."), RX0, 156, PW, Ui.INK_SOFT, 3);
            }
            case 5 -> {
                lab(g, "Kto mešká so splátkou", LX0, Ui.TOP);
                two(g, 64, "Kupec Matej", "1. upomienka odoslaná", "420 €", "4 dni", Ui.INK, Ui.RED, true);
                two(g, 90, "Rybárske cechy", "3. upomienka, v registri", "1 860 €", "9 dní", Ui.INK, Ui.RED, false);
                two(g, 116, "Pekáreň U Dunaja", "zatiaľ bez upomienky", "150 €", "1 deň", Ui.INK, Ui.BRASS_DARK, false);
                Ui.rule(g, LX0, LX1, 144);
                check(g, LX0, 150, "Posielať automaticky", true);
                lab(g, "Poplatok za 3. upomienku (€)", LX0, 166);
                field(g, "25", LX0, 177, 92);
                Ui.text(g, font, "Poplatok platí dlžník.", LX0, 200, PW, Ui.INK_SOFT);
                lab(g, "Postup", RX0, 23);
                Ui.title(g, font, t("Kupec Matej"), RX0, 33, PW, Ui.INK);
                String[][] s = {{"1. upomienka", "po prvej zmeškanej splátke"}, {"2. upomienka", "po 3 dňoch, list na dverách"}, {"3. upomienka", "po 7 dňoch, zápis a poplatok"}, {"Zástava", "po 14 dňoch si ju banka vezme"}};
                g.fill(RX0 + 6, 60, RX0 + 8, 164, Ui.RULE);
                for (int i = 0; i < 4; i++) {
                    int y = 55 + i * 34;
                    g.fill(RX0 + 1, y, RX0 + 13, y + 12, Ui.INK_SOFT);
                    g.fill(RX0 + 2, y + 1, RX0 + 12, y + 11, i == 0 ? Ui.GREEN : i == 1 ? Ui.STAMP : Ui.PAPER_HI);
                    Ui.bold(g, font, t(s[i][0]), RX0 + 20, y - 1, 156, i == 1 ? Ui.STAMP : Ui.INK);
                    Ui.text(g, font, s[i][1], RX0 + 20, y + 11, 156, Ui.INK_SOFT);
                }
            }
            case 6 -> {
                Ui.label(g, font, t("Tovar"), LX0, Ui.TOP, 60, Ui.INK_SOFT);
                int[] col = {LX0 + 77, LX0 + 134, LX1};
                String[] city = {"doma", "Prístavné", "Horné"};
                for (int i = 0; i < 3; i++) Ui.labelRight(g, font, city[i], col[i], Ui.TOP, Ui.INK_SOFT);
                String[] goods = {"Chlieb", "Pšenica", "Drevo", "Kameň", "Tehly", "Sklo", "Železo", "Uhlie", "Vlna", "Koža"};
                int[][] p = {{6, 9, 8}, {2, 2, 5}, {4, 7, 3}, {1, 3, 1}, {8, 11, 7}, {3, 2, 5}, {12, 17, 8}, {3, 5, 2}, {5, 4, 9}, {10, 13, 7}};
                for (int i = 0; i < goods.length; i++) {
                    int y = 65 + i * 13;
                    if (i == 0) sel(g, LX0, y, 13);
                    Ui.text(g, font, goods[i], LX0, y, 64, Ui.INK);
                    for (int k = 0; k < 3; k++) {
                        int color = k == 0 ? Ui.INK : p[i][k] > p[i][0] ? Ui.GREEN : p[i][k] < p[i][0] ? Ui.RED : Ui.INK;
                        Ui.boldRight(g, font, p[i][k] + " €", col[k], y, color);
                    }
                }
                Ui.wrap(g, font, t("Zelená: tam predáš drahšie. Červená: tam nakúpiš lacnejšie."), LX0, 200, PW, Ui.INK_SOFT, 2);
                lab(g, "Vybrané mesto", RX0, 23);
                Ui.title(g, font, t("Prístavné"), RX0, 33, PW, Ui.INK);
                Ui.wrap(g, font, t("Rybárske mesto pri mori. Lacné sklo a vlna, chýba mu drevo, železo a chlieb."), RX0, 50, PW, Ui.INK, 3);
                kv(g, "Cesta", "3 dni", RX0, RX1, 88, Ui.INK);
                kv(g, "Doprava", "4 % z ceny", RX0, RX1, 100, Ui.INK);
                kv(g, "Riziko straty", "2 %", RX0, RX1, 112, Ui.RED);
                Ui.rule(g, RX0, RX1, 126);
                lab(g, "Správy z ciest", RX0, 131);
                Ui.wrap(g, font, t("Horné mesto: neúroda, pšenica zdražela na 5 €. Prístavné: búrka, vozy môžu meškať o deň."), RX0, 143, PW, Ui.INK_SOFT, 4);
            }
            case 7 -> {
                lab(g, "Tovar zo skladu trhoviska", LX0, Ui.TOP);
                two(g, 64, "Chlieb", "v sklade 320 ks", "200 ks", "kúpené po 6 €", Ui.INK, Ui.INK_SOFT, true);
                lab(g, "Kam", LX0, 95);
                check(g, LX0, 106, "Prístavné, 3 dni", true);
                check(g, LX0, 118, "Horné mesto, 4 dni", false);
                lab(g, "Ako mi zaplatia", LX0, 136);
                check(g, LX0, 147, "Cez banku po doručení (1 %)", true);
                check(g, LX0, 159, "Vopred, o 5 % menej", false);
                Ui.rule(g, LX0, LX1, 176);
                check(g, LX0, 183, "Poistiť náklad (27 €)", true);
                Ui.text(g, font, "Stratený náklad preplatí poisťovňa.", LX0, 197, PW, Ui.INK_SOFT);
                lab(g, "Zarobím", RX0, 23);
                int w = Ui.big(g, font, "+483 €", RX0, 33, PW, Ui.GREEN);
                Ui.text(g, font, "o 3 dni", RX0 + w + 7, 39, 60, Ui.INK_SOFT);
                kv(g, "Predaj 200 × 9 €", "1 800 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Nákup 200 × 6 €", "−1 200 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Doprava 4 %", "−72 €", RX0, RX1, 82, Ui.INK);
                kv(g, "Banka 1 %", "−18 €", RX0, RX1, 94, Ui.INK);
                kv(g, "Poistenie nákladu", "−27 €", RX0, RX1, 106, Ui.INK);
                Ui.rule(g, RX0, RX1, 121);
                lab(g, "Už na ceste", RX0, 126);
                kv(g, "Železo 60 ks, Prístavné", "zajtra", RX0, RX1, 138, Ui.INK);
                Ui.bar(g, RX0, 151, PW, 8, 2 / 3.0, Ui.STAMP);
                kv(g, "Pšenica 400 ks, Horné", "o 3 dni", RX0, RX1, 164, Ui.INK);
                Ui.bar(g, RX0, 177, PW, 8, 1 / 4.0, Ui.STAMP);
            }
            case 8 -> {
                lab(g, "Čo sa stalo", LX0, Ui.TOP);
                two(g, 64, "Dom, východná stena", "blesk, 41. deň v noci", "2 340 €", "krytá", Ui.INK, Ui.GREEN, true);
                two(g, 90, "Sklad, bočné dvere", "creeper, 29. deň", "310 €", "opravené", Ui.INK_SOFT, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 118);
                lab(g, "Čo likvidátor spočítal", LX0, 123);
                kv(g, "Smreková strecha, 38 blokov", "760 €", LX0, LX1, 135, Ui.INK);
                kv(g, "Múr a okná, 26 blokov", "1 080 €", LX0, LX1, 147, Ui.INK);
                kv(g, "Tovar v truhle", "500 €", LX0, LX1, 159, Ui.INK);
                Ui.rule(g, LX0, LX1, 172);
                Ui.wrap(g, font, t("Príčinu hra zapisuje sama. Keby si dom zapálil ty, poisťovňa nezaplatí nič."), LX0, 178, PW, Ui.INK_SOFT, 3);
                lab(g, "Poisťovňa uhradí", RX0, 23);
                int w = Ui.big(g, font, "2 106 €", RX0, 33, PW, Ui.GREEN);
                Ui.text(g, font, "z 2 340 €", RX0 + w + 7, 39, 80, Ui.INK_SOFT);
                kv(g, "Moja spoluúčasť 10 %", "234 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Dom a sklad", "oprava blokov", RX0, RX1, 70, Ui.STAMP);
                kv(g, "Tovar", "na účet", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                lab(g, "Oprava", RX0, 102);
                String[] st = {"Obhliadka likvidátora", "Lešenie a materiál", "Stavbári opravujú", "Hotovo, páska dole"};
                g.fill(RX0 + 6, 118, RX0 + 8, 178, Ui.RULE);
                for (int i = 0; i < 4; i++) {
                    int y = 114 + i * 18;
                    g.fill(RX0 + 1, y, RX0 + 13, y + 12, Ui.INK_SOFT);
                    g.fill(RX0 + 2, y + 1, RX0 + 12, y + 11, i == 0 ? Ui.GREEN : Ui.PAPER_HI);
                    Ui.text(g, font, st[i], RX0 + 20, y + 1, 110, i == 0 ? Ui.GREEN : Ui.INK);
                    Ui.textRight(g, font, i == 0 ? "hotové" : i == 3 ? "43. deň" : "42. deň", RX1, y + 1, Ui.INK_SOFT);
                }
            }
            case 9 -> {
                lab(g, "Čo o mne banky uvidia", LX0, Ui.TOP);
                two(g, 64, "Mestská banka", "úver 20 000 €, zostáva 11 400 €", "načas", "", Ui.GREEN, Ui.INK, false);
                two(g, 90, "Kupecká banka", "úver 5 000 €, splátka 260 €", "mešká 2 dni", "", Ui.RED, Ui.INK, true);
                two(g, 116, "Kupecká banka", "úver 3 000 €", "splatený", "", Ui.INK_SOFT, Ui.INK, false);
                Ui.rule(g, LX0, LX1, 145);
                lab(g, "Kto si ma pozrel", LX0, 150);
                kv(g, "Mestská banka", "38. deň", LX0, LX1, 162, Ui.INK);
                kv(g, "Kupecká banka", "24. deň", LX0, LX1, 174, Ui.INK);
                Ui.text(g, font, "Vlastný záznam je zadarmo.", LX0, 194, PW, Ui.INK_SOFT);
                lab(g, "Moja známka", RX0, 23);
                Ui.title(g, font, t("Šimon"), RX0, 33, PW, Ui.INK);
                grades(g, 1);
                kv(g, "Dlh spolu", "13 000 €", RX0, RX1, 88, Ui.INK);
                kv(g, "Najdlhšie meškanie", "2 dni", RX0, RX1, 100, Ui.RED);
                kv(g, "Tretie upomienky", "0", RX0, RX1, 112, Ui.INK);
                Ui.rule(g, RX0, RX1, 126);
                lab(g, "Čo známka robí", RX0, 131);
                kv(g, "A, B", "úver hneď a lacnejšie", RX0, RX1, 143, Ui.GREEN);
                kv(g, "C, D", "drahší úver alebo zástava", RX0, RX1, 155, Ui.BRASS_DARK);
                kv(g, "E", "banka odmietne", RX0, RX1, 167, Ui.RED);
            }
            case 10 -> {
                lab(g, "Moje vozy", LX0, Ui.TOP);
                two(g, 64, "Železo 60 ks", "do Prístavného", "zajtra", "1 020 €", Ui.INK, Ui.GREEN, true);
                two(g, 90, "Pšenica 400 ks", "do Horného mesta", "o 3 dni", "2 000 €", Ui.INK, Ui.GREEN, false);
                two(g, 116, "Vlna 80 ks", "z Prístavného domov", "o 2 dni", "nákup", Ui.INK, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 145);
                lab(g, "Vybraný voz", LX0, 150);
                kv(g, "Peniaze drží", "Mestská banka", LX0, LX1, 162, Ui.INK);
                kv(g, "Náklad", "poistený", LX0, LX1, 174, Ui.GREEN);
                Ui.wrap(g, font, t("Po doručení ti banka pošle 1 020 € na účet firmy."), LX0, 190, PW, Ui.INK_SOFT, 2);
                map(g, RX0, 23, RX1, 192);
            }
        }
    }
}

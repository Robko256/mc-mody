package sk.realms.economy.client.review;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.ExchangeMenu;

/** Návrhy obrazoviek zvyšku Economy (docs/economy/32) s ukážkovými číslami; len na snímky, nič nerobia. */
public final class RestConceptScreen extends FramedScreen<ExchangeMenu> {
    private static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, PW = Ui.PAGE_W;
    static final String[] NAMES = {"issue", "read", "magnates", "takeover", "pe", "hedge", "infra", "mymarket", "forward", "deal", "customers", "influence", "emperor", "payout", "shop", "bonds", "lender", "numbers", "future"};
    private static final String[] TITLE = {"Vydavateľstvo Kuriér", "Kuriér, číslo 21", "Mestské noviny", "Burza", "Zvolen Invest", "Zvolen Invest", "Zvolen Invest", "Tržnica Pod lipou", "Trhovisko", "Zmluvný stôl", "Pekáreň Zlatá kôrka", "Šachový stôl", "Cisárska pečať", "Burza", "Pekáreň Zlatá kôrka", "Burza", "Rýchla pôžička", "Cisárska pečať", "Cisárska pečať"};
    private static final Skin[] SKIN = {Skin.PRESS, Skin.PRESS, Skin.PRESS, Skin.EXCHANGE, Skin.EXCHANGE, Skin.EXCHANGE, Skin.EXCHANGE, Skin.MARKET, Skin.MARKET, Skin.BOOK, Skin.SHOP, Skin.INFLUENCE, Skin.INFLUENCE, Skin.EXCHANGE, Skin.SHOP, Skin.EXCHANGE, Skin.BANK, Skin.INFLUENCE, Skin.INFLUENCE};
    private static final String[][] TABS = {
            {"Vydanie", "Inzeráty", "Predaj", "Redakcia"},
            {"Titulka", "Trh", "Burza", "Mesto", "Rebríček"},
            {"Titulka", "Trh", "Burza", "Mesto", "Rebríček"},
            {"Akcie", "Fondy", "Portfólio", "Moja firma", "Moje fondy"},
            {"Firmy fondu", "Preveriť", "Investori"},
            {"Príležitosti", "Fond", "Investori"},
            {"Projekty", "Stavba", "Mýto"},
            {"Prehľad", "Stánky", "Pravidlá"},
            {"Obchod", "Objednávky", "Vopred"},
            {"Výmena", "Podiel", "Pôžička"},
            {"Pult", "Zákazníci", "Sklad"},
            {"Postavenie", "Súperi", "História"},
            {"Čísla", "Vývoj", "Udalosti", "Informácie", "Denník"},
            {"Akcie", "Fondy", "Portfólio", "Moja firma", "Moje fondy"},
            {"Pult", "Zákazníci", "Sklad"},
            {"Akcie", "Fondy", "Portfólio", "Moja firma", "Moje fondy"},
            {"Žiadosti", "Dlžníci", "Exekúcie"},
            {"Čísla", "Vývoj", "Udalosti", "Informácie", "Denník"},
            {"Čísla", "Vývoj", "Udalosti", "Informácie", "Denník"}};
    private static final int[] TAB = {0, 0, 4, 3, 0, 0, 0, 0, 2, 0, 1, 0, 2, 1, 0, 3, 0, 0, 1};
    private final int page;
    private boolean opened;

    public RestConceptScreen(Inventory inv, int page) {
        super(ExchangeMenu.remote(0, inv), inv, Component.literal(TITLE[page]), false);
        this.page = page;
    }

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
    protected List<Component> tabs() { return Arrays.stream(TABS[page]).map(s -> (Component) t(s)).toList(); }

    @Override
    protected Skin skin() { return SKIN[page]; }

    @Override
    protected List<Chip> chips() { return List.of(new Chip(t("84 250 €"), Ui.HEADER_TEXT)); }

    private void main(int w, String s) { primary(w, t(s), () -> { }); }

    private void small(int x, int y, int w, String s, boolean on) { button(x, y, w, 16, t(s), on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> { }); }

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

    private void two(GuiGraphicsExtractor g, int x, int y, String a, String b, String ra, String rb, int ca, int cb, boolean on) {
        if (on) g.fill(x - 2, y - 1, x + PW + 2, y + 23, Ui.ROW_SELECTED);
        Ui.bold(g, font, t(a), x, y, PW - Ui.width(font, ra, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, ra, x + PW, y, ca);
        Ui.text(g, font, b, x, y + 11, PW - Ui.width(font, rb) - 5, Ui.INK_SOFT);
        Ui.textRight(g, font, rb, x + PW, y + 11, cb);
    }

    private void big(GuiGraphicsExtractor g, String value, String note, int y, int color) {
        int w = Ui.big(g, font, value, RX0, y, PW, color);
        Ui.text(g, font, note, RX0 + w + 7, y + 6, PW - w - 7, Ui.INK_SOFT);
    }

    private void arb(GuiGraphicsExtractor g, int y, String good, String route, int buy, int sell, String age, boolean on) {
        if (on) g.fill(LX0 - 2, y - 1, LX1 + 2, y + 22, Ui.ROW_SELECTED);
        Ui.bold(g, font, t(good), LX0, y, 60, Ui.INK);
        Ui.text(g, font, route, LX0, y + 10, PW, Ui.INK_SOFT);
        Ui.boldRight(g, font, buy + " €", LX0 + 92, y, Ui.INK);
        Ui.boldRight(g, font, sell + " €", LX0 + 130, y, Ui.INK);
        Ui.textRight(g, font, age, LX1, y, Ui.INK_SOFT);
    }

    /** Porovnanie s konkurenciou: výplň som ja, čiarka je priemer ostatných. */
    private void versus(GuiGraphicsExtractor g, int y, String what, double me, double others) {
        Ui.text(g, font, what, LX0, y, 74, Ui.INK);
        Ui.bar(g, LX0 + 76, y + 1, 100, 8, me, me >= others ? Ui.GREEN : Ui.STAMP);
        int x = LX0 + 76 + (int) (others * 100);
        g.fill(x, y - 1, x + 2, y + 11, Ui.INK);
    }

    /** Podiely vlastníkov: ja, magnát, domácnosti, fondy. */
    private void owners(GuiGraphicsExtractor g, int x, int y) {
        int[] share = {44, 31, 15, 10}, color = {Ui.GREEN, Ui.RED, Ui.BRASS, 0xFF46587A};
        g.fill(x, y, x + PW, y + 14, Ui.INK);
        for (int i = 0, at = x + 1; i < 4; i++) {
            int w = share[i] * (PW - 2) / 100;
            g.fill(at, y + 1, i == 3 ? x + PW - 1 : at + w - 1, y + 13, color[i]);
            at += w;
        }
    }

    /** Rytina na titulke: slnko nad vyschnutým poľom. */
    private void picture(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, Ui.INK);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFFDDD2B6);
        for (int y = y0 + 3; y < y1 - 22; y += 3) g.fill(x0 + 1, y, x1 - 1, y + 1, 0xFFCFC2A2);
        int cx = x1 - 40, cy = y0 + 17;
        for (int i = -10; i <= 10; i++) {
            int h = (int) Math.sqrt(100 - i * i);
            g.fill(cx - h, cy + i, cx + h, cy + i + 1, 0xFF6A4A2C);
            if (Math.abs(i) < 9) g.fill(cx - h + 2, cy + i, cx + h - 2, cy + i + 1, 0xFFEFD48A);
        }
        for (int a = 0; a < 12; a++) for (int r = 13; r < 18; r++) {
            int px = cx + (int) Math.round(r * Math.cos(a * Math.PI / 6)), py = cy + (int) Math.round(r * Math.sin(a * Math.PI / 6));
            if (py > y0 + 1) g.fill(px, py, px + 1, py + 1, 0xFF6A4A2C);
        }
        g.fill(x0 + 1, y1 - 20, x1 - 1, y1 - 1, 0xFFB79A6A);
        for (int i = 0; i < 9; i++) g.fill(x0 + 6 + i * 19, y1 - 20 + i % 3, x0 + 7 + i * 19, y1 - 3, 0xFF6A4A2C);
        for (int i = 0; i < 21; i++) {
            int px = x0 + 6 + i * 8, h = 8 + i * 5 % 7, base = y1 - 6 - i % 3 * 3;
            g.fill(px, base - h, px + 1, base, 0xFF4A3218);
            g.fill(px + 1, base - h, px + 4, base - h + 2, 0xFF4A3218);
            g.fill(px + 3, base - h + 2, px + 4, base - h + 5, 0xFF4A3218);
        }
        int mx = x0 + 30, my = y1 - 21;
        g.fill(mx - 7, my - 16, mx + 7, my + 1, 0xFF6A4A2C);
        g.fill(mx - 5, my - 14, mx + 5, my, 0xFFEDE4CC);
        for (int i = 0; i < 7; i++) g.fill(mx - 8 + i, my - 17 - i, mx + 8 - i, my - 16 - i, 0xFF4A3218);
        for (int i = -11; i <= 11; i++) {
            g.fill(mx + i, my - 11 + i, mx + i + 2, my - 9 + i, 0xFF2A1D10);
            g.fill(mx + i, my - 11 - i, mx + i + 2, my - 9 - i, 0xFF2A1D10);
        }
    }

    private void advert(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, 0xFF22365C);
        g.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, Ui.BRASS);
        g.fill(x0 + 3, y0 + 3, x1 - 3, y1 - 3, 0xFF22365C);
        Ui.label(g, font, t("Inzerát"), x0 + 9, y0 + 7, 80, Ui.BRASS_LIGHT);
        Ui.title(g, font, t("Banka Trojlístok"), x0 + 9, y0 + 16, PW - 18, 0xFFF4E6C6);
        Ui.text(g, font, "Úver schválený do rána.", x0 + 9, y0 + 30, PW - 18, 0xFFD8CBAA);
    }

    @Override
    protected void initTab(int tab) {
        switch (page) {
            case 0 -> { // issue
                main(176, "Poslať do tlače");
            }
            case 1 -> { // read
                main(176, "Predplatiť za 10 € na 7 dní");
            }
            case 2 -> { // magnates
                main(176, "Poslať mu ponuku");
            }
            case 3 -> { // takeover
                main(176, "Kúpiť 61 akcií za 5 124 €");
            }
            case 4 -> { // pe
                main(176, "Vymeniť vedenie, 1 500 €");
            }
            case 5 -> { // hedge
                small(RX0 + 0, 150, 56, "10 %", false);
                small(RX0 + 60, 150, 56, "25 %", true);
                small(RX0 + 120, 150, 56, "50 %", false);
                main(176, "Nakúpiť a poslať");
            }
            case 6 -> { // infra
                small(RX0 + 0, 137, 56, "20 €", false);
                small(RX0 + 60, 137, 56, "40 €", true);
                small(RX0 + 120, 137, 56, "60 €", false);
                main(176, "Vložiť 5 000 €");
            }
            case 7 -> { // mymarket
                small(RX0 + 0, 137, 41, "0 %", false);
                small(RX0 + 45, 137, 41, "1 %", false);
                small(RX0 + 90, 137, 41, "2 %", true);
                small(RX0 + 135, 137, 41, "3 %", false);
                main(176, "Uložiť poplatok 2 %");
            }
            case 8 -> { // forward
                main(176, "Podpísať, záloha 250 €");
            }
            case 9 -> { // deal
                main(176, "Zapečatiť");
            }
            case 10 -> { // customers
                main(176, "Vylepšiť predajňu");
            }
            case 11 -> { // influence
                main(176, "Porovnať so súpermi");
            }
            case 12 -> { // emperor
                small(LX0 + 0, 65, 86, "Neúroda", false);
                small(LX0 + 90, 65, 86, "Požiar", false);
                small(LX0 + 0, 84, 86, "Panika", true);
                small(LX0 + 90, 84, 86, "Rozmach", false);
                small(LX0 + 0, 103, 86, "Sviatok", false);
                small(LX0 + 90, 103, 86, "Nová žila", false);
                small(LX0 + 0, 141, 56, "Slabá", false);
                small(LX0 + 60, 141, 56, "Stredná", true);
                small(LX0 + 120, 141, 56, "Silná", false);
                main(176, "Spustiť paniku");
            }
            case 13 -> { // payout
                small(RX0 + 0, 69, 86, "Vyplácať", true);
                small(RX0 + 90, 69, 86, "Nechať rásť", false);
                main(176, "Kúpiť za 1 000 €");
            }
            case 14 -> { // shop
                main(176, "Uložiť cenu 8 €");
            }
            case 15 -> { // bonds
                small(LX0 + 0, 105, 56, "4 %", false);
                small(LX0 + 60, 105, 56, "6 %", true);
                small(LX0 + 120, 105, 56, "8 %", false);
                small(LX0 + 0, 142, 56, "28 dní", false);
                small(LX0 + 60, 142, 56, "56 dní", true);
                small(LX0 + 120, 142, 56, "112 dní", false);
                main(176, "Vydať dlhopisy");
            }
            case 16 -> { // lender
                main(176, "Požičať 800 €");
            }
            case 17 -> { // numbers
                small(LX0 + 0, 53, 56, "Trh", true);
                small(LX0 + 60, 53, 56, "Banky", false);
                small(LX0 + 120, 53, 56, "Firmy", false);
                small(LX0 + 0, 72, 56, "Burza", false);
                small(LX0 + 60, 72, 56, "Ľudia", false);
                small(LX0 + 120, 72, 56, "Mesto", false);
                main(176, "Nastaviť 18 €");
            }
            case 18 -> { // future
                small(LX0 + 0, 140, 41, "3", false);
                small(LX0 + 45, 140, 41, "7", false);
                small(LX0 + 90, 140, 41, "14", true);
                small(LX0 + 135, 140, 41, "28", false);
                small(LX0 + 0, 176, 56, "Rovno", false);
                small(LX0 + 60, 176, 56, "Kolísať", true);
                small(LX0 + 120, 176, 56, "Skokom", false);
                main(176, "Naplánovať");
            }
            default -> { }
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        switch (page) {
            case 0 -> { // issue
                lab(g, "Čo dám na titulku", LX0, Ui.TOP);
                two(g, LX0, 64, "Neúroda, chlieb drahší", "trhovisko, čítajú všetci", "silná", "", Ui.GREEN, Ui.INK_SOFT, true);
                two(g, LX0, 90, "Kupecká banka má dlhy", "ľudia začnú vyberať vklady", "silná", "", Ui.GREEN, Ui.INK_SOFT, false);
                two(g, LX0, 116, "Nová dielňa v meste", "firmy, zaujme málokoho", "slabá", "", Ui.INK_SOFT, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 144);
                lab(g, "Môj komentár", LX0, 149);
                check(g, LX0, 161, "Bez komentára", false);
                check(g, LX0, 173, "Pochváliť moju banku", true);
                check(g, LX0, 185, "Skritizovať konkurenciu", false);
                Ui.wrap(g, font, t("Komentár je v novinách vždy označený."), LX0, 203, PW, Ui.INK_SOFT, 2);
                lab(g, "Kuriér číslo 21 vyjde zajtra", RX0, 23);
                big(g, "+640 €", "za vydanie", 33, Ui.GREEN);
                kv(g, "Predaj 310 × 4 €", "1 240 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Predplatné 90 × 3 €", "270 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Inzeráty 3 × 150 €", "450 €", RX0, RX1, 82, Ui.INK);
                kv(g, "Papier a atrament", "−520 €", RX0, RX1, 94, Ui.RED);
                kv(g, "Mzdy redakcie", "−800 €", RX0, RX1, 106, Ui.RED);
                Ui.rule(g, RX0, RX1, 121);
                kv(g, "Číta ho v meste", "61 %", RX0, RX1, 126, Ui.INK);
                Ui.bar(g, RX0, 139, PW, 9, 0.61, Ui.GREEN);
                kv(g, "Dôvera čitateľov", "72 %", RX0, RX1, 153, Ui.INK);
                Ui.wrap(g, font, t("Mestské stoja 2 €. Kuriér je všade a ľudia mu veria."), RX0, 168, PW, Ui.INK_SOFT, 3);
            }
            case 1 -> { // read
                picture(g, LX0, 53, LX1, 108);
                Ui.title(g, font, t("Sucho zničilo polia"), LX0, 112, PW, Ui.INK);
                Ui.wrap(g, font, t("Mestu chýba pšenica. Chlieb za dva dni zdražel zo 6 na 8 €. Mlyny Zlatý klas hlásia prázdne sklady, kupci čakajú vozy z Horného mesta."), LX0, 130, PW, Ui.INK, 6);
                Ui.wrap(g, font, t("Prečo: zásoba klesla pod tri dni spotreby."), LX0, 200, PW, Ui.INK_SOFT, 2);
                lab(g, "Ďalšie správy", RX0, 23);
                two(g, RX0, 34, "Tehelňa v zisku", "piaty týždeň po sebe", "+3 %", "", Ui.GREEN, Ui.INK_SOFT, false);
                two(g, RX0, 60, "Barón Kráľ nakupuje", "má 31 % akcií Tehelne", "burza", "", Ui.INK_SOFT, Ui.INK_SOFT, false);
                Ui.rule(g, RX0, RX1, 87);
                advert(g, RX0, 93, RX1, 137);
                lab(g, "Komentár vydavateľa", RX0, 144);
                Ui.wrap(g, font, t("Banka Trojlístok drží rezervy, aké iní len sľubujú. Kto sa bojí o úspory, vie, kam ísť."), RX0, 156, PW, Ui.STAMP, 4);
            }
            case 2 -> { // magnates
                two(g, LX0, 53, "1. Barón Kráľ", "agresívny", "640 000 €", "rastie", Ui.INK, Ui.GREEN, true);
                two(g, LX0, 79, "2. Eleonóra Zlatá", "finančníčka", "480 000 €", "rastie", Ui.INK, Ui.GREEN, false);
                two(g, LX0, 105, "3. Ty", "tvoj majetok", "312 000 €", "rastie", Ui.STAMP, Ui.GREEN, false);
                two(g, LX0, 131, "4. Ondrej Dunaj", "obchodník", "205 000 €", "klesá", Ui.INK, Ui.RED, false);
                Ui.rule(g, LX0, LX1, 160);
                Ui.wrap(g, font, t("Rebríček je strana v mestských novinách. Dobré miesto pridáva dôveru tvojim firmám."), LX0, 166, PW, Ui.INK_SOFT, 4);
                lab(g, "Agresívny magnát", RX0, 23);
                Ui.title(g, font, t("Barón Kráľ"), RX0, 33, PW, Ui.INK);
                kv(g, "Železné vrchy", "61 %", RX0, RX1, 54, Ui.INK);
                kv(g, "Kováčsky cech", "100 %", RX0, RX1, 66, Ui.INK);
                kv(g, "Kupecká banka", "34 %", RX0, RX1, 78, Ui.INK);
                kv(g, "Dlhy", "260 000 €", RX0, RX1, 90, Ui.RED);
                Ui.rule(g, RX0, RX1, 105);
                lab(g, "Dnes ráno", RX0, 110);
                Ui.wrap(g, font, t("Zlacnil nástroje pod cenu, aby zničil malé dielne."), RX0, 122, PW, Ui.INK, 2);
                lab(g, "Čo sa o ňom vie", RX0, 150);
                Ui.wrap(g, font, t("Kupecká banka mu dvakrát posunula splátku. Akcie Železných vrchov dal do zálohy."), RX0, 162, PW, Ui.INK_SOFT, 4);
            }
            case 3 -> { // takeover
                lab(g, "Kto vlastní Tehelňu Hlinisko", LX0, Ui.TOP);
                owners(g, LX0, 65);
                kv(g, "Ty", "44 %", LX0, LX1, 84, Ui.GREEN);
                kv(g, "Barón Kráľ", "31 %", LX0, LX1, 96, Ui.RED);
                kv(g, "Domácnosti", "15 %", LX0, LX1, 108, Ui.INK);
                kv(g, "Fondy", "10 %", LX0, LX1, 120, Ui.INK);
                Ui.rule(g, LX0, LX1, 135);
                lab(g, "Čo môžem urobiť", LX0, 140);
                check(g, LX0, 152, "Dokúpiť na 50,1 %", true);
                check(g, LX0, 164, "Požiadať spojenca o pomoc", false);
                check(g, LX0, 176, "Zvýšiť dividendu", false);
                check(g, LX0, 188, "Prijať ponuku a predať", false);
                lab(g, "Barón Kráľ chce tvoju firmu", RX0, 23);
                big(g, "84 €", "za akciu, na burze je 71 €", 33, Ui.INK);
                kv(g, "Za mojich 440 akcií", "36 960 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Ponuka končí", "o 5 dní", RX0, RX1, 70, Ui.RED);
                kv(g, "Na väčšinu mu chýba", "20 %", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                lab(g, "Prečo ponuka prišla", RX0, 102);
                Ui.wrap(g, font, t("Kto prekročí 30 % akcií, musí ponúknuť rovnakú cenu všetkým. Domácnosti sa rozhodnú podľa ceny a podľa toho, či ti veria."), RX0, 114, PW, Ui.INK_SOFT, 5);
                Ui.wrap(g, font, t("Firmu mimo burzy ti nikto prevziať nemôže."), RX0, 174, PW, Ui.STAMP, 2);
            }
            case 4 -> { // pe
                lab(g, "Private equity Obnova I", LX0, Ui.TOP);
                kv(g, "Fond končí o 25 dní", "55 %", LX0, LX1, 65, Ui.INK);
                Ui.bar(g, LX0, 78, PW, 9, 0.55, Ui.BRASS);
                two(g, LX0, 95, "Tkáčovňa Modrá niť", "kúpená za 22 000 €", "rozhodni", "výkaz dnes", Ui.STAMP, Ui.INK_SOFT, true);
                two(g, LX0, 121, "Prístavné sklady", "kúpené za 40 000 €", "čaká", "výkaz o 4 dni", Ui.INK_SOFT, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 149);
                kv(g, "Voľné peniaze fondu", "18 000 €", LX0, LX1, 155, Ui.INK);
                Ui.wrap(g, font, t("Koľko firma stojí dnes, nevie nikto. Dozvieš sa to, až keď ju niekto kúpi."), LX0, 173, PW, Ui.INK_SOFT, 3);
                lab(g, "Tkáčovňa Modrá niť", RX0, 23);
                Ui.title(g, font, t("Čo o nej viem"), RX0, 33, PW, Ui.INK);
                kv(g, "Tržby za 4 výkazy", "−33 %", RX0, RX1, 54, Ui.INK);
                kv(g, "Látka v sklade", "na 40 dní", RX0, RX1, 66, Ui.INK);
                kv(g, "Odišlo tkáčov", "40 %", RX0, RX1, 78, Ui.INK);
                Ui.wrap(g, font, t("Tkáčka Eva: „Majster kupuje farby, ktoré ľudia nechcú.“"), RX0, 91, PW, Ui.STAMP, 2);
                Ui.rule(g, RX0, RX1, 117);
                lab(g, "Čo s ňou urobím", RX0, 121);
                check(g, RX0, 132, "Zlacniť látky", false);
                check(g, RX0, 144, "Vymeniť vedenie", true);
                check(g, RX0, 156, "Zatvoriť pobočku v Prístavnom", false);
                check(g, RX0, 168, "Kúpiť nové krosná", false);
                Ui.wrap(g, font, t("Výsledok ukáže až ďalší výkaz."), RX0, 182, PW, Ui.INK_SOFT, 1);
            }
            case 5 -> { // hedge
                Ui.labelRight(g, font, "nákup", LX0 + 92, Ui.TOP, Ui.INK_SOFT); Ui.labelRight(g, font, "predaj", LX0 + 130, Ui.TOP, Ui.INK_SOFT); Ui.labelRight(g, font, "správa", LX1, Ui.TOP, Ui.INK_SOFT);
                lab(g, "Tovar", LX0, Ui.TOP);
                arb(g, 66, "Železo", "Horné, Prístavné", 8, 17, "2 dni", true);
                arb(g, 89, "Koža", "Horné, Prístavné", 7, 13, "dnes", false);
                arb(g, 112, "Vlna", "Prístavné, Horné", 4, 9, "6 dní", false);
                arb(g, 135, "Drevo", "Horné, Prístavné", 3, 7, "1 deň", false);
                arb(g, 158, "Sklo", "Prístavné, Horné", 2, 5, "3 dni", false);
                Ui.wrap(g, font, t("Správa hovorí, aká stará je cena. Staršej menej ver."), LX0, 188, PW, Ui.INK_SOFT, 2);
                lab(g, "Železo 400 ks", RX0, 23);
                big(g, "3 200 €", "stojí nákup", 33, Ui.INK);
                kv(g, "Pred 2 dňami tam platili", "17 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Kúpia za 7 dní", "asi 250 ks", RX0, RX1, 70, Ui.INK);
                kv(g, "Cesta vozom", "3 dni", RX0, RX1, 82, Ui.INK);
                kv(g, "Dopravca a banka", "5 % z predaja", RX0, RX1, 94, Ui.INK);
                Ui.rule(g, RX0, RX1, 109);
                Ui.wrap(g, font, t("Či sa to oplatí, si musíš spočítať."), RX0, 114, PW, Ui.STAMP, 1);
                lab(g, "Najviac z fondu na jeden obchod", RX0, 138);
            }
            case 6 -> { // infra
                lab(g, "Infraštruktúrny fond", LX0, Ui.TOP);
                two(g, LX0, 65, "Most cez rieku", "vybraté 27 200 €", "68 %", "", Ui.STAMP, Ui.INK_SOFT, true);
                Ui.bar(g, LX0, 92, PW, 9, 0.68, Ui.BRASS);
                two(g, LX0, 108, "Cesta do Horného mesta", "hotová, vypláca investorov", "+1,8 %", "za 7 dní", Ui.GREEN, Ui.INK_SOFT, false);
                two(g, LX0, 134, "Prístavné mólo", "lode až s modom Maritime", "čaká", "", Ui.INK_SOFT, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 162);
                Ui.wrap(g, font, t("Mesto vloží pozemok, fond peniaze. Mýto ide investorom, kým sa stavba nesplatí."), LX0, 168, PW, Ui.INK_SOFT, 4);
                lab(g, "Most cez rieku", RX0, 23);
                big(g, "40 000 €", "stojí most", 33, Ui.INK);
                kv(g, "Cesta do Prístavného", "z 3 na 2 dni", RX0, RX1, 58, Ui.GREEN);
                kv(g, "Vozov za 7 dní dnes", "55", RX0, RX1, 70, Ui.INK);
                kv(g, "Údržba za 7 dní", "300 €", RX0, RX1, 82, Ui.INK);
                kv(g, "Druhá cesta okolo", "zadarmo", RX0, RX1, 94, Ui.INK);
                Ui.rule(g, RX0, RX1, 109);
                lab(g, "Mýto za voz", RX0, 124);
                Ui.wrap(g, font, t("Kedy sa most vráti, si spočítaj. Pri drahom mýte časť kupcov pôjde okolo."), RX0, 160, PW, Ui.INK_SOFT, 3);
            }
            case 7 -> { // mymarket
                lab(g, "Kto u mňa predáva", LX0, Ui.TOP);
                two(g, LX0, 64, "Pekárka Anna", "chlieb, koláče", "1 240 €", "za 7 dní", Ui.INK, Ui.INK_SOFT, true);
                two(g, LX0, 90, "Kupec Matej", "železo, uhlie", "2 060 €", "za 7 dní", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 116, "Tkáč Juraj", "vlna, koža", "780 €", "za 7 dní", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 142, "Voľný stánok", "nájom 60 € za 7 dní", "prenajať", "", Ui.STAMP, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 170);
                check(g, LX0, 177, "Predávať môže každý", true);
                check(g, LX0, 189, "Len tí, ktorých pozvem", false);
                lab(g, "Zarobil som za 7 dní", RX0, 23);
                big(g, "+272 €", "zisk", 33, Ui.GREEN);
                kv(g, "Poplatok 2 % z 4 080 €", "82 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Nájom 3 stánkov", "180 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Skladné", "100 €", RX0, RX1, 82, Ui.INK);
                kv(g, "Stráž", "−90 €", RX0, RX1, 94, Ui.RED);
                Ui.rule(g, RX0, RX1, 109);
                lab(g, "Môj poplatok z predaja", RX0, 124);
                Ui.wrap(g, font, t("Mestské trhovisko berie 1 %. Ty pýtaš viac, ale máš väčší sklad."), RX0, 160, PW, Ui.INK_SOFT, 3);
            }
            case 8 -> { // forward
                lab(g, "Kto kupuje dopredu", LX0, Ui.TOP);
                two(g, LX0, 64, "Mesto", "drevo, 500 ks", "5 € za kus", "o 7 dní", Ui.INK, Ui.INK_SOFT, true);
                two(g, LX0, 90, "Pekáreň U Dunaja", "pšenica, 300 ks", "3 € za kus", "o 5 dní", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 116, "Kamenársky dom", "tehly, 200 ks", "9 € za kus", "o 10 dní", Ui.INK, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 144);
                Ui.wrap(g, font, t("Aj ty môžeš vypísať dopyt: napíš tovar, množstvo, cenu a deň dodania."), LX0, 150, PW, Ui.INK_SOFT, 3);
                lab(g, "Mesto kúpi drevo", RX0, 23);
                big(g, "2 500 €", "o 7 dní", 33, Ui.INK);
                kv(g, "Dnešná cena dreva", "4 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Dohodnutá cena", "5 €", RX0, RX1, 70, Ui.GREEN);
                kv(g, "Záloha každej strany", "250 €", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                kv(g, "Mám v sklade", "36 %", RX0, RX1, 103, Ui.INK);
                Ui.bar(g, RX0, 116, PW, 9, 0.36, Ui.STAMP);
                Ui.wrap(g, font, t("Keď nedodáš, záloha prepadne kupcovi. Keď kupec nezaplatí, ostane tebe. Cena sa už nezmení, ani keby drevo zdraželo."), RX0, 133, PW, Ui.INK_SOFT, 5);
            }
            case 9 -> { // deal
                lab(g, "Dávam ja", LX0, Ui.TOP);
                two(g, LX0, 65, "20 % Tehelne Hlinisko", "podiel vo firme", "200 akcií", "", Ui.INK, Ui.INK_SOFT, true);
                two(g, LX0, 92, "Pšenica", "zo skladu trhoviska", "128 ks", "", Ui.INK, Ui.INK_SOFT, false);
                Ui.rule(g, LX0, LX1, 122);
                Ui.wrap(g, font, t("+ Pridať tovar, peniaze alebo podiel"), LX0, 128, PW, Ui.STAMP, 1);
                Ui.rule(g, LX0, LX1, 146);
                kv(g, "Moja pečať", "ešte nie", LX0, LX1, 153, Ui.RED);
                lab(g, "Dáva Kamarát", RX0, 23);
                two(g, RX0, 35, "12 000 €", "z účtu v Mestskej banke", "peniaze", "", Ui.INK_SOFT, Ui.INK_SOFT, false);
                two(g, RX0, 62, "Železo", "z jeho inventára", "64 ks", "", Ui.INK, Ui.INK_SOFT, false);
                Ui.rule(g, RX0, RX1, 92);
                kv(g, "Jeho pečať", "zapečatené", RX0, RX1, 99, Ui.GREEN);
                Ui.rule(g, RX0, RX1, 114);
                Ui.wrap(g, font, t("Výmena prebehne naraz, až keď zapečatíte obaja. Keď niekto zmení ponuku, obe pečate sa zrušia."), RX0, 120, PW, Ui.INK_SOFT, 5);
                Ui.wrap(g, font, t("Celú firmu predáš tak, že dáš na stôl 100 % podiel."), RX0, 172, PW, Ui.INK_SOFT, 2);
            }
            case 10 -> { // customers
                lab(g, "Prečo chodia ku mne", LX0, Ui.TOP);
                versus(g, 67, "Kvalita", 0.86, 0.5);
                versus(g, 83, "Dobré meno", 0.78, 0.55);
                versus(g, 99, "Vždy na sklade", 0.92, 0.7);
                versus(g, 115, "Blízko domova", 0.6, 0.45);
                versus(g, 131, "Reklama", 0.45, 0.35);
                versus(g, 147, "Nízka cena", 0.3, 0.6);
                Ui.rule(g, LX0, LX1, 164);
                Ui.wrap(g, font, t("Čiarka je priemer ostatných pekární. Meno rastie pomaly a padá rýchlo. Horší chlieb za tú istú cenu ľudia spoznajú."), LX0, 170, PW, Ui.INK_SOFT, 4);
                lab(g, "Cena chleba", RX0, 23);
                big(g, "8 €", "inde ho majú za 6 €", 33, Ui.INK);
                lab(g, "Koľko z nich dnes kúpilo", RX0, 57);
                kv(g, "Bohatí", "91 %", RX0, RX1, 69, Ui.GREEN);
                kv(g, "Stredná trieda", "90 %", RX0, RX1, 81, Ui.GREEN);
                kv(g, "Chudobní", "46 %", RX0, RX1, 93, Ui.RED);
                Ui.rule(g, RX0, RX1, 108);
                lab(g, "Čo hovoria", RX0, 113);
                Ui.wrap(g, font, t("„Je drahší, ale čerstvý a nikdy nechýba.“"), RX0, 125, PW, Ui.INK, 2);
                Ui.wrap(g, font, t("„Pre päť ľudí si ho dovoliť nemôžem.“"), RX0, 151, PW, Ui.INK, 2);
                Ui.wrap(g, font, t("Lacnejší nie si. Si lepší."), RX0, 180, PW, Ui.STAMP, 1);
            }
            case 11 -> { // influence
                lab(g, "Čo v meste držím", LX0, Ui.TOP);
                two(g, LX0, 64, "Banka Trojlístok", "podiel na vkladoch", "22 %", "+3 %", Ui.INK, Ui.GREEN, true);
                two(g, LX0, 90, "Kuriér", "podiel na čitateľoch", "61 %", "+8 %", Ui.INK, Ui.GREEN, false);
                two(g, LX0, 116, "Tehelňa Hlinisko", "podiel na stavbách", "14 %", "−2 %", Ui.INK, Ui.RED, false);
                two(g, LX0, 142, "Pekáreň Zlatá kôrka", "podiel na jedle", "9 %", "+1 %", Ui.INK, Ui.GREEN, false);
                Ui.rule(g, LX0, LX1, 170);
                Ui.wrap(g, font, t("Zmena je za 28 dní. Každý podiel má na stole svoju figúrku."), LX0, 176, PW, Ui.INK_SOFT, 3);
                lab(g, "Moje miesto v meste", RX0, 23);
                big(g, "3.", "pred 28 dňami 6.", 33, Ui.INK);
                lab(g, "Môj majetok za 28 dní", RX0, 58);
                Ui.lineChart(g, List.of(214L, 219L, 226L, 224L, 238L, 247L, 243L, 256L, 268L, 281L, 277L, 290L, 304L, 312L), RX0, 70, RX1, 122, Ui.GREEN, false);
                Ui.rule(g, RX0, RX1, 129);
                lab(g, "Čo ma posunulo", RX0, 134);
                Ui.wrap(g, font, t("Kuriér prvý napísal o neúrode a pribudli mu čitatelia. Tehelňa stratila mestskú zákazku."), RX0, 146, PW, Ui.INK, 4);
            }
            case 12 -> { // emperor
                lab(g, "Udalosť", LX0, Ui.TOP);
                lab(g, "Sila", LX0, 129);
                Ui.rule(g, LX0, LX1, 165);
                check(g, LX0, 171, "Moje banky panika obíde", true);
                check(g, LX0, 184, "Napísať o tom v Kuriéri", true);
                Ui.wrap(g, font, t("Hráčom sa to javí ako náhoda."), LX0, 203, PW, Ui.INK_SOFT, 1);
                lab(g, "Denník zásahov", RX0, 23);
                Ui.title(g, font, t("Čo som zmenil"), RX0, 33, PW, Ui.INK);
                kv(g, "41. deň: sadzba CB", "3,0 %", RX0, RX1, 54, Ui.INK);
                kv(g, "38. deň: cena železa", "12 €", RX0, RX1, 66, Ui.INK);
                kv(g, "35. deň: sviatok", "silný", RX0, RX1, 78, Ui.INK);
                kv(g, "33. deň: dôvera banky", "90 %", RX0, RX1, 90, Ui.INK);
                Ui.rule(g, RX0, RX1, 105);
                Ui.wrap(g, font, t("Pečať má len operátor. Ostatní hráči ju nevyrobia, nekúpia ani nezískajú inak."), RX0, 111, PW, Ui.INK_SOFT, 4);
                Ui.wrap(g, font, t("Denník sa nedá zmazať. Uvidíš v ňom, prečo sa ekonomika pohla."), RX0, 160, PW, Ui.INK_SOFT, 3);
            }
            case 13 -> { // payout
                lab(g, "Moje fondy", LX0, Ui.TOP);
                two(g, LX0, 64, "Realitný fond", "vypláca výnos", "5 200 €", "+46 €", Ui.INK, Ui.GREEN, true);
                two(g, LX0, 90, "Akciový fond", "výnos ostáva vo fonde", "3 150 €", "+38 €", Ui.INK, Ui.GREEN, false);
                two(g, LX0, 116, "Peňažný fond", "výnos ostáva vo fonde", "2 000 €", "+9 €", Ui.INK, Ui.GREEN, false);
                Ui.rule(g, LX0, LX1, 144);
                Ui.wrap(g, font, t("Fond počíta výnos každý deň. Na účte ho máš do 3 herných hodín."), LX0, 150, PW, Ui.INK_SOFT, 4);
                lab(g, "Realitný fond", RX0, 23);
                big(g, "+46 €", "príde do 3 hodín", 33, Ui.GREEN);
                lab(g, "Čo s výnosom", RX0, 57);
                Ui.rule(g, RX0, RX1, 95);
                lab(g, "Ochrana pred manipuláciou", RX0, 100);
                kv(g, "Tvoj podiel na obchode", "8 %", RX0, RX1, 112, Ui.INK);
                Ui.bar(g, RX0, 125, PW, 9, 0.4, Ui.GREEN);
                kv(g, "Najviac sa započíta", "20 %", RX0, RX1, 138, Ui.INK);
                Ui.wrap(g, font, t("Čo je nad 20 %, sa do ceny fondu neráta. Opakovaný pokus centrálna banka zverejní."), RX0, 154, PW, Ui.INK_SOFT, 3);
            }
            case 14 -> { // shop
                lab(g, "Čo predávam", LX0, Ui.TOP);
                two(g, LX0, 64, "Chlieb", "výborný, na pulte 140 ks", "8 €", "inde 6 €", Ui.INK, Ui.INK_SOFT, true);
                two(g, LX0, 90, "Tekvicový koláč", "dobrý, na pulte 32 ks", "9 €", "inde 10 €", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 116, "Sušienky", "vypredané", "2 €", "doplniť", Ui.INK_SOFT, Ui.RED, false);
                Ui.rule(g, LX0, LX1, 144);
                lab(g, "Cena chleba (€)", LX0, 149);
                field(g, "8", LX0, 160, 92);
                Ui.wrap(g, font, t("Tovar dávaš do pultu ty, alebo ho firma kupuje na trhovisku."), LX0, 184, PW, Ui.INK_SOFT, 3);
                lab(g, "Zarobil som dnes", RX0, 23);
                big(g, "+138 €", "zisk", 33, Ui.GREEN);
                kv(g, "Predaj 96 × 8 €", "768 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Lepšia múka 96 × 5 €", "−480 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Mzda skúseného pekára", "−150 €", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                kv(g, "Prišlo zákazníkov", "120", RX0, RX1, 103, Ui.INK);
                kv(g, "Odišlo bez nákupu", "24", RX0, RX1, 115, Ui.RED);
                Ui.wrap(g, font, t("Odišli najmä chudobní. Ostatným stojí tvoj chlieb za vyššiu cenu."), RX0, 133, PW, Ui.INK, 4);
                kv(g, "Predavač stihne", "130 denne", RX0, RX1, 183, Ui.INK);
            }
            case 15 -> { // bonds
                lab(g, "Koľko si požičiam (€)", LX0, Ui.TOP);
                field(g, "20000", LX0, 65, 92);
                lab(g, "Úrok za 28 dní", LX0, 93);
                lab(g, "Kedy vrátim", LX0, 130);
                Ui.rule(g, LX0, LX1, 167);
                kv(g, "Známka Tehelne Hlinisko", "B", LX0, LX1, 173, Ui.GREEN);
                Ui.wrap(g, font, t("Lepšia známka od audítora znamená nižší úrok."), LX0, 188, PW, Ui.INK_SOFT, 2);
                lab(g, "Záujem investorov", RX0, 23);
                big(g, "18 400 €", "z 20 000 €", 33, Ui.INK);
                kv(g, "Domácnosti", "9 200 €", RX0, RX1, 58, Ui.INK);
                kv(g, "Fondy", "6 200 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Eleonóra Zlatá", "3 000 €", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                kv(g, "Úrok za 56 dní", "2 400 €", RX0, RX1, 103, Ui.RED);
                kv(g, "Banka by chcela za 28 dní", "8 %", RX0, RX1, 115, Ui.INK);
                Ui.wrap(g, font, t("Keď dlhopisy nesplatíš, investori si z majetku firmy berú prví a známka padne."), RX0, 133, PW, Ui.INK_SOFT, 4);
            }
            case 16 -> { // lender
                lab(g, "Koho banka odmietla", LX0, Ui.TOP);
                two(g, LX0, 64, "Rybár Jano", "zástava: čln", "800 €", "známka E", Ui.INK, Ui.RED, true);
                two(g, LX0, 90, "Tkáč Juraj", "zástava: zásoby vlny", "1 500 €", "známka D", Ui.INK, Ui.BRASS_DARK, false);
                two(g, LX0, 116, "Krčma U Vola", "bez zástavy", "600 €", "známka E", Ui.INK, Ui.RED, false);
                Ui.rule(g, LX0, LX1, 144);
                Ui.wrap(g, font, t("Nebankovka nesmie brať vklady. Požičiava len vlastné peniaze."), LX0, 150, PW, Ui.INK_SOFT, 3);
                lab(g, "Rybár Jano", RX0, 23);
                big(g, "+160 €", "za 14 dní", 33, Ui.GREEN);
                kv(g, "Úrok", "20 %", RX0, RX1, 58, Ui.INK);
                kv(g, "Zarobí za deň", "80 €", RX0, RX1, 70, Ui.INK);
                kv(g, "Dlhuje inde", "1 100 €", RX0, RX1, 82, Ui.INK);
                Ui.rule(g, RX0, RX1, 97);
                lab(g, "Keď nezaplatí", RX0, 102);
                Ui.wrap(g, font, t("Exekútor zapečatí zástavu, po 3 dňoch ju predá na trhovisku a nechá si 15 %. Exekútorom môže byť aj tvoja firma."), RX0, 114, PW, Ui.INK_SOFT, 5);
            }
            case 17 -> { // numbers
                Ui.rule(g, LX0, LX1, 95);
                two(g, LX0, 101, "Cena železa", "kus na trhovisku", "12 €", "", Ui.INK, Ui.INK_SOFT, true);
                two(g, LX0, 127, "Zásoba železa", "v sklade mesta", "340 ks", "", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 153, "Dopyt po železe", "oproti bežnému dňu", "104 %", "", Ui.INK, Ui.INK_SOFT, false);
                two(g, LX0, 179, "Poplatok trhoviska", "z každého predaja", "1 %", "", Ui.INK, Ui.INK_SOFT, false);
                lab(g, "Cena železa teraz", RX0, 23);
                big(g, "12 €", "určil ju trh", 33, Ui.INK);
                lab(g, "Nová hodnota (€)", RX0, 58);
                field(g, "18", RX0, 69, 92);
                kv(g, "Zmena", "+50 %", RX0, RX1, 94, Ui.STAMP);
                Ui.rule(g, RX0, RX1, 109);
                lab(g, "Čo potom", RX0, 114);
                check(g, RX0, 126, "Pustiť ju späť trhu", false);
                check(g, RX0, 138, "Držať 5 dní", true);
                check(g, RX0, 150, "Zamknúť natrvalo", false);
                Ui.wrap(g, font, t("Pôvodné číslo ostane v denníku, vrátiš ho jedným klikom."), RX0, 166, PW, Ui.INK_SOFT, 2);
            }
            case 18 -> { // future
                lab(g, "Čo sa má vyvinúť", LX0, Ui.TOP);
                two(g, LX0, 64, "Akcia Tehelne Hlinisko", "teraz 71 €", "zmeniť", "", Ui.STAMP, Ui.INK_SOFT, true);
                lab(g, "Kam má dôjsť (€)", LX0, 93);
                field(g, "99", LX0, 104, 92);
                Ui.boldRight(g, font, "+39 %", LX1, 108, Ui.GREEN);
                lab(g, "Za koľko dní", LX0, 128);
                lab(g, "Akou cestou", LX0, 164);
                lab(g, "Takto sa to vyvinie", RX0, 23);
                big(g, "99 €", "o 14 dní", 33, Ui.GREEN);
                Ui.lineChart(g, List.of(66L, 68L, 67L, 70L, 69L, 71L, 71L, 74L, 73L, 78L, 82L, 80L, 86L, 91L, 89L, 95L, 99L), RX0, 60, RX1, 112, Ui.GREEN, false);
                Ui.rule(g, RX0, RX1, 119);
                lab(g, "Ako isté to je", RX0, 124);
                check(g, RX0, 136, "Stane sa to určite", true);
                check(g, RX0, 148, "Šanca 80 %, zvyšok trh", false);
                check(g, RX0, 160, "Dať tomu dôvod v novinách", true);
                
            }
            default -> { }
        }
    }
}

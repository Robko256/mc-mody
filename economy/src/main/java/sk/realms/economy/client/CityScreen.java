package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.net.CitySnapshot;
import sk.realms.economy.net.CityRequest;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.Sector;

/**
 * „Ekonomika mesta“ v knihe REALMS (otvára sa z pokladne CB): stužky Domácnosti, Banky, Firmy. Vľavo čísla,
 * vpravo graf alebo pokračovanie tabuľky a jedna veta vysvetlenia; všetky čísla prichádzajú zo servera
 * ({@link CitySnapshot}). Obrazovka nie je kontajner, preto kreslí knihu sama cez {@link Ui#book}.
 */
public class CityScreen extends Screen {
    public static final int TAB_HOUSEHOLDS = 0;
    public static final int TAB_BANKS = 1;
    public static final int TAB_FIRMS = 2;
    private static final int FIRM_Y = Ui.TOP + 11;
    private static final int FIRM_ROW = 12;
    private static final int FIRM_ROWS = 11;

    private final Screen parent;
    private CitySnapshot snapshot;
    private int tab;
    private int left;
    private int top;
    private final UiButton[] tabs = new UiButton[3];

    public CityScreen(CitySnapshot snapshot, Screen parent) {
        super(Component.translatable("realms_economy.city.title"));
        this.snapshot = snapshot;
        this.parent = parent;
    }

    /** Odpoveď servera: obnoví otvorenú obrazovku, inak ju otvorí. */
    public static void accept(CitySnapshot snapshot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CityScreen screen) screen.snapshot = snapshot;
        else mc.setScreen(new CityScreen(snapshot, mc.screen));
    }

    /** Požiada server o prehľad mesta (tlačidlo v pokladni CB). */
    public static void request() {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new CityRequest());
    }

    public int tab() { return tab; }

    public void setTab(int value) {
        tab = Math.max(0, Math.min(2, value));
        for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) tabs[i].selected(i == tab);
    }

    @Override
    protected void init() {
        left = (width - Ui.W) / 2;
        top = (height - Ui.H) / 2;
        String[] keys = {"realms_economy.city.tab.households", "realms_economy.city.tab.banks", "realms_economy.city.tab.firms"};
        int x = 18;
        for (int i = 0; i < 3; i++) {
            int index = i;
            Component name = Component.translatable(keys[i]);
            int w = Math.min(112, Ui.width(font, name.getString(), Ui.LABEL) + 20);
            tabs[i] = addRenderableWidget(new UiButton(left + x, top, w, 16, name, UiButton.Kind.TAB, b -> setTab(index))
                    .ribbon(Ui.RIBBON[i]).skin(Skin.CITY));
            x += w + 3;
        }
        addRenderableWidget(new UiButton(left + Ui.RX1 - 80, top + Ui.ACTION_Y, 80, Ui.ACTION_H, Component.translatable("realms_economy.city.back"),
                UiButton.Kind.SECONDARY, b -> back()));
        setTab(tab);
    }

    private void back() {
        if (minecraft == null) return;
        if (parent instanceof AbstractContainerScreen<?> && minecraft.player != null && minecraft.player.containerMenu != minecraft.player.inventoryMenu) {
            minecraft.setScreen(parent);
        } else {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null && parent instanceof AbstractContainerScreen<?> && minecraft.player != null) minecraft.player.closeContainer();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        Skin.CITY.frame(g, left, top);
        if (tab == TAB_FIRMS) {
            for (int i = 0; i < FIRM_ROWS; i += 2) {
                int y = top + FIRM_Y - 2 + i * FIRM_ROW;
                g.fill(left + Ui.LX0 - 2, y, left + Ui.LX1 + 2, y + FIRM_ROW, 0x14704020);
                g.fill(left + Ui.RX0 - 2, y, left + Ui.RX1 + 2, y + FIRM_ROW, 0x14704020);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        CitySnapshot s = snapshot;
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        String day = Ui.fit(font, I18n.get("realms_economy.board.day", s.day()), 120, Ui.LABEL);
        int dw = Ui.width(font, day, Ui.LABEL) + 8;
        g.fill(Ui.W - 4 - dw, 1, Ui.W - 4, 12, Ui.CHIP);
        g.text(font, Ui.in(Ui.LABEL, day), Ui.W - dw, 3, Ui.HEADER_TEXT, false);
        Ui.text(g, font, s.seat().isEmpty() ? title : Component.translatable("realms_economy.city.title.seat", s.seat(), s.settlers()), Ui.LX0, Ui.SUB_Y, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.title(g, font, tabs[tab].getMessage(), Ui.LX0, Ui.HEAD_Y, Ui.PAGE_W, Ui.INK);
        switch (tab) {
            case TAB_BANKS -> banks(g, s);
            case TAB_FIRMS -> firms(g, s);
            default -> households(g, s);
        }
        g.pose().popMatrix();
    }

    // ---------------------------------------------------------------- domácnosti

    private void households(GuiGraphicsExtractor g, CitySnapshot s) {
        List<CitySnapshot.ClassRow> rows = s.classes();
        int half = Ui.PAGE_W / 2;
        for (int i = 0; i < rows.size() && i < 4; i++) {
            CitySnapshot.ClassRow r = rows.get(i);
            int y = Ui.TOP + i * 36;
            Ui.card(g, Ui.LX0 - 3, y - 2, Ui.LX1 + 3, y + 32);
            String count = I18n.get("realms_economy.city.hh.count") + " " + r.households();
            Ui.labelRight(g, font, count, Ui.LX1 - 1, y + 2, Ui.INK_SOFT);
            Ui.bold(g, font, Component.translatable("realms_economy.npc.edu." + sk.realms.economy.npc.Education.values()[i].key()), Ui.LX0, y,
                    Ui.PAGE_W - Ui.width(font, count, Ui.LABEL) - 6, Ui.INK);
            // Mzda je bežná mzda stupňa v meste; úspory na jednu domácnosť, aby sa čísla dali porovnať s cenníkom.
            int hh = Math.max(1, r.households());
            int working = r.households() == 0 ? 0 : Math.min(10_000, r.employed() * 10_000 / r.households());
            kv(g, "realms_economy.city.hh.employed", pct(working), Ui.LX0, y + 11, half - 6, working < 8_500 ? Ui.RED : Ui.INK);
            kv(g, "realms_economy.city.hh.income", CounterScreen.money(r.wage()), Ui.LX0 + half, y + 11, half, Ui.INK);
            kv(g, "realms_economy.city.hh.spending", CounterScreen.money(r.spending() / hh), Ui.LX0, y + 21, half - 6, Ui.INK);
            kv(g, "realms_economy.city.hh.savings", CounterScreen.money(r.money() / hh), Ui.LX0 + half, y + 21, half, r.money() > 0 ? Ui.INK : Ui.RED);
        }
        // Pravá strana: graf 30 dní (zamestnanosť a naplnenie potrieb) a veta, prečo.
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, Component.translatable("realms_economy.city.graph"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        int lx = Ui.RX0;
        g.fill(lx, Ui.RTOP + 13, lx + 8, Ui.RTOP + 15, Ui.GREEN);
        Ui.text(g, font, Component.translatable("realms_economy.city.graph.employment"), lx + 11, Ui.RTOP + 10, 70, Ui.GREEN);
        g.fill(lx + 88, Ui.RTOP + 13, lx + 96, Ui.RTOP + 15, Ui.BRASS_DARK);
        Ui.text(g, font, Component.translatable("realms_economy.city.graph.needs"), lx + 99, Ui.RTOP + 10, 76, Ui.BRASS_DARK);
        List<CitySnapshot.Day> h = s.history();
        int px = Ui.RX0;
        int pw = rw;
        int py = Ui.RTOP + 28;
        int ph = 96;
        Ui.rule(g, px, px + pw, py + ph);
        for (int x = px; x < px + pw; x += 4) {
            g.fill(x, py, x + 2, py + 1, Ui.RULE);
            g.fill(x, py + ph / 2, x + 2, py + ph / 2 + 1, Ui.RULE);
        }
        Ui.labelRight(g, font, "100 %", Ui.RX1, py + 2, Ui.INK_SOFT);
        Ui.labelRight(g, font, "50 %", Ui.RX1, py + ph / 2 + 2, Ui.INK_SOFT);
        if (h.size() >= 2) {
            for (int i = 1; i < h.size(); i++) {
                int x0 = px + (i - 1) * pw / (h.size() - 1);
                int x1 = px + i * pw / (h.size() - 1);
                Ui.segment(g, x0, py + ph - Math.min(10_000, h.get(i - 1).employmentBps()) * ph / 10_000, x1, py + ph - Math.min(10_000, h.get(i).employmentBps()) * ph / 10_000, Ui.GREEN);
                Ui.segment(g, x0, py + ph - h.get(i - 1).fulfilledBps() * ph / 10_000, x1, py + ph - h.get(i).fulfilledBps() * ph / 10_000, Ui.BRASS_DARK);
            }
        }
        // Trh práce mesta: od základnej mzdy sa odvíjajú mzdy všetkých stupňov aj pevné sumy v hre.
        int hw = rw / 2;
        kv(g, "realms_economy.city.labor.base", CounterScreen.money(s.baseWage()), Ui.RX0, py + ph + 7, rw, Ui.INK);
        kv(g, "realms_economy.city.labor.idle", pct(s.unemploymentBps()), Ui.RX0, py + ph + 18, hw - 6, s.unemploymentBps() > 1_200 ? Ui.RED : Ui.INK);
        kv(g, "realms_economy.city.labor.students", Integer.toString(s.students()), Ui.RX0 + hw, py + ph + 18, hw, Ui.INK);
        Ui.wrap(g, font, Component.translatable(householdsWhy(h)), Ui.RX0, py + ph + 31, rw, Ui.INK, 2);
    }

    private static String householdsWhy(List<CitySnapshot.Day> h) {
        if (h.size() < 2) return "realms_economy.city.why.new";
        int diff = h.getLast().employmentBps() - h.getFirst().employmentBps();
        if (h.getLast().fulfilledBps() < 8_500) return "realms_economy.city.why.needs";
        if (diff > 300) return "realms_economy.city.why.up";
        if (diff < -300) return "realms_economy.city.why.down";
        return "realms_economy.city.why.stable";
    }

    // ---------------------------------------------------------------- banky

    private void banks(GuiGraphicsExtractor g, CitySnapshot s) {
        List<CitySnapshot.BankRow> rows = s.banks();
        int rw = Ui.RX1 - Ui.RX0;
        for (int i = 0; i < rows.size() && i < 2; i++) {
            CitySnapshot.BankRow b = rows.get(i);
            int x0 = i == 0 ? Ui.LX0 : Ui.RX0;
            int x1 = i == 0 ? Ui.LX1 : Ui.RX1;
            int y = i == 0 ? Ui.TOP : Ui.RTOP;
            int w = x1 - x0;
            Ui.bold(g, font, Component.translatable("realms_economy." + b.nameKey()), x0, y, w, i == 0 ? Ui.STAMP : Ui.GREEN);
            wide(g, "realms_economy.city.bank.deposits", CounterScreen.money(b.deposits()), x0, x1, y + 12);
            wide(g, "realms_economy.city.bank.share", pct(b.shareBps()), x0, x1, y + 23);
            Ui.bar(g, x0, y + 34, w, 6, b.shareBps() / 10_000.0, i == 0 ? Ui.STAMP : Ui.GREEN);
            wide(g, "realms_economy.city.bank.rate", CounterScreen.yearly(b.rateBps()), x0, x1, y + 44);
            wide(g, "realms_economy.city.bank.network", Integer.toString(b.network()), x0, x1, y + 55);
            wide(g, "realms_economy.city.bank.reputation", b.reputation() + "/100", x0, x1, y + 66);
            wide(g, "realms_economy.city.bank.capital", CounterScreen.money(b.capital()), x0, x1, y + 77);
        }
        // Ľavá strana dole: ako sa domácnosti rozhodujú.
        int y = Ui.TOP + 92;
        Ui.rule(g, Ui.LX0, Ui.LX1, y);
        Ui.label(g, font, Component.translatable("realms_economy.city.bank.how"), Ui.LX0, y + 4, Ui.PAGE_W, Ui.INK_SOFT);
        String[] t = {"cautious", "greedy", "loyal", "comfort"};
        for (int i = 0; i < 4; i++) {
            Ui.text(g, font, Component.translatable("realms_economy.city.temperament." + t[i]), Ui.LX0, y + 14 + i * Ui.LINE, Ui.PAGE_W, Ui.INK);
        }
        // Pravá strana dole: poznámka a veta, prečo.
        int ry = Ui.RTOP + 94;
        Ui.rule(g, Ui.RX0, Ui.RX1, ry);
        ry += 5;
        ry += Ui.wrap(g, font, Component.translatable("realms_economy.city.bank.note"), Ui.RX0, ry, rw, Ui.INK_SOFT, 3) + 4;
        Ui.wrap(g, font, Component.translatable("realms_economy.city.why.banks"), Ui.RX0, ry, rw, Ui.INK, 4);
    }

    // ---------------------------------------------------------------- firmy

    private void firms(GuiGraphicsExtractor g, CitySnapshot s) {
        // Tabuľka cez obe strany: vľavo firma | odvetvie | typ, vpravo ľudia | cena za kus | zisk za 7 dní.
        int cName = Ui.LX0, cSector = Ui.LX0 + 118, cStyle = Ui.RX0;
        int cStaff = Ui.RX0 + 72, cPrice = Ui.RX0 + 112, cProfit = Ui.RX1;
        Ui.label(g, font, Component.translatable("realms_economy.city.firm.name"), cName, Ui.TOP, 114, Ui.INK_SOFT);
        Ui.label(g, font, Component.translatable("realms_economy.city.firm.sector"), cSector, Ui.TOP, Ui.LX1 - cSector, Ui.INK_SOFT);
        Ui.label(g, font, Component.translatable("realms_economy.city.firm.style"), cStyle, Ui.TOP, 44, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.city.firm.workers"), cStaff, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.city.firm.price"), cPrice, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.city.firm.profit"), cProfit, Ui.TOP, Ui.INK_SOFT);
        int ry = FIRM_Y;
        int shown = 0;
        for (CitySnapshot.FirmRow f : s.firms()) {
            if (shown >= FIRM_ROWS) break;
            Component name = f.nameArg().isEmpty() ? Component.translatable(f.nameKey())
                    : Component.translatable(f.nameKey(), Component.translatable("realms_economy.npc.founder." + f.nameArg()));
            Ui.text(g, font, name, cName, ry, 114, f.founding() ? Ui.INK : Ui.GREEN);
            Ui.text(g, font, Component.translatable("realms_economy.npc.sector." + Sector.values()[f.sector()].key()), cSector, ry, Ui.LX1 - cSector, Ui.INK_SOFT);
            Ui.text(g, font, Component.translatable("realms_economy.npc.style." + FirmStyle.values()[f.style()].key()), cStyle, ry, 44, Ui.INK_SOFT);
            Ui.textRight(g, font, Integer.toString(f.workers()), cStaff, ry, Ui.INK);
            Ui.textRight(g, font, price(f.priceCenti()), cPrice, ry, Ui.INK);
            String profit = (f.lastProfit() > 0 ? "+" : "") + CounterScreen.money(f.lastProfit());
            Ui.boldRight(g, font, profit, cProfit, ry, f.lastProfit() >= 0 ? Ui.GREEN : Ui.RED);
            ry += FIRM_ROW;
            shown++;
        }
        Ui.wrap(g, font, Component.translatable("realms_economy.city.why.firms", s.firms().size(), s.founded(), s.bankrupt()),
                Ui.RX0, Ui.RTOP, Ui.RX1 - Ui.RX0, Ui.INK, 2);
    }

    // ---------------------------------------------------------------- pomocné kreslenie

    /** Dvojica popis (štítok) a hodnota (tučne) pod ním. */
    private void kv(GuiGraphicsExtractor g, String key, String value, int x, int y, int w, int color) {
        int vw = Ui.width(font, value, Ui.BOLD);
        Ui.text(g, font, Component.translatable(key), x, y, w - vw - 4, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, x + w, y, color);
    }

    private void wide(GuiGraphicsExtractor g, String key, String value, int x0, int x1, int y) {
        int vw = Ui.width(font, value, Ui.BOLD);
        Ui.text(g, font, Component.translatable(key), x0, y, x1 - x0 - vw - 6, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, x1, y, Ui.INK);
    }


    private static String pct(int bps) {
        return I18n.get("realms_economy.city.pct", Math.round(bps / 100.0));
    }

    /** Cena za kus v stotinách → „1,54“ podľa jazyka (mena je v hlavičke stĺpca). */
    private static String price(long centi) {
        if (centi % 100 == 0) return Long.toString(centi / 100); // celé eurá bez centov
        return I18n.get("realms_economy.city.decimal", centi / 100, String.format("%02d", centi % 100));
    }
}

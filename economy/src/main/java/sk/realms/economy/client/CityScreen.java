package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import sk.realms.economy.net.CitySnapshot;
import sk.realms.economy.net.CityRequest;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.Sector;

/**
 * Obrazovka „Ekonomika mesta“ (otvára sa z pokladne CB): domácnosti, banky a firmy mesta. Karty s pár číslami,
 * graf za 30 dní a jedna veta vysvetlenia; všetky čísla prichádzajú zo servera ({@link CitySnapshot}).
 */
public class CityScreen extends Screen {
    public static final int TAB_HOUSEHOLDS = 0;
    public static final int TAB_BANKS = 1;
    public static final int TAB_FIRMS = 2;
    private static final int W = 340;
    private static final int H = 226;
    private static final int WOOD = 0xFF5A3A1E;
    private static final int WOOD_DARK = 0xFF3B2612;
    private static final int PAPER = 0xFFEADBB4;
    private static final int PAPER_CARD = 0xFFF3E7C6;
    private static final int PAPER_ROW = 0xFFE2D0A4;
    private static final int BRASS = 0xFF8A6420;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;

    private final Screen parent;
    private CitySnapshot snapshot;
    private int tab;
    private int left;
    private int top;
    private final Button[] tabs = new Button[3];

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
        for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) tabs[i].active = i != tab;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        String[] keys = {"realms_economy.city.tab.households", "realms_economy.city.tab.banks", "realms_economy.city.tab.firms"};
        for (int i = 0; i < 3; i++) {
            int index = i;
            tabs[i] = addRenderableWidget(Button.builder(Component.translatable(keys[i]), b -> setTab(index))
                    .bounds(left + 8 + i * 84, top + 18, 80, 16).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("realms_economy.city.back"), b -> back())
                .bounds(left + W - 64, top + 18, 56, 16).build());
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
        g.fill(left, top, left + W, top + H, WOOD_DARK);
        g.fill(left + 1, top + 1, left + W - 1, top + H - 1, WOOD);
        g.fill(left + 4, top + 4, left + W - 4, top + H - 4, PAPER);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        CitySnapshot s = snapshot;
        text(g, Component.translatable("realms_economy.city.heading", s.day()), left + 8, top + 7, W - 16, INK);
        switch (tab) {
            case TAB_BANKS -> banks(g, s);
            case TAB_FIRMS -> firms(g, s);
            default -> households(g, s);
        }
    }

    // ---------------------------------------------------------------- domácnosti

    private void households(GuiGraphicsExtractor g, CitySnapshot s) {
        List<CitySnapshot.ClassRow> rows = s.classes();
        for (int i = 0; i < rows.size() && i < 3; i++) {
            CitySnapshot.ClassRow r = rows.get(i);
            int x = left + 8 + i * 110;
            int y = top + 40;
            card(g, x, y, 106, 74);
            text(g, Component.translatable("realms_economy.npc.class." + HouseholdClass.values()[i].key()), x + 4, y + 4, 98, BRASS);
            line(g, "realms_economy.city.hh.count", Integer.toString(r.households()), x, y + 16, INK);
            line(g, "realms_economy.city.hh.employed", pct(r.households() == 0 ? 0 : r.employed() * 10_000 / r.households()), x, y + 27, INK);
            // Na jednu domácnosť (mzda na pracujúceho), aby sa čísla dali porovnať s cenníkom.
            int hh = Math.max(1, r.households());
            line(g, "realms_economy.city.hh.income", CounterScreen.money(r.employed() == 0 ? 0 : r.income() / r.employed()), x, y + 38, INK);
            line(g, "realms_economy.city.hh.spending", CounterScreen.money(r.spending() / hh), x, y + 49, INK);
            line(g, "realms_economy.city.hh.savings", CounterScreen.money(r.money() / hh), x, y + 60, r.money() > 0 ? INK : RED);
        }
        // Graf 30 dní: zamestnanosť a naplnenie potrieb.
        int gx = left + 8;
        int gy = top + 120;
        int gw = W - 16;
        int gh = 74;
        card(g, gx, gy, gw, gh);
        text(g, Component.translatable("realms_economy.city.graph"), gx + 4, gy + 4, gw - 120, BRASS);
        text(g, Component.translatable("realms_economy.city.graph.employment"), gx + gw - 114, gy + 4, 56, GREEN);
        text(g, Component.translatable("realms_economy.city.graph.needs"), gx + gw - 56, gy + 4, 52, BRASS);
        List<CitySnapshot.Day> h = s.history();
        int px = gx + 6;
        int pw = gw - 12;
        int py = gy + 18;
        int ph = gh - 24;
        g.fill(px, py + ph, px + pw, py + ph + 1, INK_SOFT);
        // Pomocné čiary 50 % a 100 %.
        for (int x = px; x < px + pw; x += 4) {
            g.fill(x, py, x + 2, py + 1, PAPER_ROW);
            g.fill(x, py + ph / 2, x + 2, py + ph / 2 + 1, PAPER_ROW);
        }
        if (h.size() >= 2) {
            for (int i = 1; i < h.size(); i++) {
                int x0 = px + (i - 1) * pw / (h.size() - 1);
                int x1 = px + i * pw / (h.size() - 1);
                segment(g, x0, py + ph - h.get(i - 1).employmentBps() * ph / 10_000, x1, py + ph - h.get(i).employmentBps() * ph / 10_000, GREEN);
                segment(g, x0, py + ph - h.get(i - 1).fulfilledBps() * ph / 10_000, x1, py + ph - h.get(i).fulfilledBps() * ph / 10_000, BRASS);
            }
        }
        footer(g, Component.translatable(householdsWhy(h)));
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
        for (int i = 0; i < rows.size() && i < 2; i++) {
            CitySnapshot.BankRow b = rows.get(i);
            int x = left + 8 + i * 165;
            int y = top + 40;
            int w = 159;
            card(g, x, y, w, 96);
            text(g, Component.translatable("realms_economy." + b.nameKey()), x + 4, y + 4, w - 8, BRASS);
            wide(g, "realms_economy.city.bank.deposits", CounterScreen.money(b.deposits()), x, y + 16, w);
            wide(g, "realms_economy.city.bank.share", pct(b.shareBps()), x, y + 27, w);
            // Podiel ako pruh.
            g.fill(x + 4, y + 38, x + w - 4, y + 42, PAPER_ROW);
            g.fill(x + 4, y + 38, x + 4 + (w - 8) * b.shareBps() / 10_000, y + 42, i == 0 ? BRASS : GREEN);
            wide(g, "realms_economy.city.bank.rate", CounterScreen.percent(b.rateBps()), x, y + 46, w);
            wide(g, "realms_economy.city.bank.network", Integer.toString(b.network()), x, y + 57, w);
            wide(g, "realms_economy.city.bank.reputation", b.reputation() + "/100", x, y + 68, w);
            wide(g, "realms_economy.city.bank.capital", CounterScreen.money(b.capital()), x, y + 79, w);
        }
        int y = top + 142;
        card(g, left + 8, y, W - 16, 54);
        text(g, Component.translatable("realms_economy.city.bank.how"), left + 12, y + 4, W - 24, BRASS);
        String[] t = {"cautious", "greedy", "loyal", "comfort"};
        for (int i = 0; i < 4; i++) {
            int cx = left + 12 + (i % 2) * 162;
            int cy = y + 16 + (i / 2) * 12;
            text(g, Component.translatable("realms_economy.city.temperament." + t[i]), cx, cy, 158, INK);
        }
        text(g, Component.translatable("realms_economy.city.bank.note"), left + 12, y + 40, W - 24, INK_SOFT);
        footer(g, Component.translatable("realms_economy.city.why.banks"));
    }

    // ---------------------------------------------------------------- firmy

    private void firms(GuiGraphicsExtractor g, CitySnapshot s) {
        int x = left + 8;
        int y = top + 40;
        int w = W - 16;
        card(g, x, y, w, 156);
        // Stĺpce: firma | odvetvie | typ | ľudia | cena za kus | zisk za 7 dní (pravé okraje číselných stĺpcov).
        int cName = x + 4, cSector = x + 118, cStyle = x + 170, cStaff = x + 236, cPrice = x + 266, cProfit = x + w - 4;
        text(g, Component.translatable("realms_economy.city.firm.name"), cName, y + 4, 112, BRASS);
        text(g, Component.translatable("realms_economy.city.firm.sector"), cSector, y + 4, 50, BRASS);
        text(g, Component.translatable("realms_economy.city.firm.style"), cStyle, y + 4, 40, BRASS);
        right(g, Component.translatable("realms_economy.city.firm.workers").getString(), cStaff, y + 4, BRASS);
        right(g, Component.translatable("realms_economy.city.firm.price").getString(), cPrice, y + 4, BRASS);
        right(g, Component.translatable("realms_economy.city.firm.profit").getString(), cProfit, y + 4, BRASS);
        int ry = y + 16;
        int shown = 0;
        for (CitySnapshot.FirmRow f : s.firms()) {
            if (shown >= 11) break;
            if (shown % 2 == 0) g.fill(x + 2, ry - 1, x + w - 2, ry + 11, PAPER_ROW);
            Component name = f.nameArg().isEmpty() ? Component.translatable(f.nameKey())
                    : Component.translatable(f.nameKey(), Component.translatable("realms_economy.npc.founder." + f.nameArg()));
            text(g, name, cName, ry + 1, 112, f.founding() ? INK : GREEN);
            text(g, Component.translatable("realms_economy.npc.sector." + Sector.values()[f.sector()].key()), cSector, ry + 1, 50, INK_SOFT);
            text(g, Component.translatable("realms_economy.npc.style." + FirmStyle.values()[f.style()].key()), cStyle, ry + 1, 40, INK_SOFT);
            right(g, Integer.toString(f.workers()), cStaff, ry + 1, INK);
            right(g, price(f.priceCenti()), cPrice, ry + 1, INK);
            String profit = (f.lastProfit() > 0 ? "+" : "") + CounterScreen.money(f.lastProfit());
            right(g, profit, cProfit, ry + 1, f.lastProfit() >= 0 ? GREEN : RED);
            ry += 12;
            shown++;
        }
        footer(g, Component.translatable("realms_economy.city.why.firms", s.firms().size(), s.founded(), s.bankrupt()));
    }

    // ---------------------------------------------------------------- pomocné kreslenie

    private void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, BRASS);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PAPER_CARD);
    }

    /** Riadok karty: popis vľavo, hodnota vpravo (karta šírky 106). */
    private void line(GuiGraphicsExtractor g, String key, String value, int x, int y, int color) {
        int vw = font.width(value);
        text(g, Component.translatable(key), x + 4, y, 98 - vw - 4, INK_SOFT);
        g.text(font, value, x + 102 - vw, y, color, false);
    }

    private void wide(GuiGraphicsExtractor g, String key, String value, int x, int y, int w) {
        int vw = font.width(value);
        text(g, Component.translatable(key), x + 4, y, w - 12 - vw, INK_SOFT);
        g.text(font, value, x + w - 4 - vw, y, INK, false);
    }

    private void right(GuiGraphicsExtractor g, String value, int rightX, int y, int color) {
        g.text(font, value, rightX - font.width(value), y, color, false);
    }

    /** Veta vysvetlenia dole: zalomí sa na najviac 2 riadky, zvyšok sa skráti. */
    private void footer(GuiGraphicsExtractor g, Component text) {
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(text, W - 16);
        for (int i = 0; i < lines.size() && i < 2; i++) {
            if (i == 1 && lines.size() > 2) {
                text(g, Component.literal(lineText(lines.get(1)) + " " + lineText(lines.get(2))), left + 8, top + H - 24 + i * 10, W - 16, INK);
            } else {
                g.text(font, lines.get(i), left + 8, top + H - 24 + i * 10, INK, false);
            }
        }
    }

    private static String lineText(net.minecraft.util.FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }

    private static void segment(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / steps;
            int y = y0 + (y1 - y0) * i / steps;
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    /** Text, ktorý sa nikdy nevykreslí mimo svojej oblasti: pri nedostatku miesta sa skráti s „…“. */
    private void text(GuiGraphicsExtractor g, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("…"))) + "…";
        g.text(font, s, x, y, color, false);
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

package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CentralBookMenu;
import sk.realms.economy.net.CentralSnapshot;

/** Kniha centrálnej banky: sadzba a jej dôvod, peniaze v obehu a krátka príručka. Všetky čísla posiela server. */
public class CentralBookScreen extends FramedScreen<CentralBookMenu> {
    private boolean opened;

    public CentralBookScreen(CentralBookMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_economy.central.book." + key, args); }

    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected List<Component> tabs() { return List.of(tr("tab.rate"), tr("tab.money"), tr("tab.guide"), tr("tab.advice")); }

    @Override
    protected void initTab(int tab) {
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!opened && menu.view() != null) {
            opened = true;
            selectTab(menu.view().tab());
        }
    }

    @Override
    protected List<Chip> chips() { return menu.view() == null ? List.of() : List.of(new Chip(tr("chip", CounterScreen.percent(menu.view().rateBps())), Ui.HEADER_TEXT)); }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CentralSnapshot v = menu.view();
        if (v == null || tab != CentralBookMenu.MONEY) return;
        for (int i = 0; i < Math.min(5, v.bought().size()); i++) g.item(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(v.bought().get(i).item()))), Ui.RX0, 44 + i * 22);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CentralSnapshot v = menu.view();
        if (v == null) return;
        int w = Ui.PAGE_W;
        switch (tab) {
            case CentralBookMenu.RATE -> {
                Ui.label(g, font, tr("rate"), Ui.LX0, Ui.TOP, w, Ui.INK_SOFT);
                Ui.big(g, font, CounterScreen.percent(v.rateBps()), Ui.LX0, Ui.TOP + 10, w, Ui.INK);
                CentralSnapshot.Review last = v.reviews().isEmpty() ? null : v.reviews().getLast();
                kv(g, 92, tr("inflation"), last == null ? "–" : signed(last.inflationBps()));
                kv(g, 105, tr("target"), signed(v.targetBps()));
                kv(g, 118, tr("next"), days(v.nextReview()));
                Ui.wrap(g, font, tr(last == null ? "why_none" : last.inflationBps() > v.targetBps() ? "why_up" : last.inflationBps() < v.targetBps() ? "why_down" : "why_same"), Ui.LX0, 138, w, Ui.INK_SOFT, 5);
                Ui.label(g, font, tr("history"), Ui.RX0, Ui.RTOP + 4, w, Ui.INK_SOFT);
                List<Long> rates = new ArrayList<>();
                v.reviews().forEach(r -> rates.add((long) r.rateBps()));
                if (rates.isEmpty()) rates.add((long) v.rateBps());
                Ui.lineChart(g, rates, Ui.RX0, 42, Ui.RX1, 104, Ui.STAMP, false);
                Ui.label(g, font, tr("decisions"), Ui.RX0, 114, w, Ui.INK_SOFT);
                Ui.rule(g, Ui.RX0, Ui.RX1, 123);
                int y = 128;
                for (int i = v.reviews().size() - 1; i >= Math.max(0, v.reviews().size() - 6); i--, y += Ui.LINE) {
                    CentralSnapshot.Review r = v.reviews().get(i);
                    Ui.text(g, font, Component.translatable("realms_economy.counter.statement_day", r.day()), Ui.RX0, y, 40, Ui.INK_SOFT);
                    Ui.text(g, font, tr("prices", signed(r.inflationBps())), Ui.RX0 + 42, y, 84, Ui.INK);
                    Ui.boldRight(g, font, CounterScreen.percent(r.rateBps()), Ui.RX1, y, Ui.INK);
                }
                if (v.reviews().isEmpty()) Ui.text(g, font, tr("none"), Ui.RX0, y, w, Ui.INK_SOFT);
            }
            case CentralBookMenu.MONEY -> {
                Ui.label(g, font, tr("supply"), Ui.LX0, Ui.TOP, w, Ui.INK_SOFT);
                Ui.big(g, font, CounterScreen.money(v.supply()), Ui.LX0, Ui.TOP + 10, w, Ui.INK);
                kv(g, 92, tr("cash"), CounterScreen.money(v.cash()));
                kv(g, 105, tr("accounts"), CounterScreen.money(v.supply() - v.cash()));
                kv(g, 118, tr("loans"), CounterScreen.money(v.loans()));
                kv(g, 131, tr("treasury"), CounterScreen.money(v.treasury()));
                Ui.wrap(g, font, tr("money_note"), Ui.LX0, 150, w, Ui.INK_SOFT, 5);
                Ui.label(g, font, tr("bought"), Ui.RX0, Ui.RTOP + 4, w, Ui.INK_SOFT);
                for (int i = 0; i < Math.min(5, v.bought().size()); i++) {
                    CentralSnapshot.Bought b = v.bought().get(i);
                    Ui.text(g, font, tr("units", b.units()), Ui.RX0 + 22, 48 + i * 22, 70, Ui.INK);
                    Ui.boldRight(g, font, CounterScreen.money(b.paid()), Ui.RX1, 48 + i * 22, Ui.INK);
                }
                Ui.wrap(g, font, tr("bought_note"), Ui.RX0, 150, w, Ui.INK_SOFT, 5);
            }
            case CentralBookMenu.ADVICE -> {
                CentralSnapshot.Advice a = v.advice();
                int dir = Integer.compare(a.expectedBps(), v.rateBps());
                Ui.label(g, font, tr("outlook"), Ui.LX0, Ui.TOP, w, Ui.INK_SOFT);
                Ui.big(g, font, CounterScreen.percent(a.expectedBps()), Ui.LX0, Ui.TOP + 10, w, dir > 0 ? Ui.RED : dir < 0 ? Ui.GREEN : Ui.INK);
                kv(g, 92, tr("now"), CounterScreen.percent(v.rateBps()));
                kv(g, 105, tr("so_far"), signed(a.soFarBps()));
                kv(g, 118, tr("next"), days(v.nextReview()));
                Ui.wrap(g, font, tr(dir > 0 ? "say_up" : dir < 0 ? "say_down" : "say_same"), Ui.LX0, 138, w, Ui.INK_SOFT, 6);
                Ui.label(g, font, tr("best"), Ui.RX0, Ui.RTOP + 4, w, Ui.INK_SOFT);
                int y = 42;
                y = offer(g, y, tr("best_save"), a.saveBank(), a.saveBps());
                y = offer(g, y, tr("best_loan"), a.loanBank(), a.loanBps());
                Ui.rule(g, Ui.RX0, Ui.RX1, y);
                Ui.text(g, font, tr("your_grade"), Ui.RX0, y + 6, w - 20, Ui.INK);
                Ui.boldRight(g, font, LedgerScreen.grade(a.grade()), Ui.RX1, y + 6, Ui.INK);
                Ui.wrap(g, font, tr(a.grade() < 0 ? "grade_none" : a.grade() <= 1 ? "grade_good" : a.grade() >= 3 ? "grade_bad" : "grade_mid"), Ui.RX0, y + 20, w, Ui.INK_SOFT, 5);
            }
            default -> {
                int y = Ui.TOP;
                for (int i = 1; i <= 6; i++) {
                    if (i == 4) y = Ui.RTOP + 4;
                    int x = i < 4 ? Ui.LX0 : Ui.RX0;
                    Ui.bold(g, font, tr("guide." + i + ".title"), x, y, w, Ui.INK);
                    y += 11 + Ui.wrap(g, font, tr("guide." + i), x, y + 11, w, Ui.INK_SOFT, 4) + 5;
                }
            }
        }
    }

    /** Najlepšia ponuka v meste: čo, v ktorej banke a za koľko. */
    private int offer(GuiGraphicsExtractor g, int y, Component what, String bank, int bps) {
        Ui.text(g, font, what, Ui.RX0, y, Ui.PAGE_W - 40, Ui.INK_SOFT);
        Ui.bold(g, font, bank.isEmpty() ? tr("none") : Component.translatable(bank), Ui.RX0, y + 11, Ui.PAGE_W - 44, Ui.INK);
        if (!bank.isEmpty()) Ui.boldRight(g, font, CounterScreen.percent(bps), Ui.RX1, y + 11, Ui.INK);
        return y + 30;
    }

    private void kv(GuiGraphicsExtractor g, int y, Component k, String value) {
        Ui.text(g, font, k, Ui.LX0, y, Ui.PAGE_W - Ui.width(font, value, Ui.BOLD) - 6, Ui.INK);
        Ui.boldRight(g, font, value, Ui.LX1, y, Ui.INK);
    }

    private static String signed(long bps) { return (bps > 0 ? "+" : bps < 0 ? "−" : "") + CounterScreen.percent((int) Math.abs(bps)); }

    private static String days(int n) { return LedgerScreen.in(n); }
}

package sk.realms.elite.supreme.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.core.Deed;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.supreme.SupremeMenu;
import sk.realms.elite.supreme.SupremeNetwork;

/** Vľavo čo hovorí a čo zo schopností bdie, vpravo cieľ alebo ponuka. Dôvera sa číslom neukazuje. */
public class SupremeScreen extends FramedScreen<SupremeMenu> {
    private static final Skin S = Skin.SUPREME;
    private static final int PW = Ui.PAGE_W;
    private SupremeMenu.View shown;

    public SupremeScreen(SupremeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.supreme." + key, args); }

    private void send(SupremeMenu.Action action, int number) { ClientPacketDistributor.sendToServer(new SupremeMenu.Request(menu.containerId, action.ordinal(), number)); }

    @Override
    protected Skin skin() { return S; }

    @Override
    protected List<Component> tabs() { return List.of(); }

    @Override
    protected Component heading() { return title; }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    static String money(long v) { return String.format(Locale.ROOT, "%,d", v).replace(',', '\u00A0') + "\u00A0€"; }

    /** Hodnota cieľa tak, ako sa číta v hre; ceny sú v centoch. */
    private static String value(int unit, long v) {
        return switch (Deed.Unit.values()[unit]) {
            case MONEY -> money(v);
            case CENTS -> String.format(Locale.ROOT, "%.2f\u00A0€", v / 100.0).replace('.', ',');
            case PERCENT -> v + "\u00A0%";
            case COUNT -> Long.toString(v);
        };
    }

    private static Component name(String s) { return SupremeNetwork.word(s); }

    private static Component wish(SupremeMenu.Aim a) { return tr("deed." + a.deed, name(a.name), value(a.unit, a.to)); }

    @Override
    protected void initTab(int tab) {
        SupremeMenu.View v = menu.view();
        if (v == null || !v.awake) return;
        if (v.here) {
            button(Ui.LX0, 178, PW, 16, tr("advice"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.ADVICE, 0));
            int y = 158;
            if (v.mayAsk) {
                button(Ui.LX0, y, PW, 16, tr("ask"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.ASK, 0));
                y -= 20;
            }
            if (v.mayRest) button(Ui.LX0, y, PW, 16, tr("rest"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.REST, 0));
        }
        if (v.goal != null && v.goal.loose) button(Ui.RX0, 178, PW, 16, tr("leave"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.LEAVE, 0));
        if (!v.here || v.offers.isEmpty() || v.goal != null) return;
        if (v.offers.size() == 1) primary(PW, tr("take"), () -> send(SupremeMenu.Action.TAKE, 0));
        else for (int i = 0; i < v.offers.size(); i++) {
            int n = i;
            button(Ui.RX0, 84 + i * 76, PW, 14, tr("take"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.TAKE, n));
        }
        if (v.mayRefuse) button(Ui.RX0, 178, PW, 16, tr("refuse"), UiButton.Kind.SECONDARY, () -> send(SupremeMenu.Action.REFUSE, 0));
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        SupremeMenu.View v = menu.view();
        if (v == null) return;
        if (!v.awake) {
            quiet(g, v);
            return;
        }
        Ui.wrap(g, font, Ui.in(Ui.TITLE, v.said.isEmpty() ? tr("silent") : SupremeNetwork.text(v.said)), Ui.LX0, Ui.TOP, PW, 0xFFF6E9C4, 4);
        String[] parts = {"authority", "essence", "change"};
        int[] bits = {Supreme.AUTHORITY, Supreme.ESSENCE, Supreme.CHANGE};
        for (int i = 0; i < 3; i++) {
            boolean off = (v.asleep & bits[i]) != 0;
            int x = Ui.LX0 + i * 60;
            Ui.text(g, font, tr("part." + parts[i]), x, 124, 58, off ? S.inkOff() : S.ink());
            Ui.text(g, font, tr(off ? "part.asleep" : "part.awake"), x, 135, 58, off ? Ui.RED : S.accent());
        }
        Ui.text(g, font, v.debt ? tr("debt") : tr("half", v.half), Ui.LX0, 110, PW, S.inkSoft());
        if (!v.here) Ui.wrap(g, font, tr("where"), Ui.LX0, 162, PW, S.inkSoft(), 3);
        if (v.goal != null) aim(g, v.goal, Ui.RTOP, true);
        else if (v.offers.size() == 1) aim(g, v.offers.getFirst(), Ui.RTOP, false);
        else if (v.offers.size() > 1) for (int i = 0; i < v.offers.size(); i++) {
            Ui.wrap(g, font, wish(v.offers.get(i)), Ui.RX0, Ui.RTOP + i * 76, PW, S.ink(), 3);
            if (!v.offers.get(i).terms.isEmpty()) Ui.text(g, font, tr("term." + v.offers.get(i).terms.getFirst()), Ui.RX0, Ui.RTOP + 36 + i * 76, PW, S.accent());
        } else past(g, v);
    }

    /** Pred hranicou majetku: vidno len to, koľko chýba, kým si ho všimne. */
    private void quiet(GuiGraphicsExtractor g, SupremeMenu.View v) {
        Ui.wrap(g, font, Ui.in(Ui.TITLE, tr("quiet")), Ui.LX0, Ui.TOP, PW, 0xFFF6E9C4, 3);
        Ui.wrap(g, font, tr("quiet.how", money(v.wealth), v.steady), Ui.LX0, Ui.TOP + 44, PW, S.inkSoft(), 5);
        Ui.text(g, font, tr("worth"), Ui.RX0, Ui.RTOP + 30, PW, S.inkSoft());
        Ui.big(g, font, money(v.worth), Ui.RX0, Ui.RTOP + 44, PW, S.accent());
        double k = v.wealth <= 0 ? 1 : Math.clamp(v.worth / (double) v.wealth, 0, 1);
        g.fill(Ui.RX0, Ui.RTOP + 70, Ui.RX1, Ui.RTOP + 75, Ui.OUTLINE);
        g.fill(Ui.RX0, Ui.RTOP + 70, Ui.RX0 + (int) (PW * k), Ui.RTOP + 75, S.accent());
        Ui.text(g, font, v.rich > 0 ? tr("quiet.days", v.rich, v.steady) : tr("quiet.part", String.format(Locale.ROOT, k < 0.1 ? "%.1f" : "%.0f", k * 100).replace('.', ',')), Ui.RX0, Ui.RTOP + 82, PW, S.ink());
    }

    private void aim(GuiGraphicsExtractor g, SupremeMenu.Aim a, int y, boolean runs) {
        Ui.text(g, font, tr("kind." + a.kind), Ui.RX0, y, PW, S.inkSoft());
        y += 13;
        Ui.wrap(g, font, Ui.in(Ui.BOLD, wish(a)), Ui.RX0, y, PW, 0xFFFFFFFF, 3);
        y += 36;
        if (runs) {
            g.fill(Ui.RX0, y, Ui.RX1, y + 5, Ui.OUTLINE);
            g.fill(Ui.RX0, y, Ui.RX0 + PW * a.percent / 100, y + 5, S.accent());
            Ui.text(g, font, tr("now", value(a.unit, a.now)), Ui.RX0, y + 8, PW, S.ink());
            Ui.textRight(g, font, tr("days", a.left).getString(), Ui.RX1, y + 8, S.ink());
            Ui.text(g, font, a.held > 0 ? tr("held", a.held, a.hold) : tr("hold", a.hold), Ui.RX0, y + 20, PW, a.held > 0 ? S.accent() : S.inkSoft());
        } else {
            Ui.text(g, font, tr("now", value(a.unit, a.from)), Ui.RX0, y, PW, S.ink());
            Ui.textRight(g, font, tr("days", a.days).getString(), Ui.RX1, y, S.ink());
            Ui.text(g, font, tr("hold", a.hold), Ui.RX0, y + 12, PW, S.inkSoft());
        }
        y += 34;
        for (int i = 0; i < a.terms.size(); i++) {
            Ui.text(g, font, tr("term." + a.terms.get(i)), Ui.RX0, y, PW, a.broken.get(i) ? Ui.RED : S.accent());
            y += 12;
        }
        y += 4;
        Ui.wrap(g, font, tr("way." + a.deed + ".1"), Ui.RX0, y, PW, S.inkSoft(), 2);
        Ui.wrap(g, font, tr("way." + a.deed + ".2"), Ui.RX0, y + 24, PW, S.inkSoft(), 2);
    }

    private void past(GuiGraphicsExtractor g, SupremeMenu.View v) {
        Ui.text(g, font, tr(v.past.isEmpty() ? "none" : "past"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.RTOP + 16;
        for (String[] p : v.past) {
            S.card(g, Ui.RX0, y, Ui.RX1, y + 24, false);
            Ui.text(g, font, tr("name." + p[0]).copy().append(p[1].isEmpty() ? Component.empty() : Component.literal(" · ").append(name(p[1]))), Ui.RX0 + 6, y + 3, PW - 12, S.ink());
            Ui.text(g, font, tr("end." + p[2]), Ui.RX0 + 6, y + 13, PW - 12, p[2].equals("done") ? S.accent() : S.inkSoft());
            y += 27;
        }
    }
}

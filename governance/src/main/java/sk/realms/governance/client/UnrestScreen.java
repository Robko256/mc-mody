package sk.realms.governance.client;

import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Agency;
import sk.realms.governance.core.Crisis;
import sk.realms.governance.core.House;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Nobles;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Unrest;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/** Stabilita štátu: krízy a prevraty, tajná služba, podsvetie a rody. Šance, ceny aj výsledky počíta server. */
public class UnrestScreen extends StateScreen {
    private static final int AGENCY = 1, MOB = 2, HOUSES = 3, ROWS = 4, HALF = 86, UPPER = Ui.ACTION_Y - 19;

    private @Nullable GovView seen;
    /** Výber v zozname, strana zoznamu, vybrané sprisahanie, cieľ úlohy, nový rozpočet služby; {@code rule} = zákon o šľachte. */
    private int row, page, scheme, target, funding = -1, option;
    private boolean rule;
    private String name = "";
    private @Nullable UiButton third, fourth;

    public UnrestScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.state == null) return;
        seen = now;
        funding = -1;
        refreshView();
    }

    // ------------------------------------------------------------------ rám

    @Override
    protected Skin skin() { return Skin.UNREST; }

    @Override
    protected List<Component> tabs() { return loaded() ? List.of(tr("tab.crisis"), tr("tab.agency"), tr("tab.mob"), tr("tab.houses")) : List.of(); }

    /** Štát platí z pokladnice, hráč za seba (sprisahanie, rod) zo svojho účtu. */
    @Override
    protected boolean stateMoney() { return tab() != HOUSES && view().keys; }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        row = page = scheme = target = 0;
        funding = -1;
        rule = false;
    }

    private @Nullable Crisis crisis() { return view().crisis == null ? null : Unrest.open(state()); }

    private GovView.@Nullable Scheme own() { return view().schemes.stream().filter(GovView.Scheme::mine).findFirst().orElse(null); }

    private List<GovView.Scheme> known() { return view().schemes.stream().filter(x -> !x.mine()).toList(); }

    private boolean plotter() { return !head() && view().me.citizen(); }

    private Agency.Mission mission() { return Agency.Mission.values()[Math.min(row, Agency.Mission.values().length - 1)]; }

    private GovView.@Nullable Band gang() { return at(view().gangs, row); }

    private @Nullable House house() { return at(state().houses, row); }

    private @Nullable House mine() { return state().houses.stream().filter(h -> h.player.equals(myId())).findFirst().orElse(null); }

    private boolean founding() { return row >= state().houses.size(); }

    private int funding() { return funding >= 0 ? funding : view().agency == null || !view().agency.on ? 0 : view().agency.funding; }

    private boolean changes() { return view().agency != null && funding() != (view().agency.on ? view().agency.funding : 0); }

    private String target() {
        Agency.Mission m = mission();
        if (m == Agency.Mission.SMEAR) {
            Party p = at(state().parties, target);
            return p == null ? "" : Integer.toString(p.id);
        }
        List<GovView.Land> lands = nations();
        return !m.abroad() || lands.isEmpty() ? "" : at(lands, target).key();
    }

    private List<GovView.Land> nations() { return view().lands.stream().filter(GovView.Land::nation).toList(); }

    private void select(int index) {
        pick(() -> {
            row = index;
            target = 0;
            rule = false;
        });
    }

    private UiButton half(boolean right, int y, Component text, UiButton.Kind kind, Runnable action) { return button(right ? RX0 + 90 : RX0, y, HALF, Ui.ACTION_H, text, kind, action); }

    @Override
    protected void widgets(int tab) {
        third = fourth = null;
        switchButtons();
        if (rule) {
            if (may()) main = primary(PW, tr(iDecide(Power.LAWS) ? "law.enact" : "law.propose"), () -> send(Action.LAW, Law.NOBILITY.ordinal() * 10 + option, ""));
            return;
        }
        switch (tab) {
            case 0 -> crisisButtons();
            case AGENCY -> {
                if (view().agency == null) return;
                if (changes()) main = primary(PW, tr(!view().agency.on ? "agency.found" : funding() == 0 ? "agency.close" : "agency.fund", money(view().agencyCost)), () -> send(Action.AGENCY, funding(), ""));
                else if (view().agency.on && view().agency.mission == null) main = primary(PW, tr("agency.send", money(view().costs.get(mission().ordinal()))), () -> send(Action.MISSION, mission().ordinal(), target()));
            }
            case MOB -> {
                GovView.Band x = gang();
                if (x == null) return;
                if (view().keys) main = half(false, Ui.ACTION_Y, tr("mob.raid"), UiButton.Kind.PRIMARY, () -> send(Action.RAID, x.id(), ""));
                if (view().me.citizen()) second = half(true, Ui.ACTION_Y, tr(x.mine() ? "mob.drop" : "mob.cover"), UiButton.Kind.SECONDARY, () -> send(Action.PATRON, x.id(), ""));
            }
            default -> houseButtons();
        }
    }

    private void crisisButtons() {
        Crisis c = crisis();
        if (row == 0) {
            if (c == null || !view().keys) return;
            boolean quit = c.want == Crisis.Want.POWER;
            main = half(false, UPPER, tr(quit ? "crisis.leave" : "crisis.accept"), quit ? UiButton.Kind.DANGER : UiButton.Kind.PRIMARY, () -> {
                if (quit) confirmed(() -> send(Action.ACCEPT, 0, ""));
                else send(Action.ACCEPT, 0, "");
            });
            fourth = half(true, UPPER, tr("crisis.crush"), UiButton.Kind.DANGER, () -> send(Action.CRUSH, 0, ""));
            if (c.kind == Crisis.Kind.COUP) return;
            second = half(false, Ui.ACTION_Y, tr("crisis.talk"), UiButton.Kind.SECONDARY, () -> send(Action.TALK, 0, ""));
            third = half(true, Ui.ACTION_Y, tr("crisis.pay"), UiButton.Kind.SECONDARY, () -> send(Action.APPEASE, 0, ""));
            return;
        }
        if (plotter()) {
            amountBox(RX0, 160, PW, 7);
            main = half(false, Ui.ACTION_Y, tr("plot.rally"), UiButton.Kind.PRIMARY, () -> send(Action.RALLY, (int) amount(), ""));
            second = half(true, Ui.ACTION_Y, tr(confirm ? "sure" : "plot.launch"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.LAUNCH, 0, "")));
        } else if (view().keys && !known().isEmpty()) main = primary(PW, tr("plot.arrest"), () -> send(Action.ARREST, at(known(), scheme).id(), ""));
    }

    private void houseButtons() {
        House own = mine(), h = house();
        if (founding()) {
            if (own != null || !view().me.citizen()) return;
            field(RX0, 160, PW, House.MAX_NAME, name, text("house.hint"), s -> name = s);
            main = primary(PW, tr("house.found", money(view().houseCost)), () -> send(Action.HOUSE, 0, name));
            return;
        }
        if (h == null) return;
        if (h == own) {
            amountBox(RX0, 160, PW, 7);
            main = half(false, Ui.ACTION_Y, tr("house.feast"), UiButton.Kind.PRIMARY, () -> send(Action.FEAST, (int) amount(), ""));
            boolean back = state().headPerson != null && state().reign == h.id;
            if (head() || back) second = half(true, Ui.ACTION_Y, tr(back ? "house.back" : "house.hand"), UiButton.Kind.SECONDARY, () -> send(Action.HAND_OVER, 0, ""));
            return;
        }
        if (head()) {
            main = half(false, Ui.ACTION_Y, tr("house.up"), UiButton.Kind.PRIMARY, () -> send(Action.TITLE, h.id, "up"));
            third = half(true, Ui.ACTION_Y, tr("house.down"), UiButton.Kind.DANGER, () -> send(Action.TITLE, h.id, "down"));
        }
        if (own != null) second = button(RX0, head() ? UPPER : Ui.ACTION_Y, PW, Ui.ACTION_H, tr("house.wed"), UiButton.Kind.SECONDARY, () -> send(Action.WED, h.id, ""));
    }

    @Override
    protected void refresh() {
        if (!loaded()) return;
        long v = amount();
        if (rule) {
            if (main != null) main.active = state().law(Law.NOBILITY) != option && open(Law.NOBILITY) == null;
            return;
        }
        switch (tab()) {
            case 0 -> {
                GovView.Calm x = view().crisis;
                if (row == 0 && main != null && x != null) {
                    Crisis c = crisis();
                    if (c.want == Crisis.Want.POWER) main.setMessage(tr(confirm ? "sure" : "crisis.leave"));
                    main.active = c.motion == 0;
                    fourth.active = !x.crushed();
                    if (second != null) second.active = x.talkWait() == 0;
                    if (third != null) third.active = x.payWait() == 0 && x.pay() <= view().treasury;
                } else if (row == 1 && second != null) {
                    main.active = v > 0 && v <= view().funds && view().me.officeBan == 0;
                    second.setMessage(tr(confirm ? "sure" : "plot.launch"));
                    second.active = own() != null && crisis() == null;
                }
            }
            case AGENCY -> {
                if (main == null) return;
                if (changes()) main.active = view().agency.on || view().agencyCost <= view().treasury;
                else main.active = view().costs.get(mission().ordinal()) <= view().treasury && (mission() == Agency.Mission.PLOTS || mission() == Agency.Mission.GANGS || !target().isEmpty());
            }
            case MOB -> {
                GovView.Band x = gang();
                if (main != null) main.active = x.raidWait() == 0 && x.raidCost() <= view().treasury;
                if (second != null) second.active = x.mine() || x.patronCost() <= view().funds;
            }
            default -> {
                House own = mine(), h = house();
                if (founding()) {
                    if (main != null) main.active = name.strip().length() > 1 && view().houseCost <= view().funds;
                } else if (h == own && own != null) {
                    main.active = v > 0 && v <= view().funds;
                    if (second != null && head()) second.active = h.heir() != null;
                } else if (h != null) {
                    if (main != null) main.active = raise(h) == null;
                    if (third != null) third.active = h.title != House.Title.NONE;
                    if (second != null) second.active = own.bond == 0 && h.bond == 0 && Nobles.willing(own, h);
                }
            }
        }
    }

    /** Prečo rod teraz nemôže dostať vyšší titul; {@code null} = môže. */
    private @Nullable Component raise(House h) {
        int next = h.title.ordinal() + 1;
        if (state().law(Law.NOBILITY) == 0) return tr("house.no_law");
        if (next >= House.Title.values().length) return tr("house.top");
        if (h.prestige < Nobles.needed(next)) return tr("house.needs", text("title." + key(House.Title.values()[next])), Nobles.needed(next));
        long wait = state().titled == 0 ? 0 : state().titled + 7 - view().day;
        return wait > 0 ? tr("house.wait", in(wait)) : null;
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        switch (tab) {
            case 0 -> crises(g);
            case AGENCY -> agency(g);
            case MOB -> mob(g);
            default -> houses(g);
        }
    }

    private int meter(GuiGraphicsExtractor g, String label, int percent, int color, int x, int y) {
        label(g, Component.literal(label), x, y);
        Ui.bar(g, x, y + 11, PW - 34, 9, Math.min(100, percent) / 100.0, color);
        Ui.boldRight(g, font, percent + " %", x + PW, y + 11, Ui.INK);
        return y + 25;
    }

    // ------------------------------------------------------------------ krízy a prevraty

    private void crises(GuiGraphicsExtractor g) {
        State s = state();
        int y = meter(g, text("unrest"), s.unrest, colour(100 - s.unrest), LX0, Ui.TOP);
        // Značka, od ktorej hrozí kríza.
        g.fill(LX0 + (PW - 34) * Unrest.CRISIS / 100, Ui.TOP + 9, LX0 + (PW - 34) * Unrest.CRISIS / 100 + 1, Ui.TOP + 22, Ui.INK);
        for (Map.Entry<String, Integer> e : s.unrestWhy.entrySet()) {
            if (e.getValue() == 0) continue;
            left(g, tr("unrest." + e.getKey()), (e.getValue() > 0 ? "+" : "−") + Math.abs(e.getValue()) + " %", y, e.getValue() > 0 ? Ui.RED : Ui.GREEN);
            y += 11;
        }
        Crisis c = crisis();
        int plots = view().schemes.size();
        one(g, 172, c == null ? text("crisis.none") : text("crisis." + key(c.kind)), c == null ? "" : c.strength + " %", Ui.RED, row == 0, () -> select(0));
        one(g, 185, text("plots"), plots == 0 ? text("plots.none") : Integer.toString(plots), plots == 0 ? Ui.INK_SOFT : Ui.RED, row == 1, () -> select(1));
        if (row == 1) plots(g);
        else if (c == null) calm(g);
        else crisis(g, c, view().crisis);
    }

    private void calm(GuiGraphicsExtractor g) {
        State s = state();
        int y = para(g, tr("calm.text", Unrest.CRISIS), title(g, text("calm"), Ui.RTOP), 6) + 6;
        line(g, text("plot.defence"), view().defence + " %", y);
        if (s.crises.isEmpty()) return;
        label(g, tr("crisis.past"), RX0, y += 20);
        for (int i = s.crises.size() - 1; i >= Math.max(0, s.crises.size() - 6); i--) {
            Crisis c = s.crises.get(i);
            line(g, text("crisis.day", c.day, text("crisis." + key(c.kind))), text("crisis.status." + key(c.status)), y += 12);
        }
    }

    private void crisis(GuiGraphicsExtractor g, Crisis c, GovView.Calm x) {
        int y = para(g, tr("crisis." + key(c.kind) + ".text"), title(g, text("crisis." + key(c.kind)), Ui.RTOP), 3) + 4;
        line(g, text("crisis.leader"), c.leader, y);
        y = meter(g, text("crisis.strength"), c.strength, Ui.RED, RX0, y + 14);
        if (c.kind == Crisis.Kind.COUP) {
            y = meter(g, text("plot.defence"), view().defence, Ui.GREEN, RX0, y);
            line(g, text("crisis.chance.crush"), x.crush() + " %", y);
            para(g, tr(view().keys ? "crisis.coup.do" : "crisis.watch"), y + 14, 2);
            return;
        }
        y = para(g, demand(c), y, 2) + 3;
        if (x.stopped() > 0) right(g, tr("crisis.stopped"), "−" + x.stopped() + " %", y, Ui.RED);
        y += x.stopped() > 0 ? 11 : 0;
        if (c.motion != 0) {
            para(g, tr("crisis.voting"), y, 2);
            return;
        }
        if (!view().keys) {
            para(g, tr("crisis.watch"), y + 4, 3);
            return;
        }
        line(g, text("crisis.chance.talk"), x.talkWait() > 0 ? in(x.talkWait()) : x.talk() + " %", y);
        line(g, text("crisis.chance.pay"), x.payWait() > 0 ? in(x.payWait()) : money(x.pay()), y + 11);
        line(g, text("crisis.chance.crush"), x.crush() + " %", y + 22);
    }

    private Component demand(Crisis c) {
        return switch (c.want) {
            case TAX -> tr("want.tax", text("tax." + key(c.tax)), c.option);
            case LAW -> tr("want.law", text("law." + key(c.law)), text("law." + key(c.law) + "." + c.option));
            case BUDGET -> tr("want.budget", c.option);
            case ELECTION -> tr("want.election");
            case POWER -> tr("want.power");
        };
    }

    private void plots(GuiGraphicsExtractor g) {
        GovView.Scheme own = own();
        int y = title(g, text("plots"), Ui.RTOP);
        if (plotter()) {
            y = para(g, tr("plot.text"), y, 4) + 4;
            y = meter(g, text("plot.support"), own == null ? 0 : own.support(), Ui.RED, RX0, y);
            y = meter(g, text("plot.defence"), view().defence, Ui.GREEN, RX0, y);
            line(g, text("plot.trace"), (own == null ? 0 : own.trace()) + " %", y);
            label(g, tr("plot.amount"), RX0, 149);
            line(g, text("plot.gain"), "+" + (amount() == 0 ? 0 : Unrest.backing(state(), amount(), view().plotUnit)) + " %", 181);
            return;
        }
        y = para(g, tr(view().keys ? "plot.state" : "plot.outside"), y, 5) + 6;
        line(g, text("plot.defence"), view().defence + " %", y);
        y += 18;
        List<GovView.Scheme> all = known();
        for (int i = 0; i < Math.min(4, all.size()); i++) {
            GovView.Scheme x = all.get(i);
            int index = i;
            row(g, RX0 - 2, y - 1, PW + 4, 24, i == scheme, () -> pick(() -> scheme = index));
            Ui.bold(g, font, Component.literal(x.leader()), RX0, y, PW - 40, Ui.INK);
            Ui.boldRight(g, font, x.support() + " %", RX1, y, Ui.RED);
            Ui.text(g, font, x.house().isEmpty() ? text("plot.alone") : text("plot.house", x.house()), RX0, y + 11, PW, Ui.INK_SOFT);
            y += 26;
        }
    }

    // ------------------------------------------------------------------ tajná služba

    private void agency(GuiGraphicsExtractor g) {
        Agency a = view().agency;
        if (a == null) {
            Ui.wrap(g, font, tr("agency.secret"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 8);
            para(g, tr("agency.text"), title(g, text("tab.agency"), Ui.RTOP), 8);
            return;
        }
        label(g, tr("agency.funding", funding()), LX0, Ui.TOP);
        scale(g, LX0, Ui.TOP + 12, 1, funding(), a.on ? a.funding : 0, true, 0xFF7FA6DC, v -> pick(() -> funding = v));
        if (!a.on) {
            Ui.wrap(g, font, tr("agency.none"), LX0, Ui.TOP + 32, PW, Ui.INK_SOFT, 8);
            para(g, tr("agency.text"), title(g, text("tab.agency"), Ui.RTOP), 8);
            return;
        }
        int y = meter(g, text("agency.level"), a.level, 0xFF7FA6DC, LX0, Ui.TOP + 29);
        if (a.chief != null) left(g, tr("agency.chief"), a.chief.name + ", " + a.chief.skill + " %", y, Ui.INK);
        label(g, tr("agency.missions"), LX0, y + 15);
        y += 27;
        for (Agency.Mission m : Agency.Mission.values()) {
            one(g, y, text("mission." + key(m)), view().chances.get(m.ordinal()) + " %", colour(view().chances.get(m.ordinal())), mission() == m, () -> select(m.ordinal()));
            y += 12;
        }
        Agency.Mission m = mission();
        y = para(g, tr("mission." + key(m) + ".text"), title(g, text("mission." + key(m)), Ui.RTOP), 4) + 5;
        line(g, text("mission.chance"), view().chances.get(m.ordinal()) + " %", y);
        line(g, text("mission.days"), days(m.days), y + 12);
        y += 28;
        if (a.mission != null) y = para(g, tr("mission.running", text("mission." + key(a.mission)), in(a.ends - view().day)), y, 3) + 6;
        else if (m == Agency.Mission.SMEAR) {
            label(g, tr("mission.party"), RX0, y);
            y += 12;
            if (state().parties.isEmpty()) y = para(g, tr("mission.no_party"), y, 2);
            for (int i = 0; i < Math.min(6, state().parties.size()); i++) {
                Party p = state().parties.get(i);
                int index = i;
                check(g, RX0, y, PW, Component.literal(p.name), target == i, () -> keep(() -> target = index));
                y += 12;
            }
        } else if (m.abroad()) {
            label(g, tr("mission.land"), RX0, y);
            y += 12;
            List<GovView.Land> all = nations();
            for (int i = 0; i < all.size(); i++) {
                int index = i;
                check(g, RX0, y, PW, Component.literal(land(all.get(i).name())), target == i, () -> keep(() -> target = index));
                y += 12;
            }
        }
        if (a.reports.isEmpty() || y > 152) return;
        label(g, tr("agency.reports"), RX0, y += 4);
        y += 12;
        for (int i = a.reports.size() - 1; i >= 0 && y < 170; i--) {
            State.Entry e = a.reports.get(i);
            y = para(g, tr("report." + e.key(), e.args().stream().map(StateScreen::land).toArray()), y, 2) + 3;
        }
    }

    // ------------------------------------------------------------------ podsvetie

    private void mob(GuiGraphicsExtractor g) {
        int y = Ui.TOP;
        List<GovView.Band> all = view().gangs;
        for (int i = 0; i < all.size(); i++) {
            GovView.Band x = all.get(i);
            int index = i;
            two(g, y, x.name(), text("gang." + key(x.kind())), x.strength() + " %", x.mine() ? text("mob.yours") : "", colour(100 - x.strength()), Ui.STAMP, row == i, () -> select(index));
            y += 28;
        }
        Ui.wrap(g, font, tr("mob.text"), LX0, y + 6, PW, Ui.INK_SOFT, 5);
        GovView.Band x = gang();
        if (x == null) return;
        y = para(g, tr("gang." + key(x.kind()) + ".text"), title(g, x.name(), Ui.RTOP), 4) + 5;
        y = meter(g, text("mob.strength"), x.strength(), Ui.RED, RX0, y);
        line(g, text("mob.weekly"), money(x.weekly()), y);
        line(g, text("mob.taken"), money(x.taken()), y + 12);
        y += 30;
        if (view().keys) {
            line(g, text("mob.chance"), x.raidWait() > 0 ? in(x.raidWait()) : x.raidChance() + " %", y);
            line(g, text("mob.raid_cost"), money(x.raidCost()), y + 12);
            y += 24;
        }
        if (!view().me.citizen()) return;
        line(g, text(x.mine() ? "mob.share" : "mob.cover_cost"), x.mine() ? "50 %" : money(x.patronCost()), y);
        if (y < 165) para(g, tr(x.mine() ? "mob.mine" : "mob.risk"), y + 14, 2);
    }

    // ------------------------------------------------------------------ rody

    private void houses(GuiGraphicsExtractor g) {
        State s = state();
        int count = s.houses.size(), y = Ui.TOP, p = pager(g, page, count, ROWS, 158, n -> pick(() -> page = n));
        for (int i = p * ROWS; i < Math.min(count, (p + 1) * ROWS); i++) {
            House h = s.houses.get(i);
            int index = i;
            two(g, y, h.name, h.title == House.Title.NONE ? text("title.none") : text("title." + key(h.title)), text("house.prestige.short", h.prestige), text("house.loyalty.short", h.loyalty),
                    Ui.INK, h.loyalty < 38 ? Ui.RED : Ui.INK_SOFT, !rule && row == i, () -> select(index));
            y += 26;
        }
        House own = mine();
        one(g, 171, own == null ? text("house.new") : text("house.own", own.name), "", Ui.INK, !rule && founding(), () -> select(own == null ? count : s.houses.indexOf(own)));
        one(g, 184, text("law.nobility"), text("law.nobility." + s.law(Law.NOBILITY)), Ui.STAMP, rule, () -> pick(() -> {
            rule = true;
            option = s.law(Law.NOBILITY);
        }));
        if (rule) {
            rule(g, Law.NOBILITY, option, v -> pick(() -> option = v));
            return;
        }
        House h = house();
        if (founding()) {
            para(g, tr(view().me.citizen() ? "house.found.text" : "refusal.not_citizen"), title(g, text("house.new"), Ui.RTOP), 9);
            if (view().me.citizen()) label(g, tr("house.name"), RX0, 149);
            return;
        }
        if (h == null) return;
        y = title(g, text("house.title", h.name), Ui.RTOP);
        line(g, text("house.leader"), h.leader.name + ", " + h.age, y);
        line(g, text("house.rank"), text("title." + key(h.title)), y += 12);
        line(g, text("house.prestige"), h.prestige + " %", y += 12);
        right(g, tr("house.loyalty"), h.loyalty + " %", y += 12, h.loyalty < 38 ? Ui.RED : Ui.INK);
        House rival = s.house(h.rival), bond = s.house(h.bond);
        if (rival != null) line(g, text("house.rival"), rival.name, y += 12);
        if (bond != null) line(g, text("house.bond"), bond.name, y += 12);
        label(g, tr("house.heirs"), RX0, y += 15);
        if (h.heirs.isEmpty()) Ui.text(g, font, tr("house.no_heirs"), RX0, y += 11, PW, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(h == own ? 2 : 3, h.heirs.size()); i++) line(g, h.heirs.get(i).name, text("years", h.heirs.get(i).age), y += 11);
        if (h == own) {
            label(g, tr("house.feast.amount"), RX0, 149);
            line(g, text("house.feast.gain"), "+" + (amount() == 0 ? 0 : Nobles.fame(amount(), view().feastUnit)) + " %", 181);
        } else if (head() && raise(h) != null) para(g, raise(h), own == null ? 172 : 160, 2);
    }

    // ------------------------------------------------------------------ snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int row, int target, int funding, int law, String name) {
        this.row = row;
        this.target = target;
        this.funding = funding;
        this.name = name;
        rule = law >= 0;
        if (rule) option = law;
        changed();
    }
}

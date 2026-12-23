package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.League;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Treaty;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;
import sk.realms.governance.net.GovView.Land;
import sk.realms.governance.net.GovView.Pact;
import sk.realms.governance.net.GovView.Share;

/** Svet: susedné krajiny a clá, zmluvy, medzinárodný spolok a majetok štátu. */
public class WorldScreen extends StateScreen {
    private static final int LANDS = 0, TREATIES = 1, LEAGUE = 2, PROPERTY = 3, ROWS = 4, SHARES = 5;
    /** Položka „dar“ za tromi zmluvami. */
    private static final int GIFT = Treaty.Kind.values().length;

    private @Nullable GovView seen;
    private int land, duty = -1, pact, page, row, level = -1, fee, rate = 1, term = 1, refund = 2;
    /** Majetok: 0 = akcie, 1 = fond, 2 = dlhopisy. */
    private int part;
    private String name = "";

    public WorldScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.state == null) return;
        seen = now;
        refreshView();
    }

    @Override
    protected Skin skin() { return Skin.WORLD; }

    @Override
    protected List<Component> tabs() { return loaded() ? List.of(tr("tab.lands"), tr("tab.treaties"), tr("tab.league"), tr("tab.property")) : List.of(); }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        page = row = 0;
        duty = level = -1;
    }

    private @Nullable Land chosen() { return at(view().lands, land); }

    private Pact pact(Land l) { return l.pacts().get(Treaty.Kind.values()[pact].name()); }

    private @Nullable Share share() { return at(view().shares, row); }

    private int duty() { return duty >= 0 ? duty : state().duty(chosen().key()); }

    private boolean spends() { return iDecide(Power.BUDGET); }

    private Component propose(Power p, String key) { return tr((iDecide(p) ? "now." : "propose.") + key); }

    // ------------------------------------------------------------------ tlačidlá

    private void pair(UiButton a, @Nullable UiButton b) {
        main = a;
        second = b;
    }

    @Override
    protected void widgets(int tab) {
        Land l = chosen();
        switch (tab) {
            case LANDS -> {
                switchButtons();
                if (l == null || !may()) return;
                boolean on = state().embargo.contains(l.key());
                UiButton close = button(RX0 + (l.nation() ? 90 : 0), Ui.ACTION_Y, l.nation() ? 86 : PW, Ui.ACTION_H, tr(on ? "embargo.off" : confirm ? "sure" : "embargo.on"), on ? UiButton.Kind.SECONDARY : UiButton.Kind.DANGER, () -> {
                    if (on) send(Action.EMBARGO, 0, l.key());
                    else confirmed(() -> send(Action.EMBARGO, 1, l.key()));
                });
                if (l.nation()) pair(button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, propose(Power.TAXES, "duty"), UiButton.Kind.PRIMARY, () -> send(Action.DUTY, duty(), l.key())), close);
                else second = close;
            }
            case TREATIES -> {
                if (l == null) return;
                if (pact == GIFT) {
                    if (!spends()) return;
                    amountBox(RX0, 110, PW, 7);
                    main = primary(PW, tr("gift.send"), () -> send(Action.GIFT, (int) amount(), l.key()));
                    return;
                }
                if (!may()) return;
                String text = l.key() + "," + Treaty.Kind.values()[pact].name();
                Pact p = pact(l);
                if (!p.active()) main = primary(PW, propose(Power.TREATIES, "treaty"), () -> send(Action.TREATY, 1, text));
                else pair(button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("treaty.notice"), UiButton.Kind.SECONDARY, () -> send(Action.TREATY, 0, text)),
                        button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr(confirm ? "sure" : "treaty.break"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.TREATY, 2, text))));
            }
            case LEAGUE -> {
                League own = view().league;
                if (!may()) return;
                if (own == null) {
                    field(RX0, 110, PW, League.MAX_NAME, name, text("league.hint"), v -> name = v);
                    main = primary(PW, propose(Power.TREATIES, "league"), () -> send(Action.LEAGUE, Motion.FOUND, name));
                    return;
                }
                if (row > 0) {
                    Land x = outside().get(row - 1);
                    main = primary(PW, tr("league.invite"), () -> send(Action.LEAGUE, Motion.INVITE, x.key()));
                    return;
                }
                pair(button(RX0, Ui.ACTION_Y, 114, Ui.ACTION_H, propose(Power.TREATIES, "rules"), UiButton.Kind.PRIMARY, () -> send(Action.LEAGUE, Motion.RULES + 100 * level() + (level() == 0 ? 0 : fee), "")),
                        button(RX0 + 118, Ui.ACTION_Y, 58, Ui.ACTION_H, tr(confirm ? "sure" : "league.leave"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.LEAGUE, Motion.LEAVE, ""))));
            }
            default -> {
                for (int i = 0; i < 3; i++) {
                    int value = i;
                    button(LX0 + i * 59, Ui.ACTION_Y, i == 2 ? PW - 118 : 57, Ui.ACTION_H, tr("property." + i), part == i ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> pick(() -> {
                        part = value;
                        row = page = 0;
                    }));
                }
                if (view().shares.isEmpty() || !spends()) return;
                if (part == 0) {
                    Share x = share();
                    amountBox(RX0, 104, PW, 4);
                    pair(button(RX0, 126, 86, Ui.ACTION_H, tr("share.buy"), UiButton.Kind.PRIMARY, () -> send(Action.SHARES, (int) amount(), x.id())),
                            button(RX0 + 90, 126, 86, Ui.ACTION_H, tr("share.sell"), UiButton.Kind.SECONDARY, () -> send(Action.SHARES, -(int) amount(), x.id())));
                    if (x.npc() && x.rest() > 0) button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(confirm ? "sure" : "seize.do"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.SEIZE, refund * 50, x.id())))
                            .active = view().seizeWait == 0 && x.rest() * refund / 2 <= view().treasury;
                } else if (part == 1) {
                    String id = view().trusts.get(Math.min(row, view().trusts.size() - 1)).id();
                    amountBox(RX0, 126, PW, 7);
                    pair(button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("trust.in"), UiButton.Kind.PRIMARY, () -> send(Action.TRUST, (int) amount(), id)),
                            button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("trust.out"), UiButton.Kind.SECONDARY, () -> send(Action.TRUST, -(int) amount(), id)));
                } else {
                    amountBox(RX0, 66, PW, 7);
                    main = primary(PW, tr("bond.issue"), () -> send(Action.BOND, (int) amount(), BondBook.RATES[rate] + "," + BondBook.DAYS[term]));
                }
            }
        }
    }

    private int level() { return level >= 0 ? level : view().league.level; }

    /** Krajiny, ktoré sa dajú pozvať do spolku. */
    private List<Land> outside() { return view().lands.stream().filter(l -> l.league().isEmpty()).toList(); }

    @Override
    protected void refresh() {
        if (!loaded()) return;
        long v = amount();
        Land l = chosen();
        switch (tab()) {
            case LANDS -> {
                if (main != null) main.active = duty() != state().duty(l.key());
                if (second != null) second.setMessage(tr(state().embargo.contains(l.key()) ? "embargo.off" : confirm ? "sure" : "embargo.on"));
            }
            case TREATIES -> {
                if (main == null) return;
                if (pact == GIFT) main.active = v > 0 && v <= view().treasury;
                else if (pact(l).active()) {
                    main.active = pact(l).ends() < 0;
                    second.setMessage(tr(confirm ? "sure" : "treaty.break"));
                } else main.active = !pact(l).offered() && open(l) == null;
            }
            case LEAGUE -> {
                if (main == null) return;
                if (view().league == null) main.active = name.strip().length() > 1;
                else if (row > 0) main.active = !view().league.invited.contains(outside().get(row - 1).key());
                else {
                    main.active = level() != view().league.level || level() > 0 && fee != view().league.fee;
                    second.setMessage(tr(confirm ? "sure" : "league.leave"));
                }
            }
            default -> {
                if (main == null) return;
                if (part == 0) {
                    main.active = v > 0 && v <= share().free() && cost(v) <= view().treasury;
                    second.active = v > 0 && v <= share().own();
                } else if (part == 1) {
                    main.active = v >= 10 && v <= view().treasury;
                    second.active = v > 0 && v <= view().trusts.get(Math.min(row, view().trusts.size() - 1)).value();
                } else main.active = v > 0;
            }
        }
    }

    private long cost(long n) { return share() == null ? 0 : n * share().price() / 100; }

    private @Nullable Motion open(Land l) {
        Treaty.Kind k = Treaty.Kind.values()[pact];
        return state().motions.stream().filter(m -> m.status == Motion.Status.OPEN && m.treaty == k && m.other.equals(l.key())).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        if (view().lands.isEmpty()) return;
        switch (tab) {
            case LANDS -> lands(g);
            case TREATIES -> treaties(g);
            case LEAGUE -> league(g);
            default -> {
                if (view().shares.isEmpty()) Ui.wrap(g, font, tr("property.no_city"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 6);
                else if (part == 0) shares(g);
                else if (part == 1) trust(g);
                else bonds(g);
            }
        }
    }

    private void bar(GuiGraphicsExtractor g, int x, int y, int w, int value) {
        Ui.bar(g, x, y, w - 34, 9, value / 100.0, colour(value));
        Ui.boldRight(g, font, value + " %", x + w, y, Ui.INK);
    }

    private void lands(GuiGraphicsExtractor g) {
        List<Land> all = view().lands;
        int y = Ui.TOP, p = pager(g, page, all.size(), 3, 186, n -> pick(() -> page = n));
        for (int i = p * 3; i < Math.min(all.size(), (p + 1) * 3); i++) {
            Land l = all.get(i);
            int index = i;
            row(g, LX0 - 2, y - 2, PW + 4, 41, i == land, () -> pick(() -> {
                land = index;
                duty = -1;
            }));
            GovScreen.flag(g, Flag.parse(l.flag()), LX0, y, 1);
            Ui.bold(g, font, Component.literal(land(l.name())), LX0 + 42, y, PW - 42, Ui.INK);
            Ui.text(g, font, text("form." + key(l.form())), LX0 + 42, y + 11, PW - 42, Ui.INK_SOFT);
            bar(g, LX0 + 42, y + 24, PW - 42, l.relation());
            y += 44;
        }
        Land l = chosen();
        y = title(g, land(l.name()), Ui.RTOP);
        line(g, text("land.ruler"), l.ruler(), y);
        label(g, tr("land.relation", l.relation()), RX0, y += 15);
        y = reasons(g, l.why(), y + 11, 5);
        if (l.closed()) y = para(g, tr("land.closed"), y + 2, 2);
        if (!l.nation()) {
            para(g, tr("land.player"), y + 6, 4);
            return;
        }
        y = 134;
        Ui.rule(g, RX0, RX1, y - 4);
        line(g, text("land.their_duty"), l.dutyOut() + " %", y);
        line(g, text("land.our_duty", state().duty(l.key())), duty() + " %", y + 12);
        scale(g, RX0, y + 25, Diplomacy.STEP, duty(), state().duty(l.key()), may(), 0xFF1F4E5F, v -> pick(() -> duty = v));
        boolean free = l.dutyOut() == 0 && l.dutyIn() == 0 && state().duty(l.key()) > 0 || l.pacts().get(Treaty.Kind.TRADE.name()).active();
        para(g, tr(!may() ? "refusal." + key(view().propose) : free ? "land.free" : "land.duty_text"), y + 40, 2);
    }

    /** Dôvody so znamienkom; najsilnejšie prvé. */
    private int reasons(GuiGraphicsExtractor g, Map<String, Integer> why, int y, int max) {
        List<Map.Entry<String, Integer>> all = new ArrayList<>(why.entrySet());
        all.removeIf(e -> e.getValue() == 0);
        all.sort(java.util.Comparator.comparingInt(e -> -Math.abs(e.getValue())));
        for (var e : all.subList(0, Math.min(max, all.size()))) {
            int v = e.getValue();
            right(g, tr("tie." + e.getKey()), (v > 0 ? "+" : "−") + Math.abs(v), y, v > 0 ? Ui.GREEN : Ui.RED);
            y += 11;
        }
        return y;
    }

    private void treaties(GuiGraphicsExtractor g) {
        List<Land> all = view().lands;
        int y = Ui.TOP, n = Math.min(ROWS, all.size());
        label(g, tr("treaty.with"), LX0, y);
        y += 12;
        for (int i = 0; i < n; i++) {
            int index = i;
            one(g, y, land(all.get(i).name()), all.get(i).relation() + " %", Ui.INK, i == land, () -> pick(() -> land = index));
            y += 13;
        }
        Land l = chosen();
        label(g, tr("treaty.what"), LX0, y += 8);
        y += 12;
        for (int i = 0; i <= GIFT; i++) {
            int index = i;
            Pact p = i == GIFT ? null : l.pacts().get(Treaty.Kind.values()[i].name());
            String now = p == null ? "" : p.active() ? p.ends() >= 0 ? in(p.ends()) : text("treaty.active") : p.offered() ? text("treaty.offered") : "–";
            one(g, y, i == GIFT ? text("gift") : text("treaty." + key(Treaty.Kind.values()[i])), now, p != null && p.active() ? p.ends() >= 0 ? Ui.RED : Ui.GREEN : Ui.INK_SOFT, i == pact, () -> pick(() -> pact = index));
            y += 13;
        }
        if (pact == GIFT) {
            y = para(g, tr("gift.text"), title(g, text("gift"), Ui.RTOP), 4);
            if (!spends()) {
                para(g, tr("contract.no", holder(state().constitution, state().constitution.holder(Power.BUDGET))), y + 8, 4);
                return;
            }
            label(g, tr("gift.amount"), RX0, 98);
            right(g, tr("gift.effect"), "+" + Diplomacy.favour(amount()), 134, amount() > 0 ? Ui.GREEN : Ui.INK);
            return;
        }
        Treaty.Kind k = Treaty.Kind.values()[pact];
        Pact p = pact(l);
        y = para(g, tr("treaty." + key(k) + ".text"), title(g, text("treaty." + key(k)), Ui.RTOP), 4) + 6;
        if (p.active()) {
            para(g, p.ends() >= 0 ? tr("treaty.ending", in(p.ends())) : tr("treaty.holds"), y, 6);
            return;
        }
        if (p.offered() || open(l) != null) {
            note(g, open(l), Power.TREATIES, y);
            if (open(l) == null) para(g, tr("treaty.waits"), y + 26, 3);
            return;
        }
        if (l.nation()) y = will(g, p.wants(), y);
        note(g, null, Power.TREATIES, Math.max(y + 4, 170));
    }

    /** Odhad, či cudzia krajina súhlasí, a prečo. */
    private int will(GuiGraphicsExtractor g, Map<String, Integer> wants, int y) {
        int sum = Diplomacy.sum(wants);
        label(g, tr("treaty.will"), RX0, y);
        Ui.bar(g, RX0, y + 11, PW - 34, 9, sum / 100.0, sum >= 50 ? 0xFF4E8A3A : 0xFF9B2C1F);
        g.fill(RX0 + (PW - 34) / 2, y + 9, RX0 + (PW - 34) / 2 + 1, y + 22, Ui.INK);
        Ui.boldRight(g, font, sum + " %", RX1, y + 11, Ui.INK);
        return reasons(g, wants, y + 26, 5);
    }

    private void league(GuiGraphicsExtractor g) {
        League own = view().league;
        int y = Ui.TOP;
        if (own == null) {
            Ui.wrap(g, font, tr("league.none"), LX0, y, PW, Ui.INK_SOFT, 7);
            for (int i = 0; i < League.LEVELS; i++) {
                Ui.bold(g, font, tr("league.level." + i), LX0, 122 + i * 25, PW, Ui.INK);
                Ui.text(g, font, tr("league.short." + i), LX0, 133 + i * 25, PW, Ui.INK_SOFT);
            }
            y = para(g, tr("league.found"), title(g, text("tab.league"), Ui.RTOP), 5);
            if (may()) label(g, tr("league.name"), RX0, 98);
            note(g, state().open(Motion.Kind.LEAGUE), Power.TREATIES, 140);
            return;
        }
        one(g, y, own.name, text("league.level." + own.level), Ui.STAMP, row == 0, () -> pick(() -> row = 0));
        label(g, tr("league.members", own.members.size()), LX0, y += 20);
        for (String m : own.members) {
            if (y > 118) break;
            Ui.text(g, font, m.equals(Diplomacy.key(state())) ? state().name : landOf(m), LX0, y += 12, PW, Ui.INK);
        }
        label(g, tr("league.outside"), LX0, y += 22);
        y += 12;
        List<Land> out = outside();
        if (out.isEmpty()) Ui.text(g, font, tr("league.all"), LX0, y, PW, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(4, out.size()); i++) {
            Land l = out.get(i);
            int index = i + 1;
            one(g, y, land(l.name()), own.invited.contains(l.key()) ? text("treaty.offered") : l.relation() + " %", Ui.INK_SOFT, row == index, () -> pick(() -> row = index));
            y += 13;
        }
        if (row > out.size()) row = 0;
        if (row > 0) {
            Land l = out.get(row - 1);
            y = para(g, tr("league.invite.text", own.name), title(g, land(l.name()), Ui.RTOP), 3) + 8;
            if (l.nation()) will(g, l.joins(), y);
            return;
        }
        y = title(g, own.name, Ui.RTOP);
        for (int i = 0; i < League.LEVELS; i++) {
            int value = i;
            if (may()) check(g, RX0, y, PW, tr("league.level." + i), level() == i, () -> pick(() -> {
                level = value;
                fee = value == view().league.level ? view().league.fee : 5;
            }));
            else Ui.text(g, font, tr("league.level." + i), RX0 + 12, y, PW - 12, own.level == i ? Ui.INK : Ui.INK_DISABLED);
            y += 13;
        }
        y = para(g, tr("league.level." + level() + ".text"), y + 4, 4) + 6;
        if (level() > 0) {
            label(g, tr("league.fee", fee), RX0, y);
            scale(g, RX0, y + 12, 1, fee, own.fee, may(), 0xFF1F4E5F, v -> pick(() -> fee = v));
            y += 32;
        }
        Motion m = state().open(Motion.Kind.LEAGUE);
        if (m != null) note(g, m, Power.TREATIES, y);
        else para(g, tr("league.vote"), y, 3);
    }

    // ------------------------------------------------------------------ majetok

    private boolean mayNot(GuiGraphicsExtractor g, int y) {
        if (spends()) return false;
        para(g, tr("contract.no", holder(state().constitution, state().constitution.holder(Power.BUDGET))), y, 6);
        return true;
    }

    private void shares(GuiGraphicsExtractor g) {
        List<Share> all = view().shares;
        int y = Ui.TOP, p = pager(g, page, all.size(), SHARES, 186, n -> pick(() -> page = n));
        for (int i = p * SHARES; i < Math.min(all.size(), (p + 1) * SHARES); i++) {
            Share x = all.get(i);
            int index = i;
            two(g, y, land(x.name()), text("share.own", percent(x.own() * 10)), money(x.price() / 100), text("share.free", x.free()), Ui.INK, x.own() > 0 ? Ui.GREEN : Ui.INK_SOFT, i == row, () -> pick(() -> row = index));
            y += 26;
        }
        Share x = share();
        y = title(g, land(x.name()), Ui.RTOP);
        line(g, text("share.state"), text("share.count", x.own(), percent(x.own() * 10)), y);
        line(g, text("share.market"), Long.toString(x.free()), y + 12);
        line(g, text("share.dividend"), money(x.dividend()), y + 24);
        if (mayNot(g, y + 44)) return;
        label(g, tr("share.amount"), RX0, 82);
        if (amount() > 0) Ui.textRight(g, font, money(cost(amount())), RX1, 92, Ui.INK_SOFT);
        if (!x.npc() || x.rest() == 0) return;
        Ui.rule(g, RX0, RX1, 148);
        label(g, tr("seize"), RX0, 152);
        for (int i = 0; i < 3; i++) {
            int value = i;
            check(g, RX0 + i * 58, 164, 56, Component.literal(i * 50 + " %"), refund == i, () -> pick(() -> refund = value));
        }
        line(g, text("seize.cost"), money(x.rest() * refund / 2), 177);
        Ui.text(g, font, view().seizeWait > 0 ? tr("seize.wait", in(view().seizeWait)) : tr("seize.harm." + refund), RX0, 188, PW, refund == 2 && view().seizeWait == 0 ? Ui.INK_SOFT : Ui.RED);
    }

    private void trust(GuiGraphicsExtractor g) {
        List<GovView.Trust> all = view().trusts;
        int y = Ui.TOP;
        long sum = all.stream().mapToLong(GovView.Trust::value).sum();
        for (int i = 0; i < Math.min(6, all.size()); i++) {
            GovView.Trust x = all.get(i);
            int index = i;
            one(g, y, Component.translatable("realms_economy.fund.type." + x.type()).getString(), money(x.value()), x.value() > 0 ? Ui.GREEN : Ui.INK_SOFT, i == Math.min(row, all.size() - 1), () -> pick(() -> row = index));
            y += 13;
        }
        left(g, tr("trust.total"), money(sum), y + 8, Ui.INK);
        GovView.Trust x = all.get(Math.min(row, all.size() - 1));
        y = para(g, tr("trust.text"), title(g, Component.translatable("realms_economy.fund.type." + x.type()).getString(), Ui.RTOP), 4) + 6;
        line(g, text("trust.value"), money(x.value()), y);
        line(g, text("trust.growth"), text("trust.from_start", percent(x.growth() * 100 - 10_000)), y + 12);
        if (!mayNot(g, 116)) label(g, tr("trust.amount"), RX0, 114);
    }

    private void bonds(GuiGraphicsExtractor g) {
        List<GovView.Bond> all = view().bonds;
        int y = Ui.TOP;
        if (all.isEmpty()) Ui.wrap(g, font, tr("bond.none"), LX0, y, PW, Ui.INK_SOFT, 5);
        for (GovView.Bond b : all) {
            if (y > 160) break;
            two(g, y, money(b.left()), text("bond.rate", b.rate()), b.status() == BondBook.DEFAULT ? text("bond.default") : in(b.due() - view().day), "", b.status() == BondBook.DEFAULT ? Ui.RED : Ui.INK, Ui.INK_SOFT, false, () -> { });
            y += 26;
        }
        y = title(g, text("property.2"), Ui.RTOP);
        if (mayNot(g, y)) return;
        label(g, tr("bond.amount"), RX0, 54);
        label(g, tr("bond.interest"), RX0, 92);
        label(g, tr("bond.term"), RX0, 120);
        for (int i = 0; i < 3; i++) {
            int value = i;
            check(g, RX0 + i * 58, 104, 56, Component.literal(BondBook.RATES[i] / 100 + " %"), rate == i, () -> pick(() -> rate = value));
            check(g, RX0 + i * 58, 132, 56, Component.literal(days(BondBook.DAYS[i])), term == i, () -> pick(() -> term = value));
        }
        para(g, tr("bond.text"), 150, 4);
    }

    // ------------------------------------------------------------------ snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int land, int pact, int row, int part, int duty) {
        this.land = land;
        this.pact = pact;
        this.row = row;
        this.part = part;
        this.duty = duty;
        changed();
    }
}

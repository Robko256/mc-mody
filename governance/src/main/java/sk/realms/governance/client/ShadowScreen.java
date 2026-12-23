package sk.realms.governance.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Deal;
import sk.realms.governance.core.Graft;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suit;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/** Zákulisie štátu: lobing, úplatky, štátne peniaze a vyšetrovanie. Ceny, stopy aj dôkazy počíta server. */
public class ShadowScreen extends StateScreen {
    private static final int BRIBES = 1, MONEY = 2, CASES = 3, ROWS = 4;

    private @Nullable GovView seen;
    /** Výber v zozname (návrhy a spory, firmy, prípady), strana zoznamu, kúpení ľudia, prirážka, % z pokladnice; {@code rule} = zákon záložky. */
    private int row, page, heads, markup = 1, share = 6, option;
    private boolean rule;

    public ShadowScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.state == null) return;
        seen = now;
        refreshView();
    }

    // ------------------------------------------------------------------ rám

    @Override
    protected Skin skin() { return Skin.SHADOW; }

    @Override
    protected List<Component> tabs() { return loaded() ? List.of(tr("tab.lobby"), tr("tab.bribes"), tr("tab.contracts"), tr("tab.cases")) : List.of(); }

    @Override
    protected long balance() { return tab() == MONEY ? view().treasury : view().funds; }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        row = page = heads = 0;
        rule = false;
    }

    private List<Motion> motions() { return state().motions.stream().filter(m -> m.status == Motion.Status.OPEN).toList(); }

    /** Vlastné spory, v ktorých sa dá podplatiť sudca. */
    private List<Suit> suits() { return state().suits.stream().filter(x -> view().judges.containsKey(x.id)).toList(); }

    private @Nullable Motion motion() {
        List<Motion> all = motions();
        return row < all.size() ? all.get(row) : null;
    }

    private @Nullable Suit suit() {
        List<Suit> all = suits();
        int i = row - motions().size();
        return i >= 0 && i < all.size() ? all.get(i) : null;
    }

    private GovView.@Nullable Offer offer() { return motion() == null ? null : view().offers.get(motion().id); }

    private GovView.@Nullable Firm firm() { return row < view().firms.size() ? view().firms.get(row) : null; }

    private GovView.@Nullable Case selected() { return view().cases.isEmpty() ? null : at(view().cases, row); }

    private Law law() { return tab() == CASES ? Law.WATCH : Law.LOBBY; }

    /** Koľko ľudí ide na jedno políčko stupnice. */
    private int step() { return offer() == null ? 1 : Math.max(1, (offer().prices().size() + 9) / 10); }

    private int bought() { return offer() == null ? 0 : Math.min(heads * step(), offer().prices().size()); }

    private void select(int index) {
        pick(() -> {
            row = index;
            rule = false;
            heads = 0;
        });
    }

    @Override
    protected void widgets(int tab) {
        if (rule) {
            if (may()) main = primary(PW, tr(iDecide(Power.LAWS) ? "law.enact" : "law.propose"), () -> send(Action.LAW, law().ordinal() * 10 + option, ""));
        }
        switch (tab) {
            case 0 -> {
                switchButtons();
                Motion m = motion();
                if (rule || m == null || state().law(Law.LOBBY) == 2) return;
                amountBox(RX0, 176, PW, 7);
                main = button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("lobby.yes"), UiButton.Kind.PRIMARY, () -> send(Action.LOBBY, (int) amount(), m.id + ",yes"));
                second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("lobby.no"), UiButton.Kind.SECONDARY, () -> send(Action.LOBBY, (int) amount(), m.id + ",no"));
            }
            case BRIBES -> {
                Motion m = motion();
                Suit x = suit();
                if (m != null && !offer().prices().isEmpty()) {
                    main = button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("bribe.yes"), UiButton.Kind.PRIMARY, () -> send(Action.BRIBE, bought(), m.id + ",yes"));
                    second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("bribe.no"), UiButton.Kind.SECONDARY, () -> send(Action.BRIBE, bought(), m.id + ",no"));
                } else if (x != null) main = primary(PW, tr("bribe.judge"), () -> send(Action.BRIBE_JUDGE, x.id, ""));
            }
            case MONEY -> {
                GovView.Firm f = firm();
                if (f == null) {
                    if (view().keys) main = button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(confirm ? "sure" : "skim.take"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.SKIM, (int) taken(), "")));
                    return;
                }
                if (!view().spends) return;
                amountBox(RX0, 66, PW, 7);
                main = primary(PW, tr("contract.sign"), () -> send(Action.CONTRACT, (int) amount(), f.id() + "," + Graft.MARKUPS[markup]));
            }
            default -> {
                if (view().me.citizen()) button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("probe.pay", money(view().probeCost)), UiButton.Kind.SECONDARY, () -> send(Action.PROBE, 0, "")).active = view().probeWait == 0 && view().funds >= view().probeCost;
                GovView.Case c = selected();
                if (rule || c == null || c.days() < 0) return;
                main = button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("case.cover"), UiButton.Kind.PRIMARY, () -> send(Action.COVER, c.id(), ""));
                second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("case.confess"), UiButton.Kind.SECONDARY, () -> send(Action.CONFESS, c.id(), ""));
            }
        }
    }

    private long taken() { return Math.min(Integer.MAX_VALUE, view().treasury * share / 100); }

    @Override
    protected void refresh() {
        if (!loaded() || main == null) return;
        long v = amount();
        if (rule) {
            main.active = state().law(law()) != option && open(law()) == null;
            return;
        }
        switch (tab()) {
            case 0 -> main.active = second.active = v > 0 && v <= view().funds;
            case BRIBES -> {
                if (second != null) main.active = second.active = bought() > 0 && offer().prices().get(bought() - 1) <= view().funds;
                else main.active = view().judges.get(suit().id) <= view().funds;
            }
            case MONEY -> {
                if (firm() == null) {
                    main.setMessage(tr(confirm ? "sure" : "skim.take"));
                    main.active = taken() > 0;
                } else main.active = v >= 100 && bill(v) <= view().treasury;
            }
            default -> {
                GovView.Case c = selected();
                main.active = c.covers() < Graft.COVERS && c.cover() <= view().funds;
                second.active = c.confess() <= view().funds;
            }
        }
    }

    private long bill(long worth) { return worth + worth * Graft.MARKUPS[markup] / 100; }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        switch (tab) {
            case 0 -> lobby(g);
            case BRIBES -> bribes(g);
            case MONEY -> contracts(g);
            default -> cases(g);
        }
    }

    /** Riadok so zákonom záložky pod zoznamom. */
    private void lawRow(GuiGraphicsExtractor g, int y) {
        Law l = law();
        one(g, y, text("law." + key(l)), text("law." + key(l) + "." + state().law(l)), Ui.STAMP, rule, () -> pick(() -> {
            rule = true;
            option = state().law(l);
        }));
    }

    private void law(GuiGraphicsExtractor g) { rule(g, law(), option, v -> pick(() -> option = v)); }

    // ------------------------------------------------------------------ návrhy

    private void motions(GuiGraphicsExtractor g, List<Suit> suits, int rows, int bottom) {
        List<Motion> all = motions();
        int count = all.size() + suits.size(), y = Ui.TOP, p = pager(g, page, count, rows, bottom, n -> pick(() -> page = n));
        if (count == 0) Ui.wrap(g, font, tr("shadow.no_motions"), LX0, y, PW, Ui.INK_SOFT, 6);
        for (int i = p * rows; i < Math.min(count, (p + 1) * rows); i++) {
            int index = i;
            boolean on = !rule && row == i;
            if (i < all.size()) {
                Motion m = all.get(i);
                int yes = view().estimates.getOrDefault(m.id, 0);
                two(g, y, motionName(m), text("shadow.decides", holder(state().constitution, m.holder)), yes + " %", in(m.day + 1 - view().day), yes >= m.needed ? Ui.GREEN : Ui.RED, Ui.INK_SOFT, on, () -> select(index));
            } else {
                Suit x = suits.get(i - all.size());
                two(g, y, text("suit." + key(x.kind)), text("shadow.suit"), money(x.claim), in(x.due - view().day), Ui.INK, Ui.INK_SOFT, on, () -> select(index));
            }
            y += 26;
        }
    }

    /** Hlavička návrhu vpravo: názov a odhad súhlasu s hranicou. */
    private int head(GuiGraphicsExtractor g, Motion m) {
        int y = title(g, motionName(m), Ui.RTOP), yes = view().estimates.getOrDefault(m.id, 0);
        label(g, tr("shadow.estimate", m.needed), RX0, y);
        Ui.bar(g, RX0, y + 11, PW - 34, 9, yes / 100.0, yes >= m.needed ? 0xFF4E8A3A : 0xFF9B2C1F);
        g.fill(RX0 + (PW - 34) * m.needed / 100, y + 9, RX0 + (PW - 34) * m.needed / 100 + 1, y + 22, Ui.INK);
        Ui.boldRight(g, font, yes + " %", RX1, y + 11, Ui.INK);
        return y + 30;
    }

    private void lobby(GuiGraphicsExtractor g) {
        motions(g, List.of(), ROWS, 160);
        lawRow(g, 180);
        if (rule) {
            law(g);
            return;
        }
        Motion m = motion();
        if (m == null) {
            para(g, tr("lobby.text"), title(g, text("tab.lobby"), Ui.RTOP), 10);
            return;
        }
        int y = head(g, m);
        GovView.Offer o = offer();
        right(g, tr("lobby.for"), points(o.yes()), y, o.yes() > 0 ? Ui.GREEN : Ui.INK);
        right(g, tr("lobby.against"), points(o.no()), y + 12, o.no() > 0 ? Ui.RED : Ui.INK);
        para(g, tr("lobby.law." + state().law(Law.LOBBY)), y + 30, 5);
        if (box != null) label(g, tr("lobby.amount"), RX0, 165);
    }

    private static String points(int p) { return p == 0 ? "0 %" : "+" + p + " %"; }

    // ------------------------------------------------------------------ úplatky

    private void bribes(GuiGraphicsExtractor g) {
        motions(g, suits(), 5, 188);
        Motion m = motion();
        Suit x = suit();
        if (x != null) {
            int y = title(g, text("suit." + key(x.kind)), Ui.RTOP);
            line(g, text("office.judge"), state().judge.name, y);
            line(g, text("trait.honesty"), state().judge.honesty + " %", y + 12);
            line(g, text("bribe.price"), money(view().judges.get(x.id)), y + 24);
            para(g, tr("bribe.judge.text"), y + 42, 7);
            return;
        }
        if (m == null) {
            para(g, tr("bribe.text"), title(g, text("tab.bribes"), Ui.RTOP), 10);
            return;
        }
        int y = head(g, m);
        GovView.Offer o = offer();
        int n = o.prices().size(), now = bought();
        if (n == 0) {
            para(g, tr(o.bought() ? "bribe.done" : m.holder == Holder.PEOPLE ? "bribe.people" : "bribe.nobody"), y, 7);
            return;
        }
        label(g, tr("bribe.heads", now, n), RX0, y);
        for (int i = 0; i <= 10; i++) {
            int px = RX0 + i * 16, value = i;
            if (i > 0 && (i - 1) * step() >= n) break;
            g.fill(px, y + 12, px + 15, y + 21, Ui.CARD_EDGE);
            g.fill(px + 1, y + 13, px + 14, y + 20, i == 0 ? now == 0 ? Ui.INK_SOFT : Ui.PAPER_CARD : i <= heads ? 0xFF9B2C1F : Ui.PAPER_CARD);
            row(g, px, y + 11, 16, 12, false, () -> pick(() -> heads = value));
        }
        int trail = now == 0 ? 0 : o.trails().get(now - 1);
        line(g, text("bribe.price"), money(now == 0 ? 0 : o.prices().get(now - 1)), y + 30);
        right(g, tr("bribe.trail"), trail + " %", y + 42, trail >= Graft.RUMOUR ? Ui.RED : Ui.INK);
        para(g, tr(trail >= Graft.RUMOUR ? "bribe.loud" : "bribe.risk"), y + 60, 4);
    }

    // ------------------------------------------------------------------ štátne peniaze

    private void contracts(GuiGraphicsExtractor g) {
        List<GovView.Firm> all = view().firms;
        int y = Ui.TOP;
        label(g, tr("contract.firms"), LX0, y);
        y += 12;
        if (all.isEmpty()) y += Ui.wrap(g, font, tr("contract.none"), LX0, y, PW, Ui.INK_SOFT, 3) + 4;
        for (int i = 0; i < Math.min(6, all.size()); i++) {
            int index = i;
            one(g, y, all.get(i).name(), "", Ui.INK, firm() != null && row == i, () -> select(index));
            y += 13;
        }
        label(g, tr("skim.label"), LX0, y += 8);
        one(g, y + 12, text("skim.row"), money(view().treasury), Ui.INK, firm() == null, () -> select(all.size()));
        GovView.Firm f = firm();
        if (f == null) {
            y = para(g, tr("skim.text"), title(g, text("skim.row"), Ui.RTOP), 6) + 8;
            if (!view().keys) {
                para(g, tr("skim.no"), y, 3);
                return;
            }
            label(g, tr("skim.share"), RX0, y);
            scale(g, RX0, y + 12, Graft.SKIM_LIMIT / 10, share, -1, true, 0xFF9B2C1F, v -> pick(() -> share = v));
            line(g, text("skim.sum"), share + " %, " + money(taken()), y + 32);
            return;
        }
        y = title(g, f.name(), Ui.RTOP);
        if (!view().spends) {
            para(g, tr("contract.no", holder(state().constitution, state().constitution.holder(Power.BUDGET))), y, 6);
            return;
        }
        label(g, tr("contract.worth"), RX0, 54);
        label(g, tr("contract.markup"), RX0, 90);
        for (int i = 0; i < Graft.MARKUPS.length; i++) {
            int value = i;
            check(g, RX0 + i * 44, 102, 42, Component.literal(Graft.MARKUPS[i] + " %"), markup == i, () -> pick(() -> markup = value));
        }
        long worth = amount(), work = worth * 9 / 10;
        line(g, text("contract.bill"), money(bill(worth)), 122);
        line(g, text("contract.work"), minus(work), 134);
        right(g, tr("contract.profit"), money(bill(worth) - work), 146, Ui.GREEN);
        para(g, tr(markup == 0 ? "contract.fair" : "contract.text"), 162, 3);
    }

    // ------------------------------------------------------------------ vyšetrovanie

    private void cases(GuiGraphicsExtractor g) {
        List<GovView.Case> all = view().cases;
        int y = Ui.TOP, p = pager(g, page, all.size(), ROWS, 164, n -> pick(() -> page = n));
        if (all.isEmpty()) Ui.wrap(g, font, tr("cases.none"), LX0, y, PW, Ui.INK_SOFT, 6);
        for (int i = p * ROWS; i < Math.min(all.size(), (p + 1) * ROWS); i++) {
            GovView.Case c = all.get(i);
            int index = i;
            two(g, y, text("deal." + key(c.kind())), c.mine() ? text("deal.mine") : c.by(), c.evidence() + " %", text("deal." + key(c.status())), colour(100 - c.evidence()),
                    c.status() == Deal.Status.PUNISHED || c.status() == Deal.Status.CHARGED ? Ui.RED : Ui.INK_SOFT, !rule && row == i, () -> select(index));
            y += 27;
        }
        lawRow(g, 182);
        if (rule) {
            law(g);
            return;
        }
        GovView.Case c = selected();
        if (c == null) {
            para(g, tr("cases.text"), title(g, text("tab.cases"), Ui.RTOP), 10);
            return;
        }
        y = title(g, text("deal." + key(c.kind())), Ui.RTOP);
        line(g, text("deal.by"), c.by(), y);
        if (!c.with().isEmpty()) line(g, text("deal.with"), c.with(), y += 12);
        if (c.gain() > 0) line(g, text("deal.gain"), money(c.gain()), y += 12);
        line(g, text("deal.day"), text("day", c.day()), y += 12);
        label(g, tr("suit.evidence"), RX0, y += 18);
        Ui.bar(g, RX0, y + 11, PW - 34, 9, c.evidence() / 100.0, colour(100 - c.evidence()));
        g.fill(RX0 + (PW - 34) * Graft.RUMOUR / 100, y + 9, RX0 + (PW - 34) * Graft.RUMOUR / 100 + 1, y + 22, Ui.INK);
        Ui.boldRight(g, font, c.evidence() + " %", RX1, y + 11, Ui.INK);
        y += 28;
        if (c.days() < 0) {
            para(g, tr("deal." + key(c.status()) + ".text"), y, 5);
            return;
        }
        right(g, tr("deal.days"), in(c.days()), y, c.days() < 14 ? Ui.RED : Ui.INK);
        line(g, text("case.cover"), money(c.cover()), y + 14);
        line(g, text("case.confess"), money(c.confess()), y + 26);
        if (y + 44 < 190) para(g, tr("case.text"), y + 42, 2);
    }

    // ------------------------------------------------------------------ snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int row, int heads, int markup, int law) {
        this.row = row;
        this.heads = heads;
        this.markup = markup;
        rule = law >= 0;
        if (rule) option = law;
        changed();
    }
}

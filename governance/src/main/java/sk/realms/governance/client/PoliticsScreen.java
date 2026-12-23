package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Choice;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Election;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Politics;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/** Politika štátu: strany, voľby, vláda, zákony a občania. Prieskumy aj výsledky počíta server. */
public class PoliticsScreen extends StateScreen {
    private static final int MAP = 88, MAP_Y = 98, ROWS = 8;

    private @Nullable GovView seen;
    /** Vybraná strana (0 = nič), pri strane −1 = zakladanie novej. */
    private int party, vote, result, law, option;
    private boolean headVote;
    private String name = "";
    private int color = 6, order = 50, market = 50;

    public PoliticsScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.state == null) return;
        boolean fresh = seen == null;
        boolean joined = !fresh && seen.me.party != now.me.party;
        seen = now;
        if (fresh || joined) choose(now.me.party > 0 ? now.me.party : now.state.parties.isEmpty() ? 0 : now.state.parties.getFirst().id);
        if (fresh) {
            headVote = !now.state.constitution.elected() && now.state.headContested();
            vote = -1;
            option = now.state.law(Law.values()[law]);
        }
        refreshView();
    }

    private void choose(int id) {
        party = id;
        Party p = state().party(id);
        if (p == null) return;
        order = p.order;
        market = p.market;
    }

    private Citizen me() { return view().me; }

    private @Nullable Party mine() { return state().party(me().party); }

    private boolean leads(@Nullable Party p) { return p != null && minecraft.player.getUUID().equals(p.leader.player); }

    // ------------------------------------------------------------------ rám

    @Override
    protected Skin skin() { return Skin.STATE; }

    @Override
    protected List<Component> tabs() { return loaded() ? List.of(tr("tab.parties"), tr("tab.elections"), tr("tab.government"), tr("tab.laws"), tr("tab.citizens")) : List.of(); }

    /** Politiku platí hráč zo svojho, preto hore vidí vlastný účet. */
    @Override
    protected long balance() { return view().funds; }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    @Override
    protected void widgets(int tab) {
        State s = state();
        switch (tab) {
            case 0 -> {
                switchButtons();
                if (party < 0) {
                    field(RX0, 41, PW, Party.MAX_NAME, name, text("party.name_hint"), t -> name = t);
                    main = primary(PW, tr("party.found"), () -> sendParty(Action.PARTY));
                    return;
                }
                Party p = s.party(party);
                if (p == null || !me().citizen()) return;
                if (p.id != me().party) {
                    main = primary(PW, tr("party.join"), () -> send(Action.JOIN, p.id, ""));
                    return;
                }
                if (leads(p)) main = primary(104, tr("party.program"), () -> sendParty(Action.PROGRAM));
                second = side(68, tr(confirm ? "sure" : "party.leave"), () -> confirmed(() -> send(Action.LEAVE, 0, "")));
            }
            case 1 -> {
                if (vote < 0 || !me().citizen() || headVote && s.constitution.choice != Choice.PEOPLE) return;
                main = primary(PW, tr("vote.cast"), () -> send(headVote ? Action.VOTE_HEAD : Action.VOTE, vote, ""));
                if (mine() != null && mine().id == vote && s.law(Law.CAMPAIGN) < 2) {
                    amountBox(RX0, 150, 78, 7);
                    second = button(RX0 + 84, 150, 92, 16, tr("campaign.pay"), UiButton.Kind.SECONDARY, () -> send(Action.CAMPAIGN, (int) amount(), ""));
                }
            }
            case 2 -> {
                Party p = s.party(party), own = s.ledBy(minecraft.player.getUUID());
                boolean cabinet = s.chancellorIs(minecraft.player.getUUID());
                if (cabinet && p != null && p != own && s.seats(p.id) > 0) main = primary(PW, tr(s.coalition.contains(p.id) ? "coalition.end" : "coalition.invite"), () -> send(Action.COALITION, p.id, ""));
                else if (!cabinet && own != null && s.seats(own.id) > 0 && s.constitution.parliamentary() && s.chancellor != null) main = primary(PW, tr("confidence"), () -> send(Action.CONFIDENCE, 0, ""));
                else if (head() && Politics.active(s) && s.law(Law.EARLY) < 2 && s.electionDay - view().day > Realm.WEEK) main = primary(PW, tr(confirm ? "sure" : "election.call"), () -> confirmed(() -> send(Action.CALL, 0, "")));
            }
            case 3 -> {
                if (view().propose != Realm.Refusal.NONE) return;
                boolean own = minecraft.player.getUUID().equals(Realm.decidingPlayer(s, Realm.decider(s, Power.LAWS)));
                main = primary(PW, tr(own ? "law.enact" : "law.propose"), () -> send(Action.LAW, law * 10 + option, ""));
            }
            default -> {
                if (!me().citizen()) main = primary(PW, tr("citizen.become"), () -> send(Action.CITIZEN, 0, ""));
            }
        }
    }

    private void sendParty(Action action) {
        GovView.Draft d = new GovView.Draft();
        d.name = name;
        d.color = color;
        d.order = order;
        d.market = market;
        send(action, 0, GovNetwork.GSON.toJson(d));
    }

    @Override
    protected void refresh() {
        if (!loaded()) return;
        State s = state();
        switch (tab()) {
            case 0 -> {
                Party p = s.party(party);
                if (party < 0 && main != null) main.active = me().citizen() && name.strip().length() > 1 && s.law(Law.PARTIES) == 0;
                else if (p != null && leads(p) && main != null) main.active = (order != p.order || market != p.market) && !campaigning();
                if (second != null) second.setMessage(tr(confirm ? "sure" : "party.leave"));
            }
            case 1 -> {
                if (main != null) main.active = vote != (headVote ? me().headVote : me().vote);
                if (second != null) second.active = amount() > 0 && amount() <= view().funds;
            }
            case 2 -> {
                if (main == null) return;
                if (confirm) main.setMessage(tr("sure"));
                Party p = s.party(party);
                if (s.chancellorIs(minecraft.player.getUUID()) && p != null) main.active = s.coalition.contains(p.id) || will(p) >= 50;
                else if (s.ledBy(minecraft.player.getUUID()) != null) main.active = s.open(Motion.Kind.CONFIDENCE) == null;
            }
            case 3 -> {
                Law l = Law.values()[law];
                if (main != null) main.active = s.law(l) != option && open(l) == null;
            }
            default -> {
                if (main != null) main.active = head() || me().days >= s.constitution.wait;
            }
        }
    }

    private boolean campaigning() { return Politics.active(state()) && state().electionDay - view().day <= Politics.CAMPAIGN; }

    private @Nullable Motion open(Law l) { return state().motions.stream().filter(m -> m.law == l && m.status == Motion.Status.OPEN).findFirst().orElse(null); }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        switch (tab) {
            case 0 -> parties(g);
            case 1 -> elections(g);
            case 2 -> government(g);
            case 3 -> laws(g);
            default -> citizens(g);
        }
    }

    /** Riadok strany: farba, názov a číslo vpravo. */
    private void partyRow(GuiGraphicsExtractor g, int y, int color, String name, String value, int ink, boolean on, Runnable action) {
        row(g, LX0 - 2, y - 1, PW + 4, 12, on, action);
        swatch(g, LX0, y + 1, color);
        Ui.text(g, font, name, LX0 + 13, y, PW - 18 - Ui.width(font, value, Ui.BOLD), Ui.INK);
        Ui.boldRight(g, font, value, LX1, y, ink);
    }

    // ---------------------------------------------------------------- strany

    private void parties(GuiGraphicsExtractor g) {
        State s = state();
        int y = Ui.TOP;
        if (s.parties.isEmpty()) y += Ui.wrap(g, font, tr("parties.none"), LX0, y, PW, Ui.INK_SOFT, 5) + 6;
        for (Party p : s.parties) {
            partyRow(g, y, rgb(p.color), p.name, view().poll.containsKey(p.id) ? view().poll.get(p.id) + " %" : "", p.id == me().party ? Ui.STAMP : Ui.INK, party == p.id, () -> pick(() -> choose(p.id)));
            y += 12;
        }
        if (me().citizen() && s.parties.size() < Party.MAX) {
            row(g, LX0 - 2, y + 2, PW + 4, 12, party < 0, () -> pick(() -> {
                party = -1;
                order = market = 50;
            }));
            Ui.text(g, font, tr("party.new"), LX0, y + 3, PW, Ui.STAMP);
        }
        if (party < 0) {
            title(g, text("party.new"), Ui.RTOP);
            for (int c = 0; c < Flag.COLORS.length; c++) {
                int x = RX0 + c * 14, value = c;
                row(g, x, 63, 13, 13, false, () -> keep(() -> color = value));
                g.fill(x, 63, x + 13, 76, color == c ? Ui.INK : Ui.CARD_EDGE);
                g.fill(x + (color == c ? 2 : 1), 63 + (color == c ? 2 : 1), x + (color == c ? 11 : 12), color == c ? 74 : 75, rgb(c));
            }
            Ui.wrap(g, font, s.law(Law.PARTIES) > 0 ? tr("refusal.law_forbids") : tr("party.new.text"), RX0, 80, PW, Ui.INK_SOFT, 1);
            map(g, true, 0, rgb(color));
            return;
        }
        Party p = s.party(party);
        if (p == null) {
            para(g, tr("parties.text"), title(g, text("tab.parties"), Ui.RTOP), 10);
            return;
        }
        y = title(g, p.name, Ui.RTOP);
        line(g, text("party.leader"), p.leader.name, y);
        line(g, text("party.players"), Integer.toString(view().members.getOrDefault(p.id, 0)), y + 12);
        line(g, text("seats.short"), Integer.toString(s.seats(p.id)), y + 24);
        label(g, tr("program"), RX0, MAP_Y - 12);
        map(g, leads(p) && !campaigning(), p.id, rgb(p.color));
    }

    /** Politická mapa: vodorovne štát – trh, zvisle pevná ruka – sloboda. Predseda na nej kliknutím vyberá program. */
    private void map(GuiGraphicsExtractor g, boolean edit, int chosen, int ink) {
        int x0 = RX0, y0 = MAP_Y;
        g.fill(x0, y0, x0 + MAP, y0 + MAP, Ui.INK);
        int half = MAP / 2;
        g.fill(x0 + 1, y0 + 1, x0 + half, y0 + half, 0xFFE3C9BE);
        g.fill(x0 + half, y0 + 1, x0 + MAP - 1, y0 + half, 0xFFC9D3DE);
        g.fill(x0 + 1, y0 + half, x0 + half, y0 + MAP - 1, 0xFFD3DCC0);
        g.fill(x0 + half, y0 + half, x0 + MAP - 1, y0 + MAP - 1, 0xFFEFE2B4);
        g.fill(x0 + half, y0 + 1, x0 + half + 1, y0 + MAP - 1, 0x60000000);
        g.fill(x0 + 1, y0 + half, x0 + MAP - 1, y0 + half + 1, 0x60000000);
        if (edit) for (int i = 0; i < 11; i++) for (int k = 0; k < 11; k++) {
            int m = i * 10, o = 100 - k * 10;
            row(g, x0 + i * 8, y0 + k * 8, 8, 8, false, () -> keep(() -> {
                market = m;
                order = o;
            }));
        }
        for (Party p : state().parties) if (p.id != chosen) dot(g, p.market, p.order, 3, rgb(p.color));
        Party p = state().party(chosen);
        dot(g, edit || p == null ? market : p.market, edit || p == null ? order : p.order, 5, ink);
        int tx = x0 + MAP + 7, tw = PW - MAP - 7;
        int o = edit || p == null ? order : p.order, m = edit || p == null ? market : p.market;
        Ui.wrap(g, font, tr("map.order"), tx, y0, tw, Ui.INK_SOFT, 2);
        Ui.bold(g, font, Component.literal(o + " %"), tx, y0 + 11, tw, Ui.INK);
        Ui.wrap(g, font, tr("map.market"), tx, y0 + 27, tw, Ui.INK_SOFT, 2);
        Ui.bold(g, font, Component.literal(m + " %"), tx, y0 + 38, tw, Ui.INK);
        Ui.wrap(g, font, tr(edit ? "map.edit" : "map.text"), tx, y0 + 54, tw, Ui.INK_SOFT, 3);
    }

    private static void dot(GuiGraphicsExtractor g, int market, int order, int r, int color) {
        int x = RX0 + 4 + market * (MAP - 8) / 100, y = MAP_Y + 4 + (100 - order) * (MAP - 8) / 100;
        g.fill(x - r, y - r, x + r, y + r, Ui.INK);
        g.fill(x - r + 1, y - r + 1, x + r - 1, y + r - 1, color);
    }

    // ---------------------------------------------------------------- voľby

    private void elections(GuiGraphicsExtractor g) {
        State s = state();
        Constitution c = s.constitution;
        boolean both = c.elected() && s.headContested();
        if (!c.elected() && !s.headContested()) {
            Ui.wrap(g, font, tr("elections.none"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 6);
            para(g, tr("elections.text"), title(g, text("tab.elections"), Ui.RTOP), 10);
            return;
        }
        left(g, tr("elections.next"), in(s.secondCouncil || s.secondHead ? 1 : s.electionDay - view().day), Ui.TOP, Ui.INK);
        left(g, tr("elections.voters"), Integer.toString(s.electorate), Ui.TOP + 12, Ui.INK);
        int y = Ui.TOP + 28;
        if (both) {
            check(g, LX0, y, 84, tr("elections.council"), !headVote, () -> pick(() -> ballot(false)));
            check(g, LX0 + 88, y, 88, tr("elections.head"), headVote, () -> pick(() -> ballot(true)));
            y += 14;
        }
        label(g, tr("poll"), LX0, y);
        y += 11;
        var poll = headVote ? view().headPoll : view().poll;
        List<int[]> rows = new ArrayList<>();
        poll.forEach((id, percent) -> rows.add(new int[]{id, percent}));
        rows.sort(java.util.Comparator.comparingInt(r -> -r[1]));
        for (int[] r : rows.subList(0, Math.min(ROWS, rows.size()))) {
            String who = headVote ? view().runners.stream().filter(x -> x.party() == r[0]).map(Politics.Runner::name).findFirst().orElse("") : s.party(r[0]) == null ? "" : s.party(r[0]).name;
            partyRow(g, y, partyColour(r[0]), who, r[1] + " %", (headVote ? me().headVote : me().vote) == r[0] ? Ui.STAMP : Ui.INK, vote == r[0], () -> pick(() -> vote = r[0]));
            y += 12;
        }
        if (vote >= 0) {
            row(g, LX0 - 2, 199, PW + 4, 12, false, () -> pick(() -> vote = -1));
            Ui.text(g, font, tr("results.show"), LX0, 200, PW, Ui.STAMP);
            ballot(g);
        } else results(g);
    }

    private void ballot(boolean head) {
        headVote = head;
        vote = -1;
        result = 0;
    }

    private void ballot(GuiGraphicsExtractor g) {
        State s = state();
        Party p = s.party(vote);
        String who = headVote ? view().runners.stream().filter(x -> x.party() == vote).map(Politics.Runner::name).findFirst().orElse("") : p == null ? "" : p.name;
        int y = title(g, who, Ui.RTOP);
        if (p != null) {
            line(g, headVote ? text("party") : text("party.leader"), headVote ? p.name : p.leader.name, y);
            line(g, text("map.order"), p.order + " %", y + 12);
            line(g, text("map.market"), p.market + " %", y + 24);
            line(g, text("campaign.strength"), money(p.campaign), y + 36);
        } else para(g, tr("independent"), y, 3);
        y += 54;
        if (!me().citizen()) {
            para(g, tr("vote.not_citizen"), y, 4);
            return;
        }
        int chosen = headVote ? me().headVote : me().vote;
        para(g, headVote && s.constitution.choice == Choice.COUNCIL ? tr("vote.by_council") : tr(chosen == vote ? "vote.yours" : chosen < 0 && me().party == vote && vote > 0 ? "vote.default" : "vote.text"), y, 3);
        if (box != null) {
            label(g, tr("campaign.amount"), RX0, 138);
            para(g, s.law(Law.CAMPAIGN) == 1 ? tr("campaign.cap", money(Law.CAP - mine().paid)) : tr("campaign.text"), 170, 2);
        }
    }

    private void results(GuiGraphicsExtractor g) {
        List<Election> all = state().elections.stream().filter(e -> e.head == headVote).toList();
        if (all.isEmpty()) {
            para(g, tr("results.none"), title(g, text(headVote ? "results.head" : "results"), Ui.RTOP), 6);
            return;
        }
        Election e = all.get(all.size() - 1 - Math.floorMod(result, all.size()));
        int y = title(g, text(e.head ? "results.head" : "results"), Ui.RTOP);
        line(g, text("day", e.day), text(e.round == 1 ? "results.first" : "results.second"), y);
        line(g, text("results.votes"), Integer.toString(e.electorate), y + 12);
        y += 28;
        boolean seats = !e.head && !e.open;
        int votesX = seats ? RX1 - 38 : RX1;
        Ui.labelRight(g, font, text("results.share"), votesX, y, Ui.INK_SOFT);
        if (seats) Ui.labelRight(g, font, text("results.seats"), RX1, y, Ui.INK_SOFT);
        y += 11;
        for (Election.Line l : e.lines.subList(0, Math.min(ROWS, e.lines.size()))) {
            swatch(g, RX0, y + 1, rgb(l.color()));
            String share = e.percent(l) + " %";
            Ui.text(g, font, l.name(), RX0 + 13, y, votesX - RX0 - 18 - Ui.width(font, share, Ui.BOLD), Ui.INK);
            Ui.boldRight(g, font, share, votesX, y, Ui.INK);
            if (seats) Ui.boldRight(g, font, Integer.toString(l.seats()), RX1, y, Ui.INK);
            y += 12;
        }
        if (e.open) para(g, tr("results.open"), y + 4, 2);
        if (all.size() > 1) {
            row(g, RX0 - 2, 199, PW + 4, 12, false, () -> pick(() -> result++));
            Ui.text(g, font, tr("results.older"), RX0, 200, PW, Ui.STAMP);
        }
    }

    // ---------------------------------------------------------------- vláda

    private int will(Party p) {
        Party lead = state().coalition.isEmpty() ? null : state().party(state().coalition.getFirst());
        return lead == null ? 0 : Politics.will(state(), p, lead);
    }

    private void government(GuiGraphicsExtractor g) {
        State s = state();
        if (!s.constitution.elected() || s.council.isEmpty()) {
            Ui.wrap(g, font, tr("government.none"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 6);
        } else {
            seats(g);
            int own = (int) s.council.stream().filter(p -> s.coalition.contains(p.party)).count();
            left(g, tr("government.majority"), text("government.share", Math.round(100F * own / s.council.size())), 113, 2 * own > s.council.size() ? Ui.GREEN : Ui.RED);
            int y = 127;
            for (Party p : s.parties.stream().filter(p -> s.seats(p.id) > 0).sorted(java.util.Comparator.comparingInt(p -> -s.seats(p.id))).limit(6).toList()) {
                partyRow(g, y, rgb(p.color), p.name, Integer.toString(s.seats(p.id)), s.coalition.contains(p.id) ? Ui.GREEN : Ui.INK, party == p.id, () -> pick(() -> choose(p.id)));
                y += 12;
            }
        }
        int y = title(g, text("government"), Ui.RTOP);
        line(g, text("office.chancellor"), s.chancellor == null ? text("vacant") : s.chancellor.name, y);
        line(g, text("mood"), s.mood + " %", y + 12);
        y += 30;
        if (!s.coalition.isEmpty()) {
            label(g, tr("coalition"), RX0, y);
            y += 11;
            for (int id : s.coalition) {
                Party p = s.party(id);
                if (p == null) continue;
                swatch(g, RX0, y + 1, rgb(p.color));
                Ui.text(g, font, p.name, RX0 + 13, y, PW - 13, Ui.INK);
                y += 12;
            }
            y += 6;
        }
        Party p = s.party(party);
        if (p != null && s.seats(p.id) > 0 && !s.coalition.isEmpty() && s.coalition.getFirst() != p.id) {
            label(g, Component.literal(p.name), RX0, y);
            y += 11;
            line(g, text("coalition.role"), text(s.coalition.contains(p.id) ? "coalition.in" : "coalition.out"), y);
            line(g, text("coalition.will"), will(p) + " %", y + 12);
            y += 28;
        }
        para(g, tr(s.open(Motion.Kind.CONFIDENCE) != null ? "confidence.open" : s.constitution.parliamentary() ? "government.text" : "government.head"), y, Math.max(1, (Ui.BOTTOM + 2 - y) / Ui.LINE));
    }

    // ---------------------------------------------------------------- zákony

    private void laws(GuiGraphicsExtractor g) {
        State s = state();
        int y = Ui.TOP;
        for (Law l : Law.values()) {
            if (l.economic()) continue;
            two(g, y, text("law." + key(l)), text("law." + key(l) + "." + s.law(l)), "", open(l) == null ? "" : text("law.voting"), Ui.INK, Ui.STAMP, law == l.ordinal(), () -> pick(() -> {
                law = l.ordinal();
                option = s.law(l);
            }));
            y += 24;
        }
        Law l = Law.values()[law];
        y = para(g, tr("law." + key(l) + ".text"), title(g, text("law." + key(l)), Ui.RTOP), 3) + 5;
        boolean may = view().propose == Realm.Refusal.NONE;
        for (int o = 0; o < l.order.length; o++) {
            int value = o;
            if (may) check(g, RX0, y, PW, tr("law." + key(l) + "." + o), option == o, () -> pick(() -> option = value));
            else Ui.text(g, font, tr("law." + key(l) + "." + o), RX0 + 12, y, PW - 12, o == s.law(l) ? Ui.INK : Ui.INK_DISABLED);
            y += 12;
        }
        y = para(g, tr("law." + key(l) + "." + (may ? option : s.law(l)) + ".text"), y + 5, 4) + 5;
        Motion m = open(l);
        if (m != null) para(g, tr("law.open", text("law." + key(l) + "." + m.option), view().estimates.getOrDefault(m.id, 0)), y, 3);
        else if (may) para(g, tr("decides", holder(s.constitution, Realm.decider(s, Power.LAWS))), y, 2);
        else para(g, tr("refusal." + key(view().propose)), y, 2);
    }

    // ---------------------------------------------------------------- občania

    private void citizens(GuiGraphicsExtractor g) {
        State s = state();
        label(g, tr("mood"), LX0, Ui.TOP);
        Ui.big(g, font, s.mood + " %", LX0, Ui.TOP + 11, 60, colour(s.mood));
        if (s.moods.size() > 1) Ui.lineChart(g, s.moods.stream().map(Integer::longValue).toList(), LX0 + 64, Ui.TOP + 2, LX1, Ui.TOP + 34, Ui.STAMP, false);
        label(g, tr("mood.why"), LX0, Ui.TOP + 42);
        int y = Ui.TOP + 53;
        if (s.moodWhy.isEmpty()) Ui.wrap(g, font, tr("mood.none"), LX0, y, PW, Ui.INK_SOFT, 3);
        for (var e : s.moodWhy.entrySet()) {
            int v = e.getValue();
            left(g, tr("mood." + e.getKey()), v > 0 ? "+" + v + " %" : v < 0 ? "−" + -v + " %" : "0 %", y, tone(v));
            y += 12;
        }
        Constitution c = s.constitution;
        y = title(g, text("citizenship"), Ui.RTOP);
        line(g, text("people"), Integer.toString(s.population), y);
        line(g, text("elections.voters"), Integer.toString(s.electorate), y + 12);
        line(g, text("suffrage"), text("suffrage." + key(c.suffrage)), y + 24);
        line(g, text("age"), text("years", c.age), y + 36);
        line(g, text("wait"), days(c.wait), y + 48);
        y += 68;
        label(g, tr("citizen.you"), RX0, y);
        if (me().citizen()) {
            line(g, text("citizen.status"), text("citizen.since", me().since), y + 11);
            line(g, text("party"), mine() == null ? text("party.none") : mine().name, y + 23);
            para(g, tr("citizen.text"), y + 40, 4);
        } else {
            line(g, text("citizen.left"), days(Math.max(0, c.wait - me().days)), y + 11);
            Ui.bar(g, RX0, y + 25, PW, 9, c.wait == 0 ? 1 : Math.min(1, me().days / (double) c.wait), 0xFF4E8A3A);
            para(g, tr("citizen.wait"), y + 42, 4);
        }
    }

    // ---------------------------------------------------------------- snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int party, int vote, boolean headVote, int law, int option, @Nullable String name) {
        if (party != 0) choose(party);
        this.party = party;
        this.vote = vote;
        this.headVote = headVote;
        this.law = law;
        this.option = option;
        if (name != null) this.name = name;
        if (party < 0) {
            order = 40;
            market = 70;
        }
        changed();
    }
}

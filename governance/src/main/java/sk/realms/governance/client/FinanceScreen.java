package sk.realms.governance.client;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Court;
import sk.realms.governance.core.Fiscal;
import sk.realms.governance.core.FiscalDay;
import sk.realms.governance.core.Imperator;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Spend;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suit;
import sk.realms.governance.core.Tax;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/** Financie štátu a súd: pokladnica, dane, rozpočet, spory a oddelená záložka Political Imperator. Všetko počíta server. */
public class FinanceScreen extends StateScreen {
    private static final int COURT = 3, CHART_DAYS = 28, SUITS = 5, PEOPLE = 5, TAXES = Tax.values().length, HOARD = 30;
    private static final int GREEN = 0xFF4E8A3A, RED = 0xFF9B2C1F, GOLD = 0xFFD9A92B, BLUE = 0xFF2F6FA8;
    private static final Law[] ECONOMIC = Arrays.stream(Law.values()).filter(Law::economic).toArray(Law[]::new);

    private @Nullable GovView seen;
    private final Map<Tax, Integer> rates = new EnumMap<>(Tax.class);
    private final Map<Spend, Integer> parts = new EnumMap<>(Spend.class);
    /** Vybraná daň alebo za nimi hospodársky zákon, znenie zákona, výdavok, spor (−1 = nová žaloba) a človek. */
    private int tax, option, spend, suit, page, person, mood = 50;

    public FinanceScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.state == null) return;
        boolean fresh = seen == null;
        // Rozpísaný návrh sa zahodí, len keď medzitým začali platiť iné čísla.
        if (fresh || !seen.state.taxes.equals(now.state.taxes)) for (Tax t : Tax.values()) rates.put(t, now.state.tax(t));
        if (fresh || !seen.state.budget.equals(now.state.budget)) for (Spend x : Spend.values()) parts.put(x, now.state.budget(x));
        if (fresh || seen.state.suits.size() != now.state.suits.size()) suit = page = 0;
        if (fresh) mood = now.state.mood / 10 * 10;
        seen = now;
        refreshView();
        if (fresh && now.place == Place.COURT) reopen(COURT);
    }

    // ------------------------------------------------------------------ rám

    @Override
    protected Skin skin() { return loaded() && tab() == COURT ? Skin.COURT : Skin.STATE; }

    @Override
    protected List<Component> tabs() {
        if (!loaded()) return List.of();
        return view().imperator ? List.of(tr("tab.treasury"), tr("tab.taxes"), tr("tab.budget"), tr("tab.court"), tr("tab.imperator"))
                : List.of(tr("tab.treasury"), tr("tab.taxes"), tr("tab.budget"), tr("tab.court"));
    }

    /** Pri vklade a na súde platí hráč zo svojho účtu. */
    @Override
    protected long balance() { return tab() == 0 || tab() == COURT ? view().funds : view().treasury; }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    private boolean may() { return view().propose == Realm.Refusal.NONE; }

    private boolean iDecide(Power p) { return minecraft.player.getUUID().equals(Realm.decidingPlayer(state(), Realm.decider(state(), p))); }

    private String me() { return minecraft.player.getUUID().toString(); }

    private @Nullable Law law() { return tax < TAXES ? null : ECONOMIC[tax - TAXES]; }

    private @Nullable Suit selected() {
        List<Suit> all = state().suits;
        return suit < 0 || all.isEmpty() ? null : all.get(all.size() - 1 - Math.min(suit, all.size() - 1));
    }

    private GovView.@Nullable Who who() { return view().people.isEmpty() ? null : at(view().people, person); }

    @Override
    protected void widgets(int tab) {
        State s = state();
        switch (tab) {
            case 0 -> {
                switchButtons();
                amountBox(RX0, Ui.ACTION_Y, 78, 7);
                main = button(RX0 + 84, Ui.ACTION_Y, 92, Ui.ACTION_H, tr("treasury.give"), UiButton.Kind.PRIMARY, () -> send(Action.DEPOSIT, (int) amount(), ""));
            }
            case 1 -> {
                if (!may()) return;
                Law l = law();
                if (l != null) main = primary(PW, tr(iDecide(Power.LAWS) ? "law.enact" : "law.propose"), () -> send(Action.LAW, l.ordinal() * 10 + option, ""));
                else main = primary(PW, tr(iDecide(Power.TAXES) ? "tax.enact" : "tax.propose"), () -> send(Action.TAX, tax * 100 + rates.get(Tax.values()[tax]), ""));
            }
            case 2 -> {
                if (iDecide(Power.BUDGET)) {
                    amountBox(RX0, 172, 78, 7);
                    second = button(RX0 + 84, 172, 92, 16, tr("grant.send"), UiButton.Kind.SECONDARY, () -> send(Action.GRANT, (int) amount(), Spend.values()[spend].name()));
                }
                if (may()) main = primary(PW, tr(iDecide(Power.BUDGET) ? "budget.enact" : "budget.propose"),
                        () -> send(Action.BUDGET, 0, Arrays.stream(Spend.values()).map(x -> parts.get(x).toString()).collect(Collectors.joining(","))));
            }
            case COURT -> {
                if (suit < 0) {
                    GovView.Who w = who();
                    if (w == null) return;
                    amountBox(RX0, 150, PW, 7);
                    main = primary(PW, tr("suit.file", money(Court.fee(0))), () -> send(Action.SUE, (int) amount(), w.id()));
                    if (head() && w.debt() + w.officeBan() + w.businessBan() > 0) second = button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("pardon"), UiButton.Kind.SECONDARY, () -> send(Action.PARDON, 0, w.id()));
                    return;
                }
                Suit x = selected();
                if (x == null || x.status != Suit.Status.OPEN || !x.defendantId.equals(me())) return;
                button(RX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("suit.admit"), Boolean.TRUE.equals(x.admitted) ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(Action.ANSWER, x.id, "yes"));
                button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("suit.deny"), Boolean.FALSE.equals(x.admitted) ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(Action.ANSWER, x.id, "no"));
            }
            default -> {
                if (!s.imperator.on) {
                    main = button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(confirm ? "sure" : "imperator.enable"), UiButton.Kind.DANGER, () -> confirmed(() -> cheat(Realm.Cheat.ON, 0)));
                    return;
                }
                button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("imperator.disable"), UiButton.Kind.SECONDARY, () -> cheat(Realm.Cheat.OFF, 0));
                button(RX0, 104, PW, Ui.ACTION_H, tr("imperator.mood.set", mood + " %"), UiButton.Kind.SECONDARY, () -> cheat(Realm.Cheat.MOOD, mood));
                amountBox(RX0, 150, 78, 7);
                main = button(RX0 + 84, 150, 92, 16, tr("imperator.mint"), UiButton.Kind.PRIMARY, () -> send(Action.MINT, (int) amount(), ""));
            }
        }
    }

    private void cheat(Realm.Cheat what, int value) { send(Action.CHEAT, value, what.name()); }

    @Override
    protected void refresh() {
        if (!loaded()) return;
        State s = state();
        boolean own = amount() > 0 && amount() <= view().funds;
        switch (tab()) {
            case 0 -> main.active = own;
            case 1 -> {
                if (main == null) return;
                Law l = law();
                main.active = l != null ? s.law(l) != option && open(l) == null : rates.get(Tax.values()[tax]) != s.tax(Tax.values()[tax]) && s.open(Motion.Kind.TAX) == null;
            }
            case 2 -> {
                if (main != null) main.active = total() <= 100 && s.open(Motion.Kind.BUDGET) == null && Arrays.stream(Spend.values()).anyMatch(x -> parts.get(x) != s.budget(x));
                if (second != null) second.active = amount() > 0 && amount() <= view().treasury;
            }
            case COURT -> {
                if (main == null) return;
                main.setMessage(tr("suit.file", money(Court.fee(amount()))));
                main.active = amount() >= Court.MIN && Court.fee(amount()) <= view().funds;
            }
            default -> {
                if (!s.imperator.on) main.setMessage(tr(confirm ? "sure" : "imperator.enable"));
                else main.active = amount() > 0;
            }
        }
    }

    private int total() { return parts.values().stream().mapToInt(Integer::intValue).sum(); }

    private @Nullable Motion open(Law l) { return state().motions.stream().filter(m -> m.law == l && m.status == Motion.Status.OPEN).findFirst().orElse(null); }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        switch (tab) {
            case 0 -> treasury(g);
            case 1 -> taxes(g);
            case 2 -> budget(g);
            case COURT -> court(g);
            default -> imperator(g);
        }
    }

    // ---------------------------------------------------------------- pokladnica

    private void treasury(GuiGraphicsExtractor g) {
        State s = state();
        List<FiscalDay> all = s.fiscal, week = all.subList(Math.max(0, all.size() - Realm.WEEK), all.size());
        long[] in = new long[TAXES], out = new long[Spend.values().length];
        long other = 0;
        for (FiscalDay d : week) {
            for (int i = 0; i < in.length; i++) in[i] += d.in[i];
            for (int i = 0; i < out.length; i++) out[i] += d.out[i];
            other += d.other;
        }
        int y = Ui.TOP;
        label(g, tr("treasury.in"), LX0, y);
        for (Tax t : Tax.values()) amount(g, y += 11, text("tax." + key(t)), in[t.ordinal()], in, GREEN);
        left(g, tr("treasury.other"), money(other), y += 11, Ui.INK);
        label(g, tr("treasury.out"), LX0, y += 17);
        for (Spend x : Spend.values()) amount(g, y += 11, text("spend." + key(x)), out[x.ordinal()], out, RED);

        big(g, money(view().treasury), tr("treasury"), Ui.RTOP, Ui.INK);
        label(g, tr("treasury.chart"), RX0, 46);
        chart(g, all.subList(Math.max(0, all.size() - CHART_DAYS), all.size()), 57, 44);
        y = 108;
        right(g, tr("treasury.evasion"), s.evasion + " %", y, s.evasion > 25 ? Ui.RED : Ui.INK);
        if (view().hoard < 0) {
            para(g, tr("treasury.no_city"), y + 16, 4);
            return;
        }
        right(g, tr("treasury.hoard"), view().hoard + " %", y + 12, view().hoard >= HOARD ? Ui.RED : Ui.INK);
        long debt = s.debts.stream().filter(d -> d.who.equals(me())).mapToLong(d -> d.left).sum();
        if (debt > 0) right(g, tr("treasury.debt"), money(debt), y += 12, Ui.RED);
        if (view().hoard >= HOARD) Ui.wrap(g, font, tr("treasury.warning"), RX0, y + 30, PW, Ui.RED, 4);
        else para(g, tr("treasury.text"), y + 30, 4);
    }

    /** Riadok s pásikom podľa podielu na najväčšej položke. */
    private void amount(GuiGraphicsExtractor g, int y, String name, long value, long[] all, int color) {
        long max = Math.max(1, Arrays.stream(all).max().orElse(1));
        Ui.text(g, font, name, LX0, y, 84, Ui.INK_SOFT);
        g.fill(LX0 + 88, y + 2, LX0 + 88 + (int) (40 * value / max), y + 8, color);
        Ui.boldRight(g, font, money(value), LX1, y, Ui.INK);
    }

    /** Príjem (zelená) a výdavky (červená) po dňoch. */
    private void chart(GuiGraphicsExtractor g, List<FiscalDay> days, int y, int h) {
        g.fill(RX0, y, RX1, y + h, Ui.CARD_EDGE);
        g.fill(RX0 + 1, y + 1, RX1 - 1, y + h - 1, Ui.PAPER_CARD);
        long max = Math.max(1, days.stream().mapToLong(d -> Math.max(d.taxes() + d.other, d.spent())).max().orElse(1));
        int x = RX1 - 4 - days.size() * 6, floor = y + h - 3;
        for (FiscalDay d : days) {
            g.fill(x, floor - (int) ((h - 7) * (d.taxes() + d.other) / max), x + 3, floor, GREEN);
            g.fill(x + 3, floor - (int) ((h - 7) * d.spent() / max), x + 5, floor, RED);
            x += 6;
        }
        g.fill(RX0 + 3, floor, RX1 - 3, floor + 1, Ui.INK_SOFT);
    }

    // ---------------------------------------------------------------- dane

    /** Stupnica s 11 políčkami; kliknutím sa vyberie hodnota, tmavá značka je platná hodnota. */
    private void scale(GuiGraphicsExtractor g, int x0, int y, int step, int now, int valid, boolean edit, int color, IntConsumer change) {
        for (int i = 0; i <= 10; i++) {
            int x = x0 + i * 16, value = i * step;
            g.fill(x, y, x + 15, y + 9, Ui.CARD_EDGE);
            g.fill(x + 1, y + 1, x + 14, y + 8, i == 0 ? now == 0 ? Ui.INK_SOFT : Ui.PAPER_CARD : value <= now ? color : Ui.PAPER_CARD);
            if (value == valid) g.fill(x + 2, y + 9, x + 13, y + 11, Ui.INK);
            if (edit) row(g, x, y - 1, 16, 12, false, () -> change.accept(value));
        }
    }

    private void taxes(GuiGraphicsExtractor g) {
        State s = state();
        int y = Ui.TOP;
        for (Tax t : Tax.values()) {
            int now = rates.get(t);
            one(g, y, text("tax." + key(t)), now + " %", now == s.tax(t) ? Ui.INK : Ui.STAMP, tax == t.ordinal(), () -> pick(() -> tax = t.ordinal()));
            scale(g, LX0, y + 12, Tax.STEP, now, s.tax(t), may(), GOLD, v -> pick(() -> {
                tax = t.ordinal();
                rates.put(t, v);
            }));
            y += 28;
        }
        label(g, tr("tax.rules"), LX0, y);
        y += 11;
        for (int i = 0; i < ECONOMIC.length; i++) {
            Law l = ECONOMIC[i];
            int index = TAXES + i;
            one(g, y, text("law." + key(l)), text("law." + key(l) + "." + s.law(l)), Ui.STAMP, tax == index, () -> pick(() -> {
                tax = index;
                option = s.law(l);
            }));
            y += 12;
        }
        Law l = law();
        if (l != null) {
            rule(g, l);
            return;
        }
        Tax t = Tax.values()[tax];
        int now = rates.get(t), valid = s.tax(t);
        y = title(g, text("tax." + key(t)), Ui.RTOP);
        big(g, now + " %", now == valid ? tr("tax.valid") : tr("tax.change", valid), y, now == valid ? Ui.INK : Ui.STAMP);
        y = para(g, tr("tax." + key(t) + ".text"), y + 22, 4) + 6;
        label(g, tr("tax.effect"), RX0, y);
        // Vplyv sa počíta tým istým vzorcom ako na serveri, len s navrhnutou sadzbou.
        int before = Fiscal.pain(s), hidden = Fiscal.evasion(s, now);
        s.taxes.put(t, now);
        int after = Fiscal.pain(s);
        s.taxes.put(t, valid);
        right(g, tr("tax.mood"), after == 0 ? "0 %" : "−" + after + " %", y += 11, after > before ? Ui.RED : after < before ? Ui.GREEN : Ui.INK);
        right(g, tr("tax.hidden"), hidden + " %", y += 12, hidden > 25 ? Ui.RED : Ui.INK);
        right(g, tr("tax.brought"), money(s.fiscal.subList(Math.max(0, s.fiscal.size() - Realm.WEEK), s.fiscal.size()).stream().mapToLong(d -> d.in[t.ordinal()]).sum()), y += 12, Ui.INK);
        note(g, s.open(Motion.Kind.TAX), Power.TAXES, y + 18);
    }

    /** Pod návrhom: čo sa už hlasuje, kto rozhodne alebo prečo hráč nesmie. */
    private void note(GuiGraphicsExtractor g, @Nullable Motion m, Power p, int y) {
        if (m != null) para(g, tr("money.open", motionName(m), view().estimates.getOrDefault(m.id, 0)), y, 3);
        else if (may()) para(g, tr("decides", holder(state().constitution, Realm.decider(state(), p))), y, 2);
        else para(g, tr("refusal." + key(view().propose)), y, 2);
    }

    private void rule(GuiGraphicsExtractor g, Law l) {
        State s = state();
        int y = para(g, tr("law." + key(l) + ".text"), title(g, text("law." + key(l)), Ui.RTOP), 4) + 5;
        for (int o = 0; o < l.order.length; o++) {
            int value = o;
            if (may()) check(g, RX0, y, PW, tr("law." + key(l) + "." + o), option == o, () -> pick(() -> option = value));
            else Ui.text(g, font, tr("law." + key(l) + "." + o), RX0 + 12, y, PW - 12, o == s.law(l) ? Ui.INK : Ui.INK_DISABLED);
            y += 12;
        }
        y = para(g, tr("law." + key(l) + "." + (may() ? option : s.law(l)) + ".text"), y + 5, 4) + 8;
        note(g, open(l), Power.LAWS, y);
    }

    // ---------------------------------------------------------------- rozpočet

    private void budget(GuiGraphicsExtractor g) {
        State s = state();
        int y = Ui.TOP;
        for (Spend x : Spend.values()) {
            int now = parts.get(x);
            one(g, y, text("spend." + key(x)), now + " %", now == s.budget(x) ? Ui.INK : Ui.STAMP, spend == x.ordinal(), () -> pick(() -> spend = x.ordinal()));
            scale(g, LX0, y + 12, Spend.STEP, now, s.budget(x), may(), BLUE, v -> pick(() -> {
                spend = x.ordinal();
                parts.put(x, v);
            }));
            y += 26;
        }
        int rest = 100 - total();
        left(g, tr(rest < 0 ? "budget.over" : "budget.rest"), Math.abs(rest) + " %", y + 3, rest < 0 ? Ui.RED : Ui.INK);

        Spend x = Spend.values()[spend];
        long daily = Fiscal.daily(s);
        y = para(g, tr("spend." + key(x) + ".text"), title(g, text("spend." + key(x)), Ui.RTOP), 5) + 6;
        right(g, tr("budget.income"), money(daily), y, Ui.INK);
        right(g, tr("budget.share"), money(daily * parts.get(x) / 100), y + 12, Ui.INK);
        int joy = Fiscal.joy(s);
        right(g, tr("budget.mood"), joy == 0 ? "0 %" : "+" + joy + " %", y + 24, joy > 0 ? Ui.GREEN : Ui.INK);
        note(g, s.open(Motion.Kind.BUDGET), Power.BUDGET, y + 40);
        if (box != null) label(g, tr("grant"), RX0, 161);
    }

    // ---------------------------------------------------------------- súd

    private void court(GuiGraphicsExtractor g) {
        State s = state();
        List<Suit> all = s.suits;
        int y = Ui.TOP, p = pager(g, page, all.size(), SUITS, 176, n -> pick(() -> page = n));
        if (all.isEmpty()) Ui.wrap(g, font, tr("suits.none"), LX0, y, PW, Ui.INK_SOFT, 4);
        for (int i = p * SUITS; i < Math.min(all.size(), (p + 1) * SUITS); i++) {
            Suit x = all.get(all.size() - 1 - i);
            int index = i;
            two(g, y, text("suit." + key(x.kind)), x.defendant, money(x.claim), x.status == Suit.Status.OPEN ? in(x.due - view().day) : text("suit." + key(x.status)), Ui.INK,
                    x.status == Suit.Status.UPHELD ? Ui.GREEN : x.status == Suit.Status.DISMISSED ? Ui.RED : Ui.INK_SOFT, suit == i, () -> pick(() -> suit = index));
            y += 24;
        }
        row(g, LX0 - 2, 187, PW + 4, 12, suit < 0, () -> pick(() -> suit = -1));
        Ui.text(g, font, tr("suit.new"), LX0, 188, PW, Ui.STAMP);
        if (suit < 0) {
            file(g);
            return;
        }
        Suit x = selected();
        if (x == null) {
            para(g, tr("court.text"), title(g, text("tab.court"), Ui.RTOP), 9);
            return;
        }
        y = title(g, text("suit." + key(x.kind)), Ui.RTOP);
        line(g, text("suit.plaintiff"), x.plaintiff, y);
        line(g, text("suit.defendant"), x.defendant, y + 12);
        line(g, text("suit.claim"), money(x.claim), y + 24);
        y += 42;
        label(g, tr("suit.evidence"), RX0, y);
        Ui.bar(g, RX0, y + 11, PW - 34, 9, x.evidence / 100.0, colour(x.evidence));
        Ui.boldRight(g, font, x.evidence + " %", RX1, y + 11, Ui.INK);
        y += 27;
        if (x.status == Suit.Status.OPEN) {
            line(g, text("suit.answer"), text(x.defendantId.isEmpty() ? "suit.answer.firm" : x.admitted == null ? "suit.answer.none" : x.admitted ? "suit.answer.yes" : "suit.answer.no"), y);
            para(g, tr(x.defendantId.equals(me()) ? "suit.you" : "suit.open"), y + 16, 4);
            return;
        }
        Ui.bold(g, font, tr("suit." + key(x.status)), RX0, y, PW, x.status == Suit.Status.UPHELD ? Ui.GREEN : Ui.RED);
        y += 13;
        line(g, text("office.judge"), x.judge.isEmpty() ? text("vacant") : x.judge, y);
        if (x.status == Suit.Status.UPHELD) line(g, text("suit.awarded"), money(x.awarded), y += 12);
        if (x.fine > 0) line(g, text("suit.fine"), money(x.fine), y += 12);
        para(g, tr("verdict." + x.why), y + 16, 3);
    }

    private void file(GuiGraphicsExtractor g) {
        List<GovView.Who> all = view().people;
        int y = title(g, text("suit.new"), Ui.RTOP);
        if (all.isEmpty()) {
            para(g, tr("suit.nobody"), y, 6);
            return;
        }
        label(g, tr("suit.against"), RX0, y);
        y += 11;
        for (int i = 0; i < Math.min(PEOPLE, all.size()); i++) {
            int index = person / PEOPLE * PEOPLE + i;
            if (index >= all.size()) break;
            GovView.Who w = all.get(index);
            row(g, RX0 - 2, y - 1, PW + 4, 12, person == index, () -> pick(() -> person = index));
            String mark = w.debt() > 0 ? text("who.debt", money(w.debt())) : w.businessBan() > 0 ? text("who.banned") : "";
            Ui.text(g, font, w.name(), RX0, y, PW - Ui.width(font, mark) - 5, Ui.INK);
            Ui.textRight(g, font, mark, RX1, y, Ui.RED);
            y += 12;
        }
        if (all.size() > PEOPLE) {
            row(g, RX0 - 2, y - 1, PW + 4, 12, false, () -> pick(() -> person = (person / PEOPLE + 1) * PEOPLE < all.size() ? (person / PEOPLE + 1) * PEOPLE : 0));
            Ui.text(g, font, tr("suit.more"), RX0, y, PW, Ui.STAMP);
        }
        label(g, tr("suit.amount"), RX0, 139);
        para(g, tr("suit.rules"), 170, 2);
    }

    // ---------------------------------------------------------------- Political Imperator

    private void imperator(GuiGraphicsExtractor g) {
        State s = state();
        Imperator i = s.imperator;
        if (!i.on) {
            Ui.wrap(g, font, tr("imperator.off"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 8);
            para(g, tr("imperator.text"), title(g, text("tab.imperator"), Ui.RTOP), 12);
            return;
        }
        check(g, LX0, Ui.TOP, PW, tr("imperator.guard"), i.guard, () -> cheat(Realm.Cheat.GUARD, 0));
        check(g, LX0, Ui.TOP + 13, PW, tr("imperator.instant"), i.instant, () -> cheat(Realm.Cheat.INSTANT, 0));
        label(g, tr("imperator.winner"), LX0, Ui.TOP + 32);
        int y = Ui.TOP + 43;
        if (s.parties.isEmpty()) Ui.wrap(g, font, tr("parties.none"), LX0, y, PW, Ui.INK_SOFT, 5);
        for (Party p : s.parties.subList(0, Math.min(7, s.parties.size()))) {
            check(g, LX0, y, PW - 12, Component.literal(p.name), i.winner == p.id, () -> cheat(Realm.Cheat.WINNER, p.id));
            swatch(g, LX1 - 8, y, rgb(p.color));
            y += 13;
        }
        title(g, text("tab.imperator"), Ui.RTOP);
        right(g, tr("mood"), s.mood + " %", 44, colour(s.mood));
        label(g, tr("imperator.mood"), RX0, 68);
        scale(g, RX0, 81, 10, mood, s.mood, true, GREEN, v -> pick(() -> mood = v));
        label(g, tr("imperator.money"), RX0, 138);
        para(g, tr("imperator.chronicle"), 174, 4);
    }

    // ---------------------------------------------------------------- snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int tax, int rate, int spend, int share, int suit) {
        this.tax = tax;
        this.spend = spend;
        this.suit = suit;
        if (tax < TAXES) rates.put(Tax.values()[tax], rate);
        else option = rate;
        parts.put(Spend.values()[spend], share);
        changed();
    }
}

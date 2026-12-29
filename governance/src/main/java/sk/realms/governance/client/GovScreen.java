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
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Model;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.Seating;
import sk.realms.governance.core.Spend;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suffrage;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.menu.Window;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/**
 * Správa štátu. Bez štátu sprievodca založením (forma, moc a trh, vlajka, založenie), so štátom prehľad, ústava, úrady,
 * rada a vlajka. Návrhy sa skladajú tu, o všetkom rozhoduje server.
 */
public class GovScreen extends StateScreen {
    /** Riadky ústavy: šesť právomocí a za nimi ostatné články. */
    private static final int COUNCIL = Power.values().length, SEATING = COUNCIL + 1, CHOICE = COUNCIL + 2, FORM = COUNCIL + 3, MODEL = COUNCIL + 4, REGIME = COUNCIL + 5, NAMES = COUNCIL + 6,
            SUFFRAGE = COUNCIL + 7, WAIT = COUNCIL + 8, AGE = COUNCIL + 9, TERM = COUNCIL + 10, THRESHOLD = COUNCIL + 11, INITIATIVE = COUNCIL + 12, PAGE = MODEL;
    private static final int MOTION_ROWS = 3;

    private @Nullable GovView seen;
    private Constitution draft = Constitution.of(Form.CONSTITUTIONAL_MONARCHY);
    private Flag flag = new Flag();
    private String name = "";
    private int article, office, candidate, motion, records;

    public GovScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    // ------------------------------------------------------------------ údaje

    private boolean founding() { return loaded() && view().state == null; }

    private void sendDraft(Action action) {
        GovView.Draft d = new GovView.Draft();
        d.name = name;
        d.constitution = action == Action.FLAG ? null : draft;
        d.flag = action == Action.AMEND ? null : flag;
        send(action, 0, GovNetwork.GSON.toJson(d));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen) return;
        GovView was = seen;
        seen = now;
        boolean fresh = was == null || was.state == null && now.state != null;
        if (now.state != null) {
            // Rozpísaný návrh sa zahodí, keď medzitým začala platiť iná ústava alebo vlajka.
            if (fresh || was.state.constitution.version != now.state.constitution.version) draft = now.state.constitution.copy();
            if (fresh || !was.state.flag.code().equals(now.state.flag.code())) flag = Flag.parse(now.state.flag.code());
            if (fresh) name = now.state.name;
            if (fresh || was.state.motions.size() != now.state.motions.size()) motion = 0;
        }
        refreshView();
        if (fresh) reopen(now.state == null || was != null ? 0 : now.place == Place.CHARTER ? 1 : now.place == Place.COURT ? 2 : 0);
    }

    // ------------------------------------------------------------------ rám

    @Override
    protected Skin skin() { return loaded() && view().place == Place.COURT ? Skin.COURT : Skin.STATE; }

    @Override
    protected List<Component> tabs() {
        if (!loaded()) return List.of();
        return founding() ? List.of(tr("tab.form"), tr("tab.power"), tr("tab.flag"), tr("tab.found"))
                : List.of(tr("tab.state"), tr("tab.constitution"), tr("tab.offices"), tr("tab.council"), tr("tab.flag"));
    }

    @Override
    protected Component heading() { return loaded() && !founding() && tab() == 0 ? Component.literal(state().name) : super.heading(); }

    @Override
    protected Component subtitle() {
        if (!loaded()) return Component.empty();
        if (founding()) return tr("sub.founding", tab() + 1, tabs().size());
        Constitution c = state().constitution;
        return tab() == 1 ? tr("sub.constitution", c.version, c.since) : tab() == 0 ? tr("form." + key(c.form)) : Component.literal(state().name);
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        records = 0;
    }

    // ------------------------------------------------------------------ tlačidlá

    @Override
    protected void widgets(int tab) {
        if (founding()) {
            if (tab < 3) main = primary(PW, tr("next"), () -> selectTab(tab + 1));
            if (tab == 3) {
                field(LX0, 66, PW, State.MAX_NAME, name, text("name_hint"), s -> name = s);
                field(LX0, 100, PW, Constitution.MAX_TITLE, draft.headTitle, text("title." + key(draft.form)), s -> draft.headTitle = s);
                main = primary(PW, tr("found", money(view().cost)), () -> sendDraft(Action.FOUND));
            }
            return;
        }
        switch (tab) {
            case 0 -> {
                switchButtons();
                if (!head()) return;
                field(RX0, 180, PW, State.MAX_NAME, name, state().name, s -> name = s);
                main = side(76, tr("rename"), () -> send(Action.RENAME, 0, name));
            }
            case 1 -> {
                if (!editor()) return;
                if (article == NAMES) {
                    field(RX0, 48, PW, Constitution.MAX_TITLE, draft.headTitle, text("title." + key(draft.form)), s -> draft.headTitle = s);
                    if (draft.council) field(RX0, 84, PW, Constitution.MAX_TITLE, draft.councilName, text("assembly." + key(draft.form)), s -> draft.councilName = s);
                }
                main = primary(112, tr(iDecide(Realm.decider(state(), Power.AMEND)) ? "amend" : "propose"), () -> sendDraft(Action.AMEND));
                second = side(60, tr("discard"), () -> pick(() -> draft = state().constitution.copy()));
            }
            case 2 -> {
                if (!head() || pool().isEmpty() || byCoalition()) return;
                main = primary(PW, tr(iDecide(Realm.appointer(state(), kind())) ? "appoint" : "nominate"), () -> send(office == 0 ? Action.CHANCELLOR : Action.JUDGE, candidate, ""));
            }
            case 3 -> {
                Motion m = selected();
                if (m == null) return;
                boolean open = m.status == Motion.Status.OPEN;
                if (view().sovereign && state().forceable(m))
                    main = button(RX0, Ui.ACTION_Y, 100, Ui.ACTION_H, tr(confirm ? "force_sure" : "force"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.FORCE, m.id, "")));
                if (open && (iDecide(m.holder) || leads(m))) {
                    Boolean line = iDecide(m.holder) ? null : m.lines.get(state().ledBy(minecraft.player.getUUID()).id);
                    button(RX0, 180, 86, Ui.ACTION_H, tr("vote.yes"), line != null && line ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> send(Action.LINE, m.id, "yes"));
                    button(RX0 + 90, 180, 86, Ui.ACTION_H, tr("vote.no"), line != null && !line ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> send(Action.LINE, m.id, "no"));
                }
                if (open && (head() || !m.by.isEmpty() && m.by.equals(view().me.name))) second = side(70, tr("withdraw"), () -> send(Action.WITHDRAW, m.id, ""));
            }
            case 4 -> {
                if (head()) main = primary(PW, tr("raise"), () -> sendDraft(Action.FLAG));
            }
            default -> {
            }
        }
    }

    private boolean iDecide(Holder h) { return minecraft.player.getUUID().equals(Realm.decidingPlayer(state(), h)); }

    @Override
    protected void refresh() {
        if (main == null || !loaded()) return;
        if (founding()) {
            main.active = tab() < 3 || name.strip().length() > 1 && view().funds >= view().cost;
            return;
        }
        State s = state();
        switch (tab()) {
            case 0 -> main.active = name.strip().length() > 1 && !name.strip().equals(s.name);
            case 1 -> {
                boolean changed = !draft.copy().clean().same(s.constitution);
                main.active = changed && s.open(Motion.Kind.AMEND) == null;
                second.active = changed;
            }
            case 2 -> main.active = s.open(kind()) == null;
            case 3 -> main.setMessage(tr(confirm ? "force_sure" : "force"));
            case 4 -> main.active = !flag.code().equals(s.flag.code());
            default -> {
            }
        }
    }

    /** Hráč vedie stranu, ktorá má v rade ľudí: určuje im, ako hlasovať. */
    private boolean leads(Motion m) {
        Party p = state().ledBy(minecraft.player.getUUID());
        return p != null && m.holder == Holder.COUNCIL && state().seats(p.id) > 0;
    }

    /** Kancelára určuje koalícia, nie hlava štátu. */
    private boolean byCoalition() { return office == 0 && state().constitution.parliamentary() && !state().council.isEmpty(); }

    // ------------------------------------------------------------------ obsah

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        if (founding()) {
            switch (tab) {
                case 0 -> forms(g);
                case 1 -> systems(g);
                case 2 -> flags(g, true);
                default -> summary(g);
            }
            return;
        }
        switch (tab) {
            case 0 -> overview(g);
            case 1 -> constitution(g);
            case 2 -> offices(g);
            case 3 -> council(g);
            default -> flags(g, head());
        }
    }

    // ---------------------------------------------------------------- založenie

    private void forms(GuiGraphicsExtractor g) {
        int y = Ui.TOP;
        for (Form f : Form.values()) {
            one(g, y, text("form." + key(f)), "", Ui.INK, f == draft.form, () -> pick(() -> draft = template(f)));
            y += 12;
        }
        y = para(g, tr("form." + key(draft.form) + ".text"), title(g, text("form." + key(draft.form)), Ui.RTOP), 5) + 6;
        label(g, tr("who_decides"), RX0, y);
        y += 11;
        for (Power p : Power.values()) line(g, text("power." + key(p)), holder(draft, draft.holder(p)), y + p.ordinal() * 12);
        line(g, text("next_head"), text("choice." + key(draft.choice)), y + 6 * 12 + 3);
    }

    /** Nová forma vymení rozdelenie moci, hospodárstvo, režim a vlastné názvy ostanú. */
    private Constitution template(Form f) {
        Constitution c = Constitution.of(f);
        c.model = draft.model;
        c.regime = draft.regime;
        c.wait = draft.wait;
        c.age = draft.age;
        c.term = draft.term;
        c.threshold = draft.threshold;
        c.initiative = draft.initiative;
        c.headTitle = draft.headTitle;
        c.councilName = draft.councilName;
        return c;
    }

    private void systems(GuiGraphicsExtractor g) {
        label(g, tr("model"), LX0, Ui.TOP);
        int y = Ui.TOP + 12;
        for (Model m : Model.values()) {
            one(g, y, text("model." + key(m)), text("market", m.market), Ui.INK_SOFT, m == draft.model, () -> pick(() -> draft.model = m));
            y += 12;
        }
        label(g, tr("regime"), LX0, y + 8);
        y += 20;
        for (Regime r : Regime.values()) {
            one(g, y, text("regime." + key(r)), "", Ui.INK, r == draft.regime, () -> pick(() -> draft.regime = r));
            y += 12;
        }
        y = para(g, tr("model." + key(draft.model) + ".text"), title(g, text("model." + key(draft.model)), Ui.RTOP), 6) + 8;
        para(g, tr("regime." + key(draft.regime) + ".text"), title(g, text("regime." + key(draft.regime)), y), 7);
    }

    private void summary(GuiGraphicsExtractor g) {
        label(g, tr("state_name"), LX0, Ui.TOP + 2);
        label(g, tr("head_title"), LX0, 88);
        left(g, tr("form"), text("form.short." + key(draft.form)), 124, Ui.INK);
        left(g, tr("model"), text("model." + key(draft.model)), 137, Ui.INK);
        left(g, tr("regime"), text("regime." + key(draft.regime)), 150, Ui.INK);
        left(g, tr("council"), draft.council ? councilName(draft) : text("none"), 163, Ui.INK);
        flag(g, flag, RX0, Ui.RTOP + 2, 2);
        int y = Ui.RTOP + 56;
        line(g, text("territory"), text("blocks", view().radius * 2 + 1), y);
        line(g, text("people"), Integer.toString(view().population), y + 13);
        line(g, text("deposit"), money(view().cost), y + 26);
        right(g, tr(view().purse ? "town_account" : "your_account"), money(view().funds), y + 39, view().funds < view().cost ? Ui.RED : Ui.INK);
        para(g, view().funds < view().cost ? tr("found.poor", money(view().cost - view().funds)) : tr(view().purse ? "found.town" : "found.text"), y + 56, 5);
    }

    // ---------------------------------------------------------------- štát

    private void overview(GuiGraphicsExtractor g) {
        State s = state();
        Constitution c = s.constitution;
        flag(g, s.flag, LX0, Ui.TOP, 2);
        int tx = LX0 + Flag.W * 2 + 10, tw = LX1 - tx;
        label(g, Component.literal(headTitle(c)), tx, Ui.TOP + 1);
        Ui.bold(g, font, Component.literal(s.headName), tx, Ui.TOP + 11, tw, Ui.INK);
        label(g, tr("office.chancellor"), tx, Ui.TOP + 27);
        Ui.wrap(g, font, Component.literal(s.chancellor == null ? text("vacant") : s.chancellor.name), tx, Ui.TOP + 37, tw, Ui.INK, 2);
        int y = Ui.TOP + 62;
        left(g, tr("people"), Integer.toString(s.population), y, Ui.INK);
        left(g, tr("treasury"), money(view().treasury), y + 11, Ui.INK);
        left(g, tr("model"), text("model." + key(c.model)), y + 22, Ui.INK);
        left(g, tr("regime"), text("regime." + key(c.regime)), y + 33, Ui.INK);
        left(g, tr("territory"), text("blocks", s.radius * 2 + 1), y + 44, Ui.INK);
        left(g, tr("centre"), s.x + ", " + s.z, y + 55, Ui.INK);
        if (head() && view().seat == 0) {
            row(g, LX0 - 2, y + 65, PW + 4, 12, false, () -> send(Action.SEAT, 0, ""));
            left(g, tr("seat.build"), money(view().seatCost), y + 66, Ui.STAMP);
        } else if (head() && view().seat == 2) {
            row(g, LX0 - 2, y + 65, PW + 4, 12, false, this::razeSeat);
            left(g, tr(confirm ? "seat.raze_sure" : "seat.raze"), text(confirm ? "sure" : "seat.2"), y + 66, confirm ? Ui.RED : Ui.STAMP);
        } else left(g, tr("seat"), text("seat." + view().seat), y + 66, Ui.INK);

        int top = head() ? advice(g, s) : Ui.RTOP;
        label(g, tr("chronicle"), RX0, top);
        int ry = top + 12, bottom = head() ? 165 : 208, i = s.records.size() - 1 - records;
        while (i >= 0 && ry + 45 <= bottom) {
            State.Entry e = s.records.get(i--);
            label(g, tr("day", e.day()), RX0, ry);
            ry += 10 + Ui.wrap(g, font, record(e), RX0, ry + 10, PW, Ui.INK, 3) + 3;
        }
        int shown = s.records.size() - records - 1 - i;
        if (i >= 0 || records > 0) {
            row(g, RX0 - 2, bottom - 1, PW + 4, 12, false, () -> records = records + shown >= s.records.size() ? 0 : records + shown);
            Ui.text(g, font, tr(i >= 0 ? "older" : "newest"), RX0, bottom, PW, Ui.STAMP);
        }
    }

    /** Prvý klik sa spýta, druhý dom zbúra. */
    public void razeSeat() { confirmed(() -> send(Action.RAZE_SEAT, 0, "")); }

    /** Rada pre hlavu štátu: čo dnes najviac horí a kam kliknúť. */
    private record Advice(String key, Object[] args, @org.jspecify.annotations.Nullable Window to, int tab) {
    }

    private List<Advice> advices(State s) {
        List<Advice> out = new java.util.ArrayList<>();
        long open = s.motions.stream().filter(m -> m.status == sk.realms.governance.core.Motion.Status.OPEN).count();
        long left = s.electionDay - view().day;
        if (view().crisis != null) out.add(new Advice("crisis", new Object[0], Window.UNREST, 0));
        if (s.taxes.values().stream().noneMatch(v -> v > 0)) out.add(new Advice("no_tax", new Object[0], Window.FINANCE, 0));
        if (!s.debts.isEmpty() || view().treasury < 0) out.add(new Advice("debt", new Object[0], Window.FINANCE, 0));
        if (open > 0) out.add(new Advice("motions", new Object[] {open}, null, 3));
        if (s.unrest >= 60) out.add(new Advice("unrest", new Object[] {s.unrest}, Window.UNREST, 0));
        if (s.mood < 40) out.add(new Advice("mood", new Object[] {s.mood}, Window.POLITICS, 0));
        if (s.chancellor == null) out.add(new Advice("chancellor", new Object[0], null, 2));
        if (left >= 0 && left <= 3 && s.electionDay > 0) out.add(new Advice("election", new Object[] {left}, Window.POLITICS, 0));
        return out;
    }

    /** Nakreslí najviac tri rady nad kronikou; klik prejde na miesto, kde sa vec rieši. Vráti, kde pokračuje kronika. */
    private int advice(GuiGraphicsExtractor g, State s) {
        List<Advice> all = advices(s);
        label(g, tr("advice"), RX0, Ui.RTOP);
        int y = Ui.RTOP + 12;
        if (all.isEmpty()) {
            Ui.text(g, font, tr("advice.none"), RX0, y, PW, Ui.GREEN);
            return y + 16;
        }
        for (Advice a : all.subList(0, Math.min(3, all.size()))) {
            row(g, RX0 - 2, y - 1, PW + 4, 12, false, () -> {
                if (a.to() == null) selectTab(a.tab());
                else send(Action.SWITCH, a.to().ordinal(), "");
            });
            g.fill(RX0, y + 2, RX0 + 4, y + 6, Ui.STAMP);
            Ui.text(g, font, tr("advice." + a.key(), a.args()), RX0 + 8, y, PW - 8, Ui.INK);
            y += 13;
        }
        return y + 5;
    }

    private Component record(State.Entry e) {
        if (!e.key().startsWith("law.")) return tr("record." + e.key(), e.args().stream().map(StateScreen::land).toArray());
        return tr("record.law", text(e.key().substring(0, e.key().lastIndexOf('.'))), text(e.key()));
    }

    // ---------------------------------------------------------------- ústava

    private void constitution(GuiGraphicsExtractor g) {
        Constitution now = state().constitution;
        int y = Ui.TOP;
        if (article < PAGE) {
            for (Power p : Power.values()) y = article(g, y, p.ordinal(), text("power." + key(p)), holder(draft, draft.holder(p)), draft.holder(p) != now.holder(p));
            y += 4;
            y = article(g, y, COUNCIL, text("council"), draft.council ? councilName(draft) : text("none"), draft.council != now.council);
            if (draft.council) y = article(g, y, SEATING, text("seating"), text("seating." + key(draft.seating)), draft.seating != now.seating);
            y = article(g, y, CHOICE, text("next_head"), text("choice." + key(draft.choice)), draft.choice != now.choice);
            article(g, y, FORM, text("form"), text("form.short." + key(draft.form)), draft.form != now.form);
        } else {
            y = article(g, y, MODEL, text("model"), text("model." + key(draft.model)), draft.model != now.model);
            y = article(g, y, REGIME, text("regime"), text("regime." + key(draft.regime)), draft.regime != now.regime);
            y = article(g, y, NAMES, text("head_title"), headTitle(draft), !headTitle(draft).equals(headTitle(now)) || !councilName(draft).equals(councilName(now)));
            y += 4;
            y = article(g, y, SUFFRAGE, text("suffrage"), text("suffrage." + key(draft.suffrage)), draft.suffrage != now.suffrage);
            y = article(g, y, WAIT, text("wait"), days(draft.wait), draft.wait != now.wait);
            y = article(g, y, AGE, text("age"), text("years", draft.age), draft.age != now.age);
            y = article(g, y, TERM, text("term"), days(draft.term), draft.term != now.term);
            y = article(g, y, THRESHOLD, text("threshold"), draft.threshold + " %", draft.threshold != now.threshold);
            article(g, y, INITIATIVE, text("initiative"), text(draft.initiative ? "initiative.on" : "initiative.off"), draft.initiative != now.initiative);
        }
        row(g, LX0 - 2, 183, PW + 4, 12, false, () -> pick(() -> article = article < PAGE ? PAGE : 0));
        Ui.text(g, font, tr(article < PAGE ? "articles.politics" : "articles.power"), LX0, 184, PW, Ui.STAMP);

        if (article < COUNCIL) {
            Power p = Power.values()[article];
            y = para(g, tr("power." + key(p) + ".text"), title(g, text("power." + key(p)), Ui.RTOP), 4) + 5;
            for (Holder h : Holder.values()) {
                if (h == Holder.COUNCIL && !draft.council) continue;
                y = option(g, y, holder(draft, h), draft.holder(p) == h, () -> draft.powers.put(p, h));
            }
            para(g, tr("holder." + key(draft.holder(p)) + ".text"), y + 5, 4);
        } else if (article == COUNCIL) {
            y = para(g, tr("council.text"), title(g, text("council"), Ui.RTOP), 6) + 5;
            y = option(g, y, text("council.yes"), draft.council, () -> draft.council = true);
            option(g, y, text("council.no"), !draft.council, () -> {
                draft.council = false;
                draft.clean();
            });
        } else if (article == SEATING) {
            y = title(g, text("seating"), Ui.RTOP);
            for (Seating v : Seating.values()) y = option(g, y, text("seating." + key(v)), draft.seating == v, () -> draft.seating = v);
            para(g, tr("seating." + key(draft.seating) + ".text"), y + 5, 5);
        } else if (article == SUFFRAGE) {
            y = title(g, text("suffrage"), Ui.RTOP);
            for (Suffrage v : Suffrage.values()) y = option(g, y, text("suffrage." + key(v)), draft.suffrage == v, () -> draft.suffrage = v);
            para(g, tr("suffrage." + key(draft.suffrage) + ".text"), y + 5, 5);
        } else if (article == WAIT) numbers(g, "wait", Constitution.WAITS, draft.wait, v -> days(v), v -> draft.wait = v);
        else if (article == AGE) numbers(g, "age", Constitution.AGES, draft.age, v -> text("years", v), v -> draft.age = v);
        else if (article == TERM) numbers(g, "term", Constitution.TERMS, draft.term, v -> days(v), v -> draft.term = v);
        else if (article == THRESHOLD) numbers(g, "threshold", Constitution.THRESHOLDS, draft.threshold, v -> v + " %", v -> draft.threshold = v);
        else if (article == INITIATIVE) {
            y = title(g, text("initiative"), Ui.RTOP);
            y = option(g, y, text("initiative.on"), draft.initiative, () -> draft.initiative = true);
            y = option(g, y, text("initiative.off"), !draft.initiative, () -> draft.initiative = false);
            para(g, tr("initiative.text"), y + 5, 6);
        } else if (article == CHOICE) {
            y = title(g, text("next_head"), Ui.RTOP);
            for (Choice c : Choice.values()) {
                if (c == Choice.COUNCIL && !draft.council) continue;
                y = option(g, y, text("choice." + key(c)), draft.choice == c, () -> draft.choice = c);
            }
            para(g, tr("choice." + key(draft.choice) + ".text"), y + 5, 4);
        } else if (article == MODEL) {
            y = title(g, text("model"), Ui.RTOP);
            for (Model m : Model.values()) y = option(g, y, text("model." + key(m)), draft.model == m, () -> draft.model = m);
            para(g, tr("model." + key(draft.model) + ".text"), y + 5, 6);
        } else if (article == REGIME) {
            y = title(g, text("regime"), Ui.RTOP);
            for (Regime r : Regime.values()) y = option(g, y, text("regime." + key(r)), draft.regime == r, () -> draft.regime = r);
            para(g, tr("regime." + key(draft.regime) + ".text"), y + 5, 8);
        } else if (article == FORM) {
            y = title(g, text("form"), Ui.RTOP);
            for (Form f : Form.values()) y = option(g, y, text("form." + key(f)), draft.form == f, () -> draft = template(f));
        } else {
            title(g, text("names"), Ui.RTOP);
            if (editor()) {
                label(g, tr("head_title"), RX0, 38);
                if (draft.council) label(g, tr("council_name"), RX0, 74);
            } else {
                line(g, text("head_title"), headTitle(now), 42);
                if (now.council) line(g, text("council"), councilName(now), 55);
            }
            para(g, tr("names.text"), 108, 4);
        }
        if (state().open(Motion.Kind.AMEND) != null) para(g, tr("amend_pending"), 186, 1);
        else if (editor() && article != FORM) para(g, tr("decides", holder(now, Realm.decider(state(), Power.AMEND))), 186, 1);
    }

    /** Číselný článok: povolené hodnoty pod sebou. */
    private void numbers(GuiGraphicsExtractor g, String name, int[] allowed, int now, java.util.function.IntFunction<String> show, java.util.function.IntConsumer change) {
        int y = title(g, text(name), Ui.RTOP);
        for (int v : allowed) y = option(g, y, show.apply(v), now == v, () -> change.accept(v));
        para(g, tr(name + ".text"), y + 5, 6);
    }

    /** Smie hráč skladať návrh ústavy: hlava štátu, kancelár a podľa zákona aj iní občania. */
    private boolean editor() { return loaded() && view().propose == Realm.Refusal.NONE; }

    private int article(GuiGraphicsExtractor g, int y, int index, String label, String value, boolean changed) {
        row(g, LX0 - 2, y - 1, PW + 4, 11, article == index, () -> pick(() -> article = index));
        kv(g, Component.literal(label), value, LX0, LX1, y, changed ? Ui.STAMP : Ui.INK);
        return y + 11;
    }

    /** Voľba s krúžkom; mimo hlavy štátu sa len ukazuje. */
    private int option(GuiGraphicsExtractor g, int y, String text, boolean on, Runnable change) {
        if (editor()) check(g, RX0, y, PW, Component.literal(text), on, () -> pick(change));
        else if (on) Ui.bold(g, font, Component.literal(text), RX0, y, PW, Ui.INK);
        else return y;
        return y + 12;
    }

    // ---------------------------------------------------------------- úrady

    private Motion.Kind kind() { return office == 0 ? Motion.Kind.CHANCELLOR : Motion.Kind.JUDGE; }

    private List<Person> pool() { return office == 0 ? state().chancellors : state().judges; }

    private void offices(GuiGraphicsExtractor g) {
        State s = state();
        office(g, Ui.TOP, 0, s.chancellor);
        office(g, Ui.TOP + 27, 1, s.judge);
        Person p = office == 0 ? s.chancellor : s.judge;
        int y = Ui.TOP + 60;
        if (p == null) Ui.wrap(g, font, tr("vacant.text"), LX0, y, PW, Ui.INK_SOFT, 4);
        else {
            // Klik na meno otvorí kartu človeka: povaha, nálada, čo si o hráčovi myslí.
            if (p.id != null && p.player == null) {
                row(g, LX0 - 2, y - 2, PW + 4, 11, false, () -> sk.realms.economy.client.PersonScreen.open(p.id));
                Ui.textRight(g, font, tr("person").getString(), LX1, y, Ui.STAMP);
            }
            label(g, Component.literal(p.name), LX0, y);
            String[] keys = {"skill", "honesty", "loyalty", "order", "market_view"};
            int[] values = {p.skill, p.honesty, p.loyalty, p.order, p.market};
            for (int i = 0; i < keys.length; i++) {
                y += 12;
                Ui.text(g, font, tr("trait." + keys[i]), LX0, y, 88, Ui.INK_SOFT);
                Ui.bar(g, LX0 + 90, y + 1, 54, 7, values[i] / 100.0, i > 2 ? 0xFF7FB0E0 : colour(values[i]));
                Ui.boldRight(g, font, values[i] + " %", LX1, y, Ui.INK);
            }
        }
        if (office == 1) Ui.wrap(g, font, s.courtX == null ? tr("court.desk") : tr("court.at", s.courtX, s.courtY, s.courtZ), LX0, 189, PW, Ui.INK_SOFT, 2);
        else Ui.wrap(g, font, tr("chancellor.text"), LX0, 189, PW, Ui.INK_SOFT, 2);

        if (byCoalition()) {
            para(g, tr("coalition.appoints"), title(g, text("office.chancellor"), Ui.RTOP), 8);
            return;
        }
        label(g, tr("candidates"), RX0, Ui.RTOP);
        y = Ui.RTOP + 13;
        List<Person> pool = pool();
        for (int i = 0; i < pool.size(); i++) {
            Person c = pool.get(i);
            int index = i;
            row(g, RX0 - 2, y - 2, PW + 4, 38, head() && candidate == i, () -> pick(() -> candidate = index));
            Ui.bold(g, font, Component.literal(c.name), RX0, y, PW, Ui.INK);
            Ui.text(g, font, tr("candidate.a", c.skill, c.honesty), RX0, y + 11, PW, Ui.INK_SOFT);
            Ui.text(g, font, tr("candidate.b", c.order, c.market), RX0, y + 22, PW, Ui.INK_SOFT);
            y += 41;
        }
        long fresh = s.candidatesSince + Realm.WEEK - view().day;
        Ui.wrap(g, font, tr("candidates.new", in(fresh)), RX0, 162, PW, Ui.INK_SOFT, 1);
        if (s.open(kind()) != null) para(g, tr("appoint_pending"), 174, 2);
        else if (head()) para(g, tr("decides", holder(s.constitution, Realm.appointer(s, kind()))), 174, 2);
    }

    private void office(GuiGraphicsExtractor g, int y, int index, @Nullable Person p) {
        two(g, y, text(index == 0 ? "office.chancellor" : "office.judge"), p == null ? text("vacant") : p.name, "", p == null ? "" : text("since", p.since),
                Ui.INK, Ui.INK_SOFT, office == index, () -> pick(() -> {
                    office = index;
                    candidate = 0;
                }));
    }

    // ---------------------------------------------------------------- rada

    private @Nullable Motion selected() {
        List<Motion> all = state().motions;
        return all.isEmpty() ? null : all.get(all.size() - 1 - Math.max(0, Math.min(all.size() - 1, motion)));
    }

    private void council(GuiGraphicsExtractor g) {
        State s = state();
        if (s.council.isEmpty()) Ui.wrap(g, font, tr("no_council"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 5);
        else {
            seats(g);
            int loyal = (int) s.council.stream().filter(p -> p.loyalty >= 50).count();
            Ui.text(g, font, tr("seats", s.council.size(), Math.round(100F * loyal / s.council.size())), LX0, 113, PW, Ui.INK);
            Ui.text(g, font, tr(s.constitution.elected() ? "next_election" : "renewal", in(s.electionDay - view().day)), LX0, 124, PW, Ui.INK_SOFT);
        }
        label(g, tr("motions"), LX0, 139);
        List<Motion> all = s.motions;
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("motions.none"), LX0, 151, PW, Ui.INK_SOFT, 3);
            para(g, tr("motions.text"), title(g, text("motions"), Ui.RTOP), 12);
            return;
        }
        int first = motion / MOTION_ROWS * MOTION_ROWS, y = 150;
        for (int i = first; i < Math.min(all.size(), first + MOTION_ROWS); i++) {
            Motion m = all.get(all.size() - 1 - i);
            int index = i;
            two(g, y, motionName(m), text("status." + key(m.status)), "", text("day", m.day), Ui.INK, Ui.INK_SOFT, motion == i, () -> pick(() -> motion = index));
            y += 25;
        }
        if (all.size() > MOTION_ROWS) {
            int pages = (all.size() + MOTION_ROWS - 1) / MOTION_ROWS, page = first / MOTION_ROWS;
            row(g, LX0 - 2, y - 1, PW + 4, 11, false, () -> pick(() -> motion = (page + 1) % pages * MOTION_ROWS));
            Ui.text(g, font, Component.translatable("realms_economy.exchange.more", page + 1, pages), LX0, y, PW, Ui.STAMP);
        }
        motion(g, selected());
    }

    private void motion(GuiGraphicsExtractor g, Motion m) {
        Constitution c = state().constitution;
        int y = Ui.RTOP + Ui.wrap(g, font, Component.literal(motionName(m)), RX0, Ui.RTOP, PW, Ui.INK, 2) + 4;
        if (!m.by.isEmpty()) {
            line(g, text("proposed_by"), m.by, y);
            y += 12;
        }
        line(g, text("decided_by"), holder(c, m.holder), y);
        line(g, text("needed"), m.needed + " %", y + 12);
        boolean open = m.status == Motion.Status.OPEN;
        int value = open ? view().estimates.getOrDefault(m.id, 0) : m.percent();
        if (m.law != null) {
            y += 27;
            label(g, Component.literal(text("law." + key(m.law))), RX0, y);
            Ui.bold(g, font, tr("law." + key(m.law) + "." + m.option), RX0, y + 10, PW, Ui.INK);
            y -= 5;
        } else if (m.tax != null) {
            line(g, text("tax.today"), state().tax(m.tax) + " %", y + 24);
            y += 12;
        }
        if (open && Realm.decidingPlayer(state(), m.holder) != null) {
            para(g, tr("waits_for", holder(c, m.holder)), y + 28, 3);
            return;
        }
        if (open || m.total > 0) {
            y += 28;
            big(g, value + " %", tr(open ? "estimate" : "in_favour"), y, value >= m.needed ? Ui.GREEN : Ui.RED);
            Ui.bar(g, RX0, y + 19, PW, 9, value / 100.0, value >= m.needed ? Ui.GREEN : Ui.RED);
            int mark = RX0 + PW * m.needed / 100;
            g.fill(mark, y + 17, mark + 1, y + 30, Ui.INK);
            y += 34;
        } else y += 28;
        if (open && m.draft != null) {
            label(g, tr("changes"), RX0, y);
            List<String> changes = changes(c, m.draft);
            int shown = Math.min(changes.size(), changes.size() > 6 ? 5 : 6);
            for (int i = 0; i < shown; i++) Ui.text(g, font, changes.get(i), RX0, y + 11 + i * 11, PW, Ui.INK);
            if (shown < changes.size()) Ui.text(g, font, tr("changes.more", changes.size() - shown), RX0, y + 11 + shown * 11, PW, Ui.INK_SOFT);
        } else if (m.budget != null && (open || m.total == 0)) {
            for (Spend x : Spend.values()) line(g, text("spend." + key(x)), m.budget.getOrDefault(x, 0) + " %", y + x.ordinal() * 12);
        } else if (!open) {
            if (!m.why.isEmpty()) y = para(g, tr("why", text("reason." + m.why)), y, 2) + 2;
            if (!m.whyNot.isEmpty()) y = para(g, tr("why_not", text("reason." + m.whyNot)), y, 2) + 2;
            para(g, tr("status." + key(m.status) + ".text"), y + 2, 4);
        } else para(g, tr("vote_tomorrow"), y, 3);
    }

    /** Čo by návrh zmenil oproti dnešnej ústave. */
    private List<String> changes(Constitution a, Constitution b) {
        List<String> out = new ArrayList<>();
        if (a.form != b.form) out.add(text("form.short." + key(b.form)));
        for (Power p : Power.values()) if (a.holder(p) != b.holder(p)) out.add(text("change", text("power." + key(p)), holder(b, b.holder(p))));
        if (a.council != b.council) out.add(text(b.council ? "council.yes" : "council.no"));
        if (a.choice != b.choice) out.add(text("change", text("next_head"), text("choice." + key(b.choice))));
        if (b.council && a.seating != b.seating) out.add(text("change", text("seating"), text("seating." + key(b.seating))));
        if (a.suffrage != b.suffrage) out.add(text("change", text("suffrage"), text("suffrage." + key(b.suffrage))));
        if (a.wait != b.wait) out.add(text("change", text("wait"), days(b.wait)));
        if (a.age != b.age) out.add(text("change", text("age"), text("years", b.age)));
        if (a.term != b.term) out.add(text("change", text("term"), days(b.term)));
        if (a.threshold != b.threshold) out.add(text("change", text("threshold"), b.threshold + " %"));
        if (a.initiative != b.initiative) out.add(text("change", text("initiative"), text(b.initiative ? "initiative.on" : "initiative.off")));
        if (a.model != b.model) out.add(text("change", text("model"), text("model." + key(b.model))));
        if (a.regime != b.regime) out.add(text("change", text("regime"), text("regime." + key(b.regime))));
        if (!headTitle(a).equals(headTitle(b))) out.add(text("change", text("head_title"), headTitle(b)));
        if (b.council && !councilName(a).equals(councilName(b))) out.add(text("change", text("council"), councilName(b)));
        return out;
    }

    // ---------------------------------------------------------------- vlajka

    private void flags(GuiGraphicsExtractor g, boolean edit) {
        if (!edit) {
            flag(g, state().flag, LX0, Ui.TOP, 4);
            para(g, tr("flag.text"), Ui.RTOP, 6);
            return;
        }
        label(g, tr("flag.layout"), LX0, Ui.TOP);
        Flag.Layout[] layouts = Flag.Layout.values();
        for (int i = 0; i < layouts.length; i++) {
            Flag f = Flag.of(layouts[i], flag.a, flag.b, flag.c, Flag.Emblem.NONE, 0);
            Flag.Layout l = layouts[i];
            tile(g, LX0 + i % 5 * 35, Ui.TOP + 11 + i / 5 * 26, 34, 24, flag.layout == l, () -> flag.layout = l);
            small(g, f, LX0 + i % 5 * 35 + 2, Ui.TOP + 13 + i / 5 * 26);
        }
        label(g, tr("flag.emblem"), LX0, 122);
        Flag.Emblem[] emblems = Flag.Emblem.values();
        for (int i = 0; i < emblems.length; i++) {
            Flag.Emblem e = emblems[i];
            int x = LX0 + i % 6 * 29, y = 133 + i / 6 * 21;
            tile(g, x, y, 28, 19, flag.emblem == e, () -> flag.emblem = e);
            if (e == Flag.Emblem.NONE) g.fill(x + 10, y + 9, x + 18, y + 10, Ui.INK_SOFT);
            else emblem(g, e, x + 8, y + 4);
        }
        flag(g, flag, RX0 + 16, Ui.RTOP, 4);
        String[] keys = {"flag.a", "flag.b", "flag.c", "flag.mark"};
        int[] now = {flag.a, flag.b, flag.c, flag.mark};
        for (int i = 0; i < 4; i++) {
            int y = 126 + i * 18, index = i;
            Ui.text(g, font, tr(keys[i]), RX0, y + 1, 42, Ui.INK_SOFT);
            for (int c = 0; c < Flag.COLORS.length; c++) {
                int x = RX0 + 44 + c * 11, value = c;
                row(g, x, y, 11, 12, false, () -> pick(() -> colour(index, value)));
                g.fill(x, y, x + 10, y + 11, now[i] == c ? Ui.INK : Ui.CARD_EDGE);
                g.fill(x + (now[i] == c ? 2 : 1), y + (now[i] == c ? 2 : 1), x + (now[i] == c ? 8 : 9), y + (now[i] == c ? 9 : 10), 0xFF000000 | Flag.COLORS[c]);
            }
        }
    }

    private void colour(int index, int value) {
        switch (index) {
            case 0 -> flag.a = value;
            case 1 -> flag.b = value;
            case 2 -> flag.c = value;
            default -> flag.mark = value;
        }
    }

    private void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on, Runnable change) {
        row(g, x, y, w, h, false, () -> pick(change));
        g.fill(x, y, x + w, y + h, on ? Ui.STAMP : Ui.CARD_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? Ui.PAPER_HI : Ui.PAPER_CARD);
    }

    private static void emblem(GuiGraphicsExtractor g, Flag.Emblem e, int x, int y) {
        for (int py = 0; py < 11; py++) for (int px = 0; px < 11; px++) if (e.at(px, py)) g.fill(x + px, y + py, x + px + 1, y + py + 1, Ui.INK);
    }

    /** Náhľad rozloženia 30 × 20 bodov. */
    private static void small(GuiGraphicsExtractor g, Flag f, int x, int y) { paint(g, f, x, y, 30, 20, 1); }

    static void flag(GuiGraphicsExtractor g, Flag f, int x, int y, int scale) {
        g.fill(x - 1, y - 1, x + Flag.W * scale + 1, y + Flag.H * scale + 1, Ui.INK);
        paint(g, f, x, y, Flag.W, Flag.H, scale);
    }

    /** Vodorovné pásy rovnakej farby sa kreslia naraz. */
    private static void paint(GuiGraphicsExtractor g, Flag f, int x, int y, int w, int h, int scale) {
        for (int py = 0; py < h; py++) {
            int fy = py * Flag.H / h;
            for (int px = 0; px < w; ) {
                int rgb = f.pixel(px * Flag.W / w, fy), end = px + 1;
                while (end < w && f.pixel(end * Flag.W / w, fy) == rgb) end++;
                g.fill(x + px * scale, y + py * scale, x + end * scale, y + (py + 1) * scale, 0xFF000000 | rgb);
                px = end;
            }
        }
    }

    // ---------------------------------------------------------------- snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int article, int office, @Nullable Form form, @Nullable Flag flag, @Nullable String name) {
        this.article = article;
        this.office = office;
        if (form != null) draft = template(form);
        if (flag != null) this.flag = flag;
        if (name != null) this.name = name;
        changed();
    }

    public void hold(Power power, Holder holder) { pick(() -> draft.powers.put(power, holder)); }

}

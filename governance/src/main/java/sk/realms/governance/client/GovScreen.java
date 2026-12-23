package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.LedgerScreen;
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
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/**
 * Správa štátu. Bez štátu sprievodca založením (forma, moc a trh, vlajka, založenie), so štátom prehľad, ústava, úrady,
 * rada a vlajka. Návrhy sa skladajú tu, o všetkom rozhoduje server.
 */
public class GovScreen extends LedgerScreen<GovMenu> {
    /** Riadky ústavy: šesť právomocí a za nimi ostatné články. */
    private static final int COUNCIL = Power.values().length, CHOICE = COUNCIL + 1, MODEL = COUNCIL + 2, REGIME = COUNCIL + 3, FORM = COUNCIL + 4, NAMES = COUNCIL + 5;
    private static final int GOOD = 60, WEAK = 40, MOTION_ROWS = 3;

    private @Nullable GovView seen;
    private Constitution draft = Constitution.of(Form.CONSTITUTIONAL_MONARCHY);
    private Flag flag = new Flag();
    private String name = "";
    private int article, office, candidate, motion, records;

    public GovScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "state"); }

    // ------------------------------------------------------------------ údaje

    private GovView view() { return menu.view(); }

    private State state() { return view().state; }

    private boolean founding() { return loaded() && view().state == null; }

    private boolean head() { return loaded() && view().head; }

    @Override
    protected boolean loaded() { return menu.view() != null; }

    @Override
    protected long balance() { return state() == null ? view().funds : view().treasury; }

    @Override
    protected Status message() { return view().message.isEmpty() ? null : new Status(Component.translatable(view().message), view().ok); }

    @Override
    protected Component tr(String key, Object... args) { return Component.translatable("realms_governance." + key, args); }

    private String text(String key, Object... args) { return I18n.get("realms_governance." + key, args); }

    private static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    private String holder(Constitution c, Holder h) { return h == Holder.HEAD ? headTitle(c) : h == Holder.COUNCIL ? councilName(c) : text("holder." + key(h)); }

    private String headTitle(Constitution c) { return c.headTitle.isEmpty() ? text("title." + key(c.form)) : c.headTitle; }

    private String councilName(Constitution c) { return c.councilName.isEmpty() ? text("assembly." + key(c.form)) : c.councilName; }

    private void send(Action action, int number, String text) { ClientPacketDistributor.sendToServer(GovNetwork.Request.of(menu.containerId, action, number, text)); }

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

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof EditBox b && b.isFocused() && !event.isEscape()) {
            b.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private void field(int x, int y, int w, int max, String value, String hint, Consumer<String> changed) {
        EditBox b = addRenderableWidget(new EditBox(font, gx(x), gy(y), w, 16, tr("field")));
        b.setMaxLength(max);
        b.setValue(value);
        b.setHint(Component.literal(hint).withStyle(st -> st.withColor(Ui.INK_DISABLED).withoutShadow()));
        b.setResponder(s -> {
            changed.accept(s);
            refresh();
        });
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
                if (!head()) return;
                field(RX0, 180, PW, State.MAX_NAME, name, state().name, s -> name = s);
                main = side(76, tr("rename"), () -> send(Action.RENAME, 0, name));
            }
            case 1 -> {
                if (!head()) return;
                if (article == NAMES) {
                    field(RX0, 48, PW, Constitution.MAX_TITLE, draft.headTitle, text("title." + key(draft.form)), s -> draft.headTitle = s);
                    if (draft.council) field(RX0, 84, PW, Constitution.MAX_TITLE, draft.councilName, text("assembly." + key(draft.form)), s -> draft.councilName = s);
                }
                main = primary(112, tr(headDecides(Power.AMEND) ? "amend" : "propose"), () -> sendDraft(Action.AMEND));
                second = side(60, tr("discard"), () -> pick(() -> draft = state().constitution.copy()));
            }
            case 2 -> {
                if (!head() || pool().isEmpty()) return;
                main = primary(PW, tr(headDecides(Power.APPOINT) ? "appoint" : "nominate"), () -> send(office == 0 ? Action.CHANCELLOR : Action.JUDGE, candidate, ""));
            }
            case 3 -> {
                Motion m = selected();
                if (m == null) return;
                boolean open = m.status == Motion.Status.OPEN;
                if (view().sovereign && (open || m.status == Motion.Status.REJECTED && m == state().motions.getLast()))
                    main = button(RX0, Ui.ACTION_Y, 100, Ui.ACTION_H, tr(confirm ? "force_sure" : "force"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.FORCE, m.id, "")));
                if (open && head()) second = side(70, tr("withdraw"), () -> send(Action.WITHDRAW, m.id, ""));
            }
            case 4 -> {
                if (head()) main = primary(PW, tr("raise"), () -> sendDraft(Action.FLAG));
            }
            default -> {
            }
        }
    }

    private boolean headDecides(Power p) { return Realm.decider(state(), p) == Holder.HEAD; }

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

    private int title(GuiGraphicsExtractor g, String text, int y) {
        Ui.title(g, font, Component.literal(text), RX0, y, PW, Ui.INK);
        return y + 17;
    }

    private int para(GuiGraphicsExtractor g, Component text, int y, int lines) { return y + Ui.wrap(g, font, text, RX0, y, PW, Ui.INK_SOFT, lines); }

    private void line(GuiGraphicsExtractor g, String label, String value, int y) { right(g, Component.literal(label), value, y, Ui.INK); }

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
        right(g, tr("your_account"), money(view().funds), y + 39, view().funds < view().cost ? Ui.RED : Ui.INK);
        para(g, tr("found.text"), y + 56, 5);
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
        left(g, tr("treasury"), money(view().treasury), y + 13, Ui.INK);
        left(g, tr("model"), text("model." + key(c.model)), y + 26, Ui.INK);
        left(g, tr("regime"), text("regime." + key(c.regime)), y + 39, Ui.INK);
        left(g, tr("territory"), text("blocks", s.radius * 2 + 1), y + 52, Ui.INK);
        left(g, tr("centre"), s.x + ", " + s.z, y + 65, Ui.INK);
        left(g, tr("founded_day"), text("day", s.founded), y + 78, Ui.INK);

        label(g, tr("chronicle"), RX0, Ui.RTOP);
        int ry = Ui.RTOP + 12, bottom = head() ? 165 : 208, i = s.records.size() - 1 - records;
        while (i >= 0 && ry + 34 <= bottom) {
            State.Entry e = s.records.get(i--);
            label(g, tr("day", e.day()), RX0, ry);
            ry += 10 + Ui.wrap(g, font, tr("record." + e.key(), e.args().toArray()), RX0, ry + 10, PW, Ui.INK, 2) + 3;
        }
        int shown = s.records.size() - records - 1 - i;
        if (i >= 0 || records > 0) {
            row(g, RX0 - 2, bottom - 1, PW + 4, 12, false, () -> records = records + shown >= s.records.size() ? 0 : records + shown);
            Ui.text(g, font, tr(i >= 0 ? "older" : "newest"), RX0, bottom, PW, Ui.STAMP);
        }
    }

    // ---------------------------------------------------------------- ústava

    private void constitution(GuiGraphicsExtractor g) {
        Constitution now = state().constitution;
        int y = Ui.TOP;
        for (Power p : Power.values()) y = article(g, y, p.ordinal(), text("power." + key(p)), holder(draft, draft.holder(p)), draft.holder(p) != now.holder(p));
        y += 3;
        y = article(g, y, COUNCIL, text("council"), draft.council ? councilName(draft) : text("none"), draft.council != now.council);
        y = article(g, y, CHOICE, text("next_head"), text("choice." + key(draft.choice)), draft.choice != now.choice);
        y = article(g, y, MODEL, text("model"), text("model." + key(draft.model)), draft.model != now.model);
        y = article(g, y, REGIME, text("regime"), text("regime." + key(draft.regime)), draft.regime != now.regime);
        y = article(g, y, FORM, text("form"), text("form.short." + key(draft.form)), draft.form != now.form);
        article(g, y, NAMES, text("head_title"), headTitle(draft), !headTitle(draft).equals(headTitle(now)) || !councilName(draft).equals(councilName(now)));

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
            if (head()) {
                label(g, tr("head_title"), RX0, 38);
                if (draft.council) label(g, tr("council_name"), RX0, 74);
            } else {
                line(g, text("head_title"), headTitle(now), 42);
                if (now.council) line(g, text("council"), councilName(now), 55);
            }
            para(g, tr("names.text"), 108, 4);
        }
        if (state().open(Motion.Kind.AMEND) != null) para(g, tr("amend_pending"), 186, 1);
        else if (head() && article != FORM) para(g, tr("decides", holder(now, Realm.decider(state(), Power.AMEND))), 186, 1);
    }

    private int article(GuiGraphicsExtractor g, int y, int index, String label, String value, boolean changed) {
        row(g, LX0 - 2, y - 1, PW + 4, 11, article == index, () -> pick(() -> article = index));
        kv(g, Component.literal(label), value, LX0, LX1, y, changed ? Ui.STAMP : Ui.INK);
        return y + 11;
    }

    /** Voľba s krúžkom; mimo hlavy štátu sa len ukazuje. */
    private int option(GuiGraphicsExtractor g, int y, String text, boolean on, Runnable change) {
        if (head()) check(g, RX0, y, PW, Component.literal(text), on, () -> pick(change));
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
            label(g, Component.literal(p.name), LX0, y);
            String[] keys = {"skill", "honesty", "loyalty", "order", "market_view"};
            int[] values = {p.skill, p.honesty, p.loyalty, p.order, p.market};
            for (int i = 0; i < keys.length; i++) {
                y += 12;
                Ui.text(g, font, tr("trait." + keys[i]), LX0, y, 88, Ui.INK_SOFT);
                Ui.bar(g, LX0 + 90, y + 1, 54, 7, values[i] / 100.0, i > 2 ? 0xFF2F6FA8 : colour(values[i]));
                Ui.boldRight(g, font, values[i] + " %", LX1, y, Ui.INK);
            }
        }
        if (office == 1) Ui.wrap(g, font, s.courtX == null ? tr("court.desk") : tr("court.at", s.courtX, s.courtY, s.courtZ), LX0, 189, PW, Ui.INK_SOFT, 2);
        else Ui.wrap(g, font, tr("chancellor.text"), LX0, 189, PW, Ui.INK_SOFT, 2);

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
        else if (head()) para(g, tr("decides", holder(s.constitution, appointer())), 174, 2);
    }

    /** O kancelárovi nerozhoduje kancelár sám ({@link Realm#appoint}). */
    private Holder appointer() {
        Holder h = Realm.decider(state(), Power.APPOINT);
        return office == 0 && h == Holder.GOVERNMENT ? state().council.isEmpty() ? Holder.HEAD : Holder.COUNCIL : h;
    }

    private void office(GuiGraphicsExtractor g, int y, int index, @Nullable Person p) {
        two(g, y, text(index == 0 ? "office.chancellor" : "office.judge"), p == null ? text("vacant") : p.name, "", p == null ? "" : text("since", p.since),
                Ui.INK, Ui.INK_SOFT, office == index, () -> pick(() -> {
                    office = index;
                    candidate = 0;
                }));
    }

    private static int colour(int percent) { return percent >= GOOD ? 0xFF4E8A3A : percent >= WEAK ? 0xFFD9A92B : 0xFF9B2C1F; }

    // ---------------------------------------------------------------- rada

    private @Nullable Motion selected() {
        List<Motion> all = state().motions;
        return all.isEmpty() ? null : all.get(all.size() - 1 - Math.max(0, Math.min(all.size() - 1, motion)));
    }

    private void council(GuiGraphicsExtractor g) {
        State s = state();
        if (s.council.isEmpty()) Ui.wrap(g, font, tr("no_council"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 5);
        else {
            seats(g, s.council);
            int loyal = (int) s.council.stream().filter(p -> p.loyalty >= 50).count();
            Ui.text(g, font, tr("seats", s.council.size(), Math.round(100F * loyal / s.council.size())), LX0, 113, PW, Ui.INK);
            Ui.text(g, font, tr("renewal", in(s.councilSince + Realm.TERM - view().day)), LX0, 124, PW, Ui.INK_SOFT);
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

    private String motionName(Motion m) { return m.person == null ? text("motion.amend") : text("motion." + key(m.kind), m.person.name); }

    private void motion(GuiGraphicsExtractor g, Motion m) {
        Constitution c = state().constitution;
        int y = Ui.RTOP + Ui.wrap(g, font, Component.literal(motionName(m)), RX0, Ui.RTOP, PW, Ui.INK, 2) + 4;
        line(g, text("decided_by"), holder(c, m.holder), y);
        line(g, text("needed"), m.needed + " %", y + 12);
        boolean open = m.status == Motion.Status.OPEN;
        int value = open ? view().estimates.getOrDefault(m.id, 0) : m.percent();
        if (open || m.total > 0) {
            y += 28;
            big(g, value + " %", tr(open ? "estimate" : "in_favour"), y, value >= m.needed ? Ui.GREEN : Ui.RED);
            Ui.bar(g, RX0, y + 19, PW, 9, value / 100.0, value >= m.needed ? 0xFF4E8A3A : 0xFF9B2C1F);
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
        if (a.model != b.model) out.add(text("change", text("model"), text("model." + key(b.model))));
        if (a.regime != b.regime) out.add(text("change", text("regime"), text("regime." + key(b.regime))));
        if (!headTitle(a).equals(headTitle(b))) out.add(text("change", text("head_title"), headTitle(b)));
        if (b.council && !councilName(a).equals(councilName(b))) out.add(text("change", text("council"), councilName(b)));
        return out;
    }

    /** Polkruh kresiel; farba podľa oddanosti hlave štátu. */
    private void seats(GuiGraphicsExtractor g, List<Person> all) {
        List<Person> sorted = all.stream().sorted(java.util.Comparator.comparingInt(p -> -p.loyalty)).toList();
        int n = sorted.size(), rows = n < 8 ? 1 : n < 24 ? 2 : n < 50 ? 3 : n < 90 ? 4 : 6, size = n < 50 ? 8 : n < 90 ? 6 : 4;
        double inner = n < 8 ? 40 : 58 - rows * (size + 1.6), total = 0;
        for (int r = 0; r < rows; r++) total += inner + r * (size + 1.6);
        // Kreslá sa rozdelia medzi rady podľa ich dĺžky a zoradia podľa uhla, aby farby tvorili výseky.
        List<double[]> places = new ArrayList<>();
        int left = n;
        for (int r = 0; r < rows; r++) {
            double radius = inner + r * (size + 1.6);
            int k = r == rows - 1 ? left : (int) Math.round(n * radius / total);
            left -= k;
            for (int i = 0; i < k; i++) {
                double a = k == 1 ? Math.PI / 2 : Math.PI * i / (k - 1);
                places.add(new double[]{a, radius});
            }
        }
        places.sort(java.util.Comparator.comparingDouble(p -> p[0]));
        int cx = (LX0 + LX1) / 2, cy = 106;
        for (int i = 0; i < n; i++) {
            double[] p = places.get(i);
            int x = (int) Math.round(cx - Math.cos(p[0]) * p[1] * 1.3) - size / 2, y = (int) Math.round(cy - Math.sin(p[0]) * p[1] * .85) - size / 2;
            g.fill(x, y, x + size, y + size, Ui.INK);
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, colour(sorted.get(i).loyalty));
        }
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
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? Ui.ROW_SELECTED : Ui.PAPER_CARD);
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

    public void pressMain() { if (main != null && main.active) main.onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0)); }
}

package sk.realms.civilization.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.client.CivScreen.Tab;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.DenSnapshot;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/** Stránky kamenného paláca: večer, ľudia a ich dlhy, tajomstvá, pivnica; v radnici k nim patrí zákon. */
final class DenPages {
    static final int ROWS = 9;
    private static final int SOFT = Ui.INK_SOFT, ROW_H = 15;
    private static final int[] PRESSURE = {25, 50, 100, 200};
    private static final String[] SKILLS = {"dance", "talk", "silence", "loyalty", "misery"};

    private final CivScreen ui;
    private @Nullable UUID person, secret;
    private boolean hiring;
    private int percent = 50;

    DenPages(CivScreen ui) { this.ui = ui; }

    static boolean has(Tab t) { return t == Tab.DEN || t == Tab.PEOPLE || t == Tab.SECRETS || t == Tab.CELLAR || t == Tab.LAW; }

    String shape(CivSnapshot s) {
        DenSnapshot d = s.den();
        StringBuilder out = new StringBuilder().append(d.open()).append(d.price()).append('/').append(d.hide()).append(d.law()).append(d.people().size()).append(',').append(d.offers().size()).append(',').append(d.secrets().size())
                .append(d.meeting().map(DenSnapshot.MeetingLine::id)).append(d.letter());
        if (person(s) instanceof DenSnapshot.PersonLine p) out.append(p.id()).append(p.post()).append(p.terms());
        if (secret(s) instanceof DenSnapshot.SecretLine k) out.append(k.id()).append(k.stage());
        return out.toString();
    }

    private static String tr(String key, Object... args) { return CivScreen.tr("realms_civilization." + key, args); }
    private static Component text(String key, Object... args) { return Component.translatable("realms_civilization." + key, args); }
    private static String euro(long v) { return MoneyPages.euro(v); }
    private Font font() { return ui.font(); }

    // ------------------------------------------------------------------ výbery

    /** Pre scenár snímok. */
    void show(@Nullable UUID who, boolean hire) {
        person = who;
        secret = who;
        hiring = hire;
        ui.refresh();
    }

    /** Ľavý zoznam ľudí: najprv ľudia domu, potom ponuky na odkúpenie; pri nábore dospelí obyvatelia mimo domu. */
    private List<Object> rows(CivSnapshot s) {
        if (hiring) return new ArrayList<>(s.citizens().stream().filter(c -> c.age() >= House.MIN_AGE && c.job() != Job.HOST.ordinal())
                .sorted(java.util.Comparator.comparingInt((CivSnapshot.CitizenLine c) -> c.job() == Job.NONE.ordinal() ? 0 : 1).thenComparing(CivSnapshot.CitizenLine::name)).toList());
        List<Object> out = new ArrayList<>(s.den().people());
        out.addAll(s.den().offers());
        return out;
    }

    private static UUID id(Object row) {
        return switch (row) {
            case DenSnapshot.PersonLine p -> p.id();
            case DenSnapshot.OfferLine o -> o.id();
            case CivSnapshot.CitizenLine c -> c.id();
            default -> CivSnapshot.NONE;
        };
    }

    private @Nullable Object person(CivSnapshot s) {
        List<Object> all = rows(s);
        for (Object o : all) if (id(o).equals(person)) return o;
        return all.isEmpty() ? null : all.getFirst();
    }

    private DenSnapshot.@Nullable SecretLine secret(CivSnapshot s) {
        for (DenSnapshot.SecretLine k : s.den().secrets()) if (k.id().equals(secret)) return k;
        return s.den().secrets().isEmpty() ? null : s.den().secrets().getFirst();
    }

    int listSize(CivSnapshot s, Tab t) { return t == Tab.PEOPLE ? rows(s).size() : t == Tab.SECRETS ? s.den().secrets().size() : 0; }

    boolean click(CivSnapshot s, Tab tab, int x, int y) {
        if (tab != Tab.PEOPLE && tab != Tab.SECRETS || x < Ui.LX0 || x >= Ui.LX1 || y < 0 || y >= ROWS * ROW_H) return false;
        int i = ui.scrolled() + y / ROW_H;
        if (i >= listSize(s, tab)) return false;
        if (tab == Tab.PEOPLE) person = id(rows(s).get(i));
        else secret = s.den().secrets().get(i).id();
        ui.confirm(false);
        ui.refresh();
        return true;
    }

    // ------------------------------------------------------------------ ovládanie

    void init(CivSnapshot s, Tab tab) {
        DenSnapshot d = s.den();
        if (tab == Tab.LAW) {
            int[] now = {d.law(), s.ring().alcoholLaw(), s.ring().substanceLaw()};
            String[] about = {"", "alcohol", "substances"};
            for (int i = 0; i < 3; i++) for (Admin.Law l : Admin.Law.values()) {
                String which = about[i];
                ui.add(Ui.LX0 + l.ordinal() * 59, Ui.TOP + 12 + i * 47, 57, 15, text("law." + key(l)), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEN_LAW, null, l.ordinal(), which)).selected(now[i] == l.ordinal()).active = s.owner();
            }
            return;
        }
        if (!d.built()) return;
        switch (tab) {
            case DEN -> {
                if (!s.owner()) return;
                ui.add(Ui.LX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text(d.open() ? "den.close" : "den.open"), d.open() ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> set("open", 0));
                step(130, "price", d.price(), 10);
                step(163, "hide", d.hide(), 5);
                ui.add(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text("den.owner"), UiButton.Kind.SECONDARY, () -> ui.employer(d.site()));
            }
            case PEOPLE -> people(s);
            case SECRETS -> {
                DenSnapshot.SecretLine k = secret(s);
                if (!s.owner() || k == null) return;
                for (int i = 0; i < PRESSURE.length; i++) {
                    int p = PRESSURE[i];
                    ui.add(Ui.RX0 + i * 45, 146, 41, 14, Component.literal(p + " %"), UiButton.Kind.SECONDARY, () -> {
                        percent = p;
                        ui.refresh();
                    }).selected(percent == p);
                }
                ui.add(Ui.RX0, 163, 176, 15, text("secret.press", euro(Math.max(1, k.full() * percent / 100))), UiButton.Kind.DANGER, () -> secret(k, "press", percent));
                ui.add(Ui.RX0, 181, 87, 15, text("secret.sell"), UiButton.Kind.PRIMARY, () -> secret(k, "sell", 0));
                ui.add(Ui.RX0 + 89, 181, 87, 15, text("secret.check"), UiButton.Kind.SECONDARY, () -> secret(k, "check", 0)).active = k.stage() == 0;
                ui.add(Ui.RX0, 199, 87, 15, text("secret.hand"), UiButton.Kind.SECONDARY, () -> secret(k, "hand", 0));
                ui.add(Ui.RX0 + 89, 199, 87, 15, text("secret.burn"), UiButton.Kind.SECONDARY, () -> secret(k, "burn", 0));
            }
            case CELLAR -> {
                if (!s.owner()) return;
                d.meeting().ifPresent(m -> {
                    for (int i = 0; i < 3; i++) {
                        int c = i;
                        ui.add(Ui.LX0, 116 + i * 33, Ui.PAGE_W, 16, text(meeting(m) + "." + i), i == 0 ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEN_MEETING, m.id(), c, ""));
                    }
                });
                d.letter().ifPresent(l -> {
                    for (int i = 0; i < 3; i++) {
                        int c = i;
                        ui.add(Ui.RX0, 116 + i * 33, 176, 16, text("letter." + i, euro(i == 0 ? l.demand() : i == 1 ? Math.max(1, l.demand() / 2) : d.wage() * 2)), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEN_LETTER, null, c, "")).active = i != 2 || !l.traced();
                    }
                });
            }
            default -> { }
        }
    }

    private void set(String what, int value) { ui.send(CivAction.Kind.DEN, null, value, what); }

    private void secret(DenSnapshot.SecretLine k, String what, int percent) { ui.send(CivAction.Kind.DEN_SECRET, k.id(), percent, what); }

    private void step(int y, String what, int now, int by) {
        ui.add(Ui.RX1 - 72, y, 18, 14, Component.literal("−"), UiButton.Kind.SECONDARY, () -> set(what, now - by));
        ui.add(Ui.RX1 - 18, y, 18, 14, Component.literal("+"), UiButton.Kind.SECONDARY, () -> set(what, now + by));
    }

    private void people(CivSnapshot s) {
        Object row = person(s);
        if (s.owner()) ui.add(Ui.LX0, 194, 176, 15, text(hiring ? "back" : "den.hire"), hiring ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> {
            hiring = !hiring;
            person = null;
            ui.page(null);
        });
        switch (row) {
            case null -> { }
            case CivSnapshot.CitizenLine c -> posts(c.id(), -1, 64);
            case DenSnapshot.OfferLine o -> {
                if (!s.owner()) return;
                ui.add(Ui.RX0, Ui.ACTION_Y, 87, Ui.ACTION_H, text("den.offer.take"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.DEN_OFFER, o.id(), 1, ""));
                ui.add(Ui.RX0 + 89, Ui.ACTION_Y, 87, Ui.ACTION_H, text("den.offer.leave"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEN_OFFER, o.id(), 0, ""));
            }
            case DenSnapshot.PersonLine p -> {
                if (!s.owner()) {
                    ui.add(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text("den.buy_out", euro(p.debt())), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.DEN_BUYOUT, p.id(), 0, ""));
                    return;
                }
                posts(p.id(), p.post(), 108);
                boolean bound = p.terms() >= 0;
                if (bound) for (House.Terms t : House.Terms.values()) ui.add(Ui.RX0 + t.ordinal() * 59, 182, 57, 14, Component.translatable(t.translationKey()), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEN_TERMS, p.id(), t.ordinal(), "")).selected(p.terms() == t.ordinal());
                if (bound) ui.add(Ui.RX0, Ui.ACTION_Y, 87, Ui.ACTION_H, text("den.burn_bond"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.DEN_TERMS, p.id(), House.Terms.values().length, ""));
                ui.add(Ui.RX0 + (bound ? 89 : 0), Ui.ACTION_Y, bound ? 87 : 176, Ui.ACTION_H, text(ui.confirm() ? "land.remove_sure" : "den.dismiss"), UiButton.Kind.DANGER, () -> {
                    if (ui.confirm()) ui.send(CivAction.Kind.DEN_POST, p.id(), -1, "");
                    ui.confirm(!ui.confirm());
                    ui.refresh();
                });
            }
            default -> { }
        }
    }

    private void posts(UUID who, int now, int y) {
        for (House.Post p : House.Post.values()) ui.add(Ui.RX0 + p.ordinal() % 3 * 59, y + p.ordinal() / 3 * 16, 57, 14, text("post." + key(p) + ".short"), UiButton.Kind.SECONDARY, () -> {
            ui.send(CivAction.Kind.DEN_POST, who, p.ordinal(), "");
            person = who;
            hiring = false;
            ui.refresh();
        }).selected(now == p.ordinal());
    }

    private static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
    private static String meeting(DenSnapshot.MeetingLine m) { return "meeting." + key(House.Meeting.Kind.values()[m.kind()]); }

    // ------------------------------------------------------------------ kreslenie

    void background(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        if (tab != Tab.PEOPLE && tab != Tab.SECRETS) return;
        Object on = tab == Tab.PEOPLE ? person(s) : secret(s);
        UUID chosen = on instanceof DenSnapshot.SecretLine k ? k.id() : on == null ? CivSnapshot.NONE : id(on);
        for (int i = 0; i < ROWS && ui.scrolled() + i < listSize(s, tab); i++) {
            int y = Ui.TOP - 2 + i * ROW_H;
            UUID at = tab == Tab.PEOPLE ? id(rows(s).get(ui.scrolled() + i)) : s.den().secrets().get(ui.scrolled() + i).id();
            if (at.equals(chosen)) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, Ui.ROW_SELECTED);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, 0x14704020);
        }
    }

    void draw(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        DenSnapshot d = s.den();
        if (tab == Tab.LAW) {
            law(g, s, d);
            return;
        }
        if (!d.built()) {
            Ui.wrap(g, font(), text("den.none"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 6);
            return;
        }
        switch (tab) {
            case DEN -> evening(g, s, d);
            case PEOPLE -> peopleText(g, s, d);
            case SECRETS -> secretText(g, s, d);
            default -> cellar(g, s, d);
        }
    }

    private void law(GuiGraphicsExtractor g, CivSnapshot s, DenSnapshot d) {
        int[] now = {d.law(), s.ring().alcoholLaw(), s.ring().substanceLaw()};
        String[] group = {"", "alcohol.", "substances."};
        for (int i = 0; i < 3; i++) {
            Ui.bold(g, font(), RingPages.laws().get(i), Ui.LX0, Ui.TOP + i * 47, Ui.PAGE_W, Ui.INK);
            Ui.text(g, font(), tr("law." + group[i] + key(Admin.Law.values()[now[i]]) + ".note", Admin.Law.TAX), Ui.LX0, Ui.TOP + 30 + i * 47, Ui.PAGE_W, SOFT);
        }
        Ui.title(g, font(), text("law.why"), Ui.RX0, 42, 176, Ui.INK);
        Ui.wrap(g, font(), text("law.about"), Ui.RX0, 60, 176, Ui.INK, 12);
    }

    private void meter(GuiGraphicsExtractor g, String label, int value, int y, boolean good) {
        int color = (good ? value : 100 - value) >= 60 ? Ui.GREEN : (good ? value : 100 - value) >= 35 ? Ui.BRASS_DARK : Ui.RED;
        Ui.text(g, font(), text(label), Ui.RX0, y, 76, SOFT);
        Ui.bar(g, Ui.RX0 + 80, y + 1, 62, 6, value / 100.0, color);
        Ui.textRight(g, font(), value + " %", Ui.RX1, y, color);
    }

    private void evening(GuiGraphicsExtractor g, CivSnapshot s, DenSnapshot d) {
        Ui.wrap(g, font(), d.closed().isEmpty() ? text("den.tonight") : Component.translatable(d.closed()), Ui.LX0, Ui.TOP - 1, Ui.PAGE_W, d.closed().isEmpty() ? Ui.GREEN : Ui.RED, 2);
        if (!s.owner()) {
            Ui.wrap(g, font(), text("den.visitor"), Ui.LX0, 82, Ui.PAGE_W, Ui.INK, 8);
            return;
        }
        int x0 = Ui.LX0, x1 = Ui.LX1, y = 76;
        if (d.nights().isEmpty()) Ui.wrap(g, font(), text("den.first"), x0, y, Ui.PAGE_W, SOFT, 8);
        else {
            House.Night n = d.nights().getFirst();
            Ui.label(g, font(), text("den.last", n.day()), x0, y, Ui.PAGE_W, SOFT);
            ui.row(g, "realms_civilization.den.guests", tr("den.guests_value", n.guests(), n.drinks()), x0, x1, y += 11, Ui.INK);
            ui.row(g, "realms_civilization.den.entry", euro(n.entry()), x0, x1, y += 11, Ui.INK);
            ui.row(g, "realms_civilization.den.bar", euro(n.bar()), x0, x1, y += 11, Ui.INK);
            ui.row(g, "realms_civilization.den.lodges", euro(n.lodges()), x0, x1, y += 11, Ui.INK);
            ui.row(g, "realms_civilization.den.tips", euro(n.tips()), x0, x1, y += 11, Ui.INK);
            Ui.rule(g, x0, x1, y += 11);
            ui.row(g, "realms_civilization.den.takings", euro(n.takings()), x0, x1, y += 3, Ui.GREEN);
            if (n.hidden() > 0) ui.row(g, "realms_civilization.den.hidden", euro(n.hidden()), x0, x1, y += 11, Ui.RED);
            List<Long> values = new ArrayList<>();
            for (House.Night m : d.nights()) values.addFirst(m.takings());
            if (values.size() > 1) Ui.lineChart(g, values, x0, 170, x1, 194, 0xFF65152F, true);
        }
        Ui.title(g, font(), text("den.house"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        meter(g, "den.mood", d.mood(), 43, true);
        meter(g, "den.fame", d.fame(), 55, true);
        ui.row(g, "realms_civilization.den.crowd", tr("den.crowd_value", d.crowd(), House.SEATS), Ui.RX0, Ui.RX1, 68, Ui.INK);
        ui.row(g, "realms_civilization.den.stock", Long.toString(d.stock()), Ui.RX0, Ui.RX1, 80, d.stock() < d.crowd() ? Ui.RED : Ui.INK);
        ui.row(g, "realms_civilization.den.account", euro(d.balance()), Ui.RX0, Ui.RX1, 92, Ui.INK);
        Ui.wrap(g, font(), text("den.signs." + d.signs()), Ui.RX0, 105, 176, d.signs() == 0 ? SOFT : d.signs() == 1 ? Ui.BRASS_DARK : Ui.RED, 2);
        number(g, 130, "den.price", d.price());
        Ui.text(g, font(), tr("den.price_note", euro(Math.max(1, d.wage() * 12 * d.price() / 10_000)), euro(Math.max(1, d.wage() * 9 * d.price() / 10_000))), Ui.RX0, 147, 176, SOFT);
        number(g, 163, "den.hide", d.hide());
        Ui.wrap(g, font(), text("den.hide_note"), Ui.RX0, 180, 176, SOFT, 2);
    }

    private void number(GuiGraphicsExtractor g, int y, String label, int value) {
        Ui.text(g, font(), tr(label), Ui.RX0, y + 3, 100, Ui.INK);
        String v = value + " %";
        Ui.text(g, font(), v, Ui.RX1 - 36 - Ui.width(font(), v) / 2, y + 3, 40, Ui.INK);
    }

    private void peopleText(GuiGraphicsExtractor g, CivSnapshot s, DenSnapshot d) {
        List<Object> all = rows(s);
        if (all.isEmpty()) Ui.wrap(g, font(), text(hiring ? "den.no_adults" : s.owner() ? "den.no_people" : "den.no_bonds"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 6);
        for (int i = 0; i < ROWS && ui.scrolled() + i < all.size(); i++) {
            Object o = all.get(ui.scrolled() + i);
            String name, right;
            int color = Ui.INK, dot = 0;
            if (o instanceof DenSnapshot.PersonLine p) {
                name = p.name();
                right = CivScreen.tr(House.Post.values()[p.post()].translationKey(p.female()));
                dot = p.terms() < 0 ? 0xFF2F5D2A : p.terms() == House.Terms.WAGE.ordinal() ? Ui.BRASS : Ui.RED;
            } else if (o instanceof DenSnapshot.OfferLine f) {
                name = f.name();
                right = tr("den.offer");
                color = SOFT;
                dot = 0xFF65152F;
            } else {
                CivSnapshot.CitizenLine c = (CivSnapshot.CitizenLine) o;
                name = c.name();
                right = CivScreen.tr(Job.values()[c.job()].translationKey(c.female()));
            }
            int y = Ui.TOP + 1 + i * ROW_H, x = Ui.LX0 + (dot == 0 ? 0 : 9);
            if (dot != 0) g.fill(Ui.LX0, y + 2, Ui.LX0 + 5, y + 7, dot);
            right = Ui.fit(font(), right, 80);
            Ui.textRight(g, font(), right, Ui.LX1, y, SOFT);
            Ui.text(g, font(), name, x, y, Ui.LX1 - x - Ui.width(font(), right) - 6, color);
        }
        int x0 = Ui.RX0, x1 = Ui.RX1;
        switch (person(s)) {
            case null -> Ui.wrap(g, font(), text("den.people_about"), x0, 42, 176, SOFT, 10);
            case CivSnapshot.CitizenLine c -> {
                Ui.title(g, font(), Component.literal(c.name()), x0, Ui.RTOP, 176, Ui.INK);
                ui.row(g, "realms_civilization.citizen.age", tr("citizen.years", c.age()), x0, x1, 40, Ui.INK);
                Ui.label(g, font(), text("den.post_pick"), x0, 53, 176, SOFT);
                Ui.wrap(g, font(), text("den.post_about"), x0, 104, 176, SOFT, 9);
            }
            case DenSnapshot.OfferLine o -> {
                Ui.title(g, font(), Component.literal(o.name()), x0, Ui.RTOP, 176, Ui.INK);
                ui.row(g, "realms_civilization.citizen.age", tr("citizen.years", o.age()), x0, x1, 42, Ui.INK);
                ui.row(g, "realms_civilization.den.debt", euro(o.debt()), x0, x1, 55, Ui.RED);
                ui.row(g, "realms_civilization.den.offer_days", Integer.toString(o.days()), x0, x1, 68, Ui.INK);
                Ui.rule(g, x0, x1, 82);
                Ui.wrap(g, font(), text("story." + o.story()), x0, 88, 176, Ui.INK, 4);
                Ui.wrap(g, font(), text("den.offer.about"), x0, 138, 176, SOFT, 5);
            }
            case DenSnapshot.PersonLine p -> {
                Ui.title(g, font(), Component.literal(p.name()), x0, Ui.RTOP, 176, Ui.INK);
                if (!s.owner()) {
                    ui.row(g, "realms_civilization.den.post", CivScreen.tr(House.Post.values()[p.post()].translationKey(p.female())), x0, x1, 42, Ui.INK);
                    ui.row(g, "realms_civilization.den.debt", euro(p.debt()), x0, x1, 55, Ui.RED);
                    Ui.rule(g, x0, x1, 70);
                    Ui.wrap(g, font(), text("story." + p.story()), x0, 76, 176, Ui.INK, 4);
                    Ui.wrap(g, font(), text("den.buy_out_about"), x0, 126, 176, SOFT, 6);
                    return;
                }
                for (int i = 0; i < SKILLS.length; i++) meter(g, "den.skill." + SKILLS[i], p.skills().get(i), 42 + i * 12, i < 4);
                if (p.terms() < 0) {
                    Ui.wrap(g, font(), text("den.free_will"), x0, 146, 176, Ui.GREEN, 4);
                    return;
                }
                ui.row(g, "realms_civilization.den.debt", euro(p.debt()), x0, x1, 143, Ui.RED);
                Ui.wrap(g, font(), text("story." + p.story()), x0, 155, 176, SOFT, 2);
            }
            default -> { }
        }
    }

    private static int stage(int stage) { return stage == 0 ? SOFT : stage == 1 ? Ui.BRASS_DARK : Ui.GREEN; }

    private void secretText(GuiGraphicsExtractor g, CivSnapshot s, DenSnapshot d) {
        if (d.secrets().isEmpty()) {
            Ui.wrap(g, font(), text("secret.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 6);
            Ui.wrap(g, font(), text("secret.about"), Ui.RX0, 42, 176, Ui.INK, 12);
            return;
        }
        for (int i = 0; i < ROWS && ui.scrolled() + i < d.secrets().size(); i++) {
            DenSnapshot.SecretLine k = d.secrets().get(ui.scrolled() + i);
            int y = Ui.TOP + 1 + i * ROW_H;
            String v = euro(k.price());
            g.fill(Ui.LX0, y + 2, Ui.LX0 + 5, y + 7, stage(k.stage()));
            Ui.textRight(g, font(), v, Ui.LX1, y, SOFT);
            Ui.text(g, font(), k.about(), Ui.LX0 + 9, y, Ui.PAGE_W - Ui.width(font(), v) - 15, Ui.INK);
        }
        DenSnapshot.SecretLine k = secret(s);
        int x0 = Ui.RX0, x1 = Ui.RX1;
        Secret.Kind kind = Secret.Kind.values()[k.kind()];
        Ui.title(g, font(), Component.literal(k.about()), x0, Ui.RTOP, 176, Ui.INK);
        Ui.wrap(g, font(), text("secret." + key(kind) + ".about", euro(k.amount())), x0, 40, 176, Ui.INK, 3);
        ui.row(g, "realms_civilization.secret.stage", CivScreen.tr(Secret.Stage.values()[k.stage()].translationKey()), x0, x1, 76, stage(k.stage()));
        ui.row(g, "realms_civilization.secret.source", k.source().isEmpty() ? tr("secret.table") : k.source(), x0, x1, 88, Ui.INK);
        ui.row(g, "realms_civilization.secret.knowers", Integer.toString(k.knowers()), x0, x1, 100, Ui.INK);
        ui.row(g, "realms_civilization.secret.demands", Integer.toString(k.demands()), x0, x1, 112, k.demands() > 1 ? Ui.RED : Ui.INK);
        ui.row(g, "realms_civilization.secret.price", euro(k.price()), x0, x1, 124, Ui.GREEN);
        Ui.label(g, font(), text("secret.pressure"), x0, 137, 176, SOFT);
    }

    /** Predmet dohody: pri cene ide o tovar, inak o meno. */
    private static Object about(DenSnapshot.MeetingLine m) {
        if (m.kind() != House.Meeting.Kind.CARTEL.ordinal()) return m.about();
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(m.about()))).getHoverName();
    }

    private void cellar(GuiGraphicsExtractor g, CivSnapshot s, DenSnapshot d) {
        if (!s.owner()) {
            Ui.wrap(g, font(), text("den.cellar_closed"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
            return;
        }
        if (d.meeting().isEmpty()) Ui.wrap(g, font(), text("meeting.none"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 8);
        else {
            DenSnapshot.MeetingLine m = d.meeting().get();
            Ui.bold(g, font(), text(meeting(m)), Ui.LX0, Ui.TOP, Ui.PAGE_W, Ui.INK);
            Ui.wrap(g, font(), text(meeting(m) + ".text", about(m), euro(m.amount())), Ui.LX0, Ui.TOP + 13, Ui.PAGE_W, Ui.INK, 4);
            for (int i = 0; i < 3; i++) Ui.text(g, font(), tr(meeting(m) + "." + i + ".about"), Ui.LX0, 134 + i * 33, Ui.PAGE_W, SOFT);
        }
        Ui.title(g, font(), text("letter.title"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        if (d.letter().isEmpty()) {
            Ui.wrap(g, font(), text("letter.none"), Ui.RX0, 42, 176, SOFT, 4);
            Ui.rule(g, Ui.RX0, Ui.RX1, 92);
            ui.row(g, "realms_civilization.den.till", euro(d.till()), Ui.RX0, Ui.RX1, 98, d.till() > 0 ? Ui.RED : Ui.INK);
            ui.row(g, "realms_civilization.den.bonds", Long.toString(d.people().stream().filter(p -> p.terms() >= 0 && p.terms() != House.Terms.WAGE.ordinal()).count()), Ui.RX0, Ui.RX1, 110, Ui.INK);
            Ui.wrap(g, font(), text("letter.about"), Ui.RX0, 128, 176, SOFT, 7);
            return;
        }
        DenSnapshot.LetterLine l = d.letter().get();
        Ui.wrap(g, font(), text("letter." + key(Secret.Kind.values()[l.about()])), Ui.RX0, 42, 176, Ui.INK, 4);
        ui.row(g, "realms_civilization.letter.demand", euro(l.demand()), Ui.RX0, Ui.RX1, 88, Ui.RED);
        ui.row(g, "realms_civilization.letter.days", Integer.toString(l.days()), Ui.RX0, Ui.RX1, 100, Ui.INK);
        for (int i = 0; i < 3; i++) Ui.text(g, font(), tr("letter." + i + ".about"), Ui.RX0, 134 + i * 33, 176, SOFT);
    }
}

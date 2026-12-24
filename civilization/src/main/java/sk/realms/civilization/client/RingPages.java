package sk.realms.civilization.client;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.client.CivScreen.Tab;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Ring;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.RingSnapshot;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/** Stránky podsvetia: dielňa, štvrte, súperi, moje podniky, dlžníci, odvykačka a minúta pri razii. */
final class RingPages {
    static final int ROWS = 9;
    private static final int SOFT = Ui.INK_SOFT, ROW_H = 15, W = 176;
    /** Farby pečatí. */
    private static final int[] SEALS = {0xFF9B2C1F, 0xFF2F5D2A, 0xFF2B3F5C, 0xFFD9A92B, 0xFF4E2F5C, 0xFF2A1D10};
    private static final int[] SHARES = {0xFFD9A92B, 0xFF7A3E62, 0xFF8A3A24, 0xFF3C4A58};

    private final CivScreen ui;
    private @Nullable UUID person;
    private int rival;

    RingPages(CivScreen ui) { this.ui = ui; }

    static boolean has(Tab t) { return t == Tab.LAB || t == Tab.STREETS || t == Tab.RIVALS || t == Tab.HOLDINGS || t == Tab.DEBTORS || t == Tab.REHAB || t == Tab.RAID; }

    String shape(CivSnapshot s) {
        RingSnapshot r = s.ring();
        return r.lab().toString() + r.net().rehab() + r.net().bulk() + r.net().house() + r.net().wash() + r.net().protect() + r.net().smuggle() + (r.net().bribe() > 0) + (r.net().black() > 0) + r.districts() + r.war().isPresent() + (r.raid() > 0) + r.alcoholLaw() + r.substanceLaw()
                + r.patients().size() + r.debtors() + r.habit() + r.net().beds() + rival + person;
    }

    private static String tr(String key, Object... args) { return CivScreen.tr("realms_civilization." + key, args); }
    private static Component text(String key, Object... args) { return Component.translatable("realms_civilization." + key, args); }
    private static String euro(long v) { return MoneyPages.euro(v); }
    private Font font() { return ui.font(); }
    private static Substance what(int i) { return Substance.values()[Math.floorMod(i, Substance.values().length)]; }

    /** Pre scenár snímok. */
    void show(int rival) {
        this.rival = rival;
        ui.refresh();
    }

    // ------------------------------------------------------------------ zoznamy

    int listSize(CivSnapshot s, Tab t) { return t == Tab.DEBTORS ? s.ring().debtors().size() : t == Tab.REHAB && s.owner() ? s.ring().patients().size() : 0; }

    private RingSnapshot.@Nullable PatientLine patient(CivSnapshot s) {
        for (RingSnapshot.PatientLine p : s.ring().patients()) if (p.id().equals(person)) return p;
        return s.ring().patients().isEmpty() ? null : s.ring().patients().getFirst();
    }

    private RingSnapshot.@Nullable DebtorLine debtor(CivSnapshot s) {
        for (RingSnapshot.DebtorLine p : s.ring().debtors()) if (p.id().equals(person)) return p;
        return s.ring().debtors().isEmpty() ? null : s.ring().debtors().getFirst();
    }

    boolean click(CivSnapshot s, Tab tab, int x, int y) {
        if (x < Ui.LX0 || x >= Ui.LX1 || y < 0 || y >= ROWS * ROW_H) return false;
        int i = ui.scrolled() + y / ROW_H;
        if (i >= listSize(s, tab)) return false;
        person = tab == Tab.DEBTORS ? s.ring().debtors().get(i).id() : s.ring().patients().get(i).id();
        ui.refresh();
        return true;
    }

    // ------------------------------------------------------------------ ovládanie

    private void lab(String what, int value) { ui.send(CivAction.Kind.LAB, null, value, what); }
    private void net(String what, int value) { ui.send(CivAction.Kind.RING, null, value, what); }

    private void step(int y, int now, int by, java.util.function.IntConsumer set) {
        ui.add(Ui.RX1 - 72, y, 18, 14, Component.literal("−"), UiButton.Kind.SECONDARY, () -> set.accept(now - by));
        ui.add(Ui.RX1 - 18, y, 18, 14, Component.literal("+"), UiButton.Kind.SECONDARY, () -> set.accept(now + by));
    }

    void init(CivSnapshot s, Tab tab) {
        RingSnapshot r = s.ring();
        if (tab == Tab.REHAB) {
            rehab(s, r);
            return;
        }
        if (!s.owner()) return;
        if (tab == Tab.RAID) {
            for (Ring.Answer a : Ring.Answer.values()) ui.add(Ui.RX0, 40 + a.ordinal() * 40, W, 16, Component.translatable(a.translationKey()), a == Ring.Answer.HIDE ? UiButton.Kind.PRIMARY : a == Ring.Answer.BURN ? UiButton.Kind.DANGER : UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.RAID, null, a.ordinal(), ""));
            return;
        }
        if (tab == Tab.DEBTORS) {
            RingSnapshot.DebtorLine d = debtor(s);
            if (d != null) for (int i = 0; i < 3; i++) {
                int c = i;
                ui.add(Ui.RX0, 104 + i * 34, W, 16, text("debtor." + (i == 1 && d.collect() ? "stop" : i)), i == 0 ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DEBTOR, d.id(), c, ""));
            }
            return;
        }
        if (tab == Tab.HOLDINGS) {
            ui.add(Ui.RX0 + 116, 40, 60, 14, text(r.net().protect() ? "on" : "off"), UiButton.Kind.SECONDARY, () -> net("protect", 0)).selected(r.net().protect());
            ui.add(Ui.RX0 + 116, 78, 60, 14, text(r.net().smuggle() ? "on" : "off"), UiButton.Kind.SECONDARY, () -> net("smuggle", 0)).selected(r.net().smuggle());
            step(116, r.net().wash(), 25, v -> net("wash", v));
            ui.add(Ui.RX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("ring.cash", euro(r.net().black())), UiButton.Kind.DANGER, () -> net("cash", 0)).active = r.net().black() > 0;
            return;
        }
        if (!r.built()) return;
        switch (tab) {
            case LAB -> {
                RingSnapshot.LabLine l = r.lab();
                for (int i = 0; i < 4; i++) {
                    int w = i - 1;
                    ui.add(Ui.LX0 + i % 2 * 89, Ui.TOP + i / 2 * 17, 87, 15, i == 0 ? text("lab.herbs") : Component.translatable(what(w).translationKey()), UiButton.Kind.SECONDARY, () -> lab("what", w)).selected(l.what() == w);
                }
                if (l.what() < 0) return;
                step(38, l.cover(), 10, v -> lab("cover", v));
                ui.add(Ui.RX0 + 70, 58, 30, 14, text("lab.master"), UiButton.Kind.SECONDARY, () -> lab("master", 0)).selected(l.master());
                step(58, l.control(), 10, v -> lab("control", v));
                step(88, l.dilution(), 25, v -> lab("dilution", v));
                for (int i = 0; i < Lab.SEALS; i++) {
                    int n = i;
                    ui.add(Ui.RX0 + 70 + i * 18, 106, 16, 14, Component.empty(), UiButton.Kind.SECONDARY, () -> lab("seal", n)).selected(l.seal() == i);
                }
                if (l.level() < Lab.MAX_LEVEL) ui.add(Ui.RX0, 162, W, 14, text("lab.book", euro(l.book())), UiButton.Kind.PRIMARY, () -> lab("book", 0)).active = l.made() >= l.practice();
                if (!l.vent()) ui.add(Ui.RX0, 179, W, 14, text("lab.vent", euro(r.net().wage() * 6)), UiButton.Kind.SECONDARY, () -> lab("vent", 0));
                ui.add(Ui.RX0, Ui.ACTION_Y, 87, Ui.ACTION_H, text("lab.take"), UiButton.Kind.SECONDARY, () -> lab("take", 4)).active = !r.lots().isEmpty();
                ui.add(Ui.RX0 + 89, Ui.ACTION_Y, 87, Ui.ACTION_H, text("lab.put"), UiButton.Kind.SECONDARY, () -> lab("put", 0));
            }
            case STREETS -> {
                for (int i = 0; i < r.districts().size(); i++) {
                    int n = i, y = Ui.TOP + 10 + i * 36;
                    ui.add(Ui.LX1 - 42, y, 14, 12, Component.literal("−"), UiButton.Kind.SECONDARY, () -> net("dealer-", n)).active = r.districts().get(i).dealers() > 0;
                    ui.add(Ui.LX1 - 14, y, 14, 12, Component.literal("+"), UiButton.Kind.SECONDARY, () -> net("dealer+", n)).active = r.districts().get(i).dealers() < Ring.MAX_DEALERS;
                }
                step(38, r.net().bulk(), 10, v -> net("bulk", v));
                ui.add(Ui.RX0 + 116, 67, 60, 14, text(r.net().house() ? "on" : "off"), UiButton.Kind.SECONDARY, () -> net("house", 0)).selected(r.net().house());
                ui.add(Ui.RX0 + 116, 96, 60, 14, text(r.net().bribe() > 0 ? "on" : "off"), UiButton.Kind.SECONDARY, () -> net("bribe", 0)).selected(r.net().bribe() > 0);
            }
            case RIVALS -> {
                for (Ring.Rival v : Ring.Rival.values()) ui.add(Ui.LX0, Ui.TOP + v.ordinal() * 44, W, 15, Component.translatable(v.translationKey()), UiButton.Kind.SECONDARY, () -> show(v.ordinal())).selected(rival == v.ordinal());
                ui.add(Ui.RX0, 158, W, 16, text("ring.make_peace", euro(r.rivals().get(rival).peace())), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.RIVAL, null, rival, "peace")).active = r.rivals().get(rival).stage() > 0;
                ui.add(Ui.RX0, Ui.ACTION_Y - 10, W, 16, text("ring.report"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.RIVAL, null, rival, "report"));
            }
            default -> { }
        }
    }

    private void rehab(CivSnapshot s, RingSnapshot r) {
        if (s.owner()) {
            int[] from = {Habits.OPEN, Habits.HARD, Habits.LOST, 101};
            for (int i = 0; i < 4; i++) {
                int v = from[i];
                ui.add(Ui.LX0 + i * 44, 199, 42, 14, v > 100 ? text("rehab.never") : Component.literal(v + " %"), UiButton.Kind.SECONDARY, () -> net("rehab", v)).selected(r.net().rehab() == v);
            }
            RingSnapshot.PatientLine p = patient(s);
            if (p != null && p.detox() == 0) ui.add(Ui.RX0, 96, W, 16, text("rehab.admit"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.REHAB, p.id(), 0, "")).active = r.net().beds() > 0;
        }
        ui.add(Ui.RX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("rehab.brew"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.BREW, null, 0, "")).active = (r.habit().level() > 0 || r.habit().detox() > 0) && !(r.habit().today() && r.habit().detox() > 0);
    }

    // ------------------------------------------------------------------ kreslenie

    void background(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        int n = listSize(s, tab);
        Object on = tab == Tab.DEBTORS ? debtor(s) : tab == Tab.REHAB ? patient(s) : null;
        for (int i = 0; i < ROWS && ui.scrolled() + i < n; i++) {
            int y = Ui.TOP - 2 + i * ROW_H, k = ui.scrolled() + i;
            Object at = tab == Tab.DEBTORS ? s.ring().debtors().get(k) : s.ring().patients().get(k);
            if (at.equals(on)) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, Ui.ROW_SELECTED);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, 0x14704020);
        }
    }

    private int tone(int v) { return v >= 60 ? Ui.GREEN : v >= 35 ? Ui.BRASS_DARK : Ui.RED; }

    private void meter(GuiGraphicsExtractor g, String label, int value, int x, int y, int color) {
        Ui.text(g, font(), text(label), x, y, 74, SOFT);
        Ui.bar(g, x + 78, y + 1, 64, 6, value / 100.0, color);
        Ui.textRight(g, font(), value + " %", x + W, y, color);
    }

    private void number(GuiGraphicsExtractor g, int y, String label, int value) {
        Ui.text(g, font(), tr(label), Ui.RX0, y + 3, 100, Ui.INK);
        String v = value + " %";
        Ui.text(g, font(), v, Ui.RX1 - 36 - Ui.width(font(), v) / 2, y + 3, 40, Ui.INK);
    }

    void draw(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        RingSnapshot r = s.ring();
        if (tab == Tab.REHAB) {
            rehabText(g, s, r);
            return;
        }
        if (!s.owner()) {
            Ui.wrap(g, font(), text("lab.visitor"), Ui.LX0, Ui.TOP, W, Ui.INK, 8);
            return;
        }
        switch (tab) {
            case RAID -> raid(g, r);
            case DEBTORS -> debtors(g, s, r);
            case HOLDINGS -> holdings(g, r);
            default -> {
                if (!r.built()) Ui.wrap(g, font(), text("lab.none"), Ui.LX0, Ui.TOP, W, SOFT, 8);
                else if (tab == Tab.LAB) labText(g, r);
                else if (tab == Tab.STREETS) streets(g, r);
                else rivals(g, r);
            }
        }
    }

    private void labText(GuiGraphicsExtractor g, RingSnapshot r) {
        RingSnapshot.LabLine l = r.lab();
        int x0 = Ui.LX0, x1 = Ui.LX1, y = 90;
        Ui.wrap(g, font(), l.closed().isEmpty() ? text("lab.runs", l.staff(), l.skill()) : Component.translatable(l.closed()), x0, y, W, l.closed().isEmpty() ? Ui.GREEN : Ui.RED, 2);
        ui.row(g, "realms_civilization.lab.herbs_today", tr("lab.herbs_value", l.herbs(), l.herbsYesterday()), x0, x1, y += 23, Ui.INK);
        Ui.rule(g, x0, x1, y += 12);
        if (l.what() < 0) {
            Ui.wrap(g, font(), text("lab.honest"), x0, y + 6, W, SOFT, 6);
            Ui.title(g, font(), text("building.herbary"), Ui.RX0, Ui.RTOP, W, Ui.INK);
            Ui.wrap(g, font(), text("lab.about"), Ui.RX0, 40, W, Ui.INK, 14);
            return;
        }
        Substance w = what(l.what());
        String kind = w.name().toLowerCase(java.util.Locale.ROOT);
        y += 5;
        if (r.batch().isPresent()) {
            RingSnapshot.BatchLine b = r.batch().get();
            Ui.bold(g, font(), text("lab.batch", b.raw(), Component.translatable(Lab.Stage.values()[b.stage()].translationKey())), x0, y, W, Ui.INK);
            meter(g, "lab.done", b.percent(), x0, y += 12, Ui.BRASS_DARK);
            boolean good = w == Substance.MIST ? Math.abs(b.meter() - 55) < 20 : w == Substance.SPARK ? b.meter() < 70 : b.meter() > 40;
            meter(g, "lab.meter." + kind, b.meter(), x0, y += 11, good ? Ui.GREEN : Ui.RED);
            if (b.quality() > 0) meter(g, "lab.quality", b.quality(), x0, y += 11, tone(b.quality()));
        } else Ui.wrap(g, font(), text("lab.no_batch"), x0, y, W, SOFT, 2);
        int have = r.lots().stream().mapToInt(RingSnapshot.LotLine::count).sum();
        ui.row(g, "realms_civilization.lab.raw", Integer.toString(l.raw().get(l.what())), x0, x1, 176, Ui.INK);
        ui.row(g, "realms_civilization.lab.stash", Integer.toString(have), x0, x1, 187, Ui.INK);
        int i = 0;
        for (RingSnapshot.LotLine q : r.lots()) {
            if (i == 6) break;
            g.item(new ItemStack(what(q.what()).item()), x0 + i * 30, 197);
            Ui.text(g, font(), Integer.toString(q.count()), x0 + i * 30 + 16, 203, 20, Ui.INK);
            i++;
        }
        // Pravá strana: nastavenie várky.
        Ui.title(g, font(), Component.translatable(w.translationKey()), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
        number(g, 38, "lab.cover", l.cover());
        number(g, 58, "lab.control." + kind, l.control());
        Ui.text(g, font(), tr("lab.tip." + kind), Ui.RX0, 75, W, SOFT);
        number(g, 88, "lab.dilution", l.dilution());
        Ui.text(g, font(), tr("lab.seal"), Ui.RX0, 109, 66, Ui.INK);
        for (int k = 0; k < Lab.SEALS; k++) g.fill(Ui.RX0 + 74 + k * 18, 109, Ui.RX0 + 82 + k * 18, 117, SEALS[k]);
        meter(g, "lab.name", l.name(), Ui.RX0, 124, tone(l.name()));
        Ui.text(g, font(), tr("lab.level", l.level(), l.made(), l.practice()), Ui.RX0, 136, W, Ui.INK);
        Ui.wrap(g, font(), text("lab.signs." + l.signs()), Ui.RX0, l.level() == Lab.MAX_LEVEL ? 160 : 148, W, l.signs() == 0 ? SOFT : l.signs() == 1 ? Ui.BRASS_DARK : Ui.RED, 1);
    }

    private void streets(GuiGraphicsExtractor g, RingSnapshot r) {
        int x0 = Ui.LX0;
        for (int i = 0; i < r.districts().size(); i++) {
            RingSnapshot.DistrictLine d = r.districts().get(i);
            int y = Ui.TOP - 2 + i * 36, x = x0;
            Ui.bold(g, font(), text("district." + i), x0, y, W, Ui.INK);
            Ui.textRight(g, font(), tr("ring.mine", d.share().getFirst()), Ui.LX1, y, SOFT);
            Ui.text(g, font(), tr("ring.dealers", d.demand()), x0, y + 14, 128, SOFT);
            String n = Integer.toString(d.dealers());
            Ui.text(g, font(), n, Ui.LX1 - 21 - Ui.width(font(), n) / 2, y + 14, 12, Ui.INK);
            for (int k = 0; k < 4; k++) {
                int w = d.share().get(k) * W / 100;
                g.fill(x, y + 26, k == 3 ? Ui.LX1 : x + w, y + 30, SHARES[k]);
                x += w;
            }
        }
        for (int k = 0, at = x0; k < 4; k++) {
            String name = tr("ring.legend." + k);
            g.fill(at, 201, at + 6, 207, SHARES[k]);
            Ui.text(g, font(), name, at + 8, 200, 60, SOFT);
            at += Ui.width(font(), name) + 15;
        }
        Ui.title(g, font(), text("ring.trade"), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
        number(g, 38, "ring.bulk", r.net().bulk());
        Ui.text(g, font(), tr("ring.bulk_note"), Ui.RX0, 54, W, SOFT);
        Ui.text(g, font(), tr("ring.house"), Ui.RX0, 70, 112, Ui.INK);
        Ui.text(g, font(), tr("ring.house_note"), Ui.RX0, 83, W, SOFT);
        Ui.text(g, font(), tr("ring.bribe"), Ui.RX0, 99, 112, Ui.INK);
        Ui.wrap(g, font(), r.net().bribe() > 0 ? text("ring.bribe_paid", euro(r.net().wage() * r.net().bribe() / 100)) : text("ring.bribe_note"), Ui.RX0, 112, W, SOFT, 2);
        Ui.rule(g, Ui.RX0, Ui.RX1, 137);
        ui.row(g, "realms_civilization.ring.sold", Integer.toString(r.net().sold()), Ui.RX0, Ui.RX1, 142, Ui.INK);
        ui.row(g, "realms_civilization.ring.income", euro(r.net().income()), Ui.RX0, Ui.RX1, 153, Ui.GREEN);
        ui.row(g, "realms_civilization.ring.hooked", r.net().hooked() + " %", Ui.RX0, Ui.RX1, 164, r.net().hooked() >= 15 ? Ui.RED : Ui.INK);
        ui.row(g, "realms_civilization.law.substances", CivScreen.tr(Admin.Law.values()[r.substanceLaw()].translationKey()), Ui.RX0, Ui.RX1, 175, Ui.INK);
        Ui.wrap(g, font(), text("ring.trade_about"), Ui.RX0, 189, W, SOFT, 3);
    }

    private void rivals(GuiGraphicsExtractor g, RingSnapshot r) {
        for (Ring.Rival v : Ring.Rival.values()) {
            RingSnapshot.RivalLine l = r.rivals().get(v.ordinal());
            int y = Ui.TOP + 18 + v.ordinal() * 44;
            meter(g, "ring.influence", l.influence(), Ui.LX0, y, SHARES[v.ordinal() + 1]);
            ui.row(g, "realms_civilization.ring.mood", CivScreen.tr(Ring.WarStage.values()[l.stage()].translationKey()), Ui.LX0, Ui.LX1, y + 11, l.stage() == 0 ? Ui.GREEN : l.stage() == 1 ? Ui.BRASS_DARK : Ui.RED);
        }
        Ring.Rival v = Ring.Rival.values()[rival];
        Ui.title(g, font(), Component.translatable(v.translationKey()), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
        Ui.wrap(g, font(), Component.translatable(v.translationKey() + ".about"), Ui.RX0, 38, W, Ui.INK, 3);
        Ui.rule(g, Ui.RX0, Ui.RX1, 74);
        if (r.war().isPresent()) {
            RingSnapshot.WarLine w = r.war().get();
            Ui.bold(g, font(), text("war.title", Component.translatable(Ring.Rival.values()[w.rival()].translationKey())), Ui.RX0, 79, W, Ui.RED);
            ui.row(g, "realms_civilization.war.days", tr("war.days_value", w.days(), Ring.WAR_DAYS), Ui.RX0, Ui.RX1, 92, Ui.INK);
            ui.row(g, "realms_civilization.war.dead", tr("war.dead_value", w.dead(), w.cap()), Ui.RX0, Ui.RX1, 103, Ui.RED);
            ui.row(g, "realms_civilization.war.fallen", Integer.toString(w.fallen()), Ui.RX0, Ui.RX1, 114, Ui.INK);
            Ui.wrap(g, font(), text("war.about"), Ui.RX0, 127, W, SOFT, 2);
        } else log(g, r, 79, 5);
        Ui.text(g, font(), tr("ring.report_note"), Ui.RX0, 178, W, SOFT);
        if (r.war().isPresent()) return;
        Ui.wrap(g, font(), text("war.quiet"), Ui.LX0, 188, W, SOFT, 2);
    }

    private void log(GuiGraphicsExtractor g, RingSnapshot r, int y, int rows) {
        Ui.label(g, font(), text("ring.log"), Ui.RX0, y, W, SOFT);
        if (r.log().isEmpty()) Ui.text(g, font(), text("ring.log_empty"), Ui.RX0, y + 12, W, SOFT);
        int at = y + 12;
        for (Ring.Entry e : r.log()) {
            if (rows-- <= 0) return;
            String a = e.a().startsWith("@") ? CivScreen.tr(Ring.Rival.values()[Integer.parseInt(e.a().substring(1))].translationKey()) : e.key().equals("ring.dealer_left") ? tr("district." + e.a()) : e.a();
            Ui.text(g, font(), tr("ring.log_line", e.day(), CivScreen.tr("realms_civilization." + e.key(), a, e.b())), Ui.RX0, at, W, Ui.INK);
            at += 12;
        }
    }

    private void holdings(GuiGraphicsExtractor g, RingSnapshot r) {
        int y = Ui.TOP;
        if (r.holdings().isEmpty()) Ui.wrap(g, font(), text("holding.none"), Ui.LX0, y, W, SOFT, 6);
        for (RingSnapshot.HoldingLine h : r.holdings()) {
            g.fill(Ui.LX0, y + 2, Ui.LX0 + 5, y + 7, h.law() == 0 ? Ui.GREEN : h.law() == 1 ? Ui.BRASS : Ui.RED);
            Ui.bold(g, font(), text("holding." + h.name()), Ui.LX0 + 9, y, 100, Ui.INK);
            Ui.textRight(g, font(), h.income() > 0 ? "+" + euro(h.income()) : "", Ui.LX1, y, Ui.GREEN);
            Ui.text(g, font(), tr("holding.line", CivScreen.tr(Admin.Law.values()[h.law()].translationKey()), tr("holding.state." + h.state())), Ui.LX0 + 9, y + 10, W - 9, SOFT);
            y += 22;
        }
        Ui.title(g, font(), text("ring.business"), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
        Ui.text(g, font(), tr("holding.protection"), Ui.RX0, 43, 112, Ui.INK);
        Ui.wrap(g, font(), text("ring.protect_note"), Ui.RX0, 56, W, SOFT, 2);
        Ui.text(g, font(), tr("holding.smugglers"), Ui.RX0, 81, 112, Ui.INK);
        Ui.wrap(g, font(), text("ring.smuggle_note", euro(r.net().wage() * 4)), Ui.RX0, 94, W, SOFT, 2);
        number(g, 116, "ring.wash", r.net().wash());
        Ui.wrap(g, font(), text("ring.wash_note"), Ui.RX0, 133, W, r.net().wash() > 100 ? Ui.RED : SOFT, 2);
        Ui.rule(g, Ui.RX0, Ui.RX1, 157);
        ui.row(g, "realms_civilization.ring.black", euro(r.net().black()), Ui.RX0, Ui.RX1, 161, Ui.INK);
        ui.row(g, "realms_civilization.ring.washed", euro(r.net().washed()), Ui.RX0, Ui.RX1, 172, Ui.INK);
        ui.row(g, "realms_civilization.ring.dirt", euro(r.net().dirt()), Ui.RX0, Ui.RX1, 183, r.net().dirt() > 0 ? Ui.RED : Ui.INK);
    }

    private void debtors(GuiGraphicsExtractor g, CivSnapshot s, RingSnapshot r) {
        for (int i = 0; i < ROWS && ui.scrolled() + i < r.debtors().size(); i++) {
            RingSnapshot.DebtorLine d = r.debtors().get(ui.scrolled() + i);
            int y = Ui.TOP + 1 + i * ROW_H;
            String v = euro(d.sum());
            Ui.textRight(g, font(), v, Ui.LX1, y, d.collect() ? Ui.RED : SOFT);
            Ui.text(g, font(), d.name(), Ui.LX0, y, W - Ui.width(font(), v) - 6, Ui.INK);
        }
        RingSnapshot.DebtorLine d = debtor(s);
        if (d == null) {
            Ui.wrap(g, font(), text("debtor.none"), Ui.LX0, Ui.TOP, W, SOFT, 6);
            Ui.wrap(g, font(), text("debtor.about"), Ui.RX0, 40, W, Ui.INK, 12);
            return;
        }
        Ui.title(g, font(), Component.literal(d.name()), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
        ui.row(g, "realms_civilization.den.debt", euro(d.sum()), Ui.RX0, Ui.RX1, 42, Ui.RED);
        ui.row(g, "realms_civilization.debtor.days", Integer.toString(d.days()), Ui.RX0, Ui.RX1, 54, Ui.INK);
        ui.row(g, "realms_civilization.debtor.purse", euro(d.purse()), Ui.RX0, Ui.RX1, 66, Ui.INK);
        ui.row(g, "realms_civilization.debtor.state", tr(d.collect() ? "debtor.collecting" : "debtor.waiting"), Ui.RX0, Ui.RX1, 78, Ui.INK);
        for (int i = 0; i < 3; i++) Ui.text(g, font(), tr("debtor." + i + ".about"), Ui.RX0, 122 + i * 34, W, SOFT);
    }

    private void raid(GuiGraphicsExtractor g, RingSnapshot r) {
        Ui.wrap(g, font(), text("raid.title"), Ui.LX0, Ui.TOP, W, Ui.RED, 2);
        Ui.bar(g, Ui.LX0, 82, W, 8, r.raid() / (double) Ring.RAID_SECONDS, r.raid() > 20 ? Ui.BRASS_DARK : Ui.RED);
        Ui.text(g, font(), tr("raid.left", r.raid()), Ui.LX0, 95, W, Ui.INK);
        Ui.wrap(g, font(), text(r.raidLab() ? "raid.about_lab" : "raid.about_house"), Ui.LX0, 114, W, Ui.INK, 8);
        for (Ring.Answer a : Ring.Answer.values()) Ui.wrap(g, font(), Component.translatable(a.translationKey() + ".about", euro(r.net().wage() * 12)), Ui.RX0, 58 + a.ordinal() * 40, W, SOFT, 2);
    }

    private void rehabText(GuiGraphicsExtractor g, CivSnapshot s, RingSnapshot r) {
        RingSnapshot.HabitLine h = r.habit();
        if (s.owner()) {
            if (r.patients().isEmpty()) Ui.wrap(g, font(), text("rehab.nobody"), Ui.LX0, Ui.TOP, W, SOFT, 6);
            for (int i = 0; i < ROWS && ui.scrolled() + i < r.patients().size(); i++) {
                RingSnapshot.PatientLine p = r.patients().get(ui.scrolled() + i);
                int y = Ui.TOP + 1 + i * ROW_H;
                String v = p.detox() > 0 ? tr("rehab.in_bed", p.detox()) : p.level() + " %";
                Ui.textRight(g, font(), v, Ui.LX1, y, p.detox() > 0 ? Ui.GREEN : p.level() >= Habits.HARD ? Ui.RED : SOFT);
                Ui.text(g, font(), p.name(), Ui.LX0, y, W - Ui.width(font(), v) - 6, Ui.INK);
            }
            Ui.label(g, font(), text("rehab.from"), Ui.LX0, 189, W, SOFT);
            RingSnapshot.PatientLine p = patient(s);
            Ui.title(g, font(), p == null ? text("rehab.title") : Component.literal(p.name()), Ui.RX0, Ui.RTOP - 2, W, Ui.INK);
            if (p != null) {
                meter(g, "rehab.level", p.level(), Ui.RX0, 40, p.level() >= Habits.HARD ? Ui.RED : Ui.BRASS_DARK);
                ui.row(g, "realms_civilization.rehab.what", CivScreen.tr(what(p.what()).translationKey()), Ui.RX0, Ui.RX1, 52, Ui.INK);
                Ui.wrap(g, font(), p.detox() > 0 ? text("rehab.day." + p.detox()) : text(p.level() >= Habits.LOST ? "rehab.stage.3" : p.level() >= Habits.HARD ? "rehab.stage.2" : p.level() >= Habits.OPEN ? "rehab.stage.1" : "rehab.stage.0"), Ui.RX0, 65, W, SOFT, 2);
            }
            ui.row(g, "realms_civilization.rehab.beds", Integer.toString(r.net().beds()), Ui.RX0, Ui.RX1, 118, r.net().beds() == 0 ? Ui.RED : Ui.INK);
        } else {
            Ui.wrap(g, font(), text("rehab.about"), Ui.LX0, Ui.TOP, W, Ui.INK, 12);
        }
        Ui.rule(g, Ui.RX0, Ui.RX1, 131);
        Ui.bold(g, font(), text("rehab.you"), Ui.RX0, 136, W, Ui.INK);
        meter(g, "rehab.level", h.level(), Ui.RX0, 148, h.level() >= Habits.HARD ? Ui.RED : h.level() > 0 ? Ui.BRASS_DARK : Ui.GREEN);
        Ui.wrap(g, font(), h.detox() > 0 ? text(h.today() ? "rehab.you_today" : "rehab.you_come", h.detox()) : text(h.level() == 0 ? "rehab.you_clean" : "rehab.you_start"), Ui.RX0, 161, W, SOFT, 3);
    }

    static List<Component> laws() { return List.of(text("law.houses"), text("law.alcohol"), text("law.substances")); }
}

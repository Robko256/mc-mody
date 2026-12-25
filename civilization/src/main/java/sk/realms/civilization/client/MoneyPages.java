package sk.realms.civilization.client;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.client.CivScreen.Tab;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Parcel;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.MoneySnapshot;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/** Stránky peňazí v správe osady: pokladnica, mzdy a sadzby, obchod s mestom, kataster a vlastník pracoviska. */
final class MoneyPages {
    static final int GOODS = 8;
    private static final int GOOD_H = 18, RATE_Y = 70, PAY_Y = 42, PAY_H = 13, PAYS = 12;
    /** Strana v zozname miezd podľa práce. */
    private int payPage;

    private List<Job> paid() { return java.util.Arrays.stream(Job.values()).filter(j -> j != Job.NONE && j != Job.HOST).skip((long) payPage * PAYS).limit(PAYS).toList(); }
    private static final int SOFT = Ui.INK_SOFT, FREE = 0xD9A92B, TAKEN = 0x2B3F5C, MINE = 0x2F7D3A;

    private final CivScreen ui;
    private String sum = "", price = "2000";
    private @Nullable String good;
    private @Nullable UUID parcel;
    private boolean lease;

    MoneyPages(CivScreen ui) { this.ui = ui; }

    /** Čo mení tlačidlá stránok peňazí. */
    String shape(CivSnapshot s) {
        MoneySnapshot m = s.money();
        MoneySnapshot.ParcelLine p = parcel(s);
        return m.open() + "" + m.sellHomes() + m.companies().size() + "|" + Objects.hash(m.rates(), m.pay()) + "|" + m.deals().stream().map(d -> d.trade() * 100_000 + d.keep()).toList().hashCode() + "|" + (p == null ? "" : p.id() + "" + p.holder())
                + s.works().stream().map(w -> w.craft().company()).toList().hashCode();
    }

    // ------------------------------------------------------------------ pomocné

    private static String tr(String key, Object... args) { return CivScreen.tr("realms_civilization." + key, args); }
    private static Component text(String key, Object... args) { return Component.translatable("realms_civilization." + key, args); }
    private Font font() { return ui.font(); }

    /** 12 345 € */
    static String euro(long v) { return (v < 0 ? "−" : "") + String.format(java.util.Locale.ROOT, "%,d", Math.abs(v)).replace(',', '\u00A0') + " €"; }

    /** Cena kusu zo stotín eura. */
    private static String cents(long v) { return v % 100 == 0 ? euro(v / 100) : String.format(java.util.Locale.ROOT, "%d,%02d €", v / 100, v % 100); }

    private static long number(String s) {
        String d = s.replaceAll("\\D", "");
        return d.isEmpty() ? 0 : Math.min(Integer.MAX_VALUE, Long.parseLong(d.length() > 10 ? d.substring(0, 10) : d));
    }

    private static long wage(MoneySnapshot m) { return m.cityWage() * m.rates().get(Budget.Rate.WAGE.ordinal()) / 100; }

    private static ItemStack stack(String good) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(good))); }

    private MoneySnapshot.@Nullable DealLine good(CivSnapshot s) {
        for (MoneySnapshot.DealLine d : s.money().deals()) if (d.good().equals(good)) return d;
        return s.money().deals().isEmpty() ? null : s.money().deals().getFirst();
    }

    private MoneySnapshot.@Nullable ParcelLine parcel(CivSnapshot s) {
        for (MoneySnapshot.ParcelLine p : s.money().parcels()) if (p.id().equals(parcel)) return p;
        return null;
    }

    private static UUID me() { return Minecraft.getInstance().player.getUUID(); }

    /** Komu patrí dom: obyvateľovi alebo osade. */
    static String owner(CivSnapshot s, UUID site) {
        for (MoneySnapshot.DeedLine d : s.money().deeds()) if (d.site().equals(site)) return d.owner();
        return tr("owner.settlement");
    }

    /** Mzda a úspory v detaile obyvateľa. */
    static void person(CivScreen ui, GuiGraphicsExtractor g, CivSnapshot s, CivSnapshot.CitizenLine c, int y) {
        CivSnapshot.Life l = c.life();
        boolean adult = c.age() >= Citizen.ADULT;
        if (adult) ui.row(g, l.wage() > 0 ? "realms_civilization.citizen.wage" : "realms_civilization.citizen.support", l.wage() > 0 ? euro(l.wage()) + (l.paid() >= 0 && l.paid() < 100 ? " · " + tr("citizen.paid", l.paid()) : "") : c.job() == Job.NONE.ordinal() ? euro(wage(s.money()) * s.money().rates().get(Budget.Rate.SUPPORT.ordinal()) / 100) : euro(0),
                Ui.RX0, Ui.RX1, y, l.paid() >= 0 && l.paid() < 100 ? Ui.RED : Ui.INK);
        ui.row(g, "realms_civilization.citizen.purse", euro(l.purse()), Ui.RX0, Ui.RX1, y + (adult ? 14 : 0), Ui.INK);
    }

    // ------------------------------------------------------------------ ovládanie

    void init(CivSnapshot s, Tab tab, CivSnapshot.@Nullable WorkLine w) {
        MoneySnapshot m = s.money();
        boolean own = s.owner();
        if (ui.onPage()) ui.add(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, text("back"), UiButton.Kind.SECONDARY, () -> ui.page(null));
        if (!m.open()) {
            if (own && tab == Tab.MONEY) ui.add(Ui.LX0, Ui.ACTION_Y, Ui.PAGE_W, Ui.ACTION_H, text("money.open"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.OPEN_MONEY, null, 0, ""));
            if (tab != Tab.EMPLOYER) return;
        }
        switch (tab) {
            case MONEY -> {
                if (!ui.tabNames().contains(Tab.WAGES)) {
                    List<Tab> pages = List.of(Tab.WAGES, Tab.TRADE, Tab.CADASTRE);
                    for (int i = 0; i < 3; i++) {
                        Tab t = pages.get(i);
                        ui.add(Ui.LX0 + i * 60, Ui.ACTION_Y, 56, Ui.ACTION_H, text("tab." + t.name().toLowerCase(java.util.Locale.ROOT)), UiButton.Kind.SECONDARY, () -> ui.page(t));
                    }
                }
                if (!own) return;
                ui.field(Ui.RX0, Ui.ACTION_Y, 56, Ui.ACTION_H, "realms_civilization.money.sum", 9, sum, v -> sum = v);
                ui.add(Ui.RX0 + 60, Ui.ACTION_Y, 56, Ui.ACTION_H, text("money.deposit"), UiButton.Kind.PRIMARY, () -> move(CivAction.Kind.DEPOSIT));
                ui.add(Ui.RX0 + 120, Ui.ACTION_Y, 56, Ui.ACTION_H, text("money.withdraw"), UiButton.Kind.SECONDARY, () -> move(CivAction.Kind.WITHDRAW));
            }
            case WAGES -> {
                int pays = (Job.values().length - 3) / PAYS + 1;
                ui.add(Ui.RX0, Ui.ACTION_Y, Ui.PAGE_W, Ui.ACTION_H, text("pay.more", payPage + 1, pays), UiButton.Kind.SECONDARY, () -> {
                    payPage = (payPage + 1) % pays;
                    ui.refresh();
                });
                if (!own) return;
                for (Budget.Rate r : Budget.Rate.values()) {
                    int now = m.rates().get(r.ordinal()), y = RATE_Y - 3 + r.ordinal() * 17;
                    ui.add(Ui.LX1 - 36, y, 17, 14, Component.literal("−"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.RATE, null, now - 5, r.name())).active = now > r.min;
                    ui.add(Ui.LX1 - 17, y, 17, 14, Component.literal("+"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.RATE, null, now + 5, r.name())).active = now < r.max;
                }
                ui.add(Ui.LX0, Ui.ACTION_Y, Ui.PAGE_W, Ui.ACTION_H, text(m.sellHomes() ? "home.selling" : "home.not_selling"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.HOMES, null, 0, "")).selected(m.sellHomes());
                int line = 0;
                for (Job j : paid()) {
                    int now = m.pay().get(j.ordinal()), y = PAY_Y - 2 + line++ * PAY_H;
                    ui.add(Ui.RX1 - 29, y, 14, 12, Component.literal("−"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.JOB_PAY, null, j.ordinal(), Integer.toString(Math.max(0, now - 10)))).active = now > 0;
                    ui.add(Ui.RX1 - 14, y, 14, 12, Component.literal("+"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.JOB_PAY, null, j.ordinal(), Integer.toString(Math.min(300, now + 10)))).active = now < 300;
                }
            }
            case TRADE -> {
                MoneySnapshot.DealLine d = good(s);
                if (!own || d == null) return;
                for (Budget.Trade t : Budget.Trade.values()) ui.add(Ui.RX0 + t.ordinal() % 2 * 89, 98 + t.ordinal() / 2 * 17, 87, 15, text("trade." + t.name().toLowerCase(java.util.Locale.ROOT)), UiButton.Kind.SECONDARY, () -> deal(d, t, d.keep())).selected(d.trade() == t.ordinal());
                int i = 0;
                for (int by : new int[]{-64, -16, 16, 64}) ui.add(Ui.RX0 + i++ * 45, 150, 41, 15, Component.literal((by < 0 ? "− " : "+ ") + Math.abs(by)), UiButton.Kind.SECONDARY, () -> deal(d, Budget.Trade.values()[d.trade()], d.keep() + by));
            }
            case CADASTRE -> {
                MoneySnapshot.ParcelLine p = parcel(s);
                if (p == null) {
                    if (!own) return;
                    for (int i = 0; i < 2; i++) {
                        boolean l = i == 1;
                        ui.add(Ui.RX0 + i * 89, 54, 87, 15, text(l ? "parcel.lease" : "parcel.sale"), UiButton.Kind.SECONDARY, () -> {
                            if (lease != l) price = l ? "50" : "2000";
                            lease = l;
                            ui.refresh();
                        }).selected(lease == l);
                    }
                    ui.field(Ui.RX0 + 89, 74, 87, 15, "realms_civilization.parcel.price_field", 7, price, v -> price = v);
                    return;
                }
                boolean free = p.holder().equals(CivSnapshot.NONE), mine = p.holder().equals(me());
                if (free) ui.add(Ui.RX0, Ui.ACTION_Y - (own ? 19 : 0), 176, Ui.ACTION_H, text(p.lease() ? "parcel.rent_it" : "parcel.buy_it"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.PARCEL_TAKE, p.id(), 0, "")).active = m.mine() >= p.price();
                if (free && own || mine) ui.add(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text(ui.confirm() ? "land.remove_sure" : mine ? "parcel.leave" : "parcel.remove"), UiButton.Kind.DANGER, () -> {
                    if (ui.confirm()) ui.send(mine ? CivAction.Kind.PARCEL_LEAVE : CivAction.Kind.PARCEL_DEL, p.id(), 0, "");
                    ui.confirm(!ui.confirm());
                    ui.refresh();
                });
            }
            case EMPLOYER -> {
                if (!own || w == null) return;
                ui.add(Ui.LX0, Ui.TOP, Ui.PAGE_W, 16, text("owner.settlement"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.COMPANY, w.id(), 0, "")).selected(w.craft().company().isEmpty());
                for (int i = 0; i < Math.min(8, m.companies().size()); i++) {
                    MoneySnapshot.CompanyLine c = m.companies().get(i);
                    ui.add(Ui.LX0, Ui.TOP + 19 + i * 18, Ui.PAGE_W, 16, Component.literal(c.name()), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.COMPANY, w.id(), 0, c.id())).selected(w.craft().company().equals(c.id()));
                }
            }
            default -> { }
        }
    }

    private void move(CivAction.Kind kind) {
        long v = number(sum);
        if (v <= 0) return;
        ui.send(kind, null, (int) v, "");
        sum = "";
        ui.refresh();
    }

    private void deal(MoneySnapshot.DealLine d, Budget.Trade t, int keep) { ui.send(CivAction.Kind.DEAL, null, Math.max(0, Math.min(CivMenu.MAX_GOAL, keep)), d.good() + " " + t.name()); }

    boolean click(CivSnapshot s, Tab tab, double ax, double ay, int x, int y) {
        if (!s.money().open()) return false;
        if (tab == Tab.TRADE && x >= Ui.LX0 && x < Ui.LX1 && y >= 0 && y < GOODS * GOOD_H) {
            int i = ui.scrolled() + y / GOOD_H;
            if (i >= s.money().deals().size()) return false;
            good = s.money().deals().get(i).good();
            ui.refresh();
            return true;
        }
        if (tab != Tab.CADASTRE || !ui.map.inside(ax, ay)) return false;
        int bx = ui.map.blockX(ax), bz = ui.map.blockZ(ay);
        parcel = null;
        for (MoneySnapshot.ParcelLine p : s.money().parcels()) if (bx >= p.x0() && bx <= p.x1() && bz >= p.z0() && bz <= p.z1()) parcel = p.id();
        ui.drag = parcel == null && s.owner() ? new int[]{bx, bz, bx, bz} : null;
        ui.confirm(false);
        ui.refresh();
        return true;
    }

    /** Potiahnutý obdĺžnik na mape = nová parcela. */
    void drop(CivSnapshot s, int[] d) {
        if (d[0] == d[2] && d[1] == d[3]) return;
        ui.send(CivAction.Kind.PARCEL_ADD, null, (int) number(price), (lease ? "1 " : "0 ") + d[0] + " " + d[1] + " " + d[2] + " " + d[3]);
    }

    /** Pre scenár snímok: vyberie tovar a parcelu podľa poradia. */
    void show(CivSnapshot s, int deal, int plot) {
        if (deal >= 0 && deal < s.money().deals().size()) good = s.money().deals().get(deal).good();
        parcel = plot < 0 || plot >= s.money().parcels().size() ? null : s.money().parcels().get(plot).id();
        ui.refresh();
    }

    // ------------------------------------------------------------------ kreslenie

    void background(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        if (!s.money().open()) return;
        if (tab == Tab.TRADE) for (int i = 0; i < GOODS && ui.scrolled() + i < s.money().deals().size(); i++) {
            int y = Ui.TOP - 2 + i * GOOD_H;
            if (s.money().deals().get(ui.scrolled() + i) == good(s)) Ui.selected(g, Ui.LX0 - 2, y, Ui.LX1 + 2, y + GOOD_H);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + GOOD_H, Ui.ZEBRA);
        }
        if (tab == Tab.WAGES) for (int i = 0; i < paid().size(); i += 2) g.fill(Ui.RX0 - 2, PAY_Y - 2 + i * PAY_H, Ui.RX1 + 2, PAY_Y - 2 + (i + 1) * PAY_H, Ui.ZEBRA);
        if (tab != Tab.CADASTRE) return;
        ui.land(g, s);
        for (MoneySnapshot.ParcelLine p : s.money().parcels()) {
            int color = p.holder().equals(CivSnapshot.NONE) ? FREE : p.holder().equals(me()) ? MINE : TAKEN;
            ui.frame(g, p.x0(), p.z0(), p.x1(), p.z1(), color | 0xA0000000, p.id().equals(parcel) ? 0xFFFFFFFF : 0xFF2A1D10);
        }
        int[] d = ui.drag;
        if (d != null) ui.frame(g, Math.min(d[0], d[2]), Math.min(d[1], d[3]), Math.max(d[0], d[2]), Math.max(d[1], d[3]), problem(s, d).isEmpty() ? FREE | 0xC0000000 : 0xB09B2C1F, 0xFFFFFFFF);
    }

    /** Dôvod, prečo sa ťahaná parcela nedá vytýčiť (posledné slovo má server). */
    private String problem(CivSnapshot s, int[] d) {
        int x0 = Math.min(d[0], d[2]), x1 = Math.max(d[0], d[2]), z0 = Math.min(d[1], d[3]), z1 = Math.max(d[1], d[3]);
        if (x1 - x0 + 1 < Parcel.MIN || z1 - z0 + 1 < Parcel.MIN) return "parcel.small";
        if (x1 - x0 + 1 > Parcel.MAX || z1 - z0 + 1 > Parcel.MAX) return "parcel.big";
        if (number(price) < 1 || number(price) > Parcel.MAX_PRICE) return "parcel.price";
        for (MoneySnapshot.ParcelLine p : s.money().parcels()) if (x0 <= p.x1() && p.x0() <= x1 && z0 <= p.z1() && p.z0() <= z1) return "parcel.overlap";
        for (CivSnapshot.ZoneLine p : s.zones()) if (x0 <= p.x1() && p.x0() <= x1 && z0 <= p.z1() && p.z0() <= z1) return "parcel.field";
        return "";
    }

    void draw(GuiGraphicsExtractor g, CivSnapshot s, Tab tab, CivSnapshot.@Nullable WorkLine w) {
        MoneySnapshot m = s.money();
        if (tab == Tab.EMPLOYER) {
            employer(g, s, w);
            return;
        }
        if (!m.open()) {
            closed(g, m, tab);
            return;
        }
        switch (tab) {
            case MONEY -> treasury(g, s, m);
            case WAGES -> wages(g, s, m);
            case TRADE -> trade(g, s, m);
            case CADASTRE -> cadastre(g, s, m);
            default -> { }
        }
    }

    private void closed(GuiGraphicsExtractor g, MoneySnapshot m, Tab tab) {
        Ui.bold(g, font(), text("money.closed"), Ui.LX0, Ui.TOP, Ui.PAGE_W, Ui.INK);
        int y = Ui.TOP + 15;
        if (tab != Tab.MONEY) {
            Ui.wrap(g, font(), text("money.no_account"), Ui.LX0, y, Ui.PAGE_W, SOFT, 4);
            return;
        }
        Ui.wrap(g, font(), text("money.about"), Ui.LX0, y, Ui.PAGE_W, SOFT, 9);
        Ui.title(g, font(), text("money.before"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        ui.row(g, "realms_civilization.money.need", euro(m.need()), Ui.RX0, Ui.RX1, 48, Ui.INK);
        ui.row(g, "realms_civilization.money.mine", euro(m.mine()), Ui.RX0, Ui.RX1, 62, Ui.INK);
        ui.row(g, "realms_civilization.money.city_wage", euro(m.cityWage()), Ui.RX0, Ui.RX1, 76, Ui.INK);
        Ui.wrap(g, font(), text("money.advice", euro(m.need() * 5)), Ui.RX0, 96, 176, SOFT, 6);
    }

    private void treasury(GuiGraphicsExtractor g, CivSnapshot s, MoneySnapshot m) {
        Ui.label(g, font(), text("money.balance"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT);
        Ui.big(g, font(), euro(m.balance()), Ui.LX0, Ui.TOP + 10, Ui.PAGE_W, m.balance() < m.need() ? Ui.RED : Ui.INK);
        MoneySnapshot.DayLine d = m.days().isEmpty() ? null : m.days().getLast();
        long in = 0, out = 0;
        if (d != null) for (Budget.Flow f : Budget.Flow.values()) {
            if (f.income) in += d.sums().get(f.ordinal());
            else out += d.sums().get(f.ordinal());
        }
        int y = 88;
        ui.row(g, "realms_civilization.money.need", euro(m.need()), Ui.LX0, Ui.LX1, y, Ui.INK);
        long left = m.need() <= 0 ? 99 : m.balance() / m.need();
        ui.row(g, "realms_civilization.money.lasts", left >= 99 ? "99+" : tr("money.days", left), Ui.LX0, Ui.LX1, y += 13, left < 3 ? Ui.RED : Ui.INK);
        ui.row(g, "realms_civilization.money.savings", euro(m.savings()), Ui.LX0, Ui.LX1, y += 13, Ui.INK);
        ui.row(g, "realms_civilization.money.unpaid", Integer.toString(m.unpaid()), Ui.LX0, Ui.LX1, y += 13, m.unpaid() > 0 ? Ui.RED : Ui.INK);
        if (m.days().size() > 1) {
            Ui.label(g, font(), text("money.chart"), Ui.LX0, 143, Ui.PAGE_W, SOFT);
            Ui.lineChart(g, m.days().stream().map(MoneySnapshot.DayLine::balance).toList(), Ui.LX0, 154, Ui.LX1, 192, Ui.GREEN, false);
        }
        Ui.title(g, font(), d == null ? text("money.budget") : text("money.budget_day", d.day()), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        y = 42;
        if (d == null) Ui.wrap(g, font(), text("money.no_days"), Ui.RX0, y, 176, SOFT, 4);
        else {
            for (Budget.Flow f : Budget.Flow.values()) {
                long v = d.sums().get(f.ordinal());
                if (v == 0 || y > 154) continue;
                ui.row(g, f.translationKey(), (f.income ? "+" : "−") + euro(v), Ui.RX0, Ui.RX1, y, f.income ? Ui.GREEN : Ui.RED);
                y += 11;
            }
            Ui.rule(g, Ui.RX0, Ui.RX1, y + 1);
            Ui.boldRight(g, font(), (in >= out ? "+" : "−") + euro(Math.abs(in - out)), Ui.RX1, y + 5, in >= out ? Ui.GREEN : Ui.RED);
            Ui.bold(g, font(), text("money.result"), Ui.RX0, y + 5, 90, Ui.INK);
        }
        Ui.text(g, font(), tr("money.mine") + ": " + euro(m.mine()), Ui.RX0, 187, 176, SOFT);
    }

    private void wages(GuiGraphicsExtractor g, CivSnapshot s, MoneySnapshot m) {
        ui.row(g, "realms_civilization.money.city_wage", euro(m.cityWage()), Ui.LX0, Ui.LX1, Ui.TOP, Ui.INK);
        long wage = wage(m);
        for (Budget.Rate r : Budget.Rate.values()) {
            int now = m.rates().get(r.ordinal());
            long v = r == Budget.Rate.WAGE ? wage : wage * now / 100;
            ui.row(g, r.translationKey(), now + " % · " + euro(v), Ui.LX0, Ui.LX1 - 40, RATE_Y + r.ordinal() * 17, Ui.INK);
        }
        Ui.wrap(g, font(), text("rate.about"), Ui.LX0, 141, Ui.PAGE_W, SOFT, 2);
        int homes = (int) s.sites().stream().filter(x -> x.state() == sk.realms.civilization.core.Site.State.DONE.ordinal() && Blueprint.get(x.plan()) != null && Blueprint.get(x.plan()).kind().home()).count();
        ui.row(g, "realms_civilization.home.owned", tr("site.lives", m.deeds().size(), homes), Ui.LX0, Ui.LX1, 170, Ui.INK);
        ui.row(g, "realms_civilization.home.price", euro(Math.max(1, wage * m.rates().get(Budget.Rate.RENT.ordinal()) / 100) * 20), Ui.LX0, Ui.LX1, 183, Ui.INK);
        Ui.title(g, font(), text("pay.title"), Ui.RX0, Ui.RTOP - 2, ui.onPage() ? 112 : 176, Ui.INK);
        int line = 0;
        for (Job j : paid()) {
            int now = m.pay().get(j.ordinal()), y = PAY_Y + line++ * PAY_H;
            long people = s.citizens().stream().filter(c -> c.job() == j.ordinal()).count();
            String v = now + " % · " + euro(wage * now / 100);
            Ui.textRight(g, font(), v, Ui.RX1 - 33, y, people > 0 ? Ui.INK : SOFT);
            Ui.text(g, font(), tr("job.title." + j.key()) + (people > 0 ? " " + people : ""), Ui.RX0, y, 140 - Ui.width(font(), v), people > 0 ? Ui.INK : SOFT);
        }
    }

    private void trade(GuiGraphicsExtractor g, CivSnapshot s, MoneySnapshot m) {
        for (int i = 0; i < GOODS && ui.scrolled() + i < m.deals().size(); i++) {
            MoneySnapshot.DealLine d = m.deals().get(ui.scrolled() + i);
            int y = Ui.TOP - 1 + i * GOOD_H;
            g.item(stack(d.good()), Ui.LX0, y);
            Budget.Trade t = Budget.Trade.values()[d.trade()];
            String v = t == Budget.Trade.NONE ? CivScreen.compact(d.have()) : tr("trade.short." + t.name().toLowerCase(java.util.Locale.ROOT)) + " · " + CivScreen.compact(d.have());
            Ui.textRight(g, font(), v, Ui.LX1, y + 4, t == Budget.Trade.NONE ? SOFT : Ui.GREEN);
            Ui.text(g, font(), stack(d.good()).getHoverName().getString(), Ui.LX0 + 20, y + 4, Ui.PAGE_W - 26 - Ui.width(font(), v), Ui.INK);
        }
        MoneySnapshot.DealLine d = good(s);
        if (d == null) return;
        Ui.title(g, font(), stack(d.good()).getHoverName(), Ui.RX0, Ui.RTOP, ui.onPage() ? 112 : 176, Ui.INK);
        ui.row(g, "realms_civilization.trade.bid", d.bid() <= 0 ? "–" : cents(d.bid()), Ui.RX0, Ui.RX1, 46, Ui.INK);
        ui.row(g, "realms_civilization.trade.ask", d.ask() <= 0 ? "–" : cents(d.ask()), Ui.RX0, Ui.RX1, 59, Ui.INK);
        ui.row(g, "realms_civilization.goods.have", Long.toString(d.have()), Ui.RX0, Ui.RX1, 72, Ui.INK);
        Ui.label(g, font(), text("trade.what"), Ui.RX0, 87, 176, SOFT);
        ui.row(g, "realms_civilization.trade.keep", Integer.toString(d.keep()), Ui.RX0, Ui.RX1, 137, Ui.INK);
        if (d.units() > 0) Ui.wrap(g, font(), text(d.money() >= 0 ? "trade.sold" : "trade.bought", d.units(), euro(Math.abs(d.money()))), Ui.RX0, 171, 176, d.money() >= 0 ? Ui.GREEN : Ui.INK, 1);
        Ui.wrap(g, font(), m.hands() > 0 ? text("trade.hands", m.hands()) : text("trade.no_hands"), Ui.RX0, 184, 176, m.hands() > 0 ? SOFT : Ui.RED, 3);
    }

    private void cadastre(GuiGraphicsExtractor g, CivSnapshot s, MoneySnapshot m) {
        Ui.title(g, font(), text("tab.cadastre"), Ui.RX0, Ui.RTOP, ui.onPage() ? 112 : 176, Ui.INK);
        MoneySnapshot.ParcelLine p = parcel(s);
        int[] d = ui.drag;
        if (p != null) {
            boolean free = p.holder().equals(CivSnapshot.NONE);
            Ui.bold(g, font(), free ? text(p.lease() ? "parcel.for_lease" : "parcel.for_sale") : Component.literal(p.name()), Ui.RX0, 48, 176, free ? Ui.GREEN : Ui.INK);
            ui.row(g, "realms_civilization.land.size", tr("catalog.size", p.x1() - p.x0() + 1, p.z1() - p.z0() + 1), Ui.RX0, Ui.RX1, 64, Ui.INK);
            ui.row(g, p.lease() ? "realms_civilization.parcel.per_day" : "realms_civilization.parcel.price_label", euro(p.price()), Ui.RX0, Ui.RX1, 78, Ui.INK);
            if (p.owes() > 0) ui.row(g, "realms_civilization.parcel.owes", tr("money.days", p.owes()), Ui.RX0, Ui.RX1, 92, Ui.RED);
            Ui.wrap(g, font(), text(free ? "parcel.free_about" : p.lease() ? "parcel.lease_about" : "parcel.sold_about"), Ui.RX0, 110, 176, SOFT, 5);
            return;
        }
        if (s.owner()) {
            Ui.label(g, font(), text("parcel.new"), Ui.RX0, 43, 176, SOFT);
            Ui.text(g, font(), tr(lease ? "parcel.per_day" : "parcel.price_label"), Ui.RX0, 78, 86, Ui.INK);
        }
        int y = 100;
        if (d != null) {
            String bad = problem(s, d);
            Ui.bold(g, font(), text("catalog.size", Math.abs(d[2] - d[0]) + 1, Math.abs(d[3] - d[1]) + 1), Ui.RX0, y, 176, Ui.INK);
            Ui.wrap(g, font(), text(bad.isEmpty() ? "land.drop" : bad), Ui.RX0, y + 14, 176, bad.isEmpty() ? Ui.GREEN : Ui.RED, 3);
        } else Ui.wrap(g, font(), text(s.owner() ? "parcel.help" : "parcel.help_guest"), Ui.RX0, y, 176, Ui.INK, 5);
        long taken = m.parcels().stream().filter(o -> !o.holder().equals(CivSnapshot.NONE)).count();
        key(g, 164, FREE, tr("parcel.count_free", m.parcels().size() - taken));
        key(g, 178, TAKEN, tr("parcel.count_taken", taken));
        key(g, 192, 0x5A4326, tr("parcel.count_homes", m.deeds().size()));
    }

    private void key(GuiGraphicsExtractor g, int y, int color, String text) {
        g.fill(Ui.RX0, y, Ui.RX0 + 8, y + 8, color | 0xFF000000);
        Ui.text(g, font(), text, Ui.RX0 + 13, y, 163, Ui.INK);
    }

    private void employer(GuiGraphicsExtractor g, CivSnapshot s, CivSnapshot.@Nullable WorkLine w) {
        Blueprint b = w == null ? null : CivScreen.plan(s, w.id());
        if (b == null) return;
        Ui.title(g, font(), text("building." + b.kind().key()), Ui.RX0, Ui.RTOP, 112, Ui.INK);
        String name = s.money().companies().stream().filter(c -> c.id().equals(w.craft().company())).map(MoneySnapshot.CompanyLine::name).findFirst().orElse(tr("owner.settlement"));
        ui.row(g, "realms_civilization.work.owner", name, Ui.RX0, Ui.RX1, 48, Ui.INK);
        Ui.wrap(g, font(), text("owner.about"), Ui.RX0, 66, 176, SOFT, 9);
        if (!s.money().open()) Ui.wrap(g, font(), text("money.no_account"), Ui.RX0, 170, 176, Ui.RED, 3);
    }
}

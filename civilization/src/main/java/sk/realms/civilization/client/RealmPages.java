package sk.realms.civilization.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.client.CivScreen.Tab;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.SettlementKind;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.RealmSnapshot;
import sk.realms.civilization.world.RealmService;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/** Stránky sídiel v Prehľade: zoznam sídiel a osadníci, vozy medzi sídlami, výprava do Netheru. */
final class RealmPages {
    static final int ROWS = 6;
    private static final int SOFT = Ui.INK_SOFT, CARD = 27, W = 176, GOODS = 27, CELL = 19;

    private final CivScreen ui;
    private @Nullable UUID picked;
    private @Nullable ItemStackTemplate good;
    /** Vyberá sa druh nového sídla. */
    private boolean founding;
    private SettlementKind kind = SettlementKind.VILLAGE;

    RealmPages(CivScreen ui) { this.ui = ui; }

    static boolean has(Tab t) { return t == Tab.REALM || t == Tab.HAULS || t == Tab.NETHER; }

    String shape(CivSnapshot s) {
        RealmSnapshot r = s.realm();
        return r.here().toString() + r.places().stream().map(p -> p.id() + p.name() + p.kind() + p.subsidy() + (p.beds() > 0)).toList() + r.charter() + r.charterProblem() + r.promoteProblem() + r.nether().problem() + r.nether().standing() + r.orders().size() + r.hauls().size();
    }

    private static String tr(String key, Object... args) { return CivScreen.tr("realms_civilization." + key, args); }
    private static Component text(String key, Object... args) { return Component.translatable("realms_civilization." + key, args); }
    private Font font() { return ui.font(); }
    private static SettlementKind kind(RealmSnapshot.Place p) { return SettlementKind.values()[Math.floorMod(p.kind(), SettlementKind.values().length)]; }
    private static String name(RealmSnapshot.Place p) { return p.name().isEmpty() ? tr("settlement.default", p.owner()) : p.name(); }

    /** Pre scenár snímok. */
    void show(CivSnapshot s, boolean founding, int row, int goodRow) {
        this.founding = founding;
        picked = row >= 0 && row < s.realm().places().size() ? s.realm().places().get(row).id() : null;
        good = goodRow >= 0 && goodRow < s.stock().size() ? s.stock().get(goodRow).item() : null;
        ui.refresh();
    }

    int listSize(CivSnapshot s, Tab t) { return t == Tab.REALM && !founding ? s.realm().places().size() : t == Tab.HAULS ? (s.stock().size() + 8) / 9 : 0; }
    int page(Tab t) { return t == Tab.HAULS ? GOODS / 9 : ROWS; }

    private static RealmSnapshot.@Nullable Place place(CivSnapshot s, UUID id) {
        for (RealmSnapshot.Place p : s.realm().places()) if (p.id().equals(id)) return p;
        return null;
    }

    private RealmSnapshot.@Nullable Place picked(CivSnapshot s) {
        RealmSnapshot.Place p = picked == null ? null : place(s, picked);
        return p == null ? place(s, s.realm().here()) : p;
    }

    private List<RealmSnapshot.Place> others(CivSnapshot s) { return s.realm().places().stream().filter(p -> !p.id().equals(s.realm().here())).limit(6).toList(); }

    /** Cieľ vozov: vybrané sídlo, inak prvé iné. */
    private RealmSnapshot.@Nullable Place target(CivSnapshot s) {
        List<RealmSnapshot.Place> all = others(s);
        for (RealmSnapshot.Place p : all) if (p.id().equals(picked)) return p;
        return all.isEmpty() ? null : all.getFirst();
    }

    boolean click(CivSnapshot s, Tab tab, int x, int y) {
        if (x < Ui.LX0 || x >= Ui.LX1 || y < 0) return false;
        if (tab == Tab.REALM && !founding && y < ROWS * CARD) {
            int i = ui.scrolled() + y / CARD;
            if (i >= s.realm().places().size()) return false;
            picked = s.realm().places().get(i).id();
            ui.refresh();
            return true;
        }
        int gy = y - goodsTop(s) + Ui.TOP;
        if (tab == Tab.HAULS && gy >= 0 && gy < GOODS / 9 * CELL && (x - Ui.LX0) / CELL < 9) {
            int i = (ui.scrolled() + gy / CELL) * 9 + (x - Ui.LX0) / CELL;
            if (i >= s.stock().size()) return false;
            good = s.stock().get(i).item();
            ui.refresh();
            return true;
        }
        return false;
    }

    private int goodsTop(CivSnapshot s) { return Ui.TOP + 28 + (Math.max(1, others(s).size()) + 1) / 2 * 17; }

    // ------------------------------------------------------------------ ovládanie

    void init(CivSnapshot s, Tab tab) {
        List<Tab> pages = List.of(Tab.REALM, Tab.HAULS, Tab.NETHER);
        for (int i = 0; i < 3; i++) {
            Tab t = pages.get(i);
            ui.add(Ui.RX0 + i * 53, Ui.RTOP - 2, 52, 14, text("tab." + t.name().toLowerCase(java.util.Locale.ROOT) + ".short"), UiButton.Kind.SECONDARY, () -> {
                founding = false;
                ui.page(t);
            }).selected(t == tab);
        }
        ui.add(Ui.RX0 + 161, Ui.RTOP - 2, 15, 14, Component.literal("<"), UiButton.Kind.SECONDARY, () -> {
            founding = false;
            ui.page(null);
        });
        if (!s.owner()) return;
        switch (tab) {
            case REALM -> realm(s);
            case HAULS -> hauls(s);
            default -> {
                RealmSnapshot.Nether n = s.realm().nether();
                ui.add(Ui.LX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("nether.send"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.EXPEDITION, null, 0, "")).active = n.problem().isEmpty();
                ui.add(Ui.RX0, Ui.ACTION_Y, W, Ui.ACTION_H, text(n.standing() ? "nether.standing" : "nether.once"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.STANDING, null, 0, "")).selected(n.standing());
            }
        }
    }

    private void realm(CivSnapshot s) {
        RealmSnapshot r = s.realm();
        if (founding) {
            for (SettlementKind k : SettlementKind.values()) ui.add(Ui.LX0, Ui.TOP + k.ordinal() * 19, W, 17, Component.translatable(k.translationKey()), UiButton.Kind.SECONDARY, () -> {
                kind = k;
                ui.refresh();
            }).selected(k == kind);
            ui.add(Ui.LX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("back"), UiButton.Kind.SECONDARY, () -> {
                founding = false;
                ui.refresh();
            });
            ui.add(Ui.RX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("charter.outfit"), UiButton.Kind.PRIMARY, () -> {
                ui.send(CivAction.Kind.CHARTER, null, kind.ordinal(), "");
                founding = false;
                ui.refresh();
            }).active = r.charter() < 0 && r.charterProblem().isEmpty() && affordable(s);
            return;
        }
        if (r.charter() < 0) ui.add(Ui.LX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("charter.new"), UiButton.Kind.PRIMARY, () -> {
            founding = true;
            ui.refresh();
        });
        else ui.add(Ui.LX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("charter.dismiss"), UiButton.Kind.DANGER, () -> ui.send(CivAction.Kind.CHARTER, null, -1, "")).active = r.charterHere();
        RealmSnapshot.Place p = picked(s);
        if (p == null) return;
        if (p.id().equals(r.here())) {
            if (kind(p) != SettlementKind.TOWN) ui.add(Ui.RX0, Ui.ACTION_Y, W, Ui.ACTION_H, text("promote.button"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.PROMOTE, null, 0, "")).active = r.promoteProblem().isEmpty();
            return;
        }
        if (p != r.places().getFirst()) ui.add(Ui.RX0, Ui.ACTION_Y - 20, W, 16, text(p.subsidy() ? "subsidy.on" : "subsidy.off"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.SUBSIDY, p.id(), 0, "")).selected(p.subsidy());
        ui.add(Ui.RX0, Ui.ACTION_Y, 87, Ui.ACTION_H, text("move.send"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.SEND_FAMILY, p.id(), 0, "")).active = p.beds() > 0;
        ui.add(Ui.RX0 + 89, Ui.ACTION_Y, 87, Ui.ACTION_H, text("realm.open"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.OPEN_REALM, p.id(), 0, ""));
    }

    private boolean affordable(CivSnapshot s) {
        return s.materials().get(Material.WOOD.ordinal()) >= kind.wood && s.materials().get(Material.STONE.ordinal()) >= kind.stone && s.realm().nether().food() >= kind.food;
    }

    private void goods(CivAction.Kind action, UUID to, ItemStackTemplate item, int amount) {
        ClientPacketDistributor.sendToServer(new CivAction(ui.getMenu().containerId, action.ordinal(), to, amount, "", Optional.of(item)));
    }

    private void hauls(CivSnapshot s) {
        List<RealmSnapshot.Place> all = others(s);
        for (int i = 0; i < all.size(); i++) {
            RealmSnapshot.Place p = all.get(i);
            ui.add(Ui.LX0 + i % 2 * 89, Ui.TOP + 11 + i / 2 * 17, 87, 15, Component.literal(name(p)), UiButton.Kind.SECONDARY, () -> {
                picked = p.id();
                ui.refresh();
            }).selected(p == target(s));
        }
        RealmSnapshot.Place to = target(s);
        if (to == null) return;
        if (good != null) {
            int[] once = {64, 192, 576}, keep = {64, 256, 1024};
            for (int i = 0; i < 3; i++) {
                int n = once[i], k = keep[i];
                ItemStackTemplate item = good;
                ui.add(Ui.RX0 + i * 59, 72, 57, 15, Component.literal(Integer.toString(n)), UiButton.Kind.PRIMARY, () -> goods(CivAction.Kind.HAUL, to.id(), item, n));
                ui.add(Ui.RX0 + i * 59, 102, 57, 15, Component.literal(Integer.toString(k)), UiButton.Kind.SECONDARY, () -> goods(CivAction.Kind.SUPPLY_ORDER, to.id(), item, k))
                        .selected(s.realm().orders().stream().anyMatch(o -> o.to().equals(to.id()) && o.from().equals(s.realm().here()) && o.item().equals(item) && o.keep() == k));
            }
        }
        int y = 136;
        for (RealmSnapshot.OrderLine o : orders(s)) {
            ui.add(Ui.RX1 - 16, y, 16, 14, Component.literal("×"), UiButton.Kind.SECONDARY, () -> goods(CivAction.Kind.SUPPLY_ORDER, o.to(), o.item(), 0));
            y += 17;
        }
    }

    private static List<RealmSnapshot.OrderLine> orders(CivSnapshot s) { return s.realm().orders().stream().filter(o -> o.from().equals(s.realm().here())).limit(5).toList(); }

    // ------------------------------------------------------------------ kreslenie

    void background(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        if (tab == Tab.REALM && !founding) for (int i = 0; i < ROWS && ui.scrolled() + i < s.realm().places().size(); i++) {
            int y = Ui.TOP - 2 + i * CARD;
            if (s.realm().places().get(ui.scrolled() + i) == picked(s)) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + CARD, Ui.ROW_SELECTED);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + CARD, 0x14704020);
        }
        if (tab == Tab.HAULS && !others(s).isEmpty()) for (int i = 0; i < GOODS; i++) {
            int x = Ui.LX0 + 1 + i % 9 * CELL, y = goodsTop(s) + i / 9 * CELL, at = ui.scrolled() * 9 + i;
            Ui.slot(g, x, y);
            if (at >= s.stock().size()) continue;
            if (s.stock().get(at).item().equals(good)) g.fill(x, y, x + 16, y + 16, 0x80D9A92B);
            g.item(s.stock().get(at).item().create(), x, y);
        }
    }

    void draw(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        switch (tab) {
            case REALM -> {
                if (founding) foundText(g, s);
                else realmText(g, s);
            }
            case HAULS -> haulText(g, s);
            default -> netherText(g, s);
        }
    }

    private static String days(long tenths) { return tenths < 0 ? "–" : tr("stat.food_value", tenths / 10, tenths % 10); }

    private void realmText(GuiGraphicsExtractor g, CivSnapshot s) {
        RealmSnapshot r = s.realm();
        if (!s.owner()) {
            Ui.wrap(g, font(), text("realm.foreign"), Ui.LX0, Ui.TOP, W, SOFT, 3);
            return;
        }
        for (int i = 0; i < ROWS && ui.scrolled() + i < r.places().size(); i++) {
            RealmSnapshot.Place p = r.places().get(ui.scrolled() + i);
            int y = Ui.TOP + 1 + i * CARD;
            String n = tr("realm.people", p.people());
            Ui.textRight(g, font(), n, Ui.LX1, y, Ui.INK);
            Ui.bold(g, font(), Component.literal(name(p)), Ui.LX0, y, W - Ui.width(font(), n) - 6, Ui.INK);
            String jobs = p.jobs() > 0 ? tr("realm.jobs", p.jobs()) : p.idle() > 0 ? tr("realm.idle", p.idle()) : "";
            Ui.textRight(g, font(), jobs, Ui.LX1, y + 11, p.jobs() > 0 ? Ui.GREEN : Ui.RED);
            Ui.text(g, font(), Component.translatable(kind(p).translationKey()), Ui.LX0, y + 11, W - Ui.width(font(), jobs) - 6, SOFT);
        }
        if (r.charter() >= 0) Ui.wrap(g, font(), text("charter.waiting", tr("kind." + SettlementKind.values()[r.charter()].key())), Ui.LX0, 178, W, Ui.GREEN, 3);
        RealmSnapshot.Place p = picked(s), here = place(s, r.here());
        if (p == null || here == null) return;
        int y = 42, x0 = Ui.RX0, x1 = Ui.RX1, step = 13;
        Ui.title(g, font(), Component.literal(name(p)), x0, y, W, Ui.INK);
        y += 16;
        row(g, "realm.kind", tr("kind." + kind(p).key()), y, Ui.INK);
        if (p != here) row(g, "realm.distance", tr("realm.blocks", Math.round(Math.sqrt(p.at().distSqr(here.at()))), direction(here, p)), y += step, Ui.INK);
        row(g, "realm.beds", Integer.toString(p.beds()), y += step, p.beds() > 0 ? Ui.INK : Ui.RED);
        row(g, "realm.vacancies", Integer.toString(p.jobs()), y += step, Ui.INK);
        row(g, "stat.free", Integer.toString(p.idle()), y += step, Ui.INK);
        row(g, "stat.food", days(p.food()), y += step, p.food() >= 0 && p.food() < 20 ? Ui.RED : Ui.INK);
        row(g, "stat.mood", p.mood() + " %", y += step, p.mood() >= 50 ? Ui.GREEN : p.mood() >= 25 ? Ui.INK : Ui.RED);
        row(g, "realm.treasury", p.money() < 0 ? tr("realm.no_account") : MoneyPages.euro(p.money()), y += step, Ui.INK);
        if (p == here && kind(p) != SettlementKind.TOWN) Ui.wrap(g, font(), text(r.promoteProblem().isEmpty() ? "promote.about" : r.promoteProblem().substring("realms_civilization.".length())), x0, y + 16, W, SOFT, 3);
        else if (p == here) Ui.wrap(g, font(), text("realm.about"), x0, y + 16, W, SOFT, 4);
    }

    /** Svetová strana ôsmimi smermi. */
    private static String direction(RealmSnapshot.Place from, RealmSnapshot.Place to) {
        double a = Math.toDegrees(Math.atan2(to.at().getX() - from.at().getX(), from.at().getZ() - to.at().getZ()));
        return tr("compass." + Math.floorMod((int) Math.round(a / 45), 8));
    }

    private void row(GuiGraphicsExtractor g, String key, String value, int y, int color) { ui.row(g, "realms_civilization." + key, value, Ui.RX0, Ui.RX1, y, color); }

    private void need(GuiGraphicsExtractor g, String key, long have, long need, int x0, int x1, int y) {
        ui.row(g, "realms_civilization." + key, tr("charter.have", have, need), x0, x1, y, have >= need ? Ui.GREEN : Ui.RED);
    }

    private void foundText(GuiGraphicsExtractor g, CivSnapshot s) {
        Ui.wrap(g, font(), text("charter.how"), Ui.LX0, Ui.TOP + 98, W, SOFT, 5);
        int y = 42;
        Ui.title(g, font(), Component.translatable(kind.translationKey()), Ui.RX0, y, W, Ui.INK);
        y += 16 + Ui.wrap(g, font(), text("kind." + kind.key() + ".about"), Ui.RX0, y + 16, W, Ui.INK, 5) + 6;
        row(g, "charter.territory", kind.territory + " %", y, Ui.INK);
        row(g, "charter.cap", kind.people == Integer.MAX_VALUE ? tr("charter.unlimited") : Integer.toString(kind.people), y += 13, Ui.INK);
        Ui.label(g, font(), text("charter.load"), Ui.RX0, y += 18, W, SOFT);
        need(g, "stat.population", s.numbers().population(), RealmService.SETTLERS_FROM, Ui.RX0, Ui.RX1, y += 12);
        need(g, Material.WOOD.translationKey().substring("realms_civilization.".length()), s.materials().get(Material.WOOD.ordinal()), kind.wood, Ui.RX0, Ui.RX1, y += 13);
        need(g, Material.STONE.translationKey().substring("realms_civilization.".length()), s.materials().get(Material.STONE.ordinal()), kind.stone, Ui.RX0, Ui.RX1, y += 13);
        need(g, "charter.food", s.realm().nether().food(), kind.food, Ui.RX0, Ui.RX1, y + 13);
    }

    private void haulText(GuiGraphicsExtractor g, CivSnapshot s) {
        RealmSnapshot r = s.realm();
        if (others(s).isEmpty()) {
            Ui.wrap(g, font(), text("haul.alone"), Ui.LX0, Ui.TOP, W, SOFT, 5);
            return;
        }
        Ui.label(g, font(), text("haul.to"), Ui.LX0, Ui.TOP, W, SOFT);
        Ui.label(g, font(), text("haul.goods"), Ui.LX0, goodsTop(s) - 12, W, SOFT);
        int y = goodsTop(s) + GOODS / 9 * CELL + 4;
        Ui.label(g, font(), text("haul.road"), Ui.LX0, y, W, SOFT);
        y += 12;
        if (r.hauls().isEmpty()) Ui.text(g, font(), text("haul.none"), Ui.LX0, y, W, SOFT);
        for (RealmSnapshot.HaulLine h : r.hauls()) {
            if (y > 200) break;
            boolean out = h.from().equals(r.here());
            RealmSnapshot.Place o = place(s, out ? h.to() : h.from());
            g.item(h.item().create(), Ui.LX0, y - 2);
            String n = h.count() + "×";
            Ui.text(g, font(), n, Ui.LX0 + 19, y + 2, 30, Ui.INK);
            Ui.text(g, font(), text(out ? "haul.out" : "haul.in", o == null ? "?" : name(o)), Ui.LX0 + 48, y - 2, 128, h.waiting() ? Ui.RED : Ui.INK);
            Ui.bar(g, Ui.LX0 + 48, y + 9, 128, 4, h.percent() / 100.0, h.waiting() ? Ui.RED : Ui.GREEN);
            y += 19;
        }
        RealmSnapshot.Place to = target(s);
        if (good == null || to == null) Ui.wrap(g, font(), text("haul.pick"), Ui.RX0, 42, W, SOFT, 4);
        else {
            g.item(good.create(), Ui.RX0, 37);
            Ui.bold(g, font(), good.create().getHoverName(), Ui.RX0 + 20, 37, 156, Ui.INK);
            long have = 0;
            for (CivSnapshot.StockLine l : s.stock()) if (l.item().equals(good)) have = l.count();
            Ui.text(g, font(), text("haul.have", have), Ui.RX0 + 20, 47, 156, SOFT);
            Ui.label(g, font(), text("haul.send", name(to)), Ui.RX0, 61, W, SOFT);
            Ui.label(g, font(), text("haul.keep", name(to)), Ui.RX0, 92, W, SOFT);
        }
        Ui.label(g, font(), text("haul.standing"), Ui.RX0, 124, W, SOFT);
        List<RealmSnapshot.OrderLine> orders = orders(s);
        if (orders.isEmpty()) Ui.wrap(g, font(), text("haul.standing.none"), Ui.RX0, 138, W, SOFT, 5);
        y = 136;
        for (RealmSnapshot.OrderLine o : orders) {
            RealmSnapshot.Place p = place(s, o.to());
            g.item(o.item().create(), Ui.RX0, y - 1);
            Ui.text(g, font(), text("haul.order", o.keep(), p == null ? "?" : name(p)), Ui.RX0 + 20, y + 3, 136, Ui.INK);
            y += 17;
        }
    }

    private void netherText(GuiGraphicsExtractor g, CivSnapshot s) {
        RealmSnapshot.Nether n = s.realm().nether();
        RealmSnapshot.Place here = place(s, s.realm().here());
        if (here == null) return;
        Ui.title(g, font(), text("nether.title"), Ui.LX0, Ui.TOP, W, Ui.INK);
        int y = Ui.TOP + 18;
        if (n.percent() >= 0) {
            Ui.text(g, font(), text("nether.on_way", n.days()), Ui.LX0, y, W, Ui.INK);
            Ui.bar(g, Ui.LX0, y + 13, W, 7, n.percent() / 100.0, Ui.GREEN);
            y += 28;
            for (CivSnapshot.CitizenLine c : s.citizens()) if (n.members().contains(c.id())) {
                Ui.text(g, font(), c.name(), Ui.LX0, y, W, Ui.INK);
                y += 13;
            }
        } else {
            y += Ui.wrap(g, font(), text("nether.about", here.kind() == SettlementKind.OUTPOST.ordinal() ? 2 : 3), Ui.LX0, y, W, Ui.INK, 6) + 8;
            Ui.label(g, font(), text("nether.needs"), Ui.LX0, y, W, SOFT);
            ui.row(g, "realms_civilization.nether.portal", tr(here.portal() ? "nether.portal.yes" : "nether.portal.no"), Ui.LX0, Ui.LX1, y += 13, here.portal() ? Ui.GREEN : Ui.RED);
            ui.row(g, "realms_civilization.nether.party", Integer.toString(RealmService.PARTY), Ui.LX0, Ui.LX1, y += 13, n.problem().equals("realms_civilization.nether.people") ? Ui.RED : Ui.INK);
            need(g, "charter.food", n.food(), n.foodNeed(), Ui.LX0, Ui.LX1, y += 13);
            need(g, Material.IRON.translationKey().substring("realms_civilization.".length()), s.materials().get(Material.IRON.ordinal()), RealmService.PARTY_IRON, Ui.LX0, Ui.LX1, y += 13);
            if (!n.problem().isEmpty()) Ui.wrap(g, font(), Component.translatable(n.problem()), Ui.LX0, y + 16, W, Ui.RED, 3);
        }
        row(g, "nether.trips", Integer.toString(n.trips()), 42, Ui.INK);
        Ui.label(g, font(), text("nether.last"), Ui.RX0, 60, W, SOFT);
        if (n.found().isEmpty()) Ui.wrap(g, font(), text("nether.nothing"), Ui.RX0, 74, W, SOFT, 3);
        for (int i = 0; i < n.found().size(); i++) {
            RealmSnapshot.LoadLine l = n.found().get(i);
            int x = Ui.RX0 + i % 2 * 89, ly = 74 + i / 2 * 20;
            g.item(l.item().create(), x, ly);
            Ui.text(g, font(), l.count() + "×", x + 20, ly + 5, 66, Ui.INK);
        }
        if (n.trips() > 0) Ui.wrap(g, font(), text(n.hurt() == 0 ? "nether.unhurt" : "nether.hurt", n.hurt()), Ui.RX0, 160, W, n.hurt() == 0 ? Ui.GREEN : Ui.RED, 2);
        Ui.wrap(g, font(), text("nether.risk"), Ui.RX0, 178, W, SOFT, 3);
    }
}

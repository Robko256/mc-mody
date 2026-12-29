package sk.realms.civilization.client;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.DistrictService;
import sk.realms.civilization.build.OwnBuild;
import sk.realms.civilization.client.CivScreen.Tab;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Wall;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.TownSnapshot;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/** Stránky mesta v Prehľade: mapa (štvrť, hradby, vlastná budova, územie), správcovia a stav budov. */
final class TownPages {
    enum Mode {
        DISTRICT, WALL, OWN, BORDER;

        String key() { return "town." + name().toLowerCase(Locale.ROOT); }
    }

    static final int ROWS = 9;
    private static final int SOFT = Ui.INK_SOFT, ROW_H = 15, CARD = 47, HOME = 0x5FA86C, WORK = 0x6A98D0, STREET = 0xFFE8D8A8, WALL = 0xFF4A4A52;

    private final CivScreen ui;
    private Mode mode = Mode.DISTRICT;
    private DistrictService.Purpose purpose = DistrictService.Purpose.MIXED;
    private @Nullable UUID lot;
    /** Úrad, pre ktorý sa práve vyberá správca. */
    private Admin.@Nullable Office picking;

    TownPages(CivScreen ui) { this.ui = ui; }

    static boolean has(Tab t) { return t == Tab.TOWN || t == Tab.STEWARDS || t == Tab.UPKEEP; }

    String shape(CivSnapshot s) {
        TownSnapshot t = s.town();
        return t.draft().map(d -> d.id() + "" + d.lots().size()).orElse("-") + t.wall().map(w -> "w" + w.razing()).orElse("-") + t.expandProblem() + t.stewards() + t.proposals().stream().map(TownSnapshot.ProposalLine::id).toList();
    }

    private static String tr(String key, Object... args) { return CivScreen.tr("realms_civilization." + key, args); }
    private static Component text(String key, Object... args) { return Component.translatable("realms_civilization." + key, args); }
    private Font font() { return ui.font(); }

    /** Pre scenár snímok. */
    void show(Mode mode, Admin.@Nullable Office pick) {
        this.mode = mode;
        picking = pick;
        ui.refresh();
    }

    int listSize(CivSnapshot s, Tab t) { return t == Tab.UPKEEP ? s.town().states().size() : t == Tab.STEWARDS && picking != null ? candidates(s).size() : 0; }

    /** Voľní ľudia prví, potom podľa mena. */
    private static List<CivSnapshot.CitizenLine> candidates(CivSnapshot s) {
        return s.citizens().stream().filter(c -> c.age() >= Citizen.ADULT).sorted(java.util.Comparator.comparingInt((CivSnapshot.CitizenLine c) -> c.job() == Job.NONE.ordinal() ? 0 : 1).thenComparing(CivSnapshot.CitizenLine::name)).toList();
    }

    private static TownSnapshot.@Nullable StewardLine steward(CivSnapshot s, Admin.Office o) {
        for (TownSnapshot.StewardLine l : s.town().stewards()) if (l.office() == o.ordinal()) return l;
        return null;
    }

    // ------------------------------------------------------------------ ovládanie

    void init(CivSnapshot s, Tab tab) {
        List<Tab> pages = List.of(Tab.TOWN, Tab.STEWARDS, Tab.UPKEEP, Tab.LAW);
        int[] at = {0, 38, 84, 118, 161};
        for (int i = 0; i < 4; i++) {
            Tab t = pages.get(i);
            ui.add(Ui.RX0 + at[i], Ui.RTOP - 2, at[i + 1] - at[i] - 1, 14, text("tab." + t.name().toLowerCase(Locale.ROOT) + ".short"), UiButton.Kind.SECONDARY, () -> {
                picking = null;
                ui.page(t);
            }).selected(t == tab);
        }
        ui.add(Ui.RX0 + 161, Ui.RTOP - 2, 15, 14, Component.literal("<"), UiButton.Kind.SECONDARY, () -> ui.page(null));
        switch (tab) {
            case TOWN -> map(s);
            case STEWARDS -> stewards(s);
            default -> { }
        }
    }

    private void map(CivSnapshot s) {
        for (Mode m : Mode.values()) ui.add(Ui.RX0 + m.ordinal() % 2 * 89, 42 + m.ordinal() / 2 * 17, 87, 15, text(m.key()), UiButton.Kind.SECONDARY, () -> {
            mode = m;
            lot = null;
            ui.confirm(false);
            ui.refresh();
        }).selected(m == mode);
        if (!s.owner()) return;
        TownSnapshot t = s.town();
        switch (mode) {
            case DISTRICT -> {
                if (t.draft().isEmpty()) {
                    for (DistrictService.Purpose p : DistrictService.Purpose.values()) ui.add(Ui.RX0 + p.ordinal() * 59, 92, 57, 15, Component.translatable(p.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        purpose = p;
                        ui.refresh();
                    }).selected(p == purpose);
                    return;
                }
                UUID id = t.draft().get().id();
                ui.add(Ui.RX0, Ui.ACTION_Y, 87, Ui.ACTION_H, text("district.build"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.DISTRICT_OK, id, 0, ""));
                if (lot(s) != null) ui.add(Ui.RX0 + 89, Ui.ACTION_Y, 87, Ui.ACTION_H, text("district.leave_out"), UiButton.Kind.DANGER, () -> {
                    ui.send(CivAction.Kind.DISTRICT_DROP, lot, 0, "");
                    lot = null;
                    ui.refresh();
                });
                else ui.add(Ui.RX0 + 89, Ui.ACTION_Y, 87, Ui.ACTION_H, text("district.discard"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.DISTRICT_NO, id, 0, ""));
            }
            case WALL -> t.wall().filter(w -> !w.razing()).ifPresent(w -> ui.add(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text(ui.confirm() ? "land.remove_sure" : "wall.raze"), UiButton.Kind.DANGER, () -> {
                if (ui.confirm()) ui.send(CivAction.Kind.WALL_DEL, null, 0, "");
                ui.confirm(!ui.confirm());
                ui.refresh();
            }));
            case BORDER -> ui.add(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, text("expand.button"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.EXPAND, null, 0, "")).active = t.expandProblem().isEmpty();
            default -> { }
        }
    }

    private void stewards(CivSnapshot s) {
        if (!s.owner()) return;
        if (picking != null) {
            ui.add(Ui.LX0, Ui.ACTION_Y, 86, Ui.ACTION_H, text("steward.none"), UiButton.Kind.SECONDARY, () -> appoint(null));
            ui.add(Ui.LX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, text("steward.keep"), UiButton.Kind.SECONDARY, () -> {
                picking = null;
                ui.refresh();
            });
        } else for (Admin.Office o : Admin.Office.values()) {
            int y = Ui.TOP + o.ordinal() * CARD;
            TownSnapshot.StewardLine l = steward(s, o);
            ui.add(Ui.LX1 - 56, y - 2, 56, 14, text(l == null ? "steward.pick" : "steward.change"), l == null ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> {
                picking = o;
                ui.refresh();
            });
            if (l == null) continue;
            for (Admin.Freedom f : Admin.Freedom.values()) ui.add(Ui.LX0 + f.ordinal() * 59, y + 26, 57, 14, Component.translatable(f.translationKey()), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.FREEDOM, null, o.ordinal(), f.name())).selected(l.freedom() == f.ordinal());
            if (l.freedom() != Admin.Freedom.BUDGET.ordinal()) continue;
            int step = l.limit() >= 1000 ? 500 : l.limit() >= 200 ? 100 : 50;
            ui.add(Ui.LX1 - 36, y + 12, 17, 13, Component.literal("−"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.STEWARD_LIMIT, null, o.ordinal(), Integer.toString(Math.max(0, l.limit() - step))));
            ui.add(Ui.LX1 - 17, y + 12, 17, 13, Component.literal("+"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.STEWARD_LIMIT, null, o.ordinal(), Integer.toString(l.limit() + step)));
        }
        int y = 54;
        for (TownSnapshot.ProposalLine p : s.town().proposals()) {
            ui.add(Ui.RX1 - 60, y, 29, 13, text("steward.yes"), UiButton.Kind.PRIMARY, () -> ui.send(CivAction.Kind.PROPOSAL_OK, p.id(), 0, ""));
            ui.add(Ui.RX1 - 29, y, 29, 13, text("steward.no"), UiButton.Kind.SECONDARY, () -> ui.send(CivAction.Kind.PROPOSAL_NO, p.id(), 0, ""));
            y += 15;
        }
    }

    private void appoint(@Nullable UUID who) {
        if (picking != null) ui.send(CivAction.Kind.STEWARD, who, picking.ordinal(), "");
        picking = null;
        ui.page(Tab.STEWARDS);
    }

    private TownSnapshot.@Nullable LotLine lot(CivSnapshot s) {
        if (s.town().draft().isPresent()) for (TownSnapshot.LotLine l : s.town().draft().get().lots()) if (l.id().equals(lot)) return l;
        return null;
    }

    private static @Nullable BoundingBox box(TownSnapshot.LotLine l) {
        Blueprint b = Blueprint.get(l.plan());
        return b == null ? null : b.box(l.at(), Direction.values()[Math.floorMod(l.facing(), 6)]);
    }

    boolean click(CivSnapshot s, Tab tab, double ax, double ay, int x, int y) {
        if (tab == Tab.STEWARDS && picking != null && x >= Ui.LX0 && x < Ui.LX1 && y >= 0 && y < ROWS * ROW_H) {
            int i = ui.scrolled() + y / ROW_H;
            List<CivSnapshot.CitizenLine> all = candidates(s);
            if (i >= all.size()) return false;
            appoint(all.get(i).id());
            return true;
        }
        if (tab != Tab.TOWN || !ui.map.inside(ax, ay) || !s.owner()) return false;
        int bx = ui.map.blockX(ax), bz = ui.map.blockZ(ay);
        if (mode == Mode.DISTRICT && s.town().draft().isPresent()) {
            lot = null;
            for (TownSnapshot.LotLine l : s.town().draft().get().lots()) {
                BoundingBox b = box(l);
                if (b != null && bx >= b.minX() && bx <= b.maxX() && bz >= b.minZ() && bz <= b.maxZ()) lot = l.id();
            }
            ui.refresh();
            return true;
        }
        if (mode == Mode.BORDER || mode == Mode.WALL && s.town().wall().isPresent()) return true;
        ui.drag = new int[]{bx, bz, bx, bz};
        return true;
    }

    void drop(CivSnapshot s, int[] d) {
        if (!problem(d).isEmpty()) return;
        CivAction.Kind kind = mode == Mode.DISTRICT ? CivAction.Kind.DISTRICT : mode == Mode.WALL ? CivAction.Kind.WALL_ADD : CivAction.Kind.OWN_ADD;
        ui.send(kind, null, 0, purpose.ordinal() + " " + d[0] + " " + d[1] + " " + d[2] + " " + d[3]);
    }

    /** Dôvod, prečo sa ťahaný obdĺžnik nedá použiť (posledné slovo má server). */
    private String problem(int[] d) {
        int w = Math.abs(d[2] - d[0]) + 1, h = Math.abs(d[3] - d[1]) + 1;
        return switch (mode) {
            case DISTRICT -> Math.min(w, h) < DistrictService.MIN ? "district.small" : Math.max(w, h) > DistrictService.MAX ? "district.big" : "";
            case WALL -> Math.min(w, h) < Wall.MIN ? "wall.small" : "";
            default -> Math.min(w, h) < OwnBuild.MIN ? "own.small" : Math.max(w, h) > OwnBuild.MAX ? "own.big" : "";
        };
    }

    // ------------------------------------------------------------------ kreslenie

    private void wall(GuiGraphicsExtractor g, int x0, int z0, int x1, int z1, int color) {
        int ax = ui.map.px(x0), ay = ui.map.py(z0), bx = ui.map.px(x1 + 1), by = ui.map.py(z1 + 1);
        g.fill(ax, ay, bx, ay + 2, color);
        g.fill(ax, by - 2, bx, by, color);
        g.fill(ax, ay, ax + 2, by, color);
        g.fill(bx - 2, ay, bx, by, color);
        for (int cx : new int[]{ax, bx}) for (int cy : new int[]{ay, by}) g.fill(cx - 2, cy - 2, cx + 2, cy + 2, color);
    }

    void background(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        TownSnapshot t = s.town();
        if (tab == Tab.UPKEEP || tab == Tab.STEWARDS && picking != null) {
            for (int i = 0; i < ROWS && ui.scrolled() + i < listSize(s, tab); i += 2) g.fill(Ui.LX0 - 2, Ui.TOP - 2 + i * ROW_H, Ui.LX1 + 2, Ui.TOP - 2 + (i + 1) * ROW_H, Ui.ZEBRA);
            return;
        }
        if (tab != Tab.TOWN) return;
        ui.land(g, s);
        ui.streets(g, s);
        t.wall().ifPresent(w -> {
            wall(g, w.x0(), w.z0(), w.x1(), w.z1(), w.percent() < 100 ? 0xC04A4A52 : WALL);
            for (int i = 0; i + 1 < w.gates().size(); i += 2) {
                int x = ui.map.px(w.gates().get(i)), y = ui.map.py(w.gates().get(i + 1));
                g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF2A1D10);
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xFFE0A030);
            }
        });
        if (mode == Mode.DISTRICT) t.draft().ifPresent(d -> {
            ui.frame(g, d.x0(), d.z0(), d.x1(), d.z1(), 0x30FFFFFF, 0xFFFFFFFF);
            for (int i = 0; i + 3 < d.streets().size(); i += 4) {
                int x0 = d.streets().get(i), z0 = d.streets().get(i + 1), x1 = d.streets().get(i + 2), z1 = d.streets().get(i + 3);
                g.fill(ui.map.px(x0 - 1), ui.map.py(z0 - 1), Math.max(ui.map.px(x1 + 2), ui.map.px(x0 - 1) + 2), Math.max(ui.map.py(z1 + 2), ui.map.py(z0 - 1) + 2), STREET);
            }
            for (TownSnapshot.LotLine l : d.lots()) {
                BoundingBox b = box(l);
                Blueprint p = Blueprint.get(l.plan());
                if (b != null) ui.frame(g, b.minX(), b.minZ(), b.maxX(), b.maxZ(), (p.kind().home() ? HOME : WORK) | 0xD0000000, l.id().equals(lot) ? 0xFFFFE070 : 0xFFF4E7C7);
            }
        });
        int[] d = ui.drag;
        if (d != null) {
            int x0 = Math.min(d[0], d[2]), z0 = Math.min(d[1], d[3]), x1 = Math.max(d[0], d[2]), z1 = Math.max(d[1], d[3]);
            boolean ok = problem(d).isEmpty();
            if (mode == Mode.WALL && ok) wall(g, x0, z0, x1, z1, 0xFFFFFFFF);
            else ui.frame(g, x0, z0, x1, z1, ok ? 0x70D9A92B : 0xB09B2C1F, 0xFFFFFFFF);
        }
    }

    void draw(GuiGraphicsExtractor g, CivSnapshot s, Tab tab) {
        switch (tab) {
            case TOWN -> mapText(g, s);
            case STEWARDS -> stewardText(g, s);
            default -> upkeep(g, s);
        }
    }

    private void mapText(GuiGraphicsExtractor g, CivSnapshot s) {
        TownSnapshot t = s.town();
        int[] d = ui.drag;
        if (d != null) {
            String bad = problem(d);
            Ui.bold(g, font(), text("catalog.size", Math.abs(d[2] - d[0]) + 1, Math.abs(d[3] - d[1]) + 1), Ui.RX0, 116, 176, Ui.INK);
            Ui.wrap(g, font(), text(bad.isEmpty() ? "town.drop" : bad), Ui.RX0, 130, 176, bad.isEmpty() ? Ui.GREEN : Ui.RED, 3);
            return;
        }
        switch (mode) {
            case DISTRICT -> {
                if (t.draft().isEmpty()) {
                    Ui.label(g, font(), text("district.purpose"), Ui.RX0, 80, 176, SOFT);
                    Ui.wrap(g, font(), text("district.help"), Ui.RX0, 114, 176, Ui.INK, 7);
                } else draft(g, s, t.draft().get());
            }
            case WALL -> {
                if (t.wall().isEmpty()) {
                    Ui.wrap(g, font(), text("wall.help"), Ui.RX0, 84, 176, Ui.INK, 9);
                    return;
                }
                TownSnapshot.WallLine w = t.wall().get();
                boolean done = w.percent() >= 100 && !w.razing();
                Ui.bold(g, font(), text(w.razing() ? "wall.razing" : done ? "wall.done" : "wall.building_now"), Ui.RX0, 84, 176, done ? Ui.GREEN : Ui.INK);
                Ui.bar(g, Ui.RX0, 98, 176, 7, w.percent() / 100.0, Ui.GREEN);
                ui.row(g, "realms_civilization.land.size", tr("catalog.size", w.x1() - w.x0() + 1, w.z1() - w.z0() + 1), Ui.RX0, Ui.RX1, 112, Ui.INK);
                ui.row(g, "realms_civilization.wall.gates", Integer.toString(w.gates().size() / 2), Ui.RX0, Ui.RX1, 125, Ui.INK);
                ui.row(g, "realms_civilization.wall.progress", w.percent() + " %", Ui.RX0, Ui.RX1, 138, Ui.INK);
                Ui.wrap(g, font(), text(w.waiting() ? "wall.waiting" : "wall.about"), Ui.RX0, 156, 176, w.waiting() ? Ui.RED : SOFT, 4);
            }
            case OWN -> {
                Ui.wrap(g, font(), text("own.help"), Ui.RX0, 84, 176, Ui.INK, 10);
                ui.row(g, "realms_civilization.own.count", Long.toString(t.states().stream().filter(TownSnapshot.StateLine::own).count()), Ui.RX0, Ui.RX1, 200, Ui.INK);
            }
            case BORDER -> {
                ui.row(g, "realms_civilization.expand.now", tr("catalog.size", 2 * s.radius() + 1, 2 * s.radius() + 1), Ui.RX0, Ui.RX1, 84, Ui.INK);
                if (t.nextRadius() <= s.radius()) {
                    Ui.wrap(g, font(), text("expand.max"), Ui.RX0, 102, 176, Ui.GREEN, 3);
                    return;
                }
                ui.row(g, "realms_civilization.expand.next", tr("catalog.size", 2 * t.nextRadius() + 1, 2 * t.nextRadius() + 1), Ui.RX0, Ui.RX1, 97, Ui.INK);
                Ui.label(g, font(), text("expand.needs"), Ui.RX0, 116, 176, SOFT);
                need(g, 128, "realms_civilization.stat.population", s.numbers().population(), t.expansion().get(0));
                need(g, 141, Material.STONE.translationKey(), s.materials().get(Material.STONE.ordinal()), t.expansion().get(1));
                need(g, 154, Material.WOOD.translationKey(), s.materials().get(Material.WOOD.ordinal()), t.expansion().get(2));
                if (!t.expandProblem().isEmpty()) Ui.wrap(g, font(), Component.translatable(t.expandProblem()), Ui.RX0, 172, 176, Ui.RED, 2);
            }
        }
    }

    private void need(GuiGraphicsExtractor g, int y, String label, int have, int need) { ui.row(g, label, net.minecraft.client.resources.language.I18n.get("realms_economy.ui.page", CivScreen.compact(have), need), Ui.RX0, Ui.RX1, y, have >= need ? Ui.GREEN : Ui.RED); }

    private void draft(GuiGraphicsExtractor g, CivSnapshot s, TownSnapshot.DraftLine d) {
        TownSnapshot.LotLine l = lot(s);
        long homes = d.lots().stream().filter(x -> Blueprint.get(x.plan()) != null && Blueprint.get(x.plan()).kind().home()).count();
        int beds = d.lots().stream().mapToInt(x -> Blueprint.get(x.plan()) == null || !Blueprint.get(x.plan()).kind().home() ? 0 : Blueprint.get(x.plan()).beds()).sum();
        ui.row(g, "realms_civilization.district.homes", tr("district.homes_value", homes, beds), Ui.RX0, Ui.RX1, 80, HOME | 0xFF000000);
        ui.row(g, "realms_civilization.district.works", Long.toString(d.lots().size() - homes), Ui.RX0, Ui.RX1, 92, WORK | 0xFF000000);
        ui.row(g, "realms_civilization.district.streets", Integer.toString(d.streets().size() / 4), Ui.RX0, Ui.RX1, 104, Ui.INK);
        Map<Material, Integer> sum = new EnumMap<>(Material.class);
        for (TownSnapshot.LotLine x : d.lots()) if (Blueprint.get(x.plan()) != null) Blueprint.get(x.plan()).materials().forEach((m, n) -> sum.merge(m, n, Integer::sum));
        Ui.label(g, font(), text("district.materials"), Ui.RX0, 119, 176, SOFT);
        int i = 0;
        for (var e : sum.entrySet()) {
            int x = Ui.RX0 + i % 2 * 90, have = s.materials().get(e.getKey().ordinal()), need = Material.pieces(e.getValue());
            g.item(new ItemStack(e.getKey().item()), x, 128 + i / 2 * 15);
            Ui.text(g, font(), net.minecraft.client.resources.language.I18n.get("realms_economy.ui.page", CivScreen.compact(have), CivScreen.compact(need)), x + 19, 132 + i / 2 * 15, 68, have >= need ? Ui.GREEN : Ui.INK);
            i++;
        }
        Ui.text(g, font(), l == null ? tr("district.click") : tr("building." + Blueprint.get(l.plan()).kind().key()), Ui.RX0, 189, 176, l == null ? SOFT : Ui.INK);
    }

    /** Text úkonu správcu. */
    private static String act(int act, String what, int amount) {
        Admin.Act a = Admin.Act.values()[Math.floorMod(act, Admin.Act.values().length)];
        Object name = switch (a) {
            case MIGRATION -> tr("mode." + MigrationMode.values()[Math.floorMod(amount, MigrationMode.values().length)].name().toLowerCase(Locale.ROOT));
            case BUY, SELL -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(what))).getHoverName().getString();
            case BUILD -> Blueprint.get(what) == null ? what : tr("building." + Blueprint.get(what).kind().key());
            case EXPAND -> 2 * amount + 1;
            default -> what;
        };
        return CivScreen.tr(a.translationKey(), name, amount);
    }

    private void stewardText(GuiGraphicsExtractor g, CivSnapshot s) {
        if (picking != null) {
            List<CivSnapshot.CitizenLine> all = candidates(s);
            for (int i = 0; i < ROWS && ui.scrolled() + i < all.size(); i++) {
                CivSnapshot.CitizenLine c = all.get(ui.scrolled() + i);
                String job = CivScreen.tr(Job.values()[c.job()].translationKey(c.female()));
                Ui.textRight(g, font(), Ui.fit(font(), job, 80), Ui.LX1, Ui.TOP + 1 + i * ROW_H, SOFT);
                Ui.text(g, font(), c.name(), Ui.LX0, Ui.TOP + 1 + i * ROW_H, Ui.PAGE_W - Math.min(80, Ui.width(font(), job)) - 6, Ui.INK);
            }
        } else for (Admin.Office o : Admin.Office.values()) {
            int y = Ui.TOP + o.ordinal() * CARD;
            TownSnapshot.StewardLine l = steward(s, o);
            Ui.bold(g, font(), Component.translatable(o.translationKey()), Ui.LX0, y, 116, Ui.INK);
            if (l == null) Ui.wrap(g, font(), Component.translatable(o.translationKey() + ".about"), Ui.LX0, y + 14, Ui.PAGE_W, SOFT, 2);
            else {
                boolean budget = l.freedom() == Admin.Freedom.BUDGET.ordinal();
                Ui.text(g, font(), l.name() + (budget ? " · " + tr("steward.limit", MoneyPages.euro(l.limit())) : ""), Ui.LX0, y + 14, budget ? 136 : Ui.PAGE_W, Ui.GREEN);
            }
        }
        int y = 42;
        Ui.label(g, font(), picking != null ? text("steward.choosing", Component.translatable(picking.translationKey())) : text("steward.proposals"), Ui.RX0, y, 176, SOFT);
        y = 56;
        if (picking != null) {
            int n = candidates(s).size();
            Ui.text(g, font(), tr("scroll", Math.min(n, ui.scrolled() + 1), Math.min(n, ui.scrolled() + ROWS), n), Ui.RX0, y, 176, Ui.INK);
            return;
        }
        if (s.town().proposals().isEmpty()) {
            Ui.text(g, font(), tr(s.town().stewards().isEmpty() ? "steward.empty" : "steward.nothing"), Ui.RX0, y, 176, Ui.INK);
            y += 15;
        }
        for (TownSnapshot.ProposalLine p : s.town().proposals()) {
            Ui.text(g, font(), act(p.act(), p.what(), p.amount()) + (p.cost() > 0 ? " · " + MoneyPages.euro(p.cost()) : ""), Ui.RX0, y, s.owner() ? 112 : 176, Ui.INK);
            y += 15;
        }
        y += 4;
        Ui.rule(g, Ui.RX0, Ui.RX1, y);
        Ui.label(g, font(), text("steward.log"), Ui.RX0, y += 5, 176, SOFT);
        y += 12;
        for (TownSnapshot.LogLine e : s.town().log()) {
            if (y > 208) break;
            Ui.text(g, font(), tr("steward.entry", e.day(), act(e.act(), e.what(), e.amount())), Ui.RX0, y, 176, e.asked() ? SOFT : Ui.INK);
            y += 11;
        }
        if (s.town().log().isEmpty()) Ui.wrap(g, font(), text("steward.log_empty"), Ui.RX0, y, 176, SOFT, 3);
    }

    private void upkeep(GuiGraphicsExtractor g, CivSnapshot s) {
        TownSnapshot t = s.town();
        if (t.states().isEmpty()) Ui.wrap(g, font(), text("sites.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
        for (int i = 0; i < ROWS && ui.scrolled() + i < t.states().size(); i++) {
            TownSnapshot.StateLine l = t.states().get(ui.scrolled() + i);
            Blueprint b = CivScreen.plan(s, l.site());
            int y = Ui.TOP + 1 + i * ROW_H;
            int color = l.percent() >= 70 ? Ui.GREEN : l.percent() >= 40 ? Ui.BRASS_DARK : Ui.RED;
            if (l.own()) Ui.textRight(g, font(), tr("own.short"), Ui.LX1, y, SOFT);
            else {
                Ui.textRight(g, font(), l.percent() + " %", Ui.LX1, y, color);
                Ui.bar(g, Ui.LX1 - 78, y + 1, 46, 6, l.percent() / 100.0, color);
            }
            Ui.text(g, font(), (b == null ? "?" : tr("building." + b.kind().key())) + (l.broken() > 0 ? " · " + tr("upkeep.holes", l.broken()) : ""), Ui.LX0, y, l.own() ? 110 : Ui.PAGE_W - 82, Ui.INK);
        }
        Ui.title(g, font(), text("upkeep.safety"), Ui.RX0, 42, 120, Ui.INK);
        int color = t.safety() >= 75 ? Ui.GREEN : t.safety() >= 45 ? Ui.BRASS_DARK : Ui.RED;
        Ui.boldRight(g, font(), t.safety() + " %", Ui.RX1, 44, color);
        Ui.bar(g, Ui.RX0, 58, 176, 7, t.safety() / 100.0, color);
        ui.row(g, "realms_civilization.upkeep.guards", tr("site.lives", t.guards(), t.guardsNeeded()), Ui.RX0, Ui.RX1, 71, t.guards() >= t.guardsNeeded() ? Ui.INK : Ui.RED);
        ui.row(g, "realms_civilization.upkeep.walls", t.wall().isEmpty() ? tr("upkeep.no_walls") : t.wall().get().percent() + " %", Ui.RX0, Ui.RX1, 84, Ui.INK);
        ui.row(g, "realms_civilization.upkeep.repelled", Integer.toString(t.repelled()), Ui.RX0, Ui.RX1, 97, Ui.INK);
        Ui.rule(g, Ui.RX0, Ui.RX1, 112);
        Ui.title(g, font(), text("upkeep.title"), Ui.RX0, 118, 176, Ui.INK);
        long keepers = s.citizens().stream().filter(c -> c.job() == Job.KEEPER.ordinal()).count();
        ui.row(g, "realms_civilization.upkeep.keepers", Long.toString(keepers), Ui.RX0, Ui.RX1, 134, Ui.INK);
        ui.row(g, "realms_civilization.upkeep.worst", t.states().stream().filter(l -> !l.own()).map(l -> l.percent() + " %").findFirst().orElse("–"), Ui.RX0, Ui.RX1, 147, Ui.INK);
        Ui.wrap(g, font(), text("upkeep.about"), Ui.RX0, 164, 176, SOFT, 4);
    }
}

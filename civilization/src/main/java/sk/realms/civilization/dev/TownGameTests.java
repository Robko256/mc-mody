package sk.realms.civilization.dev;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.Blueprint.Kind;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.DistrictService;
import sk.realms.civilization.build.OwnBuild;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.build.WallService;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Admin.Freedom;
import sk.realms.civilization.core.Admin.Office;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Wall;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.StewardService;
import sk.realms.civilization.world.TownService;
import sk.realms.civilization.world.WorkService;

/** GameTesty míľnika C7: štvrť na rôznom teréne, hradby, údržba, stráže, správcovia, vlastná budova a územie. */
final class TownGameTests {
    private static final int FAST = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static int next;

    private TownGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_town_district", () -> WorkGameTests.loud(TownGameTests::district));
        tests.register("civ_town_walls", () -> WorkGameTests.loud(TownGameTests::walls));
        tests.register("civ_town_upkeep", () -> WorkGameTests.loud(TownGameTests::upkeep));
        tests.register("civ_town_stewards", () -> WorkGameTests.loud(TownGameTests::stewards));
        tests.register("civ_town_guards", () -> WorkGameTests.loud(TownGameTests::guards));
        tests.register("civ_town_own", () -> WorkGameTests.loud(TownGameTests::own));
        tests.register("civ_town_menu", () -> WorkGameTests.loud(TownGameTests::menu));
        tests.register("civ_town_save", () -> WorkGameTests.loud(TownGameTests::save));
    }

    private static CivilizationState state(GameTestHelper h) { return CivilizationService.state(h.getLevel().getServer()); }

    /** Vlastný kus sveta ďaleko od ostatných testov: výška povrchu podľa vzorca, stred je na (0, 0). */
    private static BlockPos land(GameTestHelper h, int r, IntBinaryOperator height) {
        ServerLevel level = h.getLevel();
        BlockPos c = new BlockPos(6_000_000 + 1000 * next++, 70, 2_000_000);
        for (int x = -r - 16; x <= r + 16; x += 8) for (int z = -r - 16; z <= r + 16; z += 8) level.getChunk(c.offset(x, 0, z));
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int y = height.applyAsInt(x, z);
            for (int k = 1; k <= 6; k++) level.setBlock(c.offset(x, y - k, z), (k == 1 ? Blocks.GRASS_BLOCK : k < 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), FAST);
        }
        return c;
    }

    private static Settlement town(GameTestHelper h, BlockPos center, int radius, UUID owner, int people) {
        Settlement s = WorkGameTests.town(h, center, radius, owner, people, people);
        s.setTownHall(true);
        for (Material m : Material.values()) WorkGameTests.store(s, m.item(), 60_000);
        return s;
    }

    // ------------------------------------------------------------------ štvrť

    private static void district(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[] names = {"rovina", "kopce", "svah", "jazero", "zráz"};
        IntBinaryOperator[] lands = {(x, z) -> 0, (x, z) -> (int) Math.round(2.5 * Math.sin(x / 11.0) + 2 * Math.cos(z / 13.0)), (x, z) -> Math.floorDiv(x, 4), (x, z) -> 0, (x, z) -> x > 6 ? 10 : 0};
        int[] least = {8, 4, 2, 4, 4};
        for (int t = 0; t < lands.length; t++) {
            BlockPos c = land(h, 48, lands[t]);
            if (t == 3) for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) level.setBlock(c.offset(x, -1, z), Blocks.WATER.defaultBlockState(), FAST);
            Settlement s = town(h, c, 47, UUID.randomUUID(), 4);
            long start = System.nanoTime();
            String problem = DistrictService.propose(level, s, DistrictService.Purpose.MIXED, c.getX() - 40, c.getZ() - 40, c.getX() + 40, c.getZ() + 40);
            long ms = (System.nanoTime() - start) / 1_000_000;
            h.assertTrue(problem.isEmpty() && s.draft != null, names[t] + ": " + problem);
            DistrictService.Draft d = s.draft;
            RealmsCivilization.LOGGER.info("[c7] štvrť {}: {} budov, {} ulíc, {} ms", names[t], d.lots().size(), d.streets().size(), ms);
            h.assertTrue(d.lots().size() >= least[t], names[t] + ": len " + d.lots().size() + " budov");
            h.assertTrue(ms < 3000, names[t] + ": návrh trval " + ms + " ms");
            for (DistrictService.Lot a : d.lots()) {
                BoundingBox b = a.box();
                h.assertTrue(b.minX() >= d.x0() && b.maxX() <= d.x1() && b.minZ() >= d.z0() && b.maxZ() <= d.z1(), names[t] + ": budova mimo štvrte");
                for (DistrictService.Lot o : d.lots()) h.assertTrue(o == a || !o.box().intersects(b.minX(), b.minZ(), b.maxX(), b.maxZ()), names[t] + ": budovy sa prekrývajú");
                for (DistrictService.Street st : d.streets()) h.assertTrue(!b.intersects(st.x0() - 1, st.z0() - 1, st.x1() + 1, st.z1() + 1), names[t] + ": budova stojí na ulici");
            }
            int want = d.lots().size(), before = state(h).sitesOf(s.id()).size();
            if (t == 0) {
                DistrictService.drop(s, d.lots().getFirst().id());
                want--;
            }
            h.assertTrue(before == 0, "Návrh už niečo postavil");
            h.assertTrue(DistrictService.approve(level, s) == want && state(h).sitesOf(s.id()).size() == want, names[t] + ": nezadali sa všetky stavby");
            if (t == 0) {
                h.assertTrue(!s.roads().isEmpty(), "Rovina nemá ulicu");
                Site x = state(h).sitesOf(s.id()).getFirst();
                BuildService.devRush(level, s, x);
                h.assertTrue(x.done(), "Budova zo štvrte sa nedostavala: " + BuildService.devLeft(level, x));
            }
            state(h).sites().removeIf(x -> x.settlement().equals(s.id()));
            CivilizationService.removeSettlement(level, s);
        }
        // Každý štýl vie dať na rovine štvrť bývania aj práce.
        BlockPos c = land(h, 48, (x, z) -> 0);
        for (Focus f : Focus.values()) for (DistrictService.Purpose p : List.of(DistrictService.Purpose.HOMES, DistrictService.Purpose.WORK)) {
            Settlement s = town(h, c, 47, UUID.randomUUID(), 2);
            s.setFocus(f);
            String problem = DistrictService.propose(level, s, p, c.getX() - 44, c.getZ() - 44, c.getX() + 44, c.getZ() + 44);
            h.assertTrue(problem.isEmpty() && s.draft.lots().size() >= 3, f + " " + p + ": " + problem + (s.draft == null ? "" : " " + s.draft.lots().size()));
            boolean homes = s.draft.lots().stream().allMatch(l -> l.plan().kind().home());
            h.assertTrue(homes == (p == DistrictService.Purpose.HOMES), f + " " + p + ": zlý druh budov");
            CivilizationService.removeSettlement(level, s);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ hradby

    private static boolean free(ServerLevel level, BlockPos p) { return level.getBlockState(p).is(Blocks.LADDER) || level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    private static boolean stands(ServerLevel level, BlockPos p) {
        return free(level, p) && free(level, p.above()) && (!free(level, p.below()) || level.getBlockState(p).is(Blocks.LADDER) || level.getBlockState(p.below()).is(Blocks.LADDER));
    }

    /** Kam sa dá dôjsť pešo a po rebríku. */
    private static Set<BlockPos> walk(ServerLevel level, BlockPos from, int limit) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(from));
        while (!todo.isEmpty() && seen.size() < limit) {
            BlockPos p = todo.poll();
            List<BlockPos> next = new ArrayList<>();
            for (Direction d : Direction.Plane.HORIZONTAL) for (int y = 1; y >= -3; y--) {
                BlockPos q = p.relative(d).above(y);
                if (y == 1 && !free(level, p.above(2)) || y < 0 && !free(level, q.above(1 - y))) continue;
                if (!stands(level, q)) continue;
                next.add(q);
                break;
            }
            if (level.getBlockState(p).is(Blocks.LADDER) || level.getBlockState(p.above()).is(Blocks.LADDER)) next.add(p.above());
            if (level.getBlockState(p.below()).is(Blocks.LADDER)) next.add(p.below());
            for (BlockPos q : next) if (seen.add(q)) todo.add(q);
        }
        return seen;
    }

    private static void walls(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int t = 0; t < 2; t++) {
            boolean hills = t == 1;
            BlockPos c = land(h, 48, hills ? (x, z) -> (int) Math.round(2.5 * Math.sin(x / 9.0) + 2 * Math.cos(z / 10.0)) : (x, z) -> 0);
            Settlement s = town(h, c, 47, UUID.randomUUID(), 4);
            h.assertTrue(RoadService.draw(level, s, c.getX() + 6, c.getZ(), c.getX() + 44, c.getZ() + 5).isEmpty(), "Cesta sa nedala nakresliť");
            RoadService.devRush(level, s);
            int x0 = c.getX() - 30, z0 = c.getZ() - 34, x1 = c.getX() + 30, z1 = c.getZ() + 34;
            h.assertTrue(!WallService.order(level, s, x0, z0, x0 + 10, z1).isEmpty() && !WallService.order(level, s, x0 - 40, z0, x1, z1).isEmpty(), "Zlé hradby prešli");
            List<BlockState> before = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(x0 - 3, c.getY() - 2, z0 - 3, x1 + 3, c.getY() + 16, z1 + 3)) before.add(level.getBlockState(p));
            long stone = s.stock().units(Material.STONE);
            String problem = WallService.order(level, s, x1, z1, x0, z0);
            h.assertTrue(problem.isEmpty(), problem);
            Wall w = s.admin().wall;
            h.assertTrue(w.gates.size() == 4, "Brán má byť 4, je " + w.gates.size());
            WallService.devRush(level, s);
            h.assertTrue(WallService.standing(s) && s.stock().units(Material.STONE) < stone, "Hradby nestoja: " + w.done + "/" + w.parts.size());
            for (int g : w.gates) {
                int[] p = w.at(g);
                for (int k = -1; k <= 1; k++) for (int y = 1; y <= 2; y++) {
                    BlockPos at = new BlockPos(p[0] + (p[2] == 0 ? k : 0), w.ground.get(g + k) + y, p[1] + (p[2] == 0 ? 0 : k));
                    h.assertTrue(free(level, at), "Brána je zastavaná blokom " + level.getBlockState(at));
                }
            }
            // Dnu sa dá prísť len bránou a na ochodzu sa dá vyjsť vežou.
            BlockPos start = c.above((hills ? (int) Math.round(2.0) : 0));
            Set<BlockPos> inside = walk(level, start, 400_000);
            Set<Long> top = new HashSet<>();
            for (BlockPos p : inside) top.add(BlockPos.asLong(p.getX(), 0, p.getZ()) * 31 + p.getY());
            int reach = 0, all = w.length();
            for (int i = 0; i < all; i++) {
                int[] p = w.at(i);
                boolean ok = false;
                for (int y = 4; y <= 14 && !ok; y++) for (int in = 0; in <= 1 && !ok; in++) ok = inside.contains(new BlockPos(p[0] + p[2] * in, w.ground.get(i) + y, p[1] + p[3] * in));
                if (ok) reach++;
            }
            RealmsCivilization.LOGGER.info("[c7] hradby {}: {} blokov, {} brán, ochodza dostupná {} %", hills ? "kopce" : "rovina", w.parts.size(), w.gates.size(), reach * 100 / all);
            h.assertTrue(reach * 100 / all >= 90, "Na ochodzu sa dá dostať len na " + reach * 100 / all + " %");
            // Cez hradby sa nestavia.
            h.assertTrue(DistrictService.spot(level, s, Blueprint.of(Focus.TRADE, Kind.HOUSE)) != null, "Vnútri hradieb nie je miesto na dom");
            w.razing = true;
            WallService.devRush(level, s);
            h.assertTrue(s.admin().wall == null && s.stock().units(Material.STONE) >= stone, "Hradby sa nerozobrali alebo chýba kameň: " + stone + " → " + s.stock().units(Material.STONE));
            int i = 0, left = 0;
            for (BlockPos p : BlockPos.betweenClosed(x0 - 3, c.getY() - 2, z0 - 3, x1 + 3, c.getY() + 16, z1 + 3)) {
                BlockState now = level.getBlockState(p);
                if (before.get(i++).isAir() && !now.isAir()) left++;
            }
            h.assertTrue(left == 0, "Po hradbách ostalo " + left + " blokov");
            CivilizationService.removeSettlement(level, s);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ údržba

    private static void upkeep(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = land(h, 40, (x, z) -> 0);
        Settlement s = town(h, c, 39, UUID.randomUUID(), 6);
        level.setBlock(c, CivContent.WAREHOUSE.get().defaultBlockState(), 3);
        Site home = null, office = null;
        for (Kind k : List.of(Kind.HOUSE, Kind.BUILDER)) {
            DistrictService.Lot lot = DistrictService.spot(level, s, Blueprint.of(Focus.TRADE, k));
            h.assertTrue(lot != null, "Nie je miesto na " + k);
            Site x = new Site(UUID.randomUUID(), s.id(), lot.plan().id(), lot.origin(), lot.facing());
            state(h).sites().add(x);
            BuildService.devRush(level, s, x);
            h.assertTrue(x.done(), "Budova sa nedostavala");
            if (k == Kind.HOUSE) home = x;
            else office = x;
        }
        long day = CivilizationService.day(level.getServer()) + 1;
        for (int i = 0; i < 80; i++) CivilizationService.runDay(level, s, day + i);
        h.assertTrue(home.condition < Site.FULL / 2 && home.condition > 0, "Dom za 80 dní nezostarol: " + home.condition);
        // Osemdesiat dní mení ľudí náhodne; opravu skúšame so zdravými dospelými.
        for (Citizen p : state(h).citizensOf(s)) {
            p.years = 30;
            p.sick = 0;
            p.health = 90;
        }
        // Diera po výbuchu.
        List<BlockPos> hole = new ArrayList<>();
        BoundingBox b = home.box();
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), home.origin().getY(), b.minZ(), b.minX() + 3, home.origin().getY() + 3, b.minZ() + 3)) if (!level.getBlockState(p).isAir()) hole.add(p.immutable());
        TownService.exploded(level, hole);
        int broken = home.broken.size(), condition = home.condition;
        h.assertTrue(broken > 0, "Výbuch sa nezapísal");
        for (BlockPos p : hole) level.setBlock(p, Blocks.AIR.defaultBlockState(), FAST);
        for (Citizen p : state(h).citizensOf(s)) if (p.worker()) WorkService.choose(state(h), s, p, Job.KEEPER);
        for (int i = 0; i < 6000; i++) WorkService.second(level, s, 1000, i * 20L);
        h.assertTrue(home.broken.isEmpty() && home.condition > condition && home.condition >= Site.FULL * 97 / 100, "Dom nie je opravený: diery " + home.broken.size() + ", stav " + home.condition);
        int back = 0;
        var index = Blueprint.get(home.plan()).index(home.facing());
        for (BlockPos p : hole) if (index.containsKey(p.subtract(home.origin())) && !index.get(p.subtract(home.origin())).isAir() && !level.getBlockState(p).isAir()) back++;
        h.assertTrue(back >= broken * 9 / 10, "Vrátilo sa len " + back + " z " + broken + " blokov");
        h.assertTrue(office.workplace().status == Workplace.Status.UPKEPT, "Údržbári: " + office.workplace().status);
        CivilizationService.removeSettlement(level, s);
        h.succeed();
    }

    // ------------------------------------------------------------------ správcovia

    private static void stewards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = land(h, 72, (x, z) -> 0);
        Settlement s = town(h, c, 48, UUID.randomUUID(), 14);
        WorkGameTests.store(s, Items.BREAD, 60_000);
        s.setMigration(MigrationMode.CLOSED);
        List<Citizen> people = state(h).citizensOf(s);
        for (Office o : Office.values()) h.assertTrue(StewardService.appoint(state(h), s, o, people.get(o.ordinal()).id()).isEmpty(), "Správca sa nedal vymenovať");
        h.assertTrue(people.getFirst().job() == Job.STEWARD && s.admin().stewards.size() == 3, "Správcovia nie sú vo funkcii");
        // Kto len navrhuje, nič nezmení.
        StewardService.devDay(level, s);
        h.assertTrue(state(h).sitesOf(s.id()).isEmpty() && s.admin().proposals.stream().anyMatch(p -> p.act() == Admin.Act.BUILD), "Chýba návrh stavby alebo sa urobil sám: " + s.admin().proposals);
        Admin.Proposal p = s.admin().proposals.stream().filter(x -> x.act() == Admin.Act.BUILD).findFirst().orElseThrow();
        String problem = StewardService.decide(level, s, p.id(), true);
        h.assertTrue(problem.isEmpty() && state(h).sitesOf(s.id()).size() == 1 && s.admin().log.getLast().asked(), "Prijatý návrh sa neurobil: " + problem);
        for (Office o : Office.values()) s.admin().stewards.put(o, new Admin.Steward(people.get(o.ordinal()).id(), Freedom.ACTS, 100));
        long day = CivilizationService.day(level.getServer()) + 1;
        // Správca stavieb hneď ochorie: zastúpi ho iný správca, inak by osada bez skladu za pár dní vyhladovala.
        people.get(Office.BUILD.ordinal()).sick = 4;
        for (int i = 0; i < 30; i++) {
            CivilizationService.runDay(level, s, day + i);
            for (int k = 0; k < 3; k++) WorkService.second(level, s, 1000 + k, k * 20L);
            for (Site x : state(h).sitesOf(s.id())) if (!x.done()) BuildService.devRush(level, s, x);
        }
        List<Site> sites = state(h).sitesOf(s.id());
        long done = sites.stream().filter(Site::done).count();
        RealmsCivilization.LOGGER.info("[c7] správcovia za 30 dní: {} budov, {} ľudí, polomer {}, denník {}", done, s.citizens().size(), s.radius(), s.admin().log.size());
        h.assertTrue(done >= 10 && s.migration() == MigrationMode.OPEN && s.citizens().size() > 14, "Správcovia mesto nerozvíjajú: budov " + done + ", ľudí " + s.citizens().size() + ", " + s.migration());
        h.assertTrue(s.radius() > 48, "Územie sa nerozšírilo");
        for (Site a : sites) for (Site b : sites) h.assertTrue(a == b || !a.box().intersects(b.box()), "Budovy sa prekrývajú");
        // Odchod správcu uvoľní úrad.
        people.getFirst().setJob(Job.NONE);
        WorkService.second(level, s, 1000, 0);
        h.assertTrue(!s.admin().stewards.containsKey(Office.CITY), "Úrad ostal obsadený");
        CivilizationService.removeSettlement(level, s);
        h.succeed();
    }

    // ------------------------------------------------------------------ stráže

    private static void guards(GameTestHelper h) {
        WorkGameTests.ground(h, 24);
        WorkGameTests.awake(h, 24);
        ServerLevel level = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(10, 2, 10));
        Settlement s = WorkGameTests.town(h, c, 11, UUID.randomUUID(), 2, 0);
        Site post = new Site(UUID.randomUUID(), s.id(), Blueprint.of(Focus.TRADE, Kind.GUARDHOUSE).id(), c.offset(0, 0, 300), Direction.SOUTH);
        post.setState(Site.State.DONE);
        state(h).sites().add(post);
        List<Citizen> people = state(h).citizensOf(s);
        h.assertTrue(TownService.safety(s, List.of(post), people) == 40, "Bez stráží má byť 40 %");
        for (Citizen p : people) h.assertTrue(WorkService.choose(state(h), s, p, Job.GUARD), "Strážnik nemá miesto");
        WorkService.second(level, s, 1000, 0);
        h.assertTrue(TownService.safety(s, List.of(post), people) == 80 && post.workplace().status == Workplace.Status.PATROL, "Stráže nemajú službu: " + post.workplace().status);
        CivilizationService.ensureBodies(level, s);
        var body = CivContent.CITIZEN.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        body.bind(people.getFirst(), s);
        body.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        if (people.getFirst().body() != null && level.getEntity(people.getFirst().body()) != null) level.getEntity(people.getFirst().body()).discard();
        people.getFirst().setBody(body.getUUID());
        level.addFreshEntity(body);
        Zombie zombie = EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        zombie.setNoAi(true);
        // Ďalekí skúšobní hráči z iných testov by nestvoru nechali zmiznúť.
        zombie.setPersistenceRequired();
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Items.IRON_HELMET));
        zombie.snapTo(c.getX() + 5.5, c.getY(), c.getZ() + 4.5, 0, 0);
        level.addFreshEntity(zombie);
        h.succeedWhen(() -> {
            h.assertTrue(!zombie.isAlive() && s.admin().repelled == 1, "Strážnik zombíka nezabil: zombík " + zombie.getHealth() + " na " + zombie.position() + ", telo " + body.position() + (body.isRemoved() ? " zaniklo" : "") + ", odrazené " + s.admin().repelled + ", tikov postavy " + body.tickCount);
            CivilizationService.removeSettlement(level, s);
        });
    }

    // ------------------------------------------------------------------ vlastná budova

    private static void own(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = land(h, 30, (x, z) -> 0);
        Settlement s = town(h, c, 29, UUID.randomUUID(), 2);
        s.beds().clear();
        BlockPos a = c.offset(6, 0, 6);
        BlockState wall = Blocks.BRICKS.defaultBlockState();
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 5; z++) for (int y = 0; y < 3; y++) if (x == 0 || z == 0 || x == 6 || z == 5) level.setBlock(a.offset(x, y, z), wall, 3);
        String need = "realms_civilization.own.";
        java.util.function.Supplier<String> go = () -> OwnBuild.register(level, s, a.getX(), a.getZ(), a.getX() + 6, a.getZ() + 5);
        h.assertTrue(go.get().equals(need + "no_desk"), "Čakal som chýbajúci stôl: " + go.get());
        level.setBlock(a.offset(2, 0, 2), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT), 18);
        level.setBlock(a.offset(2, 0, 3), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD), 18);
        h.assertTrue(go.get().equals(need + "no_door"), "Čakal som chýbajúce dvere: " + go.get());
        BlockState door = Blocks.OAK_DOOR.defaultBlockState();
        level.setBlock(a.offset(3, 0, 0), door, 18);
        level.setBlock(a.offset(3, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
        h.assertTrue(go.get().equals(need + "no_roof"), "Čakal som chýbajúcu strechu: " + go.get());
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 5; z++) level.setBlock(a.offset(x, 3, z), wall, 3);
        String problem = go.get();
        h.assertTrue(problem.isEmpty(), "Dom sa nezapísal: " + problem);
        Site x = state(h).sitesOf(s.id()).getFirst();
        h.assertTrue(x.own() && x.kind() == Kind.HOUSE && x.done() && x.facing() == Direction.NORTH && s.beds().size() == 1, "Zle zapísaný dom: " + x.plan() + ", postele " + s.beds().size());
        h.assertTrue(go.get().equals(need + "overlap"), "Tá istá budova sa zapísala dvakrát");
        // Pracovný stôl rozhodne o druhu.
        BuildService.raze(level, x);
        h.assertTrue(state(h).sitesOf(s.id()).isEmpty() && !level.getBlockState(a).isAir(), "Zrušenie zápisu zbúralo hráčove bloky");
        level.setBlock(a.offset(4, 0, 3), CivContent.GUARD_POST.get().defaultBlockState(), 3);
        h.assertTrue(go.get().isEmpty(), "Strážnica sa nezapísala");
        x = state(h).sitesOf(s.id()).getFirst();
        h.assertTrue(x.kind() == Kind.GUARDHOUSE && x.desk().equals(a.offset(4, 0, 3)) && WorkService.choose(state(h), s, state(h).citizensOf(s).getFirst(), Job.GUARD), "Vlastná strážnica nefunguje: " + x.kind() + " " + x.desk());
        h.assertTrue(TownService.nextRadius(s) == 45, "Ďalší polomer " + TownService.nextRadius(s));
        CivilizationService.removeSettlement(level, s);
        h.succeed();
    }

    // ------------------------------------------------------------------ obrazovka a uloženie

    private static void menu(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        ServerLevel level = h.getLevel();
        BlockPos c = land(h, 40, (x, z) -> 0);
        Settlement s = town(h, c, 48, owner.getUUID(), 300);
        for (int i = 0; i < 150; i++) WorkGameTests.place(h, s, Kind.values()[i % Kind.values().length]);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.CHRONICLE, null), guest = new CivMenu(2, other.getInventory(), s.id(), Place.CHRONICLE, null);
        String box = " " + (c.getX() - 35) + " " + (c.getZ() - 35) + " " + (c.getX() + 35) + " " + (c.getZ() + 35);
        h.assertTrue(!guest.act(other, CivAction.of(2, CivAction.Kind.DISTRICT, null, 0, "0" + box)) && !guest.act(other, CivAction.of(2, CivAction.Kind.WALL_ADD, null, 0, "0" + box)), "Cudzí hráč spravuje mesto");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.DISTRICT, null, 0, "7" + box)) && !m.act(owner, CivAction.of(1, CivAction.Kind.DISTRICT, null, 0, "x")), "Zlý účel prešiel");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.DISTRICT, null, 0, "0" + box)), "Štvrť sa nenavrhla");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.DISTRICT_OK, UUID.randomUUID(), 0, "")), "Prešlo schválenie cudzieho návrhu");
        Citizen man = state(h).citizensOf(s).get(5);
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.STEWARD, man.id(), Office.BUILD.ordinal(), "")) && !m.act(owner, CivAction.of(1, CivAction.Kind.STEWARD, UUID.randomUUID(), 0, "")), "Vymenovanie správcu");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.FREEDOM, null, Office.BUILD.ordinal(), "BUDGET")) && !m.act(owner, CivAction.of(1, CivAction.Kind.FREEDOM, null, Office.BUILD.ordinal(), "KING"))
                && m.act(owner, CivAction.of(1, CivAction.Kind.STEWARD_LIMIT, null, Office.BUILD.ordinal(), "250")) && !m.act(owner, CivAction.of(1, CivAction.Kind.STEWARD_LIMIT, null, Office.BUILD.ordinal(), "-5")), "Voľnosť správcu");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.JOB, man.id(), Job.STEWARD.ordinal(), "")), "Správcu možno určiť mimo úradu");
        long start = System.nanoTime();
        CivSnapshot snap = null;
        for (int i = 0; i < 20; i++) snap = m.buildSnapshot(owner);
        double ms = (System.nanoTime() - start) / 1e6 / 20;
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        RealmsCivilization.LOGGER.info("[c7] mapa: 300 ľudí, 150 budov, prehľad {} ms, {} kB", String.format("%.2f", ms), buf.readableBytes() / 1024);
        CivSnapshot back = CivSnapshot.STREAM_CODEC.decode(buf);
        h.assertTrue(back.town().equals(snap.town()) && back.town().draft().isPresent() && back.town().stewards().getFirst().limit() == 250 && back.town().states().size() == 150, "Prehľad mesta sa cestou zmenil");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.DISTRICT_OK, s.draft.id(), 0, "")) && state(h).sitesOf(s.id()).size() > 150, "Štvrť sa nezadala");
        long before = s.stock().units(Material.STONE);
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.EXPAND, null, 0, "")) && s.radius() == 64 && s.stock().units(Material.STONE) < before, "Územie sa nerozšírilo");
        CivilizationService.removeSettlement(level, s);
        h.succeed();
    }

    private static void save(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = land(h, 36, (x, z) -> 0);
        Settlement s = town(h, c, 32, UUID.randomUUID(), 6);
        List<Citizen> people = state(h).citizensOf(s);
        StewardService.appoint(state(h), s, Office.CITY, people.getLast().id());
        s.admin().stewards.put(Office.CITY, new Admin.Steward(people.getLast().id(), Freedom.BUDGET, 321));
        s.admin().proposals.add(new Admin.Proposal(UUID.randomUUID(), Office.BUILD, Admin.Act.BUILD, "trade_house_ka", 2, 0, java.util.Optional.of(c), 3));
        s.admin().write(new Admin.Entry(4, Office.STORE, Admin.Act.BUY, "minecraft:bread", 64, 120, true));
        s.admin().repelled = 7;
        h.assertTrue(WallService.order(level, s, c.getX() - 20, c.getZ() - 20, c.getX() + 20, c.getZ() + 20).isEmpty(), "Hradby sa nezadali");
        s.admin().wall.done = 123;
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var one = Settlement.CODEC.encodeStart(ops, s).getOrThrow();
        Settlement back = Settlement.CODEC.parse(ops, one).getOrThrow();
        h.assertTrue(one.equals(Settlement.CODEC.encodeStart(ops, back).getOrThrow()) && back.admin().wall.done == 123 && back.admin().stewards.get(Office.CITY).limit() == 321 && back.admin().repelled == 7, "Správa mesta sa po uložení zmenila");
        h.assertTrue(WallService.list(back, back.admin().wall).equals(WallService.list(s, s.admin().wall)), "Hradby majú po načítaní iný tvar");
        Site x = WorkGameTests.place(h, s, Kind.HOUSE);
        x.condition = 4321;
        x.broken.add(c);
        var two = Site.CODEC.encodeStart(ops, x).getOrThrow();
        Site site = Site.CODEC.parse(ops, two).getOrThrow();
        h.assertTrue(site.condition == 4321 && site.broken.equals(List.of(c)), "Stav budovy sa neuložil");
        String id = Blueprint.ownId(Kind.TAVERN, 9, 7, -2, 6, Direction.EAST, new BlockPos(8, 0, 3), new BlockPos(2, 0, 2), 3);
        Blueprint own = Blueprint.get(id);
        h.assertTrue(own != null && own.kind() == Kind.TAVERN && own.beds() == 3 && own.box(c, Direction.EAST).maxX() == c.getX() + 8 && Blueprint.get("own:zle") == null && Blueprint.get("own:x:1:2:3:4:up:a:b:c") == null, "Vlastný plán sa zle číta");
        CivilizationService.removeSettlement(level, s);
        h.succeed();
    }
}

package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.Cost;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.world.CivilizationService;

/** Cesty: samy sa vytýčia, vyhnú sa prekážkam, hráčove zmeny ostanú a suroviny sedia na dielik. */
final class RoadGameTests {
    private RoadGameTests() {
    }

    /** Osada na rovnej tráve 44 × 44 so stolom radnice uprostred. */
    private static Settlement town(GameTestHelper h) {
        ServerPlayer player = CivGameTests.player(h);
        ServerLevel level = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(24, 9, 24));
        for (int x = -22; x <= 22; x++) {
            for (int z = -22; z <= 22; z++) {
                for (int y = 0; y < 8; y++) level.setBlock(c.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(c.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(c.offset(x, -2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        Settlement s = new Settlement(UUID.randomUUID(), "", player.getUUID(), "test", c, 21, 0);
        CivGameTests.state(h).addSettlement(s);
        for (Material m : Material.values()) s.stock().add(new ItemStackTemplate(m.item()), 5000, Stock.Reason.PLAYER, 0);
        return s;
    }

    private static Site build(GameTestHelper h, Settlement s, int x, int z, Direction facing) {
        Site site = new Site(UUID.randomUUID(), s.id(), CivGameTests.Hut.HUT.id(), s.center().offset(x, 0, z), facing);
        CivGameTests.state(h).sites().add(site);
        BoundingBox b = site.box();
        RoadService.cut(h.getLevel(), s, b.minX(), b.minZ(), b.maxX(), b.maxZ());
        BuildService.devRush(h.getLevel(), s, site);
        h.assertTrue(site.done(), "Dom nie je hotový");
        return site;
    }

    private static void clear(GameTestHelper h, Settlement s) {
        CivGameTests.state(h).sites().removeIf(x -> x.settlement().equals(s.id()));
        CivGameTests.cleanup(h, s);
    }

    private static boolean in(BoundingBox b, BlockPos p) { return p.getX() >= b.minX() && p.getX() <= b.maxX() && p.getZ() >= b.minZ() && p.getZ() <= b.maxZ(); }

    /** Od osi každej cesty sa dá po cestách dôjsť k radnici. */
    private static boolean linked(Settlement s) {
        Set<Long> all = new HashSet<>(), seen = new HashSet<>();
        for (Road r : s.roads()) for (BlockPos p : r.line) all.add(BlockPos.asLong(p.getX(), 0, p.getZ()));
        List<Long> todo = new java.util.ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = s.hall().relative(d, 2);
            if (all.contains(BlockPos.asLong(p.getX(), 0, p.getZ()))) todo.add(BlockPos.asLong(p.getX(), 0, p.getZ()));
        }
        while (!todo.isEmpty()) {
            long c = todo.removeLast();
            if (!seen.add(c)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                long n = BlockPos.asLong(BlockPos.getX(c) + d.getStepX(), 0, BlockPos.getZ(c) + d.getStepZ());
                if (all.contains(n)) todo.add(n);
            }
        }
        return seen.size() == all.size();
    }

    /** Cesta vznikne sama, obíde hráčov múr, na svahu má schody, cez vodu lávku a nová stavba ju preloží. */
    static void roads(GameTestHelper h) {
        Settlement s = town(h);
        ServerLevel level = h.getLevel();
        BlockPos c = s.center();
        for (int z = -5; z <= 5; z++) for (int y = 0; y < 3; y++) level.setBlock(c.offset(8, y, z), Blocks.BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int x = -12; x <= -9; x++) for (int z = -20; z <= 20; z++) level.setBlock(c.offset(x, -1, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int x = -6; x <= 6; x++) for (int z = 8; z <= 12; z++) level.setBlock(c.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        long wood = s.stock().units(Material.WOOD);
        Site east = build(h, s, 16, 0, Direction.WEST);
        long houseWood = wood - s.stock().units(Material.WOOD);
        h.assertTrue(s.roads().size() == 1, "Po dokončení domu má vzniknúť jedna cesta, je " + s.roads().size());
        RoadService.devRush(level, s);
        h.assertTrue(s.roads().getFirst().finished(), "Chodník nie je hotový");
        h.assertTrue(wood - s.stock().units(Material.WOOD) == houseWood, "Chodník mal byť zadarmo");
        for (int z = -5; z <= 5; z++) h.assertTrue(level.getBlockState(c.offset(8, 0, z)).is(Blocks.BRICKS), "Cesta zbúrala hráčov múr");
        Site west = build(h, s, -18, 0, Direction.EAST), south = build(h, s, 0, 17, Direction.NORTH);
        h.assertTrue(s.roads().size() == 3, "Tri domy, tri cesty, je " + s.roads().size());
        RoadService.restyle(s, RoadStyle.PAVED);
        RoadService.devRush(level, s);
        h.assertTrue(linked(s), "Niektorá cesta nevedie k radnici");
        int stairs = 0, planks = 0;
        for (Road r : s.roads()) {
            h.assertTrue(r.finished(), "Cesta nie je hotová");
            for (Road.Tile t : r.tiles) {
                for (Site x : List.of(east, west, south)) h.assertTrue(!in(x.box(), t.pos()), "Cesta vedie cez dom");
                h.assertTrue(RoadService.surface(level.getBlockState(t.pos())), "Na mieste cesty je " + level.getBlockState(t.pos()));
                h.assertTrue(level.getBlockState(t.pos().above()).isAir() && level.getBlockState(t.pos().above(2)).isAir(), "Nad cestou nie je voľno");
                if (t.form() >= 0 && t.form() < Road.BRIDGE) stairs++;
                if (t.form() == Road.BRIDGE) planks++;
            }
        }
        h.assertTrue(stairs > 0 && planks > 0, "Chýbajú schody (" + stairs + ") alebo lávka (" + planks + ")");

        // Uloženie a načítanie osady.
        var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
        Settlement back = Settlement.CODEC.parse(ops, Settlement.CODEC.encodeStart(ops, s).getOrThrow()).getOrThrow();
        h.assertTrue(back.roads().size() == 3 && back.roadStyle() == RoadStyle.PAVED && back.roads().getFirst().tiles.equals(s.roads().getFirst().tiles) && back.roads().getFirst().done == s.roads().getFirst().done, "Cesty sa neuložili");

        // Nová stavba na ceste: cesta pod ňou zmizne a prepojí sa okolo.
        BlockPos on = east.box().getCenter();
        Road first = s.roads().getFirst();
        BlockPos mid = first.line.get(first.line.size() / 2);
        Site over = build(h, s, mid.getX() - c.getX(), mid.getZ() - c.getZ(), Direction.SOUTH);
        for (Road r : s.roads()) for (Road.Tile t : r.tiles) h.assertTrue(!in(over.box(), t.pos()), "Pod novou stavbou ostala cesta");
        h.assertTrue(linked(s) && on != null, "Prerušená cesta sa neprepojila");
        clear(h, s);
        h.succeed();
    }

    /** Hráčova zmena ostane, prerábka mení len cestu a zrušenie vráti kameň na dielik presne. */
    static void shaping(GameTestHelper h) {
        Settlement s = town(h);
        ServerLevel level = h.getLevel();
        BlockPos c = s.center();
        long stone = s.stock().units(Material.STONE);
        String problem = RoadService.draw(level, s, c.getX() - 10, c.getZ() - 8, c.getX() + 10, c.getZ() - 6);
        h.assertTrue(problem.isEmpty(), "Cesta sa nedá nakresliť: " + problem);
        h.assertTrue(!RoadService.draw(level, s, c.getX() - 10, c.getZ() - 8, c.getX() + 60, c.getZ()).isEmpty(), "Cesta mimo územia prešla");
        RoadService.devRush(level, s);
        Road r = s.roads().getFirst();
        BlockPos gold = r.line.get(5), garden = r.line.get(9);
        level.setBlock(gold, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(garden, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        RoadService.restyle(s, RoadStyle.PAVED);
        RoadService.devRush(level, s);
        h.assertTrue(level.getBlockState(gold).is(Blocks.GOLD_BLOCK) && level.getBlockState(garden).is(Blocks.GRASS_BLOCK), "Prerábka prepísala hráčove políčka");
        long want = 0;
        for (Road.Tile t : r.tiles) if (RoadService.surface(level.getBlockState(t.pos()))) want += Cost.of(level.getBlockState(t.pos())).units();
        h.assertTrue(want > 0 && stone - s.stock().units(Material.STONE) == want, "Kameň nesedí: " + (stone - s.stock().units(Material.STONE)) + " / " + want);
        for (int i = 0; i < 3; i++) {
            RoadService.restyle(s, RoadStyle.PATH);
            RoadService.devRush(level, s);
            h.assertTrue(s.stock().units(Material.STONE) == stone, "Zmena povrchu nevrátila kameň");
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(level, s);
        }
        // Zrušenie v polovici prerábky.
        RoadService.restyle(s, RoadStyle.PATH);
        r.done = 0;
        h.assertTrue(RoadService.remove(level, s, r.id).isEmpty() && s.roads().isEmpty(), "Cesta sa nezrušila");
        h.assertTrue(s.stock().units(Material.STONE) == stone, "Zrušenie nevrátilo kameň: " + (stone - s.stock().units(Material.STONE)));
        h.assertTrue(level.getBlockState(gold).is(Blocks.GOLD_BLOCK) && level.getBlockState(r.line.get(3)).is(Blocks.GRASS_BLOCK), "Po zrušení má byť tráva a hráčov blok ostáva");
        // Bez kameňa cesta čaká a nič sa nestratí.
        s.setRoadStyle(RoadStyle.PAVED);
        s.stock().take(new ItemStackTemplate(Material.STONE.item()), 1_000_000, Stock.Reason.PLAYER, 0);
        RoadService.draw(level, s, c.getX() - 10, c.getZ() + 8, c.getX() + 10, c.getZ() + 8);
        RoadService.devRush(level, s);
        h.assertTrue(s.roads().getFirst().waiting && s.roads().getFirst().done == 0, "Cesta bez kameňa má čakať");
        clear(h, s);
        h.succeed();
    }

    /** Cestu kladie čata sama počas dňa. */
    static void crew(GameTestHelper h) {
        Settlement s = town(h);
        ServerLevel level = h.getLevel();
        h.setTime(1000);
        CivilizationService.devAddCitizen(level.getServer(), s, 0, sk.realms.civilization.core.Role.SETTLER);
        CivGameTests.state(h).citizensOf(s).forEach(c -> c.setJob(sk.realms.civilization.core.Job.BUILDER));
        BlockPos c = s.center();
        String problem = RoadService.draw(level, s, c.getX() - 8, c.getZ() + 6, c.getX() + 8, c.getZ() + 6);
        h.assertTrue(problem.isEmpty(), problem);
        h.succeedWhen(() -> {
            h.assertTrue(s.roads().getFirst().finished(), "Čata cestu nedokončila: " + s.roads().getFirst().percent() + " %");
            clear(h, s);
        });
    }
}

package sk.realms.civilization.dev;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Guest;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.WorkService;

/**
 * GameTesty míľnika C3. Čas sa nečaká: test volá sekundy a dni osady priamo. Osady bez pozemkov vo svete ležia ďaleko
 * v nenačítaných chunkoch, takže sa tým overí aj hospodárenie bez hráča.
 */
final class WorkGameTests {
    private static final int SECONDS = 1200;
    private static int next;

    private WorkGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_work_field", () -> loud(WorkGameTests::field));
        tests.register("civ_work_forest", () -> loud(WorkGameTests::forest));
        tests.register("civ_work_pasture", () -> loud(WorkGameTests::pasture));
        tests.register("civ_work_town_economy", () -> loud(WorkGameTests::townEconomy));
        tests.register("civ_work_month", () -> loud(WorkGameTests::month));
        tests.register("civ_work_hunger", () -> loud(WorkGameTests::hunger));
        tests.register("civ_work_guests", () -> loud(WorkGameTests::guests));
        tests.register("civ_work_menu", () -> loud(WorkGameTests::menu));
        tests.register("civ_work_save", () -> loud(WorkGameTests::save));
        tests.register("civ_work_thousand", () -> loud(WorkGameTests::thousand));
        tests.register("civ_work_bodies", () -> loud(WorkGameTests::bodies));
    }

    /** Výnimka bez textu by zhodila celý výpis výsledkov, preto sa zapíše so stopou a premenuje. */
    static Consumer<GameTestHelper> loud(Consumer<GameTestHelper> test) {
        return h -> {
            try {
                test.accept(h);
            } catch (GameTestException e) {
                throw e;
            } catch (RuntimeException e) {
                RealmsCivilization.LOGGER.error("[c3] test spadol", e);
                throw h.assertionException(String.valueOf(e));
            }
        };
    }

    // ------------------------------------------------------------------ pomocné

    static CivilizationState state(GameTestHelper h) { return CivilizationService.state(h.getLevel().getServer()); }

    /** Osada so skladom ako záznam; {@code center} môže byť v nenačítanom svete. */
    static Settlement town(GameTestHelper h, BlockPos center, int radius, UUID owner, int people, int beds) {
        Settlement s = new Settlement(UUID.randomUUID(), "", owner, "test", center, radius, 0);
        s.setFocus(Focus.TRADE);
        s.setMigration(MigrationMode.CLOSED);
        state(h).addSettlement(s);
        for (int i = 0; i < 40; i++) s.warehouses().add(center.offset(i % 8, 0, 20 + i / 8));
        for (int i = 0; i < beds; i++) s.beds().add(center.offset(i % 60 - 30, 0, -40 + i / 60));
        for (int i = 0; i < people; i++) CivilizationService.devAddCitizen(h.getLevel().getServer(), s, i, i < 2 ? Role.FOUNDER : Role.SETTLER);
        return s;
    }

    static Settlement farTown(GameTestHelper h, int people, int beds) { return farTown(h, people, beds, UUID.randomUUID()); }

    static Settlement farTown(GameTestHelper h, int people, int beds, UUID owner) {
        return town(h, new BlockPos(2_000_000 + 1000 * next++, 64, 2_000_000), 48, owner, people, beds);
    }

    /** Hotová budova len ako záznam, mimo testovacej plochy. */
    static Site place(GameTestHelper h, Settlement s, Blueprint.Kind kind) {
        Site x = new Site(UUID.randomUUID(), s.id(), Blueprint.of(Focus.TRADE, kind).id(), s.center().offset(60 + 40 * state(h).sitesOf(s.id()).size(), 0, 300), Direction.SOUTH);
        x.setState(Site.State.DONE);
        state(h).sites().add(x);
        return x;
    }

    private static Zone zone(Site x, ZoneUse use, BlockPos a, int w, int d) {
        Zone z = new Zone(UUID.randomUUID(), use, a.getX(), a.getZ(), a.getX() + w - 1, a.getZ() + d - 1);
        if (use == ZoneUse.PASTURE) z.startGrowing();
        x.workplace().zones.add(z);
        return z;
    }

    static void store(Settlement s, Item item, int n) { s.stock().add(new ItemStackTemplate(item), n, Stock.Reason.PLAYER, 0); }
    private static long stored(Settlement s, Item item) { return s.stock().count(new ItemStackTemplate(item)); }

    private static void run(GameTestHelper h, Settlement s, int seconds) { for (int i = 0; i < seconds; i++) WorkService.second(h.getLevel(), s, 1000, i * 20L); }

    /**
     * Test drží aktívne len chunky pod svojou štruktúrou, ktorá je menšia než pripravená plocha. Postava, ktorá prejde za
     * hranicu chunku, by zamrzla; test s chodiacimi postavami si preto celú plochu nechá aktívnu.
     */
    static void awake(GameTestHelper h, int size) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(size - 1, 0, size - 1));
        for (int x = Math.min(a.getX(), b.getX()) >> 4; x <= Math.max(a.getX(), b.getX()) >> 4; x++) {
            for (int z = Math.min(a.getZ(), b.getZ()) >> 4; z <= Math.max(a.getZ(), b.getZ()) >> 4; z++) h.getLevel().setChunkForced(x, z, true);
        }
    }

    static void ground(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
            h.setBlock(x, 0, z, Blocks.DIRT);
            h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
            for (int y = 2; y < 12; y++) if (!h.getBlockState(new BlockPos(x, y, z)).isAir()) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    static void done(GameTestHelper h, Settlement s) {
        CivilizationService.removeSettlement(h.getLevel(), s);
        h.succeed();
    }

    private static int crops(GameTestHelper h, Zone z, BlockPos from, int age) {
        int n = 0;
        for (int x = z.x0; x <= z.x1; x++) for (int zz = z.z0; zz <= z.z1; zz++) {
            BlockState b = h.getLevel().getBlockState(new BlockPos(x, from.getY() + 1, zz));
            if (b.getBlock() instanceof CropBlock c && b.is(z.use.plant()) && (age < 0 || c.getAge(b) == age)) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ pozemky

    /** Pole: zasadí sa, dozreje, zožne sa len to, čo naozaj stojí; po neprítomnosti svet sadne so záznamom a nič nie je dvakrát. */
    private static void field(GameTestHelper h) {
        ground(h, 20);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        Settlement s = town(h, h.absolutePos(new BlockPos(10, 2, 10)), 12, UUID.randomUUID(), 3, 3);
        Site farm = place(h, s, Blueprint.Kind.FARM);
        Zone z = zone(farm, ZoneUse.WHEAT, at, 8, 8);
        h.setBlock(5, 2, 5, Blocks.STONE);
        run(h, s, 1);
        h.assertTrue(z.cells == 63, "Políčok má byť 63, je " + z.cells);
        run(h, s, 400);
        h.assertTrue(!z.working && crops(h, z, at, -1) == 63, "Pole sa nezasialo: " + crops(h, z, at, -1));
        h.assertTrue(stored(s, Items.WHEAT) == 0, "Pšenica vznikla už pri siatí");
        h.assertTrue(level.getBlockState(at).is(Blocks.FARMLAND), "Pôda nie je zoraná");
        z.growth = z.full(100) - 20;
        run(h, s, 1);
        h.assertTrue(z.working && z.cursor < 10 && crops(h, z, at, 7) + z.cursor == 63, "Obilie nedozrelo: " + crops(h, z, at, 7));
        // Hráč si zoberie desať zrelých klasov spod nosa: do skladu už neprídu. Bez prekreslenia susedov, lebo čerstvo
        // pripravená plocha ešte nemusí mať spočítané svetlo a susedné obilie by od tmy popadalo.
        BlockPos.betweenClosedStream(at.offset(0, 1, 6), at.offset(4, 1, 7)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE));
        run(h, s, 400);
        h.assertTrue(stored(s, Items.WHEAT) == 53 * 3, "Zožať sa malo 159, je " + stored(s, Items.WHEAT) + ", políčko " + z.cursor + " z " + z.cells + ", zrelých " + z.ripe + ", stav " + farm.workplace().status + ", ľudí " + farm.workplace().staff.size() + ", rast " + z.growth);
        h.assertTrue(!z.working && crops(h, z, at, -1) == 63, "Po žatve sa nezasialo znova");
        // Celé kolo bez hráča: výnos zo záznamu, po návrate stoja nové rastliny.
        z.away = true;
        z.growth = z.full(100) - 20;
        run(h, s, 400);
        h.assertTrue(stored(s, Items.WHEAT) == 53 * 3 + 63 * 3, "Bez hráča sa zožalo zle: " + stored(s, Items.WHEAT));
        z.growth = z.full(100) - 20;
        run(h, s, 1);
        int cut = 20;
        while (z.cursor < cut) run(h, s, 1);
        long before = stored(s, Items.WHEAT);
        int cursor = z.cursor;
        z.away = false;
        run(h, s, 400);
        h.assertTrue(stored(s, Items.WHEAT) == before + (63 - cursor) * 3L, "Po návrate uprostred žatvy výnos nesedí: " + (stored(s, Items.WHEAT) - before) + " pri " + cursor);
        // Pole v sklade s plným limitom stojí a nestráca úrodu.
        z.growth = z.full(100) - 20;
        store(s, Items.WHEAT, 64 * 54 * 10);
        run(h, s, 50);
        h.assertTrue(farm.workplace().status == Workplace.Status.ENOUGH && z.working && z.cursor == 0, "Pri dostatku sa žne ďalej: " + farm.workplace().status);
        done(h, s);
    }

    /** Les: stojaci strom sa zoťa celý, zrub hráča ostane, sadenica narastie na skutočný strom, bez hráča beží záznam. */
    private static void forest(GameTestHelper h) {
        ground(h, 24);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        Settlement s = town(h, h.absolutePos(new BlockPos(10, 2, 10)), 12, UUID.randomUUID(), 4, 4);
        Site lodge = place(h, s, Blueprint.Kind.FORESTER);
        // Strom s piatimi kmeňmi a lístím, vedľa zrub z kmeňov bez lístia.
        for (int y = 2; y < 7; y++) h.setBlock(6, y, 6, Blocks.BIRCH_LOG);
        for (int x = 5; x <= 7; x++) for (int z = 5; z <= 7; z++) if (x != 6 || z != 6) h.setBlock(x, 5, z, Blocks.BIRCH_LEAVES.defaultBlockState());
        for (int y = 2; y < 5; y++) h.setBlock(12, y, 12, Blocks.OAK_LOG);
        Zone z = zone(lodge, ZoneUse.OAK, at, 14, 14);
        run(h, s, 60);
        h.assertTrue(stored(s, Items.BIRCH_LOG) == 5, "Zo stromu má byť 5 kmeňov, je " + stored(s, Items.BIRCH_LOG));
        h.assertTrue(h.getBlockState(new BlockPos(6, 4, 6)).isAir(), "Strom ostal stáť");
        h.assertTrue(h.getBlockState(new BlockPos(12, 3, 12)).is(Blocks.OAK_LOG) && stored(s, Items.OAK_LOG) == 0, "Lesník rozobral stavbu hráča");
        run(h, s, 200);
        long young = z.trees.stream().filter(t -> t.growth >= 0 && level.getBlockState(t.at).is(BlockTags.SAPLINGS)).count();
        h.assertTrue(young >= 8 && young == z.trees.stream().filter(t -> t.growth >= 0).count(), "Sadeníc vo svete je " + young + " z " + z.trees.size());
        // Bez staviteľov: najprv nech všetko narastie, potom sa porúbe.
        lodge.workplace().wanted = 0;
        z.trees.forEach(t -> t.growth = Math.max(0, z.full(100) - 20));
        run(h, s, 40);
        long grown = z.trees.stream().filter(t -> level.getBlockState(t.at).is(BlockTags.LOGS)).count();
        h.assertTrue(grown >= 6, "Narástlo len " + grown + " stromov z " + z.trees.size());
        // Sadenice, ktoré nemali miesto, nech už počas rúbania nerastú.
        z.trees.stream().filter(t -> t.shown == 1).forEach(t -> t.growth = 0);
        int logs = 0;
        for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(23, 28, 23)))) if (level.getBlockState(p).is(Blocks.OAK_LOG)) logs++;
        // Z rozpracovaného výkonu mohol padnúť strom už počas dorastania.
        long early = stored(s, Items.OAK_LOG);
        lodge.workplace().wanted = -1;
        run(h, s, 500);
        int left = 0;
        for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 2, 0)), h.absolutePos(new BlockPos(23, 28, 23)))) if (level.getBlockState(p).is(Blocks.OAK_LOG)) left++;
        h.assertTrue(stored(s, Items.OAK_LOG) - early == logs - left && logs - left > 20, "Kmene nesedia: v sklade pribudlo " + (stored(s, Items.OAK_LOG) - early) + ", zo sveta zmizlo " + (logs - left));
        // Bez hráča: každý vzrastený strom dá päť kmeňov a po návrate stojí sadenica, nie starý strom.
        z.away = true;
        z.trees.forEach(t -> t.growth = z.full(100));
        long had = stored(s, Items.OAK_LOG);
        int trees = z.trees.size();
        run(h, s, 700);
        h.assertTrue(stored(s, Items.OAK_LOG) == had + trees * 5L, "Bez hráča má pribudnúť " + trees * 5 + ", je " + (stored(s, Items.OAK_LOG) - had));
        z.away = false;
        run(h, s, 5);
        h.assertTrue(z.trees.stream().noneMatch(t -> t.growth >= 0 && t.growth < z.full(100) && level.getBlockState(t.at).is(BlockTags.LOGS)), "Po návrate stojí strom, ktorý je v zázname zoťatý");
        done(h, s);
    }

    /** Pastvina: bez kŕmidla nič, s ním žerie pšenicu, dáva mäso a kožu a z páru je teľa. */
    private static void pasture(GameTestHelper h) {
        ground(h, 20);
        ServerLevel level = h.getLevel();
        Settlement s = town(h, h.absolutePos(new BlockPos(10, 2, 10)), 12, UUID.randomUUID(), 3, 3);
        Site farm = place(h, s, Blueprint.Kind.FARM);
        Zone z = zone(farm, ZoneUse.PASTURE, h.absolutePos(new BlockPos(3, 2, 3)), 12, 12);
        for (int i = 0; i < 2; i++) {
            Cow cow = EntityType.COW.create(level, EntitySpawnReason.EVENT);
            BlockPos p = h.absolutePos(new BlockPos(6 + i, 2, 6));
            cow.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            level.addFreshEntity(cow);
        }
        store(s, Items.WHEAT, 10);
        run(h, s, 30);
        h.assertTrue(farm.workplace().status == Workplace.Status.NO_FEEDER, "Bez kŕmidla má pastvina stáť: " + farm.workplace().status);
        h.setBlock(9, 2, 9, CivContent.FEEDER.get());
        run(h, s, 30);
        h.assertTrue(z.helper && z.herd[0] == 2 && stored(s, Items.BEEF) == 0, "Stádo sa nenašlo alebo dalo úžitok hneď: " + z.herd[0]);
        z.growth = z.full(100) - 20;
        run(h, s, 120);
        h.assertTrue(stored(s, Items.BEEF) == 2 && stored(s, Items.LEATHER) == 2 && stored(s, Items.WHEAT) == 6, "Úžitok nesedí: " + stored(s, Items.BEEF) + " mäsa, pšenica " + stored(s, Items.WHEAT));
        List<Cow> cows = level.getEntitiesOfClass(Cow.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(9, 2, 9))).inflate(12));
        h.assertTrue(cows.size() == 3 && cows.stream().filter(Cow::isBaby).count() == 1, "Z páru sa nenarodilo teľa: " + cows.size());
        cows.forEach(Cow::discard);
        done(h, s);
    }

    // ------------------------------------------------------------------ osada

    /** Kuchyňa, pivovar a krčma: suroviny sa miňú presne, bez paliva sa nevarí, večer sa nalieva a ráno je lepší výkon. */
    private static void townEconomy(GameTestHelper h) {
        Settlement s = farTown(h, 12, 12);
        Site kitchen = place(h, s, Blueprint.Kind.KITCHEN), brewery = place(h, s, Blueprint.Kind.BREWERY), tavern = place(h, s, Blueprint.Kind.TAVERN);
        store(s, Items.WHEAT, 30);
        store(s, Items.BEEF, 4);
        run(h, s, 100);
        h.assertTrue(kitchen.workplace().status == Workplace.Status.NO_FUEL && stored(s, Items.COOKED_BEEF) == 0, "Bez paliva sa varilo: " + kitchen.workplace().status);
        store(s, Items.OAK_LOG, 2);
        run(h, s, 200);
        h.assertTrue(stored(s, Items.COOKED_BEEF) == 4 && stored(s, Items.BEEF) == 0, "Mäso sa neupieklo");
        h.assertTrue(stored(s, Items.BREAD) * 3 + stored(s, Items.WHEAT) == 30 && stored(s, Items.BREAD) >= 6, "Pšenica a chlieb nesedia: " + stored(s, Items.BREAD));
        h.assertTrue(stored(s, Items.OAK_LOG) == 1, "Palivo nesedí: " + stored(s, Items.OAK_LOG));
        // Víno: hrozno, tri dni v sude, fľaše.
        brewery.workplace().drink = Drink.WINE;
        store(s, CivContent.GRAPES.get(), 24);
        run(h, s, 300);
        h.assertTrue(brewery.workplace().batches.size() == 2 && stored(s, CivContent.GRAPES.get()) == 0 && stored(s, CivContent.WINE.get()) == 0, "Várky nesedia: " + brewery.workplace().batches.size());
        for (int i = 0; i < 200; i++) WorkService.second(h.getLevel(), s, 1000, 5 * 24_000L + i * 20L);
        h.assertTrue(stored(s, CivContent.WINE.get()) == 12 && brewery.workplace().batches.isEmpty(), "Vína má byť 12, je " + stored(s, CivContent.WINE.get()));
        // Večer: dvanásť ľudí, každý jeden pohár.
        store(s, CivContent.WINE.get(), 3);
        for (int i = 0; i < 100; i++) WorkService.second(h.getLevel(), s, 11_000, 6 * 24_000L);
        h.assertTrue(stored(s, CivContent.WINE.get()) == 3 && tavern.workplace().today == 12, "Naliať sa malo 12, je " + tavern.workplace().today);
        store(s, Items.COOKED_BEEF, 100);
        CivilizationService.runDay(h.getLevel(), s, 7);
        List<Citizen> people = state(h).citizensOf(s);
        h.assertTrue(people.stream().allMatch(Citizen::cheer) && people.stream().anyMatch(c -> c.job() == Job.COOK && c.skill(Job.COOK) > 0), "Chýba dobrá nálada alebo prax");
        Citizen cook = people.stream().filter(c -> c.job() == Job.COOK).findFirst().orElseThrow();
        h.assertTrue(cook.output() == (cook.sick > 0 ? 0 : (75 + cook.skill(Job.COOK) / 2) * 110 / 100 * (90 + cook.mood / 5) / 100), "Výkon nesedí: " + cook.output());
        done(h, s);
    }

    /** Mesiac bez zásahu a bez hráča: dvadsať ľudí sa uživí z jedného statku a kuchyne a osada rastie. */
    private static void month(GameTestHelper h) {
        Settlement s = farTown(h, 20, 60);
        s.setMigration(MigrationMode.OPEN);
        Site farm = place(h, s, Blueprint.Kind.FARM), forest = place(h, s, Blueprint.Kind.FORESTER);
        place(h, s, Blueprint.Kind.KITCHEN);
        for (int i = 0; i < 2; i++) zone(farm, ZoneUse.WHEAT, s.center().offset(-40, 0, -30 + i * 20), 16, 16).cells = 256;
        Zone wood = zone(forest, ZoneUse.OAK, s.center().offset(0, 0, -30), 16, 16);
        for (int i = 0; i < 16; i++) wood.trees.add(new Zone.Tree(s.center().offset(i % 4 * 4, 0, -30 + i / 4 * 4), -1, 0));
        // Zásoba na rozbeh: osem dní chleba a trochu dreva na kúrenie.
        store(s, Items.BREAD, 200);
        store(s, Items.OAK_LOG, 20);
        int hungry = 0;
        StringBuilder log = new StringBuilder();
        for (int day = 1; day <= 30; day++) {
            for (int i = 0; i < SECONDS; i++) WorkService.second(h.getLevel(), s, i * 20, (day * SECONDS + i) * 20L);
            CivilizationService.runDay(h.getLevel(), s, day);
            hungry += (int) state(h).citizensOf(s).stream().filter(Citizen::hungry).count();
            if (day % 3 == 0) log.append(day).append(": ").append(s.citizens().size()).append(" ľudí, chlieb ").append(stored(s, Items.BREAD)).append(", pšenica ").append(stored(s, Items.WHEAT)).append(", drevo ").append(stored(s, Items.OAK_LOG)).append("; ");
        }
        RealmsCivilization.LOGGER.info("[c3] mesiac: {}", log);
        h.assertTrue(hungry == 0, "Hladných osobodní: " + hungry + " | " + log);
        h.assertTrue(s.citizens().size() >= 45, "Osada nerastie: " + s.citizens().size() + " | " + log);
        done(h, s);
    }

    /** Hlad: po troch dňoch bez jedla odíde každý okrem zakladateľov. */
    private static void hunger(GameTestHelper h) {
        Settlement s = farTown(h, 6, 6);
        for (int day = 1; day <= 3; day++) CivilizationService.runDay(h.getLevel(), s, day);
        h.assertTrue(s.citizens().size() == 6 && state(h).citizensOf(s).stream().allMatch(c -> c.hungryDays() == 3), "Ľudia odišli priskoro: " + s.citizens().size());
        CivilizationService.runDay(h.getLevel(), s, 4);
        h.assertTrue(s.citizens().size() == 2 && state(h).citizensOf(s).stream().allMatch(c -> c.role() == Role.FOUNDER), "Majú ostať dvaja zakladatelia, je " + s.citizens().size());
        CivilizationService.runDay(h.getLevel(), s, 9);
        h.assertTrue(s.citizens().size() == 2, "Zakladatelia odišli");
        done(h, s);
    }

    /** Hostia: prídu do krčmy, usadenie stojí tovar a posteľ, remeslo aj zručnosť si nesú, kto nedostane, po troch dňoch odíde. */
    private static void guests(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Settlement s = farTown(h, 4, 5);
        s.setMigration(MigrationMode.REGULATED);
        place(h, s, Blueprint.Kind.TAVERN);
        store(s, Items.BREAD, 500);
        run(h, s, 2);
        int seen = 0;
        for (int day = 1; day <= 6 && s.guests().isEmpty(); day++) CivilizationService.runDay(level, s, day);
        h.assertTrue(!s.guests().isEmpty(), "Do krčmy nikto neprišiel za šesť dní");
        Guest g = s.guests().getFirst();
        s.stock().take(g.wish(), 10_000, Stock.Reason.PLAYER, 0);
        // Za tie dni sa mohlo narodiť dieťa: voľná má ostať presne jedna posteľ.
        int people = s.citizens().size();
        while (s.beds().size() <= people) s.beds().add(s.center().offset(s.beds().size(), 0, -44));
        h.assertTrue("realms_civilization.guest.lacking".equals(CivilizationService.accept(level, s, g.citizen().id())), "Hosť sa usadil bez tovaru");
        s.stock().add(g.wish(), g.count() + 1, Stock.Reason.PLAYER, 0);
        h.assertTrue(CivilizationService.accept(level, s, g.citizen().id()).isEmpty() && s.stock().count(g.wish()) == 1, "Usadenie nesedí");
        Citizen c = state(h).citizen(g.citizen().id());
        h.assertTrue(c != null && c.role() == Role.SETTLER && c.home() != null && c.skill(g.trade()) >= 15 && s.citizens().size() == people + 1, "Nový obyvateľ nemá posteľ alebo zručnosť");
        Guest second = CivilizationService.addGuest(level, s, new Random(5), 10);
        s.stock().add(second.wish(), 1000, Stock.Reason.PLAYER, 0);
        h.assertTrue("realms_civilization.migration.no_free_bed".equals(CivilizationService.accept(level, s, second.citizen().id())), "Hosť sa usadil bez voľnej postele");
        s.setMigration(MigrationMode.CLOSED);
        store(s, Items.BREAD, 500);
        CivilizationService.runDay(level, s, 12);
        h.assertTrue(s.guests().contains(second), "Hosť odišiel priskoro");
        CivilizationService.runDay(level, s, 13);
        h.assertTrue(s.guests().isEmpty() && state(h).citizen(second.citizen().id()) == null, "Hosť po troch dňoch neodišiel");
        done(h, s);
    }

    /** Akcie obrazovky: počty ľudí, práca, pozemky a ich kontroly; cudzí hráč nezmení nič. */
    private static void menu(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, new BlockPos(2_000_000 + 1000 * next++, 64, 2_000_000), 48, player.getUUID(), 8, 8);
        Site farm = place(h, s, Blueprint.Kind.FARM), kitchen = place(h, s, Blueprint.Kind.KITCHEN), brewery = place(h, s, Blueprint.Kind.BREWERY);
        CivMenu m = new CivMenu(1, player.getInventory(), s.id(), Place.CHRONICLE, null), foreign = new CivMenu(1, other.getInventory(), s.id(), Place.CHRONICLE, null);
        BlockPos c = s.center();
        String good = ZoneUse.WHEAT.ordinal() + " " + c.getX() + " " + c.getZ() + " " + (c.getX() + 9) + " " + (c.getZ() + 9);
        h.assertTrue(!foreign.act(other, CivAction.of(1, CivAction.Kind.ZONE_ADD, farm.id(), 0, good)) && farm.workplace().zones.isEmpty(), "Cudzí hráč založil pole");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.ZONE_ADD, farm.id(), 0, good)) && farm.workplace().zones.size() == 1, "Pole sa nezaložilo");
        for (String bad : new String[]{good, ZoneUse.OAK.ordinal() + " " + (c.getX() + 20) + " 0 0 0", "0 a b c d", "0 1 2", "-1 0 0 9 9", "99 0 0 9 9", "0 -2147483648 0 2147483647 9",
                "0 " + (c.getX() + 45) + " " + c.getZ() + " " + (c.getX() + 60) + " " + (c.getZ() + 9), "0 " + (c.getX() - 9) + " " + (c.getZ() - 9) + " " + (c.getX() - 8) + " " + (c.getZ() - 8)}) {
            h.assertTrue(!m.act(player, CivAction.of(1, CivAction.Kind.ZONE_ADD, farm.id(), 0, bad)), "Prešiel zlý pozemok „" + bad + "“");
        }
        h.assertTrue(!m.act(player, CivAction.of(1, CivAction.Kind.ZONE_ADD, kitchen.id(), 0, "0 " + (c.getX() - 20) + " " + c.getZ() + " " + (c.getX() - 11) + " " + (c.getZ() + 9))), "Kuchyňa dostala pole");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.STAFF, farm.id(), 1, "")) && !m.act(player, CivAction.of(1, CivAction.Kind.STAFF, farm.id(), 7, "")), "Počet ľudí nesedí");
        run(h, s, 2);
        h.assertTrue(farm.workplace().staff.size() == 1 && kitchen.workplace().staff.size() == 3 && brewery.workplace().staff.size() == 3, "Automatické rozdelenie nesedí");
        Citizen free = state(h).citizensOf(s).stream().filter(x -> x.job() == Job.NONE).findFirst().orElseThrow();
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.JOB, free.id(), Job.COOK.ordinal(), "")) && free.job() == Job.COOK && free.chosen(), "Vybraný kuchár nedostal miesto");
        run(h, s, 2);
        h.assertTrue(free.job() == Job.COOK && kitchen.workplace().staff.size() == 3, "Radnica zmenila voľbu hráča");
        h.assertTrue(!m.act(player, CivAction.of(1, CivAction.Kind.JOB, free.id(), Job.INNKEEPER.ordinal(), "")) && m.buildSnapshot(player).notice().equals("realms_civilization.job.no_place"), "Krčmár bez krčmy");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.JOB, free.id(), Job.NONE.ordinal(), "")), "Obyvateľ sa neuvoľnil");
        run(h, s, 2);
        h.assertTrue(free.job() == Job.NONE, "Uvoľnený obyvateľ dostal prácu proti vôli hráča");
        m.act(player, CivAction.of(1, CivAction.Kind.PRODUCT, brewery.id(), Drink.BRANDY.ordinal(), ""));
        h.assertTrue(brewery.workplace().drink == Drink.BRANDY && !m.act(player, CivAction.of(1, CivAction.Kind.PRODUCT, farm.id(), 1, "")), "Voľba nápoja nesedí");
        CivSnapshot snap = m.buildSnapshot(player);
        h.assertTrue(snap.works().size() == 3 && snap.zones().size() == 1 && snap.auto() && snap.mode() == MigrationMode.CLOSED.ordinal(), "Prehľad práce nesedí");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.ZONE_DEL, snap.zones().getFirst().id(), 0, "")) && farm.workplace().zones.isEmpty(), "Pole sa nezrušilo");
        done(h, s);
    }

    /** Uloženie a načítanie: pracovisko, pozemky, várky, zručnosti, hostia aj pravidlo príchodu ostanú rovnaké. */
    private static void save(GameTestHelper h) {
        Settlement s = farTown(h, 5, 5);
        s.setMigration(MigrationMode.REGULATED);
        s.setAutoJobs(false);
        CivilizationService.addGuest(h.getLevel(), s, new Random(3), 1);
        Site farm = place(h, s, Blueprint.Kind.FARM);
        Zone z = zone(farm, ZoneUse.GRAPE, s.center(), 10, 8);
        z.cells = 80;
        z.cursor = 17;
        z.ripe = 40;
        z.herd[2] = 3;
        z.trees.add(new Zone.Tree(s.center(), 5, 1));
        farm.workplace().wanted = 2;
        farm.workplace().batches.add(new Workplace.Batch(Drink.WINE, 6, 777));
        Citizen c = state(h).citizensOf(s).getLast();
        c.setJob(Job.FARMER);
        c.setWork(farm.id());
        c.setChosen(true);
        c.setSkill(Job.FARMER, 42);
        c.setHungryDays(2);
        var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var one = Settlement.CODEC.encodeStart(ops, s).getOrThrow();
        h.assertTrue(one.equals(Settlement.CODEC.encodeStart(ops, Settlement.CODEC.parse(ops, one).getOrThrow()).getOrThrow()) && Settlement.CODEC.parse(ops, one).getOrThrow().guests().size() == 1, "Osada sa po uložení zmenila");
        var two = Site.CODEC.encodeStart(ops, farm).getOrThrow();
        Site back = Site.CODEC.parse(ops, two).getOrThrow();
        h.assertTrue(two.equals(Site.CODEC.encodeStart(ops, back).getOrThrow()) && back.workplace().zones.getFirst().cursor == 17 && back.workplace().wanted == 2, "Pracovisko sa po uložení zmenilo");
        var three = Citizen.CODEC.encodeStart(ops, c).getOrThrow();
        Citizen man = Citizen.CODEC.parse(ops, three).getOrThrow();
        h.assertTrue(three.equals(Citizen.CODEC.encodeStart(ops, man).getOrThrow()) && farm.id().equals(man.work()) && man.skill(Job.FARMER) == 42 && man.chosen() && man.hungryDays() == 2, "Obyvateľ sa po uložení zmenil");
        done(h, s);
    }

    // ------------------------------------------------------------------ záťaž

    /** Tisíc obyvateľov so štyridsiatimi deviatimi pracoviskami: priemerná sekunda, denná dávka a prehľad pre obrazovku. */
    private static void thousand(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, new BlockPos(2_000_000 + 1000 * next++, 64, 2_000_000), 200, player.getUUID(), 1000, 1200);
        for (int i = 0; i < 12; i++) {
            Site farm = place(h, s, Blueprint.Kind.FARM);
            for (int k = 0; k < 4; k++) zone(farm, k == 3 ? ZoneUse.POTATO : ZoneUse.WHEAT, s.center().offset(-190 + i * 33 % 330, 0, -190 + k * 33), 32, 32).cells = 1024;
        }
        for (int i = 0; i < 4; i++) {
            Zone z = zone(place(h, s, Blueprint.Kind.FORESTER), ZoneUse.OAK, s.center().offset(i * 33, 0, 100), 32, 32);
            for (int k = 0; k < 64; k++) z.trees.add(new Zone.Tree(s.center().offset(i * 33 + k % 8 * 4, 0, 100 + k / 8 * 4), k * 1000, 0));
        }
        for (int i = 0; i < 6; i++) place(h, s, Blueprint.Kind.KITCHEN);
        for (int i = 0; i < 40; i++) place(h, s, Blueprint.Kind.LARGE_HOUSE);
        for (int i = 0; i < 3; i++) place(h, s, i == 0 ? Blueprint.Kind.TAVERN : Blueprint.Kind.BREWERY);
        for (Blueprint.Kind k : Blueprint.Kind.values()) if (k.workshop() || k == Blueprint.Kind.WAREHOUSE) for (int i = 0; i < 4; i++) place(h, s, k);
        store(s, Items.BREAD, 30_000);
        store(s, Items.OAK_LOG, 500);
        long day = CivilizationService.day(h.getLevel().getServer()) + 1;
        for (int i = 0; i < 300; i++) WorkService.second(h.getLevel(), s, i * 20, i * 20L);
        long worst = 0, start = System.nanoTime();
        for (int i = 0; i < SECONDS; i++) {
            long a = System.nanoTime();
            WorkService.second(h.getLevel(), s, i * 20, i * 20L);
            CivilizationService.ensureBodies(h.getLevel(), s);
            worst = Math.max(worst, System.nanoTime() - a);
        }
        double second = (System.nanoTime() - start) / 1e6 / SECONDS;
        start = System.nanoTime();
        for (int i = 0; i < 10; i++) CivilizationService.runDay(h.getLevel(), s, day + i);
        double daily = (System.nanoTime() - start) / 1e6 / 10;
        CivMenu m = new CivMenu(1, player.getInventory(), s.id(), Place.CHRONICLE, null);
        start = System.nanoTime();
        CivSnapshot snap = null;
        for (int i = 0; i < 20; i++) snap = m.buildSnapshot(player);
        double view = (System.nanoTime() - start) / 1e6 / 20;
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        RealmsCivilization.LOGGER.info("[c3] 1000 obyvateľov, {} budov: sekunda priemer {} ms, najhoršia {} ms, denná dávka {} ms, prehľad {} ms a {} kB",
                state(h).sitesOf(s.id()).size(), String.format("%.3f", second), String.format("%.2f", worst / 1e6), String.format("%.2f", daily), String.format("%.2f", view), buf.readableBytes() / 1024);
        h.assertTrue(CivSnapshot.STREAM_CODEC.decode(buf).citizens().size() == 1000, "Prehľad neprešiel sieťou celý");
        h.assertTrue(second < 5 && daily < 50, "Osada je pomalá: sekunda " + second + " ms, deň " + daily + " ms");
        done(h, s);
    }

    /** Postavy: pri 300 obyvateľoch stojí vo svete najviac nastavený počet a po odchode hráča zmiznú. */
    private static void bodies(GameTestHelper h) {
        ground(h, 40);
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(20, 2, 20));
        h.setBlock(20, 2, 20, Blocks.STONE);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(center.getX() + 3, center.getY(), center.getZ());
        Settlement s = town(h, center, 18, player.getUUID(), 300, 0);
        for (int i = 0; i < 100; i++) CivilizationService.ensureBodies(level, s);
        int max = CivilizationConfig.maxBodies(), n = 0;
        List<Citizen> people = new ArrayList<>(state(h).citizensOf(s));
        for (Citizen c : people) if (c.body() != null && level.getEntity(c.body()) != null) n++;
        h.assertTrue(n == max, "Postáv má byť " + max + ", je " + n);
        player.setPos(center.getX() + 3000, center.getY(), center.getZ());
        CivilizationService.ensureBodies(level, s);
        int left = level.getEntities(CivContent.CITIZEN.get(), e -> s.id().equals(e.settlementId())).size();
        // V teste sú aj iní hráči; ďalej než dosah však nestojí nikto, preto ostanú len zakladatelia.
        boolean near = level.players().stream().anyMatch(p -> p.blockPosition().distSqr(center) < 100 * 100);
        h.assertTrue(near || left == 2, "Po odchode hráča ostalo " + left + " postáv");
        done(h, s);
    }
}

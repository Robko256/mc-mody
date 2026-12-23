package sk.realms.civilization.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.WarehouseBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.menu.TownHallMenu;
import sk.realms.civilization.net.TownHallSnapshot;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * GameTesty Civilization (míľnik C1). Inštancie v data/realms_civilization/test_instance/.
 * Každý test si založí vlastnú malú osadu (polomer 4) a na konci ju odstráni.
 */
public final class CivGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsCivilization.MODID);
    static final int R = 4;

    static {
        TESTS.register("civ_found_settlement", () -> CivGameTests::foundSettlement);
        TESTS.register("civ_beds_housing", () -> CivGameTests::bedsHousing);
        TESTS.register("civ_food_migration", () -> CivGameTests::foodMigration);
        TESTS.register("civ_bodies_no_duplicates", () -> CivGameTests::bodiesNoDuplicates);
        TESTS.register("civ_town_hall_menu", () -> CivGameTests::townHallMenu);
        TESTS.register("civ_town_hall_relink", () -> CivGameTests::townHallRelink);
        TESTS.register("civ_save_reload", () -> CivGameTests::saveReload);
        TESTS.register("civ_sleep_in_bed", () -> CivGameTests::sleepInBed);
        TESTS.register("civ_player_bed", () -> CivGameTests::playerBed);
        TESTS.register("civ_stock_cache", () -> CivGameTests::stockCache);
        TESTS.register("civ_new_player_path", () -> CivGameTests::newPlayerPath);
    }

    private CivGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    // ------------------------------------------------------------------ pomocné

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(R, 1, R));
        player.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        return player;
    }

    private static CivilizationState state(GameTestHelper helper) {
        return CivilizationService.state(helper.getLevel().getServer());
    }

    /** Kamenná podlaha 9×9, radnica v strede (relatívne 4,1,4) a založená osada. */
    private static Settlement found(GameTestHelper helper, ServerPlayer player) {
        for (int x = 0; x <= 2 * R; x++) for (int z = 0; z <= 2 * R; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        helper.setBlock(R, 1, R, CivContent.TOWN_HALL.get());
        return CivilizationService.found(player, helper.absolutePos(new BlockPos(R, 1, R)), R);
    }

    private static void cleanup(GameTestHelper helper, Settlement s) {
        CivilizationService.removeSettlement(helper.getLevel(), s);
    }

    private static void bed(GameTestHelper helper, int x, int z) {
        BlockState foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT);
        helper.setBlock(x, 1, z, foot);
        helper.setBlock(x, 1, z - 1, foot.setValue(BedBlock.PART, BedPart.HEAD));
    }

    private static WarehouseBlockEntity warehouse(GameTestHelper helper, int x, int z) {
        helper.setBlock(x, 1, z, CivContent.WAREHOUSE.get());
        return (WarehouseBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(x, 1, z)));
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack st : player.getInventory().getNonEquipmentItems()) if (st.is(item)) n += st.getCount();
        return n;
    }

    // ------------------------------------------------------------------ testy

    /** Založenie: dvaja zakladatelia (pár s rovnakým priezviskom), telá vo svete, kronika, druhá osada odmietnutá. */
    static void foundSettlement(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        List<Citizen> citizens = state(helper).citizensOf(s);
        helper.assertTrue(citizens.size() == 2, "Osada nemá dvoch zakladateľov: " + citizens.size());
        helper.assertTrue(citizens.stream().allMatch(c -> c.role() == Role.FOUNDER), "Zakladatelia nemajú rolu zakladateľa");
        helper.assertTrue(citizens.get(0).female() != citizens.get(1).female(), "Zakladatelia nie sú muž a žena");
        Citizen man = citizens.get(0).female() ? citizens.get(1) : citizens.get(0);
        Citizen woman = citizens.get(0).female() ? citizens.get(0) : citizens.get(1);
        helper.assertTrue(woman.lastName().startsWith(man.lastName().substring(0, Math.max(1, man.lastName().length() - 1))), "Zakladatelia nemajú spoločné priezvisko");
        for (Citizen c : citizens) {
            Entity body = helper.getLevel().getEntity(c.body());
            helper.assertTrue(body instanceof CitizenEntity ce && c.id().equals(ce.citizenId()), "Obyvateľ nemá telo vo svete");
            helper.assertTrue(c.age(helper.getLevel().getGameTime()) >= 18, "Zakladateľ je dieťa");
        }
        helper.assertTrue(count(player, CivContent.CHRONICLE.get()) == 1, "Zakladateľ nedostal kroniku");
        helper.assertTrue(CivilizationService.placementProblem(player, helper.absolutePos(new BlockPos(1, 1, 1)), R) != null, "Druhá radnica toho istého hráča prešla");
        ServerPlayer other = player(helper);
        helper.assertTrue("realms_civilization.found.too_close".equals(CivilizationService.placementProblem(other, helper.absolutePos(new BlockPos(R + 3, 1, R)), R)),
                "Cudzia osada v prekrývajúcom sa území prešla");
        helper.assertTrue(state(helper).at(helper.absolutePos(new BlockPos(2 * R, 1, 2 * R))).map(x -> x.id().equals(s.id())).orElse(false), "Roh územia nepatrí osade");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Bývanie: postele v území sa započítajú, mimo územia nie; po rozbití postele obyvateľ prejde na voľnú. */
    static void bedsHousing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        CivilizationService.rescan(level, s);
        List<Citizen> citizens = state(helper).citizensOf(s);
        helper.assertTrue(s.beds().isEmpty() && citizens.stream().allMatch(c -> c.home() == null), "Bez postelí nemá nikto domov");
        bed(helper, 1, 2);
        bed(helper, 7, 2);
        bed(helper, 7, 8);
        CivilizationService.rescan(level, s);
        helper.assertTrue(s.beds().size() == 3, "Počet postelí v území nesedí: " + s.beds().size());
        helper.assertTrue(citizens.stream().allMatch(c -> c.home() != null), "Zakladatelia nedostali postele");
        helper.assertTrue(!citizens.get(0).home().equals(citizens.get(1).home()), "Dvaja obyvatelia na jednej posteli");
        BlockPos lost = citizens.get(0).home();
        level.removeBlock(lost, false);
        level.removeBlock(lost.south(), false);
        CivilizationService.rescan(level, s);
        helper.assertTrue(s.beds().size() == 2 && citizens.get(0).home() != null && !citizens.get(0).home().equals(lost), "Obyvateľ neprešiel na voľnú posteľ");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Jedlo zo skladu a príchod: zje sa denná dávka, s posteľou a zásobou príde prisťahovalec, raz za deň. */
    static void foodMigration(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        long day = CivilizationService.day(level.getServer()) + 1;
        // Bez skladu a postelí nikto nepríde a zakladatelia sú hladní.
        CivilizationService.runDay(level, s, day);
        helper.assertTrue(state(helper).citizensOf(s).stream().allMatch(Citizen::hungry), "Bez jedla nie sú zakladatelia hladní");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Prisťahovalec prišiel bez postele a skladu");

        bed(helper, 1, 2);
        bed(helper, 3, 2);
        bed(helper, 7, 2);
        WarehouseBlockEntity wh = warehouse(helper, 6, 6);
        wh.setItem(0, new ItemStack(Items.BREAD, 10));
        CivilizationService.rescan(level, s);
        CivilizationService.runDay(level, s, day + 1);
        // 2 × 6 výživy = 12 → 3 chleby (15); zostane 7 chlebov = 35 ≥ 3 × 6 × 2 = 36? nie → nikto nepríde.
        helper.assertTrue(wh.getItem(0).getCount() == 7, "Zjedlo sa zlé množstvo chleba: " + wh.getItem(0).getCount());
        helper.assertTrue(state(helper).citizensOf(s).stream().noneMatch(Citizen::hungry), "Najedení obyvatelia sú hladní");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Prisťahovalec prišiel bez dostatku jedla");

        wh.setItem(1, new ItemStack(Items.COOKED_BEEF, 10));
        CivilizationService.runDay(level, s, day + 2);
        List<Citizen> now = state(helper).citizensOf(s);
        helper.assertTrue(now.size() == 3 && now.get(2).role() == Role.SETTLER, "Prisťahovalec neprišiel");
        helper.assertTrue(now.stream().allMatch(c -> c.home() != null), "Prisťahovalec nedostal posteľ");
        helper.assertTrue(level.getEntity(now.get(2).body()) instanceof CitizenEntity, "Prisťahovalec nemá telo");
        helper.assertTrue(Migration.decide(s, 3, CivilizationService.foodInStock(level, s), day + 2, 6, 2, 200) == Migration.Status.ALREADY_TODAY
                        || Migration.decide(s, 3, CivilizationService.foodInStock(level, s), day + 2, 6, 2, 200) == Migration.Status.NO_FREE_BED,
                "Druhý príchod v ten istý deň nie je zablokovaný");
        s.setMigrationOpen(false);
        bed(helper, 1, 7);
        CivilizationService.rescan(level, s);
        CivilizationService.runDay(level, s, day + 3);
        helper.assertTrue(state(helper).citizensOf(s).size() == 3, "Prisťahovalec prišiel pri zatvorenom príchode");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Jeden obyvateľ = jedno telo: cudzie/duplicitné telo sa do sveta nedostane, zaniknuté telo sa obnoví. */
    static void bodiesNoDuplicates(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        Citizen c = state(helper).citizensOf(s).get(0);
        CitizenEntity copy = CivContent.CITIZEN.get().create(level, EntitySpawnReason.EVENT);
        copy.bind(c, s);
        copy.snapTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(copy);
        helper.assertTrue(level.getEntity(copy.getUUID()) == null, "Duplicitné telo obyvateľa vzniklo");
        Entity body = level.getEntity(c.body());
        helper.assertTrue(body != null && body.hurtServer(level, level.damageSources().generic(), 1000F) == false && body.isAlive(), "Obyvateľ sa dá zabiť bežným útokom");
        java.util.UUID old = c.body();
        body.discard();
        helper.assertTrue(c.body() == null, "Zaniknuté telo ostalo zapísané");
        CivilizationService.ensureBodies(level, s);
        helper.assertTrue(c.body() != null && !c.body().equals(old) && level.getEntity(c.body()) instanceof CitizenEntity, "Telo sa neobnovilo");
        long bodies = level.getEntities(CivContent.CITIZEN.get(), e -> c.id().equals(e.citizenId())).size();
        helper.assertTrue(bodies == 1, "Obyvateľ má " + bodies + " tiel");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Posteľ, v ktorej má hráč bod oživenia, nedostane obyvateľ; po zrušení bodu sa vráti do bývania. */
    static void playerBed(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        bed(helper, 1, 2);
        bed(helper, 3, 2);
        BlockPos mine = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setRespawnPosition(new ServerPlayer.RespawnConfig(net.minecraft.world.level.storage.LevelData.RespawnData.of(level.dimension(), mine, 0F, 0F), false), false);
        CivilizationService.rescan(level, s);
        helper.assertTrue(!s.beds().contains(mine), "Posteľ hráča sa počíta do bývania obyvateľov");
        helper.assertTrue(s.beds().size() == 1, "Lôžok má byť 1, je " + s.beds().size());
        helper.assertTrue(state(helper).citizensOf(s).stream().noneMatch(c -> mine.equals(c.home())), "Obyvateľ dostal posteľ hráča");
        player.setRespawnPosition(null, false);
        CivilizationService.rescan(level, s);
        helper.assertTrue(s.beds().size() == 2, "Po zrušení bodu oživenia majú byť 2 lôžka, je " + s.beds().size());
        cleanup(helper, s);
        helper.succeed();
    }

    /** Posledný známy stav skladu sa zapamätá a prežije uloženie (kronika ďaleko od osady). */
    static void stockCache(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        WarehouseBlockEntity w = warehouse(helper, 2, 6);
        w.setItem(0, new ItemStack(Items.BREAD, 10));
        CivilizationService.rescan(level, s);
        Settlement.StockCache cache = CivilizationService.stockState(level, s);
        helper.assertTrue(cache.food() == 50 && cache.slotsUsed() == 1 && cache.slotsTotal() == 54 && cache.stock().size() == 1, "Stav skladu nesedí: " + cache);
        var json = Settlement.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, s).getOrThrow();
        Settlement back = Settlement.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
        helper.assertTrue(back.stockCache().equals(cache), "Posledný známy stav skladu sa neuložil");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cesta nového hráča: recepty existujú, radnicu položí ako predmet, osada vznikne, druhú radnicu hra odmietne. */
    static void newPlayerPath(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        for (String id : new String[]{"town_hall", "warehouse", "chronicle"}) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("realms_civilization", id));
            helper.assertTrue(recipes.byKey(key).isPresent(), "Chýba recept " + id);
            var adv = level.getServer().getAdvancements().get(net.minecraft.resources.Identifier.fromNamespaceAndPath("realms_civilization", "recipes/" + id));
            helper.assertTrue(adv != null, "Recept " + id + " sa hráčovi neodomkne (chýba advancement)");
        }
        for (int x = 0; x <= 2 * R; x++) for (int z = 0; z <= 2 * R; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        BlockPos floor = helper.absolutePos(new BlockPos(R, 0, R));
        player.setPos(floor.getX() + 2.5, floor.getY() + 1, floor.getZ() + 0.5);
        ItemStack hall = new ItemStack(CivContent.TOWN_HALL_ITEM.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, hall);
        var hit = new net.minecraft.world.phys.BlockHitResult(floor.getCenter().add(0, 0.5, 0), Direction.UP, floor, false);
        // Testy bežia vedľa seba: počas položenia má územie testovací polomer, aby nezasiahlo susedné testy.
        int radius = sk.realms.civilization.config.CivilizationConfig.TERRITORY_RADIUS.get();
        sk.realms.civilization.config.CivilizationConfig.TERRITORY_RADIUS.set(8);
        net.minecraft.world.InteractionResult result;
        try {
            result = hall.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        } finally {
            sk.realms.civilization.config.CivilizationConfig.TERRITORY_RADIUS.set(radius);
        }
        helper.assertTrue(result.consumesAction(), "Radnica sa nedala položiť: " + result);
        helper.assertTrue(level.getBlockState(floor.above()).is(CivContent.TOWN_HALL.get()), "Radnica po položení zmizla");
        Settlement s = state(helper).ownedBy(player.getUUID()).orElse(null);
        helper.assertTrue(s != null && s.center().equals(floor.above()), "Položením radnice nevznikla osada");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Neprišli dvaja zakladatelia");
        helper.assertTrue(count(player, CivContent.CHRONICLE.get()) == 1, "Hráč nedostal kroniku");
        helper.assertTrue(s.townHall(), "Osada po položení radnice nemá radnicu");
        helper.assertTrue(CivilizationService.placementProblem(player, floor.above().east(3), s.radius()) != null, "Druhá radnica toho istého hráča prešla");
        level.setBlock(floor.above(), Blocks.AIR.defaultBlockState(), 3);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Spiaci obyvateľ ostane ležať vo vlastnej posteli (AI ho počas spánku nesmie posúvať). */
    static void sleepInBed(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        helper.setTime(18000);
        bed(helper, 1, 2);
        CivilizationService.rescan(level, s);
        Citizen c = state(helper).citizensOf(s).stream().filter(x -> x.home() != null).findFirst().orElseThrow();
        CitizenEntity body = (CitizenEntity) level.getEntity(c.body());
        body.startSleeping(c.home());
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(body.isSleeping(), "Obyvateľ sa v noci zobudil");
            double d = body.position().distanceTo(c.home().getCenter());
            helper.assertTrue(d < 1.0, "Spiaci obyvateľ sa posunul od postele o " + d);
            cleanup(helper, s);
            helper.succeed();
        });
    }

    /** Prehľad osady: čísla pre vlastníka, prepnutie príchodu a premenovanie len vlastníkom. */
    static void townHallMenu(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        bed(helper, 1, 2);
        warehouse(helper, 6, 6).setItem(0, new ItemStack(Items.BREAD, 4));
        CivilizationService.rescan(helper.getLevel(), s);
        TownHallMenu menu = new TownHallMenu(1, player.getInventory(), s.id(), helper.absolutePos(new BlockPos(R, 1, R)));
        TownHallSnapshot snap = menu.buildSnapshot(player);
        helper.assertTrue(snap.owner() && snap.population() == 2 && snap.beds() == 1 && snap.homeless() == 1, "Čísla prehľadu nesedia");
        helper.assertTrue(snap.food() == 20 && snap.foodDaysTenths() == 16, "Jedlo v prehľade nesedí: " + snap.food() + " / " + snap.foodDaysTenths());
        helper.assertTrue(snap.stock().size() == 1 && snap.stock().get(0).count() == 4, "Zásoby v prehľade nesedia");
        helper.assertTrue(snap.problems().stream().anyMatch(p -> p.problem() == sk.realms.civilization.core.Problem.HOMELESS.ordinal() && p.value() == 1), "Chýba problém „bez postele“");
        helper.assertTrue(menu.clickMenuButton(player, TownHallMenu.BUTTON_TOGGLE_MIGRATION) && !s.migrationOpen(), "Vlastník nezatvoril príchod");
        menu.rename(player, "  Nové Mesto§c  ");
        helper.assertTrue("Nové Mesto".equals(s.name()), "Meno osady nie je očistené: " + s.name());
        ServerPlayer other = player(helper);
        TownHallMenu foreign = new TownHallMenu(2, other.getInventory(), s.id(), helper.absolutePos(new BlockPos(R, 1, R)));
        helper.assertTrue(!foreign.clickMenuButton(other, TownHallMenu.BUTTON_TOGGLE_MIGRATION) && !s.migrationOpen(), "Cudzí hráč prepol príchod");
        foreign.rename(other, "Cudzie");
        helper.assertTrue(!foreign.buildSnapshot(other).owner() && "Nové Mesto".equals(s.name()), "Cudzí hráč premenoval osadu");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Rozbitá radnica: osada ostane, nová radnica v území ju znova napojí; cudzí hráč ju rozbiť nesmie. */
    static void townHallRelink(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        BlockPos hall = helper.absolutePos(new BlockPos(R, 1, R));
        helper.assertTrue(!CivilizationService.mayBreak(player(helper), hall), "Cudzí hráč smie rozbiť radnicu");
        helper.assertTrue(CivilizationService.mayBreak(player, hall), "Vlastník nesmie rozbiť radnicu");
        helper.getLevel().destroyBlock(hall, false);
        helper.assertTrue(!s.townHall() && state(helper).settlement(s.id()) != null, "Po rozbití radnice osada zanikla alebo má radnicu");
        BlockPos moved = helper.absolutePos(new BlockPos(R + 1, 1, R));
        helper.assertTrue(CivilizationService.placementProblem(player, moved, R) == null, "Novú radnicu v území nemožno položiť");
        CivilizationService.townHallPlaced(player, moved);
        helper.assertTrue(s.townHall() && s.center().equals(moved), "Osada sa nenapojila na novú radnicu");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Pri presune radnice sa zmenil počet obyvateľov");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Uloženie na disk a nové načítanie: osada, obyvatelia, domovy a telá. */
    static void saveReload(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        bed(helper, 1, 2);
        warehouse(helper, 6, 6);
        CivilizationService.rescan(helper.getLevel(), s);
        s.setName("Lipová");
        MinecraftServer server = helper.getLevel().getServer();
        CivSavedData.get(server).setDirty();
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            CivSavedData loaded = fresh.get(CivSavedData.TYPE);
            helper.assertTrue(loaded != null, "Dáta civilizácie sa neuložili");
            Settlement r = loaded.state().settlement(s.id());
            helper.assertTrue(r != null && "Lipová".equals(r.name()) && r.center().equals(s.center()) && r.radius() == R, "Osada po načítaní nesedí");
            helper.assertTrue(r.beds().equals(s.beds()) && r.warehouses().equals(s.warehouses()), "Postele a sklady po načítaní nesedia");
            List<Citizen> a = state(helper).citizensOf(s);
            List<Citizen> b = loaded.state().citizensOf(r);
            helper.assertTrue(a.size() == b.size(), "Počet obyvateľov po načítaní nesedí");
            for (int i = 0; i < a.size(); i++) {
                Citizen x = a.get(i), y = b.get(i);
                helper.assertTrue(x.id().equals(y.id()) && x.fullName().equals(y.fullName()) && x.skin() == y.skin()
                        && java.util.Objects.equals(x.home(), y.home()) && java.util.Objects.equals(x.body(), y.body())
                        && x.age(1_000_000) == y.age(1_000_000), "Obyvateľ " + x.fullName() + " po načítaní nesedí");
            }
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        cleanup(helper, s);
        helper.succeed();
    }
}

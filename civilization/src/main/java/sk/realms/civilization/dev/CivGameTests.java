package sk.realms.civilization.dev;

import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.item.ItemStackTemplate;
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
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.ShelfBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.BirdEntity;
import sk.realms.civilization.world.BirdService;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * GameTesty Civilization (míľniky C1 a C2). Inštancie v data/realms_civilization/test_instance/.
 * Každý test si založí vlastnú malú osadu (polomer 4) a na konci ju odstráni.
 */
public final class CivGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsCivilization.MODID);
    static final int R = 4;

    static {
        TESTS.register("civ_found_settlement", () -> WorkGameTests.loud(CivGameTests::foundSettlement));
        TESTS.register("civ_hall_refused", () -> WorkGameTests.loud(CivGameTests::hallRefused));
        TESTS.register("civ_seat", () -> WorkGameTests.loud(CivGameTests::seat));
        TESTS.register("civ_beds_housing", () -> WorkGameTests.loud(CivGameTests::bedsHousing));
        TESTS.register("civ_food_migration", () -> WorkGameTests.loud(CivGameTests::foodMigration));
        TESTS.register("civ_bodies_no_duplicates", () -> WorkGameTests.loud(CivGameTests::bodiesNoDuplicates));
        TESTS.register("civ_people_can_be_killed", () -> WorkGameTests.loud(CivGameTests::peopleCanBeKilled));
        TESTS.register("civ_town_hall_menu", () -> WorkGameTests.loud(CivGameTests::townHallMenu));
        TESTS.register("civ_hall_survives_blast", () -> WorkGameTests.loud(CivGameTests::hallSurvivesBlast));
        TESTS.register("civ_citizen_card", () -> WorkGameTests.loud(CivGameTests::citizenCard));
        TESTS.register("civ_creative_tabs", () -> WorkGameTests.loud(CivGameTests::creativeTabs));
        TESTS.register("civ_town_hall_relink", () -> WorkGameTests.loud(CivGameTests::townHallRelink));
        TESTS.register("civ_save_reload", () -> WorkGameTests.loud(CivGameTests::saveReload));
        TESTS.register("civ_sleep_in_bed", () -> WorkGameTests.loud(CivGameTests::sleepInBed));
        TESTS.register("civ_blackboard", () -> WorkGameTests.loud(CivGameTests::blackboard));
        TESTS.register("civ_birds", () -> WorkGameTests.loud(CivGameTests::birds));
        TESTS.register("civ_player_bed", () -> WorkGameTests.loud(CivGameTests::playerBed));
        TESTS.register("civ_stock_ledger", () -> WorkGameTests.loud(CivGameTests::stockLedger));
        TESTS.register("civ_build_and_raze", () -> WorkGameTests.loud(CivGameTests::buildAndRaze));
        TESTS.register("civ_build_missing_material", () -> WorkGameTests.loud(CivGameTests::buildMissingMaterial));
        TESTS.register("civ_build_placement", () -> WorkGameTests.loud(CivGameTests::buildPlacement));
        TESTS.register("civ_roads", () -> WorkGameTests.loud(RoadGameTests::roads));
        TESTS.register("civ_road_shaping", () -> WorkGameTests.loud(RoadGameTests::shaping));
        TESTS.register("civ_infra", () -> WorkGameTests.loud(RoadGameTests::infra));
        TESTS.register("civ_infra_light", () -> WorkGameTests.loud(RoadGameTests::light));
        TESTS.register("civ_road_crew", () -> WorkGameTests.loud(RoadGameTests::crew));
        TESTS.register("civ_build_crew", () -> WorkGameTests.loud(CivGameTests::buildCrew));
        TESTS.register("civ_build_every_plan", () -> WorkGameTests.loud(CivGameTests::buildEveryPlan));
        FamilyGameTests.add(TESTS);
        TESTS.register("civ_mind", () -> WorkGameTests.loud(CivGameTests::mind));
        TESTS.register("civ_new_player_path", () -> WorkGameTests.loud(CivGameTests::newPlayerPath));
        MoneyGameTests.add(TESTS);
        DenGameTests.add(TESTS);
        RingGameTests.add(TESTS);
        RealmGameTests.add(TESTS);
        HookGameTests.add(TESTS);
        TownGameTests.add(TESTS);
        WorkGameTests.add(TESTS);
        CraftGameTests.add(TESTS);
        LawGameTests.add(TESTS);
        LivesGameTests.add(TESTS);
        TownStartGameTests.add(TESTS);
    }

    private CivGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    // ------------------------------------------------------------------ pomocné

    static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(R, 1, R));
        player.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        return player;
    }

    static CivilizationState state(GameTestHelper helper) {
        return CivilizationService.state(helper.getLevel().getServer());
    }

    /** Kamenná podlaha 9×9, radnica v strede (relatívne 4,1,4) a založená osada. */
    private static Settlement found(GameTestHelper helper, ServerPlayer player) {
        for (int x = 0; x <= 2 * R; x++) for (int z = 0; z <= 2 * R; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        helper.setBlock(R, 1, R, CivContent.TOWN_HALL.get());
        return CivilizationService.found(player, helper.absolutePos(new BlockPos(R, 1, R)), R);
    }

    static void cleanup(GameTestHelper helper, Settlement s) {
        CivilizationService.removeSettlement(helper.getLevel(), s);
    }

    private static void bed(GameTestHelper helper, int x, int z) {
        BlockState foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT);
        helper.setBlock(x, 1, z, foot);
        helper.setBlock(x, 1, z - 1, foot.setValue(BedBlock.PART, BedPart.HEAD));
    }

    private static void warehouse(GameTestHelper helper, int x, int z) {
        helper.setBlock(x, 1, z, CivContent.WAREHOUSE.get());
    }

    private static void store(Settlement s, net.minecraft.world.item.Item item, int count) {
        s.stock().add(new ItemStackTemplate(item), count, Stock.Reason.PLAYER, 0);
    }

    private static long stored(Settlement s, net.minecraft.world.item.Item item) {
        return s.stock().count(new ItemStackTemplate(item));
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack st : player.getInventory().getNonEquipmentItems()) if (st.is(item)) n += st.getCount();
        return n;
    }

    // ------------------------------------------------------------------ testy

    /** Obyvateľ má myseľ: hlad cíti a pamätá si, vnútený smútok zníži výkon aj spokojnosť, smrť zasiahne partnera. */
    static void mind(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        var server = helper.getLevel().getServer();
        Citizen a = state(helper).citizensOf(s).get(0), b = state(helper).citizensOf(s).get(1);
        helper.assertTrue(sk.realms.economy.mind.Folk.find(server, a.id()).name().equals(a.fullName()), "obyvateľ je v adresári ľudí");
        long day = CivilizationService.day(server);
        CivilizationService.runDay(helper.getLevel(), s, day + 1);
        long now = sk.realms.economy.mind.Minds.day(server);
        helper.assertTrue(sk.realms.economy.mind.Minds.of(server, a.id()).level(sk.realms.economy.mind.Emotion.FEAR, now) > 0, "bez jedla má strach");
        helper.assertTrue(sk.realms.economy.mind.Minds.of(server, a.id()).memories.stream().anyMatch(m -> m.key.endsWith("hunger")), "hlad si pamätá");
        a.setHungry(false);
        a.sick = 0;
        sk.realms.economy.mind.Minds.impose(server, a.id(), sk.realms.economy.mind.Emotion.AMBITION, 0, "", "", -1);
        int calm = a.output();
        sk.realms.economy.mind.Minds.impose(server, a.id(), sk.realms.economy.mind.Emotion.SADNESS, 100, "", "", -1);
        helper.assertTrue(a.output() < calm, "vnútený smútok hneď zníži výkon: " + calm + " → " + a.output());
        CivilizationService.runDay(helper.getLevel(), s, day + 2);
        helper.assertTrue(a.why.stream().anyMatch(m -> m.reason() == sk.realms.civilization.core.Mood.Reason.HEART && m.value() <= -15), "a pokazí spokojnosť");
        sk.realms.civilization.world.FamilyService.devDie(helper.getLevel(), s, b);
        helper.assertTrue(sk.realms.economy.mind.Minds.of(server, a.id()).memories.stream().anyMatch(m -> m.key.endsWith("loss") && m.who.equals(b.fullName())), "smrť partnera si pamätá");
        helper.assertTrue(sk.realms.economy.mind.Folk.find(server, b.id()) == null, "mŕtvy v adresári nie je");
        cleanup(helper, s);
        helper.succeed();
    }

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
        // Cudzie priezviská (Moreau) sa neprechyľujú.
        helper.assertTrue(woman.lastName().equals(man.lastName()) || woman.lastName().equals(sk.realms.economy.people.Surnames.feminine(man.lastName())), "Zakladatelia nemajú spoločné priezvisko: " + man.lastName() + ", " + woman.lastName());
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
    /** Keď položenie radnice zruší iná ochrana, dnes založená osada zanikne a nezostane sídlo bez radnice. */
    static void hallRefused(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int x = 0; x <= 2 * R; x++) for (int z = 0; z <= 2 * R; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        BlockPos hall = helper.absolutePos(new BlockPos(R, 1, R));
        helper.setBlock(R, 1, R, CivContent.TOWN_HALL.get());
        Settlement s = CivilizationService.found(player, hall, R);
        helper.setBlock(R, 1, R, Blocks.AIR);
        CivilizationService.townHallRefused(player, hall);
        boolean gone = !state(helper).realm(player.getUUID()).contains(s);
        if (!gone) cleanup(helper, s);
        helper.assertTrue(gone, "Po zrušenom položení osada nesmie ostať");
        helper.succeed();
    }

    /** Na schod v osade si hráč sadne prázdnou rukou; obrátený schod a schod s blokom nad sebou stoličkou nie sú. */
    static void seat(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        helper.setBlock(2, 1, 2, Blocks.OAK_STAIRS);
        helper.setBlock(6, 1, 2, Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        helper.setBlock(6, 1, 6, Blocks.OAK_STAIRS);
        helper.setBlock(6, 2, 6, Blocks.STONE);
        BlockPos chair = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.assertTrue(sk.realms.civilization.world.Seats.seat(level, chair), "Schod v osade je stolička");
        // Zariadenie stavieb: truhlice a sudy sú sklad (v krčme výčap), knihy otvoria knihu sídla, ostatné ostáva obyčajným blokom.
        var kind = sk.realms.civilization.build.Blueprint.Kind.WAREHOUSE;
        helper.assertTrue(sk.realms.civilization.world.Furnishings.of(net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState(), kind) == sk.realms.civilization.world.Furnishings.Use.STORE
                && sk.realms.civilization.world.Furnishings.of(net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), sk.realms.civilization.build.Blueprint.Kind.TAVERN) == sk.realms.civilization.world.Furnishings.Use.TAVERN
                && sk.realms.civilization.world.Furnishings.of(net.minecraft.world.level.block.Blocks.BOOKSHELF.defaultBlockState(), kind) == sk.realms.civilization.world.Furnishings.Use.BOOK
                && sk.realms.civilization.world.Furnishings.of(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), kind) == null, "Zariadenie stavieb nesedí");
        helper.assertTrue(!sk.realms.civilization.world.Seats.seat(level, helper.absolutePos(new BlockPos(6, 1, 2))), "Obrátený schod nie je stolička");
        helper.assertTrue(!sk.realms.civilization.world.Seats.seat(level, helper.absolutePos(new BlockPos(6, 1, 6))), "Schod pod blokom nie je stolička");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // Sud v hotovej stavbe otvorí vlastníkovi sklad osady; v podrepe a v rozostavanej stavbe ostáva sudom.
        Site hut = new Site(java.util.UUID.randomUUID(), s.id(), Blueprint.of(sk.realms.civilization.core.Focus.TRADE, Blueprint.Kind.WAREHOUSE).id(), helper.absolutePos(new BlockPos(4, 1, 4)), Direction.SOUTH);
        state(helper).sites().add(hut);
        BlockPos barrel = hut.box().isInside(hut.origin()) ? hut.origin() : new BlockPos(hut.box().minX(), hut.box().minY(), hut.box().minZ());
        var before = level.getBlockState(barrel);
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        boolean early = sk.realms.civilization.world.Furnishings.use(player, barrel);
        hut.setState(Site.State.DONE);
        player.setShiftKeyDown(true);
        boolean crouched = sk.realms.civilization.world.Furnishings.use(player, barrel);
        player.setShiftKeyDown(false);
        boolean clicked = sk.realms.civilization.world.Furnishings.use(player, barrel);
        boolean opened = clicked && player.containerMenu instanceof sk.realms.civilization.menu.CivMenu;
        String why = "klik " + clicked + ", okno " + player.containerMenu.getClass().getSimpleName() + ", sídlo " + state(helper).at(barrel).isPresent() + ", stavba " + (sk.realms.civilization.build.BuildSite.siteAt(state(helper), s, barrel) == hut) + ", druh " + hut.kind() + ", ruka " + player.getMainHandItem();
        player.closeContainer();
        level.setBlockAndUpdate(barrel, before);
        state(helper).sites().remove(hut);
        helper.assertTrue(!early && !crouched && opened, "Sud v stavbe: rozostavaná " + early + ", podrep " + crouched + ", otvorený sklad " + opened + " (" + why + ")");
        boolean used = sk.realms.civilization.world.Seats.use(player, chair);
        helper.assertTrue(used && player.isPassenger(), "Hráč si sadne: klik " + used + ", ruka " + player.getMainHandItem() + ", podrep " + player.isShiftKeyDown() + ", sedí " + player.isPassenger());
        player.stopRiding();
        cleanup(helper, s);
        helper.assertTrue(!sk.realms.civilization.world.Seats.seat(level, chair), "Mimo osady sa na schody nesadá");
        helper.succeed();
    }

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
        // Zakladajúci pár by inak mohol mať dieťa a počty by nesedeli.
        state(helper).citizensOf(s).forEach(c -> c.lastBirth = Long.MAX_VALUE / 2);
        ServerLevel level = helper.getLevel();
        long day = CivilizationService.day(level.getServer()) + 1;
        // Bez skladu a postelí nikto nepríde a zakladatelia sú hladní.
        CivilizationService.runDay(level, s, day);
        helper.assertTrue(state(helper).citizensOf(s).stream().allMatch(Citizen::hungry), "Bez jedla nie sú zakladatelia hladní");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Prisťahovalec prišiel bez postele a skladu");

        bed(helper, 1, 2);
        bed(helper, 3, 2);
        bed(helper, 7, 2);
        warehouse(helper, 6, 6);
        store(s, Items.BREAD, 10);
        CivilizationService.rescan(level, s);
        CivilizationService.runDay(level, s, day + 1);
        // 2 × 6 výživy = 12 → 3 chleby (15); zostane 7 chlebov = 35 ≥ 3 × 6 × 2 = 36? nie → nikto nepríde.
        helper.assertTrue(stored(s, Items.BREAD) == 7, "Zjedlo sa zlé množstvo chleba: " + stored(s, Items.BREAD));
        helper.assertTrue(state(helper).citizensOf(s).stream().noneMatch(Citizen::hungry), "Najedení obyvatelia sú hladní");
        helper.assertTrue(state(helper).citizensOf(s).size() == 2, "Prisťahovalec prišiel bez dostatku jedla");

        store(s, Items.COOKED_BEEF, 10);
        CivilizationService.runDay(level, s, day + 2);
        List<Citizen> now = state(helper).citizensOf(s);
        helper.assertTrue(now.size() == 3 && now.get(2).role() == Role.SETTLER, "Prisťahovalec neprišiel");
        helper.assertTrue(now.stream().allMatch(c -> c.home() != null), "Prisťahovalec nedostal posteľ");
        helper.assertTrue(level.getEntity(now.get(2).body()) instanceof CitizenEntity, "Prisťahovalec nemá telo");
        helper.assertTrue(Migration.decide(s, 3, CivilizationService.food(s), day + 2, 6, 2, 200) == Migration.Status.ALREADY_TODAY
                        || Migration.decide(s, 3, CivilizationService.food(s), day + 2, 6, 2, 200) == Migration.Status.NO_FREE_BED,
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

    /** Rana od hráča človeka zraní, smrť je skutočná: záznam zmizne, telo nevyrastie, kronika to vie. Zem a dieťa sú v bezpečí. */
    static void peopleCanBeKilled(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        Citizen c = state(helper).citizensOf(s).get(0), other = state(helper).citizensOf(s).get(1);
        CitizenEntity body = (CitizenEntity) level.getEntity(c.body());
        var hit = level.damageSources().playerAttack(player);
        helper.assertTrue(!body.hurtServer(level, level.damageSources().fall(), 5) && !body.hurtServer(level, level.damageSources().lava(), 5), "Človeka zranil svet sám");
        helper.assertTrue(body.hurtServer(level, hit, 5) && body.getHealth() == 15, "Rana hráča nezranila: " + body.getHealth());
        int people = state(helper).citizensOf(s).size();
        body.invulnerableTime = 0;
        body.hurtServer(level, hit, 100);
        helper.assertTrue(!body.isAlive() && state(helper).citizen(c.id()) == null && state(helper).citizensOf(s).size() == people - 1, "Zabitý ostal v osade");
        helper.assertTrue(sk.realms.economy.mind.Folk.find(level.getServer(), c.id()) == null, "Zabitého stále nájde adresár ľudí");
        CivilizationService.ensureBodies(level, s);
        helper.assertTrue(level.getEntities(CivContent.CITIZEN.get(), e -> c.id().equals(e.citizenId()) && e.isAlive()).isEmpty(), "Zabitému narástlo nové telo");
        other.years = 6;
        CitizenEntity small = (CitizenEntity) level.getEntity(other.body());
        helper.assertTrue(!other.child() || !small.hurtServer(level, hit, 5), "Dieťa sa dá zraniť");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Kŕdeľ sa doplní len do počtu a len pri hráčovi, človek ho vyplaší, semienka upokoja, úder nezraní a v noci odletí. */
    @SuppressWarnings("removal")
    /** Tabuľa: položí sa celá, klik píše ďalšiu lekciu na všetkých šesť dielov, podrep ju zotrie a rozbitie ktoréhokoľvek dielu dá jeden predmet. */
    static void blackboard(GameTestHelper helper) {
        var board = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("realms_civilization", "oxford_board"));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos main = new BlockPos(4, 2, 4), corner = main.east().above();
        var s = board.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH);
        helper.setBlock(main, s);
        board.setPlacedBy(helper.getLevel(), helper.absolutePos(main), s, player, net.minecraft.world.item.ItemStack.EMPTY);
        for (int lesson = 1; lesson <= sk.realms.civilization.content.Blackboard.LESSONS; lesson++) {
            helper.useBlock(main, player);
            for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) helper.assertBlockProperty(main.offset(x, y, 0), sk.realms.civilization.content.Blackboard.LESSON, lesson % sk.realms.civilization.content.Blackboard.LESSONS);
        }
        helper.useBlock(corner, player);
        helper.useBlock(corner, player);
        player.setShiftKeyDown(true);
        helper.useBlock(corner, player);
        helper.assertBlockProperty(main, sk.realms.civilization.content.Blackboard.LESSON, 0);
        helper.getLevel().destroyBlock(helper.absolutePos(corner), true);
        helper.runAfterDelay(5, () -> {
            for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) helper.assertBlockNotPresent(board, main.offset(x, y, 0));
            helper.assertItemEntityCountIs(board.asItem(), main, 4, 1);
            helper.succeed();
        });
    }

    static void birds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        BlockPos chunk = new BlockPos(-9_000, 0, -9_000);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.setChunkForced((chunk.getX() >> 4) + x, (chunk.getZ() >> 4) + z, true);
            level.getChunk((chunk.getX() >> 4) + x, (chunk.getZ() >> 4) + z);
        }
        BlockPos home = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, chunk);
        Runnable fill = () -> { for (int i = 0; i < 60; i++) BirdService.flock(level, BirdEntity.Kind.PIGEON, home, 4, true); };
        java.util.function.Supplier<List<BirdEntity>> flock = () -> BirdService.around(level, BirdEntity.Kind.PIGEON, home);
        fill.run();
        helper.assertTrue(flock.get().isEmpty(), "Vtáky vznikli bez hráča v okolí");
        ServerPlayer p = player(helper);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setServerLevel(level);
        p.setPos(home.getX() + 30, home.getY(), home.getZ());
        helper.startSequence().thenWaitUntil(() -> {
            for (int x = -9; x <= 9; x += 9) for (int z = -9; z <= 9; z += 9) helper.assertTrue(BirdService.live(level, home.offset(x, 0, z)), "Okolie sa ešte načítava");
        }).thenExecute(fill).thenIdle(2).thenExecute(() -> helper.assertTrue(flock.get().size() == 4, "Holubov má byť 4, je " + flock.get().size()))
                .thenWaitUntil(() -> helper.assertTrue(flock.get().stream().allMatch(b -> b.act() != BirdEntity.Act.FLY), "Holuby ešte nepristáli")).thenExecute(() -> {
                    BirdEntity b = flock.get().getFirst();
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT_SEEDS, 2));
                    p.setPos(b.position().add(1, 0, 0));
                    p.interactOn(b, net.minecraft.world.InteractionHand.MAIN_HAND, b.position());
                    helper.assertTrue(b.fed() && p.getMainHandItem().getCount() == 1, "Semienka holuba nenakŕmili");
                }).thenIdle(15).thenExecute(() -> {
                    helper.assertTrue(flock.get().stream().filter(BirdEntity::fed).allMatch(b -> b.act() != BirdEntity.Act.FLY), "Nakŕmený holub sa bojí");
                    BirdEntity b = flock.get().getFirst();
                    float health = b.getHealth();
                    b.hurtServer(level, level.damageSources().playerAttack(p), 50);
                    helper.assertTrue(b.isAlive() && b.getHealth() == health && b.act() == BirdEntity.Act.FLY, "Úder holuba zranil alebo nevyplašil");
                    BirdService.flock(level, BirdEntity.Kind.PIGEON, home, 4, false);
                }).thenWaitUntil(() -> helper.assertTrue(flock.get().isEmpty(), "V noci holuby neodleteli")).thenSucceed();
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

    /** Evidencia: rozbitý pult ani regál zásoby nestratí, kapacita sa ráta z pultov a regálov, uloženie nič nezmení. */
    static void stockLedger(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        warehouse(helper, 2, 6);
        helper.setBlock(1, 1, 6, CivContent.STORAGE_SHELF.get());
        CivilizationService.rescan(level, s);
        helper.assertTrue(CivilizationService.capacity(s) == 81, "Kapacita má byť 81, je " + CivilizationService.capacity(s));
        CivMenu menu = new CivMenu(1, player.getInventory(), s.id(), Place.STORE, helper.absolutePos(new BlockPos(2, 1, 6)));
        player.getInventory().setItem(9, new ItemStack(Items.BREAD, 40));
        player.getInventory().setItem(10, new ItemStack(Items.OAK_LOG, 64));
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        menu.act(player, CivAction.of(1, CivAction.Kind.PUT_ALL, null, 0, ""));
        helper.assertTrue(stored(s, Items.BREAD) == 40 && stored(s, Items.OAK_LOG) == 64 && stored(s, Items.IRON_INGOT) == 0, "Vloženie batoha nesedí");
        helper.assertTrue(player.getInventory().getItem(9).isEmpty() && player.getInventory().getItem(0).getCount() == 5, "Tovar ostal aj v inventári");
        CivilizationService.rescan(level, s);
        ShelfBlockEntity shelf = (ShelfBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(1, 1, 6)));
        helper.assertTrue(shelf.goods().size() == 2 && shelf.goods().getFirst().item().value() == Items.OAK_LOG, "Regál neukazuje zásoby: " + shelf.goods());
        menu.act(player, new CivAction(1, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, 16, "", Optional.of(new ItemStackTemplate(Items.BREAD))));
        helper.assertTrue(stored(s, Items.BREAD) == 24 && count(player, Items.BREAD) == 16, "Výber 16 chlebov nesedí");
        menu.act(player, new CivAction(1, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, -5, "", Optional.of(new ItemStackTemplate(Items.BREAD))));
        menu.act(player, new CivAction(1, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, 64, "", Optional.of(new ItemStackTemplate(Items.DIAMOND))));
        helper.assertTrue(stored(s, Items.BREAD) == 24 && count(player, Items.DIAMOND) == 0, "Neplatný výber niečo vydal");
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        menu.act(player, new CivAction(1, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, 16, "", Optional.of(new ItemStackTemplate(Items.BREAD))));
        helper.assertTrue(stored(s, Items.BREAD) == 24, "Pri plnom inventári tovar zmizol zo skladu");
        store(s, Items.COBBLESTONE, 78 * 64);
        menu.act(player, CivAction.of(1, CivAction.Kind.PUT_ALL, null, 0, ""));
        helper.assertTrue(s.stock().slotsUsed() == 81 && stored(s, Items.STONE) == 64, "Sklad prijal viac, než sa doň zmestí: " + s.stock().slotsUsed());
        ServerPlayer other = player(helper);
        CivMenu foreign = new CivMenu(2, other.getInventory(), s.id(), Place.STORE, helper.absolutePos(new BlockPos(2, 1, 6)));
        helper.assertTrue(!foreign.act(other, new CivAction(2, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, 16, "", Optional.of(new ItemStackTemplate(Items.BREAD)))), "Cudzí hráč vybral tovar");
        level.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 6)), false);
        CivilizationService.rescan(level, s);
        helper.assertTrue(stored(s, Items.BREAD) == 24 && CivilizationService.capacity(s) == 0, "Rozbitím pultu sa zásoby stratili");
        var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        Settlement back = Settlement.CODEC.parse(ops, Settlement.CODEC.encodeStart(ops, s).getOrThrow()).getOrThrow();
        helper.assertTrue(back.stock().lines().equals(s.stock().lines()) && back.stock().moves().equals(s.stock().moves()), "Evidencia sa po uložení zmenila");
        cleanup(helper, s);
        helper.succeed();
    }

    // ------------------------------------------------------------------ stavby

    /** Malá búda 3 × 4 pre testy: podlaha, kamenné steny, dvere, posteľ a drevená strecha; vznikne až pri teste, v hre sa neobjaví. */
    static final class Hut {
        private static final List<String> SHELL = List.of(
            "P minecraft:oak_planks", "P realms_economy:city_trade_ashlar", "P realms_economy:city_trade_door[facing=south,half=lower]", "P realms_economy:city_trade_door[facing=south,half=upper]",
            "P minecraft:red_bed[facing=north,part=foot]", "P minecraft:red_bed[facing=north,part=head]", "P minecraft:oak_slab[type=bottom]",
            "B 0 -1 0 3 0", "B 0 -1 1 3 0", "B 0 -1 2 3 0", "B 0 -1 3 3 0",
            "B 0 0 0 3 1", "B 0 0 1 1 1", "B 1 0 1 1 5", "B 2 0 1 1 1", "B 0 0 2 1 1", "B 1 0 2 1 4", "B 2 0 2 1 1", "B 0 0 3 1 1", "B 1 0 3 1 2", "B 2 0 3 1 1",
            "B 0 1 0 3 1", "B 0 1 1 1 1", "B 2 1 1 1 1", "B 0 1 2 1 1", "B 2 1 2 1 1", "B 0 1 3 1 1", "B 1 1 3 1 3", "B 2 1 3 1 1",
            "B 0 2 0 3 6", "B 0 2 1 3 6", "B 0 2 2 3 6", "B 0 2 3 3 6");
        static final Blueprint HUT = Blueprint.devRegister("test_hut trade house 0 0 2 3 -1 2 south 1 0 3", SHELL);
        /** Tá istá búda ako radnica (test námestia). */
        static final Blueprint HALL = Blueprint.devRegister("test_hall trade town_hall 0 0 2 3 -1 2 south 1 0 3", SHELL);
    }

    private static void materials(Settlement s) {
        store(s, Items.OAK_LOG, 20);
        store(s, Items.COBBLESTONE, 40);
        store(s, Items.WHITE_WOOL, 6);
    }

    private static Site order(GameTestHelper helper, ServerPlayer player, Settlement s) {
        String problem = BuildSite.order(player, Hut.HUT, helper.absolutePos(new BlockPos(0, 1, 0)), Direction.SOUTH);
        helper.assertTrue(problem.isEmpty(), "Stavbu nemožno zadať: " + problem);
        return state(helper).sitesOf(s.id()).getLast();
    }

    /** Búda zo surovín: presná spotreba, posteľ sa započíta, zbúranie vráti presne to isté. */
    static void buildAndRaze(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        materials(s);
        long wood = s.stock().units(Material.WOOD), stone = s.stock().units(Material.STONE), wool = s.stock().units(Material.WOOL);
        Site site = order(helper, player, s);
        helper.assertTrue(state(helper).citizensOf(s).stream().allMatch(c -> c.job() == Job.BUILDER), "Prvá stavba nezamestnala staviteľov");
        helper.assertTrue(site.board() != null && level.getBlockState(site.board()).is(CivContent.SITE_BOARD.get()), "Pri stavbe nestojí tabuľa");
        helper.assertTrue(!BuildSite.order(player, Hut.HUT, helper.absolutePos(new BlockPos(1, 1, 0)), Direction.SOUTH).isEmpty(), "Dve stavby sa prekrývajú");
        BlockPos board = site.board();
        int left = BuildService.devRush(level, s, site);
        helper.assertTrue(left == 0 && site.done(), "Stavba nie je hotová, zostáva " + left);
        helper.assertTrue(level.getBlockState(board).isAir(), "Tabuľa ostala po dokončení");
        helper.assertBlockPresent(Blocks.RED_BED, new BlockPos(1, 1, 1));
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(1, 0, 1));
        var need = Hut.HUT.materials();
        // Pod podlahou je po výkope kameň, ktorý ide do skladu ako dlažbová kocka (12 kusov).
        helper.assertTrue(wood - s.stock().units(Material.WOOD) == need.get(Material.WOOD) && wool - s.stock().units(Material.WOOL) == need.get(Material.WOOL)
                && stone + 12 * Material.UNITS - s.stock().units(Material.STONE) == need.get(Material.STONE), "Spotreba nesedí s cenou plánu " + need);
        helper.assertTrue(s.beds().size() == 1 && state(helper).citizensOf(s).stream().anyMatch(c -> c.home() != null), "Do domu sa nikto nenasťahoval");
        BuildService.raze(level, site);
        BuildService.devRush(level, s, site);
        helper.assertTrue(state(helper).sitesOf(s.id()).isEmpty() && s.beds().isEmpty(), "Stavba po zbúraní ostala v evidencii");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(0, 2, 0));
        helper.assertTrue(s.stock().units(Material.WOOD) == wood && s.stock().units(Material.WOOL) == wool && s.stock().units(Material.STONE) == stone + 12 * Material.UNITS,
                "Zbúranie nevrátilo presne spotrebované suroviny");
        long loose = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(9)).size();
        helper.assertTrue(loose == 0, "Pri stavbe vypadlo " + loose + " predmetov");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Bez dreva sa postavia aspoň steny, potom stavba čaká a po doplnení sa dokončí; hráčov blok sa neplatí. */
    static void buildMissingMaterial(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        store(s, Items.COBBLESTONE, 40);
        Site site = order(helper, player, s);
        BuildService.devRush(level, s, site);
        helper.assertTrue(!site.done() && site.status == Site.Status.WAITING_MATERIAL, "Stavba bez dreva nečaká: " + site.status);
        BuildService.night(site);
        helper.assertTrue(site.status == Site.Status.WAITING_MATERIAL, "V noci sa stratila správa o chýbajúcom materiáli: " + site.status);
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 2, 0)).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("realms_economy:city_trade_ashlar"))), "Steny sa nepostavili");
        var missing = BuildService.missing(s, site);
        int logs = missing.stream().filter(m -> m[0] == Material.WOOD.ordinal()).mapToInt(m -> m[1]).sum();
        helper.assertTrue(logs == Material.pieces(Hut.HUT.materials().get(Material.WOOD)), "Zoznam chýbajúceho dreva nesedí: " + logs);
        // Hráč pomôže: položí 12 dosiek podlahy sám.
        for (int x = 0; x < 3; x++) for (int z = 0; z < 4; z++) helper.setBlock(x, 0, z, Blocks.OAK_PLANKS);
        store(s, Items.OAK_LOG, 20);
        store(s, Items.WHITE_WOOL, 6);
        // Uloženie uprostred stavby: po načítaní sa pokračuje presne tam, kde čata skončila.
        var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        Site back = Site.CODEC.parse(ops, Site.CODEC.encodeStart(ops, site).getOrThrow()).getOrThrow();
        helper.assertTrue(back.plan().equals(site.plan()) && back.origin().equals(site.origin()) && back.state() == Site.State.BUILDING && back.board().equals(site.board()), "Stavba sa po uložení zmenila");
        BuildService.reset();
        int left = BuildService.devRush(level, s, site);
        helper.assertTrue(left == 0 && site.done(), "Stavba sa po doplnení nedokončila, zostáva " + left);
        helper.assertTrue(80 - s.stock().units(Material.WOOD) == Hut.HUT.materials().get(Material.WOOD) - 12, "Dosky položené hráčom sa zaplatili znova");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Miesto stavby: cudzie územie, stojace bloky, truhlica hráča a strmý terén. */
    static void buildPlacement(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, 1, 0));
        helper.assertTrue("realms_civilization.place.territory".equals(BuildSite.problem(player, Hut.HUT, at.west(3), Direction.SOUTH)), "Stavba mimo územia prešla");
        helper.assertTrue("realms_civilization.place.occupied".equals(BuildSite.problem(player, Hut.HUT, helper.absolutePos(new BlockPos(3, 1, 2)), Direction.SOUTH)), "Stavba cez radnicu prešla");
        helper.setBlock(1, 1, 1, Blocks.COAL_ORE);
        helper.assertTrue(!"realms_civilization.place.occupied".equals(BuildSite.problem(player, Hut.HUT, at, Direction.SOUTH)), "Ruda v zemi bráni stavbe");
        helper.setBlock(1, 1, 1, Blocks.CHEST);
        helper.assertTrue("realms_civilization.place.occupied".equals(BuildSite.problem(player, Hut.HUT, at, Direction.SOUTH)), "Stavba cez truhlicu prešla");
        helper.setBlock(1, 1, 1, Blocks.WATER);
        helper.assertTrue("realms_civilization.place.water".equals(BuildSite.problem(player, Hut.HUT, at, Direction.SOUTH)), "Stavba do vody prešla");
        helper.setBlock(1, 1, 1, Blocks.DIRT);
        helper.assertTrue(BuildSite.problem(player, Hut.HUT, at, Direction.SOUTH).isEmpty(), "Kopček hliny stavbu zastavil");
        helper.assertTrue("realms_civilization.chronicle.no_settlement".equals(BuildSite.problem(player(helper), Hut.HUT, at, Direction.SOUTH)), "Hráč bez osady smie stavať");
        // Truhlica položená až počas stavby sa nezbúra a jej obsah ostane.
        materials(s);
        Site site = order(helper, player, s);
        helper.setBlock(1, 1, 1, Blocks.CHEST);
        ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1)))).setItem(0, new ItemStack(Items.DIAMOND, 3));
        BuildService.devRush(level, s, site);
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1))) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c && c.getItem(0).getCount() == 3, "Čata zbúrala truhlicu hráča");
        level.setBlock(helper.absolutePos(new BlockPos(1, 1, 1)), Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Stavitelia naozaj stavajú: cez deň dvaja dôjdu na stavbu a dokončia ju zo skladu bez zásahu hráča. */
    static void buildCrew(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        helper.setTime(1000);
        materials(s);
        Site site = order(helper, player, s);
        helper.succeedWhen(() -> {
            helper.assertTrue(site.done(), "Čata ešte nedokončila stavbu: " + site.status + " " + site.percent + " %, čata " + site.crew);
            helper.assertTrue(s.beds().size() == 1, "Hotový dom nemá posteľ");
            cleanup(helper, s);
        });
    }

    private static BlockPos centered(Blueprint plan, BlockPos center, Direction facing) {
        var c = plan.box(center, facing).getCenter();
        return center.offset(center.getX() - c.getX(), 0, center.getZ() - c.getZ());
    }

    /** Pri stavbe ani búraní nesmie nič vypadnúť, inak by sa suroviny množili. */
    private static void drops(ServerLevel level, BlockPos center, String what, List<String> bad) {
        // Veci zo susedných testov (iné bloky Economy než mestské) sem môžu priletieť, k stavbe nepatria.
        var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(center).inflate(20, 40, 20), e -> {
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem());
            return !id.getNamespace().equals("realms_economy") || id.getPath().startsWith("city_");
        });
        if (!items.isEmpty()) bad.add(what + " vypadlo " + items.stream().map(e -> e.getItem() + "@" + e.blockPosition().subtract(center).toShortString()).limit(6).toList());
        items.forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Každý plán sa dá postaviť celý, má cenu, posteľe, svoj pult a po zbúraní vráti drevo aj vlnu. */
    static void buildEveryPlan(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(24, 9, 24));
        // Testovací plán sa zapíše do zoznamu pri prvom použití, preto ešte pred prechádzaním.
        Blueprint hut = Hut.HUT;
        List<Blueprint> plans = Blueprint.all().stream().filter(b -> b != hut && b != Hut.HALL).toList();
        helper.assertTrue(plans.size() == 234, "Plánov má byť 234, je " + plans.size());
        // Podoby domu sa na ulici striedajú, preto musia mať rovnaký pozemok aj rovnako postelí.
        for (sk.realms.civilization.core.Focus f : sk.realms.civilization.core.Focus.values()) for (Blueprint.Kind k : Blueprint.Kind.values()) {
            List<Blueprint> looks = Blueprint.looks(f, k).stream().filter(b -> b != hut).toList();
            for (Blueprint b : looks) helper.assertTrue(b.width() == looks.getFirst().width() && b.depth() == looks.getFirst().depth() && b.beds() == looks.getFirst().beds(), "Podoba " + b.id() + " má iný pozemok alebo postele");
            if (k.home() && f != sk.realms.civilization.core.Focus.CAPITAL) helper.assertTrue(looks.size() == 4, "Podôb " + f + " " + k + " je " + looks.size());
        }
        List<String> bad = new java.util.ArrayList<>();
        for (int i = 0; i < plans.size() * 4; i++) {
            Blueprint plan = plans.get(i / 4);
            Direction facing = Direction.from2DDataValue(i);
            helper.runAfterDelay(1 + i * 2, () -> {
                Settlement s = new Settlement(java.util.UUID.randomUUID(), "", player.getUUID(), "test", center, 24, 0);
                state(helper).addSettlement(s);
                // Najprv chýba drevo a uhlie, aby sa overilo aj poradie po doplnení.
                boolean late = facing.getAxis() == Direction.Axis.X;
                for (Material m : Material.values()) if (!late || m != Material.WOOD && m != Material.COAL) store(s, m.item(), 20_000);
                long wood = s.stock().units(Material.WOOD), wool = s.stock().units(Material.WOOL);
                Site site = new Site(java.util.UUID.randomUUID(), s.id(), plan.id(), centered(plan, center, facing), facing);
                state(helper).sites().add(site);
                if (late) {
                    BuildService.devRush(level, s, site);
                    store(s, Material.WOOD.item(), 20_000);
                    store(s, Material.COAL.item(), 20_000);
                    wood = s.stock().units(Material.WOOD);
                }
                int left = BuildService.devRush(level, s, site);
                if (left != 0 || !site.done()) bad.add(plan.id() + " zostáva " + left + ": " + BuildService.devLeft(level, site));
                int beds = plan.kind() == Blueprint.Kind.TAVERN ? s.guestBeds.size() : plan.kind() == Blueprint.Kind.INFIRMARY ? s.careBeds.size() : s.beds().size();
                if (beds != plan.beds()) bad.add(plan.id() + " postele " + beds + "/" + plan.beds());
                if ((plan.kind() == Blueprint.Kind.INFIRMARY || plan.kind() == Blueprint.Kind.SCHOOL || plan.kind() == Blueprint.Kind.CEMETERY) && site.desk() == null) bad.add(plan.id() + " bez pultu");
                if (plan.kind() == Blueprint.Kind.INFIRMARY && beds < 2) bad.add(plan.id() + " má len " + beds + " lôžok");
                if (plan.kind() == Blueprint.Kind.WAREHOUSE && (s.warehouses().size() != 1 || s.shelves().size() < 4)) bad.add(plan.id() + " pulty " + s.warehouses().size() + ", regály " + s.shelves().size());
                long wrong = plan.layout(facing).stream().filter(x -> !BuildService.matches(level.getBlockState(site.origin().offset(x.at())), x.state())).count();
                if (wrong != 0) bad.add(plan.id() + " blokov inak ako v pláne: " + wrong);
                if (plan.kind() == Blueprint.Kind.TOWN_HALL && !s.townHall()) bad.add(plan.id() + " bez úradu");
                RealmsCivilization.LOGGER.info("[plan] {} {}x{} blokov {} suroviny {} regály {}", plan.id(), plan.width(), plan.depth(), plan.size(), plan.materials(), s.shelves().size());
                drops(level, center, plan.id() + " " + facing + " pri stavbe", bad);
                BuildService.raze(level, site);
                BuildService.devRush(level, s, site);
                drops(level, center, plan.id() + " " + facing + " pri búraní", bad);
                if (state(helper).site(site.id()) != null) bad.add(plan.id() + " sa nezbúral");
                if (s.stock().units(Material.WOOD) < wood || s.stock().units(Material.WOOL) != wool) bad.add(plan.id() + " po zbúraní chýba drevo " + (wood - s.stock().units(Material.WOOD)) + " vlna " + (wool - s.stock().units(Material.WOOL)));
                state(helper).removeSettlement(s.id());
            });
        }
        helper.runAfterDelay(2 + plans.size() * 8, () -> {
            helper.assertTrue(bad.isEmpty(), String.join("; ", bad));
            helper.succeed();
        });
    }

    /** Cesta nového hráča: recepty existujú, radnicu položí ako predmet, osada vznikne, druhú radnicu hra odmietne. */
    static void newPlayerPath(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerLevel level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        for (String id : new String[]{"town_hall", "warehouse", "chronicle", "drafting_table", "storage_shelf", "home_book", "sawhorse", "granary", "stove", "tap", "brew_vat", "feeder", "scarecrow", "teacher_desk", "medicine_cabinet", "memorial_stone", "headstone", "saw_bench", "forge", "mason_bench", "bread_oven", "ore_board"}) {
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
        warehouse(helper, 6, 6);
        store(s, Items.BREAD, 4);
        CivilizationService.rescan(helper.getLevel(), s);
        CivMenu menu = new CivMenu(1, player.getInventory(), s.id(), Place.HALL, helper.absolutePos(new BlockPos(R, 1, R)));
        CivSnapshot snap = menu.buildSnapshot(player);
        helper.assertTrue(snap.owner() && snap.numbers().population() == 2 && snap.numbers().beds() == 1 && snap.numbers().homeless() == 1, "Čísla prehľadu nesedia");
        helper.assertTrue(snap.numbers().food() == 20 && snap.numbers().foodDaysTenths() == 16, "Jedlo v prehľade nesedí: " + snap.numbers());
        helper.assertTrue(snap.stock().size() == 1 && snap.stock().get(0).count() == 4, "Zásoby v prehľade nesedia");
        helper.assertTrue(snap.problems().stream().anyMatch(p -> p.problem() == sk.realms.civilization.core.Problem.HOMELESS.ordinal() && p.value() == 1), "Chýba problém „bez postele“");
        helper.assertTrue(menu.act(player, CivAction.of(1, CivAction.Kind.MIGRATION, null, 0, "")) && !s.migrationOpen(), "Vlastník nezatvoril príchod");
        menu.act(player, CivAction.of(1, CivAction.Kind.RENAME, null, 0, "  Nové Mesto§c  "));
        helper.assertTrue("Nové Mesto".equals(s.name()), "Meno osady nie je očistené: " + s.name());
        ServerPlayer other = player(helper);
        CivMenu foreign = new CivMenu(2, other.getInventory(), s.id(), Place.HALL, helper.absolutePos(new BlockPos(R, 1, R)));
        helper.assertTrue(!foreign.act(other, CivAction.of(2, CivAction.Kind.MIGRATION, null, 0, "")) && !s.migrationOpen(), "Cudzí hráč prepol príchod");
        foreign.act(other, CivAction.of(2, CivAction.Kind.RENAME, null, 0, "Cudzie"));
        helper.assertTrue(!foreign.buildSnapshot(other).owner() && "Nové Mesto".equals(s.name()), "Cudzí hráč premenoval osadu");
        helper.assertTrue(menu.act(player, CivAction.of(1, CivAction.Kind.FOCUS, null, sk.realms.civilization.core.Focus.CRAFT.ordinal(), "")) && s.focus() == sk.realms.civilization.core.Focus.CRAFT, "Zameranie sa nezmenilo");
        helper.assertTrue(!menu.act(player, CivAction.of(1, CivAction.Kind.TAKE_PLAN, null, 0, "trade_house_a")), "Hráč dostal plán iného zamerania");
        helper.assertTrue(menu.act(player, CivAction.of(1, CivAction.Kind.TAKE_PLAN, null, 0, "craft_house_a")) && menu.act(player, CivAction.of(1, CivAction.Kind.TAKE_PLAN, null, 0, "craft_builder"))
                && count(player, CivContent.BUILDING_PLAN.get()) == 1, "Hráč nemá práve jeden stavebný plán");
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
        helper.assertTrue(s.townHall() && s.hall().equals(moved) && s.center().equals(hall), "Osada sa nenapojila na novú radnicu");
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

    /** Klik na obyvateľa otvorí vlastníkovi jeho kartu; cudzí hráč kartu nedostane. */
    static void citizenCard(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        Citizen c = CivilizationService.state(helper.getLevel().getServer()).citizensOf(s).getFirst();
        CivMenu menu = new CivMenu(1, player.getInventory(), s.id(), Place.CHRONICLE, null);
        menu.focus(c.id());
        helper.assertTrue(c.id().equals(menu.buildSnapshot(player).here()), "Kniha osady nevie, ktorého obyvateľa má ukázať");
        helper.assertTrue(!CivilizationService.openCitizen(player(helper), c), "Cudzí hráč otvoril kartu obyvateľa");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Všetko, čo tri mody registrujú, je v niektorej záložke tvorivého inventára (nič len cez príkaz). */
    static void creativeTabs(GameTestHelper helper) {
        var level = helper.getLevel();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        var tabs = net.minecraft.world.item.CreativeModeTabs.allTabs();
        for (String mod : List.of("realms_economy", "realms_civilization", "realms_governance")) {
            var missing = sk.realms.economy.content.TabFill.missing(mod, tabs, i -> i == sk.realms.economy.content.BuildingContent.PIN_LOCK_ITEM.get()
                    || i == sk.realms.economy.content.PowerContent.CHESS_TABLE.asItem() || i == sk.realms.economy.content.CommerceContent.CONTRACT_TABLE.asItem()
                    || i == sk.realms.economy.content.FinanceContent.INSURANCE_TABLE.asItem());
            helper.assertTrue(missing.isEmpty(), "V záložkách chýba (" + mod + "): " + missing);
        }
        helper.succeed();
    }

    /** Výbuch pri radnici ju nezničí (creeper nesmie zrušiť osadu). */
    static void hallSurvivesBlast(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Settlement s = found(helper, player);
        BlockPos hall = s.hall();
        helper.getLevel().explode(null, hall.getX() + 1.5, hall.getY() + 0.5, hall.getZ() + 0.5, 3f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        helper.assertTrue(helper.getLevel().getBlockState(hall).is(CivContent.TOWN_HALL.get()) && s.townHall(), "Výbuch zničil radnicu");
        cleanup(helper, s);
        helper.succeed();
    }
}

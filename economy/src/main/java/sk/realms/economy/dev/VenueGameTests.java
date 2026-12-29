package sk.realms.economy.dev;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.LiftBlock;
import sk.realms.economy.content.VenueBlock;
import sk.realms.economy.content.VenueContent;
import sk.realms.economy.content.VenueOrder;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;

/** GameTest stavebnej sady podnikov: tvary sa dajú otočiť, svietidlá svietia, na sedadlo sa dá sadnúť. */
public final class VenueGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SET = TESTS.register("venue_set", () -> VenueGameTests::set);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT = TESTS.register("venue_lift", () -> VenueGameTests::lift);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLANS = TESTS.register("venue_plans", () -> VenueGameTests::plans);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE = TESTS.register("venue_site", () -> VenueGameTests::site);

    static {
        TESTS.register("venue_fittings", () -> VenueGameTests::fittings);
        TESTS.register("venue_piece", () -> VenueGameTests::piece);
        TESTS.register("sliding_door", () -> VenueGameTests::sliding);
        TESTS.register("vault_door", () -> VenueGameTests::vault);
        TESTS.register("venue_life", () -> VenueGameTests::life);
        TESTS.register("venue_vacant", () -> VenueGameTests::vacant);
        TESTS.register("venue_walk", () -> VenueGameTests::walk);
        TESTS.register("venue_audit", () -> VenueGameTests::audit);
    }

    private VenueGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static void set(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        VenueContent.SET.forEach((id, block) -> {
            VenueBlock b = block.get();
            for (int part : b.part().getPossibleValues()) {
                BlockState s = b.defaultBlockState().setValue(b.part(), part);
                var full = s.getShape(h.getLevel(), at);
                var turned = s.rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).getShape(h.getLevel(), at);
                h.assertTrue(full.equals(turned), id + " " + part + ": dvojité otočenie o 180° musí vrátiť ten istý tvar");
            }
        });
        h.assertTrue(VenueContent.SET.get("biz_lamp").get().defaultBlockState().getLightEmission(h.getLevel(), at) == 15, "Svietidlo svieti naplno");
        VenueBlock seat = VenueContent.SET.get("biz_seat").get();
        h.getLevel().setBlockAndUpdate(at, seat.defaultBlockState());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(at.south()));
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        h.assertTrue(p.getVehicle() instanceof CentralSeat, "Na stoličku podniku sa dá sadnúť");
        p.stopRiding();
        h.succeed();
    }

    @SuppressWarnings("removal")
    private static void lift(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1)), b = a.above(5), c = a.above(10);
        for (BlockPos q : new BlockPos[] {a, b, c}) h.getLevel().setBlockAndUpdate(q, VenueContent.LIFT.get().defaultBlockState());
        h.assertTrue(b.equals(LiftBlock.next(h.getLevel(), a, true)) && LiftBlock.next(h.getLevel(), a, false) == null && LiftBlock.next(h.getLevel(), c, true) == null,
                "Výťah ide na najbližšie poschodie a za posledným končí");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(a.above()));
        h.assertTrue(LiftBlock.ride(p, true) && p.blockPosition().equals(b.above()), "Skok vyvezie hráča o poschodie vyššie");
        h.assertTrue(!LiftBlock.ride(p, true), "Hneď po jazde výťah chvíľu počká");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(c.equals(LiftBlock.next(h.getLevel(), a, true)), "Zastavané poschodie výťah preskočí");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.runAfterDelay(12, () -> {
            p.setPos(Vec3.atBottomCenterOf(b.above()));
            h.assertTrue(LiftBlock.ride(p, false) && p.blockPosition().equals(a.above()), "Prikrčenie zvezie hráča nižšie");
            p.setPos(Vec3.atBottomCenterOf(a.above().east(3)));
            h.assertTrue(!LiftBlock.ride(p, true), "Mimo výťahu sa nič nedeje");
            h.succeed();
        });
    }

    /** Každý plán z ponuky sa dá načítať, zmestí sa na svoj pozemok a má sľúbené vybavenie, zamestnancov aj tabuľu. */
    private static void plans(GameTestHelper h) {
        for (CompanyType type : List.of(CompanyType.BANK, CompanyType.INVESTMENT_COMPANY)) h.assertTrue(VenueSite.offers(type).size() >= 9, "Málo stavieb pre " + type);
        // Poisťovňa je vyradená, burza je len pre mestá, úverový register vedie centrálna banka a nevestinec má palác v osade.
        for (CompanyType type : CompanyType.values()) if (type != CompanyType.CREDIT_REGISTRY && type != CompanyType.INSURANCE && type != CompanyType.BROTHEL) h.assertTrue(!VenueSite.offers(type).isEmpty(), "Podnik nemá čo postaviť: " + type);
        for (VenuePlan.Info info : VenuePlan.all()) {
            VenuePlan plan = VenuePlan.get(info.id());
            Map<String, Integer> have = new HashMap<>();
            for (int i = 0; i < plan.pos.length; i++) {
                BlockPos p = plan.pos[i];
                var key = BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock());
                h.assertTrue(!key.getNamespace().equals("realms_civilization") || key.getPath().startsWith("town_") || key.getPath().startsWith("korun_") || key.getPath().startsWith("oak_"), info.id() + ": pracovný blok osady " + key);
                h.assertTrue(!key.getPath().startsWith("biz_own_") && !key.getPath().equals("biz_window"), info.id() + ": úlomok namiesto celého bloku " + p);
                h.assertTrue(p.getX() >= info.x0() && p.getX() <= info.x1() && p.getZ() >= info.z0() && p.getZ() <= info.z1() && p.getY() >= info.low() && p.getY() <= info.top(), info.id() + ": blok mimo pozemku " + p);
                have.merge(BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getPath(), 1, Integer::sum);
            }
            if (VenuePlan.hasCity(info.id())) {
                VenuePlan city = VenuePlan.get(VenuePlan.key(info.id(), true));
                int changed = 0;
                for (int i = 0; i < plan.pos.length; i++) {
                    if (city.state[i] == plan.state[i]) continue;
                    changed++;
                    h.assertTrue(BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getNamespace().equals("minecraft"), info.id() + ": vzhľad mesta nesmie meniť zariadenie");
                }
                h.assertTrue(changed > 50 && city.info == info && city.pos.length == plan.pos.length, info.id() + ": vzhľad mesta chýba");
            }
            info.parts().forEach((part, n) -> h.assertTrue(have.getOrDefault(part, 0) >= n, info.id() + ": " + part + " má byť " + n + ", je " + have.getOrDefault(part, 0)));
            h.assertTrue(info.price() > 0 && !plan.clerks.isEmpty() && (!plan.boards.isEmpty() || info.id().equals("burza1")), info.id() + ": cena, zamestnanci alebo tabuľa chýba");
        }
        h.succeed();
    }

    /** Celá cesta: odmietnutie, platba, otočená samostavba, napojenie na banku, obsadený pozemok, zbúranie. */
    @SuppressWarnings("removal")
    private static void site(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = server.overworld();
        for (int x = 184; x <= 190; x++) for (int z = 184; z <= 190; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        BlockPos front = new BlockPos(3_000, level.getChunk(187, 187).getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8) + 1, 3_000);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setServerLevel(level);
        p.setPos(front.getX() + 20, front.getY(), front.getZ());
        NpcBank bank = PlayerBankGameTests.foundBank(h, p, "Banka Stavba");
        EconomyState state = EconomyService.state(server);
        VenuePlan.Info info = VenueSite.offers(CompanyType.BANK).getFirst();
        VenueOrder order = new VenueOrder(bank.companyId(), bank.displayName(), VenuePlan.key(info.id(), true), Optional.of(front), Direction.EAST);
        h.assertTrue(!VenueSite.order(p, new VenueOrder(bank.companyId(), "", VenueSite.offers(CompanyType.INVESTMENT_COMPANY).getFirst().id(), Optional.of(front), Direction.EAST)).ok(), "Banka si nesmie postaviť investičný dom");
        h.assertTrue(!VenueSite.order(p, new VenueOrder("cudzia", "", info.id(), Optional.of(front), Direction.EAST)).ok(), "Za cudziu firmu sa stavať nedá");
        String account = bank.accountId();
        long own = state.ledger().balance(account);
        state.ledger().transfer(TxType.NPC_SEED, account, Ledger.ISSUANCE, own, "test", null, 0, 0);
        h.assertTrue(!VenueSite.order(p, order).ok() && state.ledger().balance(account) == 0, "Bez peňazí sa nestavia");
        state.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, own + info.price(), "test", null, 0, 0);
        EconomyService.Outcome plan = VenueSite.givePlan(p, bank.companyId(), info.id());
        h.assertTrue(plan.ok() && p.getInventory().contains(s -> s.has(VenueContent.ORDER.get())), "Stavebný plán: " + plan.messageKey());
        EconomyService.Outcome paid = VenueSite.order(p, order);
        h.assertTrue(paid.ok(), "Objednávka: " + paid.messageKey());
        h.assertTrue(state.ledger().balance(account) == own, "Firma platí cenu stavby práve raz");
        h.assertTrue(!VenueSite.order(p, order).ok() && state.ledger().balance(account) == own, "Na obsadenom pozemku sa nestavia ani neplatí");
        h.assertTrue(state.ledger().checksum() == 0, "Účtovná kniha nesedí");
        BlockPos origin = info.origin(front, Direction.EAST);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(VenueData.get(server).of(bank.companyId()).getFirst().done(), "Stavba ešte nestojí")).thenExecute(() -> {
            VenuePlan blocks = VenuePlan.get(order.venue());
            for (int i = 0; i < blocks.pos.length; i++) {
                BlockPos at = origin.offset(blocks.pos[i].rotate(VenuePlan.turn(Direction.EAST)));
                h.assertTrue(level.getBlockState(at).is(blocks.state[i].getBlock()), "Na " + blocks.pos[i] + " má byť " + blocks.state[i] + ", je " + level.getBlockState(at));
            }
            h.assertTrue(bank.branches() == info.parts().getOrDefault("player_bank_branch", 0) && bank.atms() == info.parts().getOrDefault("player_bank_atm", 0) && bank.branches() > 0,
                    "Pobočky a bankomaty patria banke: " + bank.branches() + ", " + bank.atms());
            var tag = com.mojang.serialization.JsonOps.INSTANCE;
            VenueData again = VenueData.CODEC.parse(tag, VenueData.CODEC.encodeStart(tag, VenueData.get(server)).getOrThrow()).getOrThrow();
            h.assertTrue(again.of(bank.companyId()).size() == 1 && again.of(bank.companyId()).getFirst().done(), "Stavba prežije uloženie sveta");
            h.assertTrue(VenueSite.raze(p, bank.companyId()).ok() && !VenueSite.raze(p, bank.companyId()).ok(), "Zbúrať sa dá raz");
        }).thenWaitUntil(() -> h.assertTrue(VenueSite.problem(level, info, origin, Direction.EAST) == null, "Pozemok ešte nie je voľný")).thenExecute(() -> {
            h.assertTrue(bank.branches() == 0 && bank.atms() == 0, "Zbúraná pobočka sa nepočíta");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(origin).inflate(40), e -> e.entityTags().contains(VenueSite.TAG)).isEmpty(), "Zamestnanci a tabuľa zmizli so stavbou");
        }).thenSucceed();
    }

    private static BlockState fitting(String block, sk.realms.economy.content.Fittings.Kind kind) {
        VenueBlock b = VenueContent.SET.get(block).get();
        for (int part : b.part().getPossibleValues()) if (b.kind(b.defaultBlockState().setValue(b.part(), part)) == kind) return b.defaultBlockState().setValue(b.part(), part);
        throw new IllegalStateException(block + " " + kind);
    }

    private static void click(GameTestHelper h, ServerPlayer p, BlockPos at) {
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
    }

    private static void pin(ServerPlayer p, String code) {
        var menu = p.containerMenu;
        for (char c : code.toCharArray()) menu.clickMenuButton(p, c - '0');
    }

    /** Stôl z viacerých buniek sa rozbije naraz, z dlhej steny regálov len jeden stĺpec, z ničoho neostane kúsok. */
    @SuppressWarnings("removal")
    private static void piece(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.CREATIVE);
        BlockPos table = h.absolutePos(new BlockPos(1, 2, 1)), wall = table.above(4);
        p.setPos(Vec3.atBottomCenterOf(table.south()));
        BlockState top = fitting("biz_table", sk.realms.economy.content.Fittings.Kind.TABLE), books = fitting("biz_shelf", sk.realms.economy.content.Fittings.Kind.SHELF);
        for (int i = 0; i < 3; i++) level.setBlockAndUpdate(table.east(i), top);
        level.setBlockAndUpdate(table.east(3), books);
        h.assertTrue(p.gameMode.destroyBlock(table.east()), "Stôl sa dá rozbiť");
        for (int i = 0; i < 3; i++) h.assertTrue(level.getBlockState(table.east(i)).isAir(), "Zo stola ostal kúsok " + i);
        h.assertTrue(level.getBlockState(table.east(3)) == books, "Vedľajší regál nie je súčasť stola");
        for (int i = 0; i < 20; i++) for (int k = 0; k < 3; k++) level.setBlockAndUpdate(wall.offset(i, k, 0), books);
        p.gameMode.destroyBlock(wall.offset(5, 1, 0));
        for (int k = 0; k < 3; k++) h.assertTrue(level.getBlockState(wall.offset(5, k, 0)).isAir() && level.getBlockState(wall.offset(4, k, 0)) == books && level.getBlockState(wall.offset(6, k, 0)) == books, "Zo steny regálov zmizne jeden stĺpec");
        for (int i = 0; i < 20; i++) for (int k = 0; k < 3; k++) level.removeBlock(wall.offset(i, k, 0), false);
        h.succeed();
    }

    /** Lampa sa zhasne, regál drží veci a po rozbití ich vydá raz, sejf pustí len s kódom, PIN zámok dá signál. */
    @SuppressWarnings("removal")
    private static void fittings(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel(), thief = h.makeMockServerPlayerInLevel();
        BlockPos lamp = h.absolutePos(new BlockPos(1, 2, 1)), shelf = lamp.east(2), safe = lamp.east(4), lock = lamp.east(6);
        for (ServerPlayer x : List.of(p, thief)) {
            x.setGameMode(GameType.SURVIVAL);
            x.setPos(Vec3.atBottomCenterOf(lamp.offset(3, 0, 1)));
        }
        level.setBlockAndUpdate(lamp, fitting("biz_lamp", sk.realms.economy.content.Fittings.Kind.LAMP));
        level.setBlockAndUpdate(lamp.above(), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState());
        click(h, p, lamp);
        h.assertTrue(level.getBlockState(lamp).getLightEmission(level, lamp) == 0 && level.getBlockState(lamp.above()).getLightEmission(level, lamp.above()) == 0, "Klik zhasne lampu aj svetlo pri nej");
        click(h, p, lamp);
        h.assertTrue(level.getBlockState(lamp).getLightEmission(level, lamp) == 15, "Druhý klik ju rozsvieti");

        BlockState books = fitting("biz_shelf", sk.realms.economy.content.Fittings.Kind.SHELF);
        level.setBlockAndUpdate(shelf, books);
        level.setBlockAndUpdate(shelf.above(), books);
        click(h, p, shelf.above());
        h.assertTrue(p.containerMenu instanceof sk.realms.economy.menu.StorageMenu, "Regál sa otvorí");
        p.containerMenu.getSlot(0).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
        p.closeContainer();
        click(h, thief, shelf);
        h.assertTrue(thief.containerMenu.getSlot(0).getItem().getCount() == 5, "Celý stĺpec regálu má jeden obsah");
        level.destroyBlock(shelf, true);
        h.assertTrue(!thief.containerMenu.stillValid(thief) && thief.containerMenu.getSlot(0).getItem().isEmpty(), "Okno rozbitého regálu je prázdne a zavrie sa");
        int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(shelf).inflate(2)).stream()
                .filter(e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum();
        h.assertTrue(dropped == 5, "Z regálu vypadne presne to, čo v ňom bolo: " + dropped);
        thief.closeContainer();

        level.setBlockAndUpdate(safe, fitting("biz_safe", sk.realms.economy.content.Fittings.Kind.SAFE));
        click(h, p, safe);
        pin(p, "0427");
        h.assertTrue(p.containerMenu instanceof sk.realms.economy.menu.StorageMenu, "Po zvolení kódu sa sejf otvorí");
        p.closeContainer();
        click(h, thief, safe);
        for (int i = 0; i < 3; i++) pin(thief, "1111");
        h.assertTrue(thief.containerMenu instanceof sk.realms.economy.menu.PinMenu, "Zlý kód sejf neotvorí");
        pin(thief, "0427");
        h.assertTrue(thief.containerMenu instanceof sk.realms.economy.menu.PinMenu, "Po troch zlých pokusoch je zámok chvíľu zablokovaný");
        thief.closeContainer();

        level.setBlockAndUpdate(lock.north(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(lock, sk.realms.economy.content.BuildingContent.PIN_LOCK.get().defaultBlockState());
        p.setPos(Vec3.atBottomCenterOf(lock.south()));
        click(h, p, lock);
        pin(p, "1234");
        h.assertTrue(!level.hasNeighborSignal(lock.east()), "Zvolenie kódu ešte neotvára");
        click(h, p, lock);
        pin(p, "1234");
        h.assertTrue(level.hasNeighborSignal(lock.east()) && level.hasNeighborSignal(lock.north().north()), "Správny kód dá signál vedľa aj za stenu");
        h.runAfterDelay(70, () -> {
            h.assertTrue(!level.hasNeighborSignal(lock.east()), "Po troch sekundách signál zhasne");
            h.succeed();
        });
    }

    /** Trezorové dvere: cudzí ich neotvorí ani neprerazí steny, kód a pustení ľudia áno, senzor nahlási votrelca. */
    @SuppressWarnings("removal")
    private static void vault(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var door = sk.realms.economy.content.BuildingContent.VAULT_DOOR.get();
        BlockPos o = h.absolutePos(new BlockPos(8, 30, 8)), wall = o.offset(3, 1, -2), inside = o.offset(0, 0, -2);
        // Miestnosť 5 × 3 × 3 z kameňa, dvere hľadia na juh.
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-3, -1, -4), o.offset(3, 3, 0))) {
            boolean air = Math.abs(q.getX() - o.getX()) < 3 && q.getY() >= o.getY() && q.getY() < o.getY() + 3 && q.getZ() < o.getZ() && q.getZ() > o.getZ() - 4;
            level.setBlockAndUpdate(q, (air ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState());
        }
        ServerPlayer boss = h.makeMockServerPlayerInLevel();
        ServerPlayer thief = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("vault-thief".getBytes()), "Zlodej"));
        thief.setGameMode(GameType.SURVIVAL);
        sk.realms.economy.content.PanelBlock.placeAt(level, door, o, Direction.SOUTH);
        boss.setPos(Vec3.atBottomCenterOf(o.south(2)));
        sk.realms.economy.world.VaultService.placed(boss, o);
        h.assertTrue(boss.containerMenu instanceof sk.realms.economy.menu.BuildingMenu, "Po položení sa otvorí nastavenie");
        var menu = (sk.realms.economy.menu.BuildingMenu) boss.containerMenu;
        java.util.function.BiConsumer<Integer, String> set = (a, v) -> menu.handle(boss, new sk.realms.economy.net.BuildingRequest(menu.containerId, a, v));
        h.assertTrue(menu.view().room == 45, "Uzavretá miestnosť má 45 voľných blokov: " + menu.view().room);
        set.accept(sk.realms.economy.net.BuildingRequest.PIN, "7391");
        h.assertTrue(menu.view().pin.equals("7391"), "Kód sa uložil");

        thief.setPos(Vec3.atBottomCenterOf(o.south(2)));
        thief.gameMode.destroyBlock(wall);
        h.assertTrue(level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.STONE), "Cudzí stenu trezora nerozbije");
        thief.gameMode.destroyBlock(o.above());
        h.assertTrue(level.getBlockState(o.above()).is(door), "Cudzí nerozbije ani dvere");
        level.explode(null, wall.getX() + 2.5, wall.getY(), wall.getZ(), 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertTrue(level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.STONE), "Výbuch stenu trezora nezničí");

        ServerPlayer guest = h.makeMockServerPlayerInLevel();
        guest.setPos(Vec3.atBottomCenterOf(o.south(2)));
        click(h, guest, o.above());
        for (int i = 0; i < 3; i++) pin(guest, "0000");
        set.accept(sk.realms.economy.net.BuildingRequest.MEASURE, "");
        h.assertTrue(menu.view().log.getFirst().key().equals("alarm"), "Tretí zlý kód je alarm: " + menu.view().log);
        var be = (sk.realms.economy.content.VaultEntity) level.getBlockEntity(o);
        h.assertTrue(!be.open(), "Zlý kód neotvorí");
        guest.closeContainer();

        ServerPlayer friend = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("vault-friend".getBytes()), "Kamarat"));
        friend.setPos(Vec3.atBottomCenterOf(o.south(2)));
        click(h, friend, o);
        h.assertTrue(!be.open(), "Neznámeho bez kódu nepustí");
        set.accept(sk.realms.economy.net.BuildingRequest.ADD, "Kamarat");
        click(h, friend, o);
        h.assertTrue(be.open(), "Pustenému človeku sa otvorí hneď");
        h.assertTrue(!level.getBlockState(o).getCollisionShape(level, o.above()).isEmpty(), "Kým sa krídlo hýbe, je zatvorené");
        h.runAfterDelay(sk.realms.economy.content.VaultEntity.MOVE + 5, () -> {
            h.assertTrue(level.getBlockState(o.above()).getCollisionShape(level, o.above()).isEmpty(), "Otvorom sa dá prejsť");
            for (var p : List.of(boss, guest, friend, thief)) p.setPos(Vec3.atBottomCenterOf(o.south(8)));
            thief.setPos(Vec3.atBottomCenterOf(inside));
            friend.setPos(Vec3.atBottomCenterOf(inside));
            h.assertTrue(sk.realms.economy.world.VaultService.sense(thief, o) && !sk.realms.economy.world.VaultService.sense(friend, o), "Senzor hlási votrelca, pusteného človeka nie");
            set.accept(sk.realms.economy.net.BuildingRequest.MEASURE, "");
            for (var p : List.of(thief, friend)) p.setPos(Vec3.atBottomCenterOf(o.south(8)));
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(!be.open() && !level.getBlockState(o.above()).getCollisionShape(level, o.above()).isEmpty(), "Opustené dvere sa samy zavreli");
            guest.setPos(Vec3.atBottomCenterOf(inside));
            click(h, guest, o);
            h.assertTrue(be.open(), "Zvnútra sa dá vždy vyjsť");
            level.destroyBlock(o, true);
            h.assertTrue(level.getBlockState(o.above(2)).isAir(), "Dvere zmiznú celé");
            thief.gameMode.destroyBlock(wall);
            h.assertTrue(!level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.STONE), "Bez dverí stena chránená nie je");
            h.succeed();
        });
    }

    private static final BlockPos FAR = new BlockPos(-3_000, 0, 3_000), FAR_AUDIT = FAR.offset(0, 0, 400);
    private static final BlockPos FAR_VACANT = new BlockPos(-4_600, 0, 4_600);

    private static ServerLevel far(GameTestHelper h, BlockPos at, int chunks) {
        ServerLevel level = h.getLevel().getServer().overworld();
        for (int x = -chunks; x <= chunks; x++) for (int z = -chunks; z <= chunks; z++) {
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
            level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
        return level;
    }

    private static BlockPos ground(ServerLevel level, BlockPos at) { return at.atY(level.getChunk(at).getHeight(Heightmap.Types.WORLD_SURFACE, at.getX() & 15, at.getZ() & 15) + 1); }

    /** Do každej stavby sa dá vojsť a dôjsť aspoň k polovici zamestnancov. */
    private static void walk(GameTestHelper h) {
        ServerLevel level = far(h, FAR, 4);
        BlockPos o = ground(level, FAR);
        var steps = h.startSequence();
        List<String> bad = new java.util.ArrayList<>();
        for (VenuePlan.Info info : VenuePlan.all()) {
            steps.thenExecuteAfter(1, () -> {
                VenueData.Site s = VenueSite.buildNow(level, info.id(), "", info.id(), "", o, Direction.WEST);
                var walk = new sk.realms.economy.world.VenueWalk(level, s);
                // Na poschodia sa chodí výťahom, návštevníci ostávajú na prízemí.
                long low = VenuePlan.get(info.id()).clerks.stream().filter(c -> c.at().y < 4).count(), clerks = walk.spots.stream().filter(sk.realms.economy.world.VenueWalk.Spot::clerk).count();
                RealmsEconomy.LOGGER.info("PRIECHOD {}: buniek {}, zamestnanci na prízemí {}, dostupní {}, automaty {}", info.id(), walk.size(), low, clerks, walk.spots.size() - clerks);
                if (clerks == 0 || clerks * 2 < low) bad.add(info.id() + " " + clerks + "/" + low);
                VenueSite.razeNow(level, s);
            });
        }
        steps.thenExecute(() -> h.assertTrue(bad.isEmpty(), "K zamestnancom sa nedá dôjsť: " + bad)).thenSucceed();
    }

    /** Hráč sa v každej stavbe dostane na všetky poschodia, vchod má dvere a nič nevisí vo vzduchu. */
    /** Posuvné dvere: pred človekom sa otvoria samy, bez neho sa zavrú, zvieraťu ostanú zavreté. */
    @SuppressWarnings("removal")
    private static void sliding(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var door = sk.realms.economy.content.BuildingContent.SLIDING_DOOR.get();
        sk.realms.economy.content.PanelBlock.placeAt(level, door, at, Direction.SOUTH);
        java.util.function.BooleanSupplier open = () -> level.getBlockState(at).getValue(sk.realms.economy.content.SlidingDoorBlock.OPEN);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.snapTo(Vec3.atBottomCenterOf(at.south(2)));
        level.addFreshEntity(cow);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.CREATIVE);
        p.setPos(Vec3.atBottomCenterOf(at.south(12)));
        h.startSequence().thenIdle(12).thenExecute(() -> h.assertTrue(!open.getAsBoolean() && !level.getBlockState(at).getCollisionShape(level, at).isEmpty(), "Zvieraťu ostanú zavreté"))
                .thenExecute(() -> p.setPos(Vec3.atBottomCenterOf(at.south(2)))).thenWaitUntil(() -> h.assertTrue(open.getAsBoolean() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty(), "Pred človekom sa otvoria"))
                .thenExecute(() -> p.setPos(Vec3.atBottomCenterOf(at.south(12)))).thenWaitUntil(() -> h.assertTrue(!open.getAsBoolean(), "Bez ľudí sa zavrú"))
                .thenExecute(() -> {
                    cow.discard();
                    level.removeBlock(at, false);
                }).thenSucceed();
    }

    private static void audit(GameTestHelper h) {
        ServerLevel level = far(h, FAR_AUDIT, 4);
        BlockPos o = ground(level, FAR_AUDIT);
        var steps = h.startSequence();
        List<String> bad = new java.util.ArrayList<>();
        for (VenuePlan.Info info : VenuePlan.all()) {
            steps.thenExecuteAfter(1, () -> {
                // Testovací svet má dno hneď pod povrchom; budova so suterénom preto stojí na vyvýšenej rovine.
                int up = Math.max(0, level.getMinY() + 1 - o.getY() - info.low());
                net.minecraft.world.level.levelgen.structure.BoundingBox hill = info.lot(o, Direction.SOUTH).inflatedBy(8);
                Iterable<BlockPos> soil = BlockPos.betweenClosed(hill.minX(), o.getY(), hill.minZ(), hill.maxX(), o.getY() + up - 1, hill.maxZ());
                if (up > 0) for (BlockPos q : soil) level.setBlock(q, Blocks.DIRT.defaultBlockState(), 2);
                VenueData.Site s = VenueSite.buildNow(level, info.id(), "", info.id(), "", o.above(up), Direction.SOUTH);
                VenueAudit.Report r = VenueAudit.run(level, s);
                // Kamenárstvo je otvorený dvor, statok a sklad majú bránu bez krídel, dvere sa od nich nečakajú.
                boolean gate = java.util.Set.of("kamenar1", "sklad1", "statok1").contains(info.id());
                if (gate ? r.closed() >= 40 || !r.clerks().isEmpty() || !r.floating().isEmpty() : r.broken()) bad.add(r.toString());
                VenueSite.razeNow(level, s);
                if (up > 0) for (BlockPos q : soil) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            });
        }
        steps.thenExecute(() -> h.assertTrue(bad.isEmpty(), "Stavby s chybami: " + bad)).thenSucceed();
    }

    /** Zatvorený podnik nechá budovu prázdnu, na jej pulte otvorí majiteľ ďalší a ten sa zatvorí aj s budovou. */
    @SuppressWarnings("removal")
    private static void vacant(GameTestHelper h) {
        ServerLevel level = far(h, FAR_VACANT, 3);
        var server = level.getServer();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setServerLevel(level);
        BlockPos o = ground(level, FAR_VACANT);
        p.setPos(Vec3.atBottomCenterOf(o.offset(0, 0, 14)));
        String me = p.getUUID().toString();
        java.util.function.Function<String, sk.realms.economy.core.company.Company> open = name -> {
            var r = sk.realms.economy.world.CompanyService.open(p, name, CompanyType.BAKERY, true, "");
            h.assertTrue(r.ok(), "Podnik nevznikol: " + r.refusal());
            return r.company();
        };
        var first = open.apply("Prvá pec");
        VenueData.Site s = VenueSite.buildNow(level, "pekaren1", first.id(), first.name(), me, o, Direction.SOUTH);
        java.util.function.Supplier<String> board = () -> level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new net.minecraft.world.phys.AABB(o).inflate(20)).stream().map(t -> {
            var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
            t.saveWithoutId(out);
            return out.buildResult().getCompoundOrEmpty("text").toString() + out.buildResult().get("text");
        }).toList().toString();
        BlockPos counter = VenueSite.counter(level, s);
        h.assertTrue(counter != null && sk.realms.economy.world.CommerceService.state(server).shops.shops.containsKey(first.id()), "Pekáreň nemá pult");
        h.assertTrue(sk.realms.economy.world.CompanyService.close(p, first.id(), false).ok() && s.vacant() && s.done() && s.owner.equals(me), "Budova neostala majiteľovi prázdna");
        var next = new sk.realms.economy.core.company.Company[1];
        h.startSequence().thenWaitUntil(() -> h.assertTrue(!board.get().equals("[]") && !board.get().contains("Prvá pec"), "Na tabuli ostalo staré meno: " + board.get())).thenExecute(() -> {
            next[0] = open.apply("Druhá pec");
            h.assertTrue(sk.realms.economy.world.CommerceService.attach(server, next[0].id(), sk.realms.economy.world.CommerceService.key(level, counter)).ok(), "Pult v prázdnej budove nie je voľný");
            h.assertTrue(!s.vacant() && VenueData.get(server).of(next[0].id()).equals(List.of(s)), "Nový podnik budovu neprevzal");
            var tag = com.mojang.serialization.JsonOps.INSTANCE;
            h.assertTrue(VenueData.CODEC.parse(tag, VenueData.CODEC.encodeStart(tag, VenueData.get(server)).getOrThrow()).getOrThrow().of(next[0].id()).size() == 1, "Nový majiteľ sa neuložil");
        }).thenWaitUntil(() -> h.assertTrue(board.get().contains("Druhá pec"), "Na tabuli nie je nové meno: " + board.get())).thenExecute(() ->
                h.assertTrue(sk.realms.economy.world.CompanyService.close(p, next[0].id(), true).ok() && !s.done(), "Podnik sa s búraním nezatvoril"))
                .thenWaitUntil(() -> h.assertTrue(!VenueData.get(server).all().contains(s) && level.getBlockState(counter).isAir(), "Budova sa nezbúrala")).thenSucceed();
    }

    /** Budova cez noc zhasne a zamkne sa, PIN ju otvorí, ráno sa vráti personál a prídu návštevníci. */
    @SuppressWarnings("removal")
    private static void life(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        BlockPos chunk = new BlockPos(-3_000, 0, -3_000);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            level.setChunkForced((chunk.getX() >> 4) + x, (chunk.getZ() >> 4) + z, true);
            level.getChunk((chunk.getX() >> 4) + x, (chunk.getZ() >> 4) + z);
        }
        BlockPos o = chunk.atY(level.getChunk(chunk).getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8) + 1);
        ServerPlayer boss = h.makeMockServerPlayerInLevel(), guest = h.makeMockServerPlayerInLevel();
        VenueData.Site s = VenueSite.buildNow(level, "banka1", "", "Živá banka", boss.getUUID().toString(), o, Direction.SOUTH);
        var info = VenuePlan.info("banka1");
        for (ServerPlayer x : List.of(boss, guest)) {
            x.setGameMode(GameType.SURVIVAL);
            x.setServerLevel(level);
            x.setPos(Vec3.atBottomCenterOf(o.offset(0, 0, info.z1() + 2)));
        }
        VenuePlan plan = VenuePlan.get("banka1");
        BlockPos lamp = null, door = null;
        for (int i = 0; i < plan.pos.length; i++) {
            if (plan.state[i].is(VenueContent.SET.get("biz_lamp").get())) lamp = o.offset(plan.pos[i]);
            if (plan.state[i].getBlock() instanceof net.minecraft.world.level.block.DoorBlock && plan.pos[i].getZ() > 0) door = o.offset(plan.pos[i]);
        }
        BlockPos light = lamp, gate = door;
        h.assertTrue(light != null && gate != null, "Banka 1 má svietidlo aj dvere");
        var set = new Object() {
            void send(int action, String text) { sk.realms.economy.world.VenueAccess.handle(boss, s, new sk.realms.economy.net.BuildingRequest(0, action, text)); }
            boolean blocked(ServerPlayer p) {
                p.setPos(Vec3.atBottomCenterOf(gate.south()));
                return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, gate,
                        new BlockHitResult(Vec3.atCenterOf(gate), Direction.SOUTH, gate, false))).isCanceled();
            }
            long staff() {
                return level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(o).inflate(20), v -> !(v instanceof sk.realms.economy.content.VenueVisitor)).size();
            }
        };
        sk.realms.economy.world.VenueAccess.handle(guest, s, new sk.realms.economy.net.BuildingRequest(0, sk.realms.economy.net.BuildingRequest.HOURS, "1"));
        set.send(sk.realms.economy.net.BuildingRequest.HOURS, "2");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.getBlockState(light).getLightEmission(level, light) == 0 && set.staff() == 0, "Zatvorená banka zhasne a personál odíde")).thenExecute(() -> {
            h.assertTrue(set.blocked(guest) && !(guest.containerMenu instanceof sk.realms.economy.menu.PinMenu), "Zatvorené dvere bez kódu cudzieho nepustia");
            h.assertTrue(!set.blocked(boss), "Majiteľ smie dnu vždy");
            set.send(sk.realms.economy.net.BuildingRequest.PIN, "4321");
            h.assertTrue(set.blocked(guest) && guest.containerMenu instanceof sk.realms.economy.menu.PinMenu, "Dvere si pýtajú PIN");
            pin(guest, "4321");
            h.assertTrue(level.getBlockState(gate).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "Správny PIN otvorí dvere");
            h.assertTrue(sk.realms.economy.world.VenueAccess.view(level.getServer(), s).log.getFirst().key().equals("pin"), "Vstup je v zázname");
            var again = VenueData.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, VenueData.get(level.getServer())).getOrThrow().toString();
            h.assertTrue(again.contains("4321") && VenueData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(again)).isSuccess(), "Prístup sa uloží so svetom");
            set.send(sk.realms.economy.net.BuildingRequest.HOURS, "1");
        }).thenWaitUntil(() -> h.assertTrue(level.getBlockState(light).getLightEmission(level, light) == 15 && set.staff() == plan.clerks.size(), "Otvorená banka svieti a personál je späť"))
                .thenWaitUntil(() -> h.assertTrue(sk.realms.economy.world.VenueAccess.view(level.getServer(), s).served > 0, "Návštevník ešte neprišiel k pultu"))
                .thenExecute(() -> VenueSite.razeNow(level, s)).thenSucceed();
    }
}

package sk.realms.economy.dev;

import com.mojang.serialization.JsonOps;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.CentralConfig;
import sk.realms.economy.content.CentralBlock;
import sk.realms.economy.content.CentralBlockEntity;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.CentralBookMenu;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.DepositBoxMenu;
import sk.realms.economy.menu.PinMenu;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.menu.NotesMenu;
import sk.realms.economy.world.CentralBankData;
import sk.realms.economy.world.CentralBankPlan;
import sk.realms.economy.world.CentralBankService;
import sk.realms.economy.world.CentralBankSite;
import sk.realms.economy.world.EconomyService;

/** GameTesty budovy centrálnej banky: stavba, priechodnosť, služby, trezor, schránky a ochrana. */
public final class CentralBankGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD = TESTS.register("central_build", () -> CentralBankGameTests::build);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WALK = TESTS.register("central_walk", () -> CentralBankGameTests::walk);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SERVICES = TESTS.register("central_services", () -> CentralBankGameTests::services);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOX = TESTS.register("central_box", () -> CentralBankGameTests::box);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD = TESTS.register("central_guard", () -> CentralBankGameTests::guard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GONE = TESTS.register("central_gone", () -> CentralBankGameTests::gone);

    private CentralBankGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    /** Budova stojí raz, ďaleko od ostatných testov. */
    private static BlockPos site(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        CentralBankData d = CentralBankData.get(level.getServer());
        // Hráč v teste nestojí pri budove, preto si jej entity vyžiada test sám.
        for (int x = 122; x <= 128; x++) for (int z = 122; z <= 128; z++) level.setChunkForced(x, z, true);
        if (!d.finished()) CentralBankSite.buildNow(level, new BlockPos(2_000, level.getChunk(125, 125).getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0) + 1, 2_000));
        return d.origin();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper h, BlockPos at, long money) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setServerLevel(h.getLevel().getServer().overworld());
        p.setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
        String account = EconomyService.account(p).id();
        if (money > 0) EconomyService.state(p.level().getServer()).ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, money, "test", null, 0, 0);
        return p;
    }

    private static BlockPos find(ServerLevel level, BlockPos o, CentralBlock.Role role) {
        CentralBankPlan plan = CentralBankPlan.get();
        for (int i = 0; i < plan.pos.length; i++) {
            if (plan.state[i].getBlock() instanceof CentralBlock b && b.role() == role && level.getBlockState(o.offset(plan.pos[i])).is(b)) return o.offset(plan.pos[i]);
        }
        throw new IllegalStateException("Chýba " + role);
    }

    private static void build(GameTestHelper h) {
        site(h);
        h.runAfterDelay(60, () -> built(h));
    }

    private static void built(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel().getServer().overworld();
        CentralBankPlan plan = CentralBankPlan.get();
        int live = 0;
        for (int i = 0; i < plan.pos.length; i++) {
            BlockPos p = o.offset(plan.pos[i]);
            BlockState s = level.getBlockState(p);
            h.assertTrue(s.is(plan.state[i].getBlock()), "Na " + plan.pos[i] + " má byť " + plan.state[i] + ", je " + s);
            if (level.getBlockEntity(p) instanceof CentralBlockEntity) live++;
        }
        h.assertTrue(live == 10, "Štyri hodiny, štyri okienka, tabuľa a trezor; je ich " + live);
        for (CentralBlock.Role r : CentralBlock.Role.values()) find(level, o, r);
        CentralBankSite.clerks(level, o);
        CentralBankSite.clerks(level, o);
        int people = level.getEntitiesOfClass(Villager.class, new AABB(o).inflate(30), v -> v.entityTags().contains(CentralBankSite.CLERK_TAG)).size();
        h.assertTrue(people == plan.clerks.size(), "Zamestnancov má byť " + plan.clerks.size() + ", je " + people);
        h.succeed();
    }

    /** Svet s budovou z minulosti ju zbúra: ostane rovná tráva bez zamestnancov a veci zo schránky má hráč pri sebe. */
    private static void gone(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        for (int x = 122; x <= 128; x++) for (int z = 159; z <= 166; z++) level.setChunkForced(x, z, true);
        BlockPos o = new BlockPos(2_000, level.getChunk(125, 162).getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0) + 1, 2_600);
        CentralBankData d = new CentralBankData();
        CentralBankSite.buildNow(level, d, o);
        h.assertTrue(d.finished() && !level.getBlockState(o.offset(CentralBankPlan.get().pos[0])).isAir(), "Stará budova stojí");
        ServerPlayer p = player(h, h.absolutePos(BlockPos.ZERO), 0);
        d.box(p.getUUID()).setItem(3, new ItemStack(Items.DIAMOND, 7));
        CentralBankSite.razeNow(level, d);
        h.assertTrue(d.origin() == null && !d.finished(), "Budova už nemá miesto");
        for (BlockPos q : CentralBankPlan.get().pos) {
            BlockState s = level.getBlockState(o.offset(q));
            h.assertTrue(q.getY() >= 0 ? s.isAir() : q.getY() == -1 ? s.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) : s.isSolidRender(), "Po budove ostalo na " + q + ": " + s);
        }
        h.assertTrue(level.getEntitiesOfClass(Villager.class, new AABB(o).inflate(40), v -> v.entityTags().contains(CentralBankSite.CLERK_TAG)).isEmpty(), "Zamestnanci zmizli s budovou");
        d.giveBack(level.getServer());
        d.giveBack(level.getServer());
        h.assertTrue(p.getInventory().countItem(Items.DIAMOND) == 7 && !d.rented(p.getUUID()), "Veci zo schránky má hráč raz");
        h.succeed();
    }

    private static CentralBlockEntity vault(ServerLevel level, BlockPos o, boolean open) {
        CentralBlockEntity be = null;
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-3, 3, -10), o.offset(3, 8, -10))) if (level.getBlockEntity(q) instanceof CentralBlockEntity b) be = b;
        if (be == null) throw new IllegalStateException("Trezor nemá dvere");
        if (be.open() != open) {
            be.toggle();
            for (int i = 0; i < CentralBlockEntity.MOVE; i++) be.tick(CentralBlock.Role.DOOR);
        }
        return be;
    }

    /** Posuvné dvere vchodu sa rozostúpia; vráti počet voľných buniek v nich. */
    private static int entrance(ServerLevel level, BlockPos o) {
        int n = 0;
        CentralBankPlan plan = CentralBankPlan.get();
        for (int i = 0; i < plan.pos.length; i++) {
            if (!(plan.state[i].getBlock() instanceof sk.realms.economy.content.SlidingDoorBlock)) continue;
            BlockPos p = o.offset(plan.pos[i]);
            if (level.getBlockEntity(p) instanceof sk.realms.economy.content.SlidingDoorEntity door) door.move(true);
        }
        for (int i = 0; i < plan.pos.length; i++) {
            if (plan.state[i].getBlock() instanceof sk.realms.economy.content.SlidingDoorBlock && level.getBlockState(o.offset(plan.pos[i])).getValue(sk.realms.economy.content.SlidingDoorBlock.OPEN)) n++;
        }
        return n;
    }

    /** Prejde budovu ako hráč (0,6 × 1,8 bloku, výskok najviac 1,25) od námestia ku každej službe. */
    private static void walk(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel().getServer().overworld();
        vault(level, o, false);
        h.assertTrue(entrance(level, o) == 9, "Vchod má mať posuvné dvere 3 × 3, ktoré sa celé otvoria");
        double[] vaultFloor = {0, -3, 1.5}, back = {-5, 3, -12};
        Set<Long> closed = reach(level, o);
        h.assertTrue(!has(closed, vaultFloor, 1.5) && !has(closed, back, 1.5), "Cez zatvorený trezor sa nesmie prejsť");
        vault(level, o, true);
        Set<Long> seen = reach(level, o);
        double[][] goals = {{5.5, 3, -6}, {5.5, 3, -1}, {-5.5, 3, -6}, {-5.5, 3, -1}, {0, 3, 3}, {6.5, 3, 8}, vaultFloor, {6, -3, -4}, {-6, -3, -4}, back, {0, 10, -10}, {5, 10, 4}, {-8, 10, -5}, {0, 10, 7.5}};
        for (double[] g : goals) h.assertTrue(has(seen, g, 1.5), "Hráč sa nedostane na " + g[0] + " " + g[1] + " " + g[2]);
        vault(level, o, false);
        h.succeed();
    }

    private static boolean has(Set<Long> seen, double[] g, double r) {
        return seen.stream().anyMatch(k -> {
            BlockPos p = BlockPos.of(k);
            return Math.abs(p.getX() / 2.0 - g[0]) <= r && Math.abs(p.getZ() / 2.0 - g[2]) <= r && Math.abs(p.getY() / 8.0 - g[1]) <= .75;
        });
    }

    /** Body dosiahnuteľné chôdzou; kľúč je poloha voči budove v krokoch 1/2 × 1/8 × 1/2 bloku. */
    private static Set<Long> reach(ServerLevel level, BlockPos o) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(new BlockPos(1, 0, 60)));
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p.getX() + d[0], z = p.getZ() + d[1];
                if (Math.abs(x) > 34 || z < -30 || z > 60) continue;
                boolean free = false;
                for (int y = p.getY() + 10; y >= p.getY() - 24; y--) {
                    boolean fits = level.noCollision(body(o, x, y, z));
                    if (free && !fits) {
                        BlockPos n = new BlockPos(x, y + 1, z);
                        if (seen.add(n.asLong())) todo.add(n);
                        break;
                    }
                    if (y <= p.getY() && !fits) break;
                    free = fits;
                }
            }
        }
        return seen;
    }

    private static AABB body(BlockPos o, int x, int y, int z) {
        double a = o.getX() + x / 2.0, b = o.getY() + y / 8.0 + .001, c = o.getZ() + z / 2.0;
        return new AABB(a - .299, b, c - .299, a + .299, b + 1.8, c + .299);
    }

    private static void services(GameTestHelper h) {
        site(h);
        h.runAfterDelay(60, () -> served(h));
    }

    private static void served(GameTestHelper h) {
        BlockPos o = site(h);
        ServerPlayer p = player(h, o.offset(5, 3, -6), 0);
        ServerLevel level = p.level();
        opens(h, p, o, CentralBlock.Role.BUYBACK, CounterMenu.class);
        opens(h, p, o, CentralBlock.Role.REGISTER, FinanceMenu.class);
        opens(h, p, o, CentralBlock.Role.DESK, CentralBookMenu.class);
        opens(h, p, o, CentralBlock.Role.SHELF, CentralBookMenu.class);
        opens(h, p, o, CentralBlock.Role.WRITING, CentralBookMenu.class);
        opens(h, p, o, CentralBlock.Role.RATE, CentralBookMenu.class);
        h.assertTrue(((CentralBookMenu) p.containerMenu).view().rateBps == EconomyService.state(level.getServer()).centralBank().baseRateBps(), "Kniha ukazuje skutočnú sadzbu");
        CentralBankService.use(p, find(level, o, CentralBlock.Role.CITY), CentralBlock.Role.CITY);

        // Výmena zachová hodnotu a pri plnom inventári nič nevypadne.
        opens(h, p, o, CentralBlock.Role.EXCHANGE, NotesMenu.class);
        NotesMenu notes = (NotesMenu) p.containerMenu;
        notes.getSlot(0).set(new ItemStack(EconomyContent.BANKNOTE_100.get(), 3));
        h.assertTrue(notes.clickMenuButton(p, NotesMenu.SPLIT) && cash(p, notes) == 300, "Rozmenenie musí zachovať 300 €");
        h.assertTrue(!notes.clickMenuButton(p, NotesMenu.SPLIT), "Prázdna priehradka sa nedá rozmeniť");
        for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        notes.getSlot(0).set(new ItemStack(EconomyContent.BANKNOTE_1.get(), 64));
        h.assertTrue(!notes.clickMenuButton(p, NotesMenu.MERGE) && cash(p, notes) == 64, "Bez miesta sa nemení");
        p.getInventory().setItem(5, ItemStack.EMPTY);
        h.assertTrue(notes.clickMenuButton(p, NotesMenu.MERGE) && cash(p, notes) == 64 && notes.inputStack().getCount() == 4, "64 × 1 € = 6 × 10 € a 4 × 1 €");
        p.closeContainer();

        BlockPos seat = find(level, o, CentralBlock.Role.SEAT);
        CentralBankService.use(p, seat, CentralBlock.Role.SEAT);
        h.assertTrue(p.getVehicle() instanceof CentralSeat, "Na lavicu sa dá sadnúť");
        p.stopRiding();
        h.succeed();
    }

    private static long cash(ServerPlayer p, NotesMenu m) {
        long sum = EconomyService.cashValue(m.inputStack());
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) sum += EconomyService.cashValue(s);
        return sum;
    }

    private static void opens(GameTestHelper h, ServerPlayer p, BlockPos o, CentralBlock.Role role, Class<? extends AbstractContainerMenu> menu) {
        BlockPos at = find(p.level(), o, role);
        p.setPos(at.getX() + .5, at.getY(), at.getZ() + 1.5);
        CentralBankService.use(p, at, role);
        h.assertTrue(menu.isInstance(p.containerMenu) && p.containerMenu.stillValid(p), role + " má otvoriť " + menu.getSimpleName());
    }

    private static void box(GameTestHelper h) {
        BlockPos o = site(h);
        var ledger = EconomyService.state(h.getLevel().getServer()).ledger();
        ServerPlayer poor = player(h, o, 0), rich = player(h, o, 500);
        opens(h, poor, o, CentralBlock.Role.BOX, DepositBoxMenu.class);
        poor.containerMenu.clickMenuButton(poor, DepositBoxMenu.RENT);
        CentralBankData data = CentralBankData.get(h.getLevel().getServer());
        h.assertTrue(!data.rented(poor.getUUID()) && !poor.containerMenu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "Bez peňazí schránka nie je");
        opens(h, rich, o, CentralBlock.Role.BOX, DepositBoxMenu.class);
        rich.containerMenu.clickMenuButton(rich, DepositBoxMenu.RENT);
        rich.containerMenu.clickMenuButton(rich, DepositBoxMenu.RENT);
        long left = EconomyService.account(rich).balance();
        h.assertTrue(left == 500 - CentralConfig.boxFee() && ledger.checksum() == 0, "Poplatok sa strhne práve raz, ostalo " + left);
        rich.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        rich.containerMenu.quickMoveStack(rich, DepositBoxMenu.RENT + CentralBankData.BOX_SIZE + 27);
        h.assertTrue(data.box(rich.getUUID()).getItem(0).getCount() == 7 && rich.getInventory().getItem(0).isEmpty(), "Diamanty sú v schránke a nie v inventári");
        rich.closeContainer();
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        CentralBankData loaded = CentralBankData.CODEC.parse(ops, CentralBankData.CODEC.encodeStart(ops, data).getOrThrow()).getOrThrow();
        h.assertTrue(loaded.finished() && loaded.origin().equals(o) && loaded.rented(rich.getUUID()) && !loaded.rented(poor.getUUID())
                && loaded.box(rich.getUUID()).getItem(0).is(Items.DIAMOND) && loaded.box(rich.getUUID()).getItem(0).getCount() == 7, "Schránka prežije uloženie");
        opens(h, rich, o, CentralBlock.Role.BOX, DepositBoxMenu.class);
        h.assertTrue(rich.containerMenu.getSlot(0).getItem().getCount() == 7, "Po znovuotvorení sú diamanty na mieste");
        rich.closeContainer();
        CentralBlockEntity door = vault(h.getLevel(), o, false);
        opens(h, rich, o, CentralBlock.Role.VAULT, PinMenu.class);
        for (int digit : new int[] {9, 0, 3, 1}) rich.containerMenu.clickMenuButton(rich, digit);
        h.assertTrue(door.open(), "Zvolený PIN otvorí trezor");
        for (int i = 0; i < CentralBlockEntity.MOVE; i++) door.tick(CentralBlock.Role.DOOR);
        CentralBankService.use(rich, find(h.getLevel(), o, CentralBlock.Role.VAULT), CentralBlock.Role.VAULT);
        h.assertTrue(!door.open(), "Zavrieť sa dá bez kódu");
        for (int i = 0; i < CentralBlockEntity.MOVE; i++) door.tick(CentralBlock.Role.DOOR);
        opens(h, rich, o, CentralBlock.Role.VAULT, PinMenu.class);
        for (int digit : new int[] {1, 1, 1, 1}) rich.containerMenu.clickMenuButton(rich, digit);
        h.assertTrue(!door.open() && rich.containerMenu instanceof PinMenu, "Zlý PIN trezor neotvorí");
        for (int digit : new int[] {9, 0, 3, 1}) rich.containerMenu.clickMenuButton(rich, digit);
        h.assertTrue(door.open(), "Správny PIN otvorí trezor");
        for (int i = 0; i < CentralBlockEntity.MOVE; i++) door.tick(CentralBlock.Role.DOOR);
        vault(h.getLevel(), o, false);
        h.succeed();
    }

    private static void guard(GameTestHelper h) {
        BlockPos o = site(h);
        BlockPos wall = o.offset(11, 5, -14), grass = o.offset(-20, -1, -10), outside = o.offset(CentralBankPlan.get().x1 + 1, -1, 0);
        ServerPlayer p = player(h, wall.offset(2, 0, 0), 0);
        ServerLevel level = p.level();
        for (BlockPos q : new BlockPos[] {wall, grass}) {
            BlockState before = level.getBlockState(q);
            p.gameMode.destroyBlock(q);
            h.assertTrue(!before.isAir() && level.getBlockState(q) == before, "Hráč nesmie rozbiť " + before);
        }
        p.gameMode.destroyBlock(outside);
        h.assertTrue(level.getBlockState(outside).isAir(), "Vedľa pozemku sa kopať smie");
        level.setBlockAndUpdate(outside, Blocks.GRASS_BLOCK.defaultBlockState());
        BlockState before = level.getBlockState(wall);
        level.explode(null, wall.getX() + 2.5, wall.getY(), wall.getZ(), 6F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertTrue(level.getBlockState(wall) == before, "Výbuch banke neublíži");
        h.succeed();
    }
}

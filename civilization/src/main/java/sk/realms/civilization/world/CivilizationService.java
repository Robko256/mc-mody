package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.WarehouseBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Names;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.menu.TownHallMenu;

/**
 * Herné operácie Civilization na serveri. Simulácia osady beží len vtedy, keď je jej radnica načítaná
 * (hráč je nablízku): denná dávka raz za herný deň (jedlo, príchod obyvateľa, bývanie), kontrola tiel
 * obyvateľov raz za sekundu. Pri vypnutej hre ani mimo dosahu sa nič nepočíta.
 */
public final class CivilizationService {
    public static final long TICKS_PER_DAY = 24_000L;
    public static final int SKINS = 12;
    private static final Set<UUID> PENDING_SCAN = new HashSet<>();

    private CivilizationService() {
    }

    // ------------------------------------------------------------------ prístup k dátam

    public static CivilizationState state(MinecraftServer server) {
        return CivSavedData.get(server).state();
    }

    static void dirty(MinecraftServer server) {
        CivSavedData.get(server).setDirty();
    }

    /** Herný deň = odohraný čas sveta / 24000 (spánok ani /time ho neposúvajú). */
    public static long day(MinecraftServer server) {
        return server.overworld().getGameTime() / TICKS_PER_DAY;
    }

    public static Component displayName(Settlement s) {
        return s.name().isEmpty() ? Component.translatable("realms_civilization.settlement.default", s.ownerName()) : Component.literal(s.name());
    }

    // ------------------------------------------------------------------ založenie a radnica

    /** Dôvod, prečo tu hráč nemôže položiť radnicu ({@code null} = môže). */
    public static String placementProblem(ServerPlayer player, BlockPos pos, int radius) {
        Level level = player.level();
        if (level.dimension() != Level.OVERWORLD) return "realms_civilization.found.overworld_only";
        CivilizationState state = state(player.level().getServer());
        Optional<Settlement> own = state.ownedBy(player.getUUID());
        if (own.isPresent()) {
            Settlement s = own.get();
            if (s.townHall()) return "realms_civilization.found.already_have";
            if (!s.contains(pos)) return "realms_civilization.found.outside_own";
            return null;
        }
        for (Settlement s : state.settlements()) {
            if (s.overlaps(pos, radius)) return "realms_civilization.found.too_close";
        }
        return null;
    }

    public static void townHallPlaced(ServerPlayer player, BlockPos pos) {
        MinecraftServer server = player.level().getServer();
        Optional<Settlement> own = state(server).ownedBy(player.getUUID());
        if (own.isPresent()) {
            Settlement s = own.get();
            if (!s.townHall() && s.contains(pos)) {
                s.setTownHall(true);
                s.setCenter(pos);
                dirty(server);
                player.sendSystemMessage(Component.translatable("realms_civilization.found.relinked", displayName(s)));
            }
            return;
        }
        found(player, pos, CivilizationConfig.territoryRadius());
    }

    /** Založí osadu: radnica = stred územia, dvaja zakladajúci obyvatelia, kronika pre zakladateľa. */
    public static Settlement found(ServerPlayer player, BlockPos pos, int radius) {
        MinecraftServer server = player.level().getServer();
        CivilizationState state = state(server);
        long day = day(server);
        Settlement s = new Settlement(UUID.randomUUID(), "", player.getUUID(), player.getGameProfile().name(), pos, radius, day);
        state.addSettlement(s);
        Random rng = new Random(s.id().getLeastSignificantBits() ^ server.overworld().getGameTime());
        boolean firstFemale = rng.nextBoolean();
        String surname = Names.surname(rng, false);
        addCitizen(server, s, rng, firstFemale, Role.FOUNDER, surname, 24 + rng.nextInt(10));
        addCitizen(server, s, rng, !firstFemale, Role.FOUNDER, surname, 23 + rng.nextInt(10));
        ServerLevel level = (ServerLevel) player.level();
        rescan(level, s);
        ensureBodies(level, s);
        dirty(server);
        ItemStack chronicle = new ItemStack(CivContent.CHRONICLE.get());
        if (!player.getInventory().add(chronicle)) player.drop(chronicle, false);
        player.sendSystemMessage(Component.translatable("realms_civilization.found.done", displayName(s), radius * 2 + 1));
        return s;
    }

    /** Nový obyvateľ osady (zakladateľ alebo prisťahovalec). Zakladatelia sú pár s rovnakým priezviskom. */
    static Citizen addCitizen(MinecraftServer server, Settlement s, Random rng, boolean female, Role role, String familySurname, int age) {
        String surname = familySurname != null ? (female ? Names.feminine(familySurname) : familySurname) : Names.surname(rng, female);
        int skin = rng.nextInt(SKINS / 2) * 2 + (female ? 1 : 0);
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), surname, female, skin, age,
                server.overworld().getGameTime(), role);
        state(server).addCitizen(c);
        dirty(server);
        return c;
    }

    /** Len vývoj (snímky z hry): obyvateľ s konkrétnym vzhľadom. */
    public static Citizen devAddCitizen(MinecraftServer server, Settlement s, int skin, Role role) {
        Random rng = new Random(31L * skin + s.citizens().size());
        boolean female = skin % 2 == 1;
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), Names.surname(rng, female), female, skin,
                18 + rng.nextInt(40), server.overworld().getGameTime(), role);
        state(server).addCitizen(c);
        dirty(server);
        return c;
    }

    public static void townHallRemoved(ServerLevel level, BlockPos pos) {
        for (Settlement s : state(level.getServer()).settlements()) {
            if (s.center().equals(pos) && s.townHall()) {
                s.setTownHall(false);
                dirty(level.getServer());
            }
        }
    }

    /** Radnicu a sklad v cudzej osade rozbije len vlastník (alebo hráč v tvorivom režime s oprávnením). */
    public static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        Optional<Settlement> s = state(player.level().getServer()).at(pos);
        if (s.isEmpty() || s.get().owner().equals(player.getUUID())) return true;
        return player.isCreative() && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    public static void openTownHall(ServerPlayer player, BlockPos pos) {
        Optional<Settlement> s = state(player.level().getServer()).at(pos).filter(x -> x.center().equals(pos));
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.town_hall.not_linked"));
            return;
        }
        open(player, s.get(), pos);
    }

    public static void openChronicle(ServerPlayer player) {
        Optional<Settlement> s = state(player.level().getServer()).ownedBy(player.getUUID());
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.chronicle.no_settlement"));
            return;
        }
        open(player, s.get(), null);
    }

    private static void open(ServerPlayer player, Settlement s, BlockPos hall) {
        UUID id = s.id();
        player.openMenu(new SimpleMenuProvider((cid, inv, p) -> new TownHallMenu(cid, inv, id, hall), displayName(s)));
        if (player.containerMenu instanceof TownHallMenu menu) menu.sendSnapshot(player);
    }

    // ------------------------------------------------------------------ postele a sklady

    public static void markRescan(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return;
        state(level.getServer()).at(pos).ifPresent(s -> PENDING_SCAN.add(s.id()));
    }

    /**
     * Prejde načítané chunky územia a zapíše postele (hlavová časť) a sklady. V nenačítaných chunkoch
     * ponechá posledný známy stav. Potom priradí bývanie.
     */
    public static void rescan(ServerLevel level, Settlement s) {
        BlockPos c = s.center();
        int r = s.radius();
        int minCx = (c.getX() - r) >> 4, maxCx = (c.getX() + r) >> 4, minCz = (c.getZ() - r) >> 4, maxCz = (c.getZ() + r) >> 4;
        Set<Long> loaded = new HashSet<>();
        List<BlockPos> beds = new ArrayList<>();
        List<BlockPos> warehouses = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                loaded.add(net.minecraft.world.level.ChunkPos.pack(cx, cz));
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (!s.contains(p)) continue;
                    if (be instanceof BedBlockEntity) {
                        BlockState st = be.getBlockState();
                        if (st.getBlock() instanceof BedBlock && st.getValue(BedBlock.PART) == BedPart.HEAD) beds.add(p.immutable());
                    } else if (be instanceof WarehouseBlockEntity) {
                        warehouses.add(p.immutable());
                    }
                }
            }
        }
        // Posteľ, v ktorej má hráč bod oživenia, je jeho: obyvatelia ju nedostanú.
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            ServerPlayer.RespawnConfig respawn = player.getRespawnConfig();
            BlockPos at = respawn == null || respawn.respawnData().globalPos().dimension() != Level.OVERWORLD ? null : respawn.respawnData().globalPos().pos();
            if (at != null && s.contains(at)) s.playerBeds().put(player.getUUID(), at.immutable());
            else s.playerBeds().remove(player.getUUID());
        }
        s.playerBeds().values().removeIf(p -> loaded.contains(net.minecraft.world.level.ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4)) && !beds.contains(p));
        beds.removeAll(s.playerBeds().values());
        keepUnloaded(s.beds(), loaded, beds);
        beds.removeAll(s.playerBeds().values());
        keepUnloaded(s.warehouses(), loaded, warehouses);
        s.beds().clear();
        s.beds().addAll(beds);
        s.warehouses().clear();
        s.warehouses().addAll(warehouses);
        Housing.assign(s, state(level.getServer()).citizensOf(s));
        dirty(level.getServer());
    }

    private static void keepUnloaded(List<BlockPos> old, Set<Long> loaded, List<BlockPos> into) {
        for (BlockPos p : old) {
            if (!loaded.contains(net.minecraft.world.level.ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4)) && !into.contains(p)) into.add(p);
        }
    }

    /** Hráč si zmenil bod oživenia: prepočítaj postele osád, ktorých sa to týka. */
    public static void respawnChanged(MinecraftServer server, UUID player, BlockPos newSpawn) {
        for (Settlement s : state(server).settlements()) {
            if (s.playerBeds().containsKey(player) || newSpawn != null && s.contains(newSpawn)) PENDING_SCAN.add(s.id());
        }
    }

    public static boolean allWarehousesLoaded(ServerLevel level, Settlement s) {
        for (BlockPos p : s.warehouses()) if (!level.isLoaded(p)) return false;
        return true;
    }

    /**
     * Stav skladov osady. Ak sú všetky sklady načítané, spočíta sa naživo a zapamätá; inak sa vráti posledný
     * známy stav (hráč s kronikou ďaleko od osady nesmie vidieť „prázdny sklad“).
     */
    public static Settlement.StockCache stockState(ServerLevel level, Settlement s) {
        if (!allWarehousesLoaded(level, s)) return s.stockCache();
        int[] slots = slots(level, s);
        List<Settlement.StockCache.Line> lines = new ArrayList<>();
        stock(level, s).entrySet().stream()
                .sorted(Map.Entry.<Item, Long>comparingByValue(java.util.Comparator.reverseOrder()))
                .limit(64)
                .forEach(e -> lines.add(new Settlement.StockCache.Line(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getKey()).toString(), e.getValue())));
        Settlement.StockCache now = new Settlement.StockCache(foodInStock(level, s), slots[0], slots[1], lines);
        if (!now.equals(s.stockCache())) {
            s.setStockCache(now);
            dirty(level.getServer());
        }
        return now;
    }

    /** Načítané sklady osady (nenačítané sa nedajú čítať ani z nich jesť). */
    public static List<WarehouseBlockEntity> warehouses(ServerLevel level, Settlement s) {
        List<WarehouseBlockEntity> out = new ArrayList<>();
        for (BlockPos p : s.warehouses()) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WarehouseBlockEntity be) out.add(be);
        }
        return out;
    }

    public static int nutrition(ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        return food == null ? 0 : food.nutrition();
    }

    public static long foodInStock(ServerLevel level, Settlement s) {
        long sum = 0;
        for (WarehouseBlockEntity be : warehouses(level, s)) {
            for (int i = 0; i < be.getContainerSize(); i++) {
                ItemStack st = be.getItem(i);
                sum += (long) nutrition(st) * st.getCount();
            }
        }
        return sum;
    }

    /** Súhrn zásob všetkých skladov osady (najväčšie položky prvé). */
    public static Map<Item, Long> stock(ServerLevel level, Settlement s) {
        Map<Item, Long> sum = new LinkedHashMap<>();
        for (WarehouseBlockEntity be : warehouses(level, s)) {
            for (int i = 0; i < be.getContainerSize(); i++) {
                ItemStack st = be.getItem(i);
                if (!st.isEmpty()) sum.merge(st.getItem(), (long) st.getCount(), Long::sum);
            }
        }
        return sum;
    }

    public static int[] slots(ServerLevel level, Settlement s) {
        int used = 0, total = 0;
        for (WarehouseBlockEntity be : warehouses(level, s)) {
            total += be.getContainerSize();
            for (int i = 0; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) used++;
        }
        return new int[]{used, total};
    }

    // ------------------------------------------------------------------ telá obyvateľov

    public static void bodyLost(MinecraftServer server, UUID citizenId, UUID entity) {
        Citizen c = state(server).citizen(citizenId);
        if (c != null && entity.equals(c.body())) {
            c.setBody(null);
            dirty(server);
        }
    }

    /** Pripustí do sveta len telo, ktoré patrí existujúcemu obyvateľovi (žiadne duplikáty ani siroty). */
    public static boolean acceptBody(ServerLevel level, CitizenEntity entity) {
        if (entity.citizenId() == null) return false;
        Citizen c = state(level.getServer()).citizen(entity.citizenId());
        return c != null && entity.getUUID().equals(c.body());
    }

    /** Vytvorí chýbajúce telá pri radnici (nový obyvateľ, zaniknuté telo). */
    public static void ensureBodies(ServerLevel level, Settlement s) {
        if (!level.isLoaded(s.center())) return;
        for (Citizen c : state(level.getServer()).citizensOf(s)) {
            if (c.body() != null) continue;
            CitizenEntity e = CivContent.CITIZEN.get().create(level, EntitySpawnReason.EVENT);
            if (e == null) continue;
            BlockPos at = spawnSpot(level, s.center(), c.id().hashCode());
            e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
            e.bind(c, s);
            c.setBody(e.getUUID());
            level.addFreshEntity(e);
            dirty(level.getServer());
        }
    }

    /** Bezpečné miesto vedľa radnice: pevná zem, dva voľné bloky nad ňou. */
    static BlockPos spawnSpot(ServerLevel level, BlockPos center, int salt) {
        int[][] ring = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {-2, -2}, {2, -2}, {-2, 2}, {3, 0}, {0, 3}, {-3, 0}, {0, -3}};
        int start = Math.floorMod(salt, ring.length);
        for (int i = 0; i < ring.length; i++) {
            int[] d = ring[(start + i) % ring.length];
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = center.offset(d[0], dy, d[1]);
                if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
                        && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                    return p;
                }
            }
        }
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.offset(2, 0, 0));
    }

    // ------------------------------------------------------------------ simulácia

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CivilizationState state = state(server);
        if (!PENDING_SCAN.isEmpty()) {
            for (UUID id : List.copyOf(PENDING_SCAN)) {
                Settlement s = state.settlement(id);
                if (s != null) rescan(level, s);
            }
            PENDING_SCAN.clear();
        }
        long day = day(server);
        boolean newDay = state.lastProcessedDay() < day;
        if (newDay) {
            state.setLastProcessedDay(day);
            dirty(server);
        }
        if (!newDay && server.getTickCount() % 20 != 0) return;
        for (Settlement s : state.settlements()) {
            if (!level.isLoaded(s.center())) continue;
            if (newDay) runDay(level, s, day);
            ensureBodies(level, s);
        }
    }

    /** Denná dávka jednej osady: bývanie, jedlo zo skladu, príchod prisťahovalca. */
    public static void runDay(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        rescan(level, s);
        List<Citizen> citizens = state(server).citizensOf(s);
        int per = CivilizationConfig.nutritionPerDay();
        // Jedlo sa odpočíta len vtedy, keď sú všetky sklady načítané; inak by obyvatelia „hladovali“ pri plnom sklade.
        if (allWarehousesLoaded(level, s)) eat(level, s, citizens, per);
        long food = stockState(level, s).food();
        Migration.Status status = Migration.decide(s, citizens.size(), food, day, per, CivilizationConfig.foodReserveDays(), CivilizationConfig.maxPopulation());
        if (status == Migration.Status.ARRIVES) {
            Random rng = new Random(s.id().getMostSignificantBits() ^ day * 31L);
            Citizen c = addCitizen(server, s, rng, rng.nextBoolean(), Role.SETTLER, null, 18 + rng.nextInt(30));
            s.setLastArrivalDay(day);
            Housing.assign(s, state(server).citizensOf(s));
            ensureBodies(level, s);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner());
            if (owner != null) owner.sendSystemMessage(Component.translatable("realms_civilization.migration.arrived", c.fullName(), displayName(s)));
        }
        dirty(server);
    }

    /** Každý obyvateľ zje dennú dávku zo skladov osady; kto nedostal, je hladný (zatiaľ bez ďalších následkov). */
    static void eat(ServerLevel level, Settlement s, List<Citizen> citizens, int per) {
        List<WarehouseBlockEntity> stores = warehouses(level, s);
        List<FoodStore.Slot> slots = new ArrayList<>();
        List<int[]> where = new ArrayList<>();
        for (int w = 0; w < stores.size(); w++) {
            WarehouseBlockEntity be = stores.get(w);
            for (int i = 0; i < be.getContainerSize(); i++) {
                ItemStack st = be.getItem(i);
                int n = nutrition(st);
                if (n <= 0) continue;
                slots.add(new FoodStore.Slot(n, st.getCount()));
                where.add(new int[]{w, i});
            }
        }
        long need = (long) per * citizens.size();
        long eaten = FoodStore.consume(slots, need);
        for (int k = 0; k < slots.size(); k++) {
            int taken = slots.get(k).taken();
            if (taken <= 0) continue;
            int[] at = where.get(k);
            stores.get(at[0]).removeItem(at[1], taken);
        }
        long missing = Math.max(0, need - eaten);
        int hungry = (int) Math.min(citizens.size(), (missing + per - 1) / per);
        for (int i = 0; i < citizens.size(); i++) citizens.get(i).setHungry(i >= citizens.size() - hungry);
    }

    /** Odstráni osadu aj s telami obyvateľov (len vývoj a testy). */
    public static void removeSettlement(ServerLevel level, Settlement s) {
        CivilizationState state = state(level.getServer());
        for (Citizen c : state.citizensOf(s)) {
            if (c.body() != null) {
                Entity e = level.getEntity(c.body());
                c.setBody(null);
                if (e != null) e.discard();
            }
        }
        state.removeSettlement(s.id());
        dirty(level.getServer());
    }

    static void logInfo(String msg, Object... args) {
        RealmsCivilization.LOGGER.info(msg, args);
    }
}

package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.ShelfBlockEntity;
import sk.realms.civilization.content.WarehouseBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Names;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;

/**
 * Herné operácie Civilization na serveri. Osada žije, kým hra beží, aj keď je hráč ďaleko (zásoby sú evidencia, nie
 * truhlice); telá a bloky sa menia len v načítanom svete. Denná dávka raz za herný deň (jedlo, príchod obyvateľa, bývanie), kontrola tiel
 * obyvateľov raz za sekundu. Pri vypnutej hre sa nič nepočíta.
 */
public final class CivilizationService {
    public static final long TICKS_PER_DAY = 24_000L;
    public static final int SKINS = 12;
    public static final int WAREHOUSE_SLOTS = 54, SHELF_SLOTS = 27;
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
                s.setHall(pos);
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
            if (s.hall().equals(pos) && s.townHall()) {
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
        Optional<Settlement> s = state(player.level().getServer()).at(pos).filter(x -> x.hall().equals(pos));
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.town_hall.not_linked"));
            return;
        }
        open(player, s.get(), Place.HALL, pos);
    }

    public static void openChronicle(ServerPlayer player) {
        Optional<Settlement> s = state(player.level().getServer()).ownedBy(player.getUUID());
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.chronicle.no_settlement"));
            return;
        }
        open(player, s.get(), Place.CHRONICLE, null);
    }

    /** Rysovacia doska, sklad alebo kniha domácností: blok patrí osade, v ktorej území stojí. */
    public static void openBlock(ServerPlayer player, BlockPos pos, Place place) {
        Optional<Settlement> s = player.level().dimension() != Level.OVERWORLD ? Optional.empty() : state(player.level().getServer()).at(pos);
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.block.no_settlement"));
            return;
        }
        open(player, s.get(), place, pos);
    }

    private static void open(ServerPlayer player, Settlement s, Place place, BlockPos pos) {
        UUID id = s.id();
        player.openMenu(new SimpleMenuProvider((cid, inv, p) -> new CivMenu(cid, inv, id, place, pos), displayName(s)));
        if (player.containerMenu instanceof CivMenu menu) menu.sendSnapshot(player);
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
        List<BlockPos> shelves = new ArrayList<>();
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
                    } else if (be instanceof WarehouseBlockEntity w) {
                        warehouses.add(p.immutable());
                        for (ItemStack old : w.takeOld()) s.stock().add(old, Stock.Reason.PLAYER, day(level.getServer()));
                    } else if (be instanceof ShelfBlockEntity) {
                        shelves.add(p.immutable());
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
        keepUnloaded(s.shelves(), loaded, shelves);
        s.shelves().clear();
        s.shelves().addAll(shelves);
        house(level.getServer(), s);
        showGoods(level, s);
        dirty(level.getServer());
    }

    private static void house(MinecraftServer server, Settlement s) {
        CivilizationState state = state(server);
        Housing.assign(s, state.citizensOf(s), b -> {
            Site site = BuildSite.siteAt(state, s, b);
            return site == null ? null : site.id();
        });
    }

    /** Regály ukazujú skutočný tovar z evidencie: každý ďalší regál ďalšie položky. */
    static void showGoods(ServerLevel level, Settlement s) {
        List<Stock.Line> lines = s.stock().lines();
        int n = 0;
        for (BlockPos p : s.shelves()) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ShelfBlockEntity shelf) {
                List<ItemStackTemplate> goods = new ArrayList<>();
                for (int i = 0; i < ShelfBlockEntity.PLACES && !lines.isEmpty(); i++, n++) {
                    // Zásoby, ktoré zaberajú viac miest, zaplnia aj viac miest na regáloch.
                    if (n >= Math.max(lines.size(), s.stock().slotsUsed())) break;
                    goods.add(lines.get(n % lines.size()).item());
                }
                shelf.show(goods);
            }
        }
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

    public static int nutrition(ItemStackTemplate item) {
        if (item.create().is(Items.ROTTEN_FLESH) || item.create().is(Items.SPIDER_EYE)) return 0;
        FoodProperties food = item.create().get(DataComponents.FOOD);
        return food == null ? 0 : food.nutrition();
    }

    public static long food(Settlement s) {
        long sum = 0;
        for (Stock.Line l : s.stock().lines()) sum += nutrition(l.item()) * l.count();
        return sum;
    }

    /** Miesta v sklade: pult 54, každý regál 27. */
    public static int capacity(Settlement s) {
        return s.warehouses().isEmpty() ? 0 : s.warehouses().size() * WAREHOUSE_SLOTS + s.shelves().size() * SHELF_SLOTS;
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
        if (!level.isLoaded(s.hall())) return;
        for (Citizen c : state(level.getServer()).citizensOf(s)) {
            if (c.body() != null) continue;
            CitizenEntity e = CivContent.CITIZEN.get().create(level, EntitySpawnReason.EVENT);
            if (e == null) continue;
            BlockPos at = spawnSpot(level, s.hall(), c.id().hashCode());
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
        BuildService.tick(server);
        long day = day(server);
        boolean newDay = state.lastProcessedDay() < day;
        if (newDay) {
            state.setLastProcessedDay(day);
            dirty(server);
        }
        if (!newDay && server.getTickCount() % 20 != 0) return;
        for (Settlement s : state.settlements()) {
            if (newDay) runDay(level, s, day);
            ensureBodies(level, s);
            if (s.shownVersion != s.stock().version() && server.getTickCount() % 40 == 0) {
                s.shownVersion = s.stock().version();
                showGoods(level, s);
            }
        }
    }

    /** Denná dávka jednej osady: bývanie, jedlo zo skladu, príchod prisťahovalca. */
    public static void runDay(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        rescan(level, s);
        List<Citizen> citizens = state(server).citizensOf(s);
        int per = CivilizationConfig.nutritionPerDay();
        eat(s, citizens, per, day);
        long food = food(s);
        Migration.Status status = Migration.decide(s, citizens.size(), food, day, per, CivilizationConfig.foodReserveDays(), CivilizationConfig.maxPopulation());
        if (status == Migration.Status.ARRIVES) {
            Random rng = new Random(s.id().getMostSignificantBits() ^ day * 31L);
            Citizen c = addCitizen(server, s, rng, rng.nextBoolean(), Role.SETTLER, null, 18 + rng.nextInt(30));
            s.setLastArrivalDay(day);
            house(server, s);
            ensureBodies(level, s);
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner());
            if (owner != null) owner.sendSystemMessage(Component.translatable("realms_civilization.migration.arrived", c.fullName(), displayName(s)));
        }
        dirty(server);
    }

    /** Každý obyvateľ zje dennú dávku z evidencie skladu; kto nedostal, je hladný (zatiaľ bez ďalších následkov). */
    static void eat(Settlement s, List<Citizen> citizens, int per, long day) {
        List<FoodStore.Slot> slots = new ArrayList<>();
        List<ItemStackTemplate> what = new ArrayList<>();
        for (Stock.Line l : s.warehouses().isEmpty() ? List.<Stock.Line>of() : s.stock().lines()) {
            int n = nutrition(l.item());
            if (n <= 0) continue;
            slots.add(new FoodStore.Slot(n, (int) Math.min(Integer.MAX_VALUE, l.count())));
            what.add(l.item());
        }
        long need = (long) per * citizens.size();
        long eaten = FoodStore.consume(slots, need);
        for (int k = 0; k < slots.size(); k++) if (slots.get(k).taken() > 0) s.stock().take(what.get(k), slots.get(k).taken(), Stock.Reason.EATEN, day);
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

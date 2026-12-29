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
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.ShelfBlockEntity;
import sk.realms.civilization.content.WarehouseBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Guest;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Job;
import sk.realms.economy.people.Look;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.MigrationMode;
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

    /** Najviac ľudí v sídle: nastavenie servera a druh sídla. */
    public static int cap(Settlement s) { return Math.min(CivilizationConfig.maxPopulation(), s.outlook().kind.people); }

    /** Čas osád: spoločné hodiny s Economy (odohraný čas a prespané noci). */
    public static long time(MinecraftServer server) { return sk.realms.economy.world.EconomyService.time(server); }

    /** Herný deň = {@link #time} / 24000. */
    public static long day(MinecraftServer server) {
        return time(server) / TICKS_PER_DAY;
    }

    public static Component displayName(Settlement s) {
        return s.name().isEmpty() ? Component.translatable("realms_civilization.settlement.default", s.ownerName()) : Component.literal(s.name());
    }

    // ------------------------------------------------------------------ založenie a radnica

    /** Dôvod, prečo tu hráč nemôže položiť radnicu ({@code null} = môže). */
    public static String placementProblem(ServerPlayer player, BlockPos pos, int radius) {
        Level level = player.level();
        if (level.dimension() != Level.OVERWORLD) return "realms_civilization.found.overworld_only";
        if (sk.realms.economy.world.CentralBankSite.owns(level, pos)) return "realms_civilization.found.bank";
        CivilizationState state = state(player.level().getServer());
        List<Settlement> realm = state.realm(player.getUUID());
        if (!realm.isEmpty()) {
            for (Settlement s : realm) if (s.contains(pos)) return s.townHall() ? "realms_civilization.found.already_have" : null;
            Settlement mother = RealmService.chartered(state, player.getUUID());
            if (mother == null) return realm.stream().anyMatch(s -> !s.townHall()) ? "realms_civilization.found.outside_own" : "realms_civilization.found.need_charter";
            radius = mother.outlook().charter.kind().radius(CivilizationConfig.territoryRadius());
        }
        for (Settlement s : state.settlements()) {
            if (s.overlaps(pos, radius)) return "realms_civilization.found.too_close";
        }
        return null;
    }

    /**
     * Položenie radnice zrušila iná ochrana (napr. pozemok Centrálnej banky) a blok sa vrátil: čo položenie založilo, sa vráti tiež.
     * Dnes založené sídlo bez skladu a postelí zanikne, staršie len znova ostane bez radnice.
     */
    public static void townHallRefused(ServerPlayer player, BlockPos pos) {
        MinecraftServer server = player.level().getServer();
        for (Settlement s : List.copyOf(state(server).realm(player.getUUID()))) {
            // Vrátenie bloku už samo označí sídlo ako bez radnice, preto sa hľadá len podľa miesta.
            if (!pos.equals(s.hall())) continue;
            if (s.foundedDay() == day(server) && s.warehouses().isEmpty() && s.beds().isEmpty()) removeSettlement(player.level(), s);
            else s.setTownHall(false);
            dirty(server);
            player.sendSystemMessage(Component.translatable("realms_civilization.found.refused"));
        }
    }

    public static void townHallPlaced(ServerPlayer player, BlockPos pos) {
        MinecraftServer server = player.level().getServer();
        List<Settlement> realm = state(server).realm(player.getUUID());
        if (!realm.isEmpty()) {
            Settlement s = realm.stream().filter(x -> x.contains(pos)).findFirst().orElse(null);
            if (s == null) {
                // Miesto už overil blok; bez vystrojenej výpravy sa nič nezaloží.
                if (placementProblem(player, pos, CivilizationConfig.territoryRadius()) == null) RealmService.found(player, pos);
                return;
            }
            if (!s.townHall()) {
                s.setTownHall(true);
                s.setHall(pos);
                dirty(server);
                player.sendSystemMessage(Component.translatable("realms_civilization.found.relinked", displayName(s)));
            }
            return;
        }
        // Prvá osada hráča položená rukou: osadníci si priviezli zásoby, aby sa prvý dom dal postaviť hneď.
        Settlement first = found(player, pos, CivilizationConfig.territoryRadius());
        for (var e : STARTER.entrySet()) first.stock().add(new net.minecraft.world.item.ItemStackTemplate(e.getKey()), e.getValue(), sk.realms.civilization.core.Stock.Reason.GIFT, day(server));
        dirty(server);
        player.sendSystemMessage(Component.translatable("realms_civilization.found.starter"));
    }

    /** Zásoby prvej osady: stačia na malý dom a pár dní jedla. */
    private static final java.util.Map<net.minecraft.world.item.Item, Integer> STARTER = java.util.Map.of(
            net.minecraft.world.item.Items.OAK_LOG, 96, net.minecraft.world.item.Items.COBBLESTONE, 96, net.minecraft.world.item.Items.BREAD, 32);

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
        People.marry(addCitizen(server, s, rng, firstFemale, Role.FOUNDER, surname, 24 + rng.nextInt(10)), addCitizen(server, s, rng, !firstFemale, Role.FOUNDER, surname, 23 + rng.nextInt(10)));
        ServerLevel level = (ServerLevel) player.level();
        rescan(level, s);
        ensureBodies(level, s);
        dirty(server);
        Hooks.settlement(server, s, sk.realms.civilization.api.SettlementEvent.Kind.FOUNDED);
        ItemStack chronicle = new ItemStack(CivContent.CHRONICLE.get());
        if (!player.getInventory().add(chronicle)) player.drop(chronicle, false);
        player.sendSystemMessage(Component.translatable("realms_civilization.found.done", displayName(s), radius * 2 + 1));
        return s;
    }

    /** Nový obyvateľ osady (zakladateľ alebo prisťahovalec). Zakladatelia sú pár s rovnakým priezviskom. */
    static Citizen addCitizen(MinecraftServer server, Settlement s, Random rng, boolean female, Role role, String familySurname, int age) { return addCitizen(server, s, rng, female, role, familySurname, age, ""); }

    static Citizen addCitizen(MinecraftServer server, Settlement s, Random rng, boolean female, Role role, String familySurname, int age, String species) {
        String surname = familySurname != null ? (female ? Names.feminine(familySurname) : familySurname) : Names.surname(rng, female);
        int skin = Look.random(rng, female);
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), surname, female, skin, age,
                time(server), role);
        c.species = species;
        People.educate(c);
        state(server).addCitizen(c);
        Hooks.citizen(server, c, sk.realms.civilization.api.CitizenEvent.Kind.ARRIVED);
        dirty(server);
        return c;
    }

    /** Len vývoj (snímky z hry): obyvateľ s konkrétnym vzhľadom. */
    public static Citizen devAddCitizen(MinecraftServer server, Settlement s, int skin, Role role) {
        Random rng = new Random(31L * skin + s.citizens().size());
        boolean female = skin % 2 == 1;
        skin = Look.random(rng, female);
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), Names.surname(rng, female), female, skin,
                18 + rng.nextInt(40), time(server), role);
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
        CivilizationState state = state(player.level().getServer());
        // Kronika sa otvorí na sídle, v ktorom hráč stojí, inak na hlavnom.
        Optional<Settlement> s = player.level().dimension() != Level.OVERWORLD ? Optional.empty() : state.at(player.blockPosition()).filter(x -> x.owner().equals(player.getUUID()));
        if (s.isEmpty()) s = state.ownedBy(player.getUUID());
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.chronicle.no_settlement"));
            return;
        }
        open(player, s.get(), Place.CHRONICLE, null);
    }

    /** Klik na obyvateľa: vlastníkovi sídla otvorí knihu na jeho karte. Cudzí hráč dostane len krátku správu (vráti false). */
    public static boolean openCitizen(ServerPlayer player, Citizen c) {
        Settlement s = state(player.level().getServer()).settlement(c.settlement());
        if (s == null || !s.owner().equals(player.getUUID())) return false;
        UUID id = s.id(), who = c.id();
        player.openMenu(new SimpleMenuProvider((cid, inv, p) -> {
            CivMenu menu = new CivMenu(cid, inv, id, Place.CHRONICLE, null);
            menu.focus(who);
            return menu;
        }, displayName(s)));
        if (player.containerMenu instanceof CivMenu menu) menu.sendSnapshot(player);
        return true;
    }

    /** Prepne knihu na iné vlastné sídlo (na diaľku, teda ako kroniku). */
    public static boolean openOther(ServerPlayer player, UUID id) {
        Settlement s = state(player.level().getServer()).settlement(id);
        if (s == null || !s.owner().equals(player.getUUID())) return false;
        open(player, s, Place.CHRONICLE, null);
        return true;
    }

    /** Rysovacia doska, sklad alebo kniha domácností: blok patrí osade, v ktorej území stojí. */
    public static void openBlock(ServerPlayer player, BlockPos pos, Place place) {
        Optional<Settlement> s = player.level().dimension() != Level.OVERWORLD ? Optional.empty() : state(player.level().getServer()).at(pos);
        if (s.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.block.no_settlement"));
            return;
        }
        if (place == Place.WORK && InstitutionService.opened(player, state(player.level().getServer()), s.get(), pos)) return;
        open(player, s.get(), place, pos);
    }

    private static void open(ServerPlayer player, Settlement s, Place place, BlockPos pos) {
        UUID id = s.id();
        // Čerstvo zapálený portál sa ukáže hneď, nie až po dennej dávke.
        RealmService.findPortal(player.level().getServer().overworld(), s);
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
        // Postele v krčme sú pre hostí.
        CivilizationState state = state(level.getServer());
        List<Site> taverns = state.sitesOf(s.id()).stream().filter(x -> x.kind() == Blueprint.Kind.TAVERN && x.box() != null).toList();
        if (!taverns.isEmpty()) {
            List<BlockPos> guests = new ArrayList<>(beds.stream().filter(b -> taverns.stream().anyMatch(x -> x.box().isInside(b))).toList());
            keepUnloaded(s.guestBeds, loaded, guests);
            beds.removeAll(guests);
            s.guestBeds = guests;
        } else {
            s.guestBeds = List.of();
        }
        // Lôžka v ošetrovni sú pre chorých.
        List<Site> care = state.sitesOf(s.id()).stream().filter(x -> x.kind() == Blueprint.Kind.INFIRMARY && x.box() != null).toList();
        List<BlockPos> patients = new ArrayList<>(beds.stream().filter(b -> care.stream().anyMatch(x -> x.box().isInside(b))).toList());
        if (!care.isEmpty()) keepUnloaded(s.careBeds, loaded, patients);
        beds.removeAll(patients);
        s.careBeds = patients;
        keepUnloaded(s.warehouses(), loaded, warehouses);
        s.beds().clear();
        s.beds().addAll(beds);
        s.warehouses().clear();
        s.warehouses().addAll(warehouses);
        keepUnloaded(s.shelves(), loaded, shelves);
        s.shelves().clear();
        s.shelves().addAll(shelves);
        RealmService.findPortal(level, s);
        house(level.getServer(), s);
        showGoods(level, s);
        dirty(level.getServer());
    }

    static void house(MinecraftServer server, Settlement s) {
        CivilizationState state = state(server);
        List<Site> sites = state.sitesOf(s.id());
        java.util.Map<BlockPos, UUID> where = new java.util.HashMap<>();
        for (BlockPos b : s.beds()) for (Site x : sites) if (x.box() != null && x.box().isInside(b)) {
            where.put(b, x.id());
            break;
        }
        List<Citizen> citizens = state.citizensOf(s);
        Housing.assign(s, citizens, where::get);
        FamilyService.house(s, citizens, where);
        FamilyService.patients(state, s);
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
        Citizen c = state(server).person(citizenId);
        if (c != null && entity.equals(c.body())) {
            c.setBody(null);
            dirty(server);
        }
    }

    /** Pripustí do sveta len telo, ktoré patrí existujúcemu obyvateľovi (žiadne duplikáty ani siroty). */
    public static boolean acceptBody(ServerLevel level, CitizenEntity entity) {
        if (entity.citizenId() == null) return false;
        Citizen c = state(level.getServer()).person(entity.citizenId());
        return c != null && entity.getUUID().equals(c.body());
    }

    /**
     * Postavy sú len pri hráčovi a najviac {@code max_bodies} naraz; ostatní obyvatelia žijú a pracujú ako záznamy.
     * Zakladatelia majú postavu vždy, keď je načítaná radnica.
     */
    public static void ensureBodies(ServerLevel level, Settlement s) {
        CivilizationState state = state(level.getServer());
        List<ServerPlayer> players = level.players();
        int range = CivilizationConfig.bodyRange();
        boolean hall = level.isLoaded(s.hall());
        int alive = 0;
        for (Citizen c : people(state, s)) {
            if (c.body() == null) continue;
            Entity e = level.getEntity(c.body());
            boolean founder = c.role() == Role.FOUNDER;
            if (e == null) {
                // Postava ostala v nenačítanom chunku: pri jeho načítaní sa už nepripustí a vznikne nová tam, kde má obyvateľ byť.
                c.setBody(null);
                dirty(level.getServer());
            } else if (sk.realms.economy.mind.Minds.away(level.getServer(), c.id()) || !founder && !near(players, e.blockPosition(), range + 24)) {
                c.setBody(null);
                e.discard();
                dirty(level.getServer());
            } else {
                alive++;
                if (e instanceof CitizenEntity body) body.refresh(c);
            }
        }
        int budget = near(players, s.center(), s.radius() * 3 / 2 + range) ? 6 : hall ? 2 : 0;
        int clock = WorkService.clock(level);
        for (Citizen c : people(state, s)) {
            if (budget <= 0) return;
            boolean founder = c.role() == Role.FOUNDER;
            if (c.away || sk.realms.economy.mind.Minds.away(level.getServer(), c.id()) || c.body() != null || !founder && alive >= CivilizationConfig.maxBodies()) continue;
            BlockPos at = c.role() == Role.GUEST || founder && !near(players, s.hall(), range) ? null : placeFor(state, s, c, level.isDarkOutside(), clock);
            House.Spot den = HouseService.spot(state, s, c.id());
            if (den != null) at = den.at();
            else if (s.visitors.contains(c)) continue;
            else if (c.role() == Role.GUEST) at = guestPlace(state, s, c);
            if (at == null || !level.isLoaded(at) || !near(players, at, range)) at = s.hall();
            if (!level.isLoaded(at) || !(founder && hall) && !near(players, at, range)) continue;
            CitizenEntity e = CivContent.CITIZEN.get().create(level, EntitySpawnReason.EVENT);
            if (e == null) continue;
            BlockPos spot = den != null ? at : spawnSpot(level, at, c.id().hashCode());
            e.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
            e.bind(c, s);
            c.setBody(e.getUUID());
            level.addFreshEntity(e);
            alive++;
            budget--;
            dirty(level.getServer());
        }
    }

    /** Obyvatelia aj hostia krčmy. */
    private static List<Citizen> people(CivilizationState state, Settlement s) {
        List<Citizen> all = new ArrayList<>(state.citizensOf(s));
        for (Guest g : s.guests()) all.add(g.citizen());
        all.addAll(s.visitors);
        return all;
    }

    private static boolean near(List<ServerPlayer> players, BlockPos at, int range) {
        for (ServerPlayer p : players) {
            double dx = p.getX() - at.getX(), dz = p.getZ() - at.getZ();
            if (dx * dx + dz * dz <= (double) range * range) return true;
        }
        return false;
    }

    static Site firstOf(CivilizationState state, Settlement s, Blueprint.Kind kind) {
        for (Site x : state.sitesOf(s.id())) if (x.done() && x.kind() == kind) return x;
        return null;
    }

    private static BlockPos guestPlace(CivilizationState state, Settlement s, Citizen c) {
        Site t = firstOf(state, s, Blueprint.Kind.TAVERN);
        return t == null ? null : t.desk();
    }

    /** Kde má obyvateľ práve byť: v posteli, v práci, na obede, večer v krčme; {@code null} = voľná prechádzka. */
    static BlockPos placeFor(CivilizationState state, Settlement s, Citizen c, boolean night, int clock) {
        House.Spot den = HouseService.spot(state, s, c.id());
        if (den != null) return den.at();
        if (c.role() == Role.GUEST) return guestPlace(state, s, c);
        if (c.job() == Job.GUARD && !c.laid() && c.work() != null && state.site(c.work()) != null) {
            Site post = state.site(c.work());
            return TownService.onDuty(post, c, clock >= WorkService.NIGHT) ? TownService.patrol(s, post, c, clock) : c.bed();
        }
        if (LivesService.prowling(overworld(), c)) return LivesService.hideout(overworld().getServer(), state, s, c);
        if (night) return c.bed();
        // Ľudia nechodia na obed a domov na povel: každý má svojich pár minút.
        clock += Math.floorMod(c.id().hashCode() >>> 5, 400) - 200;
        if (c.laid()) return c.bed();
        BlockPos fun = LeisureService.place(state, s, c, s.today, clock);
        if (fun != null && c.job() == Job.GLADIATOR && c.ticket) return fun;                     // bez bojovníkov hry nie sú, slávnosť počká
        Settlement.Gathering g = s.gatherings.peekFirst();
        if (g != null && g.people.contains(c.id())) return g.at;
        if (fun != null) return fun;
        if (c.child()) {
            Site school = c.pupil() && WorkService.workTime(clock) ? firstOf(state, s, Blueprint.Kind.SCHOOL) : null;
            return school == null || state.citizensOf(s).stream().noneMatch(p -> p.job() == Job.TEACHER && p.sick == 0) ? null : school.desk();
        }
        if (c.elder() && !c.job().workplace() && !WorkService.lunch(clock)) {
            var bench = FamilyService.bench(s, c, state.citizensOf(s));
            if (bench != null) return bench.pos;
        }
        Settlement.Trip trip = c.job() == Job.COURIER ? s.trips.get(c.id()) : null;
        if (trip != null) return trip.at();
        if (c.job() == Job.STEWARD && WorkService.workTime(clock)) {
            var office = s.admin().officeOf(c.id());
            Site x = office == sk.realms.civilization.core.Admin.Office.STORE ? firstOf(state, s, Blueprint.Kind.WAREHOUSE) : office == sk.realms.civilization.core.Admin.Office.BUILD ? firstOf(state, s, Blueprint.Kind.BUILDER) : null;
            return x != null && x.desk() != null ? x.desk() : s.hall();
        }
        if (c.job().workplace() && c.work() != null) {
            Site x = state.site(c.work());
            if (x != null && x.working() && (x.kind() == Blueprint.Kind.TAVERN ? clock >= WorkService.EVENING - 2000 : WorkService.workTime(clock))) return workSpot(x, c);
        }
        if (c.job() == Job.BUILDER && c.site != null) return null;
        if (WorkService.lunch(clock)) {
            Site k = firstOf(state, s, Blueprint.Kind.KITCHEN);
            // Všetci by sa do kuchyne nezmestili: sadne si len časť, ostatní jedia doma.
            if (k != null && Math.floorMod(c.id().hashCode(), Math.max(1, s.citizens().size() / 12)) == 0) return k.desk();
            BlockPos meal = LivesService.together(state, s, c, clock);
            if (meal != null) return meal;
        }
        if (WorkService.evening(clock)) {
            BlockPos walk = FamilyService.stroll(s, c);
            if (walk != null) return walk;
            BlockPos meet = LivesService.together(state, s, c, clock);
            if (meet != null) return meet;
            Site t = firstOf(state, s, Blueprint.Kind.TAVERN);
            if (t != null && (c.drank || c.cheer()) && Math.floorMod(c.id().hashCode(), Math.max(1, s.citizens().size() / 12)) == 0) return t.desk();
        }
        return shopping(s, c, clock);
    }

    /** Voľný čas na ulici: ľudia chodia k podnikom, ktoré majú otvorené, a viac ich ide tam, kde sa naozaj viac predáva. */
    private static BlockPos shopping(Settlement s, Citizen c, int clock) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || c.child() || clock >= WorkService.EVENING) return null;
        long salt = c.id().getLeastSignificantBits() ^ day(server) * 31 + clock / 1500;
        int spread = Math.floorMod(Long.hashCode(salt * 0x9E3779B97F4A7C15L), 1000);
        if (spread % 3 == 0) return null;
        var door = sk.realms.economy.world.RivalService.pick(server, s.center(), s.radius() + 16, salt);
        return door == null ? null : door.at().relative(door.facing(), spread / 3 % 3).relative(door.facing().getClockWise(), spread / 9 % 7 - 3);
    }

    private static @org.jspecify.annotations.Nullable ServerLevel overworld() {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld();
    }

    static BlockPos workSpot(Site x, Citizen c) {
        if (x.kind() == Blueprint.Kind.ARENA && !x.own() && x.box() != null) return LeisureService.sand(x, Math.max(0, x.workplace().staff.indexOf(c)));
        List<BlockPos> spots = x.workplace().spots;
        int i = Math.max(0, x.workplace().staff.indexOf(c));
        if (!spots.isEmpty()) return spots.get(Math.min(spots.size() - 1, i * 4)); // každý na inom mieste radu
        if (!x.workplace().zones.isEmpty()) {
            var z = x.workplace().zones.get(i % x.workplace().zones.size());
            return z.center(x.origin().getY());
        }
        return x.desk();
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
        RoadService.tick(server);
        long day = day(server);
        boolean newDay = state.lastProcessedDay() < day;
        if (newDay) {
            state.setLastProcessedDay(day);
            dirty(server);
        }
        if (!newDay && server.getTickCount() % 20 != 0) return;
        for (Settlement s : state.settlements()) {
            if (newDay) runDay(level, s, day);
            RealmService.second(level, s);
            WorkService.second(level, s);
            FamilyService.second(level, s);
            LivesService.second(level, s);
            RingService.second(level, s);
            BirdService.second(level, s, state.sitesOf(s.id()));
            ensureBodies(level, s);
            if (s.shownVersion != s.stock().version() && server.getTickCount() % 100 == 0) {
                s.shownVersion = s.stock().version();
                showGoods(level, s);
            }
        }
        RealmService.arrivals(server, state, time(server));
        if (newDay) {
            RealmService.day(level, state, day);
            LivesService.prune(server);
        }
    }

    static void tell(MinecraftServer server, Settlement s, Component text) {
        ServerPlayer owner = server.getPlayerList().getPlayer(s.owner());
        if (owner != null) owner.sendSystemMessage(text);
    }

    /** Denná dávka jednej osady: bývanie, jedlo zo skladu, odchod hladných, príchod nových a hostia krčmy. */
    public static void runDay(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = state(server);
        rescan(level, s);
        List<Citizen> citizens = state.citizensOf(s);
        int per = CivilizationConfig.nutritionPerDay();
        eat(s, citizens, per, day);
        MoneyService.day(level, s, day);
        HouseService.day(level, s, day);
        RingService.day(level, s, day);
        InstitutionService.daily(level, s, day);
        citizens = state.citizensOf(s);
        WorkService.newDay(state, s, day);
        leave(level, s, citizens);
        TownService.day(state, s);
        People.Day life = FamilyService.day(level, s, day, food(s) >= (long) CivilizationConfig.foodReserveDays() * need(state.citizensOf(s), per), new Random(s.id().getLeastSignificantBits() ^ day * 0x9E3779B97F4A7C15L));
        if (!life.events.isEmpty()) house(server, s);
        else FamilyService.patients(state, s);
        Random rng = new Random(s.id().getMostSignificantBits() ^ day * 0x9E3779B97F4A7C15L);
        int population = s.citizens().size();
        long food = food(s);
        List<String> came = new ArrayList<>();
        for (int i = Migration.arrivals(population); i > 0; i--) {
            int cradles = People.cradles(state.citizensOf(s));
            if (Migration.decide(s, population, food, day, per, CivilizationConfig.foodReserveDays(), cap(s), cradles) != Migration.Status.ARRIVES) break;
            int room = Math.min(Housing.freeBeds(s, population), cap(s) - population) - cradles;
            for (Citizen c : FamilyService.arrive(level, s, rng, population, room, day)) {
                came.add(c.fullName());
                MoneyService.arrived(server, s, c);
                population++;
            }
        }
        if (!came.isEmpty()) {
            s.setLastArrivalDay(day);
            house(server, s);
            tell(server, s, came.size() == 1 ? Component.translatable("realms_civilization.migration.arrived", came.getFirst(), displayName(s))
                    : Component.translatable("realms_civilization.migration.arrived_many", came.size(), displayName(s)));
        }
        guests(level, s, rng, day);
        StewardService.day(level, s, day);
        LivesService.day(level, s, day);
        TaleService.day(level, s, day);
        MindLink.day(level, s, life, day);
        ensureBodies(level, s);
        dirty(server);
    }

    static void discardBody(ServerLevel level, Citizen c) {
        Entity e = c.body() == null ? null : level.getEntity(c.body());
        c.setBody(null);
        if (e != null) e.discard();
    }

    /** Kto dlho hladuje, odíde. Zakladatelia ostávajú vždy, osada teda nikdy nezanikne. */
    private static void leave(ServerLevel level, Settlement s, List<Citizen> citizens) {
        int left = 0;
        String name = "";
        for (Citizen c : citizens) {
            c.setHungryDays(c.hungry() ? c.hungryDays() + 1 : 0);
            if (c.role() == Role.FOUNDER || c.hungryDays() <= CivilizationConfig.hungerDays()) continue;
            discardBody(level, c);
            MoneyService.gone(level.getServer(), s, c, false);
            state(level.getServer()).removeCitizen(c.id());
            Hooks.citizen(level.getServer(), c, sk.realms.civilization.api.CitizenEvent.Kind.LEFT);
            name = c.fullName();
            left++;
        }
        if (left == 1) tell(level.getServer(), s, Component.translatable("realms_civilization.hunger.left", name));
        else if (left > 1) tell(level.getServer(), s, Component.translatable("realms_civilization.hunger.left_many", left));
    }

    /** Hostia krčmy: raz za deň môže prísť jeden, ostáva tri dni. */
    private static void guests(ServerLevel level, Settlement s, Random rng, long day) {
        for (Guest g : List.copyOf(s.guests())) if (g.leaves() <= day) {
            discardBody(level, g.citizen());
            s.guests().remove(g);
        }
        Site tavern = firstOf(state(level.getServer()), s, Blueprint.Kind.TAVERN);
        if (tavern == null || s.migration() == MigrationMode.CLOSED || s.guests().size() >= Blueprint.get(tavern.plan()).beds()) return;
        boolean host = state(level.getServer()).citizensOf(s).stream().anyMatch(c -> c.job() == Job.INNKEEPER);
        if (host && rng.nextInt(100) < 70) addGuest(level, s, rng, day);
    }

    /** Nový hosť v krčme (aj pre testy a snímky). */
    public static Guest addGuest(ServerLevel level, Settlement s, Random rng, long day) {
        boolean female = rng.nextBoolean();
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), Names.surname(rng, female), female, Look.random(rng, female),
                18 + rng.nextInt(35), time(level.getServer()), Role.GUEST);
        for (BlockPos b : s.guestBeds) if (s.guests().stream().noneMatch(o -> b.equals(o.citizen().home()))) {
            c.setHome(b);
            break;
        }
        Guest g = Guest.of(c, rng, day);
        s.guests().add(g);
        tell(level.getServer(), s, Component.translatable("realms_civilization.guest.came", c.fullName(), Component.translatable(g.trade().translationKey(female))));
        dirty(level.getServer());
        return g;
    }

    /** Hosť dostane, čo žiada, a usadí sa. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String accept(ServerLevel level, Settlement s, UUID id) {
        Guest g = s.guests().stream().filter(x -> x.citizen().id().equals(id)).findFirst().orElse(null);
        if (g == null) return "realms_civilization.guest.gone";
        if (Housing.freeBeds(s, s.citizens().size()) <= 0) return "realms_civilization.migration.no_free_bed";
        if (s.citizens().size() >= cap(s)) return "realms_civilization.migration.population_cap";
        if (s.stock().count(g.wish()) < g.count()) return "realms_civilization.guest.lacking";
        s.stock().take(g.wish(), g.count(), Stock.Reason.GUEST, day(level.getServer()));
        s.guests().remove(g);
        Citizen c = g.citizen();
        c.setRole(Role.SETTLER);
        c.setHome(null);
        state(level.getServer()).addCitizen(c);
        house(level.getServer(), s);
        dirty(level.getServer());
        return "";
    }

    /** Dieťa zje polovicu dávky dospelého. */
    static int portion(Citizen c, int per) { return c.away ? 0 : c.child() ? (per + 1) / 2 : per; }

    /** Denná spotreba osady vo výživnosti. */
    public static long need(List<Citizen> citizens, int per) {
        long sum = 0;
        for (Citizen c : citizens) sum += portion(c, per);
        return sum;
    }

    /** Každý obyvateľ zje dennú dávku z evidencie skladu; suroviny, ktoré vie kuchyňa zužitkovať lepšie, sa jedia až nakoniec. */
    static void eat(Settlement s, List<Citizen> citizens, int per, long day) {
        long need = need(citizens, per), eaten = 0;
        for (int pass = 0; pass < 2 && eaten < need; pass++) {
            List<FoodStore.Slot> slots = new ArrayList<>();
            List<ItemStackTemplate> what = new ArrayList<>();
            for (Stock.Line l : s.warehouses().isEmpty() ? List.<Stock.Line>of() : s.stock().lines()) {
                int n = nutrition(l.item());
                if (n <= 0 || WorkService.cooked(l.item().create().getItem()) != null != (pass == 1)) continue;
                slots.add(new FoodStore.Slot(n, (int) Math.min(Integer.MAX_VALUE, l.count())));
                what.add(l.item());
            }
            eaten += FoodStore.consume(slots, need - eaten);
            for (int k = 0; k < slots.size(); k++) if (slots.get(k).taken() > 0) s.stock().take(what.get(k), slots.get(k).taken(), Stock.Reason.EATEN, day);
        }
        long missing = Math.max(0, need - eaten);
        for (Citizen c : citizens) c.setHungry(false);
        // Ak nestačí, deti jedia prvé; z dospelých obídu naprázdno tí, čo prišli poslední.
        for (int pass = 0; pass < 2; pass++) for (int i = citizens.size() - 1; i >= 0 && missing > 0; i--) {
            Citizen c = citizens.get(i);
            if (c.away || c.child() != (pass == 1)) continue;
            c.setHungry(true);
            missing -= portion(c, per);
        }
    }

    /** Odstráni osadu aj s telami obyvateľov (len vývoj a testy). */
    public static void removeSettlement(ServerLevel level, Settlement s) {
        CivilizationState state = state(level.getServer());
        for (Citizen c : people(state, s)) {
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

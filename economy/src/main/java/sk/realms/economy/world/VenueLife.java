package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueBlock;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.npc.NpcBank;

/**
 * Život v budove podniku: ráno prídu zamestnanci a rozsvieti sa, večer sa zhasne a zamkne, cez deň chodia k pultom návštevníci.
 * Beží len pri budovách, blízko ktorých je hráč; návštevníci sú obraz klientov, peniaze nehýbu.
 */
public final class VenueLife {
    /** Otvorené od 7:00 do 19:00 podľa slnka. */
    public static final int OPENS = 7 * 60, CLOSES = 19 * 60;
    private static final int NEAR = 48, LIGHTS_PER_TICK = 24, RING_TICKS = 160, WALK_AGE = 6_000, LINES = 6;
    private static final double SPEED = .11;

    static final class Guest {
        VenueVisitor body;
        /** Kedy pri hre zas niečo spraví. */
        int next;
        List<Vec3> path;
        VenueWalk.Spot spot;
        int at = 1, wait;
        boolean leaving;
    }

    private static final class Life {
        int[] lamps;
        int lamp = -1;
        boolean near, filled;
        VenueWalk walk;
        long walked;
        int next = 20, ring;
        BlockPos ringAt = BlockPos.ZERO;
        final List<Guest> guests = new ArrayList<>();
        final Map<BlockPos, Long> doors = new HashMap<>();
    }

    private static final Map<VenueData.Site, Life> LIVES = new IdentityHashMap<>();

    private VenueLife() {
    }

    static void reset() {
        LIVES.clear();
        CasinoShow.reset();
        DareService.reset();
    }

    private static Life life(VenueData.Site s) { return LIVES.computeIfAbsent(s, k -> new Life()); }

    /** Otvorila alebo zavrela sa brána: cesty hostí sa počítajú znova. */
    static void rewalk(VenueData.Site s) {
        Life l = LIVES.get(s);
        if (l != null) l.walk = null;
    }

    public static void forget(VenueData.Site s) {
        Life l = LIVES.remove(s);
        if (l != null) l.guests.forEach(g -> g.body.discard());
    }

    public static boolean open(ServerLevel level, VenueData.Site s) {
        int m = VenueAccess.minute(level);
        return s.access.hours == VenueData.Access.ALWAYS || s.access.hours == VenueData.Access.DAY && m >= OPENS && m < CLOSES;
    }

    public static int inside(VenueData.Site s) { return LIVES.containsKey(s) ? LIVES.get(s).guests.size() : 0; }

    /** Začne postupne rozsvecovať alebo zhasínať celú budovu. */
    static void lights(VenueData.Site s, boolean on) {
        s.access.dark = !on;
        life(s).lamp = 0;
    }

    static void ring(VenueData.Site s, BlockPos at) {
        Life l = life(s);
        l.ring = RING_TICKS;
        l.ringAt = at.immutable();
    }

    static void tick(MinecraftServer server) {
        DareService.tick(server);
        CasinoShow.tick();
        VenueData d = VenueData.get(server);
        if (d.sites.isEmpty()) return;
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        for (VenueData.Site s : d.sites) {
            if (!s.done) continue;
            Life l = life(s);
            if (now % 20 == 0) near(level, s, l);
            if (!l.near) continue;
            if (s.stale && entitiesLoaded(level, s.lot())) VenueSite.resign(level, s);
            boolean open = open(level, s);
            if (s.access.empty == open && entitiesLoaded(level, s.lot())) shift(level, d, s, open);
            if (l.lamp >= 0) lamps(level, s, l);
            if (l.ring > 0 && l.ring-- % 8 == 0) level.playSound(null, l.ringAt, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, .7F);
            if (now % 10 == 0) look(level, s, l);
            guests(level, d, s, l, open, now);
            if (s.company.equals(CasinoHouse.BUILDER) && l.walk != null) DareService.home(level, s, l.walk);
        }
    }

    private static void near(ServerLevel level, VenueData.Site s, Life l) {
        AABB around = AABB.of(s.whole()).inflate(NEAR);
        l.near = level.players().stream().anyMatch(p -> around.contains(p.position())) && VenueSite.loaded(level, s.lot(), 4);
        if (l.near) return;
        l.guests.forEach(g -> g.body.discard());
        l.guests.clear();
    }

    private static boolean entitiesLoaded(ServerLevel level, BoundingBox lot) {
        for (int x = lot.minX() >> 4; x <= lot.maxX() >> 4; x++) for (int z = lot.minZ() >> 4; z <= lot.maxZ() >> 4; z++) if (!level.areEntitiesLoaded(ChunkPos.pack(x, z))) return false;
        return true;
    }

    // ---------------------------------------------------------------- ráno a večer

    private static List<Villager> staff(ServerLevel level, VenueData.Site s) {
        return VenueSite.entities(level, s).stream().filter(e -> e instanceof Villager && !(e instanceof VenueVisitor)).map(e -> (Villager) e).toList();
    }

    private static void shift(ServerLevel level, VenueData d, VenueData.Site s, boolean open) {
        staff(level, s).forEach(Entity::discard);
        if (open) {
            VenuePlan plan = VenuePlan.get(s.venue);
            VenueSite.clerks(level, s, plan);
            GuestFurniture.refit(level, s.origin, VenuePlan.turn(s.facing), plan.pos, plan.state);
        }
        s.access.empty = !open;
        lights(s, open);
        d.setDirty();
    }

    private static void lamps(ServerLevel level, VenueData.Site s, Life l) {
        VenuePlan plan = VenuePlan.get(s.venue);
        if (l.lamps == null) l.lamps = IntStream.range(0, plan.pos.length).filter(i -> plan.state[i].hasProperty(VenueBlock.LIT) && plan.state[i].getBlock() instanceof VenueBlock || plan.state[i].is(Blocks.LIGHT)).toArray();
        int to = Math.min(l.lamps.length, l.lamp + LIGHTS_PER_TICK);
        for (; l.lamp < to; l.lamp++) {
            int i = l.lamps[l.lamp];
            BlockPos p = s.origin.offset(plan.pos[i].rotate(VenuePlan.turn(s.facing)));
            // Lampy pod holým nebom (ulica, záhon, strecha) svietia aj po zatvorení.
            boolean on = !s.access.dark || level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY() + 3;
            if (plan.state[i].is(Blocks.LIGHT)) FittingService.glow(level, p, on ? plan.state[i].getValue(LightBlock.LEVEL) : 0);
            else FittingService.lit(level, p, on);
        }
        if (l.lamp >= l.lamps.length) l.lamp = -1;
    }

    /** Zamestnanci sa otáčajú za tým, kto stojí pri nich. */
    private static void look(ServerLevel level, VenueData.Site s, Life l) {
        for (Villager v : staff(level, s)) {
            LivingEntity to = level.getNearestPlayer(v, 6);
            for (Guest g : l.guests) if (to == null && g.wait > 0 && g.body.distanceToSqr(v) < 25) to = g.body;
            v.setYHeadRot(to == null ? v.yBodyRot : v.yBodyRot + Mth.clamp(Mth.wrapDegrees(yaw(v.position(), to.position()) - v.yBodyRot), -70, 70));
        }
    }

    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)); }

    /** Zvonček na pulte: najbližší zamestnanec pozdraví. */
    static boolean greet(ServerLevel level, VenueData.Site s, ServerPlayer p) {
        Villager v = staff(level, s).stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
        if (v == null) return false;
        v.setYHeadRot(yaw(v.position(), p.position()));
        level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1F, 1F);
        return true;
    }

    // ---------------------------------------------------------------- návštevníci

    /** Koľko ľudí môže byť naraz dnu: banka podľa počtu klientov, ostatné podľa počtu pultov. */
    private static int crowd(MinecraftServer server, VenueData.Site s, Life l) {
        int room = Math.min(6, l.walk.spots.size());
        if (s.company.isEmpty()) return room;
        if (s.company.equals(CasinoHouse.BUILDER)) {
            // V kasíne je rušno od večera do rána, s Dare po celý deň.
            int m = VenueAccess.minute(server.overworld());
            boolean dare = CasinoService.dare(server);
            return Math.min(l.walk.spots.size(), dare ? 34 : m >= OPENS && m < 17 * 60 ? 3 : 10);
        }
        for (NpcBank b : PlayerBankService.wire(server).playerBanks()) {
            if (b.companyId().equals(s.company)) return Math.min(room, b.active() ? 1 + NpcService.city(server).clients(b.id()) / 40 : 0);
        }
        ShopBook.Shop shop = CommerceService.state(server).shops.shops.get(s.company);
        if (shop == null || shop.places.isEmpty()) return Math.min(room, 3);
        // Ľudí je dnu podľa toho, koľko ich u neho naozaj kupuje oproti najsilnejšiemu podniku v meste.
        int most = 1;
        for (ShopBook.Shop x : CommerceService.state(server).shops.shops.values()) most = Math.max(most, buyers(x));
        return Math.min(room, buyers(shop) == 0 ? most > 1 ? 0 : 1 : 1 + 4 * buyers(shop) / most);
    }

    /** Kupujúci dnes a včera spolu. */
    static int buyers(ShopBook.Shop s) { return java.util.Arrays.stream(s.now.bought).sum() + java.util.Arrays.stream(s.bought).sum(); }

    private static void guests(ServerLevel level, VenueData d, VenueData.Site s, Life l, boolean open, long now) {
        if (l.walk == null || now - l.walked > WALK_AGE) {
            l.walk = new VenueWalk(level, s);
            l.walked = now;
        }
        RandomSource r = level.getRandom();
        if (!l.filled && s.company.equals(CasinoHouse.BUILDER)) {
            // Hráč prišiel: v kasíne sa už hrá, hostia sedia pri hrách. Ďalší prichádzajú dverami.
            l.filled = true;
            for (int n = open ? crowd(level.getServer(), s, l) * 3 / 4 : 0; n > 0; n--) {
                arrive(level, l, choose(level, s, l, r), true);
                if (l.guests.isEmpty()) break;
                Guest g = l.guests.getLast();
                if (g.wait == 0) {
                    g.at = g.path.size();
                    g.body.setPos(g.path.getLast());
                }
            }
        }
        if (open && --l.next <= 0 && l.lamp < 0) {
            boolean busy = s.company.equals(CasinoHouse.BUILDER);
            l.next = busy ? 20 + r.nextInt(50) : 60 + r.nextInt(140);
            if (l.guests.size() < crowd(level.getServer(), s, l)) arrive(level, l, choose(level, s, l, r), s.company.equals(CasinoHouse.BUILDER));
        }
        for (Iterator<Guest> it = l.guests.iterator(); it.hasNext(); ) {
            Guest g = it.next();
            // Zabitý sa už len zosype na zem.
            if (g.body.isDeadOrDying()) {
                if (g.body.isRemoved()) it.remove();
                continue;
            }
            if (g.body.isRemoved() || step(level, d, s, l, g, now)) {
                g.body.discard();
                it.remove();
            }
        }
        if (now % 10 == 0) doors(level, l, now);
    }

    /** Voľné miesto pre ďalšieho návštevníka; {@code null} = plno. */
    private static VenueWalk.@org.jspecify.annotations.Nullable Spot choose(ServerLevel level, VenueData.Site s, Life l, RandomSource r) {
        List<VenueWalk.Spot> free = l.walk.spots.stream().filter(q -> l.guests.stream().noneMatch(g -> !g.leaving && g.spot.cell().equals(q.cell()))).toList();
        // Keď je tu Dare, väčšina hostí ide rovno dolu do ALL IN a tam najradšej k obriemu kolesu.
        if (s.company.equals(CasinoHouse.BUILDER) && CasinoService.dare(level.getServer()) && r.nextInt(3) > 0) {
            List<VenueWalk.Spot> down = free.stream().filter(q -> q.cell().getY() < s.origin.getY()).toList();
            List<VenueWalk.Spot> wheel = down.stream().filter(q -> q.game() != null && level.getBlockState(q.game()).getBlock() instanceof sk.realms.economy.content.CasinoBlock b && b.piece == sk.realms.economy.content.CasinoBlock.Piece.WHEEL).toList();
            if (!wheel.isEmpty() && r.nextInt(5) > 1) down = wheel;
            if (!down.isEmpty()) free = down;
        }
        return free.isEmpty() ? null : free.get(r.nextInt(free.size()));
    }

    private static void arrive(ServerLevel level, Life l, VenueWalk.@org.jspecify.annotations.Nullable Spot spot, boolean casino) {
        if (spot == null) return;
        VenueVisitor v = BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT);
        if (v == null) return;
        Guest g = new Guest();
        g.path = l.walk.path(spot.cell());
        g.spot = spot;
        g.body = v;
        Vec3 at = g.path.getFirst();
        v.snapTo(at.x, at.y, at.z, 0, 0);
        v.setNoAi(true);
        v.setNoGravity(true);
        v.setSilent(true);
        v.addTag(VenueSite.TAG);
        v.sheltered = true;
        RandomSource r = level.getRandom();
        v.person = sk.realms.economy.mind.Townsfolk.pick(level.getServer(), r, casino ? 18 : 8);
        Holder.Reference<net.minecraft.world.entity.npc.villager.VillagerType> type = BuiltInRegistries.VILLAGER_TYPE.getRandom(r).orElseThrow();
        // Deti a starí do budovy nechodia v pracovnom odeve.
        var work = v.stage() == 0 || v.stage() == 3 ? BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(net.minecraft.world.entity.npc.villager.VillagerProfession.NONE) : BuiltInRegistries.VILLAGER_PROFESSION.getRandom(r).orElseThrow();
        v.setVillagerData(new VillagerData(type, work, 1 + r.nextInt(3)));
        if (level.addFreshEntity(v)) l.guests.add(g);
    }

    /** Krok návštevníka; {@code true} = odišiel. */
    private static boolean step(ServerLevel level, VenueData d, VenueData.Site s, Life l, Guest g, long now) {
        boolean casino = s.company.equals(CasinoHouse.BUILDER);
        if (g.wait > 0) {
            if (casino && --g.next <= 0) g.next = CasinoShow.guest(level, g, l.guests);
            if (casino && g.body.isCustomNameVisible() && g.wait % 100 == 0) g.body.setCustomNameVisible(false);
            if (--g.wait > 0) return false;
            if (g.body.seated()) {
                g.body.seat(false);
                g.body.setPos(g.path.getLast());
            }
            g.body.setCustomNameVisible(false);
            g.body.setCustomName(null);
            g.leaving = true;
            g.at = g.path.size() - 2;
            count(level.getServer(), d, s);
        }
        if (g.leaving ? g.at < 0 : g.at >= g.path.size()) {
            if (g.leaving) return true;
            g.wait = (casino ? 500 : 120) + level.getRandom().nextInt(casino ? 900 : 160);
            g.next = 20 + level.getRandom().nextInt(50);
            if (g.spot.seat() != null) {
                // Sedí kúsok od stroja, aby mal kolená kam dať.
                Vec3 seat = Vec3.atBottomCenterOf(g.spot.seat()), back = seat.subtract(g.spot.look()).multiply(1, 0, 1).normalize();
                g.body.setPos(seat.add(back.scale(.16)));
                g.body.seat(true);
            }
            turn(g.body, yaw(g.body.position(), g.spot.look()));
            g.body.setCustomName(line(level.getRandom(), s));
            g.body.setCustomNameVisible(true);
            return false;
        }
        Vec3 to = g.path.get(g.at), from = g.body.position(), way = to.subtract(from);
        BlockPos cell = BlockPos.containing(to.x, to.y + .1, to.z);
        BlockState door = level.getBlockState(cell);
        if (door.getBlock() instanceof DoorBlock b && !door.getValue(DoorBlock.OPEN)) {
            b.setOpen(g.body, level, door, cell, true);
            l.doors.put(cell, now);
        }
        double flat = way.horizontalDistance();
        if (flat <= SPEED) {
            g.body.setPos(to);
            g.at += g.leaving ? -1 : 1;
            return false;
        }
        g.body.setPos(from.add(way.scale(SPEED / flat)));
        turn(g.body, Mth.rotLerp(.4F, g.body.getYRot(), yaw(from, to)));
        return false;
    }

    private static void turn(LivingEntity e, float yaw) {
        e.setYRot(yaw);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
    }

    private static void count(MinecraftServer server, VenueData d, VenueData.Site s) {
        long day = EconomyService.day(server);
        if (s.access.servedDay != day) s.access.served = 0;
        s.access.servedDay = day;
        s.access.served++;
        d.setDirty();
    }

    /** Dvere, ktoré otvoril návštevník, sa za ním zavrú. */
    private static void doors(ServerLevel level, Life l, long now) {
        l.doors.entrySet().removeIf(e -> {
            if (now - e.getValue() < 15 || !level.getEntitiesOfClass(LivingEntity.class, new AABB(e.getKey()).inflate(.7)).isEmpty()) return false;
            BlockState s = level.getBlockState(e.getKey());
            if (s.getBlock() instanceof DoorBlock b && s.getValue(DoorBlock.OPEN)) b.setOpen(null, level, s, e.getKey(), false);
            return true;
        });
    }

    /** Čo povie návštevník: finančné podniky majú všetky vety svoje, ostatné tri a spoločné. */
    private static Component line(RandomSource r, VenueData.Site s) {
        String kind = VenuePlan.info(s.venue).mainKind();
        int n = r.nextInt(LINES);
        boolean own = n < 3 || java.util.Set.of("bank", "insurance", "investment_company", "exchange").contains(kind);
        return Component.translatable("realms_economy.visitor." + (own ? kind : "any") + "." + n);
    }

    /** Klik na návštevníka: je to konkrétny mešťan, otvorí sa jeho karta. */
    static void talk(ServerPlayer p, VenueVisitor v) {
        if (v.person != null && sk.realms.economy.menu.PersonMenu.open(p, v.person)) return;
        VenueData.@Nullable Site s = VenueSite.at(VenueData.get(p.level().getServer()), v.blockPosition());
        if (s != null) p.sendOverlayMessage(line(p.getRandom(), s));
    }
}

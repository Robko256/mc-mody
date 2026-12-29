package sk.realms.elite.astral;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/** Vstup na Dvor Siedmich, návrat, smrť zakladateľa na tróne a sedenie. O všetkom rozhoduje server. */
public final class AstralService {
    public static final ResourceKey<Level> ASTRAL = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "astral"));
    /** Pred bránou na konci mosta; trón v Sieni siedmich chrbtom k oknu mory; stred kupoly (súradnice z tools/art/elite/astral/residence.py). */
    private static final Vec3 ARRIVAL = new Vec3(0.5, 109, 90.5);
    public static final BlockPos THRONE = new BlockPos(0, 131, -10);
    private static final BlockPos DOME = new BlockPos(0, 133, -18);
    private static final AABB HALL = new AABB(-14, 131, -32, 15, 160, -3);
    private static final String SEAT = "realms_elite_seat";
    /** Kto práve prešiel bránou, nech ho hneď nevráti (tik servera). */
    private static final Map<UUID, Integer> PASSED = new HashMap<>();
    private static final Set<UUID> FALLEN = new java.util.HashSet<>();

    private AstralService() { }

    public static void register(IEventBus bus) {
        bus.addListener(BreakBlockEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer sp && foreign(sp)) e.setCanceled(true);
        });
        // V Astráli je Elita nezraniteľná; v spojení sa nesmie nič stať ani tomu druhému.
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && untouchable(sp)) e.setCanceled(true);
        });
        Meeting.register(bus);
        ManorService.register(bus);
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && foreign(sp)) e.setCanceled(true);
        });
    }

    public static void reset() {
        PASSED.clear();
        ManorService.reset();
        FALLEN.clear();
    }

    /** Rezidenciu zakladateľa smie prestavať len on. */
    private static boolean foreign(ServerPlayer sp) { return inside(sp) && (!EliteService.founder(sp) || Meeting.zone(sp)); }

    /** Komu sa v Astráli nedá ublížiť: členovi Elity a obom účastníkom spojenia. */
    public static boolean untouchable(ServerPlayer sp) { return inside(sp) && (member(sp) || Meeting.zone(sp)); }

    public static boolean inside(ServerPlayer sp) { return sp.level().dimension() == ASTRAL; }

    private static boolean member(ServerPlayer sp) { return EliteService.order(sp.level().getServer()).seats.contains(sp.getUUID().toString()); }

    /** Vstup alebo návrat, podľa toho, kde člen práve je. */
    public static boolean cross(ServerPlayer sp) {
        if (inside(sp)) {
            if (Meeting.host(sp)) Meeting.end(sp.level().getServer());
            else leave(sp);
            return true;
        }
        if (!member(sp)) return false;
        ServerLevel astral = sp.level().getServer().getLevel(ASTRAL);
        if (astral == null) return false;
        Order.Member m = EliteService.member(sp);
        if (m != null) {
            m.back = sp.level().dimension().identifier().toString();
            m.backAt = ManorService.beforeGate(sp);
            if (m.backAt == null) m.backAt = new double[] {sp.getX(), sp.getY(), sp.getZ(), sp.getYRot()};
            m.astral = true;
            EliteSavedData.get(sp.level().getServer()).setDirty();
        }
        go(sp, astral, ARRIVAL, 180);
        return true;
    }

    /** Brána v Astráli vracia do sveta; tesne po príchode ešte nie. */
    /** Pred koľkými tikmi naposledy prešiel bránou (−1 = ešte nikdy); pre herné testy. */
    public static int passed(ServerPlayer sp) {
        Integer at = PASSED.get(sp.getUUID());
        return at == null ? -1 : sp.level().getServer().getTickCount() - at;
    }

    static void gate(ServerPlayer sp) {
        Integer at = PASSED.get(sp.getUUID());
        if (at != null && sp.level().getServer().getTickCount() - at < 40) return;
        PASSED.put(sp.getUUID(), sp.level().getServer().getTickCount());
        // Brána v podkroví domu vo svete ľudí vedie opačne a pustí len člena Elity.
        sp.level().getServer().execute(() -> {
            if (inside(sp)) leave(sp);
            else cross(sp);
        });
    }

    private static void leave(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Order.Member m = EliteService.member(sp);
        if (m != null && m.backAt != null && m.backAt.length == 4) {
            ServerLevel to = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(m.back)));
            double[] b = m.backAt;
            m.backAt = null;
            EliteSavedData.get(server).setDirty();
            if (to != null) {
                go(sp, to, new Vec3(b[0], b[1], b[2]), (float) b[3]);
                return;
            }
        }
        // Po návrate zo smrti ide domov, k posteli alebo na začiatok sveta.
        TeleportTransition home = sp.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
        go(sp, home.newLevel(), home.position(), home.yRot());
    }

    public static void go(ServerPlayer sp, ServerLevel level, Vec3 at, float yaw) {
        MinecraftServer server = level.getServer();
        sp.stopRiding();
        glow(sp);
        PASSED.put(sp.getUUID(), server.getTickCount());
        sp.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0, true);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.fallDistance = 0;
        glow(sp);
    }

    private static void glow(ServerPlayer sp) {
        ServerLevel l = sp.level();
        sk.realms.elite.reign.Arcana.burst(l, sk.realms.elite.reign.Act.MORA, sp.getX(), sp.getY() + 1, sp.getZ(), 9, 0.4);
        l.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.6F);
    }

    // ------------------------------------------------------------------ smrť

    /** Zakladateľ nezomrie: bez straty sa preberie na tróne v sieni. Kým nie je v hre Supreme, nič za to nedlží. */
    public static boolean spare(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.founder(sp) || server.getLevel(ASTRAL) == null) return false;
        sp.setHealth(sp.getMaxHealth());
        sp.removeAllEffects();
        sp.clearFire();
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.invulnerableTime = 60;
        sp.fallDistance = 0;
        FALLEN.add(sp.getUUID());
        sk.realms.elite.supreme.SupremeService.spared(sp);
        return true;
    }

    private static void wake(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        ServerLevel astral = server.getLevel(ASTRAL);
        Order.Member m = EliteService.member(sp);
        if (m != null) {
            m.backAt = null;
            EliteSavedData.get(server).setDirty();
        }
        go(sp, astral, new Vec3(THRONE.getX() + 0.5, THRONE.getY(), THRONE.getZ() - 1.5), 180);
        sp.sendSystemMessage(Component.translatable("realms_elite.astral.spared"));
        BlockState s = astral.getBlockState(THRONE);
        if (s.is(AstralContent.THRONE)) sit(sp, THRONE, s);
    }

    // ------------------------------------------------------------------ sedenie

    static void sit(ServerPlayer sp, BlockPos at, BlockState s) {
        ServerLevel level = sp.level();
        if (s.is(AstralContent.THRONE) && !EliteService.founder(sp)) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.astral.throne.locked"));
            return;
        }
        if (sp.isPassenger() || !level.getEntitiesOfClass(Entity.class, new AABB(at), e -> e.entityTags().contains(SEAT) && e.isVehicle()).isEmpty()) return;
        Entity seat = EntityType.INTERACTION.create(level, EntitySpawnReason.TRIGGERED);
        if (seat == null) return;
        float turn = AstralBlocks.Chair.turn(s);
        seat.snapTo(at.getX() + 0.5, at.getY() + (s.is(AstralContent.THRONE) ? 1.5 : 1), at.getZ() + 0.5 + (s.is(AstralContent.THRONE) ? 0.3 * Math.cos(Math.toRadians(turn)) : 0), -turn, 0);
        seat.addTag(SEAT);
        level.addFreshEntity(seat);
        sp.startRiding(seat, true, true);
        // Chrbtom k operadlu, nech prišiel odkiaľkoľvek.
        sp.forceSetRotation(-turn, false, 0, false);
        sp.setYBodyRot(-turn);
        if (s.is(AstralContent.THRONE)) sk.realms.elite.reign.PlumeNetwork.near(sp, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.GROW, sp.getId(), 0));
    }

    /** O koľko je Argos na tróne väčší a po koľkých krokoch dorastie. */
    private static final double KING = 0.7, STEP = 0.07;
    private static final net.minecraft.resources.Identifier ENTHRONED = net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "throne");

    /** Trón je stavaný na väčšieho: kým na ňom sedí, pod kožou z tmy dorastie, a keď vstane, vráti sa. */
    private static void enthrone(ServerPlayer sp) {
        var size = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (size == null) return;
        var was = size.getModifier(ENTHRONED);
        boolean sits = sp.getVehicle() instanceof Entity v && v.entityTags().contains(SEAT) && v.blockPosition().closerThan(THRONE, 3) && sp.level().dimension() == ASTRAL;
        if (!sits && was == null) return;
        double now = was == null ? 0 : was.amount(), to = sits ? KING : 0;
        if (now == to && sits) return;
        if (!sits && now == KING) sk.realms.elite.reign.PlumeNetwork.near(sp, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.GROW, sp.getId(), 0));
        now = sits ? Math.min(to, now + STEP) : Math.max(0, now - STEP * 2);
        size.removeModifier(ENTHRONED);
        if (now > 0) size.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(ENTHRONED, now, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Pre snímky: posadí hráča na trón alebo na najbližšie kreslo pri ňom. */
    public static void review(ServerPlayer sp, boolean throne) {
        ServerLevel level = sp.level();
        BlockPos at = throne ? THRONE : BlockPos.findClosestMatch(THRONE, 24, 6, p -> level.getBlockState(p).is(AstralContent.CHAIR)).orElseThrow();
        sit(sp, at, level.getBlockState(at));
    }

    // ------------------------------------------------------------------ chod

    public static void tick(MinecraftServer server) {
        ManorService.tick(server);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) enthrone(sp);
        ServerLevel court = server.getLevel(ASTRAL);
        // Pod kupolou lietajú mory a klavír v knižnici hrá.
        if (court != null && !court.players().isEmpty()) sk.realms.elite.home.HomeService.tick(court, DOME, HALL);
        if (!FALLEN.isEmpty()) {
            for (UUID id : FALLEN) {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null) wake(sp);
            }
            FALLEN.clear();
        }
        if (server.getTickCount() % 20 != 0) return;
        Meeting.tick(server);
        ServerLevel astral = server.getLevel(ASTRAL);
        if (astral == null || astral.players().isEmpty()) return;
        // Kto spadne z ostrova, vráti sa k bráne; opustené sedadlá zmiznú.
        for (ServerPlayer sp : java.util.List.copyOf(astral.players())) if (sp.getY() < 12 && !sp.isSpectator() && !Meeting.zone(sp)) go(sp, astral, ARRIVAL, 180);
        for (Entity e : java.util.stream.StreamSupport.stream(astral.getAllEntities().spliterator(), false).filter(e -> e.entityTags().contains(SEAT) && !e.isVehicle()).toList()) e.discard();
    }
}

package sk.realms.elite.dimen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.dimen.Dimen.Access;
import sk.realms.elite.dimen.Dimen.End;
import sk.realms.elite.dimen.Dimen.Gate;
import sk.realms.elite.dimen.Dimen.Refusal;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.world.EliteService;

/** Brány vo svete: stavanie, prechod, mýto a krátke skladanie priestoru. Pravdu má záznam {@link Dimen.Gate}, blok je len telo. */
public final class Gates {
    /** Ako dlho treba stáť v spoplatnenej bráne, kým sa zaplatí; koľko po prechode brána toho istého nevezme. */
    private static final int CONFIRM = 30, REST = 30;

    private static final class Fold {
        final Gate gate = new Gate();
        int until;
    }

    private record Doubt(int gate, int since, int seen) {
    }

    private static final Map<Integer, Fold> FOLDS = new HashMap<>();
    private static final Map<UUID, Integer> RESTING = new HashMap<>();
    private static final Map<UUID, Doubt> DOUBTS = new HashMap<>();
    private static int nextFold = -1;

    private Gates() {
    }

    static void reset() {
        FOLDS.clear();
        RESTING.clear();
        DOUBTS.clear();
    }

    private static @Nullable Gate find(MinecraftServer server, int id) {
        if (id >= 0) return DimenService.dimen(server).gate(id);
        Fold f = FOLDS.get(id);
        return f == null ? null : f.gate;
    }

    // ------------------------------------------------------------------ stavanie

    static End end(ServerLevel level, BlockPos pos, Direction side) {
        int scene = level.dimension() == Level.NETHER ? 3 : level.dimension() == Level.END ? 4 : level.dimension() != Level.OVERWORLD ? 5
                : pos.getY() < level.getSeaLevel() - 12 && !level.canSeeSky(pos.above(3)) ? 2
                : level.getBiome(pos).is(BiomeTags.IS_OCEAN) || level.getBiome(pos).is(BiomeTags.IS_BEACH) || level.getBiome(pos).is(BiomeTags.IS_RIVER) ? 1 : 0;
        return new End(DimenService.world(level), pos.getX(), pos.getY(), pos.getZ(), side.get2DDataValue(), scene);
    }

    /** Zmestí sa sem prstenec (3 široký, 3 vysoký) na pevnú zem a dá sa pred ním stáť? */
    static boolean room(ServerLevel level, BlockPos pos, Direction side) {
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above(3)) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()) return false;
        Direction right = side.getClockWise();
        for (int w = -1; w <= 1; w++) for (int h = 0; h < 3; h++) {
            BlockPos p = pos.relative(right, w).above(h);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || level.getBlockState(p).is(DimenContent.GATE.get())) return false;
        }
        for (int h = 0; h < 2; h++) if (!level.getBlockState(pos.relative(side).above(h)).getCollisionShape(level, pos.relative(side).above(h)).isEmpty()) return false;
        return true;
    }

    /** Najbližšie vhodné miesto nad alebo pod daným bodom. */
    static @Nullable BlockPos fit(ServerLevel level, BlockPos near, Direction side) {
        for (int dy : new int[]{0, 1, -1, 2, -2, -3}) if (room(level, near.above(dy), side)) return near.above(dy);
        return null;
    }

    static @Nullable BlockPos ahead(ServerPlayer sp) {
        Direction look = sp.getDirection();
        for (int far : new int[]{3, 2, 4}) {
            BlockPos p = fit(sp.level(), sp.blockPosition().relative(look, far), look.getOpposite());
            if (p != null) return p;
        }
        return null;
    }

    private static boolean astral(String world) { return world.equals(sk.realms.elite.astral.AstralService.ASTRAL.identifier().toString()); }

    static Refusal check(ServerPlayer sp) {
        // Astrál je zatiaľ rezidencia zakladateľa; stavať v nej smie len on.
        if (astral(DimenService.world(sp.level())) && !EliteService.founder(sp)) return Refusal.NOT_YOURS;
        BlockPos pos = ahead(sp);
        if (pos == null) return Refusal.NO_ROOM;
        if (DimenService.anchored(sp.level(), pos.getX(), pos.getY(), pos.getZ())) return Refusal.ANCHOR;
        Dimen d = DimenService.dimen(sp.level().getServer());
        Gate g = d.pending();
        if (g == null) return d.load() + 1 > d.strength() ? Refusal.STRENGTH : Refusal.NONE;
        if (!g.a.world.equals(DimenService.world(sp.level()))) return d.load() + 1 > d.strength() ? Refusal.STRENGTH : Refusal.NONE;
        return pos.distSqr(new BlockPos(g.a.x, g.a.y, g.a.z)) < 64 ? Refusal.CLOSE : Refusal.NONE;
    }

    /** Postaví pred hráča koniec brány. */
    static Refusal build(ServerPlayer sp) {
        Refusal r = check(sp);
        if (r != Refusal.NONE) return r;
        MinecraftServer server = sp.level().getServer();
        Dimen d = DimenService.dimen(server);
        BlockPos pos = ahead(sp);
        Direction side = sp.getDirection().getOpposite();
        Gate g = d.build(end(sp.level(), pos, side));
        if (g == null) return Refusal.STRENGTH;
        if (g.name.isEmpty()) g.name = net.minecraft.network.chat.Component.translatable("realms_elite.dimen.gate.name", g.id).getString();
        DimenService.dirty(server);
        body(sp.level(), g, g.b == null ? 0 : 1);
        refresh(server, g);
        DimenService.say(sp, g.b == null ? "gate.first" : "gate.joined", g.name);
        sp.level().playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.PLAYERS, 1.2F, 0.6F);
        return Refusal.NONE;
    }

    /** Postaví prvý koniec brány s hotovým cieľom (snímky, neskôr brány modulov). */
    public static @Nullable Gate place(ServerLevel level, BlockPos pos, Direction side, String name, End to) {
        Dimen d = DimenService.dimen(level.getServer());
        if (d.pending() != null || d.build(end(level, pos, side)) == null) return null;
        Gate g = d.build(to);
        if (g == null) return null;
        g.name = name;
        DimenService.dirty(level.getServer());
        body(level, g, 0);
        return g;
    }

    private static void body(ServerLevel level, Gate g, int end) {
        End e = g.end(end);
        BlockPos pos = new BlockPos(e.x, e.y, e.z);
        level.setBlockAndUpdate(pos, DimenContent.GATE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(e.side)));
        if (level.getBlockEntity(pos) instanceof GateBlockEntity be) {
            be.bind(g.id, end);
            show(g, be);
        }
    }

    private static void show(Gate g, GateBlockEntity be) {
        End other = g.end(1 - be.end);
        be.show(g.name, g.toll, other == null ? -1 : other.scene, g.works());
    }

    /** Prekreslí obe načítané telá brány. */
    static void refresh(MinecraftServer server, Gate g) {
        for (int i = 0; i < 2; i++) {
            GateBlockEntity be = loaded(server, g, i);
            if (be != null) show(g, be);
        }
    }

    private static @Nullable GateBlockEntity loaded(MinecraftServer server, Gate g, int end) {
        End e = g.end(end);
        ServerLevel level = e == null ? null : DimenService.level(server, e.world);
        BlockPos pos = e == null ? null : new BlockPos(e.x, e.y, e.z);
        return level != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof GateBlockEntity be && be.gate == g.id ? be : null;
    }

    /** Zruší bránu; telo v nenačítanom kuse sveta zmizne samo, keď sa načíta. */
    public static Refusal remove(MinecraftServer server, int id) {
        Gate g = find(server, id);
        if (g == null) return Refusal.EMPTY;
        GateBlockEntity[] bodies = {loaded(server, g, 0), loaded(server, g, 1)};
        if (id < 0) FOLDS.remove(id);
        else {
            DimenService.dimen(server).gates.remove(g);
            DimenService.dirty(server);
        }
        for (GateBlockEntity be : bodies) if (be != null) fall((ServerLevel) be.getLevel(), be.getBlockPos());
        return Refusal.NONE;
    }

    private static void fall(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        DimenNetwork.around(level, Vec3.atBottomCenterOf(pos), DimenNetwork.Fx.at(DimenNetwork.Effect.SHUT, Vec3.atBottomCenterOf(pos).add(0, 1.75, 0), 14));
    }

    // ------------------------------------------------------------------ skladanie

    /** Na chvíľu spojí miesto pred hráčom s miestom, kam ukazuje. */
    static Refusal fold(ServerPlayer sp, BlockPos far, int ticks) {
        ServerLevel level = sp.level();
        BlockPos near = ahead(sp);
        Direction side = sp.getDirection().getOpposite();
        BlockPos there = fit(level, far, side);
        if (near == null || there == null) return Refusal.NO_ROOM;
        if (near.distSqr(there) < 64) return Refusal.CLOSE;
        if (DimenService.anchored(level, near.getX(), near.getY(), near.getZ()) || DimenService.anchored(level, there.getX(), there.getY(), there.getZ())) return Refusal.ANCHOR;
        unfold(level.getServer());
        Fold f = new Fold();
        f.gate.id = nextFold--;
        f.gate.access = Access.PUBLIC;
        f.gate.a = end(level, near, side);
        f.gate.b = end(level, there, side);
        f.until = level.getServer().getTickCount() + ticks;
        FOLDS.put(f.gate.id, f);
        body(level, f.gate, 0);
        body(level, f.gate, 1);
        level.playSound(null, near, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1.2F, 0.5F);
        level.playSound(null, there, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1.2F, 0.5F);
        return Refusal.NONE;
    }

    static void unfold(MinecraftServer server) { for (int id : List.copyOf(FOLDS.keySet())) remove(server, id); }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        for (Fold f : List.copyOf(FOLDS.values())) if (now >= f.until) remove(server, f.gate.id);
        if (now % 200 == 0) {
            RESTING.values().removeIf(t -> t < now);
            DOUBTS.values().removeIf(d -> now - d.seen > 40);
        }
    }

    // ------------------------------------------------------------------ prechod

    static void tick(ServerLevel level, BlockPos pos, GateBlockEntity be) {
        MinecraftServer server = level.getServer();
        int now = server.getTickCount();
        Gate g = find(server, be.gate);
        End here = g == null ? null : g.end(be.end);
        if (here == null || !here.at(DimenService.world(level), pos.getX(), pos.getY(), pos.getZ())) {
            // Záznam už neexistuje: telo zmizne.
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            return;
        }
        if (now % 20 == 0) show(g, be);
        if (!g.works() || (now & 1) == 0) return;
        Direction side = Direction.from2DDataValue(here.side);
        boolean alongX = side.getAxis() == Direction.Axis.Z;
        AABB in = new AABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5).inflate(alongX ? 1.2 : 0.2, 0, alongX ? 0.2 : 1.2);
        for (Entity e : level.getEntities((Entity) null, in, x -> x.isAlive() && !x.isSpectator() && !x.isPassenger() && !(x instanceof Projectile))) enter(level, e, g, 1 - be.end, now);
    }

    /** Kto za bytosť alebo vec zodpovedá: jazdec, majiteľ, ten, kto ju vedie alebo hodil. */
    private static @Nullable ServerPlayer guide(Entity e) {
        if (e instanceof ServerPlayer sp) return sp;
        for (Entity p : e.getIndirectPassengers()) if (p instanceof ServerPlayer sp) return sp;
        if (e instanceof ItemEntity item && item.getOwner() instanceof ServerPlayer sp) return sp;
        if (e instanceof Mob m && m.getLeashHolder() instanceof ServerPlayer sp) return sp;
        return e instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer sp ? sp : null;
    }

    private static boolean elite(ServerPlayer sp) {
        return EliteService.order(sp.level().getServer()).seats.contains(sp.getUUID().toString()) || NecroService.is(sp) || DimenService.is(sp);
    }

    static boolean allowed(ServerPlayer sp, Gate g) {
        return DimenService.is(sp) || EliteService.founder(sp) || g.access == Access.PUBLIC || g.access == Access.ELITE && elite(sp);
    }

    private static void enter(ServerLevel level, Entity e, Gate g, int to, int now) {
        if (RESTING.getOrDefault(e.getUUID(), 0) > now) return;
        MinecraftServer server = level.getServer();
        End out = g.end(to);
        ServerLevel there = DimenService.level(server, out.world);
        if (there == null) return;
        ServerPlayer who = guide(e);
        // Do Astrálu sa nikto okrem Elity nedostane, ani verejnou bránou.
        if (astral(out.world) && (who == null || !elite(who) && !EliteService.founder(who))) {
            if (e == who) hold(who, now, "gate.locked");
            return;
        }
        // Bez ľudí prejde verejnou bránou len pokojná bytosť alebo vec; príšery a armáda mŕtvych nie.
        if (who == null ? g.access != Access.PUBLIC || e instanceof Enemy || Bond.of(e) != null : !allowed(who, g)) {
            if (e == who) hold(who, now, "gate.locked");
            return;
        }
        if (DimenService.anchored(level, e.getX(), e.getY(), e.getZ()) || DimenService.anchored(there, out.x, out.y, out.z) || Powers.caged(e)) {
            if (who != null) hold(who, now, "refusal.anchor");
            return;
        }
        if (who != null && !DimenService.is(who) && !DimenService.knows(who, out.world)) {
            hold(who, now, "gate.unknown");
            return;
        }
        // Cudzie veci a zvieratá idú len tam, kde je svet načítaný; hráč si cieľ načíta sám.
        BlockPos at = new BlockPos(out.x, out.y, out.z);
        boolean rider = who != null && (e == who || e.hasIndirectPassenger(who));
        if (!rider && !there.isLoaded(at)) return;
        long toll = rider && !DimenService.is(who) && !EliteService.founder(who) ? g.toll : 0;
        if (toll > 0 && !confirmed(who, g, toll, now)) return;
        there.getChunk(at);
        Vec3 spot = spot(there, e, out);
        if (spot == null) {
            if (who != null) hold(who, now, "gate.blocked");
            return;
        }
        if (toll > 0 && !pay(server, who, g, toll)) {
            hold(who, now, "gate.poor", toll);
            return;
        }
        travel(level, there, e, who, spot, Direction.from2DDataValue(out.side).toYRot());
        if (g.id >= 0 && rider) {
            Dimen d = DimenService.dimen(server);
            g.uses++;
            g.earned += toll;
            d.passed++;
            DimenService.dirty(server);
            if (!DimenService.is(who) && !EliteService.founder(who)) sk.realms.elite.api.EliteApi.crossed(server, who.getGameProfile().name(), g.name);
        }
    }

    private static void hold(ServerPlayer sp, int now, String key, Object... args) {
        RESTING.put(sp.getUUID(), now + REST);
        DOUBTS.remove(sp.getUUID());
        DimenService.say(sp, key, args);
    }

    private static boolean confirmed(ServerPlayer sp, Gate g, long toll, int now) {
        Doubt d = DOUBTS.get(sp.getUUID());
        if (d == null || d.gate != g.id || now - d.seen > 10) d = new Doubt(g.id, now, now);
        DOUBTS.put(sp.getUUID(), new Doubt(d.gate, d.since, now));
        if (now - d.since < CONFIRM) {
            if (now == d.since) DimenService.say(sp, "gate.toll", toll);
            return false;
        }
        DOUBTS.remove(sp.getUUID());
        return true;
    }

    private static boolean pay(MinecraftServer server, ServerPlayer payer, Gate g, long toll) {
        UUID owner = DimenService.dimen(server).id();
        // Bez Dimenzionistu nemá mýto komu ísť, brána je zatiaľ voľná.
        if (owner == null) return true;
        var state = EconomyService.state(server);
        String to = Ledger.playerAccountId(owner);
        if (!state.ledger().hasAccount(to)) return true;
        return state.ledger().transfer(TxType.TRANSFER, EconomyService.account(payer).id(), to, toll, "realms_elite.dimen.tx.toll",
                "gate:" + g.id + ":" + payer.getUUID() + ":" + server.getTickCount(), EconomyService.day(server), EconomyService.time(server)).ok();
    }

    private static @Nullable Vec3 spot(ServerLevel level, Entity e, End out) {
        Direction side = Direction.from2DDataValue(out.side);
        for (double far : new double[]{1.3, 1.9, 1, -1.3}) for (double up : new double[]{0.02, 0.6, 1.02}) {
            Vec3 at = new Vec3(out.x + 0.5 + side.getStepX() * far, out.y + up, out.z + 0.5 + side.getStepZ() * far);
            if (level.noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at))) return at;
        }
        return null;
    }

    private static void travel(ServerLevel from, ServerLevel to, Entity e, @Nullable ServerPlayer who, Vec3 spot, float yaw) {
        int now = from.getServer().getTickCount();
        List<Mob> led = new ArrayList<>();
        if (e == who) for (Mob m : from.getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(9), m -> m.getLeashHolder() == e)) led.add(m);
        from.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.4F);
        Vec3 speed = e instanceof Player ? Vec3.ZERO : Vec3.directionFromRotation(0, yaw).scale(Math.min(0.4, e.getDeltaMovement().horizontalDistance()));
        RESTING.put(e.getUUID(), now + REST);
        Entity arrived = e.teleport(new TeleportTransition(to, spot, speed, yaw, e.getXRot(), TeleportTransition.DO_NOTHING));
        if (arrived == null) return;
        arrived.resetFallDistance();
        for (Entity p : arrived.getIndirectPassengers()) RESTING.put(p.getUUID(), now + REST);
        for (Mob m : led) {
            m.dropLeash();
            Entity moved = m.teleport(new TeleportTransition(to, spot, Vec3.ZERO, yaw, 0, TeleportTransition.DO_NOTHING));
            RESTING.put(m.getUUID(), now + REST);
            if (moved instanceof Mob mm) mm.setLeashedTo(arrived, true);
        }
        to.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.1F);
    }

    /** Klik na bránu: Dimenzionistovi otvorí mapu, zakladateľ ju zavrie alebo povolí, ostatným povie, kam vedie. */
    static void click(ServerPlayer sp, GateBlockEntity be) {
        MinecraftServer server = sp.level().getServer();
        Gate g = find(server, be.gate);
        if (g == null || g.id < 0) return;
        if (DimenService.is(sp)) {
            DimenMenu.open(sp);
            return;
        }
        if (EliteService.founder(sp)) {
            g.sealed = !g.sealed;
            DimenService.dirty(server);
            refresh(server, g);
            DimenService.say(sp, g.sealed ? "gate.sealed" : "gate.unsealed", g.name);
            return;
        }
        if (!g.works()) DimenService.say(sp, "gate.shut", g.name);
        else if (!allowed(sp, g)) DimenService.say(sp, "gate.locked");
        else if (g.toll > 0) DimenService.say(sp, "gate.about_toll", g.name, g.toll);
        else DimenService.say(sp, "gate.about", g.name);
    }
}

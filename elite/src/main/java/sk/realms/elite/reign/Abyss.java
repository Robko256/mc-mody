package sk.realms.elite.reign;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;

/** Mesiac Red Moona a brucho Devourera: kto je vnútri, ako sa tam dostane a ako von. Ľudia sú tam ako podoby, skutoční hráči naozaj. */
public final class Abyss {
    public static final ResourceKey<Level> MOON = key("moon"), BELLY = key("belly");
    /** Skutočného hráča svet amoka po dvadsiatich minútach vypľuje, nech Argos robí čokoľvek. */
    private static final int LIMIT = 24_000;
    /** Mesto visí nad mesiacom dolu hlavou: polovica šírky, výška a kde má svoju zem. */
    private static final int HALF = 24, TALL = 18, SKY = 114, BATCH = 4000;
    private static final Deque<Piece> TOWN = new ArrayDeque<>();

    private record Piece(BlockPos at, BlockState state) {
    }

    private Abyss() {
    }

    private static ResourceKey<Level> key(String name) { return ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(RealmsElite.MODID, name)); }

    static void reset() { TOWN.clear(); }

    static boolean inside(Level level) { return level.dimension() == MOON || level.dimension() == BELLY; }

    private static @Nullable ServerLevel world(MinecraftServer server, Servant s) { return server.getLevel(s.is(Senti.RED_MOON) ? MOON : BELLY); }

    /** Prenesie hráča dnu; {@code guest} = Argos, ktorý sa ide len pozrieť. */
    static boolean enter(Amok.Here c, ServerPlayer sp, boolean guest) {
        ServerLevel to = world(c.server, c.s);
        Reign r = ReignService.reign(c.server);
        if (to == null || inside(sp.level()) || r.captive(sp.getUUID()) != null) return false;
        Reign.Captive x = new Reign.Captive();
        x.player = sp.getUUID().toString();
        x.servant = c.s.id;
        x.level = ReignService.id(sp.level());
        x.x = sp.getX();
        x.y = sp.getY();
        x.z = sp.getZ();
        x.yaw = sp.getYRot();
        x.guest = guest;
        x.since = c.server.overworld().getGameTime();
        r.captives.add(x);
        if (!guest) {
            Note n = c.s.mark(x.player, sp.getGameProfile().name());
            n.player = n.held = true;
        }
        if (c.s.is(Senti.RED_MOON)) copy(c);
        Vec3 at = c.s.is(Senti.RED_MOON) ? spot(c.s, guest ? "argos" : x.player) : new Vec3(guest ? 3.5 : -2.5, AbyssGenerator.ACID + 2, 2.5);
        AstralService.go(sp, to, at, 0);
        if (!guest) Amok.say(sp, c.s.monster().key() + ".inside");
        c.dirty();
        return true;
    }

    /** Vráti ho tam, odkiaľ prišiel. */
    static boolean free(MinecraftServer server, UUID who) {
        Reign r = ReignService.reign(server);
        Reign.Captive x = r.captive(who);
        ServerPlayer sp = server.getPlayerList().getPlayer(who);
        // Kto práve nie je v hre, toho vypustí, keď sa vráti.
        if (x == null || sp == null) return false;
        r.captives.remove(x);
        Servant s = r.servant(x.servant);
        if (s != null) s.notes.removeIf(n -> n.id.equals(x.player));
        ServerLevel back = ReignService.level(server, x.level);
        if (inside(sp.level())) AstralService.go(sp, back == null ? server.overworld() : back, new Vec3(x.x, x.y, x.z), x.yaw);
        ReignService.dirty(server);
        return true;
    }

    /** Amok skončil alebo ho niekto zastavil: všetci von. */
    static void empty(MinecraftServer server, Servant s) { for (Reign.Captive x : List.copyOf(ReignService.reign(server).captives)) if (x.servant == s.id) free(server, UUID.fromString(x.player)); }

    /** Oblivion na skutočnom hráčovi: zobudí sa vo svojej posteli a nevie, čo vedel. */
    static void erase(MinecraftServer server, UUID who) {
        ServerPlayer sp = server.getPlayerList().getPlayer(who);
        Reign.Captive x = ReignService.reign(server).captive(who);
        if (sp == null || x == null) return;
        ReignService.reign(server).captives.remove(x);
        sp.setExperienceLevels(0);
        sp.setExperiencePoints(0);
        sp.teleport(sp.findRespawnPositionAndUseSpawnBlock(false, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
        Amok.say(sp, "red_moon.nobody");
    }

    static void quake(MinecraftServer server, Servant s) {
        ServerLevel level = world(server, s);
        if (level != null) for (ServerPlayer p : level.players()) Arcana.sound(level, p.position(), SoundEvents.WARDEN_SONIC_BOOM, 1, 0.5F);
    }

    /** Miesto človeka na mesiaci alebo na plti; vždy to isté, kým tam je. */
    private static Vec3 spot(Servant s, String id) {
        java.util.Random r = new java.util.Random(id.hashCode() * 31L + s.id);
        if (!s.is(Senti.RED_MOON)) return new Vec3(r.nextInt(8) - 3 + 0.5, AbyssGenerator.ACID + 2, r.nextInt(7) - 3 + 0.5);
        double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 22;
        int x = (int) Math.floor(Math.cos(a) * d), z = (int) Math.floor(Math.sin(a) * d);
        return new Vec3(x + 0.5, AbyssGenerator.ground(x, z) + 1, z + 0.5);
    }

    // ------------------------------------------------------------------ mesto nad hlavou

    /** Zapamätá si domy pod Red Moonom prevrátené hore nohami; na mesiac sa zložia, keď je tam niekto. */
    private static void copy(Amok.Here c) {
        if (!TOWN.isEmpty() || inside(c.level)) return;
        BlockPos mid = c.s.spot != null ? new BlockPos(c.s.spot[0], c.s.spot[1], c.s.spot[2]) : c.ground(c.at.x, c.at.z);
        for (int y = -4; y < TALL; y++) for (int x = -HALF; x < HALF; x++) for (int z = -HALF; z < HALF; z++) {
            BlockPos p = mid.offset(x, y, z);
            BlockState st = c.level.isLoaded(p) ? c.level.getBlockState(p) : Blocks.AIR.defaultBlockState();
            // Bez obsahu truhlíc a bez tekutín: je to len odraz.
            if (st.hasBlockEntity() || !st.getFluidState().isEmpty()) st = Blocks.AIR.defaultBlockState();
            TOWN.add(new Piece(new BlockPos(x, SKY - y, -z), over(st)));
        }
    }

    private static BlockState over(BlockState s) {
        if (s.hasProperty(BlockStateProperties.HALF)) s = s.setValue(BlockStateProperties.HALF, s.getValue(BlockStateProperties.HALF) == Half.TOP ? Half.BOTTOM : Half.TOP);
        if (s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) != SlabType.DOUBLE) s = s.setValue(BlockStateProperties.SLAB_TYPE, s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.TOP ? SlabType.BOTTOM : SlabType.TOP);
        return s.mirror(net.minecraft.world.level.block.Mirror.LEFT_RIGHT).rotate(Rotation.NONE);
    }

    private static void build(ServerLevel moon) {
        for (int i = 0; i < BATCH && !TOWN.isEmpty(); i++) {
            Piece p = TOWN.peek();
            if (!moon.isLoaded(p.at)) return;
            TOWN.poll();
            if (moon.getBlockState(p.at) != p.state) moon.setBlock(p.at, p.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE);
        }
    }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        Reign r = ReignService.reign(server);
        if (r.captives.isEmpty()) return;
        ServerLevel moon = server.getLevel(MOON);
        if (moon != null && !moon.players().isEmpty()) {
            build(moon);
            // Kto ide stále rovno, príde tam, odkiaľ vyšiel.
            for (ServerPlayer p : moon.players()) {
                double x = wrap(p.getX()), z = wrap(p.getZ());
                if (x != p.getX() || z != p.getZ()) p.teleportTo(moon, x, Math.max(p.getY(), AbyssGenerator.ground((int) Math.floor(x), (int) Math.floor(z)) + 1), z, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
            }
        }
        if (server.getTickCount() % 20 != 0) return;
        long now = server.overworld().getGameTime();
        for (Reign.Captive x : List.copyOf(r.captives)) {
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(x.player));
            if (p == null) continue;
            Servant s = r.servant(x.servant);
            if (!inside(p.level())) {
                // Zomrel alebo ho odtiaľ dostal niekto iný.
                r.captives.remove(x);
                if (s != null) s.notes.removeIf(n -> n.id.equals(x.player));
                ReignService.dirty(server);
            } else if (s == null || s.halted || !x.guest && now - x.since > LIMIT) free(server, p.getUUID());
            else people(p.level(), s);
        }
    }

    private static double wrap(double v) { return v > AbyssGenerator.TILE / 2.0 ? v - AbyssGenerator.TILE : v < -AbyssGenerator.TILE / 2.0 ? v + AbyssGenerator.TILE : v; }

    private static void people(ServerLevel level, Servant s) {
        List<Note> all = new ArrayList<>(s.notes);
        for (Note n : all) if (n.wild()) Props.beast(level, s, n, spot(s, n.id));
        else if (n.held && !n.player) {
            Vec3 at = spot(s, n.id);
            Echo e = Props.echo(level, s, n, at, n.n >= 50 && s.is(Senti.RED_MOON) ? Echo.MAD : Echo.PLAIN);
            if (e != null) e.setCustomName(sk.realms.economy.mind.Folk.name(n.name));
        }
        if (s.is(Senti.DEVOURER)) {
            int[] h = AbyssGenerator.HOUSES[Math.floorMod(s.id * 7 + s.serial, AbyssGenerator.HOUSES.length)];
            Props.thing(level, s, Prop.FEATHER, new Vec3(h[0] + 0.5, h[2] + 1, h[1] + 0.5));
        }
    }

    /** Argos odchádza. */
    static boolean leave(ServerPlayer sp) { return EliteService.founder(sp) && free(sp.level().getServer(), sp.getUUID()); }
}

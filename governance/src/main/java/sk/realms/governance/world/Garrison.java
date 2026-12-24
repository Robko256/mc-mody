package sk.realms.governance.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.config.GovernanceConfig;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Relation;
import sk.realms.governance.core.Sector;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Warfare;

/**
 * Vojaci vo svete. Vojsko žije v dátach {@link Corps}; tu sa z neho pri hráčovi ukáže najviac niekoľko postáv, ďalej od hráčov nestojí nikto.
 * Postavy sa neukladajú a kvôli nim sa nenačíta žiadny chunk.
 */
public final class Garrison {
    /** Z akej diaľky sa oddiel ukáže, kedy zmizne, koľko mužov zastúpi jedna postava a koľko postáv má najviac jeden oddiel. */
    private static final int NEAR = 72, GONE = 96, MEN = 3, FIGURES = 12, FRONT = 25;
    private static final Map<Integer, Integer> FALLEN = new HashMap<>();
    private static final List<SoldierEntity> BODIES = new ArrayList<>();
    private static long day = -1;

    private record Unit(String owner, Corps corps, BlockPos post, float facing, double distance) {
    }

    private Garrison() {
    }

    static void reset() {
        BODIES.clear();
        FALLEN.clear();
        day = -1;
    }

    /** Koľko postáv ukáže oddiel; padlí sa v ten istý deň nenahradia. */
    public static int figures(Corps c, int fallen) { return Math.max(0, Math.min(FIGURES, (c.men + MEN - 1) / MEN) - fallen); }

    /** Raz za sekundu: priraď postavy k oddielom pri hráčoch a ostatné odstráň. */
    static void tick(MinecraftServer server, Realm r) {
        ServerLevel level = server.overworld();
        if (day != r.lastDay) {
            day = r.lastDay;
            FALLEN.clear();
        }
        BODIES.removeIf(Entity::isRemoved);
        List<ServerPlayer> players = level.players();
        if (players.isEmpty() || r.armies.isEmpty() && BODIES.isEmpty()) {
            clear();
            return;
        }
        Map<Integer, Integer> want = new HashMap<>();
        Map<Integer, Unit> units = new HashMap<>();
        int left = GovernanceConfig.soldiers();
        for (Unit u : units(r, players)) {
            int n = Math.min(left, figures(u.corps, FALLEN.getOrDefault(u.corps.id, 0)));
            left -= n;
            want.put(u.corps.id, n);
            units.put(u.corps.id, u);
        }
        Map<Integer, boolean[]> taken = new HashMap<>();
        for (SoldierEntity s : List.copyOf(BODIES)) {
            Unit u = units.get(s.corps());
            int n = want.getOrDefault(s.corps(), 0);
            boolean[] slots = taken.computeIfAbsent(s.corps(), k -> new boolean[FIGURES]);
            if (u == null || s.slot() >= n && s.getTarget() == null || s.blockPosition().distManhattan(u.post) > GONE || slots[s.slot()]) {
                s.discard();
                BODIES.remove(s);
                continue;
            }
            slots[s.slot()] = true;
            BlockPos at = place(level, u, s.slot());
            if (at != null) s.station(at, u.facing);
        }
        for (Unit u : units.values()) {
            boolean[] slots = taken.getOrDefault(u.corps.id, new boolean[FIGURES]);
            int now = 0;
            for (int i = 0; i < want.get(u.corps.id) && now < 4; i++) {
                if (slots[i]) continue;
                BlockPos at = place(level, u, i);
                if (at == null) continue;
                now++;
                SoldierEntity s = spawn(level, r, u.owner, u.corps, i, at, u.facing);
                if (s != null) BODIES.add(s);
            }
        }
    }

    private static void clear() {
        BODIES.forEach(Entity::discard);
        BODIES.clear();
    }

    /** Oddiely blízko hráčov, najbližšie prvé. */
    private static List<Unit> units(Realm r, List<ServerPlayer> players) {
        List<Unit> out = new ArrayList<>();
        for (var army : r.armies.entrySet()) {
            Map<Long, Integer> order = new HashMap<>();
            for (Corps c : army.getValue()) {
                int n = order.merge(Sector.key(c.x, c.z), 1, Integer::sum) - 1;
                BlockPos centre = new BlockPos((c.x << Sector.SHIFT) + Sector.SIZE / 2, 0, (c.z << Sector.SHIFT) + Sector.SIZE / 2);
                double far = players.stream().filter(p -> !p.isSpectator()).mapToDouble(p -> Math.hypot(p.getX() - centre.getX(), p.getZ() - centre.getZ())).min().orElse(1e9);
                if (far > NEAR || c.men <= 0) continue;
                // Proti nepriateľovi v susednom sektore sa vojsko postaví na hranicu, inak stojí v strede sektora.
                int[] foe = foe(r, army.getKey(), c);
                int side = (n + 1) / 2 * (n % 2 == 0 ? 14 : -14);
                BlockPos post = foe == null ? centre.offset(side, 0, 0) : centre.offset(foe[0] * FRONT + foe[1] * side, 0, foe[1] * FRONT + foe[0] * side);
                float facing = foe == null ? 0 : (float) Math.toDegrees(Math.atan2(-foe[0], foe[1]));
                out.add(new Unit(army.getKey(), c, post, facing, far));
            }
        }
        out.sort(Comparator.comparingDouble(Unit::distance));
        return out;
    }

    private static int @Nullable [] foe(Realm r, String who, Corps c) {
        for (var other : r.armies.entrySet()) if (Warfare.enemies(r, who, other.getKey())) for (Corps o : other.getValue())
            if (o.men > 0 && Math.abs(o.x - c.x) + Math.abs(o.z - c.z) == 1) return new int[]{o.x - c.x, o.z - c.z};
        return null;
    }

    /** Miesto v rade: štyria vedľa seba, jazda a stroje majú viac priestoru. Null = tam sa postaviť nedá. */
    private static @Nullable BlockPos place(ServerLevel level, Unit u, int slot) {
        int gap = u.corps.kind == Corps.Kind.CAVALRY || u.corps.kind == Corps.Kind.SIEGE ? 3 : 2, col = slot % 4, row = slot / 4;
        double a = Math.toRadians(u.facing), side = (col - 1.5) * gap, back = -row * gap;
        int x = u.post.getX() + (int) Math.round(Math.cos(a) * side - Math.sin(a) * back), z = u.post.getZ() + (int) Math.round(Math.sin(a) * side + Math.cos(a) * back);
        BlockPos at = new BlockPos(x, 0, z);
        if (!level.isLoaded(at)) return null;
        at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        return level.getFluidState(at.below()).isEmpty() && level.getFluidState(at).isEmpty() ? at : null;
    }

    /** Postaví jednu postavu oddielu; o jej odchod sa stará volajúci. */
    public static @Nullable SoldierEntity spawn(ServerLevel level, Realm r, String owner, Corps c, int slot, BlockPos at, float facing) {
        SoldierEntity s = new SoldierEntity(GovContent.SOLDIER.get(), level);
        s.enlist(owner, c, slot, color(r, owner), at, facing);
        s.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, facing, 0);
        s.setYBodyRot(facing);
        s.setYHeadRot(facing);
        State state = Diplomacy.state(r, owner);
        Component land = state != null ? Component.literal(state.name) : Component.translatable("realms_economy.trade.city." + owner);
        s.setCustomName(Component.translatable("realms_governance.soldier", Component.translatable(s.engine() ? "realms_governance.soldier.engine" : "realms_governance.corps." + c.kind.name().toLowerCase(java.util.Locale.ROOT)), land));
        return level.addFreshEntity(s) ? s : null;
    }

    /** Farba krajiny: štát má prvú farbu svojej vlajky, cudzie krajiny farbu z mapy. */
    static int color(Realm r, String owner) {
        State s = Diplomacy.state(r, owner);
        return s != null ? Flag.COLORS[s.flag.a] : owner.equals("port") ? 0x1F7A8C : 0x6B3FA0;
    }

    /** Nepriateľ vo vojne: vojak druhej strany alebo občan nepriateľského štátu. */
    static boolean hostile(SoldierEntity s, LivingEntity target) {
        if (!(s.level() instanceof ServerLevel sl)) return false;
        Realm r = GovService.realm(sl.getServer());
        if (target instanceof SoldierEntity o) return Warfare.enemies(r, s.owner(), o.owner());
        if (!(target instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return false;
        return r.states.stream().anyMatch(x -> (x.isHead(p.getUUID()) || x.isCitizen(p.getUUID())) && Warfare.enemies(r, s.owner(), Diplomacy.key(x)));
    }

    static boolean commander(SoldierEntity s, LivingEntity target) {
        if (!(s.level() instanceof ServerLevel sl) || !(target instanceof ServerPlayer p)) return false;
        State own = Diplomacy.state(GovService.realm(sl.getServer()), s.owner());
        return own != null && own.isHead(p.getUUID());
    }

    /** Padlý vojak chýba oddielu. Útok na cudzie vojsko bez vojny krajina vyčíta štátu útočníka. */
    static void fallen(MinecraftServer server, SoldierEntity s, @Nullable Entity by) {
        Realm r = GovService.realm(server);
        for (Corps c : r.armies.getOrDefault(s.owner(), List.of())) if (c.id == s.corps()) {
            c.men = Math.max(0, c.men - 1);
            FALLEN.merge(c.id, 1, Integer::sum);
        }
        if (by instanceof ServerPlayer p) for (State x : r.states) {
            String who = Diplomacy.key(x);
            if (who.equals(s.owner()) || !x.isHead(p.getUUID()) && !x.isCitizen(p.getUUID()) || Warfare.enemies(r, who, s.owner())) continue;
            Relation rel = Diplomacy.relation(r, who, s.owner());
            rel.value = Math.max(0, rel.value - 5);
            rel.grudge = Math.min(60, rel.grudge + 5);
        }
        GovSavedData.get(server).setDirty();
    }
}

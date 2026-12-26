package sk.realms.elite.reign;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;

/**
 * Čo akumovia robia hráčom na chvíľu: zmenšia ich, otočia im tiaž, zviažu ich, umlčia, vrátia o pár sekúnd. Do sveta sa neukladá a
 * po odpojení, smrti alebo konci akumu nič neostane.
 */
final class Curses {
    enum Kind { SMALL, FALL, HANG, DROWN }

    private static final class Curse {
        int until, data;
    }

    private record Tie(LivingEntity a, LivingEntity b, int until) {
    }

    private record Later(int at, Runnable what) {
    }

    /** Otázka od Governess: správna odpoveď a dokedy platí. */
    record Question(int answer, int until) {
    }

    private static final Map<Kind, Map<UUID, Curse>> ALL = new HashMap<>();
    private static final List<Tie> TIES = new ArrayList<>();
    private static final List<Later> LATER = new ArrayList<>();
    /** Kto do rána nesmie hovoriť: deň, v ktorý mu hlas vzali. */
    private static final Map<UUID, Long> GAGGED = new HashMap<>();
    static final Map<UUID, Question> ASKED = new HashMap<>();
    /** Kde kto stál posledných dvanásť sekúnd, najnovšie prvé. */
    private static final Map<UUID, Deque<Vec3>> PAST = new HashMap<>();

    private Curses() {
    }

    static void reset() {
        ALL.clear();
        TIES.clear();
        LATER.clear();
        GAGGED.clear();
        ASKED.clear();
        PAST.clear();
    }

    // ------------------------------------------------------------------ uvalenie

    static void later(MinecraftServer server, int ticks, Runnable what) { LATER.add(new Later(server.getTickCount() + ticks, what)); }

    static void small(ServerPlayer p, int seconds) { lay(p, Kind.SMALL, seconds, 0); }

    /** Tiaž sa mu otočí a padá hore. */
    static void fall(ServerPlayer p, int seconds) {
        lay(p, Kind.FALL, seconds, 0);
        push(p, 0.42);
    }

    /** Visí na nitkách kúsok nad zemou. */
    static void hang(ServerPlayer p, int seconds) {
        lay(p, Kind.HANG, seconds, 0);
        push(p, 0.3);
        later(p.level().getServer(), 8, () -> {
            if (on(p, Kind.HANG)) push(p, 0);
        });
        Arcana.still(p, seconds);
    }

    /** Je pod hladinou; {@code data} je dych v tikoch. */
    static void drown(ServerPlayer p) {
        Curse c = ALL.computeIfAbsent(Kind.DROWN, k -> new HashMap<>()).get(p.getUUID());
        lay(p, Kind.DROWN, 3, c == null ? p.getMaxAirSupply() : c.data);
    }

    static void tie(LivingEntity a, LivingEntity b, int seconds) {
        TIES.removeIf(t -> t.a == a || t.b == a);
        TIES.add(new Tie(a, b, a.level().getServer().getTickCount() + seconds * 20));
    }

    static void gag(ServerPlayer p) { GAGGED.put(p.getUUID(), Minds.day(p.level().getServer())); }

    private static void push(ServerPlayer p, double up) {
        p.setDeltaMovement(p.getDeltaMovement().x * 0.3, up, p.getDeltaMovement().z * 0.3);
        p.hurtMarked = true;
    }

    private static void lay(ServerPlayer p, Kind k, int seconds, int data) {
        Curse c = ALL.computeIfAbsent(k, x -> new HashMap<>()).computeIfAbsent(p.getUUID(), x -> new Curse());
        c.until = p.level().getServer().getTickCount() + seconds * 20;
        c.data = data;
        body(p, k, true);
    }

    private static void body(ServerPlayer p, Kind k, boolean on) {
        Holder<Attribute> what = switch (k) {
            case SMALL -> Attributes.SCALE;
            case FALL, HANG -> Attributes.GRAVITY;
            case DROWN -> null;
        };
        var i = what == null ? null : p.getAttribute(what);
        if (i == null) return;
        Identifier id = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "curse_" + k.name().toLowerCase(java.util.Locale.ROOT));
        i.removeModifier(id);
        if (on) i.addTransientModifier(k == Kind.FALL ? new AttributeModifier(id, -0.1, AttributeModifier.Operation.ADD_VALUE) : new AttributeModifier(id, k == Kind.HANG ? -1 : -0.55, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static boolean on(ServerPlayer p, Kind k) { return ALL.getOrDefault(k, Map.of()).containsKey(p.getUUID()); }

    /** Všetko z hráča spadne. */
    static void lift(ServerPlayer p) {
        for (Kind k : Kind.values()) if (ALL.getOrDefault(k, Map.of()).containsKey(p.getUUID())) {
            ALL.get(k).remove(p.getUUID());
            body(p, k, false);
        }
        TIES.removeIf(t -> t.a == p || t.b == p);
        GAGGED.remove(p.getUUID());
        ASKED.remove(p.getUUID());
        PAST.remove(p.getUUID());
    }

    static void lift(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) lift(p); }

    /** Umlčaný hráč: jeho slová nepočuje nikto. */
    static boolean gagged(ServerPlayer p) {
        Long day = GAGGED.get(p.getUUID());
        if (day == null) return false;
        if (day == Minds.day(p.level().getServer())) return true;
        GAGGED.remove(p.getUUID());
        return false;
    }

    /** Kde stál pred toľkými sekundami; {@code null} = nevie sa. */
    static @Nullable Vec3 past(ServerPlayer p, int seconds) {
        Deque<Vec3> all = PAST.get(p.getUUID());
        if (all == null || all.isEmpty()) return null;
        int i = 0;
        Vec3 last = null;
        for (Vec3 v : all) {
            last = v;
            if (i++ >= seconds) break;
        }
        return last;
    }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (!LATER.isEmpty()) {
            List<Later> due = LATER.stream().filter(l -> l.at <= now).toList();
            LATER.removeAll(due);
            for (Later l : due) l.what.run();
        }
        if (now % 20 == 0 && !ReignService.reign(server).servants.isEmpty()) for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Deque<Vec3> all = PAST.computeIfAbsent(p.getUUID(), x -> new ArrayDeque<>());
            all.addFirst(p.position());
            while (all.size() > 12) all.removeLast();
        }
        for (Kind k : Kind.values()) {
            Map<UUID, Curse> all = ALL.get(k);
            if (all == null || all.isEmpty()) continue;
            for (UUID id : List.copyOf(all.keySet())) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                Curse c = all.get(id);
                if (p == null || !p.isAlive() || c.until <= now) {
                    all.remove(id);
                    if (p != null) body(p, k, false);
                } else if (k == Kind.DROWN) drowning(p, c, now);
            }
        }
        TIES.removeIf(t -> t.until <= now || !t.a.isAlive() || !t.b.isAlive() || t.a.level() != t.b.level());
        if (now % 4 == 0) for (Tie t : TIES) {
            Vec3 way = t.b.position().subtract(t.a.position());
            Arcana.line((net.minecraft.server.level.ServerLevel) t.a.level(), t.a.position().add(0, 0.9, 0), t.b.position().add(0, 0.9, 0), new net.minecraft.core.particles.DustParticleOptions(0xF2D6E0, 0.6F));
            if (way.length() < 4) continue;
            Vec3 pull = way.normalize().scale(0.35);
            for (Entity e : List.of(t.a, t.b)) {
                Vec3 v = e == t.a ? pull : pull.scale(-1);
                e.push(v.x, 0.05, v.z);
                e.hurtMarked = true;
            }
        }
    }

    /** V svetle lampy sa dá nadýchnuť, inde dych ubúda. */
    private static void drowning(ServerPlayer p, Curse c, int now) {
        boolean lamp = p.level().getBrightness(LightLayer.BLOCK, p.blockPosition()) >= 9;
        c.data = Math.clamp(c.data + (lamp ? 8 : -1), 0, p.getMaxAirSupply());
        p.setAirSupply(c.data);
        if (c.data > 0 || now % 20 != 0) return;
        p.hurtServer(p.level(), p.level().damageSources().drown(), 2);
        p.sendOverlayMessage(Component.translatable("realms_elite.akuma.undertow.air"));
    }
}

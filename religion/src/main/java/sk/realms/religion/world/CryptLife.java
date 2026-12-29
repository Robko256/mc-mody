package sk.realms.religion.world;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.Arcana;
import sk.realms.religion.content.CocoonEntity;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Inner;
import sk.realms.religion.core.Words;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;

/**
 * Život v krypte: telá stoja len vtedy, keď je nablízku hráč, a neukladajú sa. Keď vojde boh, kŕdeľ sa zdvihne, všetci na chvíľu
 * pokľaknú a pápež ho osloví; kým boh sedí na tróne, kľačia stále. Raz za týždeň príde v noci sprievod so sviečkami.
 */
public final class CryptLife {
    private static final int SEEN = 48;
    /** Ako dlho sa kľačí po príchode a po obrade (sekundy) a každých koľko sekúnd povie pápež ďalšiu vetu. */
    private static final int BOW = 7, RITE = 20, PAUSE = 4;
    /** Krok sprievodu za tik a odstup medzi ľuďmi. */
    private static final double PACE = .085, GAP = 1.8;
    /** Každý kult má v krypte vlastný život. */
    private static final Map<Integer, CryptLife> LIVES = new HashMap<>();
    private final Map<String, LivingEntity> bodies = new HashMap<>();
    private final Deque<Component> words = new ArrayDeque<>();
    /** Kto ide v sprievode, v poradí; {@code marched} = koľko blokov prešiel prvý. */
    private List<String> march = List.of();
    private double marched;
    private boolean inside;
    private int seconds, bow;
    /** Denný život: kam kto práve ide (svetové body) a kde v krypte skončí (miestne x, z). */
    private final Map<String, Deque<Vec3>> routes = new HashMap<>();
    private final Map<String, double[]> where = new HashMap<>();
    private Cult.@Nullable Site home;
    private long spoke = -1;
    /** Vysviacka: kto kľačí pred oltárom, ktorá kukla sa mu otvorila, na ktorom mieste visela a dokedy (sekundy). */
    private String kneeler = "", opened = "";
    private int hook, until;
    /** Miesto na reťazi každej kukly, aby sa po ohni ostatné neposunuli. */
    private final Map<String, Integer> hooks = new HashMap<>();

    private CryptLife() {
    }

    static void reset() { LIVES.clear(); }

    private static CryptLife of(Cult c) { return LIVES.computeIfAbsent(c.seat, x -> new CryptLife()); }

    private static Vec3 heart(Cult.Site s) { return Crypt.pos(s, .5, CryptPlan.FLOOR + 1, 24.5); }

    /** Svet krypty, ak je pri nej niekto, kto by ju videl. */
    private static @Nullable ServerLevel seen(MinecraftServer server, Cult.@Nullable Site s) {
        ServerLevel level = s == null || s.built < 1 ? null : Crypt.level(server, s);
        if (level == null) return null;
        Vec3 heart = heart(s);
        return level.players().stream().anyMatch(p -> p.distanceToSqr(heart) < SEEN * SEEN) && level.isLoaded(BlockPos.containing(heart)) ? level : null;
    }

    /** Raz za sekundu. */
    public static void tick(MinecraftServer server, Cult c) { of(c).second(server, c); }

    private void second(MinecraftServer server, Cult c) {
        Cult.Site s = c.site;
        ServerLevel level = seen(server, s);
        if (level == null) {
            stop(server, s);
            clear();
            inside = false;
            return;
        }
        // Iná krypta (nový svet, ďalší test) = telá aj chôdza od začiatku, inak by ostali stáť v starej.
        if (s != home) {
            clear();
            march = List.of();
            words.clear();
            seconds = until = 0;
            hooks.clear();
            spoke = -1;
            home = s;
        }
        seconds++;
        if (hidden(server, level, c, s)) return;
        ServerPlayer god = CultService.god(server, c);
        boolean here = god != null && god.level() == level && Crypt.inside(s, level, god.position()), throne = here && CultService.enthroned(god, s);
        if (here && !inside) enter(server, level, c, s, god);
        inside = here;
        if (bow > 0) bow--;
        boolean kneel = throne || here && bow > 0;
        Set<String> now = new HashSet<>();
        for (Cult.Member m : c.members) {
            CryptPlan.Stand at = Crypt.stand(c, m);
            if (at == null) continue;
            boolean pope = c.made(m);
            // Koho pápež poslal von, ten v krypte nie je; pápež má telo až od svojho zrodu.
            if (m.silent || c.busy(m.id) || pope && !c.born) continue;
            now.add("m" + m.id);
            if (march.contains(m.id)) {
                routes.remove(m.id);
                where.remove(m.id);
                continue;
            }
            Cultist b = cultist(level, c, m);
            if (b == null) continue;
            b.kneel(kneel);
            if (m.id.equals(kneeler) && seconds < until && here) {
                b.kneel(true);
                routes.remove(m.id);
                where.remove(m.id);
                stand(b, s, CryptPlan.kneeler(), god.position());
                continue;
            }
            Vec3 face = !here ? null : pope || throne ? god.position() : null;
            double[] home = {at.x(), at.z()};
            double[] to = kneel || pope || !b.isAddedToLevel() ? null : errand(s.built, m, c.members.indexOf(m), at);
            double[] from = where.getOrDefault(m.id, home);
            double[] goal = to == null ? home : to;
            if (kneel || pope || !b.isAddedToLevel()) {
                routes.remove(m.id);
                where.put(m.id, home);
                stand(b, s, m.rank == Cult.Rank.POPE && throne ? CryptPlan.aside() : at, face);
            } else if (from[0] != goal[0] || from[1] != goal[1]) {
                // Uličkou: nabok do stredu, po nej a až potom k cieľu, aby nešiel cez lavice a oltár.
                double lane = s.built < 2 ? -1.9 : .5;
                Deque<Vec3> route = new ArrayDeque<>();
                for (double[] p : new double[][]{{lane, from[1]}, {lane, goal[1]}, goal}) route.add(Crypt.pos(s, p[0], CryptPlan.step(p[1]), p[1]));
                routes.put(m.id, route);
                where.put(m.id, goal);
            } else if (!routes.containsKey(m.id) && to == null) stand(b, s, at, face);
        }
        for (int i = 0; i < c.subjects.size(); i++) {
            Cult.Subject x = c.subjects.get(i);
            VenueVisitor b = (VenueVisitor) body(bodies, level, "s" + x.id, () -> BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT));
            if (b == null) continue;
            b.person = x.uuid();
            stand(b, s, CryptPlan.subject(s.built, i), null);
            if (x.ripe()) level.sendParticles(ParticleTypes.WITCH, b.getX(), b.getY() + 1.6, b.getZ(), 2, .3, .3, .3, 0);
            now.add("s" + x.id);
        }
        cocoons(level, c, s, now);
        if (here) for (LivingEntity b : bodies.values()) if (b instanceof Cultist x) x.greet(Math.sqrt(x.distanceToSqr(god)));
        bodies.entrySet().removeIf(e -> {
            if (now.contains(e.getKey())) return false;
            e.getValue().discard();
            return true;
        });
        offering(level, c, s);
        voices(level, c, s);
        if (god != null && !words.isEmpty() && seconds % PAUSE == 0) god.sendOverlayMessage(words.poll());
        if (march.isEmpty() && level.isDarkOutside() && c.day - c.marched >= Cult.WEEK && c.day - c.rite >= Cult.WEEK) start(server, level, c, s);
    }

    /** Kukly na reťaziach a zradca, ktorý čaká na rozsudok. */
    private void cocoons(ServerLevel level, Cult c, Cult.Site s, Set<String> now) {
        Inner in = c.inner();
        if (in == null || s.built < 2) return;
        hooks.keySet().removeIf(id -> in.cocoon(id) == null);
        for (Inner.Cocoon x : in.cocoons) {
            if (!hooks.containsKey(x.id)) for (int i = 0; i < Inner.COCOONS; i++) if (!hooks.containsValue(i) && !(seconds < until && i == hook)) {
                hooks.put(x.id, i);
                break;
            }
            Integer at = hooks.get(x.id);
            if (at != null) cocoon(level, s, "k" + x.id, at, x.ripe(c.day) ? CocoonEntity.RIPE : CocoonEntity.SLEEPS, now);
        }
        if (!opened.isEmpty() && seconds < until) cocoon(level, s, "k" + opened, hook, CocoonEntity.OPEN, now);
        if (in.trial == null) return;
        VenueVisitor b = (VenueVisitor) body(bodies, level, "t" + in.trial.id, () -> BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT));
        if (b == null) return;
        b.person = in.trial.uuid();
        stand(b, s, CryptPlan.accused(), null);
        now.add("t" + in.trial.id);
        if (seconds % 2 == 0 || b.gesture() == null) sk.realms.economy.content.Gesture.BOUND.play(b);
        CocoonEntity rack = (CocoonEntity) body(bodies, level, "rack", () -> CultContent.COCOON.get().create(level, EntitySpawnReason.EVENT));
        if (rack == null) return;
        rack.state(CocoonEntity.RACK);
        stand(rack, s, CryptPlan.accused(), null);
        now.add("rack");
    }

    private void cocoon(ServerLevel level, Cult.Site s, String key, int at, int state, Set<String> now) {
        CocoonEntity b = (CocoonEntity) body(bodies, level, key, () -> CultContent.COCOON.get().create(level, EntitySpawnReason.EVENT));
        if (b == null) return;
        b.state(state);
        stand(b, s, CryptPlan.cocoon(at), null);
        now.add(key);
    }

    /** Vysviacka: zvon, všetci kľačia, kukla sa otvorí a symbiont prejde do kľačiaceho pred oltárom. */
    static void ordain(MinecraftServer server, Cult c, String person, String cocoon) {
        Cult.Site s = c.site;
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level == null) return;
        CryptLife l = of(c);
        l.bow = RITE;
        l.kneeler = person;
        l.opened = cocoon;
        l.hook = l.hooks.getOrDefault(cocoon, 0);
        l.until = l.seconds + RITE;
        sound(level, s, .5, 24, CultContent.BELL.get(), 1.4F, .7F);
        sound(level, s, .5, 27, CultContent.CHANT.get(), 1, .8F);
        CryptPlan.Stand from = CryptPlan.cocoon(l.hook), to = CryptPlan.kneeler();
        // Symbiont sa z kukly natiahne do hlavy, hrude a pliec; hmota je model, nie častice.
        Vec3 a = Crypt.pos(s, from.x(), from.y() + 1, from.z());
        for (double[] end : new double[][]{{0, 1.35, 0}, {.3, .95, .1}, {-.3, .9, -.1}, {.05, .6, .15}})
            Arcana.chain(level, a.add(end[0] * .5, end[1] * .8 - .9, end[2]), Crypt.pos(s, to.x() + end[0], to.y() + end[1], to.z() + end[2]), Act.SLUZ);
    }

    /** Oheň: kukla zhorí na reťazi. */
    static void burn(MinecraftServer server, Cult c, String cocoon) {
        Cult.Site s = c.site;
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level == null) return;
        CryptPlan.Stand at = CryptPlan.cocoon(of(c).hooks.getOrDefault(cocoon, 0));
        Vec3 p = Crypt.pos(s, at.x(), at.y() + 1.3, at.z());
        level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 90, .25, .8, .25, .03);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + .6, p.z, 30, .3, .8, .3, .02);
        level.playSound(null, BlockPos.containing(p), SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 1, .7F);
        sound(level, s, .5, 27, CultContent.CHANT.get(), .8F, .9F);
    }

    /** Kým je v krypte cudzí bez boha, je tma a nikto v nej nie je. Boh sa dozvie, kto to bol. */
    private boolean hidden(MinecraftServer server, ServerLevel level, Cult c, Cult.Site s) {
        ServerPlayer god = CultService.god(server, c), stranger = null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !Crypt.inside(s, level, p.position())) continue;
            // Bohovia sú si navzájom hosťami: pred iným členom Elity sa nikto neskrýva.
            if (p == god || CultService.god(p)) {
                stranger = null;
                break;
            }
            stranger = p;
        }
        if (stranger == null) {
            Crypt.hide(server, c, false);
            return false;
        }
        if (!c.dark) {
            gone(server, level, c, s);
            String who = stranger.getGameProfile().name();
            c.report(c.day, "stranger", who);
            if (god != null) CultService.say(god, "report.stranger", who);
        }
        clear();
        inside = false;
        return true;
    }

    /** Sviečky zhasnú a ľudia sa rozplynú v dyme. */
    public static void vanish(MinecraftServer server, ServerLevel level, Cult c) { of(c).gone(server, level, c, java.util.Objects.requireNonNull(c.site)); }

    private void gone(MinecraftServer server, ServerLevel level, Cult c, Cult.Site s) {
        Crypt.hide(server, c, true);
        stop(server, s);
        for (LivingEntity b : bodies.values()) level.sendParticles(ParticleTypes.SMOKE, b.getX(), b.getY() + 1, b.getZ(), 25, .3, .6, .3, .01);
        sound(level, s, .5, 24, CultContent.WINGS.get(), 1, .8F);
        clear();
    }

    /** Boh vošiel: pri prvom raze sa zrodí pápež, potom ho vždy osloví. */
    private void enter(MinecraftServer server, ServerLevel level, Cult c, Cult.Site s, ServerPlayer god) {
        bow = BOW;
        sound(level, s, .5, s.built > 1 ? 30 : 19, CultContent.WINGS.get(), 1, 1);
        Cult.Member p = c.pope();
        if (p == null) return;
        if (!c.born) {
            c.born = true;
            CultService.dirty(server);
            Cultist b = cultist(level, c, p);
            if (b != null) b.birth(true);
            sound(level, s, .5, 20, CultContent.CHANT.get(), 1, 1);
            words.clear();
            words.add(Words.tr(c, "voice.born.0"));
            words.add(Words.tr(c, "voice.born.1"));
            return;
        }
        // To isté nehovorí dookola, keď boh len prejde cez dvere.
        if (spoke >= 0 && seconds - spoke < 60) return;
        spoke = seconds;
        words.clear();
        words.addAll(CultVoice.lines(c));
        c.heard = c.done;
    }

    /** Truhlička s darom stojí v krypte, kým si ju boh nevyzdvihne. */
    static void offering(ServerLevel level, Cult c, Cult.Site s) {
        BlockPos at = Crypt.pos(s, CryptPlan.gift(s.built));
        BlockState b = level.getBlockState(at);
        if (c.gift(c.day) && s.built >= c.level && b.isAir()) {
            level.setBlock(at, CultContent.GIFT.get().defaultBlockState().setValue(CryptFurniture.GOD, c.kind().ordinal()).setValue(CryptFurniture.FACING, Crypt.rotation(s.turn).rotate(Direction.NORTH)), Block.UPDATE_ALL);
            level.playSound(null, at, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, .7F, .8F);
        } else if (!c.gift(c.day) && b.is(CultContent.GIFT)) level.removeBlock(at, false);
    }

    /** Šepot v pivnici, na 2. úrovni zbor, ak má kto spievať. */
    private void voices(ServerLevel level, Cult c, Cult.Site s) {
        if (level.players().stream().noneMatch(p -> Crypt.inside(s, level, p.position()))) return;
        boolean choir = s.built > 1 && c.members.stream().filter(m -> !m.silent).count() > 3;
        if (choir && seconds % 17 == 0) sound(level, s, .5, 27, CultContent.CHANT.get(), .55F, 1);
        if (seconds % 13 == 5) sound(level, s, seconds % 2 == 0 ? -3 : 4, s.built > 1 ? 17 + seconds % 14 : 17, CultContent.WHISPER.get(), .5F, 1);
    }

    private static void sound(ServerLevel level, Cult.Site s, double x, double z, SoundEvent e, float volume, float pitch) {
        level.playSound(null, BlockPos.containing(Crypt.pos(s, x, CryptPlan.FLOOR + 2, z)), e, SoundSource.AMBIENT, volume, pitch);
    }

    private void clear() {
        if (bodies.isEmpty()) return;
        bodies.values().forEach(LivingEntity::discard);
        bodies.clear();
        routes.clear();
        where.clear();
    }

    private @Nullable Cultist cultist(ServerLevel level, Cult c, Cult.Member m) { return cultist(bodies, level, c, "m", m); }

    static @Nullable Cultist cultist(Map<String, LivingEntity> bodies, ServerLevel level, Cult c, String key, Cult.Member m) {
        Cultist b = (Cultist) body(bodies, level, key + m.id, () -> CultContent.CULTIST.get().create(level, EntitySpawnReason.EVENT));
        if (b == null) return null;
        b.person = m.uuid();
        b.role(m.rank.ordinal());
        b.kind(c.kind());
        return b;
    }

    static @Nullable LivingEntity body(Map<String, LivingEntity> bodies, ServerLevel level, String key, Supplier<? extends @Nullable Mob> make) {
        LivingEntity old = bodies.get(key);
        if (old != null && !old.isRemoved() && old.level() == level) return old;
        Mob b = make.get();
        if (b == null) return null;
        // Tvár človeka je vždy tá istá, lebo ju určuje jeho ID.
        b.setUUID(UUID.nameUUIDFromBytes(("realms_religion:" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        b.setNoAi(true);
        b.setNoGravity(true);
        b.setSilent(true);
        b.setInvulnerable(true);
        b.snapTo(0, 0, 0);
        bodies.put(key, b);
        return b;
    }

    private static float toward(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)); }

    static void stand(LivingEntity b, Cult.Site s, CryptPlan.Stand at, @Nullable Vec3 look) {
        Vec3 p = Crypt.pos(s, at.x(), at.y(), at.z());
        float yaw = Crypt.yaw(s) + (at.look() > 0 ? 0 : at.look() < 0 ? 180 : at.x() < 0 ? -90 : 90);
        if (look != null && look.distanceToSqr(p) > 1) yaw = toward(p, look);
        place(b, p, yaw);
    }

    private static void place(LivingEntity b, Vec3 p, float yaw) {
        if (b.isAddedToLevel()) b.setPos(p);
        else b.snapTo(p.x, p.y, p.z, yaw, 0);
        b.setYRot(yaw);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
        if (!b.isAddedToLevel()) ((ServerLevel) b.level()).addFreshEntity(b);
    }

    // ------------------------------------------------------------------ sprievod

    /** Zvoláva sa zvonom pred chatrčou; ide každý, kto nemlčí a nie je na príkaze. */
    public static void start(MinecraftServer server, ServerLevel level, Cult c) { of(c).start(server, level, c, java.util.Objects.requireNonNull(c.site)); }

    private void start(MinecraftServer server, ServerLevel level, Cult c, Cult.Site s) {
        march = c.members.stream().filter(m -> !c.made(m) && !m.silent && !c.busy(m.id) && Crypt.stand(c, m) != null).map(m -> m.id).toList();
        if (march.isEmpty()) return;
        marched = 0;
        c.marched = c.day;
        CultService.dirty(server);
        for (String id : march) {
            LivingEntity b = bodies.remove("m" + id);
            if (b != null) b.discard();
        }
        door(level, s, true);
        level.playSound(null, BlockPos.containing(Crypt.pos(s, .5, 4, 2)), CultContent.BELL.get(), SoundSource.BLOCKS, 2, 1);
        ServerPlayer god = CultService.god(server, c);
        if (god != null) CultService.say(god, "march");
    }

    /** Každý tik posunie sprievod o krok. */
    public static void walk(MinecraftServer server, Cult c) { of(c).step(server, c); }

    /**
     * Kam má člen práve ísť namiesto svojho miesta: kňaz k pápežovmu úradu, fanatik na obchôdzku, veriaci k oltáru alebo daru.
     * Po 30 sekundách sa striedajú, takže sa vždy niekto hýbe; {@code null} = je na svojom mieste.
     */
    private double @Nullable [] errand(int built, Cult.Member m, int index, CryptPlan.Stand at) {
        if (seconds < 45 || Math.abs(at.x()) > CryptPlan.HALL || (seconds / 30 + index) % 3 != 1) return null;
        double side = at.x() < 0 ? -1 : 1;
        return switch (m.rank) {
            case PRIEST, BISHOP -> built < 2 ? new double[]{-2.6, 22} : new double[]{-3.6, 16.8};
            case FANATIC -> built < 2 ? new double[]{-1.9, 16} : new double[]{side * 1.2 + .5, 27};
            case BELIEVER -> built < 2 ? new double[]{-1.9, 19} : new double[]{side * 1.4 + .5, 27.5};
            default -> null;
        };
    }

    private void stroll(MinecraftServer server, Cult c) {
        if (routes.isEmpty() || c.site == null) return;
        routes.entrySet().removeIf(e -> {
            LivingEntity b = bodies.get("m" + e.getKey());
            Vec3 next = e.getValue().peek();
            if (b == null || b.isRemoved() || next == null) return true;
            Vec3 old = b.position(), d = next.subtract(old);
            double far = d.length();
            if (far <= PACE) e.getValue().poll();
            Vec3 p = far <= PACE ? next : old.add(d.scale(PACE / far));
            place(b, p, d.horizontalDistanceSqr() > 1e-6 ? toward(old, p) : b.getYRot());
            return e.getValue().isEmpty();
        });
    }

    private void step(MinecraftServer server, Cult c) {
        stroll(server, c);
        if (march.isEmpty()) return;
        Cult.Site s = c.site;
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level == null) {
            march = List.of();
            return;
        }
        marched += PACE;
        boolean going = false;
        for (int i = 0; i < march.size(); i++) {
            Cult.Member m = c.member(march.get(i));
            CryptPlan.Stand at = m == null ? null : Crypt.stand(c, m);
            double d = marched - i * GAP;
            if (at == null) continue;
            if (d < 0) {
                going = true;
                continue;
            }
            Cultist b = cultist(level, c, m);
            if (b == null) continue;
            List<double[]> path = CryptPlan.path(at);
            double[] from = path.getFirst(), to = path.getLast();
            for (int k = 1; k < path.size(); k++) {
                double[] next = path.get(k);
                double long_ = Math.hypot(next[0] - from[0], next[1] - from[1]);
                if (d <= long_) {
                    to = new double[]{from[0] + (next[0] - from[0]) * d / long_, from[1] + (next[1] - from[1]) * d / long_};
                    going = true;
                    break;
                }
                d -= long_;
                from = next;
            }
            Vec3 p = Crypt.pos(s, to[0], CryptPlan.step(to[1]), to[1]);
            if (to[1] < 0) p = new Vec3(p.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.x), (int) Math.floor(p.z)), p.z);
            Vec3 old = b.position();
            place(b, p, b.isAddedToLevel() && old.distanceToSqr(p) > 1e-5 && old.subtract(p).horizontalDistanceSqr() > 1e-6 ? toward(old, p) : b.isAddedToLevel() ? b.getYRot() : Crypt.yaw(s));
        }
        if (!going) stop(server, s);
    }

    private void stop(MinecraftServer server, Cult.@Nullable Site s) {
        if (march.isEmpty()) return;
        march = List.of();
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level != null) door(level, s, false);
    }

    private static void door(ServerLevel level, Cult.Site s, boolean open) {
        for (int y = 1; y <= 2; y++) {
            BlockPos p = Crypt.pos(s, new BlockPos(0, y, 1));
            if (!level.isLoaded(p)) return;
            BlockState b = level.getBlockState(p);
            if (b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.OPEN) != open) level.setBlock(p, b.setValue(DoorBlock.OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        level.playSound(null, Crypt.pos(s, new BlockPos(0, 1, 1)), open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1, .8F);
    }

    /** Obrad: zvon, zbor, mory zo svetla a plameň nad oltárom. */
    static void rite(MinecraftServer server, Cult c) {
        Cult.Site s = c.site;
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level == null) return;
        of(c).bow = RITE;
        Vec3 at = Crypt.pos(s, .5, CryptPlan.FLOOR + 3, s.built > 1 ? 31.5 : 20.5);
        sound(level, s, .5, 24, CultContent.BELL.get(), 1.4F, .9F);
        sound(level, s, .5, 26, CultContent.CHANT.get(), 1, 1);
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 80, 1.6, 1.2, 1.6, .1);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 30, .8, .3, .8, .03);
    }
}

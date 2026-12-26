package sk.realms.elite.reign;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.people.Life;
import sk.realms.elite.astral.BroodEntity;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;

/** Čo po moci Argosa vidno vo svete: kukla s človekom, zlaté sochy, prízraky, herci, kufor a výjavy. Pravdu má záznam, toto sú len telá. */
final class Props {
    private static final Map<String, Entity> BODIES = new HashMap<>();

    private Props() {
    }

    static void reset() { BODIES.clear(); }

    static void clear(int servant) {
        BODIES.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith(servant + "/")) return false;
            e.getValue().discard();
            return true;
        });
    }

    static void remove(String key) {
        Entity e = BODIES.remove(key);
        if (e != null) e.discard();
    }

    /** Väzeň zanikne pred očami toho, kto je pri ňom. */
    static void dissolve(String key) {
        Entity e = BODIES.get(key);
        if (e != null && !e.isRemoved()) Beasts.vanish(e, null);
        remove(key);
    }

    private static @Nullable Entity known(ServerLevel level, String key) {
        Entity e = BODIES.get(key);
        return e != null && !e.isRemoved() && e.level() == level ? e : null;
    }

    private static <T extends Entity> T put(ServerLevel level, String key, T e, Vec3 at) {
        e.snapTo(at.x, at.y, at.z, Math.floorMod(key.hashCode(), 360), 0);
        level.addFreshEntity(e);
        Entity old = BODIES.put(key, e);
        if (old != null) old.discard();
        return e;
    }

    // ------------------------------------------------------------------ kukla

    static @Nullable BroodEntity cell(ServerLevel level, int id, double x, double y, double z, String person, String name) {
        String key = "cell/" + id;
        if (known(level, key) instanceof BroodEntity b) return b;
        if (!level.isPositionEntityTicking(BlockPos.containing(x, y, z))) return null;
        BroodEntity b = EliteContent.BROOD.get().create(level, EntitySpawnReason.TRIGGERED);
        if (b == null) return null;
        b.show(BroodEntity.CELL, 0);
        b.person = person;
        b.nest = id;
        b.setCustomName(Component.translatable("realms_elite.senti.cell", Folk.name(name)));
        return put(level, key, b, new Vec3(x, y, z));
    }

    static void uncell(int id) { remove("cell/" + id); }

    // ------------------------------------------------------------------ podoby ľudí

    static @Nullable Echo echo(Amok.Here c, @Nullable Note n) {
        ServerLevel level = n == null ? null : ReignService.level(c.server, n.level);
        return level == null ? null : echo(level, c.s, n, new Vec3(n.x, n.y, n.z), Math.max(Echo.PLAIN, Amok.of(c.s).tone()));
    }

    static @Nullable Echo echo(ServerLevel level, Servant s, Note n, Vec3 at, int tone) {
        String key = s.id + "/" + n.id;
        if (known(level, key) instanceof Echo e) {
            if (e.tone() != tone) e.tone(tone);
            return e;
        }
        if (!level.isPositionEntityTicking(BlockPos.containing(at))) return null;
        Echo e = ReignContent.ECHO.get().create(level, EntitySpawnReason.TRIGGERED);
        if (e == null) return null;
        UUID who = UUID.fromString(n.id);
        Folk.Face face = Folk.face(level.getServer(), who);
        e.owner = s.id;
        e.person = n.id;
        e.show(face == null ? sk.realms.economy.people.Person.lookOf(who) : face.look(), face == null ? 1 : Math.max(1, Life.stage(face.age())));
        if (face != null) e.age(face.age());
        e.tone(tone);
        e.setCustomName(Folk.name(n.name));
        return put(level, key, e, at);
    }

    /** Tvor vo svete amoka: jeho podoba, ktorá stojí a nedá sa zraniť; pravý je v zázname. */
    static void beast(ServerLevel level, Servant s, Note n, Vec3 at) {
        String key = s.id + "/" + n.id;
        if (known(level, key) != null || !level.isPositionEntityTicking(BlockPos.containing(at))) return;
        Entity e = Beasts.load(level, n.beast);
        if (e == null) return;
        e.setUUID(UUID.randomUUID());
        e.addTag(Beasts.IMAGE);
        e.setInvulnerable(true);
        e.setSilent(true);
        if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
        put(level, key, e, at);
    }

    /** Raz za sekundu: sochy, prízraky, bábky a žiaci stoja tam, kde ich služobník nechal, keď je pri nich hráč. */
    static void stand(MinecraftServer server, Servant s) {
        if (s.halted || Amok.of(s).tone() < 0) return;
        Amok.Here c = Amok.Here.of(server, s);
        if (c != null) for (Note n : s.notes) if (n.held || s.is(Senti.WIDOW)) echo(c, n);
    }

    // ------------------------------------------------------------------ veci a výjavy

    static @Nullable Prop thing(ServerLevel level, Servant s, int kind, Vec3 at) {
        String key = s.id + "/" + (kind == Prop.SUITCASE ? "kufor" : "pierko");
        if (known(level, key) instanceof Prop p) return p;
        if (!level.isPositionEntityTicking(BlockPos.containing(at))) return null;
        Prop p = ReignContent.PROP.get().create(level, EntitySpawnReason.TRIGGERED);
        if (p == null) return null;
        p.kind(kind);
        p.owner = s.id;
        return put(level, key, p, at);
    }

    static void suitcase(Amok.Here c, Note n) {
        ServerLevel level = ReignService.level(c.server, n.level);
        if (level != null) thing(level, c.s, Prop.SUITCASE, new Vec3(n.x, n.y, n.z));
    }

    static void scene(ServerLevel level, int kind, Vec3 at, float yaw) {
        Prop p = ReignContent.PROP.get().create(level, EntitySpawnReason.TRIGGERED);
        if (p == null) return;
        p.kind(kind);
        p.snapTo(at.x, at.y, at.z, yaw, 0);
        level.addFreshEntity(p);
    }
}

package sk.realms.elite.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.motion.Motions;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.voxel.VoxelModel;

/**
 * Premena členov Elity medzi podobami: nový kostým sa na tele poskladá z plôch vlastného modelu, starý sa rozpadne. Každý člen má svoj spôsob.
 * Je to len obraz; kto má akú podobu a moc, určuje server. Zakladateľ sa mení v kŕdli ({@link Swarm}) a tadiaľto nejde nikdy.
 */
public final class Metamorph {
    /** Dĺžka celej premeny a úsek, v ktorom prejde telom vlna (tiky). Sedí s animáciami premena_* (tools/art/motion/elita.py). */
    public static final int LENGTH = 44, FROM = 9, TO = 33;

    /** Ako sa člen mení: animácia a zvuk {@code premena_<key>}, dve farby prachu a farba svetla na hrane vlny. */
    public enum Style {
        NECRO("necro", 0x5A1420, 0x2A262C, 0xD03040), TEAL("necro", 0x1C5A60, 0x23282C, 0x3FD8D0), DIMEN("dimen", 0x2F62D8, 0x9CC4FF, 0x6FA0FF), PRIZRAK("prizrak", 0xD8D4E8, 0x5A5468, 0xE6E0FF),
        ARCHITEKT("architekt", 0xC98A5E, 0x5CE0D8, 0x7FF0E6), SUDCA("sudca", 0xFFA728, 0xFFE9B0, 0xFFD870), SVORKA("svorka", 0xC4622A, 0x7A4524, 0xFF8A3A);

        public final String key;
        final int dark, light, edge;

        Style(String key, int dark, int light, int edge) {
            this.key = key;
            this.dark = dark;
            this.light = light;
            this.edge = edge;
        }
    }

    public static final class Shift implements VoxelModel.Warp {
        public final int from, to;
        final Style style;
        private final int start;
        private final float whole;
        private final boolean out;
        /** Priebeh vlny práve kresleného modelu (0–1). */
        private final float wave;

        private Shift(int from, int to, Style style, int start) { this(from, to, style, start, 0, false); }

        private Shift(int from, int to, Style style, int start, float wave, boolean out) {
            this.from = from;
            this.to = to;
            this.style = style;
            this.start = start;
            this.wave = wave;
            this.out = out;
            this.whole = 32;
        }

        float at(float time) { return Mth.clamp((time - start - FROM) / (TO - FROM), 0, 1); }

        /** Tá istá premena pripravená na kreslenie: {@code out} = stará podoba, ktorá mizne. */
        public Shift drawn(float time, boolean out) { return new Shift(from, to, style, start, at(time), out); }

        @Override
        public int edge() { return style.edge; }

        /** Kedy na plochu príde vlna (0–1). */
        private float turn(float x, float h, float z, float noise) {
            float up = Mth.clamp(h / whole, 0, 1.2F);
            return Mth.clamp(switch (style) {
                case NECRO, TEAL -> up * 0.75F + noise * 0.25F;
                case DIMEN -> hash((int) Math.floor(h / 1.5F), 3, 7);
                case PRIZRAK -> hash(cell(x, 5), cell(h, 5), cell(z, 5));
                case ARCHITEKT -> 0.35F * up + 0.65F * hash(cell(x, 4), cell(h, 4), cell(z, 4));
                case SUDCA -> up;
                case SVORKA -> Mth.sqrt(x * x + (h - 18) * (h - 18) + z * z) / 26 * 0.8F + noise * 0.2F;
            }, 0, 1);
        }

        @Override
        public float bend(float x, float h, float z, float[] move) {
            float noise = hash(Math.round(x * 7), Math.round(h * 7), Math.round(z * 7)), width = style == Style.SUDCA ? 0.16F : 0.34F;
            float l = Mth.clamp((wave - turn(x, h, z, noise) * (1 - width)) / width, 0, 1);
            if (out) l = 1 - l;
            if (l <= 0) return 0;
            if (l >= 1) return 1;
            float e = 1 - l;
            e *= e;
            switch (style) {
                case NECRO, TEAL -> {
                    move[0] = (noise - 0.5F) * 14 * e;
                    move[1] = (out ? 9 : -10) * e;
                    move[2] = (hash(Math.round(z * 5), 1, Math.round(x * 5)) - 0.5F) * 14 * e;
                }
                case DIMEN -> move[0] = (((int) Math.floor(h / 1.5F) & 1) == 0 ? 26 : -26) * e;
                case PRIZRAK -> {
                    move[0] = (x + (hash(cell(x, 5), 9, cell(h, 5)) - 0.5F) * 8) * 1.7F * e;
                    move[1] = (hash(cell(h, 5), 2, cell(z, 5)) - 0.5F) * 16 * e;
                    move[2] = (z + Math.signum(z) * 5) * 1.9F * e;
                }
                case ARCHITEKT -> move[(int) (hash(cell(h, 4), cell(z, 4), cell(x, 4)) * 2.99F)] = (hash(cell(z, 4), cell(x, 4), 5) < 0.5F ? -18 : 18) * e;
                case SUDCA -> move[1] = -3 * e;
                case SVORKA -> {
                    // Vyrazí za svoje miesto a vráti sa, ako keď sa zježí srsť.
                    float swell = Mth.sin(l * Mth.PI) * 0.35F - e * 0.55F;
                    move[0] = x * swell;
                    move[1] = (h - 18) * swell * 0.5F;
                    move[2] = z * swell;
                }
            }
            return style == Style.ARCHITEKT || style == Style.DIMEN ? Math.min(1, l * 3) : l;
        }

        private static int cell(float v, int size) { return (int) Math.floor(v / size); }
    }

    private static final Map<UUID, Shift> NOW = new ConcurrentHashMap<>();
    /** Komu server ohlásil premenu; ďalšia správa o podobe ju spustí. */
    private static final Map<UUID, Integer> READY = new ConcurrentHashMap<>();

    private Metamorph() {
    }

    static float hash(int a, int b, int c) {
        int h = a * 73428767 ^ b * 91227653 ^ c * 43828471;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535F;
    }

    /** Spôsob premeny podľa podoby člena; {@code null} = zakladateľ, jeho agenti a civil. */
    public static @Nullable Style style(int look) {
        return switch (look) {
            case 2 -> Style.NECRO;
            case 3 -> Style.TEAL;
            case 4 -> Style.DIMEN;
            case 5 -> Style.PRIZRAK;
            case 9 -> Style.ARCHITEKT;
            case 10 -> Style.SUDCA;
            default -> look >= 23 && look <= 28 ? Style.SVORKA : null;
        };
    }

    public static void ready(UUID who) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) READY.put(who, mc.player.tickCount);
    }

    static void changed(UUID who, int from, int to) {
        Minecraft mc = Minecraft.getInstance();
        if (from == to || mc.player == null) return;
        Integer told = READY.remove(who);
        if (told == null || Math.abs(mc.player.tickCount - told) > 20) {
            NOW.remove(who);
            return;
        }
        Style style = style(to) != null ? style(to) : to == -1 ? style(from) : null;
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(who);
        if (style == null || p == null) return;
        NOW.put(who, new Shift(style(from) == null ? -1 : from, to, style, p.tickCount));
        Motions.play(p, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "premena_" + style.key));
        mc.level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "premena." + style.key)), SoundSource.PLAYERS, 1, 1, false);
    }

    /** Práve bežiaca premena alebo {@code null}. */
    public static @Nullable Shift of(UUID who) { return NOW.get(who); }

    static void clear() {
        NOW.clear();
        READY.clear();
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || NOW.isEmpty()) return;
        NOW.entrySet().removeIf(e -> {
            Player p = mc.level.getPlayerByUUID(e.getKey());
            if (p == null || p.tickCount - e.getValue().start > LENGTH || p.tickCount < e.getValue().start) return true;
            dust(p, e.getValue(), p.tickCount - e.getValue().start);
            return false;
        });
    }

    /** Čo sa pri premene deje okolo tela: každý člen má iný tvar, nie len inú farbu. */
    private static void dust(Player p, Shift s, int age) {
        RandomSource r = p.getRandom();
        double x = p.getX(), y = p.getY(), z = p.getZ(), tall = p.getBbHeight();
        float w = s.at(p.tickCount);
        ParticleOptions dark = new DustParticleOptions(s.style.dark, s.style == Style.SVORKA || s.style.key.equals("necro") ? 1.3F : 0.8F), light = new DustParticleOptions(s.style.light, 0.8F);
        boolean on = age >= FROM - 5 && age <= TO;
        switch (s.style) {
            case NECRO, TEAL -> {
                // Prach sa dvíha zo zeme v kruhu a sťahuje sa k telu.
                if (on) for (int i = 0; i < 9; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI, d = 1.5 - w * 0.8;
                    add(p, i % 3 == 0 ? ParticleTypes.ASH : dark, x + Math.cos(a) * d, y + r.nextDouble() * (0.2 + w * tall), z + Math.sin(a) * d, -Math.cos(a) * 0.05, 0.05, -Math.sin(a) * 0.05);
                }
                if (age == TO - 5) ring(p, s.style == Style.TEAL ? ParticleTypes.SOUL : ParticleTypes.CRIMSON_SPORE, 16, 0.4, 0.09, 0.15);
            }
            case DIMEN -> {
                // Dva vodorovné rezy prejdú proti sebe.
                if (on) for (int k = 0; k < 2; k++) for (int i = r.nextInt(2); i < 10; i += 2) {
                    double h = k == 0 ? w * tall : (1 - w) * tall, o = (i / 9.0 - 0.5) * 2.6, a = p.yBodyRot * Mth.DEG_TO_RAD;
                    add(p, light, x + Math.cos(a) * o, y + h, z + Math.sin(a) * o, 0, 0, 0);
                }
                if (age == TO - 3) ring(p, ParticleTypes.ELECTRIC_SPARK, 34, 0.4, 0.35, 1);
            }
            case PRIZRAK -> {
                if (on && age % 2 == 0) for (int i = 0; i < 6; i++) add(p, i % 2 == 0 ? dark : light, x + r.nextGaussian() * 0.7, y + r.nextDouble() * tall, z + r.nextGaussian() * 0.7, r.nextGaussian() * 0.01, -0.02, r.nextGaussian() * 0.01);
                if (age == FROM + 4 || age == TO - 6) ring(p, ParticleTypes.CLOUD, 7, 0.2, 0.05, 0.9);
            }
            case ARCHITEKT -> {
                // Tri obruče myšlienok okolo hlavy, ktoré sa zužujú.
                if (on) for (int k = 0; k < 3; k++) {
                    double a = age * 0.42 + k * Mth.TWO_PI / 3, d = 1.35 - w * 0.75;
                    add(p, k == 0 ? dark : light, x + Math.cos(a) * d, y + tall * (0.95 - k * 0.22), z + Math.sin(a) * d, 0, 0.004, 0);
                    add(p, light, x - Math.cos(a) * d, y + tall * (0.95 - k * 0.22), z - Math.sin(a) * d, 0, 0.004, 0);
                }
                if (age == TO - 3) ring(p, light, 24, 0.7, 0, 1.7);
            }
            case SUDCA -> {
                // Zlatý kruh vystúpi od zeme nad hlavu presne s hranou vlny.
                if (age >= FROM && age <= TO) for (int i = 0; i < 9; i++) {
                    double a = i * Mth.TWO_PI / 9 + age * 0.31;
                    if (i % 3 != 0 || age % 2 == 0) add(p, i % 3 == 0 ? ParticleTypes.WAX_ON : i % 3 == 1 ? light : dark, x + Math.cos(a) * 0.85, y + w * (tall + 0.25), z + Math.sin(a) * 0.85, 0, 0, 0);
                }
                if (age == FROM - 4) ring(p, light, 40, 1.8, 0, 0.06);
                if (age == TO) ring(p, ParticleTypes.WAX_ON, 26, 0.6, 3, tall + 0.2);
            }
            case SVORKA -> {
                // Lístie a iskry sa točia okolo prikrčeného tela a rev ich odfúkne.
                if (age < 22) for (int i = 0; i < 5; i++) {
                    double a = age * 0.5 + i * Mth.TWO_PI / 5, d = 1.6 - age * 0.04;
                    add(p, i % 2 == 0 ? dark : light, x + Math.cos(a) * d, y + 0.2 + i * 0.22, z + Math.sin(a) * d, -Math.sin(a) * 0.08, 0.04, Math.cos(a) * 0.08);
                }
                if (age == 24) {
                    ring(p, ParticleTypes.SMALL_FLAME, 44, 0.6, 0.26, 0.5);
                    ring(p, ParticleTypes.LAVA, 7, 0.4, 0, 0.6);
                    ring(p, dark, 46, 1.2, 0.3, 0.25);
                    ring(p, ParticleTypes.CLOUD, 26, 0.9, 0.3, 0.1);
                }
                if (age > 24 && age < 40) add(p, ParticleTypes.SMALL_FLAME, x + r.nextGaussian() * 0.5, y + r.nextDouble() * tall, z + r.nextGaussian() * 0.5, 0, 0.05, 0);
            }
        }
    }

    private static void add(Player p, ParticleOptions what, double x, double y, double z, double dx, double dy, double dz) { p.level().addParticle(what, x, y, z, dx, dy, dz); }

    private static void ring(Player p, ParticleOptions what, int n, double radius, double speed, double up) {
        for (int i = 0; i < n; i++) {
            double a = i * Mth.TWO_PI / n, c = Math.cos(a), s = Math.sin(a);
            add(p, what, p.getX() + c * radius, p.getY() + up, p.getZ() + s * radius, c * speed, 0.01, s * speed);
        }
    }
}

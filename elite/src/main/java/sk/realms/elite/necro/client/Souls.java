package sk.realms.elite.necro.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroNetwork;

/** Duše, ktoré vidí len Nekromant: plameň s tvárou visí nad miestom smrti, a keď ho Kosa vezme, vletí špirálou do čepele. */
public final class Souls {
    /** Poradie obrázkov v particles/soul.json. */
    private static final int GLOW = 4, SPARK = 5, RING = 6;
    static final int[] MAIN = {0xFFFF2E4E, 0xFF1EE0CE}, HI = {0xFFFFA8B2, 0xFFC4FFF8};
    private static final int RARE = 0xFFFFC23A;
    static @Nullable SpriteSet sprites;
    private static final Map<Integer, Body> LIVE = new HashMap<>();

    private Souls() {
    }

    static TextureAtlasSprite sprite(int i) { return sprites.get(i, RING); }

    static void clear() { LIVE.clear(); }

    static void appear(NecroNetwork.Soul s) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || sprites == null) return;
        Body b = new Body(level, s);
        LIVE.put(s.id(), b);
        var engine = Minecraft.getInstance().particleEngine;
        engine.add(new Halo(level, b));
        engine.add(b);
        level.playLocalSound(s.x(), s.y(), s.z(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6F, s.rare() ? 0.6F : 1.3F, false);
    }

    static void gone(int id, boolean taken) {
        Body b = LIVE.remove(id);
        if (b != null) b.leave(taken);
    }

    /** Duša pri zameriavači; rovnaké pravidlo ako server, slúži len na nápovedu. */
    static @Nullable Body aimed(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1);
        Body best = null;
        double bestOff = 0.9;
        for (Body b : LIVE.values()) {
            Vec3 d = b.home.subtract(eye);
            double along = d.dot(look);
            if (!b.isAlive() || along < -0.5 || d.length() > sk.realms.elite.necro.NecroService.SOUL_REACH) continue;
            double off = d.subtract(look.scale(Math.max(0, along))).length();
            if (off < bestOff) {
                bestOff = off;
                best = b;
            }
        }
        return best;
    }

    /** Kruh na zemi a stúpajúce iskry tam, kde vstáva vojak. */
    static void rise(Entity e, int color) {
        if (sprites == null || !(e.level() instanceof ClientLevel level)) return;
        var engine = Minecraft.getInstance().particleEngine;
        engine.add(new Circle(level, e, color));
        for (int i = 0; i < 14; i++) {
            double a = i * 2.39996, r = 0.3 + (i % 4) * 0.16;
            engine.add(new Spark(level, e.getX() + Math.cos(a) * r, e.getY() + 0.1, e.getZ() + Math.sin(a) * r, i % 4 == 0 ? HI[color] : MAIN[color], 0.05F + (i % 3) * 0.02F, 18 + i, 0, 0.04F + (i % 5) * 0.01F, 0));
        }
    }

    private static void paint(SingleQuadParticle p, int rgb) { p.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F); }

    static final class Body extends SingleQuadParticle {
        final Vec3 home;
        final boolean rare;
        final Necro.@Nullable Kind kind;
        final int tone, hi;
        private final float phase;
        private int leaving = -1;
        private boolean taken;

        Body(ClientLevel level, NecroNetwork.Soul s) {
            super(level, s.x(), s.y(), s.z(), sprite(0));
            home = new Vec3(s.x(), s.y(), s.z());
            rare = s.rare();
            kind = s.kind() < 0 ? null : Necro.Kind.of(s.kind());
            tone = rare ? RARE : MAIN[s.color()];
            hi = rare ? 0xFFFFDE85 : HI[s.color()];
            phase = s.id() * 1.7F;
            lifetime = s.ticks() + 40;
            hasPhysics = false;
            quadSize = 0;
            paint(this, hi);
        }

        void leave(boolean taken) {
            if (leaving >= 0) return;
            this.taken = taken;
            leaving = 0;
        }

        /** Čepeľ Kosy: nad pravým plecom Nekromanta. */
        private static Vec3 blade(Player p) {
            float yaw = p.getYRot() * Mth.DEG_TO_RAD;
            return new Vec3(p.getX() - Mth.cos(yaw) * 0.5 - Mth.sin(yaw) * 0.7, p.getY() + 1.5, p.getZ() - Mth.sin(yaw) * 0.5 + Mth.cos(yaw) * 0.7);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            Player p = Minecraft.getInstance().player;
            if (age++ >= lifetime || p == null) {
                remove();
                return;
            }
            setSprite(sprite(age / 3 % 4));
            float in = Math.min(1, age / 12F), size = rare ? 0.4F : 0.3F;
            Vec3 at = home.add(Mth.sin(age * 0.07F + phase) * 0.08, (1 - in) * -0.5 + Mth.sin(age * 0.11F + phase) * 0.09, Mth.cos(age * 0.06F + phase) * 0.08);
            quadSize = size * in;
            alpha = 0.92F * in;
            if (leaving >= 0) {
                float t = ++leaving / (taken ? 13F : 22F);
                if (t >= 1) {
                    if (taken) burst(p);
                    remove();
                    return;
                }
                if (taken) {
                    // Špirála do čepele, cestou sa duša stláča.
                    Vec3 to = blade(p), way = to.subtract(home);
                    float e = t * t * (3 - 2 * t), a = t * 9 + phase, r = 0.55F * Mth.sin(t * Mth.PI);
                    at = home.add(way.scale(e)).add(Mth.cos(a) * r, Mth.sin(a) * r * 0.7, Mth.sin(a) * r);
                    quadSize = size * (1 - 0.7F * e);
                } else {
                    at = at.add(0, -1.1 * t * t, 0);
                    alpha = 0.92F * (1 - t);
                }
            }
            setPos(at.x, at.y, at.z);
            if (age % (leaving >= 0 && taken ? 1 : rare ? 3 : 5) == 0) {
                float a = age * 1.3F + phase;
                Minecraft.getInstance().particleEngine.add(new Spark(level, x + Mth.cos(a) * 0.18, y - 0.1, z + Mth.sin(a) * 0.18, age % 2 == 0 ? hi : tone, 0.035F, 16, 0, 0.022F, 0));
            }
        }

        private void burst(Player p) {
            Vec3 to = blade(p);
            for (int i = 0; i < 12; i++) {
                float a = i * 0.5236F;
                Minecraft.getInstance().particleEngine.add(new Spark(level, to.x, to.y, to.z, i % 3 == 0 ? hi : tone, 0.05F, 10 + i % 5, Mth.cos(a) * 0.05F, Mth.sin(a) * 0.05F, Mth.sin(a * 2) * 0.03F));
            }
        }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    /** Žiara okolo duše. */
    private static final class Halo extends SingleQuadParticle {
        private final Body of;

        Halo(ClientLevel level, Body of) {
            super(level, of.home.x, of.home.y, of.home.z, sprite(GLOW));
            this.of = of;
            lifetime = of.getLifetime();
            hasPhysics = false;
            alpha = 0;
            quadSize = 0;
            paint(this, of.tone);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime || !of.isAlive()) {
                remove();
                return;
            }
            Vec3 at = of.getPos();
            setPos(at.x, at.y - 0.04, at.z);
            float in = Math.min(1, age / 12F);
            quadSize = in * ((of.rare ? 0.95F : 0.65F) + 0.06F * Mth.sin(age * 0.2F));
            alpha = 0.4F * in * (of.leaving < 0 ? 1 : Math.max(0, 1 - of.leaving / 13F));
        }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    static final class Spark extends SingleQuadParticle {
        private final float size;

        Spark(ClientLevel level, double x, double y, double z, int rgb, float size, int life, float xd, float yd, float zd) {
            super(level, x, y, z, sprite(SPARK));
            this.size = size;
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            lifetime = life;
            hasPhysics = false;
            paint(this, rgb);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            x += xd;
            y += yd;
            z += zd;
        }

        @Override
        public float getQuadSize(float a) { return size * Math.max(0, 1 - (age + a) / lifetime) * 1.5F; }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    /** Znak vzkriesenia na zemi: otvorí sa, otočí a zhasne, keď vojak stojí. */
    private static final class Circle extends SingleQuadParticle {
        private final float full;

        Circle(ClientLevel level, Entity e, int color) {
            super(level, e.getX(), e.getY() + 0.03, e.getZ(), sprite(RING));
            full = 0.55F + e.getBbWidth() * 0.6F;
            lifetime = 44;
            hasPhysics = false;
            quadSize = 0;
            alpha = 0;
            paint(this, MAIN[color]);
        }

        @Override
        public void tick() {
            oRoll = roll;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            float t = age / (float) lifetime;
            roll += 0.05F * (1.4F - t);
            quadSize = full * Math.min(1, age / 8F);
            alpha = Math.min(1, age / 6F) * (1 - Math.max(0, (t - 0.6F) / 0.4F));
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partial) {
            if (alpha <= 0.01F) return;
            Vec3 cam = camera.position();
            extractRotatedQuad(state, new Quaternionf().rotationX(-Mth.HALF_PI).rotateZ(Mth.lerp(partial, oRoll, roll)), (float) (x - cam.x()), (float) (y - cam.y()), (float) (z - cam.z()), partial);
        }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}

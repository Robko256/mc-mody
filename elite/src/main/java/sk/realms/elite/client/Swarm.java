package sk.realms.elite.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.core.Order;

/**
 * Premena v kŕdli. Akumy (fialové mory) a amoky (ružové motýle) vyletia z kryštálu palice, v dvoch protibežných špirálach
 * vystúpia okolo postavy, stiahnu sa do zámotku, v okamihu výmeny podoby sa rozletia a vrátia sa do kryštálu. Pod nohami
 * svieti znak, zámotok žiari a po rozlete padajú iskry. Každý kus je skutočný 3D hmyz: dve krídla mávajú okolo tela
 * a telo sa natáča v smere letu. Pohyb počíta klient z času; server posiela len začiatok.
 * Časy sedia s EliteService (86 tikov, výmena v 48.).
 */
public final class Swarm {
    static final int COUNT = 190, LIFE = 86, FLIP = 48;
    /** Poradie obrázkov v particles/swarm_fx.json. */
    static final int GLOW = 0, SPARK = 1, VEIL = 2, RUNE = 3;
    static @Nullable SpriteSet moths, butterflies, fx;

    private Swarm() {
    }

    /** Spustí kŕdeľ okolo bytosti. */
    public static void play(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || moths == null || butterflies == null || fx == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e == null) return;
        var engine = mc.particleEngine;
        engine.add(new Effect(mc.level, e, RUNE, 0));
        engine.add(new Effect(mc.level, e, GLOW, 0));
        for (int i = 0; i < 16; i++) engine.add(new Effect(mc.level, e, VEIL, i));
        for (int i = 0; i < COUNT; i++) engine.add(new Piece(mc.level, e, i));
    }

    static float smooth(float a, float b, float x) {
        x = Mth.clamp((x - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static TextureAtlasSprite sprite(int index) { return fx.get(index, 3); }

    private static void sound(Entity e, SoundEvent sound, float volume, float pitch) {
        if (e.level() instanceof ClientLevel level) level.playLocalSound(e.getX(), e.getY() + 1, e.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /** Hlavica palice: pravá ruka, trochu pred telom. */
    static Vec3 tip(Entity e) {
        float yaw = (e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        return new Vec3(e.getX() - Mth.cos(yaw) * 0.42 - Mth.sin(yaw) * 0.45, e.getY() + e.getBbHeight() * 0.52, e.getZ() - Mth.sin(yaw) * 0.42 + Mth.cos(yaw) * 0.45);
    }

    // ---------------------------------------------------------------- hmyz

    static final class Piece extends SingleQuadParticle {
        private final Entity around;
        private final int index;
        private final boolean moth;
        private final float height, delay, back, jitter, turn, beat;
        private final Vector3f burst;
        private float angle, yaw, pitch, oYaw, oPitch;
        private boolean mirror;

        Piece(ClientLevel level, Entity around, int index) {
            super(level, around.getX(), around.getY() + 1, around.getZ(), (index % 2 == 0 ? moths : butterflies).get(index / 2 % Order.SPECIES, Order.SPECIES - 1));
            this.around = around;
            this.index = index;
            moth = index % 2 == 0;
            angle = index * 2.39996F;
            height = ((index * 61) % COUNT) / (float) (COUNT - 1);
            delay = ((index * 37) % COUNT) / (float) COUNT * 0.65F;
            back = ((index * 53) % COUNT) / (float) COUNT * 0.4F;
            jitter = ((index * 29) % 17) / 16F;
            turn = moth ? 1 : -1;
            beat = moth ? 1.9F : 1.25F;
            // Smer rozletu: rovnomerne po guli (zlatá špirála), trochu viac nahor.
            float up = 1 - 2 * ((index + 0.5F) / COUNT), ring = Mth.sqrt(1 - up * up), around2 = index * 2.39996F;
            burst = new Vector3f(Mth.cos(around2) * ring, up * 0.7F + 0.25F, Mth.sin(around2) * ring);
            lifetime = LIFE;
            hasPhysics = false;
            quadSize = (moth ? 0.07F : 0.072F) * (0.75F + 0.45F * jitter);
            place(0);
            xo = x;
            yo = y;
            zo = z;
        }

        /** Poloha kusu v čase {@code t} sekúnd od začiatku. */
        private void place(float t) {
            float tight = smooth(1.2F, 2.2F, t), open = smooth(2.4F, 2.75F, t) * (1 - smooth(3.0F, 3.7F, t));
            float out = smooth(delay, delay + 0.75F, t), home = smooth(3.0F + back, 3.95F + back, t);
            float tall = around.getBbHeight();
            float radius = Mth.lerp(tight, 1.5F + 0.7F * jitter, 0.36F + 0.2F * jitter) * (1 - 0.35F * smooth(2.9F, 3.6F, t)) + open * (1.6F + 1.2F * jitter);
            Vec3 at = around.position(), tip = tip(around);
            float wave = Mth.sin(angle * 0.5F + index) * 0.3F * (1 - tight) + Mth.sin(t * 9 + index * 1.7F) * 0.05F;
            // Špirála stúpa: kým sa kŕdeľ sťahuje, kusy sa presúvajú po výške postavy.
            float rise = (height + t * 0.22F * (0.6F + jitter)) % 1F;
            double px = at.x + Mth.cos(angle) * radius + burst.x * open * 0.6F;
            double py = at.y + 0.05 + rise * (tall + 0.25F) + wave + burst.y * open * 1.5F;
            double pz = at.z + Mth.sin(angle) * radius + burst.z * open * 0.6F;
            px = Mth.lerp(home, Mth.lerp(out, tip.x, px), tip.x);
            py = Mth.lerp(home, Mth.lerp(out, tip.y, py), tip.y);
            pz = Mth.lerp(home, Mth.lerp(out, tip.z, pz), tip.z);
            setPos(px, py, pz);
            alpha = out < 0.02F || home > 0.985F ? 0 : 1;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            oYaw = yaw;
            oPitch = pitch;
            if (age++ >= lifetime || around.isRemoved()) {
                remove();
                return;
            }
            float t = age / 20F;
            angle += turn * (3.0F + 7.5F * smooth(1.2F, 2.2F, t) - 5.5F * smooth(2.4F, 2.8F, t)) * (0.85F + 0.3F * jitter) / 20F;
            place(t);
            double dx = x - xo, dy = y - yo, dz = z - zo, flat = Math.sqrt(dx * dx + dz * dz);
            if (flat + Math.abs(dy) > 1.0E-4) {
                float wantYaw = (float) Mth.atan2(dx, dz), wantPitch = Mth.clamp((float) Mth.atan2(dy, flat), -1.1F, 1.1F);
                yaw += Mth.wrapDegrees((wantYaw - yaw) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * 0.7F;
                pitch += (wantPitch - pitch) * 0.5F;
                if (age == 1) {
                    oYaw = yaw = wantYaw;
                    oPitch = pitch = wantPitch;
                }
            }
            // Za hmyzom ostáva svetelný prach v jeho farbe.
            if (alpha > 0 && (age + index) % 7 == 0) Minecraft.getInstance().particleEngine.add(new Mote(level, x, y, z, moth, 0.045F, 14, 0, -0.004F, 0));
            if (index == 0) conduct();
        }

        /** Jeden kus riadi zvuk a iskry celej premeny. */
        private void conduct() {
            switch (age) {
                case 1 -> sound(around, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 0.6F);
                case 8, 20, 32 -> sound(around, SoundEvents.PHANTOM_FLAP, 0.5F, 1.5F + age * 0.01F);
                case 28 -> sound(around, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 0.7F);
                case 40 -> sound(around, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.1F);
                case FLIP -> {
                    sound(around, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 0.6F);
                    sound(around, SoundEvents.BEACON_ACTIVATE, 0.6F, 1.7F);
                    var engine = Minecraft.getInstance().particleEngine;
                    for (int i = 0; i < 60; i++) {
                        float up = 1 - 2 * ((i + 0.5F) / 60), ring = Mth.sqrt(1 - up * up), a = i * 2.39996F, speed = 0.12F + (i % 7) * 0.02F;
                        engine.add(new Mote(level, around.getX(), around.getY() + around.getBbHeight() * 0.55, around.getZ(), i % 2 == 0, 0.09F + (i % 3) * 0.03F, 26 + i % 18,
                                Mth.cos(a) * ring * speed, up * speed + 0.05F, Mth.sin(a) * ring * speed).spark());
                    }
                }
                case 62 -> sound(around, SoundEvents.PHANTOM_FLAP, 0.5F, 1.9F);
                default -> { }
            }
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partial) {
            if (alpha == 0) return;
            Vec3 cam = camera.position();
            float px = (float) (Mth.lerp(partial, xo, x) - cam.x()), py = (float) (Mth.lerp(partial, yo, y) - cam.y()), pz = (float) (Mth.lerp(partial, zo, z) - cam.z());
            float size = getQuadSize(partial), flap = Mth.sin((age + partial) * beat + index) * 1.05F + 0.25F;
            float heading = oYaw + Mth.wrapDegrees((yaw - oYaw) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * partial;
            // Plocha krídla: horný okraj obrázka mieri v smere letu, pánt krídla je pri tele.
            Quaternionf body = new Quaternionf().rotationY(heading).rotateX(Mth.HALF_PI - Mth.lerp(partial, oPitch, pitch));
            for (int side = -1; side <= 1; side += 2) {
                Quaternionf top = new Quaternionf(body).rotateY(side * flap);
                Vector3f off = top.transform(new Vector3f(side * size, 0, 0));
                mirror = side < 0;
                extractRotatedQuad(state, top, px + off.x, py + off.y, pz + off.z, partial);
                mirror = side > 0;
                extractRotatedQuad(state, top.rotateY(Mth.PI), px + off.x, py + off.y, pz + off.z, partial);
            }
        }

        @Override
        protected float getU0() { return mirror ? super.getU1() : super.getU0(); }

        @Override
        protected float getU1() { return mirror ? super.getU0() : super.getU1(); }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.OPAQUE; }
    }

    // ---------------------------------------------------------------- svetelný prach a iskry

    static final class Mote extends SingleQuadParticle {
        private final float size;
        private boolean spark;

        Mote(ClientLevel level, double x, double y, double z, boolean violet, float size, int life, float xd, float yd, float zd) {
            super(level, x, y, z, sprite(GLOW));
            this.size = size;
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            lifetime = life;
            hasPhysics = false;
            if (violet) setColor(0.66F, 0.36F, 1.0F);
            else setColor(1.0F, 0.33F, 0.76F);
        }

        Mote spark() {
            spark = true;
            setSprite(sprite(SPARK));
            if ((lifetime & 3) == 0) setColor(1, 0.92F, 1);
            return this;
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
            if (spark) {
                xd *= 0.9F;
                zd *= 0.9F;
                yd = yd * 0.9F - 0.006F;
            }
        }

        @Override
        public float getQuadSize(float a) {
            float left = 1 - (age + a) / lifetime;
            return size * (spark ? (0.6F + 0.4F * Mth.sin((age + a) * 1.3F)) * Mth.sqrt(Math.max(0, left)) * 1.6F : left);
        }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    // ---------------------------------------------------------------- znak na zemi, žiara a závoj

    static final class Effect extends SingleQuadParticle {
        private final Entity around;
        private final int kind, index;

        Effect(ClientLevel level, Entity around, int kind, int index) {
            super(level, around.getX(), around.getY(), around.getZ(), sprite(kind));
            this.around = around;
            this.kind = kind;
            this.index = index;
            lifetime = LIFE;
            hasPhysics = false;
            alpha = 0;
            follow(0);
            xo = x;
            yo = y;
            zo = z;
        }

        private void follow(float t) {
            float tall = around.getBbHeight();
            switch (kind) {
                case RUNE -> setPos(around.getX(), around.getY() + 0.03, around.getZ());
                case GLOW -> setPos(around.getX(), around.getY() + tall * 0.55, around.getZ());
                default -> {
                    float a = index * 2.39996F + t * 3.4F, r = 0.34F + (index % 3) * 0.07F;
                    setPos(around.getX() + Mth.cos(a) * r, around.getY() + 0.15 + ((index * 7) % 16) / 15F * (tall - 0.1F) + Mth.sin(t * 2 + index) * 0.08F, around.getZ() + Mth.sin(a) * r);
                }
            }
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            oRoll = roll;
            if (age++ >= lifetime || around.isRemoved()) {
                remove();
                return;
            }
            float t = age / 20F, flash = Math.max(0, 1 - Math.abs(t - 2.42F) / 0.3F);
            follow(t);
            switch (kind) {
                case RUNE -> {
                    roll += 0.035F + 0.12F * smooth(1.2F, 2.3F, t) * (1 - smooth(2.4F, 3.2F, t));
                    quadSize = 1.55F * smooth(0, 0.6F, t) + 0.25F * flash;
                    alpha = 0.9F * smooth(0, 0.5F, t) * (1 - smooth(3.5F, 4.25F, t));
                    setColor(0.62F + 0.38F * flash, 0.3F + 0.6F * flash, 1);
                }
                case GLOW -> {
                    quadSize = 0.9F + 1.0F * smooth(1.0F, 2.3F, t) + 1.9F * flash;
                    alpha = Math.min(1, 0.45F * smooth(0.8F, 2.2F, t) * (1 - smooth(2.6F, 3.4F, t)) + 0.9F * flash);
                    setColor(0.72F + 0.28F * flash, 0.42F + 0.5F * flash, 1);
                }
                default -> {
                    roll += 0.05F * (index % 2 == 0 ? 1 : -1);
                    quadSize = 0.62F + (index % 4) * 0.08F;
                    alpha = 0.92F * smooth(1.4F, 2.15F, t) * (1 - smooth(2.5F, 3.0F, t));
                    setColor(0.16F + 0.5F * flash, 0.05F + 0.3F * flash, 0.3F + 0.6F * flash);
                }
            }
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partial) {
            if (alpha <= 0.01F) return;
            if (kind != RUNE) {
                super.extract(state, camera, partial);
                return;
            }
            // Znak leží na zemi a pomaly sa otáča.
            Vec3 cam = camera.position();
            Quaternionf flat = new Quaternionf().rotationX(-Mth.HALF_PI).rotateZ(Mth.lerp(partial, oRoll, roll));
            extractRotatedQuad(state, flat, (float) (Mth.lerp(partial, xo, x) - cam.x()), (float) (Mth.lerp(partial, yo, y) - cam.y()), (float) (Mth.lerp(partial, zo, z) - cam.z()), partial);
        }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}

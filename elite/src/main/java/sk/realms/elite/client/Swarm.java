package sk.realms.elite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Premena v kŕdli: mory a motýle vyletia z palice, krúžia, zahalia postavu a po výmene podoby sa rozletia späť do palice.
 * Pohyb každého kusu počíta klient z času; server posiela len začiatok. Časy sedia s EliteService (86 tikov, výmena v 48.).
 */
public final class Swarm {
    static final int COUNT = 90, LIFE = 86;
    static @Nullable SpriteSet moths, butterflies;

    private Swarm() {
    }

    /** Spustí kŕdeľ okolo bytosti. */
    public static void play(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || moths == null || butterflies == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e == null) return;
        for (int i = 0; i < COUNT; i++) mc.particleEngine.add(new Piece(mc.level, e, i, i % 2 == 0 ? moths : butterflies));
    }

    private static float smooth(float a, float b, float x) {
        x = Mth.clamp((x - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    static final class Piece extends SingleQuadParticle {
        private final Entity around;
        private final SpriteSet sprites;
        private final int index;
        private final float angle, height, delay, speed;

        Piece(ClientLevel level, Entity around, int index, SpriteSet sprites) {
            super(level, around.getX(), around.getY() + 1, around.getZ(), sprites.first());
            this.around = around;
            this.sprites = sprites;
            this.index = index;
            angle = index * 2.4F;
            height = ((index * 37) % 42) / 41F;
            delay = index / (float) COUNT * 0.7F;
            speed = 0.8F + (index % 5) * 0.12F;
            lifetime = LIFE;
            hasPhysics = false;
            quadSize = 0.2F;
            place(0);
            xo = x;
            yo = y;
            zo = z;
        }

        /** Poloha kusu v čase {@code t} sekúnd od začiatku. */
        private void place(float t) {
            float tight = smooth(0.6F, 2.1F, t) - smooth(2.7F, 3.3F, t);
            float radius = 1.5F - 1.15F * tight, a = angle + t * 5 * speed;
            float tall = around.getBbHeight();
            Vec3 at = around.position();
            // Hlavica palice: pravá ruka, trochu pred telom.
            float yaw = around.getYRot() * Mth.DEG_TO_RAD;
            double tipX = at.x - Mth.cos(yaw) * 0.45 - Mth.sin(yaw) * 0.35, tipY = at.y + tall * 0.6, tipZ = at.z - Mth.sin(yaw) * 0.45 + Mth.cos(yaw) * 0.35;
            double px = at.x + Mth.cos(a) * radius, py = at.y + 0.05 + height * (tall + 0.15) + Mth.sin(a * 0.7F) * 0.12 * (1 - tight), pz = at.z + Mth.sin(a) * radius;
            float out = smooth(delay, delay + 0.7F, t), back = smooth(3.1F + delay * 0.6F, 3.9F + delay * 0.6F, t);
            px = Mth.lerp(out, tipX, px);
            py = Mth.lerp(out, tipY, py);
            pz = Mth.lerp(out, tipZ, pz);
            px = Mth.lerp(back, px, tipX);
            py = Mth.lerp(back, py, tipY);
            pz = Mth.lerp(back, pz, tipZ);
            setPos(px, py, pz);
            alpha = out < 0.03F || back > 0.97F ? 0 : 1;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime || around.isRemoved()) {
                remove();
                return;
            }
            place(age / 20F);
            setSprite(sprites.get((age / 2 + index) % 2, 1));
            // V okamihu výmeny podoby kŕdeľ zažiari.
            if (index < 24 && age == 48) level.addParticle(index % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.END_ROD, x, y, z, (x - around.getX()) * 0.15, 0.02, (z - around.getZ()) * 0.15);
        }

        @Override
        public float getQuadSize(float a) { return alpha == 0 ? 0 : quadSize; }

        @Override
        protected int getLightCoords(float a) { return 0xF000F0; }

        @Override
        protected Layer getLayer() { return Layer.OPAQUE; }
    }
}

package sk.realms.elite.phantom.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Vector3f;
import sk.realms.elite.phantom.PhantomNetwork.Effect;
import sk.realms.elite.phantom.PhantomNetwork.Fx;

/** Dym preludov a biela maska, ktorú si Prízrak nasadí alebo mu spadne. */
final class Veils {
    private static final ParticleOptions INK = new DustParticleOptions(0x1B1820, 1.8F), SILVER = new DustParticleOptions(0xD9D5E2, 0.9F);

    private static final class Live {
        final Fx fx;
        final boolean don;
        int age;

        Live(Fx fx, boolean don) {
            this.fx = fx;
            this.don = don;
        }
    }

    private static final List<Live> LIVE = new ArrayList<>();
    /** Vlastné nasadenie masky vidno zvnútra; počíta tiky do nuly. */
    static int inside;

    private Veils() {
    }

    static void clear() {
        LIVE.clear();
        inside = 0;
    }

    static void accept(Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || fx.effect() < 0 || fx.effect() >= Effect.values().length) return;
        RandomSource r = level.getRandom();
        Vec3 at = fx.at();
        switch (Effect.values()[fx.effect()]) {
            case DON, DROP -> {
                LIVE.add(new Live(fx, fx.effect() == Effect.DON.ordinal()));
                if (mc.player != null && fx.entity() == mc.player.getId()) inside = 14;
                else for (int i = 0; i < 26; i++) {
                    double a = i * Math.PI * 2 / 26;
                    level.addParticle(i % 4 == 0 ? SILVER : INK, at.x + Math.cos(a) * 0.55, at.y + i * 0.075, at.z + Math.sin(a) * 0.55, -Math.sin(a) * 0.05, 0.03, Math.cos(a) * 0.05);
                }
            }
            case PUFF -> {
                for (int i = 0; i < 22; i++) cloud(level, i % 5 == 0 ? SILVER : i % 3 == 0 ? INK : ParticleTypes.LARGE_SMOKE, at.add(0, r.nextDouble() * 1.8, 0), 0.3, 0.05, r);
            }
            case WISP -> {
                for (int i = 0; i < 5; i++) cloud(level, i == 0 ? SILVER : ParticleTypes.SMOKE, at, 0.35, 0.03, r);
            }
            case FOG -> {
                for (int i = 0; i < 90; i++) {
                    double a = r.nextDouble() * Math.PI * 2, d = 1 + r.nextDouble() * 6;
                    cloud(level, i % 3 == 0 ? INK : ParticleTypes.LARGE_SMOKE, at.add(Math.cos(a) * d, 0.1 + r.nextDouble() * 0.9, Math.sin(a) * d), 0.2, 0.03, r);
                }
            }
        }
    }

    private static void cloud(ClientLevel level, ParticleOptions p, Vec3 at, double wide, double speed, RandomSource r) {
        level.addParticle(p, at.x + r.nextGaussian() * wide, at.y, at.z + r.nextGaussian() * wide, r.nextGaussian() * speed, Math.abs(r.nextGaussian()) * speed, r.nextGaussian() * speed);
    }

    static void tick() {
        if (Minecraft.getInstance().level == null) clear();
        else if (!Minecraft.getInstance().isPaused()) {
            LIVE.removeIf(l -> ++l.age > l.fx.ticks());
            if (inside > 0) inside--;
        }
    }

    static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (LIVE.isEmpty() || mc.level == null) return;
        var cam = e.getLevelRenderState().cameraRenderState;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vector3f right = cam.orientation.transform(new Vector3f(1, 0, 0)), up = cam.orientation.transform(new Vector3f(0, 1, 0));
        for (Live l : LIVE) {
            Entity on = mc.level.getEntity(l.fx.entity());
            // Vlastnú masku z prvej osoby kreslí MaskHud.
            if (on != null && on == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            Vec3 at = (on == null ? l.fx.at() : on.getPosition(partial)).subtract(cam.pos);
            float q = Math.clamp((l.age + partial) / l.fx.ticks(), 0, 1);
            // Nasadenie: maska priletí zhora na tvár a zmizne v nej. Zloženie: spadne k nohám.
            double y = l.don ? 1.62 + Math.pow(1 - Math.min(1, q * 1.6), 2) * 1.1 : 1.62 - q * q * 1.5, turn = l.don ? 0 : q * 2.4;
            double fade = l.don ? Math.min(1, Math.min(q * 6, (1 - q) * 3)) : Math.min(1, (1 - q) * 3);
            Vec3 c = at.add(0, y, 0);
            c = c.subtract(c.normalize().scale(0.45));
            Vector3f u = new Vector3f(right).mul((float) Math.cos(turn)).add(new Vector3f(up).mul((float) Math.sin(turn))).mul(0.34F);
            Vector3f v = new Vector3f(up).mul((float) Math.cos(turn)).sub(new Vector3f(right).mul((float) Math.sin(turn))).mul(0.34F);
            int color = (int) (255 * fade) << 24 | 0xFFFFFF;
            Vec3 m = c;
            e.getSubmitNodeCollector().submitCustomGeometry(e.getPoseStack(), RenderTypes.entityTranslucentEmissive(PhantomClient.icon("face")), (pose, out) -> {
                float[][] p = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
                for (float[] k : p) out.addVertex(pose, (float) m.x + u.x * k[0] + v.x * k[1], (float) m.y + u.y * k[0] + v.y * k[1], (float) m.z + u.z * k[0] + v.z * k[1])
                        .setColor(color).setUv(k[2], k[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
            });
        }
    }
}

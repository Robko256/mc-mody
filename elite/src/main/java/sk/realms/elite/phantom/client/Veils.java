package sk.realms.elite.phantom.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Vector3f;
import sk.realms.elite.arts.ArtsNetwork.Emblem;
import sk.realms.elite.arts.client.ArtsClient;
import sk.realms.elite.phantom.PhantomNetwork.Effect;
import sk.realms.elite.phantom.PhantomNetwork.Fx;

/** Dym preludov a biela maska, ktorú si Prízrak nasadí alebo mu spadne. */
final class Veils {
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
        Vec3 at = fx.at();
        switch (Effect.values()[fx.effect()]) {
            case DON, DROP -> {
                LIVE.add(new Live(fx, fx.effect() == Effect.DON.ordinal()));
                if (mc.player != null && fx.entity() == mc.player.getId()) inside = 14;
            }
            // Prelud nezmizne v dyme, ale ako maska, ktorá sa rozlomí.
            case PUFF -> ArtsClient.emblem(Emblem.MASK, null, at, true);
            case WISP -> ArtsClient.emblem(Emblem.MASK, null, at.add(0, -1, 0), false);
            case FOG -> ArtsClient.wave(at, 7, 0x2A2433);
        }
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

package sk.realms.elite.architect.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectNetwork.Effect;
import sk.realms.elite.architect.ArchitectNetwork.Fx;
import sk.realms.elite.architect.ArchitectNetwork.Seen;
import sk.realms.elite.architect.ArchitectNetwork.Signs;
import sk.realms.elite.client.voxel.VoxelModel;

/**
 * Čo Architekt robí s mysľami, nakreslené vo svete: rámy myšlienok na svietiacich vláknach, bludisko nad tým, kto poslúcha, mesiac nad
 * spiacim, vlny úderu, kupola štítu s vežami a jantárové oko nad mysľou, ktorej sa dotkla iná moc.
 */
final class Thoughts {
    private static final int LIT = 0xF000F0;
    private static final ParticleOptions TEAL = new DustParticleOptions(0x35DCD6, 0.9F), PALE = new DustParticleOptions(0xD8FFFB, 0.7F);
    private static final Identifier DOME = ArchitectClient.id("textures/architect/dome.png"), WAVE = ArchitectClient.id("textures/architect/wave.png"), THREAD = ArchitectClient.id("textures/architect/thread.png");

    private static final class Live {
        final Fx fx;
        final Effect effect;
        int age;

        Live(Fx fx) {
            this.fx = fx;
            effect = Effect.values()[fx.effect()];
        }
    }

    private static final List<Live> LIVE = new ArrayList<>();
    private static Map<Integer, Integer> signs = Map.of();

    /** Jeden záber: kam sa kreslí a odkiaľ sa pozerá. */
    private record View(ClientLevel level, PoseStack pose, SubmitNodeCollector out, Vec3 eye, float partial, float time) {
        Vec3 top(Entity e) { return e.getPosition(partial).add(0, e.getBbHeight(), 0); }

        int light(Vec3 at) { return LevelRenderer.getLightCoords(level, BlockPos.containing(at)); }
    }

    private Thoughts() {
    }

    static void clear() {
        LIVE.clear();
        signs = Map.of();
    }

    static void signs(Map<Integer, Integer> now) { signs = now; }

    static void accept(Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || fx.effect() < 0 || fx.effect() >= Effect.values().length) return;
        Live l = new Live(fx);
        LIVE.add(l);
        RandomSource r = level.getRandom();
        Entity e = level.getEntity(fx.entity());
        Vec3 at = e == null ? fx.at().add(0, 1.8, 0) : e.position().add(0, e.getBbHeight(), 0);
        if (l.effect == Effect.FREE) for (int i = 0; i < 18; i++) level.addParticle(i % 3 == 0 ? PALE : TEAL, at.x + r.nextGaussian() * 0.35, at.y + 0.4 + r.nextGaussian() * 0.15, at.z + r.nextGaussian() * 0.35, 0, -0.03, 0);
        if (l.effect == Effect.STRIKE) for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            level.addParticle(PALE, fx.at().x + Math.cos(a), fx.at().y + 1.4, fx.at().z + Math.sin(a), Math.cos(a) * 0.5, 0, Math.sin(a) * 0.5);
        }
    }

    static void tick(ClientLevel level) {
        LIVE.removeIf(l -> ++l.age > l.fx.ticks());
        RandomSource r = level.getRandom();
        for (var s : signs.entrySet()) {
            Entity e = (s.getValue() & Signs.ASLEEP) == 0 || r.nextInt(4) != 0 ? null : level.getEntity(s.getKey());
            if (e != null && !e.isInvisible()) level.addParticle(PALE, e.getX() + r.nextGaussian() * 0.3, e.getY() + 0.4, e.getZ() + r.nextGaussian() * 0.3, 0, 0.04, 0);
        }
    }

    // ------------------------------------------------------------------ stavebnica

    private static void corner(PoseStack.Pose pose, VertexConsumer out, double x, double y, double z, float u, float v, int color) {
        out.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(pose, 0, 1, 0);
    }

    /** Celý model okolo počiatku; {@code cube} je veľkosť jednej kocky v blokoch. */
    private static void model(View w, String name, float cube, int light) {
        VoxelModel m = VoxelModel.get(ArchitectClient.id("architekt_" + name));
        w.pose.pushPose();
        w.pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part p : m.parts) {
            w.pose.pushPose();
            w.pose.translate(p.px() * cube, -p.py() * cube, -p.pz() * cube);
            m.submit(p, w.pose, w.out, cube, light, OverlayTexture.NO_OVERLAY);
            w.pose.popPose();
        }
        w.pose.popPose();
    }

    /** Postaví sa na miesto a natočí čelom k divákovi, len okolo zvislej osi. */
    private static void face(View w, Vec3 at) {
        w.pose.pushPose();
        w.pose.translate(at.x, at.y, at.z);
        w.pose.mulPose(Axis.YP.rotation((float) Math.atan2(w.eye.x - at.x, w.eye.z - at.z)));
    }

    /** Rám myšlienky s obrázkom na oboch stranách. */
    private static void frame(View w, Vec3 at, Identifier icon, boolean dark, float size) {
        if (size <= 0.02F) return;
        float cube = size / 27F;
        face(w, at);
        model(w, dark ? "ram_zly" : "ram", cube, w.light(at));
        w.out.submitCustomGeometry(w.pose, RenderTypes.entityTranslucentEmissive(icon), (p, b) -> {
            float s = 8.6F * cube;
            // Sklo zaberá jednu kocku od 0 po 1; obrázok leží tesne pred ním a za ním.
            for (int f = 1; f >= -1; f -= 2) {
                float z = f > 0 ? 1.3F * cube : -0.3F * cube, c = 0.5F * cube;
                corner(p, b, c - s * f, c - s, z, 0, 1, -1);
                corner(p, b, c + s * f, c - s, z, 1, 1, -1);
                corner(p, b, c + s * f, c + s, z, 1, 0, -1);
                corner(p, b, c - s * f, c + s, z, 0, 0, -1);
            }
        });
        w.pose.popPose();
    }

    /** Svietiace vlákno oblúkom od Architekta k cudzej mysli; svetlo po ňom beží smerom {@code flow}. */
    private static void thread(View w, Vec3 a, Vec3 b, float reach, float alpha, float flow) {
        Vec3 d = b.subtract(a);
        double len = d.length(), high = Math.min(2.2, 0.4 + len * 0.16);
        int n = Mth.clamp((int) (len * 2.2), 8, 48), shown = Math.round(n * Math.clamp(reach, 0, 1)), color = (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | 0xFFFFFF;
        if (shown == 0 || alpha <= 0.02F) return;
        w.out.submitCustomGeometry(w.pose, RenderTypes.entityTranslucentEmissive(THREAD), (p, out) -> {
            Vec3 last = null, lastSide = null;
            for (int i = 0; i <= shown; i++) {
                double k = i / (double) n;
                Vec3 at = a.add(d.scale(k)).add(0, Math.sin(k * Math.PI) * high, 0), along = new Vec3(d.x, d.y + Math.cos(k * Math.PI) * high * Math.PI, d.z);
                Vec3 side = along.cross(w.eye.subtract(at)).normalize().scale(Math.clamp(at.distanceTo(w.eye) * 0.0055, 0.004, 0.06));
                if (last != null) {
                    float u = (float) ((i - 1) * len / n) - w.time * flow;
                    u -= Mth.floor(u);
                    float u1 = u + (float) (len / n);
                    // Lícom k divákovi, inak by ho svetlo hry stmavilo.
                    corner(p, out, last.x + lastSide.x, last.y + lastSide.y, last.z + lastSide.z, u, 0, color);
                    corner(p, out, at.x + side.x, at.y + side.y, at.z + side.z, u1, 0, color);
                    corner(p, out, at.x - side.x, at.y - side.y, at.z - side.z, u1, 1, color);
                    corner(p, out, last.x - lastSide.x, last.y - lastSide.y, last.z - lastSide.z, u, 1, color);
                }
                last = at;
                lastSide = side;
            }
        });
    }

    /** Odkiaľ vlákna vychádzajú: z koruny Architekta, pri pohľade z očí tesne spod okraja obrazovky. */
    private static Vec3 crown(View w, Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e != mc.player || !mc.options.getCameraType().isFirstPerson()) return w.top(e).add(0, 0.45, 0);
        return w.eye.add(e.getViewVector(w.partial).scale(0.7)).add(0, -0.55, 0);
    }

    // ------------------------------------------------------------------ kresba

    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        boolean sees = ArchitectClient.now != null && ArchitectClient.lasts(Power.HEAD.ordinal()) > 0;
        if (LIVE.isEmpty() && signs.isEmpty() && !sees) return;
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack pose = event.getPoseStack();
        View w = new View(level, pose, event.getSubmitNodeCollector(), eye, partial, level.getGameTime() % 72000 + partial);
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (var s : signs.entrySet()) {
            Entity e = level.getEntity(s.getKey());
            if (e == null || e.isInvisible()) continue;
            if ((s.getValue() & Signs.SHIELD) != 0) shield(w, e);
            if (e != mc.player || !mc.options.getCameraType().isFirstPerson()) sign(w, e, s.getValue());
        }
        if (sees) for (Seen m : ArchitectClient.sight.minds()) {
            Entity e = level.getEntity(m.entity());
            if (e == null || e.isInvisible() || signs.getOrDefault(m.entity(), 0) != 0) continue;
            boolean dark = m.emotion() >= 0 && !Emotion.values()[m.emotion()].good;
            Vec3 at = w.top(e).add(0, 0.95 + Mth.sin(w.time * 0.05F + m.entity()) * 0.05, 0);
            thread(w, crown(w, mc.player), at.add(0, 0.42, 0), 1, 0.75F, -0.04F);
            frame(w, at, ArchitectClient.feeling(m.emotion()), dark, 0.62F + 0.0025F * m.level());
        }
        for (Live l : LIVE) live(w, l);
        pose.popPose();
    }

    private static void sign(View w, Entity e, int on) {
        Vec3 top = w.top(e);
        if ((on & Signs.ORDERED) != 0) wheel(w, top.add(0, 0.62, 0), w.time * 0.05F, 0.2F, 0.028F);
        else if ((on & Signs.ASLEEP) != 0) {
            face(w, top.add(0, 1.0 + Mth.sin(w.time * 0.05F) * 0.08, 0));
            w.pose.mulPose(Axis.ZP.rotation(Mth.sin(w.time * 0.035F) * 0.12F));
            model(w, "mesiac", 0.03F, LIT);
            w.pose.popPose();
        } else if ((on & Signs.DAZED) != 0) wheel(w, top.add(0, 0.5, 0), -w.time * 0.35F, 0.55F * Mth.sin(w.time * 0.4F), 0.017F);
        if ((on & Signs.TOUCHED) != 0) {
            Vec3 at = top.add(0, 0.95, 0);
            float blink = (w.time + e.getId() * 13) % 90 < 5 ? 0.12F : 1;
            face(w, at);
            w.pose.scale(1, blink, 1);
            model(w, "oko", 0.026F, LIT);
            w.pose.popPose();
        }
    }

    /** Ležiace okrúhle bludisko, ktoré sa točí nad hlavou. */
    private static void wheel(View w, Vec3 at, float turn, float tilt, float cube) {
        if (cube <= 0.001F) return;
        w.pose.pushPose();
        w.pose.translate(at.x, at.y, at.z);
        w.pose.mulPose(Axis.ZP.rotation(tilt));
        w.pose.mulPose(Axis.YP.rotation(turn));
        model(w, "kolo", cube, LIT);
        w.pose.popPose();
    }

    /** Kupola so vzorom bludiska a šesť bielych veží, ktoré ju držia. */
    private static void shield(View w, Entity e) {
        Vec3 at = e.getPosition(w.partial);
        float r = Power.SHIELD.reach, h = 7.5F;
        w.pose.pushPose();
        w.pose.translate(at.x, at.y + 0.02, at.z);
        w.out.submitCustomGeometry(w.pose, RenderTypes.entityTranslucentEmissive(DOME), (p, b) -> {
            int sides = 32, rows = 8;
            for (int j = 0; j < rows; j++) for (int i = 0; i < sides; i++) {
                double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides, v0 = j * Math.PI / 2 / rows, v1 = (j + 1) * Math.PI / 2 / rows;
                // Zdola nahor bežia kruhy svetla; pri zemi je kupola najhustejšia, hore ju takmer nevidieť.
                float wave = Math.max(0, Mth.sin(w.time * 0.09F - j * 0.8F));
                int c = (int) (60 + 80 * wave - j * 5) << 24 | 0xFFFFFF;
                double r0 = Math.cos(v0) * r, r1 = Math.cos(v1) * r, y0 = Math.sin(v0) * h, y1 = Math.sin(v1) * h;
                float u = i % 2 * 0.5F, v = j % 2 * 0.5F;
                corner(p, b, Math.cos(a0) * r0, y0, Math.sin(a0) * r0, u, v + 0.5F, c);
                corner(p, b, Math.cos(a1) * r0, y0, Math.sin(a1) * r0, u + 0.5F, v + 0.5F, c);
                corner(p, b, Math.cos(a1) * r1, y1, Math.sin(a1) * r1, u + 0.5F, v, c);
                corner(p, b, Math.cos(a0) * r1, y1, Math.sin(a0) * r1, u, v, c);
            }
        });
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + w.time * 0.004;
            w.pose.pushPose();
            w.pose.translate(Math.cos(a) * r, 0.2 + Mth.sin(w.time * 0.05F + i * 2) * 0.12, Math.sin(a) * r);
            w.pose.mulPose(Axis.YP.rotation((float) -a));
            model(w, "veza", 0.036F, w.light(at.add(Math.cos(a) * r, 1, Math.sin(a) * r)));
            w.pose.popPose();
        }
        w.pose.popPose();
    }

    private static void live(View w, Live l) {
        @Nullable Entity e = w.level.getEntity(l.fx.entity()), from = w.level.getEntity(l.fx.other());
        float t = l.age + w.partial, q = Math.clamp(t / l.fx.ticks(), 0, 1), fade = Math.min(1, (l.fx.ticks() - t) / 10);
        Vec3 top = e == null ? l.fx.at().add(0, 1.8, 0) : w.top(e);
        if (from != null && from != e) thread(w, crown(w, from), top.add(0, 0.3, 0), t / 8, fade, 0.12F);
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && l.effect != Effect.STRIKE && mc.options.getCameraType().isFirstPerson()) return;
        switch (l.effect) {
            case ENTER -> {
                // Nad hlavou sa otvorí mesto mysle a okolo neho jeho bludisko.
                float open = Mth.sin(Math.min(1, t / 14) * Mth.HALF_PI) * fade;
                wheel(w, top.add(0, 0.55, 0), t * 0.09F, 0, 0.034F * open);
                for (int i = 0; i < 3; i++) {
                    double a = i * Math.PI * 2 / 3 + t * 0.09;
                    float rise = Math.clamp((t - 6 - i * 4) / 10, 0, 1) * fade;
                    if (rise <= 0.02F) continue;
                    w.pose.pushPose();
                    w.pose.translate(top.x + Math.cos(a) * 0.32, top.y + 0.6, top.z + Math.sin(a) * 0.32);
                    w.pose.scale(1, rise, 1);
                    model(w, "veza", i == 0 ? 0.02F : 0.014F, LIT);
                    w.pose.popPose();
                }
            }
            case ORDER -> {
                // Bludisko sa zosype zhora; keď dosadne, preberá ho trvalý znak.
                float drop = 1 - Math.min(1, t / 12);
                if (drop > 0) wheel(w, top.add(0, 0.62 + drop * 2.4, 0), t * 0.3F, 0.2F, 0.028F + drop * 0.03F);
            }
            case STRIKE -> {
                for (int i = 0; i < 3; i++) ring(w, l.fx.at(), t - i * 5);
            }
            case SLEEP -> {
                float drop = 1 - Math.min(1, t / 16);
                if (drop <= 0) return;
                face(w, top.add(0, 1 + drop * 2, 0));
                w.pose.mulPose(Axis.ZP.rotation(drop * 3));
                model(w, "mesiac", 0.03F + drop * 0.02F, LIT);
                w.pose.popPose();
            }
            case FREE -> wheel(w, top.add(0, 0.62 + q * 0.5, 0), q * 6, 0.2F + q, 0.028F * (1 - q));
            case DREAM -> {
                // Obraz sna sa rozvinie, chvíľu visí a potom sa vnorí do hlavy.
                float in = Mth.sin(Math.min(1, t / 12) * Mth.HALF_PI), sink = Math.clamp((t - 58) / 20, 0, 1);
                frame(w, top.add(0, 1.05 - sink * 1.1, 0), ArchitectClient.icon("dream"), false, 0.95F * in * (1 - sink));
            }
        }
    }

    /** Vlna, ktorá sa po zemi rozbehne až na dosah úderu. */
    private static void ring(View w, Vec3 at, float t) {
        float k = t / 15;
        if (k <= 0 || k >= 1) return;
        double r = 0.6 + (Power.STRIKE.reach - 0.6) * (1 - (1 - k) * (1 - k));
        float high = 1.5F * (1 - k) + 0.25F;
        int sides = 40, c = (int) (255 * (1 - k * k)) << 24 | 0xFFFFFF;
        w.pose.pushPose();
        w.pose.translate(at.x, at.y + 0.05, at.z);
        w.out.submitCustomGeometry(w.pose, RenderTypes.entityTranslucentEmissive(WAVE), (p, b) -> {
            for (int i = 0; i < sides; i++) {
                double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides, x0 = Math.cos(a0), z0 = Math.sin(a0), x1 = Math.cos(a1), z1 = Math.sin(a1), in = Math.max(0, r - 1.6);
                float u = i % 2 * 0.5F, u1 = u + 0.5F;
                corner(p, b, x0 * r, 0, z0 * r, u, 1, c);
                corner(p, b, x1 * r, 0, z1 * r, u1, 1, c);
                corner(p, b, x1 * r, high, z1 * r, u1, 0, c);
                corner(p, b, x0 * r, high, z0 * r, u, 0, c);
                corner(p, b, x0 * in, 0.02, z0 * in, u, 0, c);
                corner(p, b, x1 * in, 0.02, z1 * in, u1, 0, c);
                corner(p, b, x1 * r, 0.02, z1 * r, u1, 1, c);
                corner(p, b, x0 * r, 0.02, z0 * r, u, 1, c);
            }
        });
        w.pose.popPose();
    }
}

package sk.realms.elite.judge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.judge.JudgeNetwork.Effect;
import sk.realms.elite.judge.JudgeNetwork.Fx;

/** Čo Sudca vkladá medzi ľudí: reťaz so zvitkom pri prísahe, prasknutá pečať nad tým, kto ju porušil, a zlatá kupola ochrany. */
final class Bonds {
    private static final ParticleOptions GOLD = new DustParticleOptions(0xFFC24A, 1.0F), EMBER = new DustParticleOptions(0xFF5A24, 1.1F);
    private static final Identifier WARD = JudgeClient.id("textures/judge/ward.png");
    private static final float LINK = 0.024F, STEP = LINK * 11;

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

    private Bonds() {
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
        Vec3 at = fx.at();
        switch (l.effect) {
            case BREAK -> {
                sound(level, at, SoundEvents.CHAIN_BREAK, 1.2F, 0.6F);
                for (int i = 0; i < 30; i++) level.addParticle(i % 3 == 0 ? ParticleTypes.LAVA : EMBER, at.x + r.nextGaussian() * 0.3, at.y + 1 + r.nextDouble(), at.z + r.nextGaussian() * 0.3, r.nextGaussian() * 0.06, 0.05, r.nextGaussian() * 0.06);
            }
            case KEPT -> {
                sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.8F);
                for (int i = 0; i < 24; i++) level.addParticle(GOLD, at.x + Math.cos(i * 0.52) * 0.6, at.y + i * 0.08, at.z + Math.sin(i * 0.52) * 0.6, 0, 0.04, 0);
            }
            case STRIKE -> sound(level, at, SoundEvents.CHAIN_HIT, 1, 0.7F);
            default -> { }
        }
    }

    private static void sound(ClientLevel level, Vec3 at, SoundEvent s, float volume, float pitch) { level.playLocalSound(at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch, false); }

    static void tick(ClientLevel level) {
        LIVE.removeIf(l -> ++l.age > l.fx.ticks());
        RandomSource r = level.getRandom();
        for (var s : signs.entrySet()) {
            Entity e = (s.getValue() & 1) == 0 || r.nextInt(3) != 0 ? null : level.getEntity(s.getKey());
            if (e == null || e.isInvisible()) continue;
            double a = r.nextDouble() * Math.PI * 2;
            level.addParticle(EMBER, e.getX() + Math.cos(a) * 0.55, e.getY() + 0.05, e.getZ() + Math.sin(a) * 0.55, 0, 0.03, 0);
        }
    }

    private static Vec3 of(Entity e, float partial, double high) { return e.getPosition(partial).add(0, e.getBbHeight() * high, 0); }

    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || LIVE.isEmpty() && signs.isEmpty()) return;
        var state = event.getLevelRenderState().cameraRenderState;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), time = level.getGameTime() % 72000 + partial;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector out = event.getSubmitNodeCollector();
        pose.pushPose();
        pose.translate(-state.pos.x, -state.pos.y, -state.pos.z);
        // Nad hlavou sa pečať otáča len okolo zvislej osi, vždy čelom k divákovi.
        for (var s : signs.entrySet()) {
            Entity e = level.getEntity(s.getKey());
            if (e == null || e.isInvisible()) continue;
            boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
            if ((s.getValue() & 1) != 0 && !self) broken(level, pose, out, of(e, partial, 1).add(0, 0.75 + Mth.sin(time * 0.06F) * 0.04, 0), state.pos, 0.16F + 0.03F * Mth.sin(time * 0.09F), 1);
            if ((s.getValue() & 2) != 0 && !self) dome(pose, out, e, partial, time, 72);
        }
        for (Live l : LIVE) {
            Entity a = level.getEntity(l.fx.entity()), b = l.fx.other() == 0 ? null : level.getEntity(l.fx.other());
            float t = l.age + partial, q = Math.clamp(t / l.fx.ticks(), 0, 1);
            boolean self = a == mc.player && mc.options.getCameraType().isFirstPerson();
            switch (l.effect) {
                case SEAL -> sworn(level, pose, out, a, b, l.fx.at(), state.pos, partial, t, l.fx.ticks());
                case BREAK -> {
                    // Pečať sa nad hlavou rozlomí a polovice odpadnú.
                    if (!self) broken(level, pose, out, head(a, l.fx.at(), partial).add(0, 0.75, 0), state.pos, 0.1F + q * q * 2.2F, Math.min(1, t / 5) * 1.5F * (1 - q * q * 0.6F));
                }
                case KEPT -> {
                    if (self) break;
                    Vec3 at = head(a, l.fx.at(), partial).add(0, 0.6 + q * 0.7, 0);
                    pose.pushPose();
                    pose.translate(at.x, at.y, at.z);
                    pose.mulPose(Axis.YP.rotation(t * 0.22F));
                    float size = Mth.sin(q * Mth.PI) * 0.03F;
                    Circles.model("pecat", pose, out, size, Circles.LIT);
                    pose.popPose();
                }
                case WARD -> {
                    if (a == null) break;
                    if (!self) dome(pose, out, a, partial, time, (int) (200 * (1 - q)));
                    if (b != null) links(level, pose, out, of(a, partial, 0.6), of(b, partial, 0.6), 0, q, 0);
                }
                case STRIKE -> {
                    if (a == null) break;
                    // Reťaz sa zovrie okolo nôh.
                    int n = 10;
                    double r = 1.1 - Math.min(1, q * 2.2) * 0.62;
                    for (int i = 0; i < n; i++) {
                        double w = i * Math.PI * 2 / n + t * 0.12;
                        Vec3 at = of(a, partial, 0).add(Math.cos(w) * r, 0.22, Math.sin(w) * r);
                        link(pose, out, at, new Vec3(-Math.sin(w), 0, Math.cos(w)), i, LINK * Math.min(1, (1 - q) * 4), Circles.LIT);
                    }
                }
            }
        }
        pose.popPose();
    }

    private static Vec3 head(@Nullable Entity e, Vec3 at, float partial) { return e == null ? at.add(0, 1.8, 0) : of(e, partial, 1); }

    private static float facing(Vec3 at, Vec3 eye) { return (float) Math.atan2(eye.x - at.x, eye.z - at.z); }

    /** Reťaz vybehne z oboch strán, v strede sa stretne, zavesí sa na ňu zvitok a dopadne pečať. */
    private static void sworn(ClientLevel level, PoseStack pose, SubmitNodeCollector out, @Nullable Entity a, @Nullable Entity b, Vec3 spot, Vec3 eye, float partial, float t, int ticks) {
        float fade = Math.min(1, (ticks - t) / 10);
        Vec3 mid, face = null;
        if (a != null && b != null) {
            Vec3 p = of(a, partial, 0.62), q = of(b, partial, 0.62);
            links(level, pose, out, p, q, Math.min(0.5F, t / 36), 1, fade);
            mid = p.add(q).scale(0.5).add(0, 0.1, 0);
            Vec3 d = q.subtract(p);
            face = new Vec3(-d.z, 0, d.x);
        } else mid = head(a, spot, partial).add(0, 0.9, 0);
        if (t < 16) return;
        float open = Math.min(1, (t - 16) / 12) * fade, turn = facing(mid, eye);
        // Zvitok visí naprieč reťazou, čelom k tej strane, z ktorej sa divák pozerá.
        if (face != null) {
            Vec3 to = eye.subtract(mid);
            if (to.dot(face) < 0) face = face.scale(-1);
            turn = (float) Math.atan2(face.x, face.z);
        }
        int light = Circles.light(level, mid);
        pose.pushPose();
        pose.translate(mid.x, mid.y + 0.15, mid.z);
        pose.mulPose(Axis.YP.rotation(turn));
        pose.pushPose();
        pose.scale(1, open, 1);
        if (open > 0.02F) Circles.model("zvitok", pose, out, 0.026F * Math.max(0.3F, fade), light);
        pose.popPose();
        if (t > 30) {
            float drop = Math.min(1, (t - 30) / 6);
            pose.translate(0, -0.05, 0.1 + (1 - drop) * 1.2);
            Circles.model("pecat", pose, out, 0.017F * (2 - drop) * fade, Circles.LIT);
        }
        pose.popPose();
    }

    /** Ohnivká medzi dvoma bodmi s prehnutím; {@code reach} = aká časť je z každej strany vysunutá, pri 0 beží vlna od začiatku po {@code to}. */
    private static void links(ClientLevel level, PoseStack pose, SubmitNodeCollector out, Vec3 a, Vec3 b, float reach, float to, float size) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        int n = Mth.clamp((int) (len / STEP), 2, 80);
        double sag = Math.min(0.5, len * 0.05);
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n;
            float s = size;
            if (reach > 0) {
                if (k > reach && k < 1 - reach) continue;
            } else {
                double off = Math.abs(k - to);
                if (off > 0.25) continue;
                s = (float) (1 - off * 4);
            }
            if (s <= 0.02F) continue;
            Vec3 at = a.add(d.scale(k)).add(0, -Math.sin(k * Math.PI) * sag, 0), along = new Vec3(d.x, d.y - Math.cos(k * Math.PI) * sag * Math.PI, d.z).normalize();
            link(pose, out, at, along, i, LINK * s, Circles.light(level, at));
        }
    }

    private static void link(PoseStack pose, SubmitNodeCollector out, Vec3 at, Vec3 along, int i, float cube, int light) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(1, 0, 0), along.toVector3f()));
        if (i % 2 == 1) pose.mulPose(Axis.XP.rotationDegrees(90));
        Circles.model("ohnivko", pose, out, cube, light);
        pose.popPose();
    }

    /** Prasknutá pečať; {@code apart} = o koľko sa polovice odklonili (v radiánoch). */
    private static void broken(ClientLevel level, PoseStack pose, SubmitNodeCollector out, Vec3 at, Vec3 eye, float apart, float size) {
        VoxelModel m = VoxelModel.get(JudgeClient.id("sudca_pecat_zlom"));
        float cube = 0.02F * size;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation(facing(at, eye)));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        int light = Circles.light(level, at);
        for (VoxelModel.Part p : m.parts) {
            boolean left = p.name().equals("left");
            pose.pushPose();
            pose.translate((left ? -1 : 1) * Math.max(0, apart - 0.3F) * 0.18F, -p.py() * cube + Math.max(0, apart - 0.3F) * 0.4F, 0);
            pose.mulPose(Axis.ZP.rotation(left ? -apart : apart));
            m.submit(p, pose, out, cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Hranatá kupola zo zlatých doštičiek okolo celej postavy. */
    private static void dome(PoseStack pose, SubmitNodeCollector out, Entity e, float partial, float time, int alpha) {
        if (alpha <= 3) return;
        Vec3 at = e.getPosition(partial);
        float r = Math.max(0.95F, e.getBbWidth() * 1.4F), h = e.getBbHeight() + 0.55F;
        pose.pushPose();
        pose.translate(at.x, at.y + 0.02, at.z);
        pose.mulPose(Axis.YP.rotation(time * 0.01F));
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(WARD), (p, b) -> {
            int sides = 12, rows = 6;
            for (int j = 0; j < rows; j++) for (int i = 0; i < sides; i++) {
                double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides, v0 = j * Math.PI / 2 / rows, v1 = (j + 1) * Math.PI / 2 / rows;
                // Po doštičkách prebieha svetlo zdola nahor.
                float wave = Mth.sin(time * 0.12F - j * 0.9F + i * 0.5F);
                int c = Math.min(255, (int) (alpha * (1 + 0.6F * wave))) << 24 | 0xFFFFFF;
                double r0 = Math.cos(v0) * r, r1 = Math.cos(v1) * r, y0 = Math.sin(v0) * h, y1 = Math.sin(v1) * h;
                Circles.corner(p, b, Math.cos(a0) * r0, y0, Math.sin(a0) * r0, 0, 1, c);
                Circles.corner(p, b, Math.cos(a1) * r0, y0, Math.sin(a1) * r0, 1, 1, c);
                Circles.corner(p, b, Math.cos(a1) * r1, y1, Math.sin(a1) * r1, 1, 0, c);
                Circles.corner(p, b, Math.cos(a0) * r1, y1, Math.sin(a0) * r1, 0, 0, c);
            }
        });
        pose.popPose();
    }
}

package sk.realms.elite.beast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.BeastNetwork.Effect;
import sk.realms.elite.beast.BeastNetwork.Fx;
import sk.realms.elite.beast.BeastNetwork.Print;
import sk.realms.elite.beast.Beastlord;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.client.voxel.VoxelModel;

/** Čo po Vládcovi vidno vo svete: brána z parohov, vlna revu, stopy, ktoré cíti len on, a kraj divočiny s lebkami. */
final class Traces {
    private static final int LIT = 0xF000F0, SIDES = 96, POSTS = 12, FAR = 56;
    private static final ParticleOptions EMBER = new DustParticleOptions(0xFF7A22, 1), BONE = new DustParticleOptions(0xEFE2C6, 0.8F);
    private static final Identifier PRINT = BeastClient.id("textures/beast/print.png"), WAVE = BeastClient.id("textures/beast/wave.png"), EDGE = BeastClient.id("textures/beast/edge.png");
    private static final Identifier GATE = BeastClient.id("svorka_brana"), POST = BeastClient.id("svorka_znak");

    private static final class Live {
        final Fx fx;
        int age;

        Live(Fx fx) { this.fx = fx; }
    }

    private static final List<Live> LIVE = new ArrayList<>();
    static List<Print> prints = List.of();
    static BeastNetwork.@Nullable Edge edge;
    /** Výšky zeme pozdĺž hranice; prepočítajú sa raz za sekundu, nie pri každom zábere. */
    private static final double[] GROUND = new double[SIDES];
    private static BeastNetwork.@Nullable Edge measured;

    private Traces() {
    }

    static void clear() {
        LIVE.clear();
        prints = List.of();
        edge = measured = null;
    }

    static void accept(Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || fx.effect() < 0 || fx.effect() >= Effect.values().length) return;
        LIVE.add(new Live(fx));
        RandomSource r = level.getRandom();
        if (fx.effect() == Effect.ROAR.ordinal()) for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            level.addParticle(i % 4 == 0 ? BONE : EMBER, fx.at().x + Math.cos(a), fx.at().y + 1.6 + r.nextDouble() * 0.4, fx.at().z + Math.sin(a), Math.cos(a) * 0.6, 0.02, Math.sin(a) * 0.6);
        }
    }

    static void tick(ClientLevel level) {
        LIVE.removeIf(l -> ++l.age > l.fx.ticks());
        RandomSource r = level.getRandom();
        for (Live l : LIVE) {
            if (l.fx.effect() != Effect.GATE.ordinal()) continue;
            // Z oblúka padá lístie a pri zemi tlie.
            Vec3 at = l.fx.at(), side = Vec3.directionFromRotation(0, l.fx.yaw() + 90);
            double k = (r.nextDouble() - 0.5) * 3, h = l.age < 24 ? r.nextDouble() * l.age / 7 : 3.4;
            level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, net.minecraft.world.level.block.Blocks.ORANGE_CONCRETE.defaultBlockState()), at.x + side.x * k, at.y + h, at.z + side.z * k, 0, 0, 0);
            if (l.age % 2 == 0) level.addParticle(ParticleTypes.SMALL_FLAME, at.x + side.x * k, at.y + 0.1, at.z + side.z * k, 0, 0.03, 0);
        }
        if (edge != null && (measured != edge || level.getGameTime() % 20 == 0)) {
            measured = edge;
            for (int i = 0; i < SIDES; i++) {
                double a = i * Math.PI * 2 / SIDES;
                int x = Mth.floor(edge.at().getX() + 0.5 + Math.cos(a) * Beastlord.BORDER), z = Mth.floor(edge.at().getZ() + 0.5 + Math.sin(a) * Beastlord.BORDER);
                GROUND[i] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            }
        }
    }

    // ------------------------------------------------------------------ kresba

    private static void corner(PoseStack.Pose pose, VertexConsumer out, double x, double y, double z, float u, float v, int color) {
        out.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(pose, 0, 1, 0);
    }

    /** Celý model stojí na počiatku, tvár má k divákovi pri otočení 0. */
    private static void model(PoseStack pose, SubmitNodeCollector out, Identifier id, int light) {
        VoxelModel m = VoxelModel.get(id);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part p : m.parts) {
            pose.pushPose();
            pose.translate(p.px() * m.cube, -p.py() * m.cube, -p.pz() * m.cube);
            m.submit(p, pose, out, m.cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || LIVE.isEmpty() && prints.isEmpty() && edge == null) return;
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), time = level.getGameTime() % 72000 + partial;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector out = event.getSubmitNodeCollector();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (Live l : LIVE) {
            float t = l.age + partial;
            if (l.fx.effect() == Effect.GATE.ordinal()) gate(level, pose, out, l.fx, t);
            else roar(pose, out, l.fx.at(), t / l.fx.ticks());
        }
        if (!prints.isEmpty()) prints(pose, out, time);
        if (edge != null && edge == measured && level.dimension().identifier().toString().equals(edge.world())) border(level, pose, out, eye, time);
        pose.popPose();
    }

    /** Parohy vyrastú zo zeme, chvíľu stoja a zasa do nej zájdu. */
    private static void gate(ClientLevel level, PoseStack pose, SubmitNodeCollector out, Fx fx, float t) {
        float in = Math.clamp(t / 22, 0, 1), gone = Math.clamp((fx.ticks() - t) / 18, 0, 1), up = Mth.sin(Math.min(in, gone) * Mth.HALF_PI);
        if (up <= 0.02F) return;
        Vec3 at = fx.at();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - fx.yaw()));
        pose.pushPose();
        // Rastú do výšky aj do šírky, akoby sa rozvetvovali.
        pose.scale(0.55F + 0.45F * up, up, 0.7F + 0.3F * up);
        model(pose, out, GATE, LevelRenderer.getLightCoords(level, BlockPos.containing(at.x, at.y + 1, at.z)));
        pose.popPose();
        float glow = up * (0.75F + 0.15F * Mth.sin(t * 0.2F));
        out.submitCustomGeometry(pose, RenderTypes.lightning(), (p, b) -> {
            // Žiara v oblúku: dole horúca, hore sa stráca. Vidno ju z oboch strán.
            for (int k = 0; k < 6; k++) {
                float y0 = k * 0.5F * up, y1 = (k + 1) * 0.5F * up, w0 = arch(k / 6F), w1 = arch((k + 1) / 6F);
                int c0 = (int) (150 * glow * (1 - k / 6F)) << 24 | 0xFF8A3C, c1 = (int) (150 * glow * (1 - (k + 1) / 6F)) << 24 | 0xFF8A3C;
                for (int s = 1; s >= -1; s -= 2) {
                    b.addVertex(p, -w0 * s, y0, 0).setColor(c0);
                    b.addVertex(p, w0 * s, y0, 0).setColor(c0);
                    b.addVertex(p, w1 * s, y1, 0).setColor(c1);
                    b.addVertex(p, -w1 * s, y1, 0).setColor(c1);
                }
            }
        });
        pose.popPose();
    }

    private static float arch(float k) { return 1.45F * Mth.sqrt(Math.max(0.02F, 1 - k * k * 0.9F)); }

    /** Vlna revu beží po zemi až tam, kam ho zver počuje. */
    private static void roar(PoseStack pose, SubmitNodeCollector out, Vec3 at, float k) {
        if (k <= 0 || k >= 1) return;
        double r = 1 + (Power.ALPHA.reach - 1) * (1 - (1 - k) * (1 - k));
        float high = 2.6F * (1 - k) + 0.3F;
        int c = (int) (255 * (1 - k * k)) << 24 | 0xFFFFFF, sides = 64;
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(WAVE), (p, b) -> {
            for (int i = 0; i < sides; i++) {
                double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides, x0 = Math.cos(a0), z0 = Math.sin(a0), x1 = Math.cos(a1), z1 = Math.sin(a1);
                float u = i % 2 * 0.5F, u1 = u + 0.5F;
                corner(p, b, at.x + x0 * r, at.y + 0.05, at.z + z0 * r, u, 1, c);
                corner(p, b, at.x + x1 * r, at.y + 0.05, at.z + z1 * r, u1, 1, c);
                corner(p, b, at.x + x1 * r, at.y + high, at.z + z1 * r, u1, 0, c);
                corner(p, b, at.x + x0 * r, at.y + high, at.z + z0 * r, u, 0, c);
            }
        });
    }

    /** Čerstvá stopa žiari, stará sotva tlie. */
    private static void prints(PoseStack pose, SubmitNodeCollector out, float time) {
        List<Print> all = prints;
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(PRINT), (p, b) -> {
            for (int i = 0; i < all.size(); i++) {
                Print t = all.get(i);
                // Svetlo beží po stope tým smerom, kam hľadaný šiel.
                float run = Math.max(0, Mth.sin(time * 0.15F + i * 0.5F)), s = 0.24F;
                int c = (int) Math.clamp(235 - t.age() * 1.7F + run * 40, 45, 255) << 24 | 0xFFFFFF;
                double a = Math.toRadians(t.yaw()), sin = Math.sin(a), cos = Math.cos(a), off = i % 2 == 0 ? 0.17 : -0.17;
                double x = t.x() + cos * off, z = t.z() + sin * off, y = t.y() + 0.025 + i % 3 * 0.002;
                // Lícom hore, inak by ju svetlo hry stmavilo.
                corner(p, b, x - cos * s - sin * s, y, z - sin * s + cos * s, 0, 0, c);
                corner(p, b, x + cos * s - sin * s, y, z + sin * s + cos * s, 1, 0, c);
                corner(p, b, x + cos * s + sin * s, y, z + sin * s - cos * s, 1, 1, c);
                corner(p, b, x - cos * s + sin * s, y, z - sin * s - cos * s, 0, 1, c);
            }
        });
    }

    /** Kraj divočiny: nízky závoj so škrabancami, ktorý vidno len zblízka, a lebky s parohmi. */
    private static void border(ClientLevel level, PoseStack pose, SubmitNodeCollector out, Vec3 eye, float time) {
        double cx = edge.at().getX() + 0.5, cz = edge.at().getZ() + 0.5, r = Beastlord.BORDER;
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(EDGE), (p, b) -> {
            for (int i = 0; i < SIDES; i++) {
                int j = (i + 1) % SIDES;
                double a0 = i * Math.PI * 2 / SIDES, a1 = (i + 1) * Math.PI * 2 / SIDES, x0 = cx + Math.cos(a0) * r, z0 = cz + Math.sin(a0) * r, x1 = cx + Math.cos(a1) * r, z1 = cz + Math.sin(a1) * r;
                double far = Math.sqrt(eye.distanceToSqr(x0, GROUND[i], z0));
                if (far > FAR) continue;
                int c = (int) (255 * (1 - far / FAR) * (0.8 + 0.2 * Math.sin(time * 0.06 + i * 0.7))) << 24 | 0xFFFFFF;
                corner(p, b, x0, GROUND[i] - 0.1, z0, 0, 1, c);
                corner(p, b, x1, GROUND[j] - 0.1, z1, 1, 1, c);
                corner(p, b, x1, GROUND[j] + 1.7, z1, 1, 0, c);
                corner(p, b, x0, GROUND[i] + 1.7, z0, 0, 0, c);
            }
        });
        for (int i = 0; i < SIDES; i += SIDES / POSTS) {
            double a = i * Math.PI * 2 / SIDES, x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            if (eye.distanceToSqr(x, GROUND[i], z) > 96 * 96) continue;
            pose.pushPose();
            pose.translate(x, GROUND[i], z);
            // Lebka sa díva von, na toho, kto prichádza.
            pose.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - a)));
            model(pose, out, POST, LevelRenderer.getLightCoords(level, BlockPos.containing(x, GROUND[i] + 1, z)));
            pose.popPose();
        }
    }
}

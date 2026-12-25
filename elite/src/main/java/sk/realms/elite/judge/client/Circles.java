package sk.realms.elite.judge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Rule;
import sk.realms.elite.judge.JudgeNetwork.Ring;

/** Kruhy zákona: zlatý pás podľa terénu, závoj svetla na okraji, pri záväzku reťaze, pri tribunáli dosky pravidiel a váhy. */
final class Circles {
    static final int LIT = 0xF000F0;
    private static final Identifier BAND = JudgeClient.id("textures/judge/ring.png"), VEIL = JudgeClient.id("textures/judge/veil.png");
    /** Na koľko dielov sa delí jeden vzor pásu dlhý dva bloky. */
    private static final int PER = 4;
    private static final float WIDE = 0.5F;

    static final class Live {
        final int power, radius, sides;
        final Vec3 at;
        /** Výška podlahy pod každým bodom kruhu, vnútorný a vonkajší okraj. */
        final float[] floor;
        int rules, left, age, gone = -1;
        boolean fresh;

        Live(Ring r) {
            power = r.power();
            at = r.at();
            radius = r.radius();
            sides = Math.max(8, Math.round((float) (Math.PI * radius))) * PER;
            floor = new float[sides];
        }

        /** 0–1: kruh sa pri vzniku vykreslí a na konci zhasne. */
        float shown(float partial) { return gone >= 0 ? Math.max(0, 1 - (gone + partial) / 12) : Math.min(1, (age + partial) / 16); }
    }

    private static final List<Live> LIVE = new ArrayList<>();

    private Circles() {
    }

    static void clear() { LIVE.clear(); }

    static void rings(List<Ring> now) {
        for (Live l : LIVE) l.fresh = false;
        for (Ring r : now) {
            Live l = null;
            for (Live x : LIVE) if (x.gone < 0 && x.power == r.power() && x.at.distanceToSqr(r.at()) < 0.01) l = x;
            if (l == null) LIVE.add(l = new Live(r));
            l.left = r.left();
            l.rules = r.rules();
            l.fresh = true;
        }
        for (Live l : LIVE) if (!l.fresh && l.gone < 0) l.gone = 0;
    }

    /** Kruh, v ktorom tento bod leží; prednosť má tribunál. */
    static @Nullable Live around(Vec3 p) {
        Live best = null;
        for (Live l : LIVE) if (l.gone < 0 && Mth.square(p.x - l.at.x) + Mth.square(p.z - l.at.z) <= l.radius * l.radius && Math.abs(p.y - l.at.y) < 16 && (best == null || l.power > best.power)) best = l;
        return best;
    }

    static void tick(ClientLevel level) {
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            if (l.gone >= 0 && ++l.gone > 12) {
                it.remove();
                continue;
            }
            // Podlaha sa môže pod kruhom zmeniť, stačí ju pozrieť dvakrát za sekundu.
            if (l.age++ % 10 == 0) for (int i = 0; i < l.sides; i++) {
                double a = i * Math.PI * 2 / l.sides;
                l.floor[i] = floor(level, l.at.x + Math.cos(a) * (l.radius - WIDE / 2), l.at.y, l.at.z + Math.sin(a) * (l.radius - WIDE / 2));
            }
            if (l.left > 0) l.left--;
        }
    }

    static float floor(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int base = Mth.floor(y + 0.01);
        for (int dy = 2; dy >= -4; dy--) {
            p.set(Mth.floor(x), base + dy, Mth.floor(z));
            VoxelShape s = level.getBlockState(p).getCollisionShape(level, p);
            if (!s.isEmpty()) return (float) (base + dy + s.max(net.minecraft.core.Direction.Axis.Y) - y);
        }
        return 0;
    }

    static void corner(PoseStack.Pose pose, VertexConsumer out, double x, double y, double z, float u, float v, int color) {
        out.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(pose, 0, 1, 0);
    }

    static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (LIVE.isEmpty() || mc.level == null) return;
        Vec3 cam = e.getLevelRenderState().cameraRenderState.pos;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack pose = e.getPoseStack();
        SubmitNodeCollector out = e.getSubmitNodeCollector();
        for (Live l : LIVE) {
            pose.pushPose();
            pose.translate(l.at.x - cam.x, l.at.y - cam.y, l.at.z - cam.z);
            float shown = l.shown(partial), time = l.age + partial;
            band(l, pose, out, shown, time);
            if (l.power == Power.VOW.ordinal()) chains(mc.level, l, pose, out, shown, time);
            if (l.power == Power.TRIBUNAL.ordinal()) court(mc.level, l, pose, out, shown, time);
            pose.popPose();
        }
    }

    private static void band(Live l, PoseStack pose, SubmitNodeCollector out, float shown, float time) {
        // Súboj svieti do červena, posledných desať sekúnd každý kruh bliká.
        boolean duel = l.power == Power.DUEL.ordinal();
        float blink = l.left < 200 && l.gone < 0 ? 0.65F + 0.35F * Mth.cos(time * 0.5F) : 1;
        int rgb = duel ? 0xFFD0A8 : 0xFFFFFF, a = (int) (255 * blink) << 24 | rgb;
        int drawn = l.gone >= 0 ? l.sides : Math.round(l.sides * shown), alpha = l.gone >= 0 ? (int) (255 * shown) << 24 | rgb : a;
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(BAND), (at, b) -> {
            for (int i = 0; i < drawn; i++) {
                int j = (i + 1) % l.sides;
                float u = i % PER / (float) PER, u1 = u + 1F / PER, y = l.floor[i] + 0.03F, y1 = l.floor[j] + 0.03F;
                double p = i * Math.PI * 2 / l.sides, q = (i + 1) * Math.PI * 2 / l.sides, r0 = l.radius - WIDE, r1 = l.radius;
                corner(at, b, Math.cos(p) * r0, y, Math.sin(p) * r0, u, 1, alpha);
                corner(at, b, Math.cos(q) * r0, y1, Math.sin(q) * r0, u1, 1, alpha);
                corner(at, b, Math.cos(q) * r1, y1, Math.sin(q) * r1, u1, 0, alpha);
                corner(at, b, Math.cos(p) * r1, y, Math.sin(p) * r1, u, 0, alpha);
            }
        });
        float high = (duel ? 1.6F : l.power == Power.TRIBUNAL.ordinal() ? 2.4F : 1.1F) * shown * (0.9F + 0.1F * Mth.sin(time * 0.08F));
        int veil = (int) ((duel ? 120 : 105) * shown * blink) << 24 | (duel ? 0xFF9A70 : 0xFFFFFF);
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(VEIL), (at, b) -> {
            for (int i = 0; i < drawn; i++) {
                int j = (i + 1) % l.sides;
                float u = i % PER / (float) PER, u1 = u + 1F / PER, y = l.floor[i] + 0.02F, y1 = l.floor[j] + 0.02F;
                double p = i * Math.PI * 2 / l.sides, q = (i + 1) * Math.PI * 2 / l.sides, r = l.radius - 0.03;
                corner(at, b, Math.cos(p) * r, y, Math.sin(p) * r, u, 1, veil);
                corner(at, b, Math.cos(q) * r, y1, Math.sin(q) * r, u1, 1, veil);
                corner(at, b, Math.cos(q) * r, y1 + high, Math.sin(q) * r, u1, 0, veil);
                corner(at, b, Math.cos(p) * r, y + high, Math.sin(p) * r, u, 0, veil);
            }
        });
    }

    static int light(ClientLevel level, Vec3 at) { return LevelRenderer.getLightCoords(level, BlockPos.containing(at)); }

    /** Nakreslí celý model okolo počiatku; {@code cube} je veľkosť jednej kocky v blokoch. */
    static void model(String name, PoseStack pose, SubmitNodeCollector out, float cube, int light) {
        VoxelModel m = VoxelModel.get(JudgeClient.id("sudca_" + name));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part p : m.parts) {
            pose.pushPose();
            pose.translate(p.px() * cube, -p.py() * cube, -p.pz() * cube);
            m.submit(p, pose, out, cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Šesť reťazí vyrastie zo zeme a kolíše sa okolo Sudcu. */
    private static void chains(ClientLevel level, Live l, PoseStack pose, SubmitNodeCollector out, float shown, float time) {
        int light = light(level, l.at.add(0, 1, 0));
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + time * 0.006;
            int links = Math.round(8 * shown), side = Math.floorMod((int) Math.round(a / (Math.PI * 2) * l.sides), l.sides);
            for (int n = 0; n < links; n++) {
                double sway = Math.sin(time * 0.05 + k * 1.7 + n * 0.35) * 0.03 * n, r = l.radius - 0.25 - n * 0.03;
                pose.pushPose();
                pose.translate(Math.cos(a) * r - Math.sin(a) * sway, l.floor[side] + 0.14 + n * 0.27, Math.sin(a) * r + Math.cos(a) * sway);
                pose.mulPose(Axis.YP.rotation((float) -a + (n % 2) * Mth.HALF_PI));
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                model("ohnivko", pose, out, 0.024F, light);
                pose.popPose();
            }
        }
    }

    /** Dosky platných pravidiel dokola a váhy vysoko nad stredom. */
    private static void court(ClientLevel level, Live l, PoseStack pose, SubmitNodeCollector out, float shown, float time) {
        List<Rule> rules = new ArrayList<>();
        for (Rule r : Rule.values()) if ((l.rules & 1 << r.ordinal()) != 0) rules.add(r);
        int n = rules.size() * 2;
        float rise = 1 - (1 - shown) * (1 - shown);
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) * Math.PI * 2 / n, r = l.radius - 1.4;
            int side = Math.floorMod((int) Math.round(a / (Math.PI * 2) * l.sides), l.sides);
            Vec3 at = new Vec3(Math.cos(a) * r, l.floor[side], Math.sin(a) * r);
            pose.pushPose();
            pose.translate(at.x, at.y - (1 - rise) * 2.4, at.z);
            // Čelom do stredu; rovnaký znak je aj zvonka.
            pose.mulPose(Axis.YP.rotation((float) (-a - Math.PI / 2)));
            float cube = 1 / 22F;
            model("doska", pose, out, cube, light(level, l.at.add(at).add(0, 1, 0)));
            Identifier icon = JudgeClient.icon(rules.get(k % rules.size()).key());
            out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(icon), (p, b) -> {
                float s = 11 * cube, y = 58 * cube;
                for (int f = -1; f <= 1; f += 2) {
                    // Doska siaha od −3 po 4 kocky; znak leží tesne nad jej plochou.
                    float z = (f > 0 ? 4.15F : -3.15F) * cube;
                    corner(p, b, -s * f, y - s, z, 0, 1, -1);
                    corner(p, b, s * f, y - s, z, 1, 1, -1);
                    corner(p, b, s * f, y + s, z, 1, 0, -1);
                    corner(p, b, -s * f, y + s, z, 0, 0, -1);
                }
            });
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, 7.6 + (1 - rise) * 5 + Mth.sin(time * 0.04F) * 0.12, 0);
        pose.mulPose(Axis.YP.rotation(time * 0.006F));
        pose.mulPose(Axis.ZP.rotation(Mth.sin(time * 0.045F) * 0.09F));
        pose.scale(rise, rise, rise);
        model("vahy", pose, out, 1 / 16F, LIT);
        pose.popPose();
    }
}

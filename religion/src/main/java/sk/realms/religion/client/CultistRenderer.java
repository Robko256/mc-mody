package sk.realms.religion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import sk.realms.elite.client.InsectRenderer;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.core.Order;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.God;
import java.util.Arrays;

/** Ľudia kultu z drobných kociek (tools/art/religion/people.cjs). Dýchajú, sledujú kameru, pred bohom kľaknú; okolo pápeža krúži kŕdeľ. */
public class CultistRenderer extends EntityRenderer<Cultist, CultistRenderer.State> {
    private static final String[] RANK = {"pope", "archcardinal", "cardinal", "bishop", "priest", "fanatic", "believer"};
    /** Modely podľa boha a hodnosti. */
    private static final Identifier[][] MODEL = Arrays.stream(God.values()).map(g -> Arrays.stream(RANK).map(r -> CultClient.id(g.art(r))).toArray(Identifier[]::new)).toArray(Identifier[][]::new);
    private static final Identifier SOUL = CultClient.id("necro_soul"), DEED = Identifier.fromNamespaceAndPath("realms_elite", "sudca_zvitok"), STAR = CultClient.id("dimen_soul");
    /** Päť tvárí Prízrakovho pápeža: pokoj, hnev, smútok, strach a závisť. */
    private static final Identifier[] FACES = java.util.stream.IntStream.range(0, 5).mapToObj(i -> CultClient.id("phantom_face_" + i)).toArray(Identifier[]::new);
    private static final int SWARM = 9;
    private static final float BIRTH = 100;

    public static final class State extends EntityRenderState {
        int role;
        God god = God.FOUNDER;
        /** Kľačanie 0 až 1 (plynulo) a otočenie hlavy voči telu v stupňoch. */
        float kneel, yaw, head, nod;
        /** Zrod pápeža 0 až 1 a kráčanie v sprievode 0 až 1. */
        float birth = 1, walk;
        /** Úklon na pozdrav 0 až 1. */
        float bow;
        boolean hurt;
        /** Vlastný čas človeka, aby dvaja vedľa seba nerobili to isté naraz. */
        float own;
    }

    public CultistRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .45F;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(Cultist e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.role = Math.clamp(e.role(), 0, RANK.length - 1);
        s.god = e.kind();
        s.hurt = e.hurtTime > 0 || e.deathTime > 0;
        s.own = s.ageInTicks + Math.floorMod(e.getUUID().hashCode(), 4000);
        s.kneel += ((e.kneels() ? 1 : 0) - s.kneel) * .06F;
        s.bow += ((e.bows() ? 1 : 0) - s.bow) * .08F;
        s.birth = e.birth() ? Math.clamp((e.tickCount + partial) / BIRTH, 0, 1) : 1;
        s.walk += ((e.position().distanceToSqr(e.xOld, e.yOld, e.zOld) > 1e-4 ? 1 : 0) - s.walk) * .1F;
        s.yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        var eye = entityRenderDispatcher.camera == null ? null : entityRenderDispatcher.camera.position();
        float want = 0, nod = 0;
        if (eye != null && eye.distanceToSqr(e.position()) < 100) {
            want = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(e.getX() - eye.x, eye.z - e.getZ())) - s.yaw);
            nod = (float) -Math.toDegrees(Math.atan2(eye.y - e.getEyeY(), eye.subtract(e.position()).horizontalDistance()));
            // Kto stojí za chrbtom, toho nesleduje.
            if (Math.abs(want) > 100) want = nod = 0;
        }
        s.head += (Math.clamp(want, -55, 55) - s.head) * .08F;
        s.nod += (Math.clamp(nod, -25, 30) - s.nod) * .08F;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(MODEL[s.god.ordinal()][s.role]);
        float t = s.ageInTicks, k = s.kneel, b = s.bow, act = gesture(s), breath = Mth.sin(t * .05F + s.role) * .012F;
        // Biely porcelán by v tme lampášov zhnedol, preto má vlastný jas.
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), s.god == God.PHANTOM ? 15 : 7), LightCoordsUtil.sky(s.lightCoords));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - s.yaw));
        pose.scale(-1, -1, 1);
        // Rúcho siaha po zem, preto kľačanie znamená klesnúť a skloniť sa; pápež sa len skloní.
        float low = s.role == 0 ? .1F : .42F;
        pose.translate(0, k * low, 0);
        // V sprievode sa kolíše z nohy na nohu; pri zrode rastie, až keď sa kŕdeľ zletí.
        float body = (float) Mth.smoothstep(Math.clamp(s.birth * 1.6F - .6F, 0, 1)), sway = s.walk * Mth.sin(t * .32F);
        pose.translate(0, -Math.abs(sway) * .035F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(sway * 2.4F));
        pose.scale(Math.max(body, .001F), Math.max(body, .001F), Math.max(body, .001F));
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            if (!part.bone().equals("body") || k > .01F || b > .01F) {
                pose.translate(0, -1F, 0);
                pose.mulPose(Axis.XP.rotationDegrees(k * (s.role == 0 ? 7 : 5) + b * 20));
                pose.translate(0, 1F, 0);
            }
            pose.translate(part.px() * m.cube, -part.py() * m.cube + (part.bone().equals("body") ? 0 : breath), -part.pz() * m.cube);
            switch (part.bone()) {
                case "head" -> {
                    pose.mulPose(Axis.YP.rotationDegrees((s.head + (s.role == 5 ? act * 34 * Mth.sin(s.own * .045F) : 0)) * (1 - k)));
                    pose.mulPose(Axis.XP.rotationDegrees(s.nod * (1 - k) * (1 - b) + k * 28 + b * 30 + act * NOD[s.role]));
                }
                case "right_arm" -> {
                    pose.mulPose(Axis.XP.rotation(breath * 2 - k * .12F - b * .35F - act * RIGHT[s.role] + sway * .28F));
                    pose.mulPose(Axis.ZP.rotation(act * OUT[s.role]));
                }
                case "left_arm" -> {
                    pose.mulPose(Axis.XP.rotation(-breath * 2 - k * .12F - act * LEFT[s.role] - sway * .28F));
                    pose.mulPose(Axis.ZP.rotation(-act * OUT[s.role]));
                }
                default -> { }
            }
            m.submit(part, pose, out, m.cube, light, OverlayTexture.pack(0, s.hurt));
            pose.popPose();
        }
        pose.popPose();
        if (s.role == 0) swarm(s, pose, out, light);
        super.submit(s, pose, out, camera);
    }

    /** Čo robí hodnosť, keď len stojí: o koľko zdvihne pravú a ľavú ruku, rozpaží (radiány) a skloní hlavu (stupne). */
    private static final float[] RIGHT = {.75F, .5F, .55F, .35F, .8F, .12F, .55F}, LEFT = {.75F, .15F, .1F, .5F, .8F, .12F, .55F}, OUT = {.3F, .1F, .06F, .04F, .18F, 0, -.12F}, NOD = {-8, 0, 0, 12, -10, 0, 20};

    /** Raz za čas každý spraví gesto svojej hodnosti: požehnanie, modlitba, čítanie, stráž sa obzrie. V kľaku, úklone a chôdzi nie. */
    private static float gesture(State s) {
        float every = 260 + s.role * 30, at = s.own % every, lasts = s.role >= 5 ? 150 : 110;
        if (at > lasts || s.birth < 1) return 0;
        float up = (float) Mth.smoothstep(Math.clamp(Math.min(at, lasts - at) / 22, 0, 1));
        return up * (1 + .06F * Mth.sin(at * .12F)) * (1 - s.kneel) * (1 - s.bow) * (1 - s.walk);
    }

    /** Duša letí tvárou dopredu a plameň ťahá za sebou. */
    private static void soul(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(SOUL);
        pose.mulPose(Axis.XP.rotation(.3F + Mth.sin(t * .09F + i) * .15F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 56F, LightCoordsUtil.pack(13, 13), OverlayTexture.NO_OVERLAY);
    }

    /** Prísaha okolo Zapečateného pápeža: zvitok sa pomaly otáča a vlní. */
    private static void deed(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(DEED);
        pose.mulPose(Axis.YP.rotation(Mth.sin(t * .04F + i) * .5F));
        pose.mulPose(Axis.ZP.rotation(Mth.sin(t * .06F + i * 2) * .22F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 100F, LightCoordsUtil.pack(12, 12), OverlayTexture.NO_OVERLAY);
    }

    /** Úlomok brány okolo Pápeža Brán: kryštál s kúskami kameňa sa pomaly prevracia. */
    private static void star(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(STAR);
        pose.mulPose(Axis.YP.rotation(t * .05F + i));
        pose.mulPose(Axis.ZP.rotation(.4F + Mth.sin(t * .05F + i * 2) * .4F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 64F, LightCoordsUtil.pack(14, 14), OverlayTexture.NO_OVERLAY);
    }

    /** Maska okolo pápeža Bez tváre: hľadí od neho a pomaly sa nakláňa, akoby počúvala. */
    private static void face(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(FACES[i % FACES.length]);
        pose.mulPose(Axis.YP.rotation(-Mth.HALF_PI + Mth.sin(t * .05F + i) * .35F));
        pose.mulPose(Axis.ZP.rotation(Mth.sin(t * .07F + i * 2) * .25F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 52F, LightCoordsUtil.pack(12, 12), OverlayTexture.NO_OVERLAY);
    }

    /** Živé mory a motýle (u Nekromanta duše, u Sudcu prísahy, u Dimenzionistu úlomky brán, u Prízraka masky): krúžia okolo pápeža, pred bohom sa zdvihnú do koruny nad jeho hlavou. */
    private static void swarm(State s, PoseStack pose, SubmitNodeCollector out, int light) {
        int many = s.birth < 1 ? SWARM * 4 : SWARM;
        for (int i = 0; i < many; i++) {
            float t = s.ageInTicks, a = t * (.02F + i % 3 * .006F) + i * Mth.TWO_PI / SWARM, k = s.kneel, far = 1 - (float) Mth.smoothstep(s.birth);
            float r = Mth.lerp(k, .75F + .22F * Mth.sin(t * .03F + i * 2), .85F), y = Mth.lerp(k, .5F + (i * .37F) % 1.6F + .16F * Mth.sin(t * .06F + i), 2.45F + .07F * Mth.sin(t * .08F + i));
            r += far * (3 + i % 7 * .6F);
            y += far * (i % 5 * .5F - .4F);
            float phase = t * (i % 3 == 0 ? .85F : 1.35F) + i;
            pose.pushPose();
            pose.translate(Mth.cos(a) * r, y, Mth.sin(a) * r);
            pose.mulPose(Axis.YP.rotation(-a));
            pose.scale(-1, -1, 1);
            pose.mulPose(Axis.XP.rotation(-.3F));
            if (s.god == God.NECROMANCER) {
                soul(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.JUDGE) {
                deed(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.DIMENSIONIST) {
                star(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.PHANTOM) {
                face(pose, out, i, t);
                pose.popPose();
                continue;
            }
            InsectRenderer.wings(InsectRenderer.model(Order.piece(i % 3 == 0 ? Order.BUTTERFLY : Order.MOTH, i % Order.SPECIES), true), pose, out, 1 / 72F, .25F + Mth.cos(phase) * .95F, .2F + Mth.cos(phase - .55F) * .8F, light);
            pose.popPose();
        }
    }
}

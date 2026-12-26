package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.Looks;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.Metamorph;
import sk.realms.elite.reign.client.Visions;

/** Magická podoba namiesto skinu: časti modelu z drobných kociek na kostiach hráča, látka sa hýbe s krokom a vetrom. */
public class VoxelLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Výška bokov postavy s vlastnými proporciami v kockách. */
    private static final float HIP = 23;
    private static final Identifier MOTH = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "letka"), WHEEL = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "koleso");

    public VoxelLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        Integer look = state.getRenderData(Looks.LOOK);
        Metamorph.Shift shift = state.getRenderData(Looks.SHIFT);
        if (shift != null && !state.isInvisible) {
            if (shift.from >= 0) draw(shift.from, shift.drawn(state.ageInTicks, true), pose, out, light, state);
            if (shift.to >= 0) draw(shift.to, shift.drawn(state.ageInTicks, false), pose, out, light, state);
            return;
        }
        if (look == null || state.isInvisible) return;
        draw(look, null, pose, out, light, state);
        Fan.Held fan = state.getRenderData(Fan.HELD);
        if (fan != null) {
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            ModelPart hand = fan.arm() == HumanoidArm.LEFT ? getParentModel().leftArm : getParentModel().rightArm;
            hand.translateAndRotate(pose);
            Fan.hand(pose, out, fan.open(), hand.yRot, LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 8), LightCoordsUtil.sky(light)), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if (!Looks.NAMES[look].equals("mask")) return;
        if (fan != null) dome(state, Fan.dome(fan.open()), pose, out);
        wheel(state, light, pose, out);
        tail(state, light, pose, out);
    }

    private void draw(int look, VoxelModel.@Nullable Warp warp, PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state) {
        // Vlastná žiara: aj v úplnej tme ostane postava čitateľná.
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 8), LightCoordsUtil.sky(light));
        PlayerModel body = getParentModel();
        int overlay = OverlayTexture.pack(0, state.hasRedOverlay);
        VoxelModel model = VoxelModel.get(Looks.model(look));
        if (Looks.model(look).equals(MOTH)) {
            moth(model, pose, out, state);
            return;
        }
        boolean astral = Looks.NAMES[look].startsWith("astral");
        // Astrálne telo nestojí, vznáša sa.
        float float0 = astral ? (7 + Mth.sin(state.ageInTicks * 0.0785F) * 2.4F) * model.cube : 0;
        for (VoxelModel.Part part : model.parts) {
            pose.pushPose();
            body.root().translateAndRotate(pose);
            pose.translate(0, -float0, 0);
            if (model.free) own(model, part, body, state, pose);
            else attach(model, part, body, state, astral, pose);
            if (warp == null) model.submit(part, pose, out, model.cube, light, overlay);
            else model.submit(part, pose, out, model.cube, light, overlay, warp);
            pose.popPose();
        }
    }

    /** Akuma, ktorou Argos letí: telo hráča nevidno, len moru, ktorá máva krídlami a nakláňa sa do smeru letu. */
    private static void moth(VoxelModel model, PoseStack pose, SubmitNodeCollector out, AvatarRenderState state) {
        float t = state.ageInTicks, beat = Mth.sin(t * 0.95F), cube = 1 / 17F;
        pose.pushPose();
        // Letí nižšie než stred obrazu, aby bolo vidieť, kam letí; máva krídlami okolo tela a v zákrute sa kladie nabok.
        pose.translate(Mth.sin(t * 0.11F) * 0.12F, 1.7F - beat * 0.09F, 0);
        pose.mulPose(Axis.ZP.rotation(Visions.bank(state.id) * 1.5F));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.clamp(state.xRot, -70, 70) * 0.7F + 44));
        for (VoxelModel.Part part : model.parts) {
            pose.pushPose();
            pose.translate(part.px() * cube, -part.py() * cube, -part.pz() * cube);
            float side = part.name().equals("wing_r") ? 1 : part.name().equals("wing_l") ? -1 : 0;
            pose.mulPose(Axis.ZP.rotation(side * (0.22F + beat * 0.62F)));
            model.submit(part, pose, out, cube, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Kupola z rebier vejára stojí pred telom, nie v ruke: ruka sa hýbe, štít nie. */
    private void dome(AvatarRenderState state, float open, PoseStack pose, SubmitNodeCollector out) {
        if (open <= 0) return;
        float hit = Visions.hit(state.id, state.ageInTicks), size = (62 + hit * 3) / 48;
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        pose.translate(0, 26 / 48F, -(4 + open * 10) / 48);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(size, size, size);
        Dome.submit(pose, out, open, hit, false);
        pose.popPose();
    }

    /** Pávie koleso za chrbtom: dva rady pier sa roztvoria od stredu do strán. */
    private void wheel(AvatarRenderState state, int light, PoseStack pose, SubmitNodeCollector out) {
        float t = Visions.wheel(state.id), left = Visions.wheelLeft(state.id);
        if (t <= 0 || left <= 0) return;
        VoxelModel m = VoxelModel.get(WHEEL);
        float all = Math.min(1, t / 0.2F) * Math.min(1, left / 0.3F), w = state.ageInTicks * 0.0785F, close = Mth.clamp((left - 0.1F) / 0.7F, 0, 1);
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 12), LightCoordsUtil.sky(light));
        for (VoxelModel.Part part : m.parts) {
            int row = part.name().charAt(1) - '0', i = Integer.parseInt(part.name().substring(3)), n = row == 0 ? 15 : 12;
            float p = (i - (n - 1) / 2F) / ((n - 1) / 2F), u = Dome.back((t - Math.abs(p) * 0.35F - row * 0.15F) / 0.9F) * close * close * (3 - 2 * close);
            float z = -p * (row == 0 ? 1.75F : 1.5F) * u - (p < 0 ? -1 : 1) * Mth.PI * (1 - u) + Mth.sin(w * 1.6F - i * 0.5F) * 0.012F, size = Math.max(0.001F, 0.25F + 0.75F * u) * all;
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            getParentModel().body.translateAndRotate(pose);
            pose.translate(0, 28 / 48F, (19 - (i % 2 == 1 ? -1.5F : 0) - row * 4 + Math.abs(p) * 2) / 48);
            pose.mulPose(Axis.XP.rotation(-0.1F + Mth.sin(w * 1.2F + i) * 0.02F * u));
            pose.mulPose(Axis.ZP.rotation(-z));
            pose.scale(size, size, size);
            m.submit(part, pose, out, 1 / 48F, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /** Kĺzanie: z pása sa za telom roztvorí dlhý páví chvost, perá sa vlnia vo vetre a v zákrute zaostávajú. */
    private void tail(AvatarRenderState state, int light, PoseStack pose, SubmitNodeCollector out) {
        float glide = Visions.glide(state.id, state.ageInTicks);
        if (glide <= 0.01F) return;
        VoxelModel m = VoxelModel.get(WHEEL);
        float t = state.ageInTicks / 20, bank = Visions.bank(state.id);
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 11), LightCoordsUtil.sky(light));
        for (VoxelModel.Part part : m.parts) {
            if (part.name().charAt(0) != 'k') continue;
            int row = part.name().charAt(1) - '0', i = Integer.parseInt(part.name().substring(3)), n = row == 0 ? 15 : 12;
            float p = (i - (n - 1) / 2F) / ((n - 1) / 2F), u = Mth.clamp(Dome.back(Mth.clamp(glide * 1.5F - Math.abs(p) * 0.4F, 0, 1)), 0, 1.1F);
            float wave = Mth.sin(t * 5.2F - Math.abs(p) * 2.2F - row) * 0.045F, spread = p * (row == 0 ? 1.12F : 0.95F) * u - bank * 0.5F * (1 - Math.abs(p) * 0.4F), size = (row == 0 ? 1.72F : 1.5F) * (1 - p * p * 0.16F) * (0.3F + 0.7F * u);
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            getParentModel().body.translateAndRotate(pose);
            pose.translate(0, 30 / 48F, (11 - row * 2 + (i % 2) * 0.8F) / 48);
            // Od pása dozadu a hore, kraje klesajú nižšie ako stred.
            pose.mulPose(Axis.XP.rotation((0.5F + row * 0.1F - p * p * 0.2F + wave) * u + 0.05F));
            pose.mulPose(Axis.ZP.rotation(Mth.PI + spread));
            pose.scale(size, size, size);
            m.submit(part, pose, out, 1 / 48F, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /** Postava s vlastnými proporciami: z hráča berie len uhly kĺbov. */
    private static void own(VoxelModel model, VoxelModel.Part part, PlayerModel body, AvatarRenderState state, PoseStack pose) {
        ModelPart bone = switch (part.bone()) {
            case "head" -> body.head;
            case "right_arm" -> body.rightArm;
            case "left_arm" -> body.leftArm;
            case "right_leg" -> body.rightLeg;
            case "left_leg" -> body.leftLeg;
            default -> null;
        };
        float hip = (model.neck - HIP) * model.cube;
        if (state.isCrouching && bone != body.rightLeg && bone != body.leftLeg) {
            pose.translate(0, hip, 0);
            pose.mulPose(Axis.XP.rotation(body.body.xRot));
            pose.translate(0, -hip, 0);
        }
        pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, -part.pz() * model.cube);
        if (bone != null) {
            pose.mulPose(new Quaternionf().rotationZYX(bone.zRot, bone.yRot, bone.xRot));
            return;
        }
        float breath = Mth.sin(state.ageInTicks * 0.07F);
        switch (part.bone()) {
            case "tail" -> {
                pose.mulPose(Axis.YP.rotation(Mth.sin(state.ageInTicks * 0.1F) * 0.22F));
                pose.mulPose(Axis.XP.rotation(breath * 0.05F));
            }
            case "wing_a", "wing_b" -> wing(pose, part.bone().equals("wing_a"), state.getRenderDataOrDefault(Looks.WINGS, 0F), state.ageInTicks);
            default -> { }
        }
    }

    /** Krídlo z pier: zložené pozdĺž chrbta (open 0) alebo roztiahnuté a mávajúce (open 1). */
    public static void wing(PoseStack pose, boolean left, float open, float time) {
        float beat = Mth.sin(time * 0.38F), out = Mth.lerp(open, 0.45F + 0.03F * Mth.sin(time * 0.07F), 1.1F + 0.5F * beat);
        pose.mulPose(Axis.XP.rotation(Mth.lerp(open, 0.3F, 0.1F)));
        pose.mulPose(Axis.ZP.rotation(left ? out : -out));
    }

    private static void attach(VoxelModel model, VoxelModel.Part part, PlayerModel body, AvatarRenderState state, boolean astral, PoseStack pose) {
        ModelPart bone = switch (part.bone()) {
            case "head" -> body.head;
            case "right_arm" -> body.rightArm;
            case "left_arm" -> body.leftArm;
            case "right_leg" -> body.rightLeg;
            case "left_leg" -> body.leftLeg;
            default -> body.body;
        };
        bone.translateAndRotate(pose);
        if (bone != body.body || part.bone().equals("body")) return;
        switch (part.bone()) {
            case "cape", "skirt_r", "skirt_l", "ribbon_r", "ribbon_l" -> {
                Cloth.hang(model, part, body, state, astral, pose);
                return;
            }
            default -> { }
        }
        // Voľné diely visia na trupe (kĺb trupu je krk).
        pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, -part.pz() * model.cube);
        float wind = Mth.sin(state.ageInTicks * 0.055F + part.px()) * 0.025F, lean = Math.max(0, state.capeLean) * Mth.DEG_TO_RAD, rise = state.capeFlap * Mth.DEG_TO_RAD, t = state.ageInTicks / 20;
        switch (part.bone()) {
            // Rúcho bez nôh: dolná časť sa hýbe vcelku ako zvon, len jemne za krokom.
            case "robe" -> {
                float step = body.rightLeg.xRot * 0.1F;
                pose.mulPose(Axis.XP.rotation(state.isPassenger ? -0.9F : lean * 0.3F + rise * 0.15F + wind * 0.6F + Math.abs(step) * 0.6F - (state.isCrouching ? body.body.xRot : 0)));
                pose.mulPose(Axis.ZP.rotation(step * 0.7F + state.capeLean2 * 0.2F * Mth.DEG_TO_RAD));
            }
            // Hvezdárov prstenec sa točí ako ciferník, prstenec hmloviny obieha okolo tela.
            case "halo" -> {
                if (part.pz() == -10) pose.mulPose(Axis.ZP.rotation(-t * 0.22F));
                else {
                    pose.translate(0, -Mth.sin(t * 2.04F) * 2 * model.cube, 0);
                    pose.mulPose(Axis.YP.rotation(-t * 0.5F));
                }
            }
            case "mantle" -> {
                pose.mulPose(Axis.ZP.rotation(body.rightArm.zRot * 0.7F));
                pose.mulPose(Axis.XP.rotation(Mth.clamp(body.rightArm.xRot * 0.45F, -0.9F, 0.6F) + wind));
            }
            default -> {
            }
        }
    }

    /** Ruka z prvej osoby; pose je pripravená tak ako pre obyčajnú ruku hráča. */
    public static void arm(PoseStack pose, SubmitNodeCollector out, int light, int look, HumanoidArm arm) {
        VoxelModel model = VoxelModel.get(Looks.model(look));
        boolean right = arm == HumanoidArm.RIGHT;
        for (VoxelModel.Part part : model.parts) {
            if (!part.bone().equals(right ? "right_arm" : "left_arm")) continue;
            pose.pushPose();
            if (model.free) pose.translate(right ? -0.3125F : 0.3125F, 0.125F, 0);
            else pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, 0);
            pose.mulPose(Axis.ZP.rotation(right ? 0.1F : -0.1F));
            model.submit(part, pose, out, model.cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

}

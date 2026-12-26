package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import sk.realms.elite.reign.client.Visions;

/**
 * Látka z článkov: plášť, sukne a stuhy sa vlnia od tela ku koncu, každý článok o niečo neskôr ako ten pred ním. Uhly sú v osiach
 * modelu z tools/art (y hore, tvár do +z), preto sa pri kreslení y a z obracajú.
 */
final class Cloth {
    private Cloth() {
    }

    /** Presunie {@code pose} z krku do kĺbu článku a natočí ho so všetkými článkami pred ním. */
    static void hang(VoxelModel model, VoxelModel.Part part, PlayerModel body, AvatarRenderState state, boolean astral, PoseStack pose) {
        float x = 0, y = model.neck, z = 0;
        for (int i = 0; i <= part.seg(); i++) {
            VoxelModel.Part p = i == part.seg() ? part : model.link(part.bone(), i);
            pose.translate((p.px() - x) * model.cube, (y - p.py()) * model.cube, (z - p.pz()) * model.cube);
            x = p.px();
            y = p.py();
            z = p.pz();
            turn(part.bone(), i, body, state, astral, pose);
        }
    }

    private static void turn(PoseStack pose, float x, float y, float z) {
        pose.mulPose(Axis.XP.rotation(x));
        if (y != 0) pose.mulPose(Axis.YP.rotation(-y));
        pose.mulPose(Axis.ZP.rotation(-z));
    }

    private static void turn(String bone, int i, PlayerModel body, AvatarRenderState state, boolean astral, PoseStack pose) {
        float t = state.ageInTicks / 20, w = t * 1.57F, side = bone.endsWith("_r") ? -1 : 1;
        float lean = Mth.clamp(state.capeLean, 0, 80) * Mth.DEG_TO_RAD, rise = Mth.clamp(state.capeFlap, -10, 60) * Mth.DEG_TO_RAD, glide = Visions.glide(state.id, state.ageInTicks), bow = state.isCrouching ? body.body.xRot : 0;
        // Ako rýchlo ide: astrálne telo nekráča, preto sa mu látka pri pohybe len odkloní dozadu.
        float go = Math.min(1, state.walkAnimationSpeed * 1.3F);
        switch (bone) {
            case "cape" -> {
                if (astral) {
                    turn(pose, 0.02F + Mth.sin(w - i * 0.7F) * (0.02F + i * 0.012F) + go * (i > 0 ? 0.09F : 0.2F) + rise * (i > 0 ? 0.05F : 0.2F), 0, Mth.sin(w * 0.7F - i * 0.6F) * 0.012F);
                    return;
                }
                float wind = Visions.gust(state.id, state.ageInTicks), step = state.walkAnimationPos * 0.66F;
                float wave = Mth.lerp(go, Mth.sin(w - i * 0.75F), Mth.sin(step - i * 0.75F)) * (0.012F + i * 0.009F) * (1 + glide * 1.5F + go);
                float x = 0.015F + wave + lean * (i > 0 ? 0.1F : 0.42F) + rise * (i > 0 ? 0.07F : 0.3F) + wind * (i > 0 ? 0.1F : 0.16F) + (i > 0 ? 0 : bow * 0.6F);
                // Pri kĺzaní sa plášť vypne za telom ako krídla.
                turn(pose, Mth.lerp(glide, x, (i > 0 ? 0.03F : 0.34F) + Mth.sin(t * 7 - i * 0.9F) * (0.02F + i * 0.014F)), 0, Mth.sin(w * 0.7F - i * 0.5F) * 0.008F + (i > 0 ? 0 : -state.capeLean2 * 0.4F * Mth.DEG_TO_RAD));
                if (i == 0 && glide > 0) pose.scale(1 + glide * 0.75F, 1, 1);
            }
            case "skirt_r", "skirt_l" -> {
                if (astral) {
                    turn(pose, (i > 0 ? 0.02F : 0.06F) + Mth.sin(w * 1.1F - i * 0.8F + side * 0.4F) * (0.03F + i * 0.02F) + go * (i > 0 ? 0.1F : 0.16F) - (i > 0 ? 0 : bow), 0, side * ((i > 0 ? 0.012F : 0.03F) + Mth.sin(w - i * 0.7F) * 0.018F));
                    return;
                }
                float leg = (side < 0 ? body.rightLeg : body.leftLeg).xRot;
                // V sede leží sukňa na nohách a ohne sa v kolene.
                if (state.isPassenger) turn(pose, i == 0 ? leg * 0.96F : i == 1 ? 0 : 1.2F, 0, 0);
                else turn(pose, i > 0 ? Mth.sin(w * 1.2F - i * 0.7F) * 0.02F + Math.max(0, leg) * 0.12F + glide * 0.05F : leg * 0.5F - bow, 0, i > 0 ? 0 : side * (0.02F + Math.abs(leg) * 0.05F));
            }
            case "ribbon_r", "ribbon_l" -> turn(pose, Mth.sin(w * 1.15F - i * 0.85F + side) * (0.06F + i * 0.03F) + go * (i > 0 ? 0.08F : 0.4F), Mth.sin(w * 0.8F - i * 0.7F) * 0.06F - side * go * 0.3F, side * Mth.sin(w - i * 0.8F) * (0.05F + i * 0.035F));
            default -> { }
        }
    }
}

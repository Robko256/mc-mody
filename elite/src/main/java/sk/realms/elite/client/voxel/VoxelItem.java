package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Predmet z drobných kociek (palica): v položke items/*.json typ realms_elite:voxel, voxel = názov modelu, size = kociek na bod. */
public final class VoxelItem implements NoDataSpecialModelRenderer {
    private final Identifier model;
    private final float cube;
    private final boolean spin;

    private VoxelItem(Identifier model, float size, boolean spin) {
        this.model = model;
        this.spin = spin;
        this.cube = 1 / (16 * size);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, int overlay, boolean foil, int outline) {
        VoxelModel m = VoxelModel.get(model);
        pose.pushPose();
        // Kocky majú y nahor, vrcholy sú v osiach hráča (y nadol), preto pol otáčky okolo x.
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        if (model.equals(Fan.MODEL)) {
            Fan.submit(pose, out, cube, Fan.mine(), light, overlay);
            pose.popPose();
            return;
        }
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            pose.translate(part.px() * cube, -part.py() * cube, -part.pz() * cube);
            if (spin) turn(part.name(), pose);
            m.submit(part, pose, out, cube, light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Prstence Astrolábu: vonkajší drží rúčka, vnútorné sa otáčajú každý okolo svojej osi. */
    private static final float[][] TILT = {{0, 0, 0}, {1.05F, 0.3F, 0.35F}, {0.35F, 1.15F, -0.5F}, {1.35F, -0.5F, 0.75F}, {-0.7F, 0.6F, -1.1F}};

    private static void turn(String part, PoseStack pose) {
        float t = net.minecraft.util.Util.getMillis() % 3_600_000L / 1000F;
        if (part.equals("crystal")) pose.mulPose(com.mojang.math.Axis.YP.rotation(t * 0.9F));
        if (!part.startsWith("ring")) return;
        float[] k = TILT[part.charAt(4) - '0'];
        pose.mulPose(com.mojang.math.Axis.YP.rotation(k[1] + t * k[2]));
        pose.mulPose(com.mojang.math.Axis.XP.rotation(k[0] + t * k[2] * 0.6F));
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0, 0, 0));
        output.accept(new Vector3f(1, 1.55F, 1));
    }

    public record Unbaked(Identifier voxel, float size, boolean spin) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC.fieldOf("voxel").forGetter(Unbaked::voxel),
                Codec.FLOAT.optionalFieldOf("size", 4F).forGetter(Unbaked::size), Codec.BOOL.optionalFieldOf("spin", false).forGetter(Unbaked::spin)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() { return CODEC; }

        @Override
        public VoxelItem bake(SpecialModelRenderer.BakingContext context) { return new VoxelItem(voxel, size, spin); }
    }
}

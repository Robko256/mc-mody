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

    private VoxelItem(Identifier model, float size) {
        this.model = model;
        this.cube = 1 / (16 * size);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, int overlay, boolean foil, int outline) {
        VoxelModel m = VoxelModel.get(model);
        pose.pushPose();
        // Kocky majú y nahor, vrcholy sú v osiach hráča (y nadol), preto pol otáčky okolo x.
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, cube, light, overlay);
        pose.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0, 0, 0));
        output.accept(new Vector3f(1, 1.55F, 1));
    }

    public record Unbaked(Identifier voxel, float size) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC.fieldOf("voxel").forGetter(Unbaked::voxel),
                Codec.FLOAT.optionalFieldOf("size", 4F).forGetter(Unbaked::size)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() { return CODEC; }

        @Override
        public VoxelItem bake(SpecialModelRenderer.BakingContext context) { return new VoxelItem(voxel, size); }
    }
}

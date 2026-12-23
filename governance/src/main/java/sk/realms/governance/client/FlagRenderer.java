package sk.realms.governance.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.content.FlagBlockEntity;
import sk.realms.governance.core.Flag;

/** Vlajka na stožiari: vlní sa podľa herného času, farby počíta {@link Flag#pixel}. Bez štátu je stožiar prázdny. */
public class FlagRenderer implements BlockEntityRenderer<FlagBlockEntity, FlagRenderer.State> {
    /** Rozmer vlajky v blokoch a miesto na stožiari (tools/art/gov_models.py). */
    private static final float WIDTH = 1.5F, HEIGHT = 1.0F, TOP = 29F / 16F, POLE = 1F / 16F;

    public FlagRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends BlockEntityRenderState {
        float angle, time;
        @Nullable Flag flag;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public AABB getRenderBoundingBox(FlagBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1.6, 1, 1.6); }

    @Override
    public void extractRenderState(FlagBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.angle = -be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        state.time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() + be.getBlockPos().asLong() % 40) % 24000 + partialTicks;
        state.flag = Flag.parse(be.code());
    }

    /** Vychýlenie látky; pri stožiari sa nehýbe. */
    private static float wave(float x, float time) { return (float) Math.sin(x * 0.28 - time * 0.13) * 0.09F * x / Flag.W; }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (state.flag == null) return;
        Flag flag = state.flag;
        float time = state.time, w = WIDTH / Flag.W, h = HEIGHT / Flag.H;
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        out.submitCustomGeometry(pose, RenderTypes.textBackground(), (p, buffer) -> {
            for (int x = 0; x < Flag.W; x++) {
                float x0 = POLE + x * w, x1 = x0 + w, z0 = wave(x, time), z1 = wave(x + 1, time);
                float shade = Math.max(0.72F, Math.min(1F, 0.9F + (z1 - z0) * 7F));
                // Zvislé pásy rovnakej farby sa kreslia naraz.
                for (int y = 0; y < Flag.H; ) {
                    int rgb = flag.pixel(x, y), end = y + 1;
                    while (end < Flag.H && flag.pixel(x, end) == rgb) end++;
                    float y0 = TOP - y * h, y1 = TOP - end * h;
                    int front = tint(rgb, shade), back = tint(rgb, 1.62F - shade);
                    buffer.addVertex(p, x0, y0, z0).setColor(front).setLight(light);
                    buffer.addVertex(p, x0, y1, z0).setColor(front).setLight(light);
                    buffer.addVertex(p, x1, y1, z1).setColor(front).setLight(light);
                    buffer.addVertex(p, x1, y0, z1).setColor(front).setLight(light);
                    buffer.addVertex(p, x1, y0, z1 - 0.004F).setColor(back).setLight(light);
                    buffer.addVertex(p, x1, y1, z1 - 0.004F).setColor(back).setLight(light);
                    buffer.addVertex(p, x0, y1, z0 - 0.004F).setColor(back).setLight(light);
                    buffer.addVertex(p, x0, y0, z0 - 0.004F).setColor(back).setLight(light);
                    y = end;
                }
            }
        });
        pose.popPose();
    }

    private static int tint(int rgb, float shade) {
        float s = Math.max(0.6F, Math.min(1F, shade));
        return 0xFF000000 | (int) ((rgb >> 16 & 255) * s) << 16 | (int) ((rgb >> 8 & 255) * s) << 8 | (int) ((rgb & 255) * s);
    }
}

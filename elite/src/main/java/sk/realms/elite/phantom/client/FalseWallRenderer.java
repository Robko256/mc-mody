package sk.realms.elite.phantom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.phantom.FalseWall;

/** Falošná stena. Oklamaný vidí bloky; Prízrak ich vidí len chvíľu, potom mu ostane strieborný obrys, aby vedel, kadiaľ prejsť. */
final class FalseWallRenderer extends EntityRenderer<FalseWall, FalseWallRenderer.State> {
    private static final int SHOWN = 50;

    static final class State extends EntityRenderState {
        final List<MovingBlockRenderState> cells = new ArrayList<>();
        /** Hrany obrysu: x, y, z, x, y, z voči entite. */
        final List<float[]> edges = new ArrayList<>();
        float glow;
    }

    FalseWallRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    protected AABB getBoundingBoxForCulling(FalseWall w) { return w.getBoundingBox().inflate(4, 5, 4); }

    @Override
    public void extractRenderState(FalseWall w, State s, float partial) {
        super.extractRenderState(w, s, partial);
        s.cells.clear();
        s.edges.clear();
        Minecraft mc = Minecraft.getInstance();
        boolean mine = !PhantomClient.stranger && mc.player != null && mc.player.getId() == w.owner();
        float age = w.tickCount + partial;
        s.glow = mine ? Math.clamp((age - SHOWN) / 10, 0, 1) * (0.75F + 0.25F * (float) Math.sin(age * 0.12)) : 0;
        boolean blocks = !mine || age < SHOWN;
        ClientLevel level = (ClientLevel) w.level();
        boolean x = w.alongX();
        for (int side = -FalseWall.HALF; side <= FalseWall.HALF; side++) for (int y = 0; y < FalseWall.HIGH; y++) {
            if (!w.has(side, y)) continue;
            if (blocks) {
                BlockPos at = w.cell(side, y);
                MovingBlockRenderState b = new MovingBlockRenderState();
                b.randomSeedPos = b.blockPos = at;
                b.blockState = w.block();
                b.biome = level.getBiome(at);
                b.cardinalLighting = level.cardinalLighting();
                b.lightEngine = level.getLightEngine();
                s.cells.add(b);
            } else {
                float a = side - 0.5F, c = side + 0.5F;
                if (!w.has(side - 1, y)) edge(s, x, a, y, a, y + 1);
                if (!w.has(side + 1, y)) edge(s, x, c, y, c, y + 1);
                if (!w.has(side, y - 1)) edge(s, x, a, y, c, y);
                if (!w.has(side, y + 1)) edge(s, x, a, y + 1, c, y + 1);
            }
        }
    }

    private static void edge(State s, boolean x, float a, float y0, float b, float y1) { s.edges.add(x ? new float[]{a, y0, 0, b, y1, 0} : new float[]{0, y0, a, 0, y1, b}); }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        BlockPos base = BlockPos.containing(s.x, s.y, s.z);
        for (MovingBlockRenderState b : s.cells) {
            pose.pushPose();
            BlockPos d = b.blockPos.subtract(base);
            pose.translate(d.getX() - 0.5, d.getY(), d.getZ() - 0.5);
            out.submitMovingBlock(pose, b);
            pose.popPose();
        }
        if (s.edges.isEmpty() || s.glow <= 0) return;
        int core = (int) (230 * s.glow) << 24 | 0xE6E2EC, soft = (int) (70 * s.glow) << 24 | 0xA9A4B4;
        out.submitCustomGeometry(pose, RenderTypes.lightning(), (at, buffer) -> {
            for (float[] e : s.edges) {
                strip(at, buffer, e, 0.025F, core);
                strip(at, buffer, e, 0.11F, soft);
            }
        });
    }

    /** Hranol okolo hrany, z oboch strán viditeľný. */
    private static void strip(PoseStack.Pose at, VertexConsumer out, float[] e, float r, int color) {
        float x0 = Math.min(e[0], e[3]) - r, y0 = Math.min(e[1], e[4]) - r, z0 = Math.min(e[2], e[5]) - r, x1 = Math.max(e[0], e[3]) + r, y1 = Math.max(e[1], e[4]) + r, z1 = Math.max(e[2], e[5]) + r;
        float[][] quads = {{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1}, {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, {x1, y0, z0, x1, y0, z1, x0, y0, z1, x0, y0, z0}};
        for (float[] q : quads) for (int i = 0; i < 4; i++) out.addVertex(at, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(color);
    }
}

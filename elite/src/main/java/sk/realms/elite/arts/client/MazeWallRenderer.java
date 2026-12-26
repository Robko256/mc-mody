package sk.realms.elite.arts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import sk.realms.elite.arts.MazeWall;

/** Múr bludiska: tmavé dosky s medenou hlavou a tyrkysovou čiarou. Vyrastie zo zeme a nakoniec sa zlomí v strede a padne. */
final class MazeWallRenderer extends EntityRenderer<MazeWall, MazeWallRenderer.State> {
    static final int STONE = 0x35454F, EDGE = 0x22303A, COPPER = 0xB97A4E, TEAL = 0x5CE0D8;

    static final class State extends EntityRenderState {
        float up, down;
        boolean x;
        int seed;
    }

    MazeWallRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(MazeWall w, State s, float partial) {
        super.extractRenderState(w, s, partial);
        s.up = w.grown(partial);
        s.down = w.down(partial);
        s.x = w.alongX();
        s.seed = w.getId();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.up <= 0) return;
        Boxes b = new Boxes();
        b.light = s.lightCoords;
        Matrix4f m = new Matrix4f().rotateY(s.x ? 0 : (float) Math.PI / 2).translate(0, (s.up - 1) * (MazeWall.HIGH + 0.1F), 0);
        float fall = s.down * s.down;
        for (int half = 0; half < 2; half++) {
            // Pri páde sa horná polovica zlomí jedným smerom, dolná sa zosunie druhým.
            Matrix4f p = new Matrix4f(m).translate(0, half * 1.5F - fall * half * 0.9F, 0).rotateX((half == 0 ? -0.35F : 1.5F) * fall * (s.seed % 2 == 0 ? 1 : -1));
            float t = MazeWall.THICK / 2, l = MazeWall.LONG / 2;
            for (int i = 0; i < 2; i++) {
                float a = -l + i * l, off = (s.seed * 31 + half * 7 + i * 13) % 3 * 0.02F;
                b.box(p, a + 0.02F, 0.02F, -t + off, a + l - 0.02F, 1.48F, t - off, (i + half) % 2 == 0 ? STONE : 0x3C4E59);
            }
            b.box(p, -l, 0, -t + 0.08F, l, 1.5F, t - 0.08F, EDGE);
            if (half == 1) {
                b.box(p, -l, 1.5F, -t - 0.05F, l, 1.62F, t + 0.05F, COPPER);
                b.box(p, -l, 0.95F, -t - 0.015F, l, 1.01F, t + 0.015F, TEAL);
            }
        }
        b.draw(pose, out);
        super.submit(s, pose, out, camera);
    }
}

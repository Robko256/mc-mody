package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.content.CasinoEntity;

/** Čo sa v kasíne hýbe: valce a páka automatu, ruletové koleso s guľôčkou a obrie koleso. Miery sedia s {@code tools/art/kasino/kusy.js}. */
public class CasinoRenderer implements BlockEntityRenderer<CasinoEntity, CasinoRenderer.State> {
    /** Mierka automatu a valec v nej (1/16 bloku): polomer, stred a šírka. */
    private static final float SX = .68F / 16, SZ = .8F / 16, R = 6, CY = 27.8F, CZ = -.9F;
    private static final int FULL = 0xF000F0, FACES = 12, TURNS = 5;
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/quartz_block_bottom.png");

    private final ItemModelResolver items;

    public CasinoRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    public static class State extends BlockEntityRenderState {
        CasinoBlock.@Nullable Piece piece;
        float yaw, t, clock;
        int result;
        boolean won;
        Identifier strip = WHITE;
        @Nullable ItemStackRenderState rotor;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CasinoEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        s.piece = null;
        Level level = be.getLevel();
        if (level == null || !(be.getBlockState().getBlock() instanceof CasinoBlock b)) return;
        s.piece = b.piece;
        s.yaw = switch (be.getBlockState().getValue(CasinoBlock.FACING)) { case EAST -> 90; case NORTH -> 180; case WEST -> 270; default -> 0; };
        s.clock = level.getGameTime() % 72_000 + partial;
        s.t = be.start < 0 ? 100_000 : level.getGameTime() - be.start + partial;
        s.result = be.result;
        s.won = be.start >= 0 && be.won();
        s.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().above());
        if (b.piece.slots()) s.strip = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/block/casino/reel_" + b.piece.name().toLowerCase(java.util.Locale.ROOT) + ".png");
        else {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, b.piece == CasinoBlock.Piece.WHEEL ? "casino_wheel_rotor" : "casino_roulette_rotor"));
            s.rotor = new ItemStackRenderState();
            items.updateForTopItem(s.rotor, stack, ItemDisplayContext.NONE, level, null, 0);
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.piece == null) return;
        pose.pushPose();
        pose.translate(.5F, 0, .5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.yaw));
        if (s.piece.slots()) slots(s, pose, out);
        else wheel(s, pose, out);
        pose.popPose();
    }

    // ---------------------------------------------------------------- automat

    private static void slots(State s, PoseStack pose, SubmitNodeCollector out) {
        pose.scale(SX, SX, SZ);
        float[] at = new float[3];
        for (int i = 0; i < 3; i++) {
            int r = i == 0 ? s.result % 6 : i == 1 ? s.result / 6 % 6 : s.result / 36, stop = CasinoEntity.STOPS[i];
            float after = s.t - stop;
            // Po zastavení valec ešte raz pružne poskočí.
            at[i] = after < 0 ? r + after * .55F : r + (after < 10 ? Mth.sin(after * .9F) * .22F * (1 - after / 10) : 0);
        }
        float done = s.t - CasinoEntity.STOPS[2];
        boolean flash = s.won && done > 0 && done < 70 && (int) (done / 5) % 2 == 0;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(s.strip), (p, v) -> {
            for (int i = 0; i < 3; i++) drum(p, v, -5.3F + i * 5.3F, at[i], flash);
        });
        float pull = s.t < 16 ? Mth.sin(s.t / 16 * Mth.PI) : 0;
        pose.translate(12.6F, 24, 0);
        pose.mulPose(Axis.XP.rotationDegrees(pull * 78));
        int light = s.lightCoords;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, v) -> {
            box(p, v, -.7F, 0, -.7F, .7F, 13, .7F, 0xFFC9C6D2, light);
            box(p, v, -1.9F, 12.4F, -1.9F, 1.9F, 16.2F, 1.9F, 0xFFD8202E, light);
            box(p, v, -1.4F, 16.2F, -1.4F, 1.4F, 16.8F, 1.4F, 0xFFF4584A, light);
        });
    }

    /** Dvanásťboký valec, na každej strane jeden obrázok; vidno len prednú polovicu. */
    private static void drum(PoseStack.Pose p, VertexConsumer v, float x, float at, boolean flash) {
        float step = Mth.TWO_PI / FACES, half = R * (float) Math.tan(step / 2);
        int first = Mth.floor(at) - 3;
        for (int k = first; k <= first + 7; k++) {
            float a = (at - k) * step, cos = Mth.cos(a), sin = Mth.sin(a);
            if (cos < .05F) continue;
            int sym = Math.floorMod(k, 6), c = (int) (255 * Mth.clamp(.35F + .65F * cos, 0, 1)), color = flash && Math.abs(at - k) < .4F ? 0xFFFFE070 : 0xFF000000 | c << 16 | c << 8 | c;
            float y = R * sin, z = R * cos, uy = half * cos, uz = -half * sin, v0 = sym / 6F, v1 = (sym + 1) / 6F;
            corner(p, v, x - 2.35F, CY + y - uy, CZ + z - uz, 0, v1, color, sin, cos);
            corner(p, v, x + 2.35F, CY + y - uy, CZ + z - uz, 1, v1, color, sin, cos);
            corner(p, v, x + 2.35F, CY + y + uy, CZ + z + uz, 1, v0, color, sin, cos);
            corner(p, v, x - 2.35F, CY + y + uy, CZ + z + uz, 0, v0, color, sin, cos);
        }
    }

    private static void corner(PoseStack.Pose p, VertexConsumer v, float x, float y, float z, float u, float w, int color, float ny, float nz) {
        v.addVertex(p, x, y, z).setColor(color).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, ny, nz);
    }

    // ---------------------------------------------------------------- koleso

    private static void wheel(State s, PoseStack pose, SubmitNodeCollector out) {
        boolean big = s.piece == CasinoBlock.Piece.WHEEL;
        if (!big) pose.translate(-24 / 16F, 16.96F / 16, .5F);
        float size = big ? 36 : 11.2F, high = big ? 1 : .32F;
        // Koleso sa stále pomaly točí; po roztočení spraví päť otáčok navyše a dobehne.
        float u = Mth.clamp(s.t / 130, 0, 1), spin = s.clock * (big ? .35F : .8F) + TURNS * 360 * (1 - (1 - u) * (1 - u) * (1 - u));
        pose.mulPose(Axis.YP.rotationDegrees(spin % 360));
        if (s.rotor != null) {
            pose.pushPose();
            pose.translate(0, .5F, 0);
            s.rotor.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        int slot = 0;
        for (int i = 0; i < Odds.WHEEL.length; i++) if (Odds.WHEEL[i] == s.result) slot = i;
        // Guľôčka beží proti kolesu po okraji, potom spadne dnu a dvakrát poskočí.
        float b = Mth.clamp(s.t / CasinoEntity.BALL, 0, 1), fall = Mth.clamp((b - .62F) / .38F, 0, 1), left = (1 - b) * (1 - b) * 2_600;
        float r = size * Mth.lerp(fall * fall * (3 - 2 * fall), 1.06F, .72F), hop = fall > 0 && fall < 1 ? Math.abs(Mth.sin(fall * Mth.PI * 3)) * (1 - fall) * 4 * high : 0;
        pose.mulPose(Axis.YP.rotationDegrees((slot + .5F) / 37 * 360 - left % 360));
        float y = size * Mth.lerp(fall, .26F, .245F) * (big ? .95F : .85F) + hop, q = size * .045F;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, v) -> {
            float k = 1 / 16F, h = q * .62F;
            box(p, v, (r - q) * k, y * k, -h * k, (r + q) * k, (y + 2 * h) * k, h * k, 0xFFFFFFFF, FULL);
            box(p, v, (r - h) * k, y * k, -q * k, (r + h) * k, (y + 2 * h) * k, q * k, 0xFFFFFFFF, FULL);
            box(p, v, (r - h) * k, (y - .38F * h) * k, -h * k, (r + h) * k, (y + 2.38F * h) * k, h * k, 0xFFFFFFFF, FULL);
        });
    }

    private static void box(PoseStack.Pose p, VertexConsumer v, float x0, float y0, float z0, float x1, float y1, float z1, int c, int light) {
        face(p, v, c, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(p, v, c, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(p, v, c, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(p, v, c, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(p, v, c, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(p, v, c, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void face(PoseStack.Pose p, VertexConsumer v, int color, int light, float nx, float ny, float nz, float... q) {
        for (int i = 0; i < 4; i++) v.addVertex(p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(color).setUv(.2F + (i == 1 || i == 2 ? .1F : 0), .2F + (i > 1 ? .1F : 0)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(CasinoEntity be) { return new AABB(be.getBlockPos()).inflate(3.5); }
}

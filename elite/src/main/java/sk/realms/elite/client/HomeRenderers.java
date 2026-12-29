package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.home.LiftCar;
import sk.realms.elite.home.MotorBlock;
import sk.realms.elite.home.MotorEntity;

/** Čo sa v dome Argosa hýbe: krídla brány, okno z ôsmich lupeňov, dvere výťahu a kabína na lane. */
public final class HomeRenderers {
    private static final Identifier PLAIN = id("plain"), DOOR = id("lift_door"), WINDOW = id("window");
    private static final int IRON = 0xFF2C2C36, GOLD = 0xFFC49A50, WOOD = 0xFF33292D, LINING = 0xFF26262F, LAMP = 0xFFEAF0FF, VIOLET = 0xFF8A6AB0;

    private HomeRenderers() { }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/home/" + name + ".png"); }

    // ------------------------------------------------------------------ kreslenie

    private static void vertex(PoseStack.Pose at, VertexConsumer b, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
        b.addVertex(at, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
    }

    /** Kváder v blokoch; {@code (u0,v0)–(u1,v1)} je výrez textúry na prednej aj zadnej stene, ostatné steny berú jej okraj. */
    private static void box(PoseStack.Pose at, VertexConsumer b, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light, float u0, float v0, float u1, float v1) {
        vertex(at, b, x0, y0, z1, u0, v1, color, light, 0, 0, 1);
        vertex(at, b, x1, y0, z1, u1, v1, color, light, 0, 0, 1);
        vertex(at, b, x1, y1, z1, u1, v0, color, light, 0, 0, 1);
        vertex(at, b, x0, y1, z1, u0, v0, color, light, 0, 0, 1);
        vertex(at, b, x1, y0, z0, u1, v1, color, light, 0, 0, -1);
        vertex(at, b, x0, y0, z0, u0, v1, color, light, 0, 0, -1);
        vertex(at, b, x0, y1, z0, u0, v0, color, light, 0, 0, -1);
        vertex(at, b, x1, y1, z0, u1, v0, color, light, 0, 0, -1);
        float e = u0 + (u1 - u0) * 0.02F, f = v0 + (v1 - v0) * 0.02F;
        for (int s = 0; s < 2; s++) {
            float x = s == 0 ? x0 : x1, a = s == 0 ? z0 : z1, c = s == 0 ? z1 : z0, n = s == 0 ? -1 : 1;
            vertex(at, b, x, y0, a, e, f, color, light, n, 0, 0);
            vertex(at, b, x, y0, c, e, f, color, light, n, 0, 0);
            vertex(at, b, x, y1, c, e, f, color, light, n, 0, 0);
            vertex(at, b, x, y1, a, e, f, color, light, n, 0, 0);
            float y = s == 0 ? y0 : y1;
            vertex(at, b, x0, y, c, e, f, color, light, 0, n, 0);
            vertex(at, b, x0, y, a, e, f, color, light, 0, n, 0);
            vertex(at, b, x1, y, a, e, f, color, light, 0, n, 0);
            vertex(at, b, x1, y, c, e, f, color, light, 0, n, 0);
        }
    }

    private static void box(PoseStack.Pose at, VertexConsumer b, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) { box(at, b, x0, y0, z0, x1, y1, z1, color, light, 0.1F, 0.1F, 0.9F, 0.9F); }

    private static void bar(PoseStack.Pose at, VertexConsumer b, float x, float y, float w, float h, float d, int color, int light) { box(at, b, x - w / 2, y - h / 2, -d / 2, x + w / 2, y + h / 2, d / 2, color, light); }

    /** Pomalý rozbeh aj dobeh. */
    private static float ease(float t) { return t * t * (3 - 2 * t); }

    // ------------------------------------------------------------------ brána, okno a dvere

    public static final class State extends BlockEntityRenderState {
        MotorBlock.Kind kind = MotorBlock.Kind.LIFT;
        float turn, open;
        double lift;
        int shine;
    }

    public static final class Motor implements BlockEntityRenderer<MotorEntity, State> {
        @Override
        public State createRenderState() { return new State(); }

        @Override
        public void extractRenderState(MotorEntity e, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
            BlockEntityRenderer.super.extractRenderState(e, s, partial, camera, breaking);
            s.kind = e.kind();
            Direction f = e.getBlockState().getValue(MotorBlock.FACING);
            s.turn = -f.toYRot();
            s.open = ease(e.shift(partial));
        }

        @Override
        public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
            if (s.kind == MotorBlock.Kind.LIFT) return;
            pose.pushPose();
            pose.translate(0.5F, s.kind == MotorBlock.Kind.WINDOW ? 0.5F : 0, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(s.turn));
            switch (s.kind) {
                case GATE -> gate(s, pose, out);
                case LIFT_DOOR -> doors(s, pose, out);
                default -> window(s, pose, out);
            }
            pose.popPose();
        }

        /** Dve kované krídla so zlatými hrotmi, v strede každého pávie oko. */
        private static void gate(State s, PoseStack pose, SubmitNodeCollector out) {
            for (int side = 1; side >= -1; side -= 2) {
                int q = side;
                pose.pushPose();
                pose.translate(side * 3.5F, 0, 0);
                pose.mulPose(Axis.YP.rotation(side * s.open * 1.45F));
                out.submitCustomGeometry(pose, RenderTypes.entityCutout(PLAIN), (at, b) -> {
                    int l = s.lightCoords;
                    float w = 3.48F;
                    for (int i = 0; i < 8; i++) {
                        float x = 0.19F + i * (w - 0.38F) / 7, h = 4.06F + 1.44F * (float) Math.pow(i / 7.0, 1.6), t = i % 7 == 0 ? 0.28F : 0.15F;
                        bar(at, b, -q * x, h / 2, t, h, t, IRON, l);
                        bar(at, b, -q * x, h + 0.13F, 0.22F, 0.1F, 0.22F, GOLD, l);
                        bar(at, b, -q * x, h + 0.3F, 0.12F, 0.26F, 0.12F, GOLD, l);
                    }
                    for (float y : new float[] {0.44F, 2.19F, 3.81F}) bar(at, b, -q * w / 2, y, w, 0.22F, 0.24F, IRON, l);
                    for (float y : new float[] {0.6F, 2.35F, 3.97F}) bar(at, b, -q * w / 2, y, w - 0.3F, 0.05F, 0.27F, GOLD, l);
                });
                // Vejár piatich pier pri strede brány.
                for (int k = 0; k < 5; k++) {
                    float a = -0.9F + k * 0.45F;
                    int n = k;
                    pose.pushPose();
                    pose.translate(-side * (3.3F - Mth.cos(a) * 0.82F), 3 + Mth.sin(a) * 0.82F, 0);
                    pose.mulPose(Axis.ZP.rotation(side * (Mth.HALF_PI - a)));
                    out.submitCustomGeometry(pose, RenderTypes.entityCutout(PLAIN), (at, b) -> {
                        bar(at, b, 0, 0, 0.24F, 0.9F, 0.18F, GOLD, s.lightCoords);
                        bar(at, b, 0, 0.18F, 0.15F, 0.3F, 0.23F, n == 2 ? 0xFF3F6CFF : 0xFF22409A, n == 2 ? LightCoordsUtil.FULL_BRIGHT : s.lightCoords);
                    });
                    pose.popPose();
                }
                pose.popPose();
            }
        }

        /** Dve polovice jedného obrazu sa rozídu do stien. */
        private static void doors(State s, PoseStack pose, SubmitNodeCollector out) {
            out.submitCustomGeometry(pose, RenderTypes.entityCutout(DOOR), (at, b) -> {
                for (int side = -1; side <= 1; side += 2) {
                    float go = side * s.open * 1.38F, in = go, far = side * 1.5F + go;
                    // Krídlo zájde za stenu; čo by z nej trčalo na druhej strane, sa nekreslí.
                    box(at, b, Math.min(in, far), 0, -0.1F, Math.max(in, far), 3, 0.1F, 0xFFFFFFFF, s.lightCoords, side < 0 ? 0 : 0.5F, 0, side < 0 ? 0.5F : 1, 1);
                }
            });
        }

        private static final float R = 7.4F;

        /** Osem lupeňov skla na pántoch po obvode; spodné dva ostávajú, aby bolo na čom stáť. */
        private static void window(State s, PoseStack pose, SubmitNodeCollector out) {
            int steps = 6;
            for (int i = 0; i < 8; i++) {
                float a0 = i * Mth.PI / 4 + Mth.PI / 8, a = a0 + Mth.PI / 8, hx = Mth.cos(a) * R, hy = Mth.sin(a) * R;
                boolean fixed = Mth.sin(a) < -0.5F;
                // Mora v okne ukazuje, čo zo schopností bdie: ľavé krídlo Autorita, pravé Esencia, telo premena.
                int glass = sk.realms.elite.supreme.client.SupremeClient.glass(Mth.cos(a));
                float open = fixed ? 0 : Mth.clamp(s.open * 1.35F - (i % 4) * 0.115F, 0, 1);
                pose.pushPose();
                pose.translate(hx, hy, 0);
                pose.mulPose(new org.joml.Quaternionf().rotationAxis(ease(open) * 1.95F, new Vector3f(-Mth.sin(a), Mth.cos(a), 0)));
                pose.translate(-hx, -hy, 0);
                for (int side = 0; side < 2; side++) {
                    float z = side == 0 ? 0.03F : -0.03F, n = side == 0 ? 1 : -1;
                    out.submitCustomGeometry(pose, RenderTypes.entityCutout(WINDOW), (at, b) -> {
                        for (int k = 0; k < steps; k++) {
                            float b0 = a0 + (n > 0 ? k : k + 1) / (float) steps * Mth.PI / 4, b1 = a0 + (n > 0 ? k + 1 : k) / (float) steps * Mth.PI / 4;
                            float x0 = Mth.cos(b0), y0 = Mth.sin(b0), x1 = Mth.cos(b1), y1 = Mth.sin(b1);
                            vertex(at, b, 0, 0, z, 0.5F, 0.5F, glass, LightCoordsUtil.FULL_BRIGHT, 0, 0, n);
                            vertex(at, b, x0 * R, y0 * R, z, 0.5F + x0 / 2, 0.5F - y0 / 2, glass, LightCoordsUtil.FULL_BRIGHT, 0, 0, n);
                            vertex(at, b, x1 * R, y1 * R, z, 0.5F + x1 / 2, 0.5F - y1 / 2, glass, LightCoordsUtil.FULL_BRIGHT, 0, 0, n);
                            vertex(at, b, 0, 0, z, 0.5F, 0.5F, glass, LightCoordsUtil.FULL_BRIGHT, 0, 0, n);
                        }
                    });
                }
                for (int e = 0; e < 2; e++) {
                    pose.pushPose();
                    pose.mulPose(Axis.ZP.rotation(a0 + e * Mth.PI / 4));
                    float z = e * 0.004F;
                    out.submitCustomGeometry(pose, RenderTypes.entityCutout(PLAIN), (at, b) -> {
                        box(at, b, 0, -0.11F, -0.14F - z, R, 0.11F, 0.14F + z, IRON, s.lightCoords);
                        box(at, b, 0.3F, -0.03F, -0.17F - z, R, 0.03F, 0.17F + z, GOLD, s.lightCoords);
                    });
                    pose.popPose();
                }
                pose.popPose();
            }
        }

        @Override public boolean shouldRenderOffScreen() { return true; }
        @Override public int getViewDistance() { return 160; }
        @Override public AABB getRenderBoundingBox(MotorEntity e) { return new AABB(e.getBlockPos()).inflate(e.kind() == MotorBlock.Kind.LIFT_DOOR ? 3 : 9); }
    }

    // ------------------------------------------------------------------ kabína

    public static final class CarState extends EntityRenderState {
        float turn;
    }

    public static final class Car extends EntityRenderer<LiftCar, CarState> {
        public Car(EntityRendererProvider.Context context) { super(context); }

        @Override public CarState createRenderState() { return new CarState(); }

        @Override
        public void extractRenderState(LiftCar e, CarState s, float partial) {
            super.extractRenderState(e, s, partial);
            s.turn = -e.getYRot();
        }

        @Override protected AABB getBoundingBoxForCulling(LiftCar e) { return super.getBoundingBoxForCulling(e).inflate(1, 12, 1); }

        @Override
        public void submit(CarState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(s.turn));
            // V kabíne svieti vlastná lampa.
            int l = LightCoordsUtil.pack(Math.max(12, LightCoordsUtil.block(s.lightCoords)), LightCoordsUtil.sky(s.lightCoords));
            out.submitCustomGeometry(pose, RenderTypes.entityCutout(PLAIN), (at, b) -> {
                float w = 1.44F;
                box(at, b, -w, -0.08F, -w, w, 0.02F, w, WOOD, l);
                box(at, b, -w, 0, -w, w, 2.88F, -w + 0.08F, LINING, l);
                for (int q = -1; q <= 1; q += 2) {
                    float a = q < 0 ? -w : w - 0.08F;
                    box(at, b, a, 0, -w, a + 0.08F, 2.88F, w, LINING, l);
                    float c = q < 0 ? -w : w - 0.12F;
                    box(at, b, c, 0, w - 0.12F, c + 0.12F, 2.88F, w + 0.01F, GOLD, l);
                    float r = q < 0 ? -w + 0.1F : w - 0.2F;
                    box(at, b, r, 1.02F, -w + 0.1F, r + 0.1F, 1.12F, w - 0.12F, GOLD, l);
                }
                box(at, b, -w + 0.1F, 1.02F, -w + 0.1F, w - 0.1F, 1.12F, -w + 0.2F, GOLD, l);
                box(at, b, -w, 2.88F, -w, w, 2.98F, w, LINING, l);
                box(at, b, -0.72F, 2.83F, -0.72F, 0.72F, 2.879F, 0.72F, LAMP, LightCoordsUtil.FULL_BRIGHT);
                // Znak mory na zadnej stene: telo a štyri krídla.
                float z = -w + 0.08F;
                box(at, b, -0.05F, 1.5F, z, 0.05F, 2.3F, z + 0.05F, GOLD, l);
                for (int q = -1; q <= 1; q += 2) {
                    box(at, b, Math.min(q * 0.05F, q * 0.62F), 1.95F, z, Math.max(q * 0.05F, q * 0.62F), 2.35F, z + 0.03F, VIOLET, l);
                    box(at, b, Math.min(q * 0.05F, q * 0.42F), 1.6F, z, Math.max(q * 0.05F, q * 0.42F), 1.92F, z + 0.03F, VIOLET, l);
                }
                // Laná hore do strojovne.
                for (int q = -1; q <= 1; q += 2) box(at, b, q * 0.25F - 0.04F, 2.98F, -0.04F, q * 0.25F + 0.04F, 4.2F, 0.04F, 0xFF8A8A96, l);
            });
            pose.popPose();
            super.submit(s, pose, out, camera);
        }
    }
}

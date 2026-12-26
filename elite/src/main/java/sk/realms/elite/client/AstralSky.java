package sk.realms.elite.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;

/** Obloha Astrálu: jedna guľa s maľovaným obrazom dookola (hmlovina, ružový obzor, more oblakov pod ostrovom). */
public final class AstralSky implements CustomSkyboxRenderer, net.neoforged.neoforge.client.CustomCloudsRenderer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/environment/astral_sky.png");
    /** Vo viráriu je za sklom deň alebo noc podľa polovice, nie hmlovina dvora. */
    private static final Identifier DAY = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/environment/vivarium_day.png"), NIGHT = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/environment/vivarium_night.png");
    /** V Intrusion nie je svet, len tma a fialová žiara za tým, kto hovorí; leží ďaleko od ostrova (astral/Meeting). */
    private static final Identifier MIND = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/environment/intrusion.png");
    private static final int INTRUSION = 2048;
    private static final int SIDES = 40, RINGS = 20;
    private @Nullable GpuBuffer sphere;

    private static GpuBuffer build() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(SIDES * RINGS * 4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int r = 0; r < RINGS; r++) for (int s = 0; s < SIDES; s++) {
                vertex(b, s, r);
                vertex(b, s, r + 1);
                vertex(b, s + 1, r + 1);
                vertex(b, s + 1, r);
            }
            try (MeshData mesh = b.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Astral sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    /** Je kamera v Intrusion? */
    public static boolean mind() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == sk.realms.elite.astral.AstralService.ASTRAL && mc.gameRenderer.getMainCamera().position().x > INTRUSION;
    }

    /** Oblaky pod ostrovom by v Intrusion prezradili svet okolo. */
    @Override
    public boolean renderClouds(LevelRenderState level, net.minecraft.world.phys.Vec3 camera, net.minecraft.client.CloudStatus status, int color, float height, int range, Matrix4fc modelView) { return mind(); }

    private static Identifier sky() {
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        if (eye.x > INTRUSION) return MIND;
        return !sk.realms.elite.astral.AstralService.greenhouse(eye) ? TEXTURE : eye.z < 13 ? DAY : NIGHT;
    }

    private static void vertex(BufferBuilder b, int side, int ring) {
        double a = side * 2 * Math.PI / SIDES, h = ring * Math.PI / RINGS;
        b.addVertex((float) (Math.sin(h) * Math.sin(a)) * 100, (float) Math.cos(h) * 100, (float) (Math.sin(h) * -Math.cos(a)) * 100).setUv((float) side / SIDES, (float) ring / RINGS).setColor(-1);
    }

    @Override
    public boolean renderSky(LevelRenderState level, SkyRenderState sky, Matrix4fc modelView, Runnable setupFog) {
        if (sphere == null) sphere = build();
        Minecraft mc = Minecraft.getInstance();
        AbstractTexture texture = mc.getTextureManager().getTexture(sky());
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        int count = SIDES * RINGS * 6;
        GpuBuffer index = indices.getBuffer(count);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
        var target = mc.getMainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Astral sky", target.getColorTextureView(), OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, sphere);
            pass.setIndexBuffer(index, indices.type());
            pass.drawIndexed(0, 0, count, 1);
        }
        return true;
    }
}

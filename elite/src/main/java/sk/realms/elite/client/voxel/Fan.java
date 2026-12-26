package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;

/**
 * Vejár v ruke zakladateľa. V pokoji je zložený, pri obrane sa pierka rozvinú jedno od druhého. Kreslí sa v kĺbe ruky,
 * ktorá ho drží, preto od nej nikdy neodstáva; vo vlastných očiach ho kreslí {@link VoxelItem}.
 */
public final class Fan {
    /** Ktorá ruka ho drží a ako veľmi je rozvinutý (0–1). */
    public record Held(HumanoidArm arm, float open) {
    }

    public static final Identifier MODEL = id("vejar_zlozeny");
    public static final ContextKey<Held> HELD = new ContextKey<>(id("fan"));
    /** Pierka v modeli: deväť dvojíc (rúčka a pero), pri zložení sú od stredu o {@link #SHUT}, rozvinuté o {@link #WIDE}. */
    private static final int BLADES = 9;
    private static final float SHUT = 0.1F, WIDE = 1.05F, TICKS = 5;
    /** Stred dlane od ramena a stred rúčky od pierok (v blokoch), sklon vejára voči predlaktiu. */
    private static final float PALM = 33 / 48F, GRIP = 11 / 48F, WRIST = 76;
    private static final Map<UUID, float[]> OPEN = new HashMap<>();

    private Fan() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public static void clear() { OPEN.clear(); }

    /** Vejár, ktorý bytosť drží, alebo null. */
    public static @org.jspecify.annotations.Nullable Held of(LivingEntity e, float time) {
        InteractionHand hand = e.getOffhandItem().is(EliteContent.FAN.get()) ? InteractionHand.OFF_HAND : e.getMainHandItem().is(EliteContent.FAN.get()) ? InteractionHand.MAIN_HAND : null;
        if (hand == null) return null;
        return new Held(hand == InteractionHand.MAIN_HAND ? e.getMainArm() : e.getMainArm().getOpposite(), open(e, time));
    }

    private static float open(LivingEntity e, float time) {
        boolean ward = e.isUsingItem() && e.getUseItem().is(EliteContent.FAN.get());
        float[] v = OPEN.computeIfAbsent(e.getUUID(), k -> new float[] {ward ? 1 : 0, time});
        float step = Math.clamp((time - v[1]) / TICKS, 0, 1);
        v[0] = Math.clamp(v[0] + (ward ? step : -step), 0, 1);
        v[1] = time;
        return v[0];
    }

    /** Rozvinutie vejára vlastného hráča (pohľad z očí). */
    static float mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0 : open(mc.player, mc.player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    /** Do dlane ruky, v ktorej kĺbe práve stojí {@code pose}. */
    static void hand(PoseStack pose, SubmitNodeCollector out, float open, float yaw, int light, int overlay) {
        pose.pushPose();
        pose.translate(0, PALM, 0);
        pose.mulPose(Axis.XP.rotationDegrees(WRIST));
        // Ruka ide šikmo pred telo, plocha vejára však ostane natočená dopredu.
        pose.mulPose(Axis.YP.rotation(-yaw));
        pose.translate(0, -GRIP, 0);
        submit(pose, out, 1 / 48F, open, light, overlay);
        pose.popPose();
    }

    static void submit(PoseStack pose, SubmitNodeCollector out, float cube, float open, int light, int overlay) {
        VoxelModel m = VoxelModel.get(MODEL);
        // Mäkký dojazd, aby sa pierka na konci nezastavili naraz.
        float ease = 1 - (1 - open) * (1 - open);
        for (int i = 0; i < m.parts.size(); i++) {
            VoxelModel.Part part = m.parts.get(i);
            float side = i < 2 * BLADES ? (i / 2) * 2F / (BLADES - 1) - 1 : 0;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(side * (WIDE - SHUT) * ease));
            m.submit(part, pose, out, cube, light, overlay);
            pose.popPose();
        }
    }
}

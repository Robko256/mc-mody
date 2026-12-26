package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;

/**
 * Vejár v ruke Argosa. V pokoji je zložený. Pri obrane sa rebrá roztvoria, odletia dopredu a poskladajú sa do kupoly ({@link Dome}),
 * v ruke ostane len rúčka; keď obrana skončí, vrátia sa. Kreslí sa v kĺbe ruky, preto od nej nikdy neodstáva; vo vlastných očiach
 * ho kreslí {@link VoxelItem}.
 */
public final class Fan {
    /** Ktorá ruka ho drží a ako ďaleko je obrana (0 = zložený, 1 = celá kupola). */
    public record Held(HumanoidArm arm, float open) {
    }

    public static final Identifier MODEL = id("vejar_argos");
    public static final ContextKey<Held> HELD = new ContextKey<>(id("fan"));
    private static final int RIBS = 11;
    /** Roztvorenie rebier v pokoji a pri obrane, uhol jedného rebra a trvanie celého pohybu v tikoch. */
    private static final float SHUT = 0.12F, WIDE = 1.12F, STEP = 0.215F, TICKS = 11;
    /** Stred dlane od ramena a stred rúčky od osi rebier (v blokoch), sklon vejára voči predlaktiu. */
    private static final float PALM = 33 / 48F, SIZE = 0.88F / 48, GRIP = 9 * SIZE, WRIST = 76;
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

    /** Obrana vlastného hráča (pohľad z očí). */
    public static float mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0 : open(mc.player, mc.player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    private static float smooth(float a, float b, float t) {
        t = Mth.clamp((t - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Ako veľmi je rozvinutá kupola pri danej obrane. */
    public static float dome(float open) { return smooth(0.5F, 1, open); }

    /** Do dlane ruky, v ktorej kĺbe práve stojí {@code pose}. */
    static void hand(PoseStack pose, SubmitNodeCollector out, float open, float yaw, int light, int overlay) {
        pose.pushPose();
        pose.translate(0, PALM, 0);
        pose.mulPose(Axis.XP.rotationDegrees(WRIST));
        // Ruka ide šikmo pred telo, plocha vejára však ostane natočená dopredu.
        pose.mulPose(Axis.YP.rotation(-yaw));
        pose.translate(0, -GRIP, 0);
        submit(pose, out, SIZE, open, light, overlay);
        pose.popPose();
    }

    static void submit(PoseStack pose, SubmitNodeCollector out, float cube, float open, int light, int overlay) {
        VoxelModel m = VoxelModel.get(MODEL);
        float o = Mth.lerp(Dome.back(open / 0.4F), SHUT, WIDE), shot = smooth(0.3F, 0.75F, open);
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            if (!part.name().equals("body")) {
                if (shot >= 0.98F) {
                    pose.popPose();
                    continue;
                }
                int p = Integer.parseInt(part.name().substring(1)) - RIBS / 2;
                float z = p * STEP * o, l = shot * 62;
                // Rebrá ležia cez seba; po výstrele letia od rúčky von a dopredu.
                pose.translate(Mth.sin(z) * l * cube, -(1 + Mth.cos(z) * l * 0.8F) * cube, -(p * 0.5F + shot * 70) * cube);
                pose.mulPose(Axis.XP.rotation(shot * 1.1F));
                pose.mulPose(Axis.ZP.rotation(z));
                float s = 1 - shot * 0.75F;
                pose.scale(s, s, s);
            }
            m.submit(part, pose, out, cube, light, overlay);
            pose.popPose();
        }
    }
}

package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CentralBlock;
import sk.realms.economy.content.CentralBlockEntity;
import sk.realms.economy.content.CentralParts;

/** Pohyblivé prvky budovy CB: ručičky podľa herného času, kotúč trezora a nápisy. Miesta sú kotvy z {@code parts.txt}. */
public class CentralBankRenderer implements BlockEntityRenderer<CentralBlockEntity, CentralBankRenderer.State> {
    /** Mierka modelov z {@code tools/art/cb/parts.py} a polomer kotúča v blokoch. */
    private static final float HANDS = 1.6F, DISC = 1.5F, RADIUS = 36 / 16F;
    /** O koľko kotúč najprv ustúpi za stenu a potom sa odvalí doľava (bloky); stred otvoru je dva bloky a niečo pod kotvou. */
    private static final float BACK = 15.5F / 16, ROLL = 91 / 16F, DOWN = 38 / 16F;
    private static final int GOLD = 0xFFFAD66E;

    private final Font font;
    private final ItemModelResolver items;

    public CentralBankRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        CentralBlock.Role role = CentralBlock.Role.DECOR;
        CentralParts.@Nullable Anchor at;
        String text = "";
        float a, b;
        @Nullable ItemStackRenderState first, second;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CentralBlockEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        s.at = null;
        Level level = be.getLevel();
        if (level == null || !(be.getBlockState().getBlock() instanceof CentralBlock block)) return;
        s.at = block.anchor(be.getBlockState());
        s.role = block.role();
        if (s.at == null) return;
        BlockPos front = switch (s.at.face()) { case 'e' -> be.getBlockPos().east(); case 'w' -> be.getBlockPos().west(); case 'n' -> be.getBlockPos().north(); default -> be.getBlockPos().south(); };
        s.lightCoords = LevelRenderer.getLightCoords(level, front);
        switch (s.role) {
            case CLOCK -> {
                float t = Math.floorMod(level.getOverworldClockTime() + 6_000, 12_000L);
                s.a = t / 12_000 * 360;
                s.b = t % 1_000 / 1_000 * 360;
                s.first = model("cb_clock_hour", level);
                s.second = model("cb_clock_minute", level);
            }
            case DOOR -> {
                float t = be.opened(partial);
                s.a = smooth(t / .25F);
                s.b = smooth((t - .2F) / .8F);
                s.first = model("cb_vault_disc", level);
            }
            case RATE -> s.text = I18n.get("realms_economy.central.board", CounterScreen.percent(be.rate())).toUpperCase(Locale.ROOT);
            default -> s.text = I18n.get("realms_economy.central.sign." + s.role.name().toLowerCase(Locale.ROOT)).toUpperCase(Locale.ROOT);
        }
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private ItemStackRenderState model(String name, Level level) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, name));
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForTopItem(out, stack, ItemDisplayContext.NONE, level, null, 0);
        return out;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.at == null) return;
        pose.pushPose();
        pose.translate(s.at.x() / 16, s.at.y() / 16, s.at.z() / 16);
        pose.mulPose(Axis.YP.rotationDegrees(s.at.yaw()));
        if (s.role == CentralBlock.Role.CLOCK) {
            hand(s.first, s.a, pose, out, s.lightCoords);
            hand(s.second, s.b, pose, out, s.lightCoords);
        } else if (s.role == CentralBlock.Role.DOOR && s.first != null) {
            pose.translate(-s.b * ROLL, -DOWN, -s.a * BACK);
            pose.mulPose(Axis.ZP.rotation(s.b * ROLL / RADIUS));
            pose.scale(DISC, DISC, DISC);
            s.first.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        } else if (!s.text.isEmpty()) {
            int w = Math.max(1, font.width(s.text));
            float scale = Math.min(s.at.height() / 7, s.at.width() / w) / 16;
            pose.translate(0, 0, .004F);
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -w / 2F, -3.5F, Component.literal(s.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, s.lightCoords, GOLD, 0, 0);
        }
        pose.popPose();
    }

    private static void hand(@Nullable ItemStackRenderState m, float degrees, PoseStack pose, SubmitNodeCollector out, int light) {
        if (m == null) return;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-degrees));
        pose.scale(HANDS, HANDS, HANDS);
        m.submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Hodiny vidno zďaleka, nápisy a trezor len v budove. */
    @Override
    public boolean shouldRender(CentralBlockEntity be, Vec3 camera) {
        boolean clock = be.getBlockState().getBlock() instanceof CentralBlock b && b.role() == CentralBlock.Role.CLOCK;
        return Vec3.atCenterOf(be.getBlockPos()).closerThan(camera, clock ? 192 : 48);
    }

    @Override
    public int getViewDistance() { return 192; }

    @Override
    public AABB getRenderBoundingBox(CentralBlockEntity be) {
        boolean door = be.getBlockState().getBlock() instanceof CentralBlock b && b.role() == CentralBlock.Role.DOOR;
        return new AABB(be.getBlockPos()).inflate(door ? 9 : 4, 5, door ? 3 : 4);
    }
}

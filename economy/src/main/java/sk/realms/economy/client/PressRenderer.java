package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.PowerBlockEntity;
import sk.realms.economy.content.PowerPanel;
import sk.realms.economy.world.PowerService;

/** Meno a predavač v stánku, plagáty na tabuli a figúrky na šachovom stole. Predavač je len na obraze. */
public class PressRenderer implements BlockEntityRenderer<PowerBlockEntity, PressRenderer.State> {
    /** Miesta zhodné s modelmi (tools/art/power_models.py): súradnice modelu 0–48 krát mierka bloku. */
    private static final float STAND = 1.3F, STAND_DEEP = 1.2F, BOARD = 1.1F, CHESS = 1.14F;

    private final Font font;
    private final ItemModelResolver items;
    private final EntityRenderDispatcher entities;

    public PressRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        items = context.itemModelResolver();
        entities = context.entityRenderer();
    }

    /** Voľný model a jeho stred voči stredu spodku bloku. */
    private record Piece(ItemStackRenderState model, float x, float y, float z, float scale) {
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        String name = "";
        List<Piece> pieces = List.of();
        @Nullable EntityRenderState seller;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(PowerBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        PowerService.Sign sign = PowerService.Sign.parse(be.text());
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.name = "";
        state.seller = null;
        state.pieces = new ArrayList<>();
        Level level = be.getLevel();
        if (level == null) return;
        switch (be.getBlockState().getBlock()) {
            case PowerPanel.Stand s -> {
                state.name = (sign.name.isEmpty() ? I18n.get("realms_economy.press.city_paper") : sign.name).toUpperCase(java.util.Locale.ROOT);
                state.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(state.facing).above(2));
                if (!level.isDarkOutside()) state.seller = seller(be, level, partialTicks);
            }
            case PowerPanel.Posters p -> {
                state.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(state.facing).above());
                for (int i = 0; i < sign.items.size(); i++) {
                    // Model plagátu stojí v strede (24, 24, 24); na tabuli má stred x 11,7 + i · 12,2 a stred výšky 25.
                    state.pieces.add(new Piece(model(sign.items.get(i), level), (11.7F + i * 12.2F - 24) * BOARD / 16, 25 * BOARD / 16, 0, BOARD));
                }
            }
            case PowerPanel.Chess c -> {
                state.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().above());
                for (String s : sign.items) {
                    String[] p = s.split("\\|");
                    float x = 10 + Integer.parseInt(p[2]) * 4.4F, z = 10 + Integer.parseInt(p[3]) * 4.4F;
                    state.pieces.add(new Piece(model("chess_" + p[0] + "_" + p[1], level), (x - 24) * CHESS / 16, 18 * CHESS / 16, (z - 24) * CHESS / 16, CHESS));
                }
            }
            default -> {
            }
        }
    }

    /** Model bez vlastného predmetu: bežný predmet s odkazom na model. */
    private ItemStackRenderState model(String name, Level level) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, name));
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForTopItem(out, stack, ItemDisplayContext.NONE, level, null, 0);
        return out;
    }

    private @Nullable EntityRenderState seller(PowerBlockEntity be, Level level, float partial) {
        Villager v = be.cache instanceof Villager old && old.level() == level ? old : null;
        if (v == null) {
            v = sk.realms.economy.content.BuildingContent.STAFF.get().create(level, EntitySpawnReason.LOAD);
            if (v == null) return null;
            v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.LIBRARIAN)));
            be.cache = v;
        }
        v.tickCount = (int) level.getGameTime();
        EntityRenderState s = entities.extractEntity(v, partial);
        if (s instanceof LivingEntityRenderState l) {
            l.bodyRot = 180;
            l.yRot = (float) Math.sin((level.getGameTime() + partial) / 41) * 20;
            l.xRot = 8;
        }
        s.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(be.getBlockState().getValue(HorizontalDirectionalBlock.FACING)).above());
        s.nameTag = null;
        s.shadowPieces.clear();
        return s;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        // Modely majú predok na sever.
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        for (Piece p : state.pieces) {
            if (p.model.isEmpty()) continue;
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(p.scale, p.scale, p.scale);
            p.model.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.seller != null) {
            pose.pushPose();
            pose.translate(0, 0.15F, 0.12F);
            entities.submit(state.seller, camera, 0, 0, 0, pose, out);
            pose.popPose();
        }
        if (!state.name.isEmpty()) {
            int w = Math.max(1, font.width(state.name));
            float scale = Math.min(4.1F * STAND / 16 / 8, 27F * STAND / 16 / w);
            pose.pushPose();
            pose.translate(0, 45F * STAND / 16, (10 - 24) * STAND_DEEP / 16 - 0.01F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -w / 2F, -3.2F, Component.literal(state.name).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, 0xFFF3D36B, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(PowerBlockEntity be) { return new AABB(be.getBlockPos()).inflate(2, 4, 2); }
}

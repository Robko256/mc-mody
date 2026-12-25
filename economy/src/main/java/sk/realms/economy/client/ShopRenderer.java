package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CommerceBlockEntity;
import sk.realms.economy.content.CommercePanel;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.MarketService;

/**
 * Meno a tovar na pulte, štít brány trhoviska a zákazníci pred pultom. Postavy existujú len na obraze (žiadne entity vo svete):
 * chodia cez deň, je ich toľko, koľko ľudí včera naozaj prišlo, a tovar v ruke majú len tí, čo kúpili.
 */
public class ShopRenderer implements BlockEntityRenderer<CommerceBlockEntity, ShopRenderer.State> {
    private static final int FIGURES = 4;
    /** Jedna návšteva: príchod, státie pri pulte, odchod. */
    private static final int VISIT = 400, WALK = 70, STAY = 180;
    private static final float FAR = 3.2F, NEAR = 1.35F;

    private final Font font;
    private final ItemModelResolver items;
    private final EntityRenderDispatcher entities;

    public ShopRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        items = context.itemModelResolver();
        entities = context.entityRenderer();
    }

    private record Figure(EntityRenderState state, float x, float z) {
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        CommercePanel kind;
        String name = "", note = "", label = "";
        List<ItemStackRenderState> goods = List.of();
        List<Figure> figures = List.of();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CommerceBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        if (!(be.getBlockState().getBlock() instanceof CommercePanel panel) || be.getLevel() == null) return;
        CommerceService.Sign sign = CommerceService.Sign.parse(be.text());
        state.kind = panel;
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.name = sign.name;
        state.note = sign.note;
        state.label = "";
        if (panel instanceof CommercePanel.Counter && !sign.items.isEmpty()) {
            state.label = new ItemStack(MarketService.item(sign.items.getFirst())).getHoverName().getString();
            state.note = sk.realms.economy.world.CompanyService.money(sign.price).getString();
        }
        state.goods = new ArrayList<>();
        int seed = (int) be.getBlockPos().asLong();
        for (String id : sign.items) {
            ItemStackRenderState item = new ItemStackRenderState();
            items.updateForTopItem(item, new ItemStack(MarketService.item(id)), ItemDisplayContext.FIXED, be.getLevel(), null, seed++);
            state.goods.add(item);
        }
        state.figures = List.of();
        if (panel instanceof CommercePanel.Counter && !sign.name.isEmpty()) {
            state.figures = new ArrayList<>(customers(be, sign, state.facing, partialTicks));
            seller(be, state, partialTicks);
        }
    }

    // ---------------------------------------------------------------- zákazníci

    private List<Figure> customers(CommerceBlockEntity be, CommerceService.Sign sign, Direction facing, float partial) {
        Level level = be.getLevel();
        int people = sign.crowd[0] + sign.crowd[1] + sign.crowd[2];
        if (people == 0 || level.isDarkOutside() || !free(level, be.getBlockPos(), facing)) return List.of();
        Villager[] cast = cast(be, level);
        if (cast == null) return List.of();
        List<Figure> out = new ArrayList<>();
        int slots = people >= 90 ? 4 : people >= 45 ? 3 : people >= 15 ? 2 : 1;
        long now = level.getGameTime() + (be.getBlockPos().asLong() & 0xFFF);
        for (int i = 0; i < slots; i++) {
            long shifted = now + (long) i * VISIT / slots;
            float t = shifted % VISIT + partial;
            if (t >= 2 * WALK + STAY) continue;
            // Kto príde, určuje včerajšok: trieda podľa podielu, tovar v ruke podľa toho, či kúpil.
            java.util.Random r = new java.util.Random(shifted / VISIT * 31 + i * 7_919L + be.getBlockPos().asLong());
            int pick = r.nextInt(people), who = pick < sign.crowd[0] ? 0 : pick < sign.crowd[0] + sign.crowd[1] ? 1 : 2;
            boolean bought = r.nextInt(Math.max(1, sign.crowd[who])) < sign.bought[who];
            boolean leaving = t > WALK + STAY, walking = t < WALK || leaving;
            float way = t < WALK ? 1 - t / WALK : leaving ? (t - WALK - STAY) / WALK : 0;
            Villager v = cast[i];
            dress(v, level, who, leaving && bought && !sign.items.isEmpty() ? sign.items.get(r.nextInt(sign.items.size())) : "");
            v.tickCount = (int) level.getGameTime();
            EntityRenderState s = entities.extractEntity(v, partial);
            if (s instanceof LivingEntityRenderState l) {
                // Otočený k pultu, pri odchode chrbtom k nemu.
                l.bodyRot = leaving ? 180 : 0;
                l.yRot = walking ? 0 : (float) Math.sin((t + i * 40) / 23) * 14;
                l.xRot = walking ? 0 : 12;
                l.walkAnimationPos = t * 0.45F;
                l.walkAnimationSpeed = walking ? 0.55F : 0;
            }
            s.lightCoords = net.minecraft.client.renderer.LevelRenderer.getLightCoords(level, be.getBlockPos().relative(facing));
            s.nameTag = null;
            s.shadowPieces.clear();
            out.add(new Figure(s, (i - (slots - 1) / 2F) * 0.85F, NEAR + (FAR - NEAR) * way));
        }
        return out;
    }

    /** Predavač za pultom, ak je tam voľno; cez noc má zavreté. */
    private void seller(CommerceBlockEntity be, State state, float partial) {
        Level level = be.getLevel();
        BlockPos p = be.getBlockPos().relative(state.facing.getOpposite());
        if (level.isDarkOutside() || !level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) return;
        Villager[] cast = cast(be, level);
        if (cast == null) return;
        Villager v = cast[FIGURES];
        v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.BUTCHER))
                .withType(level.registryAccess().lookupOrThrow(Registries.VILLAGER_TYPE).getOrThrow(VillagerType.PLAINS)));
        v.tickCount = (int) level.getGameTime();
        EntityRenderState s = entities.extractEntity(v, partial);
        if (s instanceof LivingEntityRenderState l) {
            l.bodyRot = 180;
            l.yRot = (float) Math.sin((level.getGameTime() + partial) / 37) * 18;
            l.xRot = 6;
        }
        s.lightCoords = net.minecraft.client.renderer.LevelRenderer.getLightCoords(level, p);
        s.nameTag = null;
        s.shadowPieces.clear();
        state.figures.add(new Figure(s, 0, -1.0F));
    }

    /** Pred pultom musí byť miesto, inak by postavy stáli v stene. */
    private static boolean free(Level level, BlockPos pos, Direction facing) {
        for (int i = 1; i <= 3; i++) {
            for (int side = -1; side <= 1; side++) {
                BlockPos p = pos.relative(facing, i).relative(facing.getClockWise(), side);
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) return false;
            }
        }
        BlockPos floor = pos.relative(facing, 2).below();
        return !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty();
    }

    private static Villager @Nullable [] cast(CommerceBlockEntity be, Level level) {
        if (be.cache instanceof Villager[] v && v[0].level() == level) return v;
        Villager[] v = new Villager[FIGURES + 1];
        for (int i = 0; i < v.length; i++) {
            v[i] = sk.realms.economy.content.BuildingContent.STAFF.get().create(level, EntitySpawnReason.LOAD);
            if (v[i] == null) return null;
        }
        be.cache = v;
        return v;
    }

    /** Chudobný bez povolania, stredná trieda remeselník, bohatý knihovník. */
    private static void dress(Villager v, Level level, int who, String carried) {
        var profession = who == 0 ? VillagerProfession.NONE : who == 1 ? VillagerProfession.FARMER : VillagerProfession.LIBRARIAN;
        v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(profession))
                .withType(level.registryAccess().lookupOrThrow(Registries.VILLAGER_TYPE).getOrThrow(VillagerType.PLAINS)));
        v.setItemSlot(EquipmentSlot.MAINHAND, carried.isEmpty() ? ItemStack.EMPTY : new ItemStack(MarketService.item(carried)));
    }

    // ---------------------------------------------------------------- kreslenie

    private void text(State state, PoseStack pose, SubmitNodeCollector out, String text, float y, float z, float width, float height, int color) {
        if (text.isEmpty()) return;
        int w = Math.max(1, font.width(text));
        float scale = Math.min(height / 8F, width / w);
        pose.pushPose();
        pose.translate(0, y, z);
        pose.scale(scale, -scale, scale);
        out.submitText(pose, -w / 2F, -4F, Component.literal(text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, color, 0, 0);
        pose.popPose();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (state.kind == null) return;
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        switch (state.kind) {
            case CommercePanel.Counter c -> {
                text(state, pose, out, state.name, SIGN_Y, SIGN_Z, 2.3F, 0.2F, 0xFFF6E7BE);
                goods(state, pose, out);
                pose.pushPose();
                pose.translate(SLATE_X, 0, 0);
                text(state, pose, out, state.label, TOP_Y + 0.345F, SLATE_Z, 0.46F, 0.13F, 0xFFE8ECE4);
                text(state, pose, out, state.note, TOP_Y + 0.185F, SLATE_Z, 0.46F, 0.13F, 0xFFE8ECE4);
                pose.popPose();
                for (Figure f : state.figures) {
                    pose.pushPose();
                    // Model postavy pozerá na juh; k pultu sa otočí o pol kruhu.
                    pose.translate(f.x, 0, f.z);
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                    entities.submit(f.state, camera, 0, 0, 0, pose, out);
                    pose.popPose();
                }
            }
            case CommercePanel.Gate g -> {
                text(state, pose, out, state.name, GATE_Y, GATE_Z, 4.9F, 0.5F, 0xFFF3D36B);
                // Kto odchádza, vidí meno aj zvnútra trhoviska.
                pose.mulPose(Axis.YP.rotationDegrees(180));
                text(state, pose, out, state.name, GATE_Y, GATE_Z, 4.9F, 0.5F, 0xFFF3D36B);
            }
            default -> {
            }
        }
        pose.popPose();
    }

    private void goods(State state, PoseStack pose, SubmitNodeCollector out) {
        int n = state.goods.size();
        for (int i = 0; i < n; i++) {
            if (state.goods.get(i).isEmpty()) continue;
            pose.pushPose();
            pose.translate(1.22F - i * 0.34F, TOP_Y + 0.2F, 0.12F);
            pose.mulPose(Axis.XP.rotationDegrees(-20));
            pose.scale(0.36F, 0.36F, 0.36F);
            state.goods.get(i).submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /** Miesta zhodné s modelmi {@code shop_counter} a {@code market_gate} (tools/art/commerce_models.py). */
    private static final float SIGN_Y = 9.4F / 16, SIGN_Z = 8.15F / 16, TOP_Y = 18F / 16, GATE_Y = 2.3F / 16, GATE_Z = 7.15F / 16;
    private static final float SLATE_X = -4.2F / 16, SLATE_Z = 8.2F / 16;

    @Override
    public AABB getRenderBoundingBox(CommerceBlockEntity be) { return new AABB(be.getBlockPos()).inflate(4, 2, 4); }
}

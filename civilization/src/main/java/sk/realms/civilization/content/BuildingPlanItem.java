package sk.realms.civilization.content;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.build.BuildSite;

/** Stavebný plán: prvý klik pripne obrys, klik do obrysu stavbu zadá, klik mimo ju presunie, v kľaku sa otočí. */
public class BuildingPlanItem extends Item {
    public BuildingPlanItem(Properties properties) { super(properties); }

    /** Kde bude stred predného okraja: na bloku, alebo v ňom, ak je to tráva či kvet. */
    public static BlockPos front(Level level, BlockPos clicked) { return level.getBlockState(clicked).canBeReplaced() ? clicked.immutable() : clicked.above(); }

    public static @Nullable BuildOrder order(ItemStack stack) {
        BuildOrder o = stack.get(CivContent.BUILD_ORDER.get());
        return o == null || Blueprint.get(o.plan()) == null ? null : o;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = c.getItemInHand();
        BuildOrder o = order(stack);
        if (o == null) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) return rotate(p, stack, o);
        Blueprint plan = Blueprint.get(o.plan());
        BlockPos hit = c.getClickedPos();
        if (o.pin().isPresent()) {
            BlockPos origin = plan.origin(o.pin().get(), o.facing());
            BoundingBox lot = plan.box(origin, o.facing());
            if (hit.getX() >= lot.minX() && hit.getX() <= lot.maxX() && hit.getZ() >= lot.minZ() && hit.getZ() <= lot.maxZ()) {
                String problem = BuildSite.order(p, plan, origin, o.facing());
                if (problem.isEmpty()) {
                    p.sendSystemMessage(Component.translatable("realms_civilization.build.started", Component.translatable(plan.kind().translationKey())).withStyle(ChatFormatting.GOLD));
                    stack.shrink(1);
                } else {
                    stack.set(CivContent.BUILD_ORDER.get(), o.at(o.pin().get(), o.facing(), problem));
                    p.sendSystemMessage(Component.translatable(problem).withStyle(ChatFormatting.RED), true);
                }
                return InteractionResult.SUCCESS;
            }
        }
        pin(p, stack, o, front(c.getLevel(), hit), o.pin().isPresent() ? o.facing() : p.getDirection().getOpposite());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        BuildOrder o = order(player.getItemInHand(hand));
        if (o == null) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) return rotate(p, player.getItemInHand(hand), o);
        p.sendSystemMessage(Component.translatable("realms_civilization.plan.help"), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult rotate(ServerPlayer p, ItemStack stack, BuildOrder o) {
        if (o.pin().isEmpty()) p.sendSystemMessage(Component.translatable("realms_civilization.plan.help"), true);
        else pin(p, stack, o, o.pin().get(), o.facing().getClockWise());
        return InteractionResult.SUCCESS;
    }

    private static void pin(ServerPlayer p, ItemStack stack, BuildOrder o, BlockPos at, Direction facing) {
        Blueprint plan = Blueprint.get(o.plan());
        String problem = BuildSite.problem(p, plan, plan.origin(at, facing), facing);
        stack.set(CivContent.BUILD_ORDER.get(), o.at(at, facing, problem));
        p.sendSystemMessage(problem.isEmpty() ? Component.translatable("realms_civilization.plan.pinned") : Component.translatable(problem).withStyle(ChatFormatting.RED), true);
    }

    @Override
    public Component getName(ItemStack stack) {
        BuildOrder o = order(stack);
        return o == null ? super.getName(stack) : Component.translatable("realms_civilization.plan.name", Component.translatable(Blueprint.get(o.plan()).kind().translationKey()));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        BuildOrder o = order(stack);
        if (o != null) out.accept(Component.translatable(Blueprint.get(o.plan()).focus().translationKey()).withStyle(ChatFormatting.GOLD));
        out.accept(Component.translatable("realms_civilization.plan.help").withStyle(ChatFormatting.GRAY));
    }
}

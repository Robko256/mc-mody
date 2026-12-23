package sk.realms.economy.content;

import java.util.Optional;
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
import sk.realms.economy.world.CompanyService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;

/** Stavebný plán: prvý klik pripne obrys na pozemok, klik do obrysu stavbu zaplatí a začne, klik mimo ju presunie, v kľaku sa otočí. */
public class VenuePlanItem extends Item {
    public VenuePlanItem(Properties properties) { super(properties); }

    /** Kde bude stáť predok, keď hráč klikne na blok: na ňom, alebo v ňom, ak je to tráva či kvet. */
    public static BlockPos front(Level level, BlockPos clicked) { return level.getBlockState(clicked).canBeReplaced() ? clicked.immutable() : clicked.above(); }

    public static @Nullable VenueOrder order(ItemStack stack) {
        VenueOrder o = stack.get(VenueContent.ORDER.get());
        return o == null || VenuePlan.info(o.venue()) == null ? null : o;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = c.getItemInHand();
        VenueOrder o = order(stack);
        if (o == null) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) return rotate(p, stack, o);
        VenuePlan.Info info = VenuePlan.info(o.venue());
        BlockPos hit = c.getClickedPos();
        if (o.pin().isPresent()) {
            BoundingBox lot = info.lot(info.origin(o.pin().get(), o.facing()), o.facing());
            if (hit.getX() >= lot.minX() && hit.getX() <= lot.maxX() && hit.getZ() >= lot.minZ() && hit.getZ() <= lot.maxZ()) {
                EconomyService.Outcome r = VenueSite.order(p, o);
                p.sendSystemMessage(Component.translatable(r.messageKey(), CompanyService.money(r.amount())).withStyle(r.ok() ? ChatFormatting.GOLD : ChatFormatting.RED), !r.ok());
                if (r.ok()) stack.shrink(1);
                return InteractionResult.SUCCESS;
            }
        }
        Direction facing = o.pin().isPresent() ? o.facing() : p.getDirection().getOpposite();
        pin(p, stack, o.at(Optional.of(front(c.getLevel(), hit)), facing));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        VenueOrder o = order(player.getItemInHand(hand));
        if (o == null) return InteractionResult.FAIL;
        if (p.isShiftKeyDown()) return rotate(p, player.getItemInHand(hand), o);
        p.sendSystemMessage(Component.translatable("realms_economy.venue.help"), true);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult rotate(ServerPlayer p, ItemStack stack, VenueOrder o) {
        if (o.pin().isEmpty()) p.sendSystemMessage(Component.translatable("realms_economy.venue.help"), true);
        else pin(p, stack, o.at(o.pin(), o.facing().getClockWise()));
        return InteractionResult.SUCCESS;
    }

    private static void pin(ServerPlayer p, ItemStack stack, VenueOrder o) {
        stack.set(VenueContent.ORDER.get(), o);
        VenuePlan.Info info = VenuePlan.info(o.venue());
        Component problem = VenueSite.problem(p.level(), info, info.origin(o.pin().orElseThrow(), o.facing()), o.facing());
        p.sendSystemMessage(problem != null ? problem.copy().withStyle(ChatFormatting.RED) : Component.translatable("realms_economy.venue.pinned", CompanyService.money(info.price())), true);
    }

    @Override
    public Component getName(ItemStack stack) {
        VenueOrder o = order(stack);
        return o == null ? super.getName(stack) : Component.translatable("realms_economy.venue.plan_name", Component.translatable(VenuePlan.info(o.venue()).nameKey()));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        VenueOrder o = order(stack);
        if (o != null) out.accept(Component.literal(o.companyName()).withStyle(ChatFormatting.GOLD));
        out.accept(Component.translatable("realms_economy.venue.help").withStyle(ChatFormatting.GRAY));
    }
}

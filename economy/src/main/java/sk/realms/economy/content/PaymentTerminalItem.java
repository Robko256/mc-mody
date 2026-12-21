package sk.realms.economy.content;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Terminál ako predmet: nesie číslo terminálu a majiteľa. Položiť ho smie len majiteľ. */
public class PaymentTerminalItem extends BlockItem {
    public PaymentTerminalItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        TerminalData data = context.getItemInHand().get(EconomyContent.TERMINAL_DATA.get());
        if (data == null || context.getPlayer() == null) return false;
        if (!data.owner().equals(context.getPlayer().getUUID().toString())) {
            if (!context.getLevel().isClientSide()) {
                context.getPlayer().sendOverlayMessage(Component.translatable("realms_economy.terminal.not_yours"));
            }
            return false;
        }
        return super.canPlace(context, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        TerminalData data = stack.get(EconomyContent.TERMINAL_DATA.get());
        if (data == null) {
            builder.accept(Component.translatable("item.realms_economy.payment_card.blank").withStyle(ChatFormatting.RED));
            return;
        }
        builder.accept(Component.translatable("item.realms_economy.payment_terminal.owner", data.ownerName()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.realms_economy.payment_terminal.number", data.id()).withStyle(ChatFormatting.DARK_GRAY));
    }
}

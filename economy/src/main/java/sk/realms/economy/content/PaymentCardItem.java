package sk.realms.economy.content;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Platobná karta Mestskej banky. Vydáva ju len pobočka banky (nedá sa vyrobiť). Funguje len majiteľovi a len
 * v sieti vydávajúcej banky (bankomaty, terminály). Predmet je kópia záznamu – nová karta zneplatní starú.
 */
public class PaymentCardItem extends Item {
    public PaymentCardItem(Properties properties) {
        super(properties);
    }

    public static CardData data(ItemStack stack) {
        return stack.get(EconomyContent.CARD_DATA.get());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        CardData data = data(stack);
        if (data == null) {
            builder.accept(Component.translatable("item.realms_economy.payment_card.blank").withStyle(ChatFormatting.RED));
            return;
        }
        builder.accept(Component.translatable("item.realms_economy.payment_card.owner", data.ownerName()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.realms_economy.payment_card.number", data.displayNumber()).withStyle(ChatFormatting.DARK_GRAY));
    }
}

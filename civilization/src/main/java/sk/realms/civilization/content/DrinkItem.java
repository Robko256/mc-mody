package sk.realms.civilization.content;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.world.Drunkenness;

/** Pivo, víno alebo pálenka z pivovaru osady. */
public class DrinkItem extends Item {
    private final int drink;

    public DrinkItem(Properties properties, int drink) {
        super(properties);
        this.drink = drink;
    }

    public Drink drink() { return Drink.at(drink); }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack left = super.finishUsingItem(stack, level, entity);
        if (entity instanceof ServerPlayer player) Drunkenness.drink(player, drink().strength());
        return left;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("realms_civilization.drink.tip", drink().strength()).withStyle(ChatFormatting.GRAY));
    }
}

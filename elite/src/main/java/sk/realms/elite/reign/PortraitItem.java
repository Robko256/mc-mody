package sk.realms.elite.reign;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import sk.realms.economy.mind.Folk;

/** Portrét od Muse: Argos cez neho prejde za maľovaným, ktokoľvek iný ho môže maľovanému vrátiť. */
public class PortraitItem extends Item {
    public PortraitItem(Properties properties) { super(properties); }

    static ItemStack create(int servant, String person, String name) {
        ItemStack out = new ItemStack(ReignContent.PORTRAIT.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt("amok", servant);
        tag.putString("person", person);
        out.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        out.set(DataComponents.ITEM_NAME, Component.translatable("item.realms_elite.portrait.of", Folk.name(name)));
        return out;
    }

    private static CompoundTag tag(ItemStack s) { return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag(); }

    static int servant(ItemStack s) { return tag(s).getIntOr("amok", 0); }

    static String person(ItemStack s) { return tag(s).getStringOr("person", ""); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) AmoksMind.Muse.portrait(sp, player.getItemInHand(hand), null);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) AmoksMind.Muse.portrait(sp, sp.getItemInHand(hand), target);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) { out.accept(Component.translatable("item.realms_elite.portrait.hint").withStyle(ChatFormatting.GRAY)); }
}

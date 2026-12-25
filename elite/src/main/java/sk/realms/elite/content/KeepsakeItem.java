package sk.realms.elite.content;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import sk.realms.economy.mind.Folk;

/** Drobnosť, ktorá niekomu patrí. Húsenica ju zje a mora z nej potom nájde majiteľa sama. */
public class KeepsakeItem extends Item {
    public KeepsakeItem(Properties properties) { super(properties); }

    public static ItemStack create(UUID who, String name) {
        ItemStack out = new ItemStack(EliteContent.KEEPSAKE.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("person", who.toString());
        tag.putString("name", name);
        out.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        out.set(DataComponents.ITEM_NAME, Component.translatable("item.realms_elite.keepsake.of", Folk.name(name)));
        return out;
    }

    private static CompoundTag tag(ItemStack s) { return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag(); }

    public static String person(ItemStack s) { return s.is(EliteContent.KEEPSAKE.get()) ? tag(s).getStringOr("person", "") : ""; }

    public static String name(ItemStack s) { return tag(s).getStringOr("name", ""); }

    public static boolean of(ItemStack s, UUID who) { return person(s).equals(who.toString()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) { out.accept(Component.translatable("item.realms_elite.keepsake.hint").withStyle(ChatFormatting.GRAY)); }
}

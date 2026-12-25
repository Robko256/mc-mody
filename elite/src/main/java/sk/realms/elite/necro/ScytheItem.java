package sk.realms.elite.necro;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jspecify.annotations.Nullable;

/**
 * Kosa smrti. Predmet je len kópia záznamu Nekromanta: nesie číslo výtlačku, farbu a počet duší v klietke na vykreslenie.
 * Starší výtlačok sa rozpadne, preto Kosa nikdy nie je dvakrát. V cudzej ruke je to len ťažký kov.
 */
public class ScytheItem extends Item {
    private static final String SERIAL = "realms_elite_serial";
    public static final String[] COLORS = {"karmin", "tyrkys"};

    public ScytheItem(Properties properties) { super(properties); }

    public static ItemStack make(Necro n) {
        ItemStack s = new ItemStack(NecroContent.SCYTHE.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt(SERIAL, n.serial);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        paint(s, n);
        return s;
    }

    private static void paint(ItemStack s, Necro n) {
        CustomModelData look = new CustomModelData(List.of((float) n.cage.size()), List.of(), List.of(COLORS[n.color]), List.of());
        if (!look.equals(s.get(DataComponents.CUSTOM_MODEL_DATA))) s.set(DataComponents.CUSTOM_MODEL_DATA, look);
    }

    public static int serial(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? 0 : d.copyTag().getIntOr(SERIAL, 0);
    }

    public static boolean valid(ItemStack s, Necro n) { return s.is(NecroContent.SCYTHE.get()) && n.serial > 0 && serial(s) == n.serial; }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (level.getGameTime() % 10 != 0) return;
        Necro n = NecroService.necro(level.getServer());
        if (serial(stack) > 0 && serial(stack) != n.serial) stack.setCount(0);
        else paint(stack, n);
    }

    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance stack, ItemAbility ability) { return ability == ItemAbilities.SWORD_SWEEP; }
}

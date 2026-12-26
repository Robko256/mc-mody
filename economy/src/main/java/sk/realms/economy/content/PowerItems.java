package sk.realms.economy.content;

import com.google.gson.Gson;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.world.PowerService;
import sk.realms.economy.world.PowerText;

/** Predmety míľnika 4: noviny (kópia vydania, dá sa čítať navždy), správa z holubníka a cisárska pečať. */
public final class PowerItems {
    private static final Gson GSON = new Gson();

    private PowerItems() {
    }

    public static ItemStack newspaper(PressBook.Issue i) {
        ItemStack s = new ItemStack(PowerContent.NEWSPAPER.get());
        s.set(PowerContent.ISSUE.get(), GSON.toJson(i));
        s.set(DataComponents.ITEM_NAME, PowerText.paper(i));
        s.set(DataComponents.LORE, new ItemLore(List.of(line(Component.translatable("realms_economy.press.no_day", i.no, i.day), ChatFormatting.GRAY))));
        return s;
    }

    /** Správa, ktorú mesto zatiaľ nevie. */
    public static ItemStack pigeon(PressBook.Story story) {
        ItemStack s = new ItemStack(PowerContent.PIGEON_MESSAGE.get());
        s.set(DataComponents.LORE, new ItemLore(List.of(line(PowerText.story(story, "title"), ChatFormatting.GOLD),
                line(Component.translatable("item.realms_economy.pigeon_message.hint"), ChatFormatting.GRAY))));
        return s;
    }

    private static Component line(net.minecraft.network.chat.MutableComponent c, ChatFormatting f) { return c.withStyle(st -> st.withItalic(false).withColor(f)); }

    public static PressBook.@Nullable Issue issue(String json) {
        try {
            return json.isEmpty() ? null : GSON.fromJson(json, PressBook.Issue.class);
        } catch (com.google.gson.JsonParseException e) {
            return null;
        }
    }

    public static String json(PressBook.Issue i) { return GSON.toJson(i); }

    public static class Newspaper extends Item {
        public Newspaper(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            String json = player.getItemInHand(hand).getOrDefault(PowerContent.ISSUE.get(), "");
            if (json.isEmpty()) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) PowerMenu.open(sp, PowerMenu.Kind.READ, null, null, json);
            return InteractionResult.SUCCESS;
        }
    }

    /** Pečať funguje len operátorovi; u kohokoľvek iného sa rozpadne. */
    public static class Seal extends Item {
        public Seal(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) PowerMenu.open(sp, PowerMenu.Kind.SEAL, null, null, sk.realms.economy.world.MightService.aimed(sp));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            if (owner instanceof ServerPlayer sp && !PowerService.operator(sp)) stack.setCount(0);
        }
    }
}

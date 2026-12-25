package sk.realms.elite.dimen;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Astroláb nekonečna: mapa siete brán. Moc Dimenzionistu od neho nezávisí a v cudzej ruke nič neukáže. */
public class AstrolabeItem extends Item {
    public AstrolabeItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            if (DimenService.is(sp)) DimenMenu.open(sp);
            else DimenService.say(sp, "astrolabe.silent");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.realms_elite.astrolabe.text").withStyle(ChatFormatting.GRAY));
    }
}

package sk.realms.elite.home;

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
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.ReignContent;

/** Predmet z police. Kým v ňom amok nie je, Argos ho pravým klikom privolá: pierko vletí rovno doň. Ďalej funguje ako každý predmet s pierkom. */
public final class RelicItem extends Item {
    public final Relic relic;

    public RelicItem(Relic relic, Properties p) {
        super(p);
        this.relic = relic;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).has(ReignContent.LINK.get())) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Plumes.call(sp, relic.senti);
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("realms_elite.relic." + (stack.has(ReignContent.LINK.get()) ? "full" : "empty"), Component.translatable("realms_elite.senti." + relic.senti.key())).withStyle(ChatFormatting.GRAY));
    }
}

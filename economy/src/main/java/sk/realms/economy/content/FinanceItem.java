package sk.realms.economy.content;

import java.util.function.Consumer;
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
import sk.realms.economy.menu.FinanceMenu;

/** Papiere míľnika 2: nákladný list a upomienka otvoria príslušné okno. */
public class FinanceItem extends Item {
    private final FinanceMenu.Kind kind;
    private final String hint;

    public FinanceItem(Properties properties, FinanceMenu.Kind kind, String hint) {
        super(properties);
        this.kind = kind;
        this.hint = hint;
    }

    public FinanceMenu.Kind kind() { return kind; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) FinanceMenu.open(sp, kind, null, null, this);
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(hint).withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** Papiere zrušenej poisťovne zo starých svetov: ostali na pamiatku, nič neotvoria. */
    public static class Relic extends FinanceItem {
        public Relic(Properties properties) { super(properties, FinanceMenu.Kind.TRADE, "item.realms_economy.insurance_relic.hint"); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) { return InteractionResult.PASS; }
    }
}

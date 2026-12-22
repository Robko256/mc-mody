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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.world.FinanceWorld;

/** Papiere míľnika 2: poistná zmluva, nákladný list a upomienka otvoria príslušné okno; zápisník robí obhliadku domu. */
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

    /** Zápisník obhliadky: dva rohy označia jednu časť domu, v kľaku sa rozpísaná obhliadka zmaže. */
    public static class Notebook extends FinanceItem {
        public Notebook(Properties properties) {
            super(properties, FinanceMenu.Kind.INSURANCE, "item.realms_economy.survey_notebook.hint");
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getPlayer() instanceof ServerPlayer sp) FinanceWorld.mark(sp, context.getClickedPos());
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) FinanceWorld.clearSurvey(sp);
                else sp.sendSystemMessage(Component.translatable("realms_economy.survey.help"), true);
            }
            return InteractionResult.SUCCESS;
        }
    }
}

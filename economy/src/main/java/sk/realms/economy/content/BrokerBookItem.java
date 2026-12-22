package sk.realms.economy.content;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import sk.realms.economy.menu.ExchangeMenu;

/** Maklérska kniha: kurzy, fondy a portfólio odkiaľkoľvek; obchod s akciami ide cez makléra na ďalší deň. */
public class BrokerBookItem extends Item {
    public BrokerBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> ExchangeMenu.remote(id, inventory),
                    Component.translatable("container.realms_economy.broker_book")));
            if (sp.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(sp);
        }
        return InteractionResult.SUCCESS;
    }
}

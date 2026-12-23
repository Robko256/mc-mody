package sk.realms.governance.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import sk.realms.governance.world.GovService;

/** Štátna pečať: hlava štátu ňou spravuje svoj štát odkiaľkoľvek. Predmet sám žiadnu moc nenesie. */
public class SealItem extends Item {
    public SealItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) GovService.openSeal(sp);
        return InteractionResult.SUCCESS;
    }
}

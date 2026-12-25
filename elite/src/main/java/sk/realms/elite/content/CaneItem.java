package sk.realms.elite.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import sk.realms.elite.world.EliteService;

/**
 * Palica zakladateľa. Hmyz v nej len prenáša (najviac tri kusy) a sama nie je zdrojom moci: obsah je v zázname Elity,
 * predmet je len jeho kópia. Klik na premenený hmyz ho vloží, klik do vzduchu jeden vypustí, klik v zakrádaní spustí premenu.
 */
public class CaneItem extends Item {
    public CaneItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) EliteService.change(sp);
            else EliteService.release(sp);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }
}

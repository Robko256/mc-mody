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
 * predmet je len jeho kópia. Klik na premenený hmyz ho vloží, ľavý klik seká skrytou čepeľou, klik v zakrádaní spustí premenu,
 * klik na človeka v zakrádaní ho vtiahne do Astrálu ({@link sk.realms.elite.astral.Meeting}).
 */
public class CaneItem extends Item {
    public CaneItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // Hneď po odvete štítu drží zakrádanie aj pravé tlačidlo; vtedy nemá meniť podobu.
        if (FanItem.shut(player)) return InteractionResult.PASS;
        // Na hviezde Dvora pravý klik vypustí moru k Supreme (docs/elite/18).
        if (!player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && sk.realms.elite.supreme.SupremeService.onStar(player, sk.realms.elite.supreme.SupremeService.CENTRE)) {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            return sk.realms.elite.supreme.SupremeService.call(sp) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp) {
            // V spojení to isté gesto, ktorým sa začalo, ho aj ukončí.
            if (sp.isShiftKeyDown() && sk.realms.elite.astral.Meeting.host(sp)) sk.realms.elite.astral.Meeting.end(sp.level().getServer());
            else if (sp.isShiftKeyDown()) EliteService.change(sp);
            // Bez zakrádania patrí pravý klik vejáru v druhej ruke.
            else return InteractionResult.PASS;
            return InteractionResult.SUCCESS_SERVER;
        }
        return player.isShiftKeyDown() ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}

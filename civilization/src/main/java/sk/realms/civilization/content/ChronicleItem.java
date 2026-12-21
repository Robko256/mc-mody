package sk.realms.civilization.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import sk.realms.civilization.world.CivilizationService;

/** Kronika osady – prenosný prístup k správe vlastnej osady (rovnaký prehľad ako radnica, kdekoľvek). */
public class ChronicleItem extends Item {
    public ChronicleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) CivilizationService.openChronicle(sp);
        return InteractionResult.SUCCESS;
    }
}

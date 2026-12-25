package sk.realms.religion.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import sk.realms.religion.core.God;
import sk.realms.religion.world.CultService;

/** Pečať krypty: klik na zem určí, kde bude stáť chatrč nad kryptou (vykope sa v smere pohľadu); od 3. úrovne krycí obchod biskupa v meste. */
public class CryptSealItem extends Item {
    private final God god;

    public CryptSealItem(Properties properties, God god) {
        super(properties);
        this.god = god;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel level) || !(c.getPlayer() instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!CultService.commands(sp, god)) {
            CultService.say(sp, "refusal.not_yours");
            return InteractionResult.FAIL;
        }
        if (!CultService.place(sp, level, c.getClickedPos())) return InteractionResult.FAIL;
        c.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }
}

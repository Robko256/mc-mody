package sk.realms.elite.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import sk.realms.elite.reign.Flight;
import sk.realms.elite.reign.Plumes;

/** Vejár z pávích pierok: kým ho drží otvorený pred sebou, zastaví, čo príde spredu ({@link Plumes}). Pierka v ňom sú záznam, nie predmety. */
public class FanItem extends Item {
    public FanItem(Properties properties) { super(properties); }

    /** Vejár sa práve zavrel po odvete a ešte sa nedá otvoriť. */
    public static boolean shut(Player player) { return player.getCooldowns().isOnCooldown(new net.minecraft.world.item.ItemStack(EliteContent.FAN.get())); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            // V zakrádaní sa za chrbtom roztvorí pávie koleso.
            if (player instanceof ServerPlayer sp) Plumes.wheel(sp);
            return InteractionResult.SUCCESS;
        }
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer sp) {
            Flight.glide(sp, false);
            Plumes.opened(sp);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
}

package sk.realms.civilization.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Site;

/** Podnapitosť hráča 0–100 %. Od 60 % sa točí hlava, pri 100 % hráč vypadne a preberie sa pred najbližšou krčmou. */
public final class Drunkenness {
    static final int DIZZY = 60, AFTER = 45;

    private Drunkenness() {
    }

    public static int of(ServerPlayer player) { return player.getData(CivContent.DRUNK.get()); }

    public static void drink(ServerPlayer player, int strength) {
        int now = of(player) + strength;
        if (now >= 100) {
            blackout(player);
            return;
        }
        player.setData(CivContent.DRUNK.get(), now);
        player.sendOverlayMessage(Component.translatable("realms_civilization.drunk.level", now));
        effects(player, now);
    }

    /** Každých päť sekúnd vyprchá jedno percento. */
    public static void tick(ServerPlayer player) {
        int now = of(player);
        if (now <= 0) return;
        player.setData(CivContent.DRUNK.get(), now - 1);
        effects(player, now - 1);
    }

    private static void effects(ServerPlayer player, int now) {
        if (now < DIZZY) return;
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 0, false, false, true));
    }

    private static void blackout(ServerPlayer player) {
        player.setData(CivContent.DRUNK.get(), AFTER);
        ServerLevel level = player.level();
        Site best = null;
        if (level.dimension() == Level.OVERWORLD) for (Site x : CivilizationService.state(level.getServer()).sites()) {
            if (!x.done() || x.kind() != Blueprint.Kind.TAVERN || x.origin().distSqr(player.blockPosition()) > 256 * 256) continue;
            if (best == null || x.origin().distSqr(player.blockPosition()) < best.origin().distSqr(player.blockPosition())) best = x;
        }
        if (best != null) {
            BlockPos at = CivilizationService.spawnSpot(level, Blueprint.get(best.plan()).entrance(best.origin(), best.facing()), 0);
            player.stopRiding();
            player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        }
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 120, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 400, 1, false, false, true));
        long lost = best == null ? 0 : MoneyService.rob(player, CivilizationService.state(level.getServer()).settlement(best.settlement()));
        if (lost > 0) player.sendSystemMessage(Component.translatable("realms_civilization.drunk.robbed", lost));
        player.sendSystemMessage(Component.translatable(best == null ? "realms_civilization.drunk.blackout" : "realms_civilization.drunk.blackout_tavern"));
    }
}

package sk.realms.elite.arts;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.economy.guide.Guide;
import sk.realms.elite.judge.JudgeService;

/** Udalosti sveta pre spoločné činy členov a ich kapitola v sprievodcovi. */
public final class ArtsEvents {
    private ArtsEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> Arts.tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> Arts.reset());
        bus.addListener(EntityTickEvent.Pre.class, e -> {
            if (!e.getEntity().level().isClientSide() && Arts.frozen(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) Arts.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) Arts.stop(sp);
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) Arts.stop(sp);
        });
        bus.addListener(LivingFallEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && Arts.landsSoftly(sp)) e.setCanceled(true);
        });
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            if (Brawl.refuses(e.getEntity(), e.getNewAboutToBeSetTarget())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity().level().isClientSide()) return;
            var by = e.getSource().getEntity();
            // Bábka svojmu pánovi neublíži, ani keď ho zasiahne omylom.
            if (by instanceof LivingEntity who && e.getEntity() instanceof ServerPlayer sp && Brawl.serves(who, sp)) e.setCanceled(true);
            if (Arts.quiet || e.isCanceled()) return;
            LawArts.incoming(e, by);
            if (!e.isCanceled()) RiftArts.incoming(e, by);
        });
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && e.getSource().getEntity() instanceof LivingEntity by && by != sp && e.getHealthDamage() > 0 && JudgeService.is(sp)) LawArts.wronged(by, e.getHealthDamage());
        });
        Guide.add(new Guide.Chapter("realms_elite.arts.guide", List.of(
                Guide.step("strike", p -> Arts.used(p, Act.STRIKE)),
                Guide.step("crowd", p -> Arts.used(p, Act.CROWD)),
                Guide.step("finish", p -> Arts.used(p, Act.FINISH)),
                Guide.step("dash", p -> Arts.used(p, Act.DASH)),
                Guide.tip("wheel"))).after(p -> Arts.seat(p) != null));
        Guide.secret("realms_elite.arts.guide");
    }
}

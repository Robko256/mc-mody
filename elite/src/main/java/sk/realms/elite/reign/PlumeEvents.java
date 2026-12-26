package sk.realms.elite.reign;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.content.KeepsakeItem;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.world.EliteService;

/** Udalosti hry, cez ktoré fungujú palica, vejár, predmety s pierkom a slabiny amokov. */
final class PlumeEvents {
    private static final java.util.Map<LivingEntity, net.minecraft.world.entity.Entity> DYING = new java.util.HashMap<>();

    private PlumeEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp) || !EliteService.founder(sp) || e.getAmount() <= 0) return;
            if (Plumes.ward(sp, e.getSource(), e.getAmount())) e.setCanceled(true);
        });
        // Koho zabije on alebo jeho bytosť, ten sa rozpadne na hmotu, nie na obláčik; korisť po ňom ostane.
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> {
            LivingEntity dead = e.getEntity();
            if (e.isCanceled() || dead.level().isClientSide() || dead instanceof net.minecraft.world.entity.player.Player || dead instanceof FormEntity || dead.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return;
            var by = e.getSource().getEntity();
            if (by instanceof FormEntity || by instanceof ServerPlayer sp && EliteService.founder(sp) && EliteService.magic(sp)) DYING.put(dead, by);
        });
        bus.addListener(ServerTickEvent.Post.class, e -> {
            if (DYING.isEmpty()) return;
            DYING.forEach((dead, by) -> {
                if (dead.isRemoved()) return;
                Beasts.vanish(dead, by instanceof FormEntity ? by : null);
                dead.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            });
            DYING.clear();
        });
        // Otvorený vejár zastaví aj cudzie moci, ktoré prichádzajú ako účinky.
        bus.addListener(MobEffectEvent.Applicable.class, e -> {
            if (Plumes.warding(e.getEntity()) && e.getEffectInstance() != null && e.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        });
        bus.addListener(AttackEntityEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (!sp.getMainHandItem().is(EliteContent.CANE.get()) || !EliteService.acting(sp) || !(e.getTarget() instanceof LivingEntity)) return;
            e.setCanceled(true);
            Plumes.slash(sp);
        });
        bus.addListener(EventPriority.HIGH, PlayerInteractEvent.EntityInteract.class, e -> {
            if (command(e.getEntity(), e.getHand(), e.getItemStack())) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            if (e.getHand() == InteractionHand.MAIN_HAND && e.getItemStack().has(ReignContent.RELIC.get()) && e.getEntity() instanceof ServerPlayer giver && Mights.hand(giver, e.getTarget(), e.getItemStack())) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS_SERVER);
                return;
            }
            // V zakrádaní s prázdnou rukou vezme človeku drobnosť; húsenica podľa nej nájde majiteľa.
            if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer sp) || !sp.isShiftKeyDown() || !e.getItemStack().isEmpty() || !EliteService.acting(sp) || e.getTarget() instanceof FormEntity) return;
            var who = e.getTarget() instanceof ServerPlayer ? null : Folk.of(e.getTarget());
            if (who == null) return;
            Folk.Person p = Folk.find(sp.level().getServer(), who);
            if (p == null) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (sp.getInventory().contains(s -> KeepsakeItem.of(s, who))) return;
            ReignService.give(sp, KeepsakeItem.create(who, p.name()));
            Plumes.say(sp, "keepsake", Folk.name(p.name()));
        });
        bus.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickItem.class, e -> {
            if (!command(e.getEntity(), e.getHand(), e.getItemStack())) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        });
        bus.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (!command(e.getEntity(), e.getHand(), e.getItemStack())) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        });
        // Koho ovládlo koleso alebo koho pomýlila cudzia podoba, ten naňho nezaútočí; kto od neho dostal ranu, ten vie svoje.
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent.class, e -> {
            if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer sp) || !EliteService.founder(sp)) return;
            if (Mights.wheel(sp.level().getServer()) || Shape.on(sp) && e.getEntity().getLastHurtByMob() != sp) e.setCanceled(true);
        });
        bus.addListener(net.neoforged.neoforge.event.entity.EntityEvent.Size.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.connection != null && Shape.size(sp) != null && !sp.isSleeping()) e.setNewSize(Shape.size(sp));
        });
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingFallEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && EliteService.acting(sp) && EliteService.magic(sp)) e.setCanceled(true);
        });
        bus.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking.class, e -> {
            if (e.getEntity() instanceof ServerPlayer watcher && e.getTarget() instanceof ServerPlayer seen) Shape.seen(watcher, seen);
        });
        bus.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && EliteService.founder(sp)) Shape.reset();
        });
        bus.addListener(ServerChatEvent.class, e -> {
            if (Eyes.said(e.getPlayer(), e.getRawText()) || Mights.said(e.getPlayer(), e.getRawText())) {
                e.setCanceled(true);
                return;
            }
            if (Sentis.said(e.getPlayer(), e.getRawText())) e.setCanceled(true);
        });
        bus.addListener(CanPlayerSleepEvent.class, e -> {
            if (!Sentis.sleepless(e.getEntity())) return;
            e.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            e.getEntity().sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_elite.senti.sleepless"));
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            var b = e.getPlacedBlock().getBlock();
            if (e.getEntity() instanceof ServerPlayer sp) Sentis.placed(sp, e.getPos());
            if (e.getEntity() instanceof ServerPlayer sp && (b instanceof net.minecraft.world.level.block.VegetationBlock || b instanceof net.minecraft.world.level.block.BonemealableBlock && !(b instanceof net.minecraft.world.level.block.GrassBlock))) Sentis.planted(sp);
        });
    }

    /** Klik s predmetom, v ktorom je pierko. */
    private static boolean command(Player player, InteractionHand hand, ItemStack stack) {
        if (!stack.has(ReignContent.LINK.get()) || stack.is(ReignContent.ULTRAKUMA.get()) || stack.is(ReignContent.AMOK.get())) return false;
        // Klient odkaz nepozná; server mŕtvy odkaz pustí ako obyčajný predmet.
        if (!(player instanceof ServerPlayer sp)) return true;
        Servant s = Sentis.linked(sp.level().getServer(), stack);
        if (s == null) {
            stack.remove(ReignContent.LINK.get());
            stack.remove(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE);
            return false;
        }
        if (hand == InteractionHand.MAIN_HAND || !sp.getMainHandItem().has(ReignContent.LINK.get())) Sentis.order(sp, s);
        return true;
    }
}

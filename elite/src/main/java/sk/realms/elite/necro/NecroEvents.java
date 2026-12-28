package sk.realms.elite.necro;

import java.util.Locale;
import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.economy.world.PowerService;

/** Udalosti sveta pre Nekromanta: duše padlých, puto vojakov, pravidlá zranenia a príkaz {@code /elita nekromant}. */
public final class NecroEvents {
    private NecroEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> NecroService.tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> NecroService.reset());
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                NecroService.heft(sp);
                NecroService.hud(sp);
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && NecroService.is(sp)) NecroArmy.recallAll(sp.level().getServer());
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && !e.isEndConquered()) NecroService.respawned(sp);
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && NecroService.is(sp)) NecroArmy.followAcross(sp);
        });
        bus.addListener(LivingEquipmentChangeEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && e.getSlot() == net.minecraft.world.entity.EquipmentSlot.MAINHAND && (NecroService.is(sp) || e.getTo().is(NecroContent.SCYTHE.get()) || e.getFrom().is(NecroContent.SCYTHE.get()))) NecroService.heft(sp);
        });
        body(bus);
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, NecroEvents::damage);
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> {
            LivingEntity dead = e.getEntity();
            if (dead.level().isClientSide()) return;
            Bond b = Bond.of(dead);
            if (b != null && dead instanceof Mob m) NecroArmy.fell(m, b);
            else NecroService.died(dead);
            if (dead instanceof ServerPlayer sp && NecroService.is(sp)) NecroArmy.recallAll(sp.level().getServer());
        });
        bus.addListener(LivingDropsEvent.class, e -> {
            if (Bond.of(e.getEntity()) != null) e.setCanceled(true);
            // Kosa z mŕtveho Nekromanta nevypadne, vráti sa s ním.
            else if (e.getEntity() instanceof ServerPlayer sp && NecroService.is(sp)
                    && e.getDrops().removeIf(i -> ScytheItem.valid(i.getItem(), NecroService.necro(sp.level().getServer())))) NecroService.carry(sp);
        });
        bus.addListener(LivingExperienceDropEvent.class, e -> {
            if (Bond.of(e.getEntity()) != null) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.EntityInteract.class, NecroEvents::interact);
        bus.addListener(RegisterCommandsEvent.class, NecroEvents::commands);
    }

    private static void body(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof Mob m) {
                Bond b = Bond.of(m);
                if (b != null && !NecroArmy.joined(m, b, level)) e.setCanceled(true);
            }
        });
        bus.addListener(EntityLeaveLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof Mob m) {
                Bond b = Bond.of(m);
                if (b != null) NecroArmy.left(m, b);
            }
        });
        bus.addListener(EntityTravelToDimensionEvent.class, e -> {
            if (Bond.of(e.getEntity()) != null) e.setCanceled(true);
        });
        bus.addListener(MobDespawnEvent.class, e -> {
            if (Bond.of(e.getEntity()) != null) e.setResult(MobDespawnEvent.Result.DENY);
        });
        // Vojak sa nezmení na utopenca a dedinčan zabitý armádou sa nezmení na zombie: počet vojakov určuje len záznam.
        bus.addListener(LivingConversionEvent.Pre.class, e -> {
            if (Bond.of(e.getEntity()) != null || Bond.of(e.getEntity().getLastHurtByMob()) != null) e.setCanceled(true);
        });
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            LivingEntity mob = e.getEntity(), target = e.getNewAboutToBeSetTarget();
            if (target == null || mob.level().isClientSide()) return;
            if (Bond.of(mob) != null) {
                if (!NecroArmy.ordering()) e.setCanceled(true);
            } else if (target instanceof ServerPlayer sp) {
                // Divokí nemŕtvi si Nekromanta nevšímajú, kým im sám neublíži.
                if (mob.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD) && mob.getType() != EntityType.WITHER && mob.getLastHurtByMob() != sp && NecroService.is(sp)) e.setCanceled(true);
            } else if (Bond.of(target) != null && target instanceof Mob unit && unit.getTarget() != mob && mob.getLastHurtByMob() != target) {
                // Golem ani stráž neútočia na vojaka, ktorý nikomu neubližuje.
                e.setCanceled(true);
            }
        });
    }

    private static void damage(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        DamageSource source = e.getSource();
        Entity attacker = source.getEntity();
        Bond hurt = Bond.of(victim), by = Bond.of(attacker);
        if (hurt != null && victim instanceof Mob m && NecroArmy.rising(m, hurt) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setCanceled(true);
            return;
        }
        if (by != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(by.owner());
            if (!NecroArmy.allowed(owner, victim)) e.setCanceled(true);
            return;
        }
        if (attacker instanceof ServerPlayer sp) {
            if (hurt != null && hurt.owner().equals(sp.getUUID())) e.setCanceled(true);
            else if (source.getDirectEntity() == sp && sp.getMainHandItem().is(NecroContent.SCYTHE.get()) && !NecroService.armed(sp)) e.setAmount(Math.min(1, e.getAmount()));
        }
    }

    private static void interact(PlayerInteractEvent.EntityInteract e) {
        Bond b = Bond.of(e.getTarget());
        if (b == null || !(e.getTarget() instanceof Mob m)) return;
        Player p = e.getEntity();
        boolean mine = b.owner().equals(p.getUUID());
        // Na kostrového koňa Nekromant nasadne prázdnou rukou ako na skroteného.
        if (mine && m instanceof AbstractHorse && e.getItemStack().isEmpty() && !p.isShiftKeyDown()) return;
        e.setCanceled(true);
        boolean done = mine && p instanceof ServerPlayer sp && NecroArmy.equip(sp, m, e.getItemStack());
        e.setCancellationResult(done ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS);
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("nekromant")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), NecroService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            // Skúšajúci zakladateľ hráčovi ustúpi.
                            sk.realms.elite.trial.Trial.yield(c.getSource().getServer(), sk.realms.elite.trial.Trial.NECROMANCER, p);
                            return answer(c.getSource(), NecroService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(net.minecraft.commands.CommandSourceStack source, Necro.Refusal r, String done, Object... args) {
        if (r != Necro.Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.necro.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.necro.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

package sk.realms.elite.dimen;

import com.mojang.brigadier.Command;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.trial.Member;
import sk.realms.elite.trial.Trial;

/** Udalosti sveta pre Dimenzionistu, príkaz {@code /elita dimenzionista} a pozícia v skúšaní členov. */
public final class DimenEvents {
    private DimenEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> {
            Powers.tick(e.getServer());
            Gates.tick(e.getServer());
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            Powers.reset();
            Gates.reset();
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            DimenService.visited(sp);
            DimenService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && DimenService.is(sp)) {
                Powers.stop();
                Gates.unfold(sp.level().getServer());
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) DimenService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) DimenService.visited(sp);
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && DimenService.is(sp)) Powers.stop();
        });
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && e.getHealthDamage() > 0) Powers.struck(sp);
        });
        // Perla, chorus ani enderman neprejdú kotvou a z klietky sa nedá odskočiť. Príkazy operátora platia vždy.
        bus.addListener(EntityTeleportEvent.class, DimenEvents::teleport);
        bus.addListener(EntityTeleportEvent.EnderPearl.class, DimenEvents::teleport);
        bus.addListener(EntityTeleportEvent.EnderEntity.class, DimenEvents::teleport);
        bus.addListener(EntityTeleportEvent.ItemConsumption.class, DimenEvents::teleport);
        bus.addListener(RegisterCommandsEvent.class, DimenEvents::commands);
        Trial.add(Trial.DIMENSIONIST, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Dimen.Refusal r = DimenService.appoint(sp);
                return r == Dimen.Refusal.NONE || r == Dimen.Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { DimenService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { DimenMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return DimenService.dimen(server).id(); }
        });
    }

    private static void teleport(EntityTeleportEvent e) {
        if (e.isCanceled() || !(e.getEntity().level() instanceof ServerLevel level)) return;
        if (Powers.caged(e.getEntity()) || DimenService.anchored(level, e.getPrevX(), e.getPrevY(), e.getPrevZ()) || DimenService.anchored(e.getTargetLevel(), e.getTargetX(), e.getTargetY(), e.getTargetZ())) {
            e.setCanceled(true);
            if (e.getEntity() instanceof ServerPlayer sp) DimenService.say(sp, "refusal.anchor");
        }
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("dimenzionista")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), DimenService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            Trial.yield(c.getSource().getServer(), Trial.DIMENSIONIST, p);
                            return answer(c.getSource(), DimenService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(CommandSourceStack source, Dimen.Refusal r, String done, Object... args) {
        if (r != Dimen.Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.dimen.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.dimen.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

package sk.realms.elite.architect;

import com.mojang.brigadier.Command;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.trial.Member;
import sk.realms.elite.trial.Trial;

/** Udalosti sveta pre Architekta, príkaz {@code /elita architekt} a pozícia v skúšaní členov. */
public final class ArchitectEvents {
    private ArchitectEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> Psyche.tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> Psyche.reset());
        bus.addListener(EntityTickEvent.Pre.class, e -> {
            if (!e.getEntity().level().isClientSide() && Psyche.frozen(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            if (e.getNewAboutToBeSetTarget() != null && Psyche.holds(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(LivingIncomingDamageEvent.class, e -> {
            if (e.getSource().getEntity() != null && !(e.getSource().getEntity() instanceof ServerPlayer) && Psyche.holds(e.getSource().getEntity())) e.setCanceled(true);
        });
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (!e.getEntity().level().isClientSide() && e.getHealthDamage() > 0) Psyche.hurt(e.getEntity());
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && ArchitectService.is(sp)) Psyche.stop(sp.level().getServer());
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) ArchitectService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && ArchitectService.is(sp)) ArchitectService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && ArchitectService.is(sp)) Psyche.stop(sp.level().getServer());
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && ArchitectService.is(sp)) Psyche.stop(sp.level().getServer());
        });
        bus.addListener(MindEvent.class, e -> {
            if (e.kind() != MindEvent.Kind.GONE) return;
            ArchitectService.architect(e.server()).gone(e.person().toString());
            ArchitectService.dirty(e.server());
        });
        bus.addListener(RegisterCommandsEvent.class, ArchitectEvents::commands);
        Trial.add(Trial.MIND_ARCHITECT, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Architect.Refusal r = ArchitectService.appoint(sp);
                return r == Architect.Refusal.NONE || r == Architect.Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { ArchitectService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { ArchitectMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return ArchitectService.architect(server).id(); }
        });
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("architekt")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), ArchitectService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            Trial.yield(c.getSource().getServer(), Trial.MIND_ARCHITECT, p);
                            return answer(c.getSource(), ArchitectService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(CommandSourceStack source, Architect.Refusal r, String done, Object... args) {
        if (r != Architect.Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.architect.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.architect.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

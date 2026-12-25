package sk.realms.elite.phantom;

import com.mojang.brigadier.Command;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.trial.Member;
import sk.realms.elite.trial.Trial;

/** Udalosti sveta pre Prízraka, príkaz {@code /elita prizrak} a pozícia v skúšaní členov. */
public final class PhantomEvents {
    private PhantomEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        Minds.addGuise(PhantomService::guise);
        bus.addListener(ServerTickEvent.Post.class, e -> Guile.tick(e.getServer()));
        bus.addListener(ServerStoppingEvent.class, e -> Guile.stop());
        bus.addListener(ServerStoppedEvent.class, e -> Guile.reset());
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (PhantomService.is(sp)) PhantomService.show(sp);
            else {
                ServerPlayer him = PhantomService.player(sp.level().getServer());
                if (him != null) PhantomService.show(him, sp);
            }
            PhantomService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && PhantomService.is(sp)) Guile.stop();
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && PhantomService.is(sp)) {
                PhantomService.show(sp);
                PhantomService.hud(sp);
            }
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && PhantomService.is(sp)) {
                Guile.stop();
                PhantomService.show(sp);
                PhantomService.hud(sp);
            }
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp) || !PhantomService.is(sp)) return;
            Guile.stop();
            Guile.unmask(sp, true);
        });
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getHealthDamage() <= 0) return;
            // Tvár strhne len útok, nie pád ani hlad.
            if (e.getEntity() instanceof ServerPlayer sp && e.getSource().getEntity() != null && e.getSource().getEntity() != sp && PhantomService.is(sp) && PhantomService.phantom(sp.level().getServer()).worn != 0) {
                PhantomService.say(sp, "torn");
                Guile.unmask(sp, true);
            }
            if (e.getSource().getEntity() instanceof ServerPlayer sp && sp != e.getEntity() && PhantomService.is(sp)) Guile.reveal(sp);
        });
        bus.addListener(AttackEntityEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && PhantomService.is(sp)) Guile.reveal(sp);
        });
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            if (e.getEntity() instanceof Mob m && e.getNewAboutToBeSetTarget() instanceof ServerPlayer sp && PhantomService.is(sp) && Guile.unseen(m, sp)) e.setCanceled(true);
        });
        bus.addListener(RegisterCommandsEvent.class, PhantomEvents::commands);
        Trial.add(Trial.PHANTOM, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Phantom.Refusal r = PhantomService.appoint(sp);
                return r == Phantom.Refusal.NONE || r == Phantom.Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { PhantomService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { PhantomMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return PhantomService.phantom(server).id(); }
        });
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("prizrak")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), PhantomService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            Trial.yield(c.getSource().getServer(), Trial.PHANTOM, p);
                            return answer(c.getSource(), PhantomService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(CommandSourceStack source, Phantom.Refusal r, String done, Object... args) {
        if (r != Phantom.Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.phantom.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.phantom.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

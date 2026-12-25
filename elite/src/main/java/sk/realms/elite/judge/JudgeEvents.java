package sk.realms.elite.judge;

import com.mojang.brigadier.Command;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.trial.Member;
import sk.realms.elite.trial.Trial;

/** Udalosti sveta pre Sudcu, príkaz {@code /elita sudca} a pozícia v skúšaní členov. */
public final class JudgeEvents {
    private JudgeEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> JudgeService.tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> JudgeService.reset());
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) JudgeService.login(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) JudgeService.logout(sp);
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) JudgeService.hud(sp);
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            Edict.gone(sp);
            JudgeService.hud(sp);
        });
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, Edict::incoming);
        bus.addListener(LivingDamageEvent.Post.class, e -> Edict.struck(e.getEntity(), e.getSource(), e.getHealthDamage()));
        bus.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, e -> {
            if (!e.getEntity().level().isClientSide() && Edict.spare(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(RegisterCommandsEvent.class, JudgeEvents::commands);
        Trial.add(Trial.JUDGE, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Judge.Refusal r = JudgeService.appoint(sp);
                return r == Judge.Refusal.NONE || r == Judge.Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { JudgeService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { JudgeMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return JudgeService.judge(server).id(); }
        });
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("sudca")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), JudgeService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            Trial.yield(c.getSource().getServer(), Trial.JUDGE, p);
                            return answer(c.getSource(), JudgeService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(CommandSourceStack source, Judge.Refusal r, String done, Object... args) {
        if (r != Judge.Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.judge.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.judge.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

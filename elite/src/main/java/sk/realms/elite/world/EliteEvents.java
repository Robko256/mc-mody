package sk.realms.elite.world;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.EliteNetwork;

/** Udalosti hry a príkaz operátora {@code /elita}. */
public final class EliteEvents {
    private EliteEvents() {
    }

    private static int supreme(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String what = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "co");
        boolean ok = sk.realms.elite.supreme.SupremeService.command(c.getSource().getPlayerOrException(), what, n);
        if (ok) c.getSource().sendSuccess(() -> Component.translatable("realms_elite.supreme.command", what), false);
        else c.getSource().sendFailure(Component.translatable("realms_elite.supreme.command.no"));
        return ok ? 1 : 0;
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> {
            EliteService.tick(e.getServer());
            Press.tick(e.getServer());
            sk.realms.elite.astral.AstralService.tick(e.getServer());
            sk.realms.elite.reign.ReignService.tick(e.getServer());
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            EliteService.reset();
            sk.realms.elite.trial.Trial.forget();
            Press.reset();
            sk.realms.elite.astral.AstralService.reset();
            sk.realms.elite.astral.Meeting.reset();
            sk.realms.elite.reign.ReignService.reset();
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                EliteService.restore(sp);
                Press.send(sp);
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) EliteService.restore(sp);
        });
        // Astrálna podoba platí len v Astráli, preto sa pri každej zmene sveta určí znova.
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) EliteService.restore(sp);
        });
        // Zahodená palica alebo vejár sa rozplynie; vráti ich premena alebo okno Elita.
        bus.addListener(net.neoforged.neoforge.event.entity.item.ItemTossEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer sp && EliteService.founder(sp) && EliteService.gear(e.getEntity().getItem())) e.setCanceled(true);
        });
        // Kto začne zakladateľa vidieť, dostane jeho podobu.
        bus.addListener(PlayerEvent.StartTracking.class, e -> {
            if (e.getEntity() instanceof ServerPlayer watcher && e.getTarget() instanceof ServerPlayer seen) {
                int look = EliteService.shown(seen);
                if (look >= 0 || sk.realms.elite.trial.Trial.known(seen)) EliteNetwork.lookTo(watcher, seen, look);
            }
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (sk.realms.elite.astral.AstralService.spare(sp)) e.setCanceled(true);
            else EliteService.died(sp);
        });
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("zakladatel").then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                    Order.Refusal r = EliteService.appoint(p);
                    if (r != Order.Refusal.NONE) {
                        c.getSource().sendFailure(Component.translatable("realms_elite.command." + r.name().toLowerCase(java.util.Locale.ROOT)));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("realms_elite.command.appointed", p.getDisplayName()), true);
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("uvod").requires(s -> s.getPlayer() != null).executes(c -> sk.realms.elite.supreme.Prologue.start(c.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("supreme").requires(s -> s.getPlayer() != null).then(Commands.argument("co", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(new String[] {"zobud", "ciel", "splnene", "zlyhaj", "zvrat", "dovera", "dni", "ticho"}, b))
                        .executes(c -> supreme(c, 0)).then(Commands.argument("cislo", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 112)).executes(c -> supreme(c, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "cislo"))))))
                .then(Commands.literal("obnova").executes(c -> {
                    int n = sk.realms.elite.reign.Ruins.restore(c.getSource().getServer());
                    if (n == 0) {
                        c.getSource().sendFailure(Component.translatable("realms_elite.command.no_ruins"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("realms_elite.command.ruins", n), true);
                    return n;
                }))
                .then(Commands.literal("uvolni").executes(c -> {
                    Order.Refusal r = EliteService.dismiss(c.getSource().getServer());
                    if (r != Order.Refusal.NONE) {
                        c.getSource().sendFailure(Component.translatable("realms_elite.command.empty"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("realms_elite.command.dismissed"), true);
                    return Command.SINGLE_SUCCESS;
                }))));
    }
}

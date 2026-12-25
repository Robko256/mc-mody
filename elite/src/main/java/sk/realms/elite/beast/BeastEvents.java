package sk.realms.elite.beast;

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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.trial.Member;
import sk.realms.elite.trial.Trial;

/** Udalosti sveta pre Vládcu svorky, príkaz {@code /elita vladca} a pozícia v skúšaní členov. */
public final class BeastEvents {
    private BeastEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> Wild.tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> {
            Pack.reset();
            Wild.reset();
        });
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof Mob m && Kin.of(m) instanceof Kin k && !Pack.joined(m, k, level)) e.setCanceled(true);
        });
        bus.addListener(EntityLeaveLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof Mob m && Kin.of(m) instanceof Kin k) Pack.left(m, k);
        });
        // Zver naňho nikdy nezaútočí; člen svorky ide len na toho, koho mu určí svorka.
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            LivingEntity t = e.getNewAboutToBeSetTarget();
            if (t == null || !(e.getEntity() instanceof Mob m)) return;
            if (Kin.of(m) != null ? !Pack.ordering() : BeastService.lord(t) && BeastService.beast(m)) e.setCanceled(true);
        });
        bus.addListener(LivingIncomingDamageEvent.class, BeastEvents::incoming);
        bus.addListener(LivingDamageEvent.Post.class, BeastEvents::hurt);
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> {
            if (e.getEntity().level().isClientSide()) return;
            if (e.getEntity() instanceof Mob m && Kin.of(m) instanceof Kin k) Pack.fell(m, k);
            if (e.getSource().getEntity() instanceof Mob m && Kin.of(m) != null) Pack.won(m);
            if (e.getEntity() instanceof ServerPlayer sp && BeastService.is(sp)) Wild.stop(sp.level().getServer());
        });
        bus.addListener(BreakBlockEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer p && (e.getState().is(BlockTags.LOGS) || e.getState().is(BlockTags.LEAVES))) Wild.trespass(p, e.getPos().getCenter());
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                back(sp);
                Wild.border(sp);
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && BeastService.is(sp)) back(sp);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && BeastService.is(sp)) Wild.stop(sp.level().getServer());
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp) || !BeastService.is(sp)) return;
            Pack.followAcross(sp);
            BeastService.show(sp);
            BeastService.hud(sp);
        });
        bus.addListener(PlayerEvent.StartTracking.class, e -> {
            if (e.getTarget() instanceof ServerPlayer seen && e.getEntity() instanceof ServerPlayer watcher && BeastService.is(seen) && !sk.realms.elite.world.EliteService.founder(seen))
                sk.realms.elite.net.EliteNetwork.lookTo(watcher, seen, BeastService.look(seen.level().getServer()));
        });
        bus.addListener(RegisterCommandsEvent.class, BeastEvents::commands);
        Trial.add(Trial.PACK_LORD, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Refusal r = BeastService.appoint(sp);
                return r == Refusal.NONE || r == Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { BeastService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { BeastMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return BeastService.record(server).id(); }

            @Override
            public int color(MinecraftServer server) { return BeastService.record(server).form(Wild.worn()) == 0 ? 0 : 1; }

            @Override
            public void color(ServerPlayer sp, int color) {
                MinecraftServer server = sp.level().getServer();
                BeastService.record(server).alpha = color > 0;
                BeastService.dirty(server);
                BeastService.strength(sp);
                BeastService.show(sp);
            }

            @Override
            public int look(MinecraftServer server) { return BeastService.look(server); }
        });
    }

    private static void back(ServerPlayer sp) {
        if (BeastService.is(sp)) {
            BeastService.strength(sp);
            BeastService.show(sp);
        }
        BeastService.hud(sp);
    }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        // Vlastných nezraní ani omylom.
        if (e.getSource().getEntity() instanceof ServerPlayer sp && BeastService.is(sp) && Kin.of(e.getEntity()) != null) {
            e.setCanceled(true);
            return;
        }
        if (e.getSource().getEntity() instanceof ServerPlayer sp && BeastService.is(sp)) {
            if (Wild.worn() == Aspect.EMBER) e.getEntity().igniteForSeconds(5);
            // V boji lieta ťažko.
            if (Wild.worn() == Aspect.WINGS && sp.getAbilities().flying) e.setAmount(e.getAmount() * 0.5F);
        }
        if (e.getEntity() instanceof ServerPlayer sp && BeastService.is(sp) && Wild.worn() == Aspect.DEEP && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) e.setAmount(e.getAmount() * 2);
    }

    private static void hurt(LivingDamageEvent.Post e) {
        if (e.getEntity().level().isClientSide() || e.getHealthDamage() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (BeastService.is(p)) {
            if (Pack.allowed(p, e.getEntity()) != Refusal.NONE) return;
            Pack.chase(p, e.getEntity(), 300);
            if (e.getSource().getDirectEntity() == p) Pack.together(p, e.getEntity());
        } else if (e.getEntity() instanceof Mob m && (BeastService.beast(m) || Kin.of(m) != null)) Wild.trespass(p, m.position());
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("elita")
                .requires(s -> s.getPlayer() == null || PowerService.operator(s.getPlayer()))
                .then(Commands.literal("vladca")
                        .then(Commands.literal("uvolni").executes(c -> answer(c.getSource(), BeastService.dismiss(c.getSource().getServer()), "dismissed")))
                        .then(Commands.argument("hrac", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "hrac");
                            Trial.yield(c.getSource().getServer(), Trial.PACK_LORD, p);
                            return answer(c.getSource(), BeastService.appoint(p), "appointed", p.getDisplayName());
                        }))));
    }

    private static int answer(CommandSourceStack source, Refusal r, String done, Object... args) {
        if (r != Refusal.NONE) {
            source.sendFailure(Component.translatable("realms_elite.beast.admin." + r.name().toLowerCase(Locale.ROOT)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("realms_elite.beast.admin." + done, args), true);
        return Command.SINGLE_SUCCESS;
    }
}

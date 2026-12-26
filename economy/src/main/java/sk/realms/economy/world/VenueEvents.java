package sk.realms.economy.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import sk.realms.economy.content.VenueVisitor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Stavby podnikov vo svete: postup stavby, klik na zamestnanca, farbenie tabule a príkaz operátora {@code /stavba}. */
public final class VenueEvents {
    private VenueEvents() {
    }

    public static void register(IEventBus bus) {
        VaultService.register(bus);
        bus.addListener(ServerTickEvent.Post.class, e -> {
            VenueSite.tick(e.getServer());
            VenueLife.tick(e.getServer());
            RivalService.tick(e.getServer());
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            VenueLife.reset();
            RivalService.reset();
            VenueAccess.reset();
            FittingService.reset();
            VaultService.reset();
        });
        bus.addListener(BreakBlockEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer p && (VenueAccess.guarded(p, e.getPos()) || VaultService.guarded(p, e.getPos()) || FittingService.locked(p, e.getPos(), e.getState()))) {
                e.setCanceled(true);
                p.sendOverlayMessage(Component.translatable("realms_economy.building.guarded"));
            }
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && (VenueAccess.guarded(p, e.getPos()) || VaultService.guarded(p, e.getPos()))) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (!(e.getTarget() instanceof Villager v) || e.getLevel().isClientSide() || !v.entityTags().contains(VenueSite.TAG)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (v instanceof VenueVisitor guest) VenueLife.talk(p, guest);
            else VenueSite.serve(p, v.blockPosition());
        });
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && (VenueAccess.door(p, e.getPos()) || VenueSite.dye(p, e.getPos(), e.getItemStack()))) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            }
        });
        // Operátor postaví ktorúkoľvek stavbu hneď pred sebou, aj budovu burzy, ktorá v ponuke firiem nie je.
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("stavba").requires(s -> s.getPlayer() != null && PowerService.operator(s.getPlayer()))
                .then(Commands.argument("stavba", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(VenuePlan.all().stream().map(VenuePlan.Info::id), b)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    VenuePlan.Info info = VenuePlan.info(StringArgumentType.getString(c, "stavba"));
                    if (info == null) {
                        c.getSource().sendFailure(Component.translatable("realms_economy.venue.command.unknown"));
                        return 0;
                    }
                    Direction facing = p.getDirection().getOpposite();
                    BlockPos origin = info.origin(p.blockPosition().relative(p.getDirection(), 3), facing);
                    Component problem = VenueSite.problem(p.level(), info, origin, facing);
                    if (problem != null) {
                        c.getSource().sendFailure(problem);
                        return 0;
                    }
                    VenueSite.buildNow(p.level(), info.id(), "", Component.translatable(info.nameKey()).getString(), "", origin, facing);
                    return 1;
                }))));
    }
}

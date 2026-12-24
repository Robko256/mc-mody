package sk.realms.economy.world;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.economy.content.CentralBlock;

/** Ochrana budovy a námestia centrálnej banky, zamestnanci a príkaz {@code /centralna_banka}. Kreatívny hráč smie všetko. */
public final class CentralBankEvents {
    private CentralBankEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> {
            if (CentralBankSite.enabled && !(e.getServer() instanceof GameTestServer)) CentralBankSite.tick(e.getServer());
        });
        bus.addListener(ServerStoppedEvent.class, e -> CentralBankSite.reset());
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && CentralBankData.get(p.level().getServer()).finished() && p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.LEAVE_GAME)) == 0) where(p);
        });

        bus.addListener(BreakBlockEvent.class, e -> {
            if (guarded(e.getPlayer(), e.getPlayer().level(), e.getPos())) {
                e.setCanceled(true);
                refused(e.getPlayer());
            }
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getLevel() instanceof Level l && guarded(e.getEntity(), l, e.getPos())) {
                e.setCanceled(true);
                refused(e.getEntity());
            }
        });
        bus.addListener(BlockEvent.BlockToolModificationEvent.class, e -> {
            if (e.getLevel() instanceof Level l && guarded(e.getPlayer(), l, e.getPos())) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getItemStack().getItem() instanceof BucketItem && (guarded(e.getEntity(), e.getLevel(), e.getPos()) || guarded(e.getEntity(), e.getLevel(), e.getPos().relative(e.getFace())))) {
                e.setUseItem(net.minecraft.util.TriState.FALSE);
            }
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getItemStack().getItem() instanceof BucketItem && guarded(e.getEntity(), e.getLevel(), e.getPos())) e.setCanceled(true);
        });
        bus.addListener(PistonEvent.Pre.class, e -> {
            if (!(e.getLevel() instanceof Level l) || CentralBankSite.owns(l, e.getPos())) return;
            // Piest zvonku nesmie nič vtlačiť dnu (najviac 12 blokov).
            for (int i = 1; i <= 13; i++) if (CentralBankSite.owns(l, e.getPos().relative(e.getDirection(), i))) e.setCanceled(true);
        });
        bus.addListener(ExplosionEvent.Detonate.class, e -> e.getAffectedBlocks().removeIf(p -> CentralBankSite.owns(e.getLevel(), p)));
        bus.addListener(EntityMobGriefingEvent.class, e -> {
            if (CentralBankSite.owns(e.getEntity().level(), e.getEntity().blockPosition())) e.setCanGrief(false);
        });
        bus.addListener(MobSpawnEvent.PositionCheck.class, e -> {
            if (e.getSpawnType() == EntitySpawnReason.NATURAL && CentralBankSite.owns(e.getEntity().level(), BlockPos.containing(e.getX(), e.getY(), e.getZ()))) {
                e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
        });

        // Klik na zamestnanca robí to isté ako klik na jeho pult; s dedinčanom CB sa neobchoduje.
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (!(e.getTarget() instanceof Villager v)) return;
            if (e.getLevel().isClientSide() || !v.entityTags().contains(CentralBankSite.CLERK_TAG)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            BlockPos o = CentralBankData.get(e.getLevel().getServer()).origin();
            CentralBankPlan.Clerk c = o == null ? null : CentralBankSite.clerk(o, v);
            if (c != null && e.getEntity() instanceof ServerPlayer p) serve(p, v.blockPosition(), c.role());
        });

        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("centralna_banka").executes(ctx -> {
            where(ctx.getSource().getPlayerOrException());
            return 1;
        }).then(Commands.literal("tu").requires(s -> s.getPlayer() != null && PowerService.operator(s.getPlayer())).executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            if (p.level().dimension() != Level.OVERWORLD || CentralBankData.get(p.level().getServer()).origin() != null) {
                ctx.getSource().sendFailure(Component.translatable("realms_economy.central.command.no"));
                return 0;
            }
            CentralBankSite.buildNow(p.level(), p.blockPosition().offset(0, 0, -CentralBankPlan.get().z1 - 4));
            return 1;
        }))));
    }

    /** Najbližší blok danej služby, na ktorý hráč pri zamestnancovi dosiahne. */
    private static void serve(ServerPlayer p, BlockPos at, CentralBlock.Role role) {
        for (BlockPos q : BlockPos.withinManhattan(at, 3, 1, 3)) {
            if (p.level().getBlockState(q).getBlock() instanceof CentralBlock b && b.role() == role) {
                CentralBankService.use(p, q.immutable(), role);
                return;
            }
        }
    }

    private static void where(ServerPlayer p) {
        CentralBankData d = CentralBankData.get(p.level().getServer());
        p.sendSystemMessage(d.origin() == null ? Component.translatable("realms_economy.central.command.none")
                : Component.translatable("realms_economy.central.command.where", d.origin().getX(), d.origin().getZ() + CentralBankPlan.get().z1));
    }

    /** Hráč sa dozvie, prečo sa blok nepoložil alebo nerozbil (nález z hrania: štátny stôl pri banke mlčky zmizol). */
    private static void refused(@org.jspecify.annotations.Nullable Entity who) {
        if (who instanceof ServerPlayer p) p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_economy.cb.plot"));
    }

    static boolean guarded(@org.jspecify.annotations.Nullable Entity who, Level level, BlockPos pos) {
        return !(who instanceof Player p && p.hasInfiniteMaterials()) && CentralBankSite.owns(level, pos);
    }
}

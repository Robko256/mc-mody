package sk.realms.economy.content;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Výťah: podlahový blok na každom poschodí v jednom stĺpci. Hráč na ňom vyskočí = o poschodie vyššie, prikrčí sa = nižšie.
 * O všetkom rozhoduje server; blok nemá vlastný tick ani uložené dáta.
 */
public class LiftBlock extends Block {
    /** Najväčšia vzdialenosť susedných poschodí. */
    public static final int REACH = 32;
    private static final int COOLDOWN = 8;
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    public LiftBlock(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus bus) {
        bus.addListener(LivingEvent.LivingJumpEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) ride(p, true);
        });
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && p.onGround()) ride(p, false);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> LAST.remove(e.getEntity().getUUID()));
    }

    /** Pravý klik len povie, na ktorom poschodí hráč je a ako sa výťah ovláda. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) tell(sp, pos);
        return InteractionResult.SUCCESS;
    }

    /** Preveznie hráča o jedno poschodie. Vracia false, keď nestojí na výťahu alebo ďalej poschodie nie je. */
    public static boolean ride(ServerPlayer p, boolean up) {
        if (p.isSpectator() || p.isPassenger()) return false;
        Level level = p.level();
        BlockPos from = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        if (!isLift(level, from)) from = from.below();                       // pri výskoku je hráč už kúsok nad podlahou
        if (!isLift(level, from)) return false;
        long now = level.getGameTime();
        Long last = LAST.get(p.getUUID());
        if (last != null && now >= last && now - last < COOLDOWN) return false;
        BlockPos to = next(level, from, up);
        if (to == null) return false;
        LAST.put(p.getUUID(), now);
        boolean fits = level.noCollision(p, p.getBoundingBox().move(0, to.getY() + 1 - p.getY(), 0));
        p.teleportTo(fits ? p.getX() : to.getX() + .5, to.getY() + 1, fits ? p.getZ() : to.getZ() + .5);
        p.resetFallDistance();
        level.playSound(null, to, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.8F, up ? 1.3F : 0.9F);
        tell(p, to);
        return true;
    }

    /** Najbližšie poschodie s voľným miestom na státie, alebo null. */
    public static BlockPos next(Level level, BlockPos from, boolean up) {
        BlockPos.MutableBlockPos q = from.mutable();
        for (int i = 0; i < REACH; i++) {
            q.move(0, up ? 1 : -1, 0);
            if (level.isOutsideBuildHeight(q)) return null;
            if (isLift(level, q) && free(level, q.above()) && free(level, q.above(2))) return q.immutable();
        }
        return null;
    }

    /** Stačí voľný stred: obklad steny pri výťahu v rohu miestnosti nesmie poschodie vyradiť. */
    private static boolean free(Level level, BlockPos pos) {
        AABB body = new AABB(.3, 0, .3, .7, 1, .7);
        return level.getBlockState(pos).getCollisionShape(level, pos).toAabbs().stream().noneMatch(b -> b.intersects(body));
    }

    private static boolean isLift(Level level, BlockPos pos) { return level.getBlockState(pos).getBlock() instanceof LiftBlock; }

    private static void tell(ServerPlayer p, BlockPos at) {
        List<BlockPos> below = new ArrayList<>(), above = new ArrayList<>();
        for (BlockPos q = next(p.level(), at, false); q != null; q = next(p.level(), q, false)) below.add(q);
        for (BlockPos q = next(p.level(), at, true); q != null; q = next(p.level(), q, true)) above.add(q);
        p.sendOverlayMessage(Component.translatable("realms_economy.lift.floor", below.size() + 1, below.size() + above.size() + 1));
    }
}

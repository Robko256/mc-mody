package sk.realms.civilization.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import sk.realms.economy.content.CentralSeat;

/**
 * Sedenie: na stoličku a lavicu kdekoľvek, v osade aj na schod (stoličky a lavice v stavbách osady sú zo schodov) si hráč sadne prázdnou rukou.
 * Schody platia len na území sídla, aby sa bežné schody inde vo svete nezmenili.
 */
public final class Seats {
    private Seats() {
    }

    /** Či je to miesto na sedenie: spodný schod s voľným miestom nad sebou, na území niektorého sídla. */
    public static boolean seat(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof sk.realms.civilization.content.Furniture.Seat) return true;
        if (!(s.getBlock() instanceof StairBlock) || s.getValue(StairBlock.HALF) != Half.BOTTOM) return false;
        if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return false;
        return level.dimension() == Level.OVERWORLD && CivilizationService.state(level.getServer()).at(pos).isPresent();
    }

    /** Posadí hráča; vráti, či sa klik spotreboval. */
    public static boolean use(ServerPlayer p, BlockPos pos) {
        if (p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || p.isSpectator()) return false;
        return seat(p.level(), pos) && CentralSeat.sit(p, pos);
    }
}

package sk.realms.civilization.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.civilization.menu.Place;

/** Kúpeľná pec: pult kúpeľov, z ktorého stúpa para. */
public class BathStoveBlock extends DeskBlock {
    public BathStoveBlock(Properties p) { super(p, Place.WORK, 16); }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.1, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.04, 0);
    }
}

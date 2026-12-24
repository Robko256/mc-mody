package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.RingService;

/** Stroje dielne látok. Kliknutím hráč priloží ruku k várke; baliaci stôl otvorí knihu dielne. */
public class LabBlock extends PropBlock {
    public enum Use {
        /** Skrytý záhon. */ BED, /** Nočný úľ. */ HIVE, /** Iskrivá huba. */ FUNGUS, /** Sušiaci rám s okenicami. */ RACK,
        /** Mlynček s iskrami. */ MILL, /** Medený kotol. */ KETTLE, /** Baliaci stôl s pečaťou. */ TABLE, /** Vetracia šachta. */ VENT;

        /** Pri ktorom bloku sa várka práve robí. */
        public static Use of(Lab.Batch b) {
            return switch (b.stage) {
                case GATHER -> b.what == Substance.HONEY ? HIVE : BED;
                case PROCESS -> b.what == Substance.HONEY ? HIVE : b.what == Substance.SPARK ? MILL : RACK;
                case REFINE -> b.what == Substance.MIST ? RACK : KETTLE;
                case PACK -> TABLE;
            };
        }
    }

    protected final Use use;
    protected final double height;

    public LabBlock(Properties properties, Use use, double height) {
        super(properties, height);
        this.use = use;
        this.height = height;
    }

    public Use use() { return use; }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(p -> new LabBlock(p, use, height)); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (use == Use.VENT) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (use == Use.TABLE) {
            CivilizationService.openBlock(sp, pos, Place.LAB);
            return InteractionResult.SUCCESS;
        }
        String problem = RingService.hand(sp, pos);
        if (!problem.isEmpty()) sp.sendOverlayMessage(Component.translatable(problem));
        else level.playSound(null, pos, sound(), SoundSource.BLOCKS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        return InteractionResult.SUCCESS_SERVER;
    }

    private SoundEvent sound() {
        return switch (use) {
            case MILL -> SoundEvents.GRINDSTONE_USE;
            case KETTLE -> SoundEvents.BREWING_STAND_BREW;
            default -> SoundEvents.WOOL_PLACE;
        };
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4, y = pos.getY() + height / 16 + 0.05, z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        if (use == Use.KETTLE) level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 0, 0.01, 0);
        if (use == Use.MILL && random.nextInt(4) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, 0, 0.05, 0);
        if (use == Use.VENT && random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.03, 0);
    }
}

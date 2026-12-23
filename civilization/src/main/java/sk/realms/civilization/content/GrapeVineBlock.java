package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

/** Vinič na kole: rastie na oranej pôde ako obilie, sadí sa hroznom. */
public class GrapeVineBlock extends CropBlock {
    public static final MapCodec<GrapeVineBlock> CODEC = simpleCodec(GrapeVineBlock::new);

    public GrapeVineBlock(Properties properties) { super(properties); }

    @Override
    public MapCodec<? extends CropBlock> codec() { return CODEC; }

    @Override
    protected ItemLike getBaseSeedId() { return CivContent.GRAPES.get(); }
}

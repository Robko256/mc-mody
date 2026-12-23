package sk.realms.civilization.build;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Čo je na stavebnom pláne: ktorá stavba, kam si hráč pripol predný okraj a prečo tam nejde stavať. Právo stavať overí server. */
public record BuildOrder(String plan, Optional<BlockPos> pin, Direction facing, String problem) {
    public static final Codec<BuildOrder> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("plan").forGetter(BuildOrder::plan),
            BlockPos.CODEC.optionalFieldOf("pin").forGetter(BuildOrder::pin),
            Direction.CODEC.optionalFieldOf("facing", Direction.SOUTH).forGetter(BuildOrder::facing),
            Codec.STRING.optionalFieldOf("problem", "").forGetter(BuildOrder::problem)).apply(i, BuildOrder::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildOrder> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, BuildOrder::plan, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), BuildOrder::pin,
            Direction.STREAM_CODEC, BuildOrder::facing, ByteBufCodecs.STRING_UTF8, BuildOrder::problem, BuildOrder::new);

    public BuildOrder at(BlockPos pin, Direction facing, String problem) { return new BuildOrder(plan, Optional.of(pin), facing, problem); }
}

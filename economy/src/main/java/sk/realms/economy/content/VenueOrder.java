package sk.realms.economy.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Čo je na stavebnom pláne: ktorá firma chce ktorú stavbu a kam si hráč obrys pripol. Peniaze ani právo stavať tu nie sú, tie overí server. */
public record VenueOrder(String company, String companyName, String venue, Optional<BlockPos> pin, Direction facing) {
    public static final Codec<VenueOrder> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("company").forGetter(VenueOrder::company),
            Codec.STRING.fieldOf("company_name").forGetter(VenueOrder::companyName),
            Codec.STRING.fieldOf("venue").forGetter(VenueOrder::venue),
            BlockPos.CODEC.optionalFieldOf("pin").forGetter(VenueOrder::pin),
            Direction.CODEC.optionalFieldOf("facing", Direction.SOUTH).forGetter(VenueOrder::facing)
    ).apply(i, VenueOrder::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, VenueOrder> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, VenueOrder::company, ByteBufCodecs.STRING_UTF8, VenueOrder::companyName, ByteBufCodecs.STRING_UTF8, VenueOrder::venue,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), VenueOrder::pin, Direction.STREAM_CODEC, VenueOrder::facing, VenueOrder::new);

    /** {@code pin} = miesto, kde bude stred predného okraja pozemku. */
    public VenueOrder at(Optional<BlockPos> pin, Direction facing) { return new VenueOrder(company, companyName, venue, pin, facing); }
}

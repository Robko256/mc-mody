package sk.realms.elite.necro;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Puto tela s Nekromantom: komu patrí, ktorý je to vojak a koľké telo. Klient z neho kreslí svietiace oči a vstávanie zo zeme.
 *
 * @param born herný čas, v ktorom telo vstalo
 */
public record Bond(UUID owner, int unit, int body, int color, long born) {
    /** Ako dlho vojak vstáva zo zeme. */
    public static final int RISE = 26;
    public static final MapCodec<Bond> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Bond::owner), Codec.INT.fieldOf("unit").forGetter(Bond::unit),
            Codec.INT.fieldOf("body").forGetter(Bond::body), Codec.INT.fieldOf("color").forGetter(Bond::color), Codec.LONG.fieldOf("born").forGetter(Bond::born)
    ).apply(i, Bond::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Bond> STREAM = StreamCodec.of((b, v) -> {
        UUIDUtil.STREAM_CODEC.encode(b, v.owner);
        b.writeVarInt(v.unit).writeVarInt(v.body).writeVarInt(v.color).writeVarLong(v.born);
    }, b -> new Bond(UUIDUtil.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarLong()));

    public static @Nullable Bond of(@Nullable Entity e) { return e == null || !e.hasData(NecroContent.BOND) ? null : e.getData(NecroContent.BOND); }

    public Bond painted(int color) { return new Bond(owner, unit, body, color, born); }
}

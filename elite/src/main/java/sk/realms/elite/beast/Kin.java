package sk.realms.elite.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Puto zvieraťa so svorkou: komu patrí, ktorý je to člen a koľké má telo. Klient podľa neho dovolí jazdu. */
public record Kin(UUID owner, int friend, int body) {
    public static final MapCodec<Kin> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Kin::owner), Codec.INT.fieldOf("friend").forGetter(Kin::friend), Codec.INT.fieldOf("body").forGetter(Kin::body)).apply(i, Kin::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Kin> STREAM = StreamCodec.of((b, v) -> {
        UUIDUtil.STREAM_CODEC.encode(b, v.owner);
        b.writeVarInt(v.friend).writeVarInt(v.body);
    }, b -> new Kin(UUIDUtil.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarInt()));

    public static @Nullable Kin of(@Nullable Entity e) { return e == null || !e.hasData(BeastContent.KIN) ? null : e.getData(BeastContent.KIN); }
}

package sk.realms.economy.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Údaje terminálu (predmet aj blok): číslo v registri banky a majiteľ, ktorému idú platby. */
public record TerminalData(String bank, long id, String owner, String ownerName) {
    public static final Codec<TerminalData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("bank").forGetter(TerminalData::bank),
            Codec.LONG.fieldOf("id").forGetter(TerminalData::id),
            Codec.STRING.fieldOf("owner").forGetter(TerminalData::owner),
            Codec.STRING.optionalFieldOf("owner_name", "").forGetter(TerminalData::ownerName)
    ).apply(i, TerminalData::new));

    public static final StreamCodec<ByteBuf, TerminalData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TerminalData::bank,
            ByteBufCodecs.VAR_LONG, TerminalData::id,
            ByteBufCodecs.STRING_UTF8, TerminalData::owner,
            ByteBufCodecs.STRING_UTF8, TerminalData::ownerName,
            TerminalData::new);
}

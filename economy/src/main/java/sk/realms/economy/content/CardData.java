package sk.realms.economy.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Údaje na platobnej karte (dátová zložka predmetu). Karta je len kópia záznamu v banke: platí, iba ak sa
 * číslo zhoduje s aktívnou kartou majiteľa v {@code CommercialBank}. Skopírovaná alebo stará karta nič nezmôže.
 */
public record CardData(String bank, String owner, String ownerName, long number, String color) {
    public static final Codec<CardData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("bank").forGetter(CardData::bank),
            Codec.STRING.fieldOf("owner").forGetter(CardData::owner),
            Codec.STRING.optionalFieldOf("owner_name", "").forGetter(CardData::ownerName),
            Codec.LONG.fieldOf("number").forGetter(CardData::number),
            Codec.STRING.optionalFieldOf("color", "green").forGetter(CardData::color)
    ).apply(i, CardData::new));

    public static final StreamCodec<ByteBuf, CardData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CardData::bank,
            ByteBufCodecs.STRING_UTF8, CardData::owner,
            ByteBufCodecs.STRING_UTF8, CardData::ownerName,
            ByteBufCodecs.VAR_LONG, CardData::number,
            ByteBufCodecs.STRING_UTF8, CardData::color,
            CardData::new);

    public CardData(String bank, String owner, String ownerName, long number) {
        this(bank, owner, ownerName, number, CardColor.GREEN.id());
    }

    public CardData withColor(CardColor c) {
        return new CardData(bank, owner, ownerName, number, c.id());
    }

    /** Číslo na zobrazenie: „MB-0007“. */
    public String displayNumber() {
        return String.format("MB-%04d", number);
    }
}

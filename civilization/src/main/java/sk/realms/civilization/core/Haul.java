package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStackTemplate;

/** Voz s tovarom medzi dvoma sídlami jedného hráča. Tovar je zo skladu odpísaný pri odchode a pripíše sa až v cieli. */
public record Haul(UUID id, UUID from, UUID to, ItemStackTemplate item, int count, long depart, long arrive) {
    public static final Codec<Haul> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Haul::id),
            UUIDUtil.CODEC.fieldOf("from").forGetter(Haul::from),
            UUIDUtil.CODEC.fieldOf("to").forGetter(Haul::to),
            ItemStackTemplate.CODEC.fieldOf("item").forGetter(Haul::item),
            Codec.INT.fieldOf("count").forGetter(Haul::count),
            Codec.LONG.fieldOf("depart").forGetter(Haul::depart),
            Codec.LONG.fieldOf("arrive").forGetter(Haul::arrive)).apply(i, Haul::new));

    /** Najviac kusov na jednom voze (deväť štósov). */
    public static final int MAX = 576;

    /** Koľko unesie loď z lodenice medzi dvoma prístavmi. */
    public static final int SHIP = 1152;

    public int percent(long time) { return (int) Math.max(0, Math.min(100, (time - depart) * 100 / Math.max(1, arrive - depart))); }

    /** Čas cesty v tikoch: štvrť dňa nakladanie a vykladanie, potom 2 400 blokov za herný deň; obchodná základňa ušetrí tretinu. */
    public static long travel(Settlement a, Settlement b) {
        double dist = Math.sqrt(a.center().distSqr(b.center()));
        long t = 6_000 + Math.round(dist * 10);
        boolean post = a.outlook().kind == SettlementKind.TRADE_POST || b.outlook().kind == SettlementKind.TRADE_POST;
        return post ? t * 2 / 3 : t;
    }
}

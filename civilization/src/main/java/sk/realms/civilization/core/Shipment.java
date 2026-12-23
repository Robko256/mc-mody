package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStackTemplate;

/** Zásielka na ceste z pracoviska do skladu. Dorazí v čase {@code arrive}, aj keby sa postava kuriéra zasekla. */
public record Shipment(UUID courier, UUID from, ItemStackTemplate item, int count, Stock.Reason reason, long depart, long arrive) {
    public static final Codec<Shipment> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("courier").forGetter(Shipment::courier),
            UUIDUtil.CODEC.fieldOf("from").forGetter(Shipment::from),
            ItemStackTemplate.CODEC.fieldOf("item").forGetter(Shipment::item),
            Codec.INT.fieldOf("count").forGetter(Shipment::count),
            Codec.STRING.xmap(Stock.Reason::valueOf, Stock.Reason::name).fieldOf("reason").forGetter(Shipment::reason),
            Codec.LONG.fieldOf("depart").forGetter(Shipment::depart),
            Codec.LONG.fieldOf("arrive").forGetter(Shipment::arrive)).apply(i, Shipment::new));

    /** Prvú polovicu cesty ide kuriér po tovar, druhú ho nesie. */
    public boolean loaded(long time) { return time >= (depart + arrive) / 2; }

    public int percent(long time) { return (int) Math.max(0, Math.min(100, (time - depart) * 100 / Math.max(1, arrive - depart))); }
}

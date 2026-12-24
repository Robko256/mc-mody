package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Parcela v katastri osady: obdĺžnik, ktorý si môže iný hráč kúpiť alebo prenajať. Kým má držiteľa, stavia na nej len on.
 * {@code price} = kúpna cena, pri prenájme nájom za deň (€).
 */
public final class Parcel {
    public static final int MIN = 4, MAX = 48, MAX_COUNT = 24, GRACE = 3;
    public static final long MAX_PRICE = 1_000_000;

    public static final Codec<Parcel> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(p -> p.id),
            Codec.INT.fieldOf("x0").forGetter(p -> p.x0),
            Codec.INT.fieldOf("z0").forGetter(p -> p.z0),
            Codec.INT.fieldOf("x1").forGetter(p -> p.x1),
            Codec.INT.fieldOf("z1").forGetter(p -> p.z1),
            Codec.BOOL.fieldOf("lease").forGetter(p -> p.lease),
            Codec.LONG.fieldOf("price").forGetter(p -> p.price),
            UUIDUtil.CODEC.optionalFieldOf("holder").forGetter(p -> java.util.Optional.ofNullable(p.holder)),
            Codec.STRING.optionalFieldOf("holder_name", "").forGetter(p -> p.holderName),
            Codec.INT.optionalFieldOf("owes", 0).forGetter(p -> p.owes)
    ).apply(i, (id, x0, z0, x1, z1, lease, price, holder, name, owes) -> {
        Parcel p = new Parcel(id, x0, z0, x1, z1, lease, price);
        p.holder = holder.orElse(null);
        p.holderName = name;
        p.owes = owes;
        return p;
    }));

    public final UUID id;
    public final int x0, z0, x1, z1;
    public final boolean lease;
    public final long price;
    public UUID holder;
    public String holderName = "";
    /** Koľko dní po sebe nájomca nezaplatil. */
    public int owes;

    public Parcel(UUID id, int ax, int az, int bx, int bz, boolean lease, long price) {
        this.id = id;
        this.x0 = Math.min(ax, bx);
        this.z0 = Math.min(az, bz);
        this.x1 = Math.max(ax, bx);
        this.z1 = Math.max(az, bz);
        this.lease = lease;
        this.price = price;
    }

    public boolean overlaps(int ax, int az, int bx, int bz) { return ax <= x1 && bx >= x0 && az <= z1 && bz >= z0; }
    public boolean contains(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }
}

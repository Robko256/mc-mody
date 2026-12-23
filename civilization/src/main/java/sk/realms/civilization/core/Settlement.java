package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * Osada: radnica (stred územia), územie, evidované postele a sklady, obyvatelia a pravidlá príchodu.
 * Územie je štvorec so stranou {@code 2 × polomer + 1} okolo radnice, výška neobmedzená.
 */
public final class Settlement {
    public static final int MAX_NAME = 32;

    public static final Codec<Settlement> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(s -> s.id),
            Codec.STRING.fieldOf("name").forGetter(s -> s.name),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(s -> s.owner),
            Codec.STRING.fieldOf("owner_name").forGetter(s -> s.ownerName),
            BlockPos.CODEC.fieldOf("center").forGetter(s -> s.center),
            Codec.INT.fieldOf("radius").forGetter(s -> s.radius),
            Codec.BOOL.fieldOf("town_hall").forGetter(s -> s.townHall),
            Codec.LONG.fieldOf("founded_day").forGetter(s -> s.foundedDay),
            Codec.BOOL.fieldOf("migration_open").forGetter(s -> s.migrationOpen),
            Codec.LONG.fieldOf("last_arrival_day").forGetter(s -> s.lastArrivalDay),
            UUIDUtil.CODEC.listOf().fieldOf("citizens").forGetter(s -> s.citizens),
            BlockPos.CODEC.listOf().fieldOf("beds").forGetter(s -> s.beds),
            BlockPos.CODEC.listOf().fieldOf("warehouses").forGetter(s -> s.warehouses),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, BlockPos.CODEC).optionalFieldOf("player_beds", Map.of()).forGetter(s -> s.playerBeds),
            StockCache.CODEC.optionalFieldOf("stock_cache", StockCache.EMPTY).forGetter(s -> s.stockCache)
    ).apply(i, (id, name, owner, ownerName, center, radius, hall, founded, open, arrival, citizens, beds, warehouses, playerBeds, stockCache) -> {
        Settlement s = new Settlement(id, name, owner, ownerName, center, radius, founded);
        s.townHall = hall;
        s.migrationOpen = open;
        s.lastArrivalDay = arrival;
        s.citizens.addAll(citizens);
        s.beds.addAll(beds);
        s.warehouses.addAll(warehouses);
        s.playerBeds.putAll(playerBeds);
        s.stockCache = stockCache;
        return s;
    }));

    private final UUID id;
    private String name;
    private final UUID owner;
    private String ownerName;
    private BlockPos center;
    private final int radius;
    private boolean townHall = true;
    private final long foundedDay;
    private boolean migrationOpen = true;
    private long lastArrivalDay;
    private final List<UUID> citizens = new ArrayList<>();
    private final List<BlockPos> beds = new ArrayList<>();
    private final List<BlockPos> warehouses = new ArrayList<>();
    /** Postele, v ktorých majú hráči bod oživenia: nepatria do bývania obyvateľov. */
    private final Map<UUID, BlockPos> playerBeds = new LinkedHashMap<>();
    private StockCache stockCache = StockCache.EMPTY;

    /** Posledný známy stav skladov (kronika na diaľku, keď sklady nie sú načítané). */
    public record StockCache(long food, int slotsUsed, int slotsTotal, List<Line> stock) {
        public static final StockCache EMPTY = new StockCache(0, 0, 0, List.of());

        public record Line(String item, long count) {
            public static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.STRING.fieldOf("item").forGetter(Line::item),
                    Codec.LONG.fieldOf("count").forGetter(Line::count)).apply(i, Line::new));
        }

        public static final Codec<StockCache> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("food").forGetter(StockCache::food),
                Codec.INT.fieldOf("slots_used").forGetter(StockCache::slotsUsed),
                Codec.INT.fieldOf("slots_total").forGetter(StockCache::slotsTotal),
                Line.CODEC.listOf().fieldOf("stock").forGetter(StockCache::stock)).apply(i, StockCache::new));
    }

    public Settlement(UUID id, String name, UUID owner, String ownerName, BlockPos center, int radius, long foundedDay) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.ownerName = ownerName;
        this.center = center.immutable();
        this.radius = radius;
        this.foundedDay = foundedDay;
        this.lastArrivalDay = foundedDay;
    }

    public UUID id() { return id; }
    /** Prázdne meno = predvolené „Osada hráča X“ (prekladá klient). */
    public String name() { return name; }
    public void setName(String name) { this.name = sanitizeName(name); }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public BlockPos center() { return center; }
    public void setCenter(BlockPos center) { this.center = center.immutable(); }
    public int radius() { return radius; }
    public boolean townHall() { return townHall; }
    public void setTownHall(boolean townHall) { this.townHall = townHall; }
    public long foundedDay() { return foundedDay; }
    public boolean migrationOpen() { return migrationOpen; }
    public void setMigrationOpen(boolean open) { this.migrationOpen = open; }
    public long lastArrivalDay() { return lastArrivalDay; }
    public void setLastArrivalDay(long day) { this.lastArrivalDay = day; }
    public List<UUID> citizens() { return citizens; }
    public List<BlockPos> beds() { return beds; }
    public List<BlockPos> warehouses() { return warehouses; }
    public Map<UUID, BlockPos> playerBeds() { return playerBeds; }
    public StockCache stockCache() { return stockCache; }
    public void setStockCache(StockCache cache) { this.stockCache = cache; }

    /** Leží blok v území osady (štvorec okolo radnice, ľubovoľná výška)? */
    public boolean contains(BlockPos pos) {
        return Math.abs(pos.getX() - center.getX()) <= radius && Math.abs(pos.getZ() - center.getZ()) <= radius;
    }

    /** Prekrývali by sa územia dvoch osád s rovnakým polomerom? */
    public boolean overlaps(BlockPos otherCenter, int otherRadius) {
        int gap = radius + otherRadius;
        return Math.abs(otherCenter.getX() - center.getX()) <= gap && Math.abs(otherCenter.getZ() - center.getZ()) <= gap;
    }

    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        int[] cps = raw.strip().codePoints().toArray();
        for (int i = 0; i < cps.length && sb.codePointCount(0, sb.length()) < MAX_NAME; i++) {
            int cp = cps[i];
            if (cp == 0xA7) {
                i++; // formátovací kód (§c) sa vynechá celý
                continue;
            }
            if (cp >= 32 && cp != 127) sb.appendCodePoint(cp);
        }
        return sb.toString().strip();
    }
}

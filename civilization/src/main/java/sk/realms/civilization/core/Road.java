package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * Cesta osady: os od vchodu k sieti ciest a políčka v poradí kladenia. Každé políčko sa kladie raz, potom patrí hráčovi:
 * čo si prestavia, to mu čata neprepíše.
 */
public final class Road {
    /**
     * Políčko cesty; {@code form} 0–3 = schod stúpajúci na juh, západ, sever, východ, {@link #FLAT}, {@link #BRIDGE}. Krajnica hlavnej
     * ulice: {@link #KERB}, {@link #DRAIN} a od {@link #EDGE_STAIR} schody v rovnakom poradí.
     */
    public record Tile(BlockPos pos, int form) {
        static final Codec<Tile> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("p").forGetter(Tile::pos),
                Codec.INT.optionalFieldOf("f", FLAT).forGetter(Tile::form)).apply(i, Tile::new));

        /** Smer, ktorým schod stúpa, alebo −1. */
        public int stair() { return form >= 0 && form < BRIDGE ? form : form >= EDGE_STAIR ? form - EDGE_STAIR : -1; }

        /** Patrí k rozšíreniu na hlavnú ulicu? */
        public boolean edge() { return form >= KERB; }
    }

    public static final int FLAT = -1, BRIDGE = 4, KERB = 5, DRAIN = 6, EDGE_STAIR = 7;

    public static final Codec<Road> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(r -> r.id),
            UUIDUtil.CODEC.fieldOf("site").forGetter(r -> r.site),
            BlockPos.CODEC.listOf().fieldOf("line").forGetter(r -> r.line),
            Tile.CODEC.listOf().fieldOf("tiles").forGetter(r -> r.tiles),
            Codec.INT.fieldOf("done").forGetter(r -> r.done),
            Codec.BOOL.optionalFieldOf("relay", false).forGetter(r -> r.relay)
    ).apply(i, (id, site, line, tiles, done, relay) -> {
        Road r = new Road(id, site, line, tiles);
        r.done = Math.max(0, Math.min(done, tiles.size()));
        r.relay = relay;
        return r;
    }));

    /** Cesta nakreslená hráčom nepatrí žiadnej budove. */
    public static final UUID DRAWN = new UUID(0, 0);
    /** Námestie pred radnicou: len plocha, bez osi. */
    public static final UUID SQUARE = new UUID(0, 1);

    public final UUID id;
    public final UUID site;
    public final List<BlockPos> line;
    public final List<Tile> tiles;
    /** Koľko políčok je už položených. */
    public int done;
    /** Prerába sa hotová cesta na iný povrch: mení sa len to, čo je ešte cestou. */
    public boolean relay;
    /** Chýba surovina (neukladá sa). */
    public transient boolean waiting;

    public Road(UUID id, UUID site, List<BlockPos> line, List<Tile> tiles) {
        this.id = id;
        this.site = site;
        this.line = new ArrayList<>(line);
        this.tiles = new ArrayList<>(tiles);
    }

    public boolean finished() { return done >= tiles.size(); }

    public int percent() { return tiles.isEmpty() ? 100 : done * 100 / tiles.size(); }

    /** Odstráni časť cesty v obdĺžniku a vráti políčka, ktoré tam už boli položené. */
    public List<Tile> cut(int x0, int z0, int x1, int z1) {
        line.removeIf(p -> p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1);
        return drop(t -> t.pos().getX() >= x0 && t.pos().getX() <= x1 && t.pos().getZ() >= z0 && t.pos().getZ() <= z1);
    }

    /** Vyradí políčka z cesty a vráti tie, ktoré už boli položené. */
    public List<Tile> drop(java.util.function.Predicate<Tile> out) {
        List<Tile> laid = new ArrayList<>();
        for (int i = tiles.size() - 1; i >= 0; i--) {
            if (!out.test(tiles.get(i))) continue;
            if (i < done || relay) laid.add(tiles.get(i));
            tiles.remove(i);
            if (i < done) done--;
        }
        return laid;
    }
}

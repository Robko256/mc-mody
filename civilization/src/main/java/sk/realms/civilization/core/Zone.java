package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * Pozemok pracoviska (pole, pastvina, les). Pravdou o raste a práci je tento záznam, preto statok hospodári aj vtedy, keď
 * je hráč ďaleko. V načítanom svete sa však žne len to, čo naozaj stojí: čo zoberie hráč, to už sklad nedostane.
 * Mimo načítaného sveta sa žne z počtu {@link #ripe}, ktorý sa pri hráčovi stále prepočítava podľa blokov, a po návrate
 * sa bloky upravia podľa záznamu ({@code shown*}). Úroda preto nikdy nevznikne dvakrát.
 */
public final class Zone {
    public static final int MIN = 4, MAX = 32;

    /** Strom v lese. {@code growth} −1 = prázdne miesto; {@code shown} 0 nič, 1 sadenica, 2 strom (čo stojí vo svete). */
    public static final class Tree {
        static final Codec<Tree> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("at").forGetter(t -> t.at),
                Codec.INT.fieldOf("growth").forGetter(t -> t.growth),
                Codec.INT.fieldOf("shown").forGetter(t -> t.shown)).apply(i, Tree::new));
        public final BlockPos at;
        public int growth;
        public int shown;

        public Tree(BlockPos at, int growth, int shown) {
            this.at = at;
            this.growth = growth;
            this.shown = shown;
        }
    }

    /** Čo naposledy videl svet; rozdiel sa po návrate hráča dorovná. */
    private record Shown(int cycle, boolean working, int cursor) {
        static final Codec<Shown> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("cycle").forGetter(Shown::cycle), Codec.BOOL.fieldOf("working").forGetter(Shown::working),
                Codec.INT.fieldOf("cursor").forGetter(Shown::cursor)).apply(i, Shown::new));
    }

    public static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(z -> z.id),
            Codec.STRING.xmap(ZoneUse::valueOf, ZoneUse::name).fieldOf("use").forGetter(z -> z.use),
            Codec.INT.listOf(4, 4).fieldOf("area").forGetter(z -> List.of(z.x0, z.z0, z.x1, z.z1)),
            Codec.BOOL.fieldOf("working").forGetter(z -> z.working),
            Codec.INT.fieldOf("growth").forGetter(z -> z.growth),
            Codec.INT.fieldOf("cells").forGetter(z -> z.cells),
            Codec.INT.fieldOf("cursor").forGetter(z -> z.cursor),
            Codec.INT.fieldOf("ripe").forGetter(z -> z.ripe),
            Codec.INT.fieldOf("cycle").forGetter(z -> z.cycle),
            Shown.CODEC.fieldOf("shown").forGetter(z -> new Shown(z.shownCycle, z.shownWorking, z.shownCursor)),
            Tree.CODEC.listOf().optionalFieldOf("trees", List.of()).forGetter(z -> z.trees),
            Codec.INT.listOf().optionalFieldOf("herd", List.of()).forGetter(z -> List.of(z.herd[0], z.herd[1], z.herd[2], z.herd[3])),
            Codec.BOOL.optionalFieldOf("helper", false).forGetter(z -> z.helper)
    ).apply(i, (id, use, area, working, growth, cells, cursor, ripe, cycle, shown, trees, herd, helper) -> {
        Zone z = new Zone(id, use, area.get(0), area.get(1), area.get(2), area.get(3));
        z.working = working;
        z.growth = growth;
        z.cells = cells;
        z.cursor = cursor;
        z.ripe = ripe;
        z.cycle = cycle;
        z.shownCycle = shown.cycle;
        z.shownWorking = shown.working;
        z.shownCursor = shown.cursor;
        z.trees.addAll(trees);
        for (int k = 0; k < Math.min(4, herd.size()); k++) z.herd[k] = herd.get(k);
        z.helper = helper;
        return z;
    }));

    public final UUID id;
    public final ZoneUse use;
    public final int x0, z0, x1, z1;
    /** Pole a pastvina: práve sa obrába (inak rastie). Nové pole začína orbou a sejbou. */
    public boolean working = true;
    /** Ticky rastu od poslednej práce. */
    public int growth;
    /** Obrábateľné políčka (pole) alebo zvieratá (pastvina). */
    public int cells;
    /** Koľko políčok je v tomto kole hotových. */
    public int cursor;
    /** Zrelé políčka, ktoré ešte čakajú na žatvu. */
    public int ripe;
    public int cycle;
    public int shownCycle, shownCursor;
    public boolean shownWorking = true;
    public final List<Tree> trees = new ArrayList<>();
    /** Dospelé zvieratá: krava, prasa, ovca, sliepka. */
    public final int[] herd = new int[4];
    /** Pole: stojí tu strašiak. Pastvina: stojí tu kŕmidlo. */
    public boolean helper;

    // Neukladá sa:
    /** Políčka v poradí práce; {@code null} = treba prehľadať svet. */
    public List<BlockPos> soil;
    public int scanIn;
    /** Len testy: správa sa, akoby pozemok nebol načítaný. */
    public boolean away;
    /** Prečo sa na pozemku nerobí ({@code null} = robí alebo rastie). */
    public Workplace.Status blocked;

    public Zone(UUID id, ZoneUse use, int xa, int za, int xb, int zb) {
        this.id = id;
        this.use = use;
        this.x0 = Math.min(xa, xb);
        this.z0 = Math.min(za, zb);
        this.x1 = Math.max(xa, xb);
        this.z1 = Math.max(za, zb);
    }

    public int width() { return x1 - x0 + 1; }
    public int depth() { return z1 - z0 + 1; }
    public int area() { return width() * depth(); }
    public BlockPos center(int y) { return new BlockPos((x0 + x1) / 2, y, (z0 + z1) / 2); }
    public boolean overlaps(int ax, int az, int bx, int bz) { return x0 <= bx && ax <= x1 && z0 <= bz && az <= z1; }
    public boolean contains(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }

    /** Rast v tickoch do zrelosti. */
    public int full(int percent) { return (int) Math.max(200L, use.days() * 24_000L * 100 / Math.max(1, percent)); }

    /** Koľko percent je hotových (rast alebo práca; les: podiel vzrastených stromov). */
    public int percent(int speed) {
        if (use.forest()) return trees.isEmpty() ? 0 : (int) (trees.stream().filter(t -> t.growth >= full(speed)).count() * 100 / trees.size());
        if (working) return cells == 0 ? 0 : Math.min(100, cursor * 100 / cells);
        return (int) Math.min(100, growth * 100L / full(speed));
    }

    /** Dokončené kolo práce: pole je zasiate a rastie. */
    public void startGrowing() {
        working = false;
        growth = 0;
        cursor = 0;
        ripe = 0;
    }

    /** Úroda dozrela. */
    public void ripen() {
        working = true;
        cursor = 0;
        ripe = cells;
        cycle++;
    }

    public void show() {
        shownCycle = cycle;
        shownWorking = working;
        shownCursor = cursor;
    }

    /** Svet nevidel, čo sa na pozemku stalo, kým bol hráč preč. */
    public boolean stale() { return shownCycle != cycle || shownWorking != working || shownCursor != cursor; }
}

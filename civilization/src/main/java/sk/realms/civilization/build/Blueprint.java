package sk.realms.civilization.build;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;

/**
 * Plán stavby. Bod (0, 0, 0) je prvý blok nad trávou; {@code front} je strana vchodu v pláne. Plány leží v JAR-e modu
 * (data/realms_civilization/stavby, generuje tools/art/civ/plany.py), preto ich server aj klient čítajú rovnako.
 */
public final class Blueprint {
    public enum Kind {
        HOUSE, LARGE_HOUSE, BUILDER(Job.KEEPER, 2), WAREHOUSE(Job.COURIER, 4), TOWN_HALL, FORESTER(Job.FORESTER, 4), FARM(Job.FARMER, 6), KITCHEN(Job.COOK, 3), TAVERN(Job.INNKEEPER, 2), BREWERY(Job.BREWER, 3), SCHOOL(Job.TEACHER, 2), INFIRMARY(Job.HEALER, 2), CEMETERY,
        SAWMILL(Job.CARPENTER, 3), SMITHY(Job.SMITH, 3), MASONRY(Job.MASON, 3), BAKERY(Job.BAKER, 2), MINE(Job.MINER, 6), MARKET(Job.TRADER, 3), TREASURY, GUARDHOUSE(Job.GUARD, 4), PALACE(Job.HOST, sk.realms.civilization.core.House.STAFF), HERBARY(Job.HERBALIST, 6),
        // C9: inštitúcie. Budovu a ľudí má Civilization, pravidlá smie dodať ďalší mod (api/InstitutionRules).
        PORT(Job.FISHER, 4), SHIPYARD(Job.SHIPWRIGHT, 4), CHURCH(Job.PRIEST, 2), ACADEMY(Job.SCHOLAR, 3), OFFICE(Job.CLERK, 3),
        BATHS(Job.BATHER, 2), ARENA(Job.GLADIATOR, 4);

        private final Job job;
        private final int seats;

        Kind() { this(Job.NONE, 0); }

        Kind(Job job, int seats) {
            this.job = job;
            this.seats = seats;
        }

        /** Povolanie, ktoré sa v budove vykonáva ({@code NONE} = nie je to pracovisko). */
        public Job job() { return job; }
        /** Najviac ľudí, ktorí tu môžu robiť. */
        public int seats() { return seats; }
        public boolean workplace() { return seats > 0; }
        /** Dielňa alebo baňa: vyrába podľa cieľových zásob. */
        public boolean workshop() { return ordinal() >= SAWMILL.ordinal() && ordinal() <= MINE.ordinal() || this == SHIPYARD; }
        /** Budova, ktorej pravidlá môže prevziať ďalší mod. */
        public boolean institution() { return ordinal() >= PORT.ordinal(); }
        /** Má pracovisko vlastné pozemky (polia, lesy)? */
        public boolean land() { return this == FORESTER || this == FARM; }
        public static Kind of(Job job) {
            for (Kind k : values()) if (k.workplace() && k.job == job) return k;
            return null;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String translationKey() { return "realms_civilization.building." + key(); }
        /** Koľko ľudí obslúži jeden učiteľ, liečiteľ, kňaz, učenec, úradník, kúpeľník alebo gladiátor. */
        public int care() {
            return switch (this) {
                case SCHOOL -> 14;
                case INFIRMARY -> 6;
                case CHURCH -> 60;
                case ACADEMY -> 10;
                case OFFICE -> 80;
                case BATHS -> 60;
                case ARENA -> 40;
                default -> 0;
            };
        }
        /** Jediný vzhľad pre všetky zamerania. */
        public boolean shared() { return this == PALACE || this == HERBARY; }
        public boolean home() { return this == HOUSE || this == LARGE_HOUSE; }
    }

    /** Jeden blok stavby: poloha voči počiatku (už otočená), stav a poradie skupiny. */
    public record Part(BlockPos at, BlockState state, int rank) {
    }

    private static final String DIR = "/data/realms_civilization/stavby/";
    private static final Map<String, Blueprint> ALL = new LinkedHashMap<>();
    /** Platné plány pre zameranie a druh budovy, domy majú viac podôb s rovnakým pozemkom; {@link #ALL} pozná aj nahradené plány starších osád. */
    private static final Map<String, List<Blueprint>> CURRENT = new LinkedHashMap<>();

    private final String id;
    private final Focus focus;
    private final Kind kind;
    private final int x0, z0, x1, z1, low, high;
    private final Direction front;
    private final BlockPos door;
    private final @Nullable List<String> source;
    private final Map<Direction, List<Part>> layouts = new EnumMap<>(Direction.class);
    private @Nullable Map<Material, Integer> materials;
    /** Len vlastná stavba hráča: pracovný stôl a počet postelí, lebo jej bloky sa neevidujú. */
    private @Nullable BlockPos ownDesk;
    private int ownBeds = -1;

    private Blueprint(String id, Focus focus, Kind kind, int[] n, Direction front, BlockPos door, @Nullable List<String> source) {
        this.id = id;
        this.focus = focus;
        this.kind = kind;
        this.x0 = n[0];
        this.z0 = n[1];
        this.x1 = n[2];
        this.z1 = n[3];
        this.low = n[4];
        this.high = n[5];
        this.front = front;
        this.door = door;
        this.source = source;
    }

    static {
        for (String line : read("stavby.txt")) {
            Blueprint b = register(line, null);
            CURRENT.computeIfAbsent(key(b), k -> new ArrayList<>()).add(b);
        }
        // Pôvodné domy: už postavené sa podľa nich opravujú a búrajú, nové sa podľa nich nestavajú.
        for (String line : read("stare.txt")) register(line, null);
    }

    private static String key(Blueprint b) { return b.focus.key() + "_" + b.kind.key(); }

    private static Blueprint register(String line, @Nullable List<String> source) {
        String[] f = line.trim().split(" ");
        int[] n = new int[6];
        for (int i = 0; i < 6; i++) n[i] = Integer.parseInt(f[3 + i]);
        Blueprint b = new Blueprint(f[0], Focus.of(f[1]), Kind.valueOf(f[2].toUpperCase(java.util.Locale.ROOT)), n, Direction.byName(f[9]),
                new BlockPos(Integer.parseInt(f[10]), Integer.parseInt(f[11]), Integer.parseInt(f[12])), source);
        ALL.put(b.id, b);
        return b;
    }

    /** Len pre testy: malý plán zapísaný priamo v teste. */
    public static Blueprint devRegister(String header, List<String> lines) { return register(header, lines); }

    private static final String OWN = "own:";
    private static final Map<String, Blueprint> OWNED = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean own(String id) { return id.startsWith(OWN); }
    public boolean own() { return own(id); }

    /** Zápis vlastnej stavby hráča: druh, rozmery, vchod, stôl a postele. Všetko je v názve, takže ho vie prečítať server aj klient. */
    public static String ownId(Kind kind, int w, int d, int low, int high, Direction front, BlockPos door, @Nullable BlockPos desk, int beds) {
        return OWN + kind.key() + ":" + w + ":" + d + ":" + low + ":" + high + ":" + front.getName() + ":" + door.getX() + "." + door.getY() + "." + door.getZ()
                + ":" + (desk == null ? "-" : desk.getX() + "." + desk.getY() + "." + desk.getZ()) + ":" + beds;
    }

    private static @Nullable Blueprint parse(String id) {
        try {
            String[] f = id.split(":");
            Direction front = Direction.byName(f[6]);
            int w = Integer.parseInt(f[2]), d = Integer.parseInt(f[3]);
            if (f.length != 10 || front == null || front.getAxis().isVertical() || w < 1 || d < 1 || w > 64 || d > 64) return null;
            Blueprint b = new Blueprint(id, Focus.TRADE, Kind.valueOf(f[1].toUpperCase(java.util.Locale.ROOT)), new int[]{0, 0, w - 1, d - 1, Integer.parseInt(f[4]), Integer.parseInt(f[5])}, front, point(f[7]), List.of());
            b.ownDesk = f[8].equals("-") ? null : point(f[8]);
            b.ownBeds = Integer.parseInt(f[9]);
            return b;
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return null;
        }
    }

    private static BlockPos point(String s) {
        String[] n = s.split("\\.");
        return new BlockPos(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
    }

    public static @Nullable Blueprint get(String id) { return own(id) ? OWNED.computeIfAbsent(id, Blueprint::parse) : ALL.get(id); }
    public static Collection<Blueprint> all() { return CURRENT.values().stream().flatMap(List::stream).toList(); }
    /** Všetky podoby budovy, ktoré sa dnes stavajú; prvá je základná. */
    public static List<Blueprint> looks(Focus focus, Kind kind) { return CURRENT.getOrDefault((kind.shared() ? Focus.CAPITAL : focus).key() + "_" + kind.key(), List.of()); }
    public static @Nullable Blueprint of(Focus focus, Kind kind) { return of(focus, kind, 0); }
    /** Podoba číslo {@code n} dookola, aby na ulici nestáli vedľa seba rovnaké domy. */
    public static @Nullable Blueprint of(Focus focus, Kind kind, int n) {
        List<Blueprint> all = looks(focus, kind);
        return all.isEmpty() ? null : all.get(Math.floorMod(n, all.size()));
    }
    /** Dá sa plán stavať v osade s týmto zameraním? */
    public boolean fits(Focus f) { return focus == f || kind.shared(); }

    public String id() { return id; }
    public Focus focus() { return focus; }
    public Kind kind() { return kind; }
    public int width() { return front.getAxis() == Direction.Axis.Z ? x1 - x0 + 1 : z1 - z0 + 1; }
    public int depth() { return front.getAxis() == Direction.Axis.Z ? z1 - z0 + 1 : x1 - x0 + 1; }
    public int height() { return high + 1; }

    private static List<String> read(String file) {
        try (InputStream in = Blueprint.class.getResourceAsStream(DIR + file)) {
            if (in == null) throw new IllegalStateException("Chýba plán " + file);
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().filter(l -> !l.isBlank()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Rotation rotation(Direction facing) {
        for (Rotation r : Rotation.values()) if (r.rotate(front) == facing) return r;
        throw new IllegalArgumentException("Smer " + facing);
    }

    /** Pozemok (vrátane pivnice) pri danom počiatku a natočení. */
    public BoundingBox box(BlockPos origin, Direction facing) {
        Rotation r = rotation(facing);
        return BoundingBox.fromCorners(origin.offset(new BlockPos(x0, low, z0).rotate(r)), origin.offset(new BlockPos(x1, high, z1).rotate(r)));
    }

    /** Počiatok stavby, ak má byť stred predného okraja na mieste {@code pin}. */
    public BlockPos origin(BlockPos pin, Direction facing) {
        BoundingBox b = box(BlockPos.ZERO, facing);
        int mx = Math.floorDiv(b.minX() + b.maxX(), 2), mz = Math.floorDiv(b.minZ() + b.maxZ(), 2);
        return switch (facing) {
            case NORTH -> pin.offset(-mx, 0, -b.minZ());
            case SOUTH -> pin.offset(-mx, 0, -b.maxZ());
            case WEST -> pin.offset(-b.minX(), 0, -mz);
            default -> pin.offset(-b.maxX(), 0, -mz);
        };
    }

    /** Miesto pred vchodom (kde čata stojí a kam sa presunie zaseknutý staviteľ). */
    public BlockPos entrance(BlockPos origin, Direction facing) {
        return origin.offset(door.rotate(rotation(facing))).relative(facing);
    }

    /** Pracovný stôl budovy (píla, sýpka, sporák, výčap…), alebo {@code null}. */
    public @Nullable BlockPos desk(BlockPos origin, Direction facing) {
        if (own()) return ownDesk == null ? null : origin.offset(ownDesk);
        for (Part p : layout(facing)) if (p.state().getBlock() instanceof sk.realms.civilization.content.DeskBlock && (kind != Kind.PALACE || p.state().is(sk.realms.civilization.content.CivContent.GUEST_BOOK.get())) && (kind != Kind.HERBARY || p.state().is(sk.realms.civilization.content.CivContent.HERB_COUNTER.get()))) return origin.offset(p.at());
        return null;
    }

    /** Bloky stavby v poradí práce: konštrukcia zdola nahor, potom dvere, postele a svetlá, nakoniec voda. */
    public synchronized List<Part> layout(Direction facing) {
        return layouts.computeIfAbsent(facing, f -> {
            Rotation r = rotation(f);
            List<BlockState> palette = new ArrayList<>();
            List<Part> parts = new ArrayList<>();
            for (String line : source == null ? read(id + ".txt") : source) {
                if (line.startsWith("P ")) {
                    try {
                        BlockState s = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, line.substring(2), false).blockState().rotate(r);
                        palette.add(s.hasProperty(BlockStateProperties.PERSISTENT) ? s.setValue(BlockStateProperties.PERSISTENT, true) : s);
                    } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                        throw new IllegalStateException(id + ": " + line, e);
                    }
                    continue;
                }
                String[] n = line.split(" ");
                int x = Integer.parseInt(n[1]), y = Integer.parseInt(n[2]), z = Integer.parseInt(n[3]), count = Integer.parseInt(n[4]);
                BlockState s = palette.get(Integer.parseInt(n[5]));
                for (int i = 0; i < count; i++) parts.add(new Part(new BlockPos(x + i, y, z).rotate(r), s, rank(s)));
            }
            parts.sort(Comparator.comparingInt(Part::rank).thenComparingInt(p -> p.at().getY()).thenComparingInt(p -> p.at().getX()).thenComparingInt(p -> p.at().getZ()));
            return List.copyOf(parts);
        });
    }

    private static int rank(BlockState s) {
        Block b = s.getBlock();
        if (s.isAir()) return 0;
        if (s.liquid()) return 3;
        if (b instanceof DoorBlock || b instanceof BedBlock || b instanceof LanternBlock || b instanceof CarpetBlock || b instanceof LadderBlock || b instanceof BellBlock
                || b instanceof FlowerPotBlock || b instanceof FallingBlock || s.hasBlockEntity()) return 2;
        return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ? 2 : 1;
    }

    /** Suroviny na celú stavbu v dieloch (bez základov, tie závisia od terénu). */
    public synchronized Map<Material, Integer> materials() {
        if (materials == null) {
            Map<Material, Integer> m = new EnumMap<>(Material.class);
            for (Part p : layout(front)) {
                Cost c = Cost.of(p.state());
                if (!c.free()) m.merge(c.material(), c.units(), Integer::sum);
            }
            materials = m;
        }
        return materials;
    }

    /** Bloky stavby bez zeme a vzduchu. */
    public int size() {
        int n = 0;
        for (Part p : layout(front)) if (!Cost.of(p.state()).free()) n++;
        return n;
    }

    public int beds() {
        if (own()) return ownBeds;
        int n = 0;
        for (Part p : layout(front)) if (p.state().getBlock() instanceof BedBlock && p.state().getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT) n++;
        return n;
    }

    /** Stĺpec → blok stavby podľa polohy (pre prácu na stavbe). */
    public Map<BlockPos, BlockState> index(Direction facing) {
        Map<BlockPos, BlockState> m = new HashMap<>();
        for (Part p : layout(facing)) m.put(p.at(), p.state());
        return m;
    }
}

package sk.realms.economy.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Plán stavby podniku vygenerovaný z {@code tools/art/podniky/plany.py}. Bod (0, 0, 0) je prvý blok nad trávou v osi stavby, predok hľadí na juh.
 * Zoznam stavieb je v pamäti stále (pár riadkov), bloky sa čítajú až pri stavaní a pamäť ich smie uvoľniť.
 */
public final class VenuePlan {
    /** Údaje do výberu. {@code kind} = typy firiem malými písmenami oddelené čiarkou (prvý určuje reči návštevníkov), {@code parts} = funkčné bloky a ich počet. */
    public record Info(String id, String kind, long price, int x0, int z0, int x1, int z1, int low, int top, Map<String, Integer> parts) {
        /** Cena stavby pri dnešnej mzde mesta (v pláne je napísaná pri počiatočnej). */
        @Override
        public long price() { return sk.realms.economy.core.PriceLevel.live(price); }

        public String nameKey() { return "realms_economy.venue." + id.substring(id.lastIndexOf('/') + 1); }
        public String noteKey() { return nameKey() + ".note"; }
        /** Prvý typ firmy: reči návštevníkov. */
        public String mainKind() { return kind.split(",")[0]; }
        public int width() { return x1 - x0 + 1; }
        public int depth() { return z1 - z0 + 1; }

        /** Pozemok vo svete (vodorovne celý, zvislo od podlahy po strechu). */
        public BoundingBox lot(BlockPos origin, Direction facing) {
            return BoundingBox.fromCorners(origin.offset(new BlockPos(x0, 0, z0).rotate(turn(facing))), origin.offset(new BlockPos(x1, top, z1).rotate(turn(facing))));
        }

        /** Počiatok plánu, keď stred predného okraja pozemku leží na {@code front}. */
        public BlockPos origin(BlockPos front, Direction facing) { return front.subtract(new BlockPos(0, 0, z1).rotate(turn(facing))); }
    }

    public record Clerk(Vec3 at, float yaw, String profession, int level) {
    }

    /** Hlavná tabuľa: kváder dosky a strana, na ktorej je meno firmy. */
    public record Board(AABB box, Direction side) {
    }

    /** Plány spred 28. 12. 2026 (skladané z úlomkov menších než blok): neponúkajú sa, slúžia len budovám, ktoré už vo svetoch stoja. */
    public static final String OLD = "stare/";
    /** Bloky Civilization v plánoch podnikov a čo príde namiesto nich, keď ten mod chýba. */
    private static final Map<String, String> SUBSTITUTE = substitutes();
    private static final Map<String, Info> INDEX = index("");
    /** Plány z 28. 12. (bloky {@code town_*}), nahradené 29. 12. budovami z blokov {@code korun_*}. */
    public static final String OLD_TOWN = OLD + "mesto/";
    private static final Map<String, Info> RETIRED = new HashMap<>(index(OLD));
    static { RETIRED.putAll(index(OLD_TOWN)); }
    private static final java.util.Set<String> CITY_LOOK = java.util.stream.Stream.concat(INDEX.keySet().stream(), RETIRED.keySet().stream()).filter(id -> VenuePlan.class.getResource("/data/realms_economy/podniky/" + id + "_finance.txt") != null)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final Map<String, SoftReference<VenuePlan>> LOADED = new HashMap<>();

    public final Info info;
    public final BlockPos[] pos;
    public final BlockState[] state;
    public final List<Clerk> clerks = new ArrayList<>();
    public final List<Board> boards = new ArrayList<>();

    /** Vzhľad mesta, ktorý hráč môže zvoliť namiesto pôvodného; kľúč stavby je potom {@code banka1@finance}. Tvar, cena a vybavenie sú rovnaké. */
    public static final String CITY = "finance";

    public static String key(String id, boolean city) { return city ? id + "@" + CITY : id; }

    private static String base(String key) { return key.endsWith("@" + CITY) ? key.substring(0, key.length() - CITY.length() - 1) : key; }

    /** Má táto stavba aj vzhľad mesta? Hala burzy a stavby v štýle Hlavného mesta nie. */
    public static boolean hasCity(String key) { return CITY_LOOK.contains(base(key)); }

    private VenuePlan(Info info, boolean city) {
        this.info = info;
        List<BlockState> palette = new ArrayList<>();
        List<BlockPos> p = new ArrayList<>();
        List<BlockState> s = new ArrayList<>();
        for (String line : lines(info.id + ".txt")) {
            String[] t = line.split(" ");
            switch (t[0]) {
                case "P" -> palette.add(state(t[1]));
                case "B" -> {
                    BlockState b = palette.get(Integer.parseInt(t[5]));
                    for (int i = 0, n = Integer.parseInt(t[4]); i < n; i++) {
                        p.add(new BlockPos(Integer.parseInt(t[1]) + i, Integer.parseInt(t[2]), Integer.parseInt(t[3])));
                        s.add(b);
                    }
                }
                case "E" -> clerks.add(new Clerk(new Vec3(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3])), Float.parseFloat(t[4]), t[5], Integer.parseInt(t[6])));
                case "S" -> boards.add(new Board(new AABB(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]), Double.parseDouble(t[4]), Double.parseDouble(t[5]), Double.parseDouble(t[6])),
                        switch (t[7]) { case "n" -> Direction.NORTH; case "e" -> Direction.EAST; case "w" -> Direction.WEST; default -> Direction.SOUTH; }));
                default -> throw new IllegalStateException(info.id + ": " + line);
            }
        }
        pos = p.toArray(BlockPos[]::new);
        state = s.toArray(BlockState[]::new);
        if (city) recolor();
    }

    /** Vymení bloky za bloky mesta zo súboru {@code <stavba>_finance.txt}; miesta sú tie isté ako v pôvodnom pláne. */
    private void recolor() {
        Map<BlockPos, Integer> at = new HashMap<>();
        for (int i = 0; i < pos.length; i++) at.put(pos[i], i);
        List<BlockState> palette = new ArrayList<>();
        for (String line : lines(info.id + "_" + CITY + ".txt")) {
            String[] t = line.split(" ");
            if (t[0].equals("P")) palette.add(state(t[1]));
            else for (int i = 0, n = Integer.parseInt(t[4]); i < n; i++) {
                state[at.get(new BlockPos(Integer.parseInt(t[1]) + i, Integer.parseInt(t[2]), Integer.parseInt(t[3])))] = palette.get(Integer.parseInt(t[5]));
            }
        }
    }

    /** Blok z modu, ktorý nie je nainštalovaný, ostane prázdny (Štátny dom bez Governance nikto neponúka). */
    private static BlockState state(String text) {
        String mod = text.substring(0, text.indexOf(':'));
        if (!mod.equals("minecraft") && !net.neoforged.fml.ModList.get().isLoaded(mod)) {
            int props = text.indexOf('[');
            String other = SUBSTITUTE.get(props < 0 ? text : text.substring(0, props));
            if (other == null) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            text = other.endsWith("_stairs") || other.endsWith("_slab") || other.endsWith("_door") ? other + text.substring(props) : other;
        }
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, true).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(text, e);
        }
    }

    public static Collection<Info> all() { return INDEX.values(); }

    public static @Nullable Info info(String key) {
        String id = !key.equals(base(key)) && hasCity(key) ? base(key) : key;
        return id.startsWith(OLD) ? RETIRED.get(id) : INDEX.get(id);
    }

    /** Kľúč plánu, podľa ktorého bola budova naozaj postavená; {@code plans} = číslo prerábky, pri ktorej sa svet naposledy uložil. */
    static String retired(String key, int plans) {
        String was = plans < 1 && info(OLD + key) != null ? OLD + key : OLD_TOWN + key;
        return key.startsWith(OLD) || info(was) == null ? key : was;
    }

    private static Map<String, String> substitutes() {
        Map<String, String> out = new HashMap<>();
        for (String line : lines("nahrady.txt")) out.put(line.substring(0, line.indexOf(' ')), line.substring(line.indexOf(' ') + 1));
        return out;
    }


    public static List<Info> of(String kind) { return INDEX.values().stream().filter(i -> List.of(i.kind.split(",")).contains(kind)).toList(); }

    public static VenuePlan get(String id) {
        SoftReference<VenuePlan> r = LOADED.get(id);
        VenuePlan p = r == null ? null : r.get();
        if (p == null) LOADED.put(id, new SoftReference<>(p = new VenuePlan(info(id), !base(id).equals(id))));
        return p;
    }

    /** Otočenie plánu, ktorého predok hľadí na juh, tak, aby hľadel na {@code facing}. */
    public static Rotation turn(Direction facing) {
        return switch (facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Bod plánu (v rohoch blokov, nie v stredoch) vo svete. */
    public static Vec3 point(BlockPos origin, Direction facing, Vec3 v) {
        double x = v.x - .5, z = v.z - .5;
        double rx = switch (facing) { case WEST -> -z; case NORTH -> -x; case EAST -> z; default -> x; };
        double rz = switch (facing) { case WEST -> x; case NORTH -> -z; case EAST -> -x; default -> z; };
        return new Vec3(origin.getX() + rx + .5, origin.getY() + v.y, origin.getZ() + rz + .5);
    }

    /** Schody, ploty, múriky a tabule skla si tvar dopočítajú podľa susedov až na hotovej stavbe. */
    static boolean shaped(BlockState s) { return s.getBlock() instanceof StairBlock || s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock; }

    private static Map<String, Info> index(String folder) {
        Map<String, Info> out = new LinkedHashMap<>();
        for (String line : lines(folder + "stavby.txt")) {
            String[] t = line.split(" ");
            Map<String, Integer> parts = new LinkedHashMap<>();
            for (String q : t[9].split(",")) parts.put(q.substring(0, q.indexOf(':')), Integer.parseInt(q.substring(q.indexOf(':') + 1)));
            out.put(folder + t[0], new Info(folder + t[0], t[1], Long.parseLong(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4]), Integer.parseInt(t[5]), Integer.parseInt(t[6]),
                    Integer.parseInt(t[7]), Integer.parseInt(t[8]), parts));
        }
        return out;
    }

    private static List<String> lines(String file) {
        try (InputStream in = VenuePlan.class.getResourceAsStream("/data/realms_economy/podniky/" + file);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return r.lines().toList();
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}

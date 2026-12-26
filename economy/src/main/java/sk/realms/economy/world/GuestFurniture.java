package sk.realms.economy.world;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.VenueBlock;

/**
 * Nábytkové mody v našich budovách. Keď ich hráč má, stoličky a kreslá sú z nich a robia to, čo v tom mode;
 * bez nich ostáva náš nábytok. Mody nie sú závislosť a ich modely ani textúry nepreberáme, poznáme len mená blokov.
 */
public final class GuestFurniture {
    /** Náš tvar (generátor v tools/art/podniky) a bloky, ktoré ho nahradia; berie sa prvý, ktorý v hre je. */
    private static final Map<String, List<String>> WANTED = Map.of(
            "chair", List.of("mcwfurnitures:dark_oak_chair", "pfm:oak_chair_classic_blue"),
            "armchair", List.of("pfm:arm_chair_leather"));
    private static final Map<String, Shape> SHAPES = shapes();

    /** Tvar nášho kusa; {@code front} je predok v neotočenom modeli, {@code top} je operadlo v bloku nad sedadlom. */
    record Shape(String name, Direction front, boolean top) {
    }

    private GuestFurniture() {
    }

    private static Map<String, Shape> shapes() {
        Map<String, Shape> out = new HashMap<>();
        try (InputStream in = GuestFurniture.class.getResourceAsStream("/data/realms_economy/podniky/tvary.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] p = line.split(" ");
                boolean top = p[1].endsWith("_top");
                for (String part : p[2].split(",")) {
                    String[] n = part.split(":");
                    Direction front = switch (n[1]) { case "n" -> Direction.NORTH; case "e" -> Direction.EAST; case "s" -> Direction.SOUTH; case "w" -> Direction.WEST; default -> Direction.SOUTH; };
                    out.put(p[0] + "#" + n[0], new Shape(top ? p[1].substring(0, p[1].length() - 4) : p[1], front, top));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    /** Tvar z generátora, alebo {@code null}, keď ho žiadny mod nenahrádza. */
    static @Nullable Shape shape(BlockState s) {
        return s.getBlock() instanceof VenueBlock b ? SHAPES.get(BuiltInRegistries.BLOCK.getKey(b).getPath() + "#" + s.getValue(b.part())) : null;
    }

    private static Stream<Block> guests(String shape) {
        return WANTED.get(shape).stream().map(Identifier::parse).filter(BuiltInRegistries.BLOCK::containsKey).map(BuiltInRegistries.BLOCK::getValue);
    }

    /** Čo má stáť na mieste plánu: hosť, vzduch nad ním (operadlo našej stoličky siaha o blok vyššie), alebo pôvodný blok. */
    static BlockState pick(BlockState own) {
        Shape shape = shape(own);
        Block guest = shape == null ? null : guests(shape.name).findFirst().orElse(null);
        if (guest == null) return own;
        if (shape.top) return Blocks.AIR.defaultBlockState();
        BlockState s = guest.defaultBlockState();
        if (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s;
        // Naša časť s facing=south je neotočená. Macaw's má facing tam, kam sa pozerá sediaci, Paladin's na operadlo.
        Direction front = VenuePlan.turn(own.getValue(VenueBlock.FACING)).rotate(shape.front);
        return s.setValue(BlockStateProperties.HORIZONTAL_FACING, BuiltInRegistries.BLOCK.getKey(guest).getNamespace().equals("pfm") ? front.getOpposite() : front);
    }

    /** Stojí na mieste plánovaného kusa jeho náhrada? */
    static boolean replaced(BlockState planned, BlockState now) {
        Shape shape = shape(planned);
        return shape != null && guests(shape.name).anyMatch(now::is);
    }

    /** Budova postavená skôr, než hráč mod pridal: kusy, ktoré ešte stoja podľa plánu, sa vymenia. */
    static void refit(ServerLevel level, BlockPos origin, Rotation turn, BlockPos[] pos, BlockState[] state) {
        if (WANTED.keySet().stream().allMatch(k -> guests(k).findAny().isEmpty())) return;
        for (int i = 0; i < pos.length; i++) {
            BlockState next = pick(state[i]);
            if (next == state[i]) continue;
            BlockPos p = origin.offset(pos[i].rotate(turn));
            if (level.isLoaded(p) && level.getBlockState(p).is(state[i].getBlock())) level.setBlock(p, next.rotate(turn), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}

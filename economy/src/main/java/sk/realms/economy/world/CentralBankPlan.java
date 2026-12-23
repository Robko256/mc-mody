package sk.realms.economy.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CentralBlock;
import sk.realms.economy.content.CentralBankContent;
import sk.realms.economy.content.CentralParts;

/**
 * Plán budovy centrálnej banky z {@code building.txt} (vygeneroval {@code tools/art/cb}). Bod (0, 0, 0) je prvý blok nad trávou v osi
 * budovy, predok hľadí na juh. Pozemok {@code x0..x1 × z0..z1} si stavba celý zarovná a banka ho stráži.
 */
public final class CentralBankPlan {
    /** Najvyšší a najnižší bod stráženého územia voči {@code y = 0}. */
    public static final int TOP = 62, BOTTOM = -5;

    public record Clerk(double x, double y, double z, float yaw, CentralBlock.Role role, String profession, int level) {
    }

    private static @Nullable CentralBankPlan plan;

    public final String version;
    public final int x0, z0, x1, z1;
    public final BlockPos[] pos;
    public final BlockState[] state;
    public final List<Clerk> clerks;

    private CentralBankPlan() {
        String v = "";
        int[] lot = new int[4];
        List<BlockState> palette = new ArrayList<>();
        List<BlockPos> p = new ArrayList<>();
        List<BlockState> s = new ArrayList<>();
        List<Clerk> people = new ArrayList<>();
        for (String line : CentralParts.lines("building.txt")) {
            String[] t = line.split(" ");
            switch (t[0]) {
                case "V" -> v = t[1];
                case "L" -> {
                    for (int i = 0; i < 4; i++) lot[i] = Integer.parseInt(t[i + 1]);
                }
                case "P" -> {
                    try {
                        palette.add(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, t[1], true).blockState());
                    } catch (CommandSyntaxException e) {
                        throw new IllegalStateException(line, e);
                    }
                }
                case "B" -> {
                    p.add(new BlockPos(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3])));
                    s.add(palette.get(Integer.parseInt(t[4])));
                }
                case "E" -> people.add(new Clerk(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]), Float.parseFloat(t[4]),
                        CentralBankContent.role(t[5]), t[6], Integer.parseInt(t[7])));
                default -> throw new IllegalStateException(line);
            }
        }
        version = v;
        x0 = lot[0];
        z0 = lot[1];
        x1 = lot[2];
        z1 = lot[3];
        pos = p.toArray(BlockPos[]::new);
        state = s.toArray(BlockState[]::new);
        clerks = List.copyOf(people);
    }

    /** Načíta sa pri prvom použití (asi 17-tisíc riadkov) a ostane v pamäti. */
    public static CentralBankPlan get() {
        if (plan == null) plan = new CentralBankPlan();
        return plan;
    }

    /** Schody a tabule si tvar dopočítajú podľa susedov až na hotovej stavbe. */
    static boolean shaped(BlockState s) { return s.getBlock() instanceof StairBlock || s.getBlock() instanceof CrossCollisionBlock; }
}

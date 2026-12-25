package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CentralBlock;
import sk.realms.economy.content.Fittings;
import sk.realms.economy.content.PanelBlock;
import sk.realms.economy.content.TallBlock;
import sk.realms.economy.content.VenueBlock;

/**
 * Väčší predmet z viacerých buniek (lev, stĺp, prepážka, regál, tabuľa, trezor…) má pod mierením jeden spoločný obrys, nie mriežku
 * blokov. Obrys sa skladá z tvarov buniek a drží sa v pamäti, kým sa hráč díva na tú istú bunku.
 */
final class ObjectOutline {
    /** Hrubšia mriežka obrysu na jednu bunku a najviac buniek jedného predmetu. */
    private static final int NX = 8, NY = 8, MAX = 360, REACH = 24, KEEP_TICKS = 20;

    private record Edge(float x0, float y0, float z0, float x1, float y1, float z1) { }

    private static @Nullable BlockPos at;
    private static @Nullable BlockState state;
    private static long until;
    private static BlockPos base = BlockPos.ZERO;
    private static List<Edge> edges = List.of();

    private ObjectOutline() {
    }

    static void extract(ExtractBlockOutlineRenderStateEvent e) {
        BlockState s = e.getBlockState();
        Level level = e.getLevel();
        if (!e.getBlockPos().equals(at) || s != state || level.getGameTime() > until) {
            Predicate<BlockState> same = same(s);
            at = e.getBlockPos().immutable();
            state = s;
            until = level.getGameTime() + KEEP_TICKS;
            edges = same == null ? List.of() : build(level, cells(level, at, s, same));
        }
        if (edges.isEmpty()) return;
        List<Edge> now = edges;
        BlockPos from = base;
        int color = e.isHighContrast() ? -11010079 : ARGB.black(102);
        e.addCustomRenderer((outline, buffers, pose, translucent, world) -> {
            if (outline.isTranslucent() != translucent) return true;
            Vec3 cam = world.cameraRenderState.pos;
            float x = (float) (from.getX() - cam.x), y = (float) (from.getY() - cam.y), z = (float) (from.getZ() - cam.z);
            float width = Minecraft.getInstance().gameRenderer.getGameRenderState().windowRenderState.appropriateLineWidth;
            VertexConsumer out = buffers.getBuffer(RenderTypes.lines());
            var p = pose.last();
            for (Edge l : now) {
                Vector3f n = new Vector3f(l.x1 - l.x0, l.y1 - l.y0, l.z1 - l.z0).normalize();
                out.addVertex(p, l.x0 + x, l.y0 + y, l.z0 + z).setColor(color).setNormal(p, n).setLineWidth(width);
                out.addVertex(p, l.x1 + x, l.y1 + y, l.z1 + z).setColor(color).setNormal(p, n).setLineWidth(width);
            }
            buffers.endLastBatch();
            return true;
        });
    }

    /** Ktoré susedné bunky patria k tomu istému predmetu; {@code null} = obyčajný blok s vlastným obrysom. */
    private static @Nullable Predicate<BlockState> same(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof CentralBlock c) {
            String kind = c.kind(s);
            return kind == null ? null : x -> x.getBlock() instanceof CentralBlock y && kind.equals(y.kind(x));
        }
        if (b instanceof VenueBlock v) {
            Fittings.Kind kind = v.kind(s);
            return x -> x.is(b) && x.getValue(VenueBlock.FACING) == s.getValue(VenueBlock.FACING) && ((VenueBlock) b).kind(x) == kind;
        }
        if (b instanceof PanelBlock || b instanceof TallBlock) return x -> x.is(b) && x.getValue(HorizontalDirectionalBlock.FACING) == s.getValue(HorizontalDirectionalBlock.FACING);
        return null;
    }

    private static Set<BlockPos> cells(Level level, BlockPos from, BlockState s, Predicate<BlockState> same) {
        Set<BlockPos> out = new HashSet<>();
        if (s.getBlock() instanceof PanelBlock panel) {
            BlockPos origin = PanelBlock.originOf(from, s);
            for (int i = 0; i < panel.parts(); i++) {
                BlockPos q = panel.pos(origin, s.getValue(HorizontalDirectionalBlock.FACING), i);
                if (same.test(level.getBlockState(q))) out.add(q);
            }
            return out;
        }
        if (s.getBlock() instanceof TallBlock) {
            out.add(from);
            out.add(s.getValue(TallBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? from.above() : from.below());
            return out;
        }
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(from));
        out.add(from);
        while (!todo.isEmpty()) {
            BlockPos q = todo.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = q.relative(d);
                if (n.distManhattan(from) > REACH || out.contains(n) || !same.test(level.getBlockState(n))) continue;
                out.add(n);
                todo.add(n);
                if (out.size() > MAX) return Set.of(); // súvislá výzdoba celej steny nie je jeden predmet
            }
        }
        return out;
    }

    private static List<Edge> build(Level level, Set<BlockPos> cells) {
        if (cells.size() < 2) return List.of();
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (BlockPos q : cells) {
            x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ());
            x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ());
        }
        base = new BlockPos(x0, y0, z0);
        var all = new BitSetDiscreteVoxelShape((x1 - x0 + 1) * NX, (y1 - y0 + 1) * NY, (z1 - z0 + 1) * NX);
        for (BlockPos q : cells) {
            VoxelShape shape = level.getBlockState(q).getShape(level, q);
            int bx = (q.getX() - x0) * NX, by = (q.getY() - y0) * NY, bz = (q.getZ() - z0) * NX;
            shape.forAllBoxes((a, b, c, d, f, g) -> {
                for (int x = low(a, NX); x < high(d, NX); x++) for (int y = low(b, NY); y < high(f, NY); y++) for (int z = low(c, NX); z < high(g, NX); z++) all.fill(bx + x, by + y, bz + z);
            });
        }
        List<Edge> out = new ArrayList<>();
        all.forAllEdges((a, b, c, d, f, g) -> out.add(new Edge((float) a / NX, (float) b / NY, (float) c / NX, (float) d / NX, (float) f / NY, (float) g / NX)), true);
        return out;
    }

    private static int low(double v, int n) { return Math.max(0, Math.min(n - 1, (int) Math.floor(v * n + .01))); }

    private static int high(double v, int n) { return Math.max(low(v, n), Math.min(n, (int) Math.ceil(v * n - .01))); }
}

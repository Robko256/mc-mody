package sk.realms.civilization.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.content.BuildingPlanItem;

/**
 * Náhľad stavby priamo v krajine pri držaní plánu: priesvitný obrys budovy vo farbách jej blokov, zelený alebo červený
 * pozemok, žltý predok a dôvod, prečo sa tu nedá stavať.
 */
public final class PlanOutline {
    private static final int OK = 0xFF7BE33C, BAD = 0xFFFF4A36, FRONT = 0xFFFFD84A;
    private static @Nullable BuildOrder checked;
    private static long checkedAt;
    private static String problem = "";

    /** Vodorovný pás rovnakej farby na povrchu stavby (voči počiatku). */
    private record Bar(AABB box, int color) {
    }

    private static final Map<String, List<Bar>> GHOSTS = new HashMap<>();

    private PlanOutline() {
    }

    static void extract(ExtractLevelRenderStateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        BuildOrder o = BuildingPlanItem.order(mc.player.getMainHandItem());
        if (o == null) return;
        boolean pinned = o.pin().isPresent();
        if (!pinned) {
            if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            o = o.at(BuildingPlanItem.front(mc.level, hit.getBlockPos()), mc.player.getDirection().getOpposite(), "");
        }
        Blueprint plan = Blueprint.get(o.plan());
        Direction f = o.facing();
        BlockPos pin = o.pin().orElseThrow(), origin = plan.origin(pin, f);
        long now = mc.level.getGameTime();
        if (!o.equals(checked) || now - checkedAt >= 20) {
            problem = !o.problem().isEmpty() ? o.problem() : BuildSite.terrain(mc.level, plan, origin, f, at -> {
                // Klient nepozná cesty osady: dlažbu pod holým nebom považuje za cestu, posledné slovo má server.
                BlockPos p = BlockPos.of(at);
                return mc.level.canSeeSky(p.above());
            });
            checked = o;
            checkedAt = now;
        }
        int color = problem.isEmpty() ? OK : BAD;
        BoundingBox b = plan.box(origin, f);
        AABB box = new AABB(b.minX(), origin.getY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
        Gizmos.cuboid(box, GizmoStyle.stroke(color, 3F));
        Gizmos.cuboid(new AABB(box.minX, box.minY, box.minZ, box.maxX, box.minY + .06, box.maxZ), GizmoStyle.strokeAndFill(color, 4F, color & 0xFFFFFF | 0x40000000)).setAlwaysOnTop();
        for (Bar bar : GHOSTS.computeIfAbsent(plan.id() + f.getName(), k -> ghost(plan, f))) Gizmos.cuboid(bar.box.move(origin.getX(), origin.getY(), origin.getZ()), GizmoStyle.fill(bar.color));

        Vec3 mid = new Vec3(pin.getX() + .5, origin.getY(), pin.getZ() + .5).add(f.getUnitVec3().scale(.55));
        Vec3 side = f.getClockWise().getUnitVec3();
        Gizmos.cuboid(new AABB(mid.subtract(side.scale(plan.width() / 2.0)), mid.add(side.scale(plan.width() / 2.0))).inflate(.06), GizmoStyle.strokeAndFill(FRONT, 3F, 0xA0FFD84A)).setAlwaysOnTop();
        BlockPos door = plan.entrance(origin, f);
        Gizmos.cuboid(new AABB(door).expandTowards(0, 1, 0).inflate(-.1), GizmoStyle.strokeAndFill(FRONT, 4F, 0x50FFD84A)).setAlwaysOnTop();
        Vec3 text = mid.add(f.getUnitVec3().scale(.3)).add(0, 4.2, 0);
        float scale = (float) Math.max(.8, Math.min(5, text.distanceTo(e.getCamera().position()) * .1));
        line(I18n.get(plan.kind().translationKey()), text.add(0, scale * .6, 0), scale, 0xFFFFF4DC);
        line(problem.isEmpty() ? I18n.get(pinned ? "realms_civilization.plan.hint_pinned" : "realms_civilization.plan.hint_free") : I18n.get(problem), text, scale * .85F, problem.isEmpty() ? 0xFFD8FFB8 : 0xFFFFC4B8);
    }

    private static void line(String s, Vec3 at, float scale, int color) {
        Gizmos.billboardText(s, at, TextGizmo.Style.forColorAndCentered(color).withScale(scale)).setAlwaysOnTop();
    }

    /** Povrchové bloky nad zemou zlúčené do pásov, aby náhľad veľkej stavby nespomalil hru. */
    private static List<Bar> ghost(Blueprint plan, Direction f) {
        Map<BlockPos, Integer> cells = new HashMap<>();
        for (Blueprint.Part p : plan.layout(f)) {
            if (p.at().getY() < 0 || p.state().isAir() || p.rank() != 1) continue;
            int c = p.state().getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
            cells.put(p.at(), c);
        }
        List<BlockPos> order = new ArrayList<>(cells.keySet());
        order.removeIf(p -> {
            for (Direction d : Direction.values()) if (!cells.containsKey(p.relative(d))) return false;
            return true;
        });
        java.util.Set<BlockPos> left = new java.util.HashSet<>(order);
        order.sort(BlockPos::compareTo);
        List<Bar> out = new ArrayList<>();
        for (BlockPos p : order) {
            if (!left.contains(p)) continue;
            int c = cells.get(p);
            BlockPos w = p;
            while (left.contains(w.west()) && cells.get(w.west()) == c) w = w.west();
            BlockPos x = p;
            while (left.contains(x.east()) && cells.get(x.east()) == c) x = x.east();
            for (BlockPos q = w; q.getX() <= x.getX(); q = q.east()) left.remove(q);
            out.add(new Bar(new AABB(w.getX() + .05, w.getY() + .05, w.getZ() + .05, x.getX() + .95, x.getY() + .95, x.getZ() + .95), c | 0x70000000));
        }
        return out;
    }
}

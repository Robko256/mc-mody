package sk.realms.economy.client;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.VenueOrder;
import sk.realms.economy.content.VenuePlanItem;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;

/** Obrys stavby pri držaní stavebného plánu: zelený sa dá postaviť, červený nie; hrubá hrana a dvere ukazujú predok. */
public final class VenueOutline {
    private static final int OK = 0xFF7BE33C, BAD = 0xFFFF4A36, FRONT = 0xFFFFD84A;
    private static @Nullable VenueOrder checked;
    private static long checkedAt;
    private static @Nullable Component problem;

    private VenueOutline() {
    }

    static void extract(ExtractLevelRenderStateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        VenueOrder o = VenuePlanItem.order(stack);
        if (o == null) return;
        boolean pinned = o.pin().isPresent();
        if (!pinned) {
            if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            o = o.at(Optional.of(VenuePlanItem.front(mc.level, hit.getBlockPos())), mc.player.getDirection().getOpposite());
        }
        VenuePlan.Info info = VenuePlan.info(o.venue());
        BlockPos origin = info.origin(o.pin().orElseThrow(), o.facing());
        long now = mc.level.getGameTime();
        if (!o.equals(checked) || now - checkedAt >= 20) {
            problem = VenueSite.problem(mc.level, info, origin, o.facing());
            checked = o;
            checkedAt = now;
        }
        int color = problem == null ? OK : BAD;
        BoundingBox lot = info.lot(origin, o.facing());
        AABB box = AABB.of(lot);
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 4F, color & 0xFFFFFF | 0x18000000));
        Gizmos.cuboid(new AABB(box.minX, box.minY, box.minZ, box.maxX, box.minY + .06, box.maxZ), GizmoStyle.strokeAndFill(color, 4F, color & 0xFFFFFF | 0x40000000)).setAlwaysOnTop();
        // Predok: žltá čiara po celej šírke a obrys dverí uprostred.
        Direction f = o.facing();
        Vec3 mid = new Vec3(o.pin().get().getX() + .5, origin.getY(), o.pin().get().getZ() + .5).add(f.getUnitVec3().scale(.55));
        double w = info.width() / 2.0;
        Vec3 side = f.getClockWise().getUnitVec3();
        Gizmos.cuboid(new AABB(mid.subtract(side.scale(w)), mid.add(side.scale(w))).inflate(.06), GizmoStyle.strokeAndFill(FRONT, 3F, 0xA0FFD84A)).setAlwaysOnTop();
        Gizmos.cuboid(new AABB(mid.subtract(side.scale(1)), mid.add(side.scale(1)).add(0, 3, 0)).inflate(.03), GizmoStyle.strokeAndFill(FRONT, 4F, 0x50FFD84A)).setAlwaysOnTop();
        Vec3 text = mid.add(f.getUnitVec3().scale(.3)).add(0, 4.2, 0);
        float scale = (float) Math.max(.8, Math.min(5, text.distanceTo(e.getCamera().position()) * .1));
        line(I18n.get(info.nameKey()) + " · " + CounterScreen.money(info.price()), text.add(0, scale * .6, 0), scale, 0xFFFFF4DC);
        line(problem != null ? problem.getString() : I18n.get(pinned ? "realms_economy.venue.hint.pinned" : "realms_economy.venue.hint.free"), text, scale * .85F, problem == null ? 0xFFD8FFB8 : 0xFFFFC4B8);
    }

    private static void line(String s, Vec3 at, float scale, int color) {
        Gizmos.billboardText(s, at, TextGizmo.Style.forColorAndCentered(color).withScale(scale)).setAlwaysOnTop();
    }
}

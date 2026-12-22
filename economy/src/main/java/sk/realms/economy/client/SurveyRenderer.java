package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import org.joml.Vector3fc;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.net.SurveyOverlay;
import sk.realms.economy.net.SurveyOverlay.Box;
import sk.realms.economy.net.SurveyOverlay.Mark;

/** Obhliadka domu: hrubé farebné rámy okolo častí a rizík a štítky s prirážkou priamo na stavbe, viditeľné aj cez steny. */
public final class SurveyRenderer {
    /** Farby druhov ako v {@link SurveyOverlay}; rovnaké používa okno poisťovne. */
    public static final int[] COLOR = {0xFF4FA3FF, 0xFFFF4A36, 0xFFFFA51F, 0xFFFF3FA8, 0xFF7BE33C};
    private static final float[] WIDTH = {6F, 3.5F, 5F, 5F, 5F};
    private static final String[] KEY = {"", "wood", "dark", "lava", "water"};

    private static SurveyOverlay.Data data = new SurveyOverlay.Data();

    private SurveyRenderer() {
    }

    public static void set(SurveyOverlay.Data next) { data = next; }

    private record Label(Vec3 pos, String text, int color, double distance) {
    }

    static void extract(ExtractLevelRenderStateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.getMainHandItem().is(FinanceContent.SURVEY_NOTEBOOK.get())
                || !data.dim.equals(mc.level.dimension().identifier().toString())) return;
        Camera camera = e.getCamera();
        List<Label> labels = new ArrayList<>();
        for (Mark m : data.marks) {
            int color = COLOR[m.kind()];
            AABB all = null;
            for (Box b : m.boxes()) {
                AABB box = aabb(b).inflate(m.kind() == SurveyOverlay.PART ? 0.06 : m.kind() == SurveyOverlay.DARK ? -0.04 : 0.02);
                Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, WIDTH[m.kind()], color & 0xFFFFFF | (m.kind() == SurveyOverlay.PART ? 0x0A000000 : 0x40000000))).setAlwaysOnTop();
                all = all == null ? box : all.minmax(box);
            }
            if (all == null) continue;
            String text = m.kind() == SurveyOverlay.PART ? I18n.get("realms_economy.survey.label.part", m.index(), CounterScreen.money(m.number()))
                    : I18n.get("realms_economy.survey.label." + KEY[m.kind()], (m.number() < 0 ? "−" : "+") + Math.abs(m.number()) + " %");
            // Štítok časti a strechy nad stavbou, tma vnútri v strede, voda a láva nad hladinou.
            double y = switch (m.kind()) { case SurveyOverlay.PART -> all.maxY + 1.9; case SurveyOverlay.DARK -> all.getCenter().y; default -> all.maxY + 0.8; };
            label(labels, camera, new Vec3(all.getCenter().x, y, all.getCenter().z), text, color);
        }
        if (data.corner != null) corner(mc, camera, labels);
        labels.sort(java.util.Comparator.comparingDouble(Label::distance).reversed());
        for (Label l : labels) plate(camera, l);
    }

    /** Od prvého rohu po miesto, kam sa hráč pozerá: rozmer vidí skôr, než klikne. */
    private static void corner(Minecraft mc, Camera camera, List<Label> labels) {
        AABB box = aabb(data.corner);
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) box = box.minmax(new AABB(hit.getBlockPos()));
        Gizmos.cuboid(aabb(data.corner).inflate(0.03), GizmoStyle.strokeAndFill(0xFFFFD84A, 8F, 0x50FFD84A)).setAlwaysOnTop();
        Gizmos.cuboid(box.inflate(0.05), GizmoStyle.strokeAndFill(COLOR[0], 6F, 0x184FA3FF)).setAlwaysOnTop();
        label(labels, camera, new Vec3(box.getCenter().x, box.maxY + 1.2, box.getCenter().z),
                I18n.get("realms_economy.survey.label.size", Math.round(box.getXsize()), Math.round(box.getZsize())), COLOR[0]);
    }

    private static AABB aabb(Box b) { return AABB.encapsulatingFullBlocks(new BlockPos(b.x(), b.y(), b.z()), new BlockPos(b.x() + b.sx() - 1, b.y() + b.sy() - 1, b.z() + b.sz() - 1)); }

    private static void label(List<Label> out, Camera camera, Vec3 pos, String text, int color) { out.add(new Label(pos, text, color, camera.position().distanceTo(pos))); }

    /** Tmavý štítok s farebným okrajom, na každú vzdialenosť rovnako čitateľný. */
    private static void plate(Camera camera, Label far) {
        // Štítok sa kreslí blízko pred kamerou v rovnakom smere, aby ho neprekryli čiary; na obrazovke stojí na svojom mieste.
        double near = Math.min(1, 1.2 / Math.max(0.1, far.distance));
        Label l = new Label(camera.position().lerp(far.pos, near), far.text, far.color, far.distance * near);
        float scale = (float) (Math.max(0.35, Math.min(2.2, far.distance * 0.075)) * near);
        double unit = scale / 16, w = (Minecraft.getInstance().font.width(l.text) / 2.0 + 4) * unit, h = 7 * unit;
        Vec3 right = vec(camera.leftVector()).scale(-1), up = vec(camera.upVector()), back = vec(camera.forwardVector()).scale(-0.004);
        quad(l.pos.subtract(back.scale(2)), right.scale(w + unit), up.scale(h + unit), over(l.color));
        quad(l.pos.subtract(back), right.scale(w), up.scale(h), over(0xFF1E1710));
        Gizmos.billboardText(l.text, l.pos.add(up.scale(3.6 * unit)), TextGizmo.Style.forColorAndCentered(over(0xFFFFF4DC)).withScale(scale)).setAlwaysOnTop();
    }

    /** Hra kreslí najprv plné farby (aj čiary rámov) a až potom priesvitné; takmer plná farba preto zakryje čiary. */
    private static int over(int color) { return color & 0xFFFFFF | 0xFE000000; }

    private static void quad(Vec3 at, Vec3 x, Vec3 y, int color) {
        Gizmos.rect(at.subtract(x).subtract(y), at.add(x).subtract(y), at.add(x).add(y), at.subtract(x).add(y), GizmoStyle.fill(color)).setAlwaysOnTop();
    }

    private static Vec3 vec(Vector3fc v) { return new Vec3(v.x(), v.y(), v.z()); }
}

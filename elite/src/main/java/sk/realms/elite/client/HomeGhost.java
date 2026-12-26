package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralGenerator;
import sk.realms.elite.home.HomeNetwork;

/** Priesvitný dom na mieste, kde by stál: ide pred Argosom, pravý klik ho postaví, ľavý ukážku zruší. */
public final class HomeGhost {
    private static final Identifier PLAIN = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/home/plain.png");
    /** Pozemok plánu a výška, ktorá sadne na terén (ManorService.Plot). */
    private static final int X = 44, Z0 = -36, Z1 = 64, REF = 88, W = 2 * X + 3, H = Z1 - Z0 + 3;
    private static HomeNetwork.@Nullable Ghost ghost;
    /** Najvyššia kocka každého stĺpca nad terénom; okraj je nula, aby tvar dostal boky. */
    private static short @Nullable [] tops;
    private static double x, y, z, turn;

    private HomeGhost() { }

    static void register(IEventBus bus) {
        HomeNetwork.onGhost = g -> {
            if (g.on() && ghost == null) {
                x = g.x();
                y = g.y();
                z = g.z();
                turn = g.turn();
            }
            ghost = g.on() ? g : null;
        };
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            if (ghost == null || !e.isAttack() && !e.isUseItem()) return;
            e.setCanceled(true);
            e.setSwingHand(false);
            ClientPacketDistributor.sendToServer(new HomeNetwork.Answer(e.isUseItem()));
        });
        bus.addListener(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class, e -> ghost = null);
        bus.addListener(SubmitCustomGeometryEvent.class, HomeGhost::submit);
    }

    private static short[] tops() {
        if (tops != null) return tops;
        AstralGenerator.Island plan = AstralGenerator.Island.get("dom");
        boolean[] solid = new boolean[plan.palette().length];
        for (int i = 0; i < solid.length; i++) solid[i] = !plan.palette()[i].isAir() && !plan.palette()[i].is(net.minecraft.world.level.block.Blocks.LIGHT);
        short[] out = new short[W * H];
        for (int cx = -X >> 4; cx <= X >> 4; cx++) for (int cz = Z0 >> 4; cz <= Z1 >> 4; cz++) {
            byte[] data = plan.chunk(cx, cz);
            if (data == null) continue;
            for (int i = 0; i < 256; i++) {
                int px = cx * 16 + (i & 15), pz = cz * 16 + (i >> 4);
                if (Math.abs(px) > X || pz < Z0 || pz > Z1) continue;
                for (int h = plan.height() - 1; h > REF - plan.minY(); h--) {
                    int n = 2 * (h * 256 + i);
                    if (!solid[(data[n] & 255) << 8 | data[n + 1] & 255]) continue;
                    out[(pz - Z0 + 1) * W + px + X + 1] = (short) (h + plan.minY() - REF);
                    break;
                }
            }
        }
        return tops = out;
    }

    private static void quad(PoseStack.Pose at, VertexConsumer b, float x0, float y0, float z0, float x1, float y1, float z1, boolean flat, int color) {
        for (int i = 0; i < 4; i++) {
            boolean a = i == 1 || i == 2, c = i > 1;
            float px = a ? x1 : x0, py = flat ? y0 : c ? y1 : y0, pz = flat ? c ? z1 : z0 : a ? z1 : z0;
            b.addVertex(at, px, py, pz).setColor(color).setUv(a ? 0.9F : 0.1F, c ? 0.9F : 0.1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
        }
    }

    private static void submit(SubmitCustomGeometryEvent e) {
        HomeNetwork.Ghost g = ghost;
        Minecraft mc = Minecraft.getInstance();
        if (g == null || mc.level == null) return;
        // Obrys za pohľadom kĺže, neskáče.
        float k = 0.18F;
        x += (g.x() - x) * k;
        y += (g.y() - y) * k;
        z += (g.z() - z) * k;
        turn += ((g.turn() - turn + 6) % 4 - 2) * k;
        var cam = e.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = e.getPoseStack();
        short[] top = tops();
        pose.pushPose();
        pose.translate(x + 0.5 - cam.x, y + 1.02 - cam.y, z + 0.5 - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-90 * turn)));
        float beat = 0.9F + 0.1F * Mth.sin((mc.level.getGameTime() % 1000) * 0.15F);
        e.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(PLAIN), (at, b) -> {
            for (int pz = 1; pz < H - 1; pz++) for (int px = 1; px < W - 1; px++) {
                int n = pz * W + px, h = top[n];
                if (h <= 0) continue;
                // Kopec tlmený, dom jasnejší; keď tu stáť nemôže, je celý červený.
                int alpha = (int) ((h > 13 ? 235 : 60) * beat), body = g.fits() ? h > 13 ? 0xC9A0FF : 0x6A55A8 : 0xE04848, side = g.fits() ? h > 13 ? 0x8E66D8 : 0x4A3A80 : 0x9A2A2A;
                // Kopec len ako tenký obrys vrstevníc: bočné steny, vrchy ostanú voľné, aby bolo cez ne vidieť terén.
                float fx = px - X - 1, fz = pz - 1 + Z0;
                if (h > 13) quad(at, b, fx - 0.5F, h, fz - 0.5F, fx + 0.5F, h, fz + 0.5F, true, alpha << 24 | body);
                for (int d = 0; d < 4; d++) {
                    int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : d == 3 ? -1 : 0, low = top[n + dz * W + dx];
                    if (low >= h) continue;
                    float sx = fx + dx * 0.5F, sz = fz + dz * 0.5F;
                    quad(at, b, dx == 0 ? fx - 0.5F : sx, low, dz == 0 ? fz - 0.5F : sz, dx == 0 ? fx + 0.5F : sx, h, dz == 0 ? fz + 0.5F : sz, false, alpha << 24 | side);
                }
            }
        });
        pose.popPose();
    }
}

package sk.realms.elite.phantom.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomNetwork;

/** Koleso šiestich klamov, dieliky v tvare masky. V strede je sieň zrkadiel (okno). */
public final class MaskWheel extends MemberWheel {
    public MaskWheel(PhantomNetwork.Hud hud) {
        super(tr("wheel"), PhantomClient.KEY, "phantom", 0xFFD6D4E2, Power.values().length, hud.selected(), 223);
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.phantom." + key, args); }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(i == count ? "hall" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i, boolean deep) { return tr(key(i)); }

    @Override
    protected Component about(int i, boolean deep) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i, boolean deep) { return PhantomClient.wait(i); }

    @Override
    protected int lasts(int i) { return PhantomClient.lasts(i); }

    @Override
    protected void open() { PhantomClient.send(PhantomNetwork.Action.OPEN, 0); }
}

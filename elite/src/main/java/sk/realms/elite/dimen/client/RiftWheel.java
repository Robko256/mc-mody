package sk.realms.elite.dimen.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenNetwork;

/** Koleso ôsmich mocí zo zlomkov priestoru. V strede je sieť brán (okno). */
public final class RiftWheel extends MemberWheel {
    public RiftWheel(DimenNetwork.Hud hud) {
        super(tr("wheel"), DimenClient.KEY, "dimen", 0xFF7AA2F5, Power.values().length, hud.selected(), 231, 250);
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.dimen." + key, args); }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(i == count ? "network" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i, boolean deep) { return tr(key(i)); }

    @Override
    protected Component about(int i, boolean deep) { return tr(i < 0 ? "wheel.hint" : key(i) + ".short"); }

    @Override
    protected int wait(int i, boolean deep) { return DimenClient.wait(i); }

    @Override
    protected void open() { DimenClient.send(DimenNetwork.Action.OPEN, 0); }
}

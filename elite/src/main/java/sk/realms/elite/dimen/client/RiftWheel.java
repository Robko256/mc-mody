package sk.realms.elite.dimen.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenNetwork;

/** Koleso ôsmich mocí v podobe brány. V strede je sieť brán (okno). */
public final class RiftWheel extends Wheel {
    public RiftWheel(DimenNetwork.Hud hud) {
        super(tr("wheel"), DimenClient.KEY, Skin.RIFT, new Paint(0xFF0A0F24, 0xFF4A5678, 0xFF4F86FF, 0xFFEEF2FC, 0xFF141D3C, 0xFF2B48A8, 0xFFBFD2FF), Power.values().length, hud.selected());
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.dimen." + key, args); }

    /** Kameň brány s hviezdami v spojoch; vnútri sa pomaly točí priestor. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        Ui.disc(g, cx, cy, r + 27, 0, 0xB00A0F24);
        Ui.disc(g, cx, cy, r + 28, r + 25, 0xFF93A3C9);
        Ui.disc(g, cx, cy, r + 25, r + 24, 0xFFEEF2FC);
        for (int i = 0; i < 54; i++) {
            double k = i / 54.0, m = i * 2.4 + seconds * (0.5 - k * 0.35), d = 28 + k * (r - 34);
            int x = cx + (int) Math.round(Math.cos(m) * d), y = cy + (int) Math.round(Math.sin(m) * d);
            g.fill(x, y, x + (i % 5 == 0 ? 2 : 1), y + (i % 5 == 0 ? 2 : 1), i % 3 == 0 ? 0xC0EEF2FC : 0x904F86FF);
        }
        for (int i = 0; i < count; i++) {
            double m = angle(i + 0.5);
            Skin.diamond(g, cx + (int) Math.round(Math.cos(m) * (r + 26)), cy + (int) Math.round(Math.sin(m) * (r + 26)), 4, 0xFF4F86FF, 0xFFEEF2FC);
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(i == count ? "network" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i) { return tr(key(i)); }

    @Override
    protected Component about(int i) { return tr(i < 0 ? "wheel.hint" : key(i) + ".short"); }

    @Override
    protected int wait(int i) { return DimenClient.wait(i); }

    @Override
    protected int full(int i, boolean lasting) { return (lasting ? Power.of(i).lasts : Power.of(i).wait) * 20; }

    @Override
    protected void done(int i) {
        if (i == count) DimenClient.send(DimenNetwork.Action.OPEN, 0);
        else DimenClient.send(DimenNetwork.Action.SELECT, i);
    }
}

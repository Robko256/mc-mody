package sk.realms.elite.phantom.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomNetwork;

/** Koleso šiestich klamov v dyme. V strede je sieň zrkadiel (okno). */
public final class MaskWheel extends Wheel {
    public MaskWheel(PhantomNetwork.Hud hud) {
        super(tr("wheel"), PhantomClient.KEY, Skin.MASK, new Paint(0xFF08070A, 0xFF6E6979, 0xFFD9D5E2, 0xFFFFFFFF, 0xFF1C1923, 0xFF4B4657, 0xFFFFE9A8), Power.values().length, hud.selected());
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.phantom." + key, args); }

    /** Dym za klamami; každý klam leží na čiernej lakovanej doske. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        for (int i = 0; i < 40; i++) {
            double m = i * 0.7 + seconds * 0.12, d = r + Math.sin(i * 2.3 + seconds * 0.5) * 24;
            int size = 8 + i % 4 * 5, x = cx + (int) (Math.cos(m) * d), y = cy + (int) (Math.sin(m) * d);
            g.fill(x - size / 2, y - size / 2, x + size / 2, y + size / 2, i % 6 == 0 ? 0x30D9D5E2 : 0x5025222C);
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(i == count ? "hall" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i) { return tr(key(i)); }

    @Override
    protected Component about(int i) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i) { return PhantomClient.wait(i); }

    @Override
    protected int full(int i, boolean lasting) { return (lasting ? Power.of(i).lasts : Power.of(i).wait) * 20; }

    @Override
    protected void done(int i) {
        if (i == count) PhantomClient.send(PhantomNetwork.Action.OPEN, 0);
        else PhantomClient.send(PhantomNetwork.Action.SELECT, i);
    }

    @Override
    protected int lasts(int i) { return PhantomClient.lasts(i); }

    @Override
    protected Component days(int wait) { return tr("wheel.tomorrow"); }
}

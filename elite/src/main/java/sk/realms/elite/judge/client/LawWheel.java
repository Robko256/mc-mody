package sk.realms.elite.judge.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.JudgeNetwork;

/** Koleso šiestich mocí Sudcu na zlatom kruhu zákona. V strede je súdna sieň (okno). */
public final class LawWheel extends Wheel {
    public LawWheel(JudgeNetwork.Hud hud) {
        super(tr("wheel"), JudgeClient.KEY, Skin.OATH, new Paint(0xFF0B0A0D, 0xFF6E5324, 0xFFC99A3A, 0xFFF2CF7A, 0xFF1F1D24, 0xFF4A3D22, 0xFFFFE9A8), Power.values().length, hud.selected());
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite.judge." + key, args); }

    /** Dvojitý zlatý kruh s ozubením, ktoré sa pomaly otáča. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        Ui.disc(g, cx, cy, r - 8, 0, 0x90141218);
        Ui.disc(g, cx, cy, r + 2, r - 3, 0xFF0B0A0D);
        Ui.disc(g, cx, cy, r + 1, r - 1, 0xFFC99A3A);
        Ui.disc(g, cx, cy, r - 7, r - 8, 0xFF8A6526);
        for (int i = 0; i < 72; i++) {
            double m = i * Math.PI / 36 + seconds * 0.05;
            int x = cx + (int) Math.round(Math.cos(m) * (r - 4)), y = cy + (int) Math.round(Math.sin(m) * (r - 4));
            g.fill(x - 1, y - 1, x + 1, y + 1, i % 6 == 0 ? 0xFFFFF0C4 : 0xFF8A6526);
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(i == count ? "hall" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i) { return tr(key(i)); }

    @Override
    protected Component about(int i) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i) { return JudgeClient.wait(i); }

    @Override
    protected int full(int i, boolean lasting) { return (lasting ? Power.of(i).lasts : Power.of(i).wait) * 20; }

    @Override
    protected void done(int i) {
        if (i == count) JudgeClient.send(JudgeNetwork.Action.OPEN, 0);
        else JudgeClient.send(JudgeNetwork.Action.SELECT, i);
    }

    @Override
    protected int lasts(int i) { return JudgeClient.lasts(i); }

    @Override
    protected Component days(int wait) { return tr("wheel.days", -wait); }
}

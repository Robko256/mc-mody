package sk.realms.elite.judge.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.JudgeNetwork;

/** Koleso šiestich mocí Sudcu z tabúľ zákona. V strede je súdna sieň (okno). */
public final class LawWheel extends MemberWheel {
    public LawWheel(JudgeNetwork.Hud hud) {
        super(tr("wheel"), JudgeClient.KEY, "judge", 0xFFE2B95C, Power.values().length, hud.selected(), 232);
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite.judge." + key, args); }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(i == count ? "hall" : Power.of(i).key()), -16, -16, 0, 0, 32, 32, 32, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i, boolean deep) { return tr(key(i)); }

    @Override
    protected Component about(int i, boolean deep) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i, boolean deep) { return JudgeClient.wait(i); }

    @Override
    protected int lasts(int i) { return JudgeClient.lasts(i); }

    @Override
    protected void open() { JudgeClient.send(JudgeNetwork.Action.OPEN, 0); }
}

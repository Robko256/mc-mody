package sk.realms.elite.beast.client;

import static sk.realms.elite.beast.client.BeastClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.Beastlord;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Power;

/** Koleso ôsmich mocí v kruhu z parohov. V strede je svorka (okno). */
public final class PackWheel extends Wheel {
    private static final int DARK = 0xFF140B0A, WHITE = 0xFFFFF6E8, BONE = 0xFFEFE2C6, SHADE = 0xFFA88F6A;
    private final BeastNetwork.Hud hud;

    public PackWheel(BeastNetwork.Hud hud) {
        super(tr("wheel"), BeastClient.KEY, Skin.PACK, new Paint(DARK, 0xFF6B4A33, 0xFFFF8A3C, WHITE, 0xFF553426, 0xFF9A4A22, 0xFFFFD08A), Power.values().length, hud.selected());
        this.hud = hud;
    }

    /** Kosť ako rad štvorčekov, ktorý sa ku koncu zužuje. */
    private static void bone(GuiGraphicsExtractor g, int cx, int cy, double a0, double r0, double a1, double r1, double thick) {
        int n = 26;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i <= n; i++) {
            double k = i / (double) n, a = a0 + (a1 - a0) * k, r = r0 + (r1 - r0) * k, t = thick * (1 - k * 0.65) + (pass == 0 ? 1 : 0);
            int x = (int) Math.round(cx + Math.cos(a) * r), y = (int) Math.round(cy + Math.sin(a) * r), s = Math.max(1, (int) Math.round(t));
            g.fill(x - s, y - s, x + s, y + s, pass == 0 ? DARK : k > 0.75 ? WHITE : (i & 3) == 0 ? SHADE : BONE);
        }
    }

    /** Medzi mocami rastú od stredu parohy; pri vybranej sa skláňajú k nej. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        Ui.disc(g, cx, cy, r + 4, 0, 0xA0221412);
        for (int i = 0; i < count; i++) {
            double m = angle(i + 0.5), pull = picked == i ? -0.12 : picked == (i + 1) % count ? 0.12 : 0;
            bone(g, cx, cy, m, r * 0.4, m + pull, r + 16, 2.6);
            bone(g, cx, cy, m, r * 0.62, m - 0.2 + pull, r - 14, 1.8);
            bone(g, cx, cy, m, r * 0.62, m + 0.2 + pull, r - 14, 1.8);
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) {
        if (i == count) BeastClient.draw(g, BeastClient.icon("lovec"), -18, -18, 36, tint);
        else BeastClient.draw(g, BeastClient.icon(Power.of(i) == Power.ASPECT ? Aspect.of(hud.aspect()).key() : Power.of(i).key()), -16, -16, 32, tint);
    }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i) {
        if (i == Power.ORDER.ordinal()) return tr("wheel.order", tr("command." + Command.of(hud.command()).key()));
        return i == Power.ASPECT.ordinal() ? tr("wheel.aspect", tr("aspect." + Aspect.of(hud.aspect()).key())) : tr(key(i));
    }

    @Override
    protected Component about(int i) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i) { return BeastClient.wait(i); }

    @Override
    protected int full(int i, boolean lasting) {
        Power p = Power.of(i);
        if (lasting) return p == Power.BORDER ? Beastlord.BORDER_LASTS : p.lasts * 20;
        return (p.wait + (p == Power.GATE ? 0 : p.lasts)) * 20;
    }

    @Override
    protected void done(int i) {
        if (i == count) BeastClient.send(BeastNetwork.Action.OPEN, 0);
        else BeastClient.send(BeastNetwork.Action.SELECT, i);
    }

    @Override
    protected int lasts(int i) { return BeastClient.lasts(i); }
}

package sk.realms.elite.beast.client;

import static sk.realms.elite.beast.client.BeastClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Power;

/** Koleso ôsmich mocí Vládcu, okraj z pazúrov. V strede je svorka (okno). */
public final class PackWheel extends MemberWheel {
    private final BeastNetwork.Hud hud;

    public PackWheel(BeastNetwork.Hud hud) {
        super(tr("wheel"), BeastClient.KEY, "beast", 0xFFFF8A3C, Power.values().length, hud.selected(), 240);
        this.hud = hud;
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) {
        if (i == count) BeastClient.draw(g, BeastClient.icon("lovec"), -18, -18, 36, tint);
        else BeastClient.draw(g, BeastClient.icon(Power.of(i) == Power.ASPECT ? Aspect.of(hud.aspect()).key() : Power.of(i).key()), -16, -16, 32, tint);
    }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i, boolean deep) {
        if (i == Power.ORDER.ordinal()) return tr("wheel.order", tr("command." + Command.of(hud.command()).key()));
        return i == Power.ASPECT.ordinal() ? tr("wheel.aspect", tr("aspect." + Aspect.of(hud.aspect()).key())) : tr(key(i));
    }

    @Override
    protected Component about(int i, boolean deep) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i, boolean deep) { return BeastClient.wait(i); }

    @Override
    protected int lasts(int i) { return BeastClient.lasts(i); }

    @Override
    protected void open() { BeastClient.send(BeastNetwork.Action.OPEN, 0); }
}

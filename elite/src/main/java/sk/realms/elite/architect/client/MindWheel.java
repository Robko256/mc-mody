package sk.realms.elite.architect.client;

import static sk.realms.elite.architect.client.ArchitectClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectNetwork;

/** Koleso šiestich mocí, dieliky ako schody. V strede je mesto mysle (okno). */
public final class MindWheel extends MemberWheel {
    private final ArchitectNetwork.Hud hud;

    public MindWheel(ArchitectNetwork.Hud hud) {
        super(tr("wheel"), ArchitectClient.KEY, "architect", 0xFF9FD2FF, Power.values().length, hud.selected(), 227);
        this.hud = hud;
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { ArchitectClient.draw(g, ArchitectClient.icon(i == count ? "palace" : Power.of(i).key()), -16, -16, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i, boolean deep) { return i == Power.ORDER.ordinal() ? tr("wheel.order", tr("command." + Command.of(hud.command()).key())) : tr(key(i)); }

    @Override
    protected Component about(int i, boolean deep) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i, boolean deep) { return ArchitectClient.wait(i); }

    @Override
    protected int lasts(int i) { return ArchitectClient.lasts(i); }

    @Override
    protected void open() { ArchitectClient.send(ArchitectNetwork.Action.OPEN, 0); }
}

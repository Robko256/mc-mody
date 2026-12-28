package sk.realms.elite.arts.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.RealmsElite;

/** Koleso člena Elity: vlastný tvar dielikov, vybraná moc sa hneď použije a kým nič nevybral, vidí dole všetky svoje klávesy. */
public abstract class MemberWheel extends Wheel {
    protected MemberWheel(Component title, KeyMapping key, String art, int tint, int count, int selected, int... mid) {
        super(title, key, new Look(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/koleso/" + art), 0, tint, mid), count, selected);
    }

    @Override
    protected void idle(GuiGraphicsExtractor g, int cx, int y) { ArtsHud.legend(g, font, cx, y); }

    @Override
    protected float zoom() { return 2.9F; }

    /** Otvorí okno člena. */
    protected abstract void open();

    @Override
    protected void done(int i, boolean deep) {
        if (i == count) open();
        else ArtsClient.power(i);
    }
}

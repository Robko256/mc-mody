package sk.realms.elite.necro.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.elite.arts.client.MemberWheel;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroNetwork;

/** Koleso rozkazov Nekromanta z ostrí Kosy: štyri rozkazy a návrat do Podsvetia. V strede je okno Kosy. */
public final class WheelScreen extends MemberWheel {
    /** Štyri rozkazy v poradí {@link Necro.Command}, potom návrat do Podsvetia a okno Nekromanta. */
    static final String[] NAMES = {"command.follow", "command.defend", "command.guard", "command.free", "wheel.recall", "wheel.open"};
    private static final String[] SIGNS = {"follow", "defend", "guard", "free", "recall"};

    public WheelScreen(NecroNetwork.Hud hud, net.minecraft.client.KeyMapping key) { super(tr("wheel"), key, "necro", 0xFFE8616B, NAMES.length - 1, hud.command(), 206); }

    private static Component tr(String key) { return Component.translatable("realms_elite.necro." + key); }

    static void sign(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) {
        int white = (tint >>> 24) << 24 | 0xFFDCD8;
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "textures/gui/koleso/znak/" + SIGNS[i] + ".png"), x, y, 0, 0, size, size, size, size, white);
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { sign(g, i, -16, -16, 32, tint); }

    @Override
    protected Component name(int i, boolean deep) { return i < 0 ? tr("wheel") : tr(NAMES[i]); }

    @Override
    protected Component about(int i, boolean deep) { return i < 0 ? tr("wheel.hint") : tr(NAMES[i] + ".short"); }

    @Override
    protected void open() { ScytheHud.send(NecroNetwork.Action.OPEN, 0); }
}

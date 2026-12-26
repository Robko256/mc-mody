package sk.realms.elite.necro.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroNetwork;

/** Koleso rozkazov Nekromanta v kruhu kostí: štyri rozkazy a návrat do Podsvetia. V strede je okno Kosy. */
public final class WheelScreen extends Wheel {
    /** Štyri rozkazy v poradí {@link Necro.Command}, potom návrat do Podsvetia a okno Nekromanta. */
    static final String[] NAMES = {"command.follow", "command.defend", "command.guard", "command.free", "wheel.recall", "wheel.open"};
    static final ItemStack[] ICONS = {new ItemStack(Items.LEAD), new ItemStack(Items.SHIELD), new ItemStack(Items.IRON_BARS), new ItemStack(Items.BONE), new ItemStack(Items.SOUL_SAND), new ItemStack(Items.WRITABLE_BOOK)};

    public WheelScreen(NecroNetwork.Hud hud, net.minecraft.client.KeyMapping key) { this(hud, key, ScytheHud.skin(hud.color())); }

    private WheelScreen(NecroNetwork.Hud hud, net.minecraft.client.KeyMapping key, Skin skin) {
        super(tr("wheel"), key, skin, new Paint(0xFF100B0E, 0xFF4A4148, skin.accent(), 0xFFF4ECE4, 0xFF231B20, 0xFF4A2A32, skin.ink()), NAMES.length - 1, hud.command());
    }

    private static Component tr(String key) { return Component.translatable("realms_elite.necro." + key); }

    /** Obruč z kostí a dvanásť plamienkov duší, ktoré ju pomaly obchádzajú. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        Ui.disc(g, cx, cy, r + 5, 0, 0xA0170F14);
        for (int i = 0; i < 60; i++) {
            double m = i * Math.PI / 30;
            int x = cx + (int) Math.round(Math.cos(m) * r), y = cy + (int) Math.round(Math.sin(m) * r), s = i % 5 == 0 ? 3 : 2;
            g.fill(x - s - 1, y - s - 1, x + s + 1, y + s + 1, 0xFF100B0E);
            g.fill(x - s, y - s, x + s, y + s, i % 5 == 0 ? 0xFFE4D9C8 : 0xFF9A8C80);
        }
        for (int i = 0; i < 12; i++) {
            double m = i * Math.PI / 6 + seconds * 0.35, d = r * 0.62 + Math.sin(seconds * 2 + i * 1.9) * 3;
            Skin.diamond(g, cx + (int) Math.round(Math.cos(m) * d), cy + (int) Math.round(Math.sin(m) * d), 2 + i % 2, skin.accent(), skin.ink());
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) {
        g.pose().pushMatrix();
        g.pose().scale(1.6F);
        g.item(ICONS[i], -8, -8);
        g.pose().popMatrix();
    }

    @Override
    protected Component name(int i) { return i < 0 ? tr("wheel") : tr(NAMES[i]); }

    @Override
    protected Component about(int i) { return i < 0 ? tr("wheel.hint") : tr(NAMES[i] + ".short"); }

    @Override
    protected void done(int i) {
        if (i < Necro.Command.values().length) ScytheHud.send(NecroNetwork.Action.COMMAND, i);
        else ScytheHud.send(i == count ? NecroNetwork.Action.OPEN : NecroNetwork.Action.RECALL, 0);
    }
}

package sk.realms.elite.necro.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroMenu;
import sk.realms.elite.necro.NecroNetwork;
import sk.realms.elite.necro.ScytheItem;

/** Okno Nekromanta: Kosa a duše, armáda, rozkazy s ovládaním. */
public class NecroScreen extends FramedScreen<NecroMenu> {
    public static final int TAB_SCYTHE = 0, TAB_ARMY = 1, TAB_ORDERS = 2;
    private static final int PW = Ui.PAGE_W, HALF = PW / 2 - 2, ROW = 39;
    private static final ItemStack[] ICONS = {new ItemStack(Items.ZOMBIE_HEAD), new ItemStack(Items.SKELETON_SKULL), new ItemStack(Items.TRIDENT), new ItemStack(Items.SADDLE), new ItemStack(Items.PHANTOM_MEMBRANE), new ItemStack(Items.WITHER_SKELETON_SKULL), new ItemStack(Items.BONE)};
    private NecroMenu.View shown;

    public NecroScreen(NecroMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.necro." + key, args); }

    private void send(NecroNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(NecroNetwork.Request.of(menu.containerId, action, number)); }

    @Override
    protected Skin skin() { return ScytheHud.skin(menu.view() == null ? ScytheHud.now == null ? 0 : ScytheHud.now.color() : menu.view().color); }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.scythe"), tr("tab.army"), tr("tab.orders")); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    private static int cardX(int kind) { return kind < 3 ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int kind) { return (kind < 3 ? Ui.TOP + 1 : Ui.RTOP + 1) + (kind < 3 ? kind : kind - 3) * ROW; }

    @Override
    protected void initTab(int tab) {
        NecroMenu.View v = menu.view();
        if (v == null || !v.mine) return;
        switch (tab) {
            case TAB_SCYTHE -> {
                for (int i = 0; i < v.cage.size(); i++) {
                    int at = i;
                    button(Ui.LX1 - 58, Ui.TOP + 61 + i * 24, 54, 14, tr("cage.dissolve"), UiButton.Kind.SECONDARY, () -> send(NecroNetwork.Action.DISSOLVE, at));
                }
                for (int i = 0; i < Necro.COLORS; i++) {
                    int at = i;
                    button(Ui.RX0 + i * (HALF + 4), 158, HALF, 16, tr("color." + ScytheItem.COLORS[i]), UiButton.Kind.SECONDARY, () -> send(NecroNetwork.Action.COLOR, at)).selected(i == v.color);
                }
                primary(PW, tr(v.scythe ? "scythe.have" : "scythe.call"), () -> send(NecroNetwork.Action.SCYTHE, 0)).active = !v.scythe;
            }
            case TAB_ARMY -> {
                for (Necro.Kind k : Necro.Kind.values()) {
                    int i = k.ordinal(), x = cardX(i) + 28, y = cardY(i) + 22, w = (PW - 34) / 3;
                    button(x, y, w, 12, tr("army.send"), UiButton.Kind.PRIMARY, () -> send(NecroNetwork.Action.SEND, i)).active = v.reserve[i] > 0;
                    button(x + w + 2, y, w, 12, tr("army.back"), UiButton.Kind.SECONDARY, () -> send(NecroNetwork.Action.BACK, i)).active = v.active[i] > 0;
                    button(x + 2 * w + 4, y, w, 12, tr("army.wake"), UiButton.Kind.SECONDARY, () -> send(NecroNetwork.Action.WAKE, i)).active = v.resting[i] > 0 && v.souls >= Necro.WAKE_COST;
                }
                primary(PW, tr("army.recall"), () -> send(NecroNetwork.Action.RECALL, 0)).active = v.points > 0;
            }
            case TAB_ORDERS -> {
                for (Necro.Command c : Necro.Command.values())
                    button(Ui.LX0, Ui.TOP + 12 + c.ordinal() * 42, PW, 16, tr("command." + c.name().toLowerCase(Locale.ROOT)), UiButton.Kind.SECONDARY, () -> send(NecroNetwork.Action.COMMAND, c.ordinal())).selected(c.ordinal() == v.command);
            }
            default -> { }
        }
    }

    @Override
    protected Status status() {
        NecroMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    /** Karty patria pod tlačidlá, preto sa kreslia už s pozadím. */
    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        NecroMenu.View v = menu.view();
        if (v == null) return;
        if (tab == TAB_SCYTHE) for (int i = 0; i < Necro.CAGE; i++) skin().card(g, Ui.LX0, Ui.TOP + 57 + i * 24, Ui.LX1, Ui.TOP + 79 + i * 24, i < v.cage.size());
        if (tab == TAB_ARMY) for (int i = 0; i < Necro.Kind.values().length; i++) skin().card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + ROW - 3, v.active[i] > 0);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        NecroMenu.View v = menu.view();
        if (v == null) return;
        Skin s = skin();
        switch (tab) {
            case TAB_SCYTHE -> scythe(g, v, s);
            case TAB_ARMY -> army(g, v, s);
            default -> orders(g, s);
        }
    }

    private void scythe(GuiGraphicsExtractor g, NecroMenu.View v, Skin s) {
        Ui.label(g, font, tr("souls"), Ui.LX0, Ui.TOP, PW, s.inkSoft());
        Ui.big(g, font, Integer.toString(v.souls), Ui.LX0, Ui.TOP + 11, 60, s.accent());
        Ui.wrap(g, font, tr("souls.text"), Ui.LX0 + 58, Ui.TOP + 10, PW - 58, s.ink(), 3);
        Ui.label(g, font, tr("cage"), Ui.LX0, Ui.TOP + 46, PW, s.inkSoft());
        for (int i = 0; i < Necro.CAGE; i++) {
            int y = Ui.TOP + 57 + i * 24;
            boolean has = i < v.cage.size();
            Skin.diamond(g, Ui.LX0 + 13, y + 11, 4, has ? 0xFFE9C46A : s.ruleColor(), has ? 0xFFFFF3CE : s.inkOff());
            Ui.bold(g, font, has ? Component.literal(v.cage.get(i)) : tr("cage.free"), Ui.LX0 + 24, y + 7, has ? PW - 88 : PW - 30, has ? s.ink() : s.inkOff());
        }
        Ui.wrap(g, font, tr("cage.text"), Ui.LX0, Ui.TOP + 132, PW, s.inkSoft(), 3);
        Ui.label(g, font, tr("scythe"), Ui.RX0, Ui.RTOP, PW, s.inkSoft());
        s.card(g, Ui.RX0, Ui.RTOP + 11, Ui.RX1, 144, false);
        Identifier icon = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/item/scythe_" + ScytheItem.COLORS[v.color] + "_icon.png");
        g.blit(RenderPipelines.GUI_TEXTURED, icon, Ui.RX0 + (PW - 96) / 2, Ui.RTOP + 18, 0, 0, 96, 96, 32, 32, 32, 32);
        Ui.label(g, font, tr("color"), Ui.RX0, 148, PW, s.inkSoft());
    }

    private void army(GuiGraphicsExtractor g, NecroMenu.View v, Skin s) {
        for (Necro.Kind k : Necro.Kind.values()) {
            int i = k.ordinal(), x = cardX(i), y = cardY(i);
            g.item(ICONS[i], x + 6, y + 5);
            Ui.bold(g, font, tr("kind." + k.key()), x + 28, y + 3, PW - 80, s.ink());
            Ui.labelRight(g, font, tr("army.points", k.points).getString(), x + PW - 5, y + 3, s.inkSoft());
            Ui.text(g, font, tr("army.state", v.active[i], v.reserve[i], v.resting[i]), x + 28, y + 12, PW - 32, v.active[i] > 0 ? s.accent() : s.inkSoft());
        }
        Ui.text(g, font, tr("army.total", v.points, v.personal), Ui.RX0, 180, PW, s.ink());
        g.fill(Ui.RX0, 191, Ui.RX1, 195, s.ruleColor());
        g.fill(Ui.RX0, 191, Ui.RX0 + PW * Math.min(v.points, v.personal) / Math.max(1, v.personal), 195, s.accent());
    }

    private void orders(GuiGraphicsExtractor g, Skin s) {
        Ui.label(g, font, tr("orders"), Ui.LX0, Ui.TOP, PW, s.inkSoft());
        for (Necro.Command c : Necro.Command.values()) Ui.wrap(g, font, tr("command." + c.name().toLowerCase(Locale.ROOT) + ".text"), Ui.LX0 + 2, Ui.TOP + 31 + c.ordinal() * 42, PW - 4, s.inkSoft(), 2);
        Ui.label(g, font, tr("how"), Ui.RX0, Ui.RTOP, PW, s.inkSoft());
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 7; i++) {
            Skin.diamond(g, Ui.RX0 + 3, y + 4, 2, s.accent(), s.ink());
            y += Ui.wrap(g, font, tr("how." + i), Ui.RX0 + 10, y, PW - 10, s.ink(), 3) + 4;
        }
    }
}

package sk.realms.elite.dimen.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.dimen.Dimen;
import sk.realms.elite.dimen.Dimen.Access;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenMenu;
import sk.realms.elite.dimen.DimenNetwork;
import sk.realms.elite.dimen.DimenNetwork.Action;

/** Okno Dimenzionistu: sieť brán, vlastné moci a ako to ovládať. */
public class DimenScreen extends FramedScreen<DimenMenu> {
    public static final int TAB_NET = 0, TAB_POWERS = 1, TAB_HOW = 2;
    private static final Skin S = Skin.RIFT;
    private static final int PW = Ui.PAGE_W, ROW = 15, CARD = 43;
    private DimenMenu.View shown;
    private int pick = -1;
    /** Druhý klik na Zrušiť bránu ju naozaj zruší. */
    private boolean sure;
    private @Nullable EditBox name, toll;

    public DimenScreen(DimenMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.dimen." + key, args); }

    private void send(Action action, int gate, long number, String text) { ClientPacketDistributor.sendToServer(new DimenNetwork.Request(menu.containerId, action.ordinal(), gate, number, text)); }

    @Override
    protected Skin skin() { return S; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.net"), tr("tab.powers"), tr("tab.how")); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    private DimenMenu.@Nullable Row row() {
        DimenMenu.View v = menu.view();
        if (v == null || v.gates.isEmpty()) return null;
        for (DimenMenu.Row r : v.gates) if (r.id == pick) return r;
        return v.gates.getFirst();
    }

    /** Zvolí bránu (klik v zozname, aj pre snímanie). */
    public void pick(int id) {
        pick = id;
        sure = false;
        rebuildWidgets();
    }

    private static int listY(int i) { return Ui.TOP + 27 + i * ROW; }

    private static int cardX(int i) { return i < 4 ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int i) { return i < 4 ? Ui.TOP - 1 + i * CARD : Ui.RTOP + 8 + (i - 4) * (CARD + 2); }

    @Override
    protected void initTab(int tab) {
        DimenMenu.View v = menu.view();
        name = toll = null;
        if (v == null || !v.mine) return;
        if (tab == TAB_POWERS) {
            for (Power p : Power.values()) {
                int i = p.ordinal();
                button(cardX(i) + PW - 56, cardY(i) + 3, 52, 12, tr(i == v.selected ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.SELECT, 0, i, "")).selected(i == v.selected);
            }
        } else if (tab == TAB_HOW) {
            primary(PW, tr(v.astrolabe ? "astrolabe.have" : "astrolabe.call"), () -> send(Action.ASTROLABE, 0, 0, "")).active = !v.astrolabe;
        } else net(row());
    }

    private void net(DimenMenu.@Nullable Row r) {
        if (r == null) return;
        name = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(Ui.RTOP), PW - 54, 16, tr("net.name")));
        name.setMaxLength(Dimen.NAME);
        name.setValue(r.name);
        button(Ui.RX1 - 50, Ui.RTOP, 50, 16, tr("net.rename"), UiButton.Kind.SECONDARY, () -> send(Action.RENAME, r.id, 0, name.getValue()));
        int w = (PW - 4) / 3;
        for (Access a : Access.values()) button(Ui.RX0 + a.ordinal() * (w + 2), 126, w, 14, tr("access." + a.key()), UiButton.Kind.SECONDARY, () -> send(Action.ACCESS, r.id, a.ordinal(), "")).selected(a.ordinal() == r.access);
        toll = addRenderableWidget(new EditBox(font, gx(Ui.RX0 + 62), gy(154), PW - 116, 14, tr("net.toll")));
        toll.setMaxLength(7);
        toll.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        toll.setValue(Long.toString(r.toll));
        button(Ui.RX1 - 50, 154, 50, 14, tr("net.set"), UiButton.Kind.SECONDARY, () -> send(Action.TOLL, r.id, toll.getValue().isEmpty() ? 0 : Long.parseLong(toll.getValue()), ""));
        button(Ui.RX0, 180, PW, 14, tr(sure ? "net.remove.sure" : "net.remove"), UiButton.Kind.DANGER, () -> {
            if (sure) send(Action.REMOVE, r.id, 0, "");
            sure = !sure;
            rebuildWidgets();
        });
        primary(PW, tr(r.open ? "net.close" : "net.open"), () -> send(Action.TOGGLE, r.id, 0, "")).active = !r.sealed && r.sceneB >= 0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        DimenMenu.View v = menu.view();
        if (v != null && tab() == TAB_NET) {
            double x = event.x() - gx(0), y = event.y() - gy(0);
            if (x >= Ui.LX0 && x < Ui.LX1) for (int i = 0; i < v.gates.size(); i++) if (y >= listY(i) && y < listY(i) + ROW) {
                pick(v.gates.get(i).id);
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox box : new EditBox[]{name, toll}) if (box != null && box.isFocused() && !event.isEscape()) return box.keyPressed(event) || true;
        return super.keyPressed(event);
    }

    @Override
    protected Status status() {
        DimenMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        DimenMenu.View v = menu.view();
        if (v == null) return;
        if (tab == TAB_POWERS) for (int i = 0; i < 8; i++) S.card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + CARD - 2, i == v.selected);
        if (tab == TAB_NET) {
            DimenMenu.Row r = row();
            for (int i = 0; i < v.gates.size(); i++) if (v.gates.get(i) == r) S.card(g, Ui.LX0, listY(i), Ui.LX1, listY(i) + ROW, true);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        DimenMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_NET -> net(g, v);
            case TAB_POWERS -> powers(g);
            default -> how(g);
        }
    }

    private void net(GuiGraphicsExtractor g, DimenMenu.View v) {
        Ui.label(g, font, tr("net.strength", v.load, v.strength), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        int w = (PW - (v.strength - 1) * 2) / v.strength;
        for (int i = 0; i < v.strength; i++) g.fill(Ui.LX0 + i * (w + 2), Ui.TOP + 11, Ui.LX0 + i * (w + 2) + w, Ui.TOP + 17, i < v.load ? S.accent() : S.ruleColor());
        if (v.gates.isEmpty()) {
            Ui.wrap(g, font, tr("net.empty"), Ui.LX0, Ui.TOP + 30, PW, S.ink(), 6);
            g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon("gate"), Ui.RX0 + (PW - 96) / 2, 60, 0, 0, 96, 96, 32, 32, 32, 32);
            return;
        }
        for (int i = 0; i < v.gates.size(); i++) {
            DimenMenu.Row r = v.gates.get(i);
            int y = listY(i);
            picture(g, r.sceneA, Ui.LX0 + 3, y + 2, 11);
            picture(g, r.sceneB, Ui.LX0 + 16, y + 2, 11);
            Ui.bold(g, font, Component.literal(r.name), Ui.LX0 + 32, y + 4, PW - 88, S.ink());
            Component state = r.sceneB < 0 ? tr("net.waits") : r.sealed ? tr("net.sealed") : !r.open ? tr("net.closed") : tr("access." + r.access().key());
            Ui.labelRight(g, font, state.getString(), Ui.LX1 - 4, y + 4, r.open && !r.sealed && r.sceneB >= 0 ? S.accent() : S.inkSoft());
        }
        DimenMenu.Row r = row();
        for (int k = 0; k < 2; k++) {
            int x = Ui.RX0 + k * (PW / 2 + 2), scene = k == 0 ? r.sceneA : r.sceneB;
            picture(g, scene, x + 13, 45, 58);
            String spot = scene < 0 ? tr("net.waits").getString() : k == 0 ? r.spotA : r.spotB;
            Ui.label(g, font, Component.literal(spot), x + 42 - Ui.width(font, spot, Ui.LABEL) / 2, 106, PW / 2, S.inkSoft());
        }
        // Medzi obrazmi cesta z jednej strany na druhú.
        for (int i = 0; i < 5; i++) Skin.diamond(g, Ui.RX0 + PW / 2 - 8 + i * 4, 74, i == 2 ? 3 : 1, S.accent(), 0xFFFFFFFF);
        Ui.label(g, font, tr("net.access", r.cost), Ui.RX0, 117, PW, S.inkSoft());
        Ui.text(g, font, tr("net.toll"), Ui.RX0, 157, 60, S.ink());
        Ui.label(g, font, tr("net.uses", r.uses, r.earned), Ui.RX0, 144, PW, S.inkSoft());
    }

    /** Okrúhly obraz sveta v tenkom ráme. */
    private static void picture(GuiGraphicsExtractor g, int scene, int x, int y, int size) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF93A3C9);
        g.blit(RenderPipelines.GUI_TEXTURED, GateRenderer.picture(scene), x, y, 0, 0, size, size, 128, 128, 128, 128);
        if (size < 20) return;
        g.fill(x - 1, y - 1, x + size, y, 0xFFEEF2FC);
        for (int[] c : new int[][]{{x, y}, {x + size, y}, {x, y + size}, {x + size, y + size}}) Skin.diamond(g, c[0], c[1], 3, 0xFF93A3C9, 0xFFEEF2FC);
    }

    private void powers(GuiGraphicsExtractor g) {
        for (Power p : Power.values()) {
            int i = p.ordinal(), x = cardX(i), y = cardY(i);
            g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(p.key()), x + 4, y + 5, 0, 0, 32, 32, 32, 32);
            Ui.bold(g, font, tr("power." + p.key()), x + 41, y + 5, PW - 99, 0xFFFFFFFF);
            Ui.wrap(g, font, tr("power." + p.key() + ".text"), x + 41, y + 17, PW - 45, S.ink(), 2);
        }
    }

    private void how(GuiGraphicsExtractor g) {
        Ui.label(g, font, tr("how"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        int y = Ui.TOP + 12;
        for (int i = 0; i < 9; i++) {
            if (i == 5) y = Ui.RTOP + 12;
            int x = i < 5 ? Ui.LX0 : Ui.RX0;
            Skin.diamond(g, x + 3, y + 4, 2, S.accent(), 0xFFFFFFFF);
            y += Ui.wrap(g, font, i == 0 ? tr("how.0", DimenClient.KEY.getTranslatedKeyMessage()) : tr("how." + i), x + 10, y, PW - 10, S.ink(), 4) + 5;
        }
        Ui.label(g, font, tr("how.gates"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
    }
}

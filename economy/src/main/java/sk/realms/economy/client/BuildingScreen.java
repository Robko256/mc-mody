package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.BuildingMenu;
import sk.realms.economy.net.BuildingRequest;
import sk.realms.economy.net.BuildingSnapshot;

/**
 * Správa budovy: Prevádzka (hodiny, svetlá, návštevníci), Prístup (PIN a pustení ľudia) a Záznam. To isté okno má trezor a sejf,
 * len prvá je u nich záložka Prístup a prevádzku nahrádza Ochrana.
 */
public class BuildingScreen extends LedgerScreen<BuildingMenu> {
    private static final int ROWS = 11;
    /** Automatické zatvorenie trezora v sekundách a poradie časového zámku: stále, cez deň, nikdy na kód. */
    private static final int[] CLOSE = {5, 10, 30}, ORDER = {1, 0, 2};
    private int guest;
    private int page;
    private EditBox name;

    public BuildingScreen(BuildingMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "building"); }

    public static void updated() {
        if (Minecraft.getInstance().screen instanceof BuildingScreen s) s.refreshView();
    }

    @Override protected Skin skin() { return Skin.HOLDING; }
    @Override protected List<Component> tabs() { return vault() ? List.of(tr("tab.access"), tr("vault.tab"), tr("tab.log")) : List.of(tr("tab.run"), tr("tab.access"), tr("tab.log")); }

    /** Trezor alebo sejf (docs/economy/54). */
    private boolean vault() { return loaded() && menu.view().kind > 0; }

    private boolean door() { return loaded() && menu.view().kind == 1; }

    /** Obsah záložky nezávisle od poradia: 0 prevádzka či ochrana, 1 prístup, 2 záznam. */
    private int content(int tab) { return vault() && tab < 2 ? 1 - tab : tab; }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return 0; }
    @Override protected Status message() { return null; }

    @Override
    protected List<Chip> chips() {
        if (!loaded()) return List.of();
        if (vault()) return List.of(new Chip(tr(menu.view().pin.isEmpty() ? "vault.keyless" : "vault.coded"), Ui.GREEN_CHIP));
        return List.of(new Chip(tr(menu.view().open ? "open" : "shut"), menu.view().open ? Ui.GREEN_CHIP : Ui.RED_CHIP));
    }

    private void send(int action, String text) { ClientPacketDistributor.sendToServer(new BuildingRequest(menu.containerId, action, text)); }

    @Override
    protected void widgets(int tab) {
        BuildingSnapshot.View v = menu.view();
        name = null;
        tab = content(tab);
        if (tab == 0 && vault()) {
            if (!door()) return;
            for (int i = 0; i < CLOSE.length; i++) {
                String s = Integer.toString(CLOSE[i]);
                button(RX0 + i * 60, 150, 56, 16, tr("vault.seconds", s), v.close == CLOSE[i] ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> send(BuildingRequest.CLOSE, s));
            }
            main = primary(PW, tr("vault.measure"), () -> send(BuildingRequest.MEASURE, ""));
        } else if (tab == 0) {
            main = primary(PW, tr(v.lights ? "lights.off" : "lights.on"), () -> send(BuildingRequest.LIGHTS, ""));
        } else if (tab == 1) {
            amountBox(RX0, 58, 84, 4);
            button(RX0 + 90, 58, PW - 90, 16, tr(v.pin.isEmpty() ? "pin.set" : "pin.change"), UiButton.Kind.SECONDARY, () -> {
                if (box.getValue().length() == 4) send(BuildingRequest.PIN, box.getValue());
            });
            if (!v.pin.isEmpty() && v.kind != 2) button(RX0, 80, PW, 16, tr("pin.off"), UiButton.Kind.SECONDARY, () -> send(BuildingRequest.PIN, ""));
            name = addRenderableWidget(new EditBox(font, gx(RX0), gy(152), PW, 16, Component.empty()));
            name.setMaxLength(16);
            main = primary(v.guests.isEmpty() ? PW : 84, tr("guest.add"), () -> send(BuildingRequest.ADD, name.getValue()));
            if (!v.guests.isEmpty()) second = side(PW - 90, tr("guest.remove"), () -> send(BuildingRequest.REMOVE, at(v.guests, guest)));
        } else if (!v.log.isEmpty()) {
            main = primary(PW, tr("log.clear"), () -> send(BuildingRequest.CLEAR_LOG, ""));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (name != null && name.isFocused() && event.key() != GLFW.GLFW_KEY_ESCAPE) {
            name.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        BuildingSnapshot.View v = menu.view();
        switch (content(tab)) {
            case 0 -> {
                if (vault()) protection(g, v);
                else run(g, v);
            }
            case 1 -> access(g, v);
            default -> log(g, v);
        }
    }

    private void run(GuiGraphicsExtractor g, BuildingSnapshot.View v) {
        label(g, tr("hours"), LX0, Ui.TOP);
        for (int i = 0; i < 3; i++) {
            int n = i;
            two(g, Ui.TOP + 14 + i * 27, tr("hours." + i).getString(), tr("hours." + i + ".text").getString(), "", "", Ui.INK, Ui.INK_SOFT, v.hours == i, () -> send(BuildingRequest.HOURS, Integer.toString(n)));
        }
        check(g, LX0, 154, PW, tr("alarm"), v.alarm, () -> send(BuildingRequest.ALARM, ""));
        Ui.wrap(g, font, tr("alarm.text"), LX0 + 12, 167, PW - 12, Ui.INK_SOFT, 3);
        label(g, Component.translatable(v.venue), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(v.name), RX0, 33, PW, Ui.INK);
        big(g, Integer.toString(v.served), tr("served"), 57, Ui.GREEN);
        right(g, tr("inside"), Integer.toString(v.inside), 84, Ui.INK);
        right(g, tr("clerks"), Integer.toString(v.clerks), 98, Ui.INK);
        right(g, tr("lights"), tr(v.lights ? "on" : "off").getString(), 112, Ui.INK);
        Ui.wrap(g, font, tr("run.text"), RX0, 134, PW, Ui.INK_SOFT, 5);
    }

    private void protection(GuiGraphicsExtractor g, BuildingSnapshot.View v) {
        label(g, tr("vault.hours"), LX0, Ui.TOP);
        for (int i = 0; i < 3; i++) {
            int n = ORDER[i];
            two(g, Ui.TOP + 14 + i * 27, tr("vault.hours." + n).getString(), tr("vault.hours." + n + ".text").getString(), "", "", Ui.INK, Ui.INK_SOFT, v.hours == n, () -> send(BuildingRequest.HOURS, Integer.toString(n)));
        }
        check(g, LX0, 154, PW, tr("alarm"), v.alarm, () -> send(BuildingRequest.ALARM, ""));
        if (door()) check(g, LX0, 169, PW, tr("vault.sensor"), v.sensor, () -> send(BuildingRequest.SENSOR, ""));
        if (!door()) {
            Ui.wrap(g, font, tr("vault.safe.text"), RX0, Ui.RTOP + 14, PW, Ui.INK_SOFT, 8);
            return;
        }
        label(g, tr("vault.room"), RX0, Ui.RTOP);
        Ui.title(g, font, tr(v.room > 0 ? "vault.room.safe" : "vault.room.open"), RX0, 33, PW, v.room > 0 ? Ui.GREEN : Ui.RED);
        Ui.wrap(g, font, v.room > 0 ? tr("vault.room.safe.text", v.room) : tr("vault.room.open.text"), RX0, 56, PW, Ui.INK_SOFT, 7);
        label(g, tr("vault.close"), RX0, 137);
    }

    private void access(GuiGraphicsExtractor g, BuildingSnapshot.View v) {
        label(g, tr("guests"), LX0, Ui.TOP);
        if (v.guests.isEmpty()) Ui.wrap(g, font, tr(vault() ? "vault.guests.none" : "guests.none"), LX0, Ui.TOP + 14, PW, Ui.INK_SOFT, 5);
        for (int i = 0; i < v.guests.size(); i++) {
            int n = i;
            one(g, Ui.TOP + 14 + i * 13, v.guests.get(i), "", Ui.INK, i == Math.min(guest, v.guests.size() - 1), () -> pick(() -> guest = n));
        }
        label(g, tr("pin"), RX0, Ui.RTOP);
        Ui.title(g, font, v.pin.isEmpty() ? tr(vault() ? "vault.keyless" : "pin.none") : Component.literal(v.pin), RX0, 33, PW, Ui.INK);
        Ui.wrap(g, font, tr(vault() ? "vault.pin.text" : "pin.text"), RX0, 102, PW, Ui.INK_SOFT, 3);
        label(g, tr("guest.name"), RX0, 140);
    }

    private static boolean bad(BuildingSnapshot.Entry e) { return e.key().equals("alarm") || e.key().equals("intruder"); }

    private void log(GuiGraphicsExtractor g, BuildingSnapshot.View v) {
        if (v.log.isEmpty()) {
            empty(g, tr("log.none"));
            return;
        }
        int p = pager(g, page, v.log.size(), ROWS, 198, n -> page = n);
        for (int i = 0; i < ROWS && p * ROWS + i < v.log.size(); i++) {
            BuildingSnapshot.Entry e = v.log.get(p * ROWS + i);
            Ui.text(g, font, tr("log." + e.key(), e.who()), LX0, Ui.TOP + i * 13, PW - 50, bad(e) ? Ui.RED : Ui.INK);
            Ui.textRight(g, font, String.format("%d:%02d", e.minute() / 60, e.minute() % 60), LX1, Ui.TOP + i * 13, Ui.INK_SOFT);
        }
        long alarms = v.log.stream().filter(BuildingScreen::bad).count();
        label(g, tr("log.alarms"), RX0, Ui.RTOP);
        big(g, Long.toString(alarms), Component.empty(), 40, alarms > 0 ? Ui.RED : Ui.GREEN);
        Ui.wrap(g, font, tr(vault() ? "vault.log.text" : "log.text"), RX0, 72, PW, Ui.INK_SOFT, 6);
    }
}

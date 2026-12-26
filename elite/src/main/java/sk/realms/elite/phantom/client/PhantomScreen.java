package sk.realms.elite.phantom.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.people.Look;
import sk.realms.elite.phantom.Phantom;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomMenu;
import sk.realms.elite.phantom.PhantomNetwork;
import sk.realms.elite.phantom.PhantomNetwork.Action;

/** Okno Prízraka: tváre a ako sa vytvárajú, klamy a ovládanie. */
public class PhantomScreen extends FramedScreen<PhantomMenu> {
    public static final int TAB_FACES = 0, TAB_POWERS = 1, TAB_HOW = 2;
    private static final Skin S = Skin.MASK;
    private static final int PW = Ui.PAGE_W, ROW = 23, CARD = 57, BOX = 72, BOX_Y = 44, BOX_H = 96;
    private PhantomMenu.View shown;
    /** Druhý klik tvár naozaj zničí. */
    private boolean sure;
    private @Nullable EditBox name;

    public PhantomScreen(PhantomMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.phantom." + key, args); }

    private void send(Action action, int face, long number, String text) { ClientPacketDistributor.sendToServer(new PhantomNetwork.Request(menu.containerId, action.ordinal(), face, number, text)); }

    @Override
    protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.faces"), tr("tab.powers"), tr("tab.how")); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            sure = false;
            rebuildWidgets();
        }
    }

    private PhantomMenu.@Nullable Row row() {
        PhantomMenu.View v = menu.view();
        if (v == null) return null;
        for (PhantomMenu.Row r : v.faces) if (r.id == v.chosen) return r;
        return null;
    }

    private static int listY(int i) { return Ui.TOP + i * ROW; }

    private static int cardX(int i) { return i < 3 ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int i) { return i < 3 ? Ui.TOP - 1 + i * (CARD + 1) : Ui.RTOP + 8 + (i - 3) * (CARD + 3); }

    private static String garb(String g) { return g.isEmpty() ? "none" : g; }

    @Override
    protected void initTab(int tab) {
        PhantomMenu.View v = menu.view();
        name = null;
        if (v == null || !v.mine) return;
        if (tab == TAB_POWERS) for (Power p : Power.values()) {
            int i = p.ordinal();
            button(cardX(i) + PW - 56, cardY(i) + 4, 52, 12, tr(i == v.selected ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.SELECT, 0, i, "")).selected(i == v.selected);
        }
        if (tab != TAB_FACES) return;
        button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("faces.create", v.faces.size(), Phantom.FACES), UiButton.Kind.SECONDARY, () -> send(Action.CREATE, 0, 0, "")).active = v.faces.size() < Phantom.FACES;
        PhantomMenu.Row r = row();
        if (r == null) return;
        boolean worn = r.id == v.worn;
        if (!r.stolen) shape(r, worn);
        int half = (PW - 4) / 2;
        button(Ui.RX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr(sure ? "faces.burn.sure" : "faces.burn"), UiButton.Kind.DANGER, () -> {
            if (sure) send(Action.BURN, r.id, 0, "");
            sure = !sure;
            rebuildWidgets();
        }).active = !worn;
        button(Ui.RX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr(worn ? "faces.off" : "faces.wear"), UiButton.Kind.PRIMARY, () -> send(Action.WEAR, r.id, 0, ""));
    }

    private void shape(PhantomMenu.Row r, boolean worn) {
        name = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(Ui.RTOP), PW - 62, 16, tr("faces.name")));
        name.setMaxLength(Phantom.NAME);
        name.setValue(Folk.name(r.name).getString());
        button(Ui.RX1 - 58, Ui.RTOP, 58, 16, tr("faces.rename"), UiButton.Kind.SECONDARY, () -> send(Action.RENAME, r.id, 0, name.getValue()));
        int x = Ui.RX0 + BOX + 6, w = PW - BOX - 6, half = (w - 2) / 2;
        for (int k = 0; k < 2; k++) {
            boolean female = k == 1;
            button(x + k * (half + 2), BOX_Y, half, 14, tr(female ? "faces.woman" : "faces.man"), UiButton.Kind.SECONDARY, () -> {
                if (Look.female(r.look) != female) send(Action.LOOK, r.id, Phantom.another(System.nanoTime(), female), "");
            }).selected(Look.female(r.look) == female).active = !worn;
        }
        int third = (w - 4) / 3;
        for (int s = 1; s <= 3; s++) {
            int stage = s;
            button(x + (s - 1) * (third + 2), BOX_Y + 16, third, 14, tr("faces.age." + s), UiButton.Kind.SECONDARY, () -> send(Action.STAGE, r.id, stage, "")).selected(r.stage == s).active = !worn;
        }
        button(x, BOX_Y + 32, w, 14, tr("faces.another"), UiButton.Kind.SECONDARY, () -> send(Action.LOOK, r.id, Phantom.another(System.nanoTime(), Look.female(r.look)), "")).active = !worn;
        int fourth = (PW - 6) / 4;
        for (int i = 0; i < Phantom.GARBS.length; i++) {
            int garb = i;
            button(Ui.RX0 + i % 4 * (fourth + 2), 154 + i / 4 * 16, fourth, 14, tr("garb." + garb(Phantom.GARBS[i])), UiButton.Kind.SECONDARY, () -> send(Action.GARB, r.id, garb, "")).selected(Phantom.GARBS[i].equals(r.garb)).active = !worn;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        PhantomMenu.View v = menu.view();
        if (v != null && tab() == TAB_FACES) {
            double x = event.x() - gx(0), y = event.y() - gy(0);
            if (x >= Ui.LX0 && x < Ui.LX1) for (int i = 0; i < v.faces.size(); i++) if (y >= listY(i) && y < listY(i) + ROW - 1) {
                send(Action.CHOOSE, v.faces.get(i).id, 0, "");
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (name != null && name.isFocused() && !event.isEscape()) return name.keyPressed(event) || true;
        return super.keyPressed(event);
    }

    @Override
    protected Status status() {
        PhantomMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        PhantomMenu.View v = menu.view();
        if (v == null) return;
        if (tab == TAB_POWERS) for (int i = 0; i < Power.values().length; i++) S.card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + CARD, i == v.selected);
        if (tab != TAB_FACES) return;
        for (int i = 0; i < v.faces.size(); i++) S.card(g, Ui.LX0, listY(i), Ui.LX1, listY(i) + ROW - 2, v.faces.get(i).id == v.chosen);
        if (row() == null) return;
        // Zrkadlo: strieborný rám a tmavé sklo, v ktorom stojí postava.
        int x = Ui.RX0, x1 = x + BOX, y1 = BOX_Y + BOX_H;
        g.fill(x, BOX_Y, x1, y1, 0xFF08070A);
        g.fill(x + 1, BOX_Y + 1, x1 - 1, y1 - 1, 0xFF8C8798);
        g.fill(x + 1, BOX_Y + 1, x1 - 1, BOX_Y + 2, 0xFFF1EFF5);
        g.fillGradient(x + 3, BOX_Y + 3, x1 - 3, y1 - 3, 0xFF3A3645, 0xFF131117);
        for (int i = 0; i < 26; i++) g.fill(x + 8 + i, BOX_Y + 40 - i, x + 14 + i, BOX_Y + 41 - i, 0x12FFFFFF);
    }

    private void person(GuiGraphicsExtractor g, PhantomMenu.Row r, int x0, int y0, int x1, int y1, float size, float turn) {
        LivingEntityRenderState p = Masks.body(r.look, r.stage, r.garb);
        p.bodyRot = 180 + turn;
        p.ageInTicks = (System.currentTimeMillis() % 1000000L) / 50F;
        g.entity(p, size, new Vector3f(0, p.boundingBoxHeight / 2 + 0.03F, 0), new Quaternionf().rotateZ((float) Math.PI), null, gx(x0), gy(y0), gx(x1), gy(y1));
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        PhantomMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_FACES -> faces(g, v);
            case TAB_POWERS -> powers(g);
            default -> how(g, v);
        }
    }

    private void faces(GuiGraphicsExtractor g, PhantomMenu.View v) {
        for (int i = 0; i < v.faces.size(); i++) {
            PhantomMenu.Row r = v.faces.get(i);
            int y = listY(i);
            g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(r.stolen ? "steal" : "face"), Ui.LX0 + 4, y + 3, 0, 0, 16, 16, 32, 32, 32, 32);
            Ui.bold(g, font, Folk.name(r.name), Ui.LX0 + 24, y + 2, PW - 30, r.id == v.chosen ? 0xFFFFFFFF : S.ink());
            Component line = r.id == v.worn ? tr("faces.worn") : r.stolen ? tr("faces.stolen") : r.known == 0 ? tr("faces.unknown") : tr("faces.known", r.known, r.trust);
            Ui.label(g, font, line, Ui.LX0 + 24, y + 12, PW - 30, r.id == v.worn ? 0xFFFFE9A8 : S.inkSoft());
        }
        PhantomMenu.Row r = row();
        if (r == null) {
            Ui.wrap(g, font, tr("faces.empty"), Ui.RX0, Ui.RTOP + 8, PW, S.ink(), 6);
            return;
        }
        person(g, r, Ui.RX0 + 3, BOX_Y + 3, Ui.RX0 + BOX - 3, BOX_Y + BOX_H - 3, 42, Math.clamp((Ui.RX0 + BOX / 2F - (mouseX() - gx(0))) * 0.35F, -55, 55));
        int x = Ui.RX0 + BOX + 6, w = PW - BOX - 6;
        if (r.stolen) {
            Ui.bold(g, font, Folk.name(r.name), Ui.RX0, Ui.RTOP + 4, PW, 0xFFFFFFFF);
            Ui.wrap(g, font, tr("faces.stolen.text"), x, BOX_Y, w, S.ink(), 9);
            return;
        }
        int y = BOX_Y + 52;
        Ui.label(g, font, tr("faces.people"), x, y, w, S.inkSoft());
        if (r.known == 0) Ui.wrap(g, font, tr("faces.fresh"), x, y + 10, w, S.ink(), 3);
        else {
            Ui.bold(g, font, tr("faces.count", r.known), x, y + 10, w, S.ink());
            Ui.text(g, font, tr("faces.trust", r.trust), x, y + 21, w, S.ink());
            g.fill(x, y + 33, x + w, y + 38, S.ruleColor());
            g.fill(x, y + 33, x + w * Math.clamp(r.trust, 0, 100) / 100, y + 38, S.accent());
        }
        Ui.label(g, font, tr(r.id == v.worn ? "faces.locked" : "faces.garb"), Ui.RX0, 144, PW, S.inkSoft());
    }

    private void powers(GuiGraphicsExtractor g) {
        for (Power p : Power.values()) {
            int i = p.ordinal(), x = cardX(i), y = cardY(i);
            g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(p.key()), x + 4, y + 6, 0, 0, 32, 32, 32, 32);
            Ui.bold(g, font, tr("power." + p.key()), x + 41, y + 6, PW - 99, 0xFFFFFFFF);
            Ui.wrap(g, font, tr("power." + p.key() + ".text"), x + 41, y + 18, PW - 45, S.ink(), 3);
            Component wait = p.daily() ? tr("powers.daily") : tr("powers.wait", p.wait);
            Ui.label(g, font, p.lasts > 0 ? tr("powers.lasts", p.lasts, wait) : wait, x + 41, y + CARD - 10, PW - 45, S.inkSoft());
        }
    }

    private void how(GuiGraphicsExtractor g, PhantomMenu.View v) {
        Ui.label(g, font, tr("how"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.label(g, font, tr("how.limits"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.TOP + 12;
        for (int i = 0; i < 9; i++) {
            if (i == 5) y = Ui.RTOP + 12;
            int x = i < 5 ? Ui.LX0 : Ui.RX0;
            Skin.diamond(g, x + 3, y + 4, 2, S.accent(), 0xFFFFFFFF);
            y += Ui.wrap(g, font, i == 0 ? tr("how.0", PhantomClient.KEY.getTranslatedKeyMessage()) : tr("how." + i), x + 10, y, PW - 10, S.ink(), 4) + 5;
        }
        Ui.bold(g, font, tr("how.fooled", v.fooled), Ui.RX0, Ui.ACTION_Y + 4, PW, 0xFFFFFFFF);
    }
}

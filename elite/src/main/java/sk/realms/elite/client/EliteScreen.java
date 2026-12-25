package sk.realms.elite.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.net.EliteView;

/** Súkromné okno zakladateľa: Podoba (výber a premena), Palica (prenášaný hmyz) a Elita (sedem pozícií). */
public class EliteScreen extends FramedScreen<EliteMenu> {
    public static final int TAB_LOOK = 0, TAB_CANE = 1, TAB_ORDER = 2, TAB_WORLD = 3, TAB_NAME = 4, TAB_PRESS = 5;
    /** Zvolené miesto na záložke Svet (odtlačok kľúča). */
    private int pick;
    private boolean sure;
    private static final int PW = Ui.PAGE_W;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private EliteView shown;

    public EliteScreen(EliteMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.screen." + key, args); }

    private void send(EliteNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(EliteNetwork.Request.of(menu.containerId, action, number)); }

    @Override
    protected Skin skin() { return Skin.ELITE; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.look"), tr("tab.cane"), tr("tab.order"), tr("tab.world"), tr("tab.name"), tr("tab.press")); }

    private static final String[] ICONS = {"tab_look", "tab_cane", "tab_order", "tab_world", "tab_name", "tab_press"};
    /** Hmyz, ktorým píše atrament (poradie Order.FEAR až Order.JOY). */
    static final String[] INKS = {"moth_0", "moth_3", "butterfly_1", "butterfly_4"};

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "textures/gui/" + name + ".png"); }

    static void pic(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) { g.blit(art(name), x, y, x + w, y + h, 0, 1, 0, 1); }

    /** Obrázok druhu hmyzu ({@link Order#piece}). */
    private static String insect(int piece) { return (Order.kind(piece) == Order.MOTH ? "moth_" : "butterfly_") + Order.species(piece); }

    private static Component species(int piece) { return Component.translatable("entity.realms_elite." + insect(piece).replace('_', '.')); }

    @Override
    protected Identifier tabIcon(int index) { return art(ICONS[index]); }

    @Override
    protected Component subtitle() { return tr("title"); }

    /** Nové údaje zo servera prekreslia tlačidlá (zvolená podoba, plná palica). */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    @Override
    protected void initTab(int tab) {
        EliteView v = menu.view();
        if (v == null || !v.founder) return;
        switch (tab) {
            case TAB_LOOK ->
                primary(PW, tr(v.astral ? v.magic ? "power.off" : "power.on" : v.magic ? "to_civil" : "to_magic"), () -> send(EliteNetwork.Action.CHANGE, 0)).active = !v.changing;
            case TAB_CANE -> {
                button(Ui.LX0, 176, PW, 16, tr("cane.call"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.CANE, 0));
                primary(PW, tr("cane.release"), () -> send(EliteNetwork.Action.RELEASE, 0)).active = !v.cane.isEmpty();
            }
            case TAB_ORDER -> {
                primary(PW, tr(v.astral ? "astral.leave" : "astral.enter"), () -> send(EliteNetwork.Action.ASTRAL, 0));
                button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(sure && v.manor == 2 ? "manor.sure" : "manor." + v.manor), UiButton.Kind.SECONDARY, () -> {
                    // Zbúranie domu treba potvrdiť druhým klikom.
                    if (v.manor == 2 && !sure) {
                        sure = true;
                        rebuildWidgets();
                    } else send(EliteNetwork.Action.MANOR, 0);
                }).active = v.manor != 1 && !v.astral;
            }
            case TAB_WORLD -> {
                EliteView.Place p = place(v);
                if (p == null) return;
                boolean free = p.kind < 0;
                int half = PW / 2 - 2;
                button(Ui.RX0, 106, half, 16, tr("world.calm"), UiButton.Kind.PRIMARY, () -> send(EliteNetwork.Action.CALM, p.id)).active = free && v.has(Order.BUTTERFLY);
                button(Ui.RX0 + half + 4, 106, half, 16, tr("world.fear"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.FEAR, p.id)).active = free && v.has(Order.MOTH);
                for (int i = 0; i < p.votes.size() && i < 2; i++) {
                    EliteView.Vote t = p.votes.get(i);
                    int y = 152 + i * 34, number = p.id << 10 | t.id & 1023;
                    button(Ui.RX0, y, half, 14, tr("world.vote.yes"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.VOTE_YES, number)).active = v.has(Order.MOTH);
                    button(Ui.RX0 + half + 4, y, half, 14, tr("world.vote.no"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.VOTE_NO, number)).active = v.has(Order.MOTH);
                }
            }
            case TAB_PRESS -> { if (!v.paper.name.isEmpty()) primary(PW, tr("press.plain"), () -> send(EliteNetwork.Action.INK, 0)).active = v.paper.ink >= 0; }
            default -> { }
        }
    }

    private static final int ROWS = 7;

    private static Component named(EliteView.Place p) { return p.name.isEmpty() ? tr("world.unnamed") : Component.literal(p.name); }

    private int picked(EliteView v) {
        for (EliteView.Place p : v.places) if (p.id == pick) return pick;
        return v.places.isEmpty() ? 0 : v.places.getFirst().id;
    }

    private EliteView.Place place(EliteView v) {
        int id = picked(v);
        for (EliteView.Place p : v.places) if (p.id == id) return p;
        return null;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        EliteView v = menu.view();
        if (tab() == TAB_LOOK && v != null && v.founder) {
            int at = portrait(v, (int) event.x() - leftPos, (int) event.y() - topPos);
            if (at >= 0) {
                if (at != (v.astral ? v.spirit : v.look)) send(EliteNetwork.Action.LOOK, v.astral ? Order.SPIRIT + at : at);
                return true;
            }
        }
        if (tab() == TAB_WORLD && v != null) {
            int rx = (int) event.x() - leftPos, ry = (int) event.y() - topPos - (Ui.TOP + 12);
            if (rx >= Ui.LX0 && rx <= Ui.LX1 && ry >= 0 && ry / 20 < Math.min(ROWS, v.places.size()) && ry % 20 < 18) {
                pick = v.places.get(ry / 20).id;
                rebuildWidgets();
                return true;
            }
        }
        if (tab() == TAB_PRESS && v != null && !v.paper.name.isEmpty()) {
            int mx = (int) event.x() - leftPos, my = (int) event.y() - topPos, story = storyAt(v, mx, my), ink = inkAt(mx, my);
            if (story >= 0) {
                headline(story);
                return true;
            }
            if (ink >= 0) {
                ink(ink);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Pre snímanie: zvolí prvé miesto daného druhu a stlačí zásah na zvolené miesto. */
    public void pick(String type) {
        EliteView v = menu.view();
        if (v == null) return;
        for (EliteView.Place p : v.places) if (p.type.equals(type)) {
            pick = p.id;
            rebuildWidgets();
            return;
        }
    }

    public void press(EliteNetwork.Action action) {
        EliteView v = menu.view();
        if (v != null && place(v) != null) send(action, place(v).id);
    }

    @Override
    protected Status status() {
        EliteView v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    private static final Skin S = Skin.ELITE;
    private static final int AKUMA = 0xFFB57BFF, AMOK = 0xFFFF5CC0;

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        EliteView v = menu.view();
        if (v == null) return;
        if (!v.founder) {
            Ui.wrap(g, font, tr("not_founder"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 4);
            return;
        }
        switch (tab) {
            case TAB_LOOK -> look(g, v);
            case TAB_CANE -> cane(g, v);
            case TAB_WORLD -> world(g, v);
            case TAB_NAME -> name(g, v);
            case TAB_PRESS -> press(g, v, v.paper);
            default -> order(g, v);
        }
    }

    /** Postava patrí pod tlačidlá, preto sa kreslí ešte pred nimi. */
    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        EliteView v = menu.view();
        if (v != null && v.founder && tab == TAB_LOOK) figure(g, Order.model(v.astral, v.astral ? v.spirit : v.look), Ui.RX0, Ui.RTOP + 1, Ui.RX1, Ui.ACTION_Y - 5);
    }

    /** Postava v zvolenej magickej podobe, v 3D aj s doplnkami; otáča sa za myšou. */
    private void figure(GuiGraphicsExtractor g, int look, int x0, int y0, int x1, int y1) {
        if (minecraft == null || minecraft.player == null) return;
        // Javisko je sieň siedmich; okolo postavy žiara a svetlo zospodu.
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFFB8A9B4);
        g.fill(x0, y0, x1, y1, 0xFF0B0810);
        pic(g, "stage", x0 + 1, y0 + 1, x1 - x0 - 2, y1 - y0 - 2);
        for (int i = 0; i < 40; i++) g.fill(x0 + 1, y1 - 2 - i, x1 - 1, y1 - 1 - i, (0x50 - i * 2) << 24 | 0x8A3FF0);
        int mid = (x0 + x1) / 2;
        for (int i = 0; i < 5; i++) g.fill(mid - 46 + i * 5, y1 - 13 + i, mid + 46 - i * 5, y1 - 12 + i, 0x907F3CF0);
        Looks.preview = look;
        try {
            int ax = leftPos + x0, ay = topPos + y0, bx = leftPos + x1, by = topPos + y1;
            g.pose().pushMatrix();
            g.pose().translate(-leftPos, -topPos);
            net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, ax + 2, ay + 2, bx - 2, by - 8, 74, 0.0625F, mouseX(), mouseY(), minecraft.player);
            g.pose().popMatrix();
        } finally {
            Looks.preview = -1;
        }
    }

    private static final int CARD_W = PW / 2 - 3, LOOK_W = PW, SPIRIT_W = (PW - 12) / 3, CARD_Y = Ui.TOP + 1, CARD_H = 74;
    private static final String[] LOOKS = {"look_mask"}, SPIRITS = {"look_tien", "look_hvezdar", "look_hmlovina"};

    /** Ktorý portrét je pod bodom okna; −1 = žiadny. V Astráli sú na výber astrálne podoby. */
    private static int portrait(EliteView v, int x, int y) {
        if (y < CARD_Y || y >= CARD_Y + CARD_H) return -1;
        int w = v.astral ? SPIRIT_W : LOOK_W;
        for (int i = 0; i < (v.astral ? Order.SPIRITS : Order.LOOKS); i++) if (x >= Ui.LX0 + i * (w + 6) && x < Ui.LX0 + i * (w + 6) + w) return i;
        return -1;
    }

    private void look(GuiGraphicsExtractor g, EliteView v) {
        int over = portrait(v, mouseX() - leftPos, mouseY() - topPos), w = v.astral ? SPIRIT_W : LOOK_W;
        for (int i = 0; i < (v.astral ? Order.SPIRITS : Order.LOOKS); i++) {
            int x = Ui.LX0 + i * (w + 6);
            boolean on = i == (v.astral ? v.spirit : v.look);
            S.card(g, x, CARD_Y, x + w, CARD_Y + CARD_H, on || i == over);
            // Jediná podoba mimo Astrálu má portrét cez celú šírku, výrez okolo hlavy.
            if (v.astral) pic(g, SPIRITS[i], x + 3, CARD_Y + 3, w - 6, 54);
            else g.blit(art(LOOKS[i]), x + 3, CARD_Y + 3, x + w - 3, CARD_Y + 57, 0, 1, 0.03F, 0.5F);
            if (!on) g.fill(x + 3, CARD_Y + 3, x + w - 3, CARD_Y + 57, i == over ? 0x20000000 : 0x70080410);
            Component n = tr((v.astral ? "spirit." : "look.short.") + i);
            Ui.bold(g, font, n, x + (w - Ui.width(font, n.getString(), Ui.BOLD)) / 2, CARD_Y + 62, w, on ? 0xFFFFFFFF : S.inkSoft());
        }
        int y = CARD_Y + CARD_H + 8;
        Skin.diamond(g, Ui.LX0 + 4, y + 5, 3, v.magic ? AKUMA : 0xFF4A3066, 0xFFFFFFFF);
        Ui.title(g, font, tr(v.astral ? "form.astral" : v.magic ? "form.magic" : "form.civil"), Ui.LX0 + 14, y, PW - 14, v.magic || v.astral ? AKUMA : S.ink());
        Ui.wrap(g, font, tr(v.astral ? "form.astral.text" : v.magic ? "form.magic.text" : "form.civil.text"), Ui.LX0, y + 18, PW, S.ink(), 3);
        // Čo dáva premena; v civile zhasnuté
        for (int i = 0; i < 4; i++) {
            int px = Ui.LX0 + i % 2 * (CARD_W + 6), py = 194 + i / 2 * 19;
            S.card(g, px, py, px + CARD_W, py + 16, v.magic);
            Skin.diamond(g, px + 10, py + 8, 2, v.magic ? AMOK : 0xFF4A3066, 0xFFFFC0E6);
            Ui.text(g, font, tr("power." + i), px + 18, py + 4, CARD_W - 20, v.magic ? 0xFFFFFFFF : S.inkSoft());
        }
    }

    private void cane(GuiGraphicsExtractor g, EliteView v) {
        for (int i = 0; i < v.capacity; i++) {
            int y = Ui.TOP + 1 + i * 40;
            boolean has = i < v.cane.size(), moth = has && Order.kind(v.cane.get(i)) == Order.MOTH;
            S.card(g, Ui.LX0, y, Ui.LX1, y + 36, has);
            // Lôžko v striebre
            g.fill(Ui.LX0 + 6, y + 2, Ui.LX0 + 38, y + 34, has ? 0xFFB8A9B4 : 0xFF4A3F58);
            g.fillGradient(Ui.LX0 + 7, y + 3, Ui.LX0 + 37, y + 33, has ? (moth ? 0xFF2C1260 : 0xFF5A0F48) : 0xFF150E20, 0xFF0B0713);
            if (has) pic(g, insect(v.cane.get(i)), Ui.LX0 + 7, y + 3, 30, 30);
            else Skin.diamond(g, Ui.LX0 + 22, y + 18, 5, 0xFF2A1A40, 0xFF4A3066);
            if (has) {
                Ui.bold(g, font, species(v.cane.get(i)), Ui.LX0 + 44, y + 4, PW - 48, 0xFFFFFFFF);
                Ui.text(g, font, tr(moth ? "moth" : "butterfly"), Ui.LX0 + 44, y + 14, PW - 48, moth ? AKUMA : AMOK);
                Ui.text(g, font, tr("cane.strain", Order.power(v.cane.get(i)), Order.days(v.cane.get(i))), Ui.LX0 + 44, y + 24, PW - 48, S.inkSoft());
            } else {
                Ui.bold(g, font, tr("cane.free"), Ui.LX0 + 44, y + 4, PW - 48, S.inkOff());
                Ui.wrap(g, font, tr("cane.fill"), Ui.LX0 + 44, y + 14, PW - 50, S.inkSoft(), 2);
            }
        }
        pic(g, "cane", Ui.RX0 - 2, Ui.RTOP + 1, 59, 173);
        // Zbierka: 12 druhov, nepremenené len ako tieň
        int cx = Ui.RX0 + 62, mx = mouseX() - leftPos, my = mouseY() - topPos;
        Ui.label(g, font, tr("cane.collection", Integer.bitCount(v.seen), 2 * Order.SPECIES), cx, Ui.RTOP + 2, PW - 62, S.inkSoft());
        Component line = tr("cane.changed", v.changed);
        for (int i = 0; i < 2 * Order.SPECIES; i++) {
            int piece = Order.piece(i < Order.SPECIES ? Order.MOTH : Order.BUTTERFLY, i % Order.SPECIES), x = cx + i % 3 * 38, y = Ui.RTOP + 14 + i / 3 * 34 + (i >= Order.SPECIES ? 3 : 0);
            boolean known = (v.seen >> piece & 1) != 0, over = mx >= x && mx < x + 35 && my >= y && my < y + 33;
            S.card(g, x, y, x + 35, y + 33, over);
            pic(g, insect(piece), x + 3, y + 2, 29, 29);
            if (!known) g.fill(x + 2, y + 2, x + 33, y + 31, 0xC8100A1A);
            if (over) line = known ? species(piece) : tr("cane.unknown", species(piece));
        }
        Ui.wrap(g, font, line, cx, Ui.RTOP + 154, PW - 62, S.ink(), 2);
    }

    private static final int CALM = 0xFFFF5CC0, DREAD = 0xFFB57BFF;

    /** Ukazovateľ z desiatich kryštálov v striebornom lôžku. */
    private void meter(GuiGraphicsExtractor g, int x, int y, int w, int percent, int color) {
        g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xFF75698A);
        g.fill(x, y, x + w, y + 5, 0xFF0E0916);
        int full = Math.max(0, Math.min(w, w * percent / 100));
        g.fill(x, y, x + full, y + 5, color);
        g.fill(x, y, x + full, y + 1, 0x80FFFFFF);
        g.fill(x, y + 4, x + full, y + 5, 0x60000000);
        for (int i = 1; i < 10; i++) g.fill(x + w * i / 10, y, x + w * i / 10 + 1, y + 5, 0xFF0E0916);
    }

    /** Vľavo miesta sveta, vpravo zvolené miesto a čo s ním vie hmyz z palice urobiť. */
    private void world(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("world.places"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        if (v.places.isEmpty()) {
            Ui.wrap(g, font, tr("world.none"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 4);
            return;
        }
        for (int i = 0; i < v.places.size() && i < ROWS; i++) {
            EliteView.Place p = v.places.get(i);
            int y = Ui.TOP + 12 + i * 20;
            boolean on = p.id == picked(v);
            S.card(g, Ui.LX0, y, Ui.LX1, y + 18, on);
            pic(g, "tab_" + p.type, Ui.LX0 + 5, y + 3, 12, 12);
            if (p.kind >= 0) Skin.diamond(g, Ui.LX0 + 18, y + 4, 1, p.kind == Order.MOTH ? DREAD : CALM, 0xFFFFFFFF);
            Ui.bold(g, font, named(p), Ui.LX0 + 23, y + 5, PW - 83, S.ink());
            Ui.textRight(g, font, tr("world.type." + p.type).getString() + " · " + p.people, Ui.LX1 - 5, y + 5, S.inkSoft());
        }
        EliteView.Place p = place(v);
        if (p == null) return;
        S.card(g, Ui.RX1 - 32, Ui.RTOP, Ui.RX1, Ui.RTOP + 32, true);
        pic(g, "tab_" + p.type, Ui.RX1 - 28, Ui.RTOP + 4, 24, 24);
        Ui.label(g, font, tr("world.type." + p.type), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        if (Ui.width(font, named(p).getString()) > PW - 90) Ui.bold(g, font, named(p), Ui.RX0, Ui.RTOP + 14, PW - 38, S.ink());
        else Ui.title(g, font, named(p), Ui.RX0, Ui.RTOP + 11, PW - 38, S.ink());
        Ui.text(g, font, tr("world.people", p.people), Ui.RX0, Ui.RTOP + 28, PW, S.inkSoft());
        int y = Ui.RTOP + 42;
        Ui.text(g, font, tr("world.content"), Ui.RX0, y, 70, S.ink());
        meter(g, Ui.RX0 + 74, y + 2, 70, p.content, CALM);
        Ui.textRight(g, font, p.content + " %", Ui.RX1, y, S.ink());
        Ui.text(g, font, tr("world.dread"), Ui.RX0, y + 12, 70, S.ink());
        meter(g, Ui.RX0 + 74, y + 14, 70, p.fear, DREAD);
        Ui.textRight(g, font, p.fear + " %", Ui.RX1, y + 12, S.ink());
        Ui.text(g, font, p.kind < 0 ? tr("world.free") : tr(p.kind == Order.MOTH ? "world.held.fear" : "world.held.calm", p.days), Ui.RX0, 92, PW, p.kind < 0 ? S.inkSoft() : p.kind == Order.MOTH ? DREAD : CALM);
        if (p.votes.isEmpty()) {
            Ui.wrap(g, font, tr(p.type.equals("state") ? "world.no_votes" : "world.how." + p.type), Ui.RX0, 128, PW, S.inkSoft(), 5);
            return;
        }
        Ui.label(g, font, tr("world.votes"), Ui.RX0, 128, PW, S.inkSoft());
        for (int i = 0; i < p.votes.size() && i < 2; i++) {
            EliteView.Vote t = p.votes.get(i);
            int ty = 140 + i * 34;
            Ui.bold(g, font, tr("motion." + t.kind), Ui.RX0, ty, 86, S.ink());
            Ui.textRight(g, font, tr("world.vote.odds", t.yes, t.needed).getString(), Ui.RX1, ty, t.yes >= t.needed ? CALM : S.inkSoft());
            if (t.sway != 0) Skin.diamond(g, Ui.RX0 + 92, ty + 4, 2, DREAD, 0xFFFFFFFF);
        }
    }

    /** Výsadné meno: čo zakladateľovi vo svete peňazí nikto nevezme. */
    private void name(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("name.houses"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        if (v.firms.isEmpty()) Ui.wrap(g, font, tr("name.none"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 5);
        for (int i = 0; i < v.firms.size() && i < 7; i++) {
            EliteView.Firm f = v.firms.get(i);
            int y = Ui.TOP + 12 + i * 20;
            S.card(g, Ui.LX0, y, Ui.LX1, y + 18, f.finance);
            if (f.finance) pic(g, "tab_name", Ui.LX0 + 5, y + 3, 12, 12);
            else Skin.diamond(g, Ui.LX0 + 11, y + 9, 2, 0xFF4A3066, 0xFFFFFFFF);
            String type = Component.translatable("realms_economy.company.type." + f.type).getString();
            Ui.bold(g, font, Component.literal(f.name), Ui.LX0 + 23, y + 5, PW - 35 - Ui.width(font, type), S.ink());
            Ui.textRight(g, font, type, Ui.LX1 - 5, y + 5, f.finance ? AKUMA : S.inkSoft());
        }
        Ui.label(g, font, tr("name.what"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        for (int i = 0; i < 4; i++) {
            int y = Ui.RTOP + 13 + i * 40;
            S.card(g, Ui.RX0, y, Ui.RX1, y + 37, i < 3);
            String big = tr("name.big." + i).getString();
            Ui.title(g, font, Component.literal(big), Ui.RX0 + 28 - Ui.width(font, big, Ui.TITLE) / 2, y + 12, 54, i < 3 ? AMOK : AKUMA);
            g.fill(Ui.RX0 + 56, y + 5, Ui.RX0 + 57, y + 32, 0x60CDB4F5);
            Ui.bold(g, font, tr("name.head." + i), Ui.RX0 + 62, y + 4, PW - 66, 0xFFFFFFFF);
            Ui.wrap(g, font, tr("name.what." + i), Ui.RX0 + 62, y + 14, PW - 66, S.ink(), 2);
        }
        Ui.wrap(g, font, tr("name.what.4"), Ui.RX0, Ui.RTOP + 176, PW, S.inkSoft(), 3);
    }

    // ------------------------------------------------------------------ EliNews

    private static final int STORY_Y = Ui.TOP + 12, STORY_H = 18, INK_Y = STORY_Y + 5 * STORY_H + 14, INK_H = 31;

    private static int storyAt(EliteView v, int x, int y) {
        return x < Ui.LX0 || x >= Ui.LX1 || y < STORY_Y || (y - STORY_Y) / STORY_H >= v.paper.stories.size() || (y - STORY_Y) % STORY_H >= STORY_H - 2 ? -1 : (y - STORY_Y) / STORY_H;
    }

    private static int inkAt(int x, int y) {
        for (int i = 0; i < Order.INKS; i++) {
            int x0 = Ui.LX0 + i % 2 * (CARD_W + 6), y0 = INK_Y + i / 2 * (INK_H + 2);
            if (x >= x0 && x < x0 + CARD_W && y >= y0 && y < y0 + INK_H) return i;
        }
        return -1;
    }

    /** Vyberie titulku ďalšieho čísla (aj pre snímanie). */
    public void headline(int i) { send(EliteNetwork.Action.HEADLINE, (int) menu.view().paper.stories.get(i).id); }

    /** Zvolí atrament; ten istý klik ho zruší. */
    public void ink(int i) { send(EliteNetwork.Action.INK, menu.view().paper.ink == i ? 0 : i + 1); }

    private static int inkColor(int ink) { return ink < 0 ? S.ink() : ink < Order.CALM ? DREAD : CALM; }

    /** Vľavo titulka a pocit ďalšieho čísla, vpravo prevaha nad ostatnými novinami a zisk. */
    private void press(GuiGraphicsExtractor g, EliteView v, EliteView.Paper p) {
        if (p.name.isEmpty()) {
            Ui.wrap(g, font, tr("press.start"), Ui.LX0, Ui.TOP, PW, S.ink(), 5);
            for (int i = 0; i < 3; i++) {
                int y = Ui.TOP + 62 + i * 36;
                boolean done = i == 0 && p.firm;
                S.card(g, Ui.LX0, y, Ui.LX1, y + 33, done || i == (p.firm ? 1 : 0));
                Skin.diamond(g, Ui.LX0 + 12, y + 16, 4, done ? AMOK : 0xFF4A3066, 0xFFFFFFFF);
                Ui.wrap(g, font, tr("press.start." + i), Ui.LX0 + 24, y + 6, PW - 30, done ? S.inkSoft() : S.ink(), 2);
            }
            S.card(g, Ui.RX0, Ui.RTOP + 12, Ui.RX1, Ui.RTOP + 112, true);
            pic(g, INKS[0], Ui.RX0 + 48, Ui.RTOP + 22, 80, 80);
            Ui.wrap(g, font, tr("press.start.why"), Ui.RX0, Ui.RTOP + 120, PW, S.ink(), 6);
            return;
        }
        int mx = mouseX() - leftPos, my = mouseY() - topPos, over = storyAt(v, mx, my), overInk = inkAt(mx, my);
        Ui.label(g, font, tr(p.days <= 1 ? "press.next" : "press.next.in", p.no, p.days), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < p.stories.size(); i++) {
            sk.realms.economy.power.PressBook.Story s = p.stories.get(i);
            int y = STORY_Y + i * STORY_H;
            boolean on = s.id == p.headline;
            S.card(g, Ui.LX0, y, Ui.LX1, y + STORY_H - 2, on || i == over);
            Skin.diamond(g, Ui.LX0 + 9, y + 8, on ? 3 : 1, on ? AMOK : 0xFF4A3066, 0xFFFFFFFF);
            Ui.text(g, font, sk.realms.economy.world.PowerText.story(s, "title"), Ui.LX0 + 18, y + 4, PW - 23, on ? 0xFFFFFFFF : S.ink());
        }
        Ui.label(g, font, tr("press.feel"), Ui.LX0, INK_Y - 11, PW, S.inkSoft());
        for (int i = 0; i < Order.INKS; i++) {
            int x = Ui.LX0 + i % 2 * (CARD_W + 6), y = INK_Y + i / 2 * (INK_H + 2);
            boolean on = i == p.ink;
            S.card(g, x, y, x + CARD_W, y + INK_H, on || i == overInk);
            pic(g, INKS[i], x + 3, y + 3, 25, 25);
            if (!on && i != overInk) g.fill(x + 3, y + 3, x + 28, y + 28, 0x60080410);
            Ui.bold(g, font, Component.translatable("realms_elite.press.ink." + i), x + 31, y + 11, CARD_W - 33, on ? 0xFFFFFFFF : inkColor(i));
        }

        Ui.label(g, font, tr("press.read"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        share(g, Ui.RTOP + 12, Component.literal(p.name), p.reach, AMOK, true);
        share(g, Ui.RTOP + 42, p.rival.isEmpty() ? Component.translatable("realms_economy.press.city_paper") : Component.literal(p.rival), p.rivalReach, 0xFF8A7C8C, false);
        String[] big = {sk.realms.economy.client.CounterScreen.money(p.profit), Integer.toString(p.copies), p.trust + " %"};
        int w = (PW - 8) / 3;
        for (int i = 0; i < 3; i++) {
            int x = Ui.RX0 + i * (w + 4), y = Ui.RTOP + 68;
            S.card(g, x, y, x + w, y + 32, i == 0);
            Ui.bold(g, font, Component.literal(big[i]), x + (w - Math.min(w - 4, Ui.width(font, big[i], Ui.BOLD))) / 2, y + 6, w - 4, i == 0 ? AMOK : 0xFFFFFFFF);
            String l = tr("press.num." + i).getString();
            Ui.text(g, font, l, x + (w - Math.min(w - 4, Ui.width(font, l))) / 2, y + 19, w - 4, S.inkSoft());
        }
        int show = overInk >= 0 ? overInk : p.ink, y = Ui.RTOP + 108;
        Ui.title(g, font, Component.translatable("realms_elite.press.ink." + show), Ui.RX0, y, PW, inkColor(show));
        Ui.wrap(g, font, Component.translatable("realms_elite.press.ink." + show + ".text"), Ui.RX0, y + 16, PW, S.ink(), 3);
        if (p.inked >= 0) Ui.text(g, font, tr("press.felt", Component.translatable("realms_elite.press.ink." + p.inked), p.people), Ui.RX0, Ui.ACTION_Y - 13, PW, inkColor(p.inked));
    }

    private void share(GuiGraphicsExtractor g, int y, Component name, int percent, int color, boolean mine) {
        Ui.bold(g, font, name, Ui.RX0, y, PW - 40, mine ? 0xFFFFFFFF : S.inkSoft());
        Ui.boldRight(g, font, percent + " %", Ui.RX1, y, mine ? color : S.inkSoft());
        meter(g, Ui.RX0 + 1, y + 13, PW - 2, percent, color);
    }

    /** Vľavo zoznam kresiel, vpravo stôl siedmich zhora s kreslami vo vrcholoch. */
    private void order(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("order.seats"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        g.fill(Ui.RX0 - 1, Ui.RTOP, Ui.RX1 + 1, Ui.RTOP + 152, 0xFF75698A);
        pic(g, "table", Ui.RX0, Ui.RTOP + 1, 176, 150);
        for (int i = 0; i < v.seats.size() && i < ROMAN.length; i++) {
            int y = Ui.TOP + 12 + i * 18;
            boolean taken = !v.seats.get(i).isEmpty();
            S.card(g, Ui.LX0, y, Ui.LX1, y + 16, taken);
            Ui.bold(g, font, Component.literal(ROMAN[i]), Ui.LX0 + 8, y + 4, 22, taken ? AMOK : S.inkOff());
            Ui.text(g, font, taken ? (i == 0 ? tr("order.founder", v.seats.get(i)) : Component.literal(v.seats.get(i))) : tr("order.free"), Ui.LX0 + 30, y + 4, PW - 35, taken ? S.ink() : S.inkOff());
            double at = i * 2 * Math.PI / 7;
            int cx = Ui.RX0 + 88 + (int) Math.round(Math.sin(at) * 70), cy = Ui.RTOP + 82 - (int) Math.round(Math.cos(at) * 65), r = i == 0 ? 14 : 9;
            g.fill(cx - r, cy - r, cx + r, cy + r, taken ? 0xFFEFE4E4 : 0xFF8A7C8C);
            g.fill(cx - r + 1, cy - r + 1, cx + r - 1, cy + r - 1, taken ? 0xFF3F128C : 0xFF130E1A);
            // Tvár zakladateľa z portrétu zvolenej podoby
            if (i == 0 && taken) g.blit(art(LOOKS[v.look]), cx - r + 1, cy - r + 1, cx + r - 1, cy + r - 1, 0.31F, 0.69F, 0.02F, 0.59F);
            else Ui.bold(g, font, Component.literal(ROMAN[i]), cx - Ui.width(font, ROMAN[i], Ui.BOLD) / 2, cy - 4, 20, taken ? 0xFFFFFFFF : S.inkOff());
        }
        Ui.wrap(g, font, tr("order.about.0"), Ui.RX0, Ui.RTOP + 154, PW, S.ink(), 2);
    }
}

package sk.realms.religion.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton.Kind;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.church.ChurchMenu.Action;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Church;
import sk.realms.religion.net.CultNetwork;

/** Okno katolíckej cirkvi: kto v nej stojí, farnosť (dary a kázne), hlasy v štáte a spovede. */
public class ChurchScreen extends FramedScreen<ChurchMenu> {
    public static final int TAB_CHURCH = 0, TAB_PARISH = 1, TAB_VOTES = 2, TAB_SINS = 3;
    private static final Skin S = Skin.OATH;
    private static final int PW = Ui.PAGE_W, ROW = 27, WHO = 25;
    private static final String[] RANK = {"pope", "cardinal", "bishop", "priest"};
    private static final int[] BODY = {Cleric.POPE, Cleric.CARDINAL, Cleric.BISHOP, Cleric.PRIEST};
    private final Cleric[] portraits = new Cleric[4];
    private ChurchMenu.View shown;
    private int rank = 2, sin;

    public ChurchScreen(ChurchMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("realms_religion.church." + key, args); }

    private void send(Action a, int number) { ClientPacketDistributor.sendToServer(new CultNetwork.ChurchRequest(menu.containerId, a.ordinal(), number)); }

    /** Zvolí hodnosť alebo spoveď (aj pre snímky). */
    public void pick(int row) {
        if (tab() == TAB_SINS) sin = row;
        else rank = row;
        rebuildWidgets();
    }

    @Override protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override protected List<Component> tabs() { return List.of(tr("tab.church"), tr("tab.parish"), tr("tab.votes"), tr("tab.sins")); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    private static String euro(long v) { return String.format(java.util.Locale.ROOT, "%,d €", v).replace(',', ' '); }

    @Override
    protected void initTab(int tab) {
        ChurchMenu.View v = menu.view();
        if (v == null || v.towns.isEmpty()) return;
        // Mesto sa prepína jedným tlačidlom; pri jedinom meste netreba.
        if (tab != TAB_CHURCH && v.towns.size() > 1) button(Ui.LX1 - 84, Ui.TOP - 4, 84, 13, tr("town.next"), Kind.SECONDARY, () -> send(Action.TOWN, v.town + 1));
        switch (tab) {
            case TAB_CHURCH -> {
                if (v.cult && v.held) for (int i = 0; i < 3; i++) {
                    int n = i;
                    button(Ui.LX0 + i * 59, 182, 58, 15, tr("stance." + Church.Stance.of(i).key()), Kind.SECONDARY, () -> send(Action.CONCLAVE, n)).active = v.conclaveWait == 0 && v.balance >= v.conclave;
                }
            }
            case TAB_PARISH -> {
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    button(Ui.LX0 + i * 59, 116, 58, 15, Component.literal(euro(v.gifts[i])), Kind.SECONDARY, () -> send(Action.DONATE, n)).active = v.balance >= v.gifts[i];
                }
                boolean paid = v.cult && v.held || v.favour >= v.sermon;
                button(Ui.RX0, Ui.RTOP + 40, PW, 16, tr("praise"), Kind.SECONDARY, () -> send(Action.PRAISE, 0)).active = v.sermonWait == 0 && paid;
                button(Ui.RX0, Ui.RTOP + 60, PW, 16, tr("peace"), Kind.SECONDARY, () -> send(Action.PEACE, 0)).active = v.sermonWait == 0 && paid;
                if (v.head && !v.recognised) button(Ui.RX0, Ui.RTOP + 96, PW, 16, tr("recognise", euro(v.recognition)), Kind.SECONDARY, () -> send(Action.RECOGNISE, 0)).active = v.favour >= v.recognition;
                if (v.cult && !v.held) primary(PW, tr("take", euro(v.take)), () -> send(Action.TAKE, 0)).active = v.balance >= v.take;
            }
            case TAB_VOTES -> {
                boolean paid = v.cult && v.held || v.favour >= v.vote;
                for (int i = 0; i < v.motions.size(); i++) {
                    ChurchMenu.Motion m = v.motions.get(i);
                    int y = Ui.TOP + 12 + i * ROW + 10;
                    button(Ui.RX1 - 104, y, 50, 13, tr("yes"), Kind.SECONDARY, () -> send(Action.YES, m.id)).active = !m.done && paid;
                    button(Ui.RX1 - 52, y, 50, 13, tr("no"), Kind.DANGER, () -> send(Action.NO, m.id)).active = !m.done && paid;
                }
            }
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        ChurchMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        if (v != null && x >= Ui.LX0 && x < Ui.LX1) {
            int n = tab() == TAB_CHURCH ? 4 : tab() == TAB_SINS ? v.sins.size() : 0, h = tab() == TAB_CHURCH ? WHO : 17;
            int i = (int) Math.floor((y - Ui.TOP - 12) / h);
            if (i >= 0 && i < n) {
                pick(i);
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    protected @Nullable Status status() {
        ChurchMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    private static String person(ChurchMenu.View v, int rank) { return switch (rank) { case 0 -> v.pope; case 1 -> v.cardinal; case 2 -> v.bishop; default -> v.priest; }; }

    private Component name(ChurchMenu.View v, int i) {
        String n = person(v, i);
        return n.isEmpty() ? tr("vacant") : i == 3 ? sk.realms.economy.mind.Folk.name(n) : i == 0 ? tr("holy", n) : Component.literal(n);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        ChurchMenu.View v = menu.view();
        if (v == null || v.towns.isEmpty()) return;
        if (tab == TAB_CHURCH) {
            for (int i = 0; i < 4; i++) S.card(g, Ui.LX0, Ui.TOP + 12 + i * WHO, Ui.LX1, Ui.TOP + 12 + i * WHO + WHO - 2, i == rank);
            figure(g, rank, Ui.RX0, Ui.RTOP - 4, Ui.RX1, 128);
        } else if (tab == TAB_VOTES) {
            for (int i = 0; i < v.motions.size(); i++) S.card(g, Ui.RX0, Ui.TOP + 12 + i * ROW, Ui.RX1, Ui.TOP + 12 + i * ROW + ROW - 2, false);
        } else if (tab == TAB_SINS && !v.sins.isEmpty()) {
            int at = Math.min(sin, v.sins.size() - 1);
            S.card(g, Ui.LX0, Ui.TOP + 12 + at * 17, Ui.LX1, Ui.TOP + 12 + at * 17 + 16, true);
        }
    }

    /** Duchovný v 3D, otáča sa za myšou. */
    private void figure(GuiGraphicsExtractor g, int i, int x0, int y0, int x1, int y1) {
        if (minecraft == null || minecraft.level == null || menu.view() == null) return;
        if (portraits[i] == null) {
            Cleric c = CultContent.CLERIC.get().create(minecraft.level, EntitySpawnReason.EVENT);
            if (c == null) return;
            c.rank(BODY[i]);
            c.setUUID(Church.clergy(i == 0 ? "pope:0" : i == 1 ? "cardinal" : "portrait:" + i));
            portraits[i] = c;
        }
        g.pose().pushMatrix();
        g.pose().translate(-leftPos, -topPos);
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, leftPos + x0, topPos + y0, leftPos + x1, topPos + y1, 46, 0.0625F, mouseX(), mouseY(), portraits[i]);
        g.pose().popMatrix();
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        ChurchMenu.View v = menu.view();
        if (v == null || v.towns.isEmpty()) return;
        String town = v.towns.get(Math.min(v.town, v.towns.size() - 1)).name;
        switch (tab) {
            case TAB_CHURCH -> {
                Ui.label(g, font, tr("who"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
                for (int i = 0; i < 4; i++) {
                    int y = Ui.TOP + 12 + i * WHO;
                    Ui.bold(g, font, name(v, i), Ui.LX0 + 6, y + 2, PW - 12, S.ink());
                    Ui.text(g, font, i < 2 ? tr("rank." + RANK[i]) : tr("rank." + RANK[i] + ".at", town), Ui.LX0 + 6, y + 12, PW - 12, S.accent());
                }
                Ui.wrap(g, font, tr("rank." + RANK[rank] + ".text"), Ui.RX0, 131, PW, S.ink(), 3);
                Ui.wrap(g, font, tr("stance." + v.stance + ".text", v.pope_left), Ui.RX0, 163, PW, S.inkSoft(), 3);
                if (v.cult && v.held) Ui.label(g, font, tr("conclave", euro(v.conclave)), Ui.LX0, 170, PW, S.inkSoft());
            }
            case TAB_PARISH -> {
                Ui.bold(g, font, Component.literal(town), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                Ui.text(g, font, tr("priest", sk.realms.economy.mind.Folk.name(v.priest)), Ui.LX0, Ui.TOP + 12, PW, S.inkSoft());
                Ui.wrap(g, font, tr("favour", euro(v.favour)), Ui.LX0, 80, PW, S.accent(), 1);
                Ui.wrap(g, font, tr("favour.text"), Ui.LX0, 92, PW, S.inkSoft(), 2);
                Ui.wrap(g, font, tr("charity." + (v.stance.equals("mercy") ? "all" : "half")), Ui.LX0, 138, PW, S.inkSoft(), 4);
                Ui.label(g, font, tr("sermon"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                Ui.wrap(g, font, v.sermonWait > 0 ? tr("sermon.wait", v.sermonWait) : v.cult && v.held ? tr("sermon.free") : tr("sermon.price", euro(v.sermon)), Ui.RX0, Ui.RTOP + 12, PW, S.ink(), 2);
                if (v.held) Ui.wrap(g, font, tr("held"), Ui.RX0, Ui.RTOP + 120, PW, S.accent(), 3);
                else if (v.recognised) Ui.wrap(g, font, tr("recognised"), Ui.RX0, Ui.RTOP + 96, PW, S.accent(), 3);
            }
            case TAB_VOTES -> {
                Ui.bold(g, font, v.state.isEmpty() ? Component.literal(town) : Component.literal(v.state), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                Ui.wrap(g, font, v.state.isEmpty() ? tr("votes.nostate") : tr("votes.text", v.cult && v.held ? tr("free") : Component.literal(euro(v.vote))), Ui.LX0, Ui.TOP + 14, PW, S.ink(), 8);
                if (!v.state.isEmpty() && v.motions.isEmpty()) Ui.wrap(g, font, tr("votes.none"), Ui.RX0, Ui.RTOP + 12, PW, S.inkSoft(), 4);
                for (int i = 0; i < v.motions.size(); i++) {
                    ChurchMenu.Motion m = v.motions.get(i);
                    int y = Ui.TOP + 12 + i * ROW;
                    Ui.bold(g, font, m.law.isEmpty() ? tr("motion." + m.kind) : Component.translatable("realms_governance.law." + m.law), Ui.RX0 + 5, y + 3, 100, S.ink());
                    Ui.text(g, font, m.done ? tr("votes.done") : tr("votes.line", m.yes), Ui.RX0 + 5, y + 13, PW - 112, S.inkSoft());
                }
            }
            default -> {
                Ui.label(g, font, tr("sins.count", v.known), Ui.LX0, Ui.TOP, PW - 88, S.inkSoft());
                if (v.sins.isEmpty()) {
                    Ui.wrap(g, font, tr(v.cult && v.held ? "sins.empty" : v.founder ? "sins.cult" : "sins.sealed"), Ui.LX0, Ui.TOP + 14, PW, S.ink(), 8);
                    return;
                }
                for (int i = 0; i < v.sins.size(); i++) Ui.text(g, font, sk.realms.economy.mind.Folk.name(v.sins.get(i).name), Ui.LX0 + 6, Ui.TOP + 16 + i * 17, PW - 12, S.ink());
                ChurchMenu.Sin s = v.sins.get(Math.min(sin, v.sins.size() - 1));
                Ui.bold(g, font, sk.realms.economy.mind.Folk.name(s.name), Ui.RX0, Ui.RTOP, PW, S.ink());
                int y = Ui.RTOP + 20;
                y = fact(g, y, tr("sins.feels"), Component.translatable(s.emotion));
                y = fact(g, y, tr("sins.wealth"), Component.literal(s.wealth + " %"));
                fact(g, y, tr("sins.deed"), Component.translatable(s.deed, s.who));
            }
        }
    }

    private int fact(GuiGraphicsExtractor g, int y, Component what, Component value) {
        Ui.label(g, font, what, Ui.RX0, y, PW, S.inkSoft());
        return y + 11 + Ui.wrap(g, font, value, Ui.RX0, y + 11, PW, S.ink(), 3) + 5;
    }
}

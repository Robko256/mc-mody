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
import sk.realms.religion.core.Grain;
import sk.realms.religion.net.CultNetwork;

/** Okno katolíckej cirkvi: kto v nej stojí, farnosť (dary a kázne), hlasy v štáte a konkláve. */
public class ChurchScreen extends FramedScreen<ChurchMenu> {
    public static final int TAB_CHURCH = 0, TAB_PARISH = 1, TAB_VOTES = 2, TAB_CONCLAVE = 3, TAB_RITES = 4, TAB_ORDERS = 5, TAB_POST = 6;
    private static final Skin S = Skin.OATH;
    private static final int PW = Ui.PAGE_W, ROW = 27, WHO = 23, CANDIDATE = 13, GRAIN = 19;
    private static final String[] RANK = {"pope", "cardinal", "archbishop", "bishop", "priest", "seminarian"};
    private static final int[] BODY = {Cleric.POPE, Cleric.CARDINAL, Cleric.ARCHBISHOP, Cleric.BISHOP, Cleric.PRIEST, Cleric.SEMINARIAN};
    private final Cleric[] portraits = new Cleric[BODY.length];
    private ChurchMenu.View shown;
    private int rank = 3, candidate, grain;
    private boolean grains;

    /** Ukáže sedem zrniek (aj pre snímky). */
    public void grains(int row) {
        grains = true;
        grain = row;
        rebuildWidgets();
    }

    public ChurchScreen(ChurchMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("realms_religion.church." + key, args); }

    private void send(Action a, int number) { ClientPacketDistributor.sendToServer(new CultNetwork.ChurchRequest(menu.containerId, a.ordinal(), number)); }

    /** Zvolí hodnosť alebo kandidáta (aj pre snímky). */
    public void pick(int row) {
        if (tab() == TAB_CONCLAVE) candidate = row;
        else rank = row;
        rebuildWidgets();
    }

    @Override protected Skin skin() { return S; }

    @Override protected int maxTabs() { return TAB_POST + 1; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override protected List<Component> tabs() { return List.of(tr("tab.church"), tr("tab.parish"), tr("tab.votes"), tr(menu.view() != null && menu.view().conclave ? "tab.conclave" : "tab.estate"), tr("tab.rites"), tr("tab.orders"), tr("tab.post")); }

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
                if (!v.founder) return;
                int have = 0;
                for (boolean b : v.grains) if (b) have++;
                button(Ui.RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, grains ? tr("grains.back") : tr("grains.open", have), Kind.SECONDARY, () -> {
                    grains = !grains;
                    rebuildWidgets();
                });
                if (grains) button(Ui.RX0, Ui.ACTION_Y - Ui.ACTION_H - 4, PW, Ui.ACTION_H, tr(v.grains[grain] ? "grains.mine" : "grains.take"), Kind.PRIMARY, () -> send(Action.GRAIN, grain)).active = v.ready[grain];
            }
            case TAB_CONCLAVE -> {
                if (v.conclave && v.founder && !v.candidates.isEmpty())
                    button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("push"), Kind.PRIMARY, () -> send(Action.PUSH, Math.min(candidate, v.candidates.size() - 1))).active = v.canPush;
            }
            case TAB_PARISH -> {
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    button(Ui.LX0 + i * 59, 116, 58, 15, Component.literal(euro(v.gifts[i])), Kind.SECONDARY, () -> send(Action.DONATE, n)).active = v.balance >= v.gifts[i];
                }
                boolean paid = v.favour >= v.sermon;
                button(Ui.RX0, Ui.RTOP + 40, PW, 16, tr("praise"), Kind.SECONDARY, () -> send(Action.PRAISE, 0)).active = v.sermonWait == 0 && paid;
                button(Ui.RX0, Ui.RTOP + 60, PW, 16, tr("peace"), Kind.SECONDARY, () -> send(Action.PEACE, 0)).active = v.sermonWait == 0 && paid;
                if (v.cursed) button(Ui.RX0, Ui.RTOP + 96, PW, 16, tr("penance", euro(v.recognition)), Kind.PRIMARY, () -> send(Action.PENANCE, 0)).active = v.balance >= v.recognition;
                else if (v.head && !v.recognised) button(Ui.RX0, Ui.RTOP + 96, PW, 16, tr("recognise", euro(v.recognition)), Kind.SECONDARY, () -> send(Action.RECOGNISE, 0)).active = v.favour >= v.recognition;
            }
            case TAB_RITES -> button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("supply"), Kind.PRIMARY, () -> send(Action.SUPPLY, 0)).active = v.supplyIn == 0 && !v.cursed;
            case TAB_VOTES -> {
                boolean paid = v.favour >= v.vote;
                if (v.head && v.recognised && !v.concordat) button(Ui.LX0, 112, PW, 15, tr("concordat"), Kind.SECONDARY, () -> send(Action.CONCORDAT, 0));
                for (int i = 0; i < v.runners.size(); i++) {
                    ChurchMenu.Runner r = v.runners.get(i);
                    button(Ui.LX0, 144 + i * 17, PW, 15, tr("endorse", sk.realms.economy.mind.Folk.name(r.name)), Kind.SECONDARY, () -> send(Action.ENDORSE, r.party)).active = !v.endorsed && paid;
                }
                for (int i = 0; i < v.motions.size(); i++) {
                    ChurchMenu.Motion m = v.motions.get(i);
                    int y = Ui.TOP + 12 + i * ROW + 10;
                    button(Ui.RX1 - 104, y, 50, 13, tr("yes"), Kind.SECONDARY, () -> send(Action.YES, m.id)).active = !m.done && paid;
                    button(Ui.RX1 - 52, y, 50, 13, tr("no"), Kind.DANGER, () -> send(Action.NO, m.id)).active = !m.done && paid;
                }
            }
            case TAB_POST -> {
                if (!v.founder) return;
                button(Ui.RX0, Ui.RTOP + 112, 88, 15, tr("post.spread"), Kind.SECONDARY, () -> send(Action.SPREAD, 0)).active = v.scandals.stream().anyMatch(x -> !x.open);
                button(Ui.RX0 + 92, Ui.RTOP + 112, PW - 92, 15, tr("post.invent"), Kind.SECONDARY, () -> send(Action.INVENT, 0));
                button(Ui.RX0, Ui.RTOP + 130, 88, 15, tr("post.buy"), Kind.SECONDARY, () -> send(Action.BUY, 0)).active = !v.bought && v.balance >= v.printer;
                button(Ui.RX0 + 92, Ui.RTOP + 130, PW - 92, 15, tr("post.plant"), Kind.SECONDARY, () -> send(Action.PLANT, 0)).active = !v.planted && v.balance >= v.printer;
            }
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        ChurchMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        if (v != null && tab() == TAB_CONCLAVE && x >= Ui.RX0 && x < Ui.RX1) {
            int i = (int) Math.floor((y - Ui.TOP - 12) / CANDIDATE);
            if (i >= 0 && i < v.candidates.size()) {
                pick(i);
                return true;
            }
        }
        if (v != null && x >= Ui.LX0 && x < Ui.LX1) {
            // Zoznam hodností je vľavo, kandidáti vpravo.
            int n = tab() == TAB_CHURCH ? RANK.length : 0, h = WHO;
            int i = (int) Math.floor((y - Ui.TOP - 12) / h);
            if (tab() == TAB_CHURCH && grains) {
                int at = (int) Math.floor((y - Ui.TOP - 12) / GRAIN);
                if (at >= 0 && at < v.grains.length) {
                    grains(at);
                    return true;
                }
            } else if (i >= 0 && i < n) {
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

    private static String person(ChurchMenu.View v, int rank) {
        return switch (rank) { case 0 -> v.pope; case 1 -> v.cardinal; case 2 -> v.archbishop; case 3 -> v.bishop; case 4 -> v.priest; default -> v.seminarian; };
    }

    private Component name(ChurchMenu.View v, int i) {
        String n = person(v, i);
        if (n.isEmpty()) return tr(i == 0 ? "sede" : i == 2 && v.state.isEmpty() ? "nostate" : "vacant");
        return i == 0 ? tr("holy", n) : sk.realms.economy.mind.Folk.name(n);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        ChurchMenu.View v = menu.view();
        if (v == null || v.towns.isEmpty()) return;
        if (tab == TAB_CHURCH && grains) {
            for (int i = 0; i < v.grains.length; i++) S.card(g, Ui.LX0, Ui.TOP + 12 + i * GRAIN, Ui.LX1, Ui.TOP + 12 + i * GRAIN + GRAIN - 1, i == grain);
        } else if (tab == TAB_CHURCH) {
            for (int i = 0; i < RANK.length; i++) S.card(g, Ui.LX0, Ui.TOP + 12 + i * WHO, Ui.LX1, Ui.TOP + 12 + i * WHO + WHO - 1, i == rank);
            figure(g, rank, Ui.RX0, Ui.RTOP - 4, Ui.RX1, 128);
        } else if (tab == TAB_VOTES) {
            for (int i = 0; i < v.motions.size(); i++) S.card(g, Ui.RX0, Ui.TOP + 12 + i * ROW, Ui.RX1, Ui.TOP + 12 + i * ROW + ROW - 2, false);
        } else if (tab == TAB_CONCLAVE && !v.candidates.isEmpty()) {
            int at = Math.min(candidate, v.candidates.size() - 1);
            S.card(g, Ui.RX0, Ui.TOP + 12 + at * CANDIDATE, Ui.RX1, Ui.TOP + 12 + at * CANDIDATE + CANDIDATE - 1, true);
        }
    }

    private void drawGrains(GuiGraphicsExtractor g, ChurchMenu.View v) {
        Ui.label(g, font, tr("grains.title"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < v.grains.length; i++) {
            int y = Ui.TOP + 12 + i * GRAIN + 5;
            Ui.text(g, font, tr("grain." + Grain.values()[i].key()), Ui.LX0 + 6, y, PW - 50, S.ink());
            if (v.grains[i] || v.ready[i]) Ui.text(g, font, tr(v.grains[i] ? "grains.have" : "grains.now"), Ui.LX1 - 42, y, 40, S.accent());
        }
        String key = "grain." + Grain.values()[grain].key();
        Ui.bold(g, font, tr(key), Ui.RX0, Ui.RTOP, PW, S.ink());
        Ui.wrap(g, font, tr(key + ".where"), Ui.RX0, Ui.RTOP + 14, PW, S.accent(), 3);
        Ui.wrap(g, font, tr(key + ".how"), Ui.RX0, Ui.RTOP + 48, PW, S.ink(), 5);
    }

    /** Duchovný v 3D, otáča sa za myšou. */
    private void figure(GuiGraphicsExtractor g, int i, int x0, int y0, int x1, int y1) {
        if (minecraft == null || minecraft.level == null || menu.view() == null) return;
        if (portraits[i] == null) {
            Cleric c = CultContent.CLERIC.get().create(minecraft.level, EntitySpawnReason.EVENT);
            if (c == null) return;
            c.rank(BODY[i]);
            c.setUUID(Church.body("portrait:" + i));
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
                if (grains) {
                    drawGrains(g, v);
                    return;
                }
                Ui.label(g, font, tr("who"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
                for (int i = 0; i < RANK.length; i++) {
                    int y = Ui.TOP + 12 + i * WHO;
                    Ui.bold(g, font, name(v, i), Ui.LX0 + 6, y + 2, PW - 12, S.ink());
                    Ui.text(g, font, i < 2 ? tr("rank." + RANK[i]) : tr("rank." + RANK[i] + ".at", i == 2 && !v.state.isEmpty() ? v.state : town), Ui.LX0 + 6, y + 12, PW - 12, S.accent());
                }
                Ui.wrap(g, font, tr("rank." + RANK[rank] + ".text"), Ui.RX0, 131, PW, S.ink(), 3);
                Ui.wrap(g, font, v.conclave ? tr("conclave.on") : tr("gift", tr("program." + v.program), v.believers, v.gift), Ui.RX0, 163, PW, S.inkSoft(), 3);
                if (v.founder && v.suspicion > 0) Ui.wrap(g, font, tr("suspicion", v.suspicion), Ui.LX0, Ui.TOP + 14 + RANK.length * WHO, PW, S.accent(), 1);
            }
            case TAB_PARISH -> {
                Ui.bold(g, font, Component.literal(town), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                Ui.text(g, font, tr("priest", sk.realms.economy.mind.Folk.name(v.priest)), Ui.LX0, Ui.TOP + 12, PW, S.inkSoft());
                Ui.wrap(g, font, tr("favour", euro(v.favour)), Ui.LX0, 80, PW, S.accent(), 1);
                Ui.wrap(g, font, tr("favour.text"), Ui.LX0, 92, PW, S.inkSoft(), 2);
                Ui.wrap(g, font, tr("charity." + (v.program.equals("mercy") ? "all" : "half")), Ui.LX0, 138, PW, S.inkSoft(), 4);
                Ui.label(g, font, tr("sermon"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                Ui.wrap(g, font, v.sermonWait > 0 ? tr("sermon.wait", v.sermonWait) : tr("sermon.price", euro(v.sermon)), Ui.RX0, Ui.RTOP + 12, PW, S.ink(), 2);
                if (v.cursed) Ui.wrap(g, font, tr("cursed"), Ui.RX0, Ui.RTOP + 116, PW, S.accent(), 4);
                if (v.recognised) Ui.wrap(g, font, tr("recognised"), Ui.RX0, Ui.RTOP + 96, PW, S.accent(), 3);
            }
            case TAB_VOTES -> {
                Ui.bold(g, font, v.state.isEmpty() ? Component.literal(town) : Component.literal(v.state), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                Ui.wrap(g, font, v.state.isEmpty() ? tr("votes.nostate") : tr("votes.text", euro(v.vote)), Ui.LX0, Ui.TOP + 14, PW, S.ink(), 4);
                if (v.concordat) Ui.wrap(g, font, tr("concordat.on"), Ui.LX0, 112, PW, S.accent(), 2);
                if (!v.runners.isEmpty()) Ui.label(g, font, tr(v.endorsed ? "endorsed" : "elections"), Ui.LX0, 133, PW, S.inkSoft());
                if (!v.state.isEmpty() && v.motions.isEmpty()) Ui.wrap(g, font, tr("votes.none"), Ui.RX0, Ui.RTOP + 12, PW, S.inkSoft(), 4);
                for (int i = 0; i < v.motions.size(); i++) {
                    ChurchMenu.Motion m = v.motions.get(i);
                    int y = Ui.TOP + 12 + i * ROW;
                    Ui.bold(g, font, m.law.isEmpty() ? tr("motion." + m.kind) : Component.translatable("realms_governance.law." + m.law), Ui.RX0 + 5, y + 3, 100, S.ink());
                    Ui.text(g, font, m.done ? tr("votes.done") : tr("votes.line", m.yes), Ui.RX0 + 5, y + 13, PW - 112, S.inkSoft());
                }
            }
            case TAB_RITES -> {
                Ui.bold(g, font, Component.literal(town), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                Ui.wrap(g, font, v.sunday == 0 ? tr("mass.today") : tr("mass.in", v.sunday), Ui.LX0, Ui.TOP + 14, PW, S.accent(), 2);
                Ui.wrap(g, font, tr("mass.faithful", v.faithful), Ui.LX0, Ui.TOP + 40, PW, S.ink(), 2);
                Ui.wrap(g, font, tr("feast." + v.feast, v.feastIn), Ui.LX0, Ui.TOP + 62, PW, S.accent(), 2);
                Ui.wrap(g, font, v.supplyIn == 0 ? tr("supply.now", euro(v.prices[0]), euro(v.prices[1]), euro(v.prices[2])) : tr("supply.later", v.supplyIn), Ui.LX0, Ui.TOP + 88, PW, S.ink(), 4);
                if (v.supplyIn == 0) Ui.text(g, font, tr("supply.stock", v.stock[0], v.stock[1], v.stock[2], 64), Ui.LX0, Ui.TOP + 130, PW, S.inkSoft());
                else Ui.wrap(g, font, tr("synod.state." + (v.weddings ? "yes" : "no") + "." + (v.marriage ? "yes" : "no")), Ui.LX0, Ui.TOP + 112, PW, S.inkSoft(), 3);
                Ui.label(g, font, tr("rites.log"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                if (v.rites.isEmpty()) Ui.wrap(g, font, tr("rites.none"), Ui.RX0, Ui.RTOP + 14, PW, S.ink(), 3);
                for (int i = 0; i < v.rites.size(); i++) {
                    ChurchMenu.Rite r = v.rites.get(i);
                    int y = Ui.RTOP + 14 + i * ROW;
                    Ui.bold(g, font, tr("rite." + r.kind), Ui.RX0, y, PW - 60, S.ink());
                    Ui.text(g, font, r.ago == 0 ? tr("rite.today") : tr("rite.ago", r.ago), Ui.RX1 - 56, y, 56, S.inkSoft());
                    Ui.text(g, font, r.kind.equals("mass") ? tr("rite.people", r.who) : r.kind.equals("house") || r.kind.equals("closed") ? tr("order." + r.who) : r.kind.equals("synod") ? tr("synod." + r.who) : Component.literal(r.who.isEmpty() ? r.town : r.who), Ui.RX0, y + 11, PW, S.inkSoft());
                }
            }
            case TAB_ORDERS -> {
                for (int i = 0; i < v.houses.size(); i++) {
                    ChurchMenu.House h = v.houses.get(i);
                    int y = Ui.TOP + i * 48;
                    Ui.bold(g, font, tr("order." + h.order), Ui.LX0, y, PW, S.ink());
                    Ui.text(g, font, h.town.isEmpty() ? tr("order.none") : tr("order.at", h.town), Ui.LX0, y + 10, PW, S.accent());
                    Ui.wrap(g, font, tr("order." + h.order + ".text"), Ui.LX0, y + 20, PW, S.inkSoft(), 3);
                }
                Ui.label(g, font, tr("exorcist"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                if (v.exorcist.isEmpty()) Ui.wrap(g, font, tr("exorcist.none"), Ui.RX0, Ui.RTOP + 14, PW, S.ink(), 4);
                else {
                    Ui.bold(g, font, sk.realms.economy.mind.Folk.name(v.exorcist), Ui.RX0, Ui.RTOP + 14, PW, S.ink());
                    Ui.text(g, font, v.fallen ? tr("exorcist.fallen") : tr("exorcist.line", v.doubt, Church.BROKEN), Ui.RX0, Ui.RTOP + 26, PW, S.accent());
                    Ui.text(g, font, tr("exorcist.seen", v.seen), Ui.RX0, Ui.RTOP + 37, PW, S.inkSoft());
                }
                Ui.wrap(g, font, tr("exorcist.text"), Ui.RX0, Ui.RTOP + 56, PW, S.ink(), 5);
                Ui.wrap(g, font, tr("orders.cells", v.retreat, Church.CELLS), Ui.RX0, Ui.RTOP + 114, PW, S.accent(), 2);
            }
            case TAB_POST -> {
                Ui.bold(g, font, tr("post.title"), Ui.LX0, Ui.TOP, PW - 88, S.ink());
                if (v.issue.isEmpty()) Ui.wrap(g, font, tr("post.none"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 4);
                for (int i = 0; i < v.issue.size(); i++) {
                    ChurchMenu.Line l = v.issue.get(i);
                    Ui.wrap(g, font, tr("post." + l.key, l.arg.isEmpty() ? "" : sk.realms.economy.mind.Folk.name(l.arg)), Ui.LX0, Ui.TOP + 14 + i * 32, PW, i == 0 ? S.ink() : S.inkSoft(), 3);
                }
                Ui.label(g, font, tr("post.reputation", v.reputation), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                if (v.scandals.isEmpty()) Ui.wrap(g, font, tr("post.clean"), Ui.RX0, Ui.RTOP + 14, PW, S.ink(), 3);
                for (int i = 0; i < v.scandals.size(); i++) {
                    ChurchMenu.Scandal x = v.scandals.get(i);
                    int y = Ui.RTOP + 14 + i * 30;
                    Ui.bold(g, font, tr("scandal." + x.kind), Ui.RX0, y, PW - 60, x.open ? S.ink() : S.accent());
                    Ui.text(g, font, x.open ? tr("reply." + x.reply) : tr("reply.hidden"), Ui.RX1 - 56, y, 56, S.inkSoft());
                    Ui.text(g, font, sk.realms.economy.mind.Folk.name(x.name), Ui.RX0, y + 11, PW, S.inkSoft());
                }
                if (v.founder) Ui.wrap(g, font, tr("post.price", euro(v.printer)), Ui.RX0, Ui.RTOP + 148, PW, S.inkSoft(), 2);
            }
            default -> {
                if (!v.conclave) {
                    Ui.bold(g, font, tr("estate.title"), Ui.LX0, Ui.TOP, PW, S.ink());
                    Ui.text(g, font, tr("estate.treasury"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft());
                    Ui.bold(g, font, Component.literal(euro(v.treasury)), Ui.LX0, Ui.TOP + 25, PW, S.accent());
                    Ui.text(g, font, tr("estate.income", euro(v.income)), Ui.LX0, Ui.TOP + 42, PW, S.ink());
                    Ui.text(g, font, tr("estate.spent", euro(v.spent)), Ui.LX0, Ui.TOP + 53, PW, S.ink());
                    Ui.text(g, font, tr("estate.houses", v.churches, v.cloisters), Ui.LX0, Ui.TOP + 70, PW, S.ink());
                    Ui.wrap(g, font, tr("estate.text"), Ui.LX0, Ui.TOP + 86, PW, S.inkSoft(), 6);
                    if (v.shunned) Ui.wrap(g, font, tr("estate.casino"), Ui.LX0, Ui.TOP + 148, PW, S.accent(), 2);
                    Ui.label(g, font, tr("officers"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                    for (int i = 0; i < v.officers.size(); i++) {
                        int y = Ui.RTOP + 14 + i * 34;
                        String key = "office." + Church.Office.values()[i].key();
                        Ui.bold(g, font, sk.realms.economy.mind.Folk.name(v.officers.get(i)), Ui.RX0, y, PW, S.ink());
                        Ui.text(g, font, tr(key), Ui.RX0, y + 10, PW, S.accent());
                        Ui.text(g, font, tr(key + ".text"), Ui.RX0, y + 20, PW, S.inkSoft());
                    }
                    return;
                }
                Ui.bold(g, font, tr("conclave.round", v.round + 1, Church.ROUNDS), Ui.LX0, Ui.TOP, PW, S.ink());
                Ui.wrap(g, font, tr(v.round == 0 ? "conclave.first" : "conclave.black", v.needed), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 3);
                Ui.label(g, font, tr("conclave.candidates"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
                for (int i = 0; i < v.candidates.size(); i++) {
                    ChurchMenu.Candidate c = v.candidates.get(i);
                    int y = Ui.TOP + 12 + i * CANDIDATE + 2;
                    Ui.text(g, font, sk.realms.economy.mind.Folk.name(c.name), Ui.RX0 + 5, y, PW - 30, S.ink());
                    Ui.bold(g, font, Component.literal(String.valueOf(c.votes)), Ui.RX1 - 16, y, 16, S.accent());
                }
                if (v.candidates.isEmpty()) return;
                ChurchMenu.Candidate c = v.candidates.get(Math.min(candidate, v.candidates.size() - 1));
                Ui.bold(g, font, sk.realms.economy.mind.Folk.name(c.name), Ui.LX0, Ui.TOP + 40, PW, S.ink());
                Ui.wrap(g, font, tr("conclave.who", c.age, tr("program." + c.program)), Ui.LX0, Ui.TOP + 52, PW, S.accent(), 2);
                Ui.wrap(g, font, tr("program." + c.program + ".text"), Ui.LX0, Ui.TOP + 72, PW, S.ink(), 3);
                if (v.founder) Ui.wrap(g, font, tr("push.text"), Ui.LX0, Ui.TOP + 100, PW, S.inkSoft(), 3);
            }
        }
    }
}

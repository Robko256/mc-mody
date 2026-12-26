package sk.realms.elite.beast.client;

import static sk.realms.elite.beast.client.BeastClient.draw;
import static sk.realms.elite.beast.client.BeastClient.icon;
import static sk.realms.elite.beast.client.BeastClient.tr;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.beast.Beast;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.beast.BeastMenu;
import sk.realms.elite.beast.BeastMenu.Row;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.BeastNetwork.Action;
import sk.realms.elite.beast.BeastService;
import sk.realms.elite.beast.Beastlord;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Power;

/** Okno Vládcu: svorka a jej vybraný člen, aspekty, moci, čo žije v divočine a ovládanie. */
public class BeastScreen extends FramedScreen<BeastMenu> {
    public static final int TAB_PACK = BeastMenu.PACK, TAB_ASPECTS = BeastMenu.ASPECTS, TAB_POWERS = BeastMenu.POWERS, TAB_WILDS = BeastMenu.WILDS, TAB_HOW = BeastMenu.HOW;
    private static final Skin S = Skin.PACK;
    private static final int PW = Ui.PAGE_W, ROW = 17, ROWS = 8, ASPECT = 80, POWER = 41, BREED = 39, WHITE = 0xFFFFFFFF, GOLD = 0xFFFFD08A;
    private static final int STAGE_Y0 = 40, STAGE_Y1 = 116;
    private BeastMenu.@Nullable View shown;
    private int page;
    /** Živé podoby do okna: každý druh sa vytvorí raz. */
    private final Map<String, LivingEntity> bodies = new HashMap<>();

    public BeastScreen(BeastMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private void send(Action action, int number) { ClientPacketDistributor.sendToServer(new BeastNetwork.Request(menu.containerId, action.ordinal(), number)); }

    @Override
    protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.pack"), tr("tab.aspects"), tr("tab.powers"), tr("tab.wilds"), tr("tab.how")); }

    @Override
    protected Component subtitle() { return menu.view() == null ? super.subtitle() : tr("points", menu.view().points, Beastlord.LIMIT); }

    @Override
    protected void containerTick() {
        super.containerTick();
        bodies.values().forEach(b -> b.tickCount++);
        if (menu.view() == shown) return;
        boolean first = shown == null;
        shown = menu.view();
        if (first && shown.tab != tab()) selectTab(shown.tab);
        else rebuildWidgets();
    }

    @Override
    protected void beforeTabChange(int from, int to) { page = 0; }

    private static @Nullable Row chosen(BeastMenu.View v) {
        for (Row r : v.pack) if (r.id == v.chosen) return r;
        return null;
    }

    private static int cardX(int i, int left) { return i < left ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int i, int left, int h) { return Ui.TOP + i % left * (h + 1); }

    private static int rowY(int i) { return Ui.TOP + i * ROW; }

    private static Component type(String id) { return EntityType.byString(id).map(EntityType::getDescription).orElse(Component.literal(id)); }

    // ------------------------------------------------------------------ prvky

    @Override
    protected void initTab(int tab) {
        BeastMenu.View v = menu.view();
        if (v == null) return;
        int half = (PW - 4) / 2, third = (PW - 4) / 3;
        switch (tab) {
            case TAB_PACK -> {
                int pages = Math.max(1, (v.pack.size() + ROWS - 1) / ROWS);
                page = Math.clamp(page, 0, pages - 1);
                if (pages > 1) {
                    button(Ui.LX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr("back"), UiButton.Kind.SECONDARY, () -> turn(-1)).active = page > 0;
                    button(Ui.LX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr("next"), UiButton.Kind.SECONDARY, () -> turn(1)).active = page < pages - 1;
                }
                for (Command c : Command.values()) button(Ui.RX0 + c.ordinal() * (third + 2), 180, third, 14, tr("command." + c.key() + ".short"), UiButton.Kind.SECONDARY, () -> send(Action.COMMAND, c.ordinal())).selected(c.ordinal() == v.command);
                Row r = chosen(v);
                if (r == null) return;
                button(Ui.RX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr("pack.release"), UiButton.Kind.SECONDARY, () -> send(Action.RELEASE, r.id));
                button(Ui.RX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr(r.home ? "pack.call" : "pack.send"), UiButton.Kind.PRIMARY, () -> send(r.home ? Action.CALL : Action.SEND, r.id)).active = r.home ? v.points + r.points <= Beastlord.LIMIT : !r.far;
            }
            case TAB_ASPECTS -> {
                for (Aspect a : Aspect.values()) {
                    int i = a.ordinal();
                    boolean able = (v.able & 1 << i) != 0;
                    button(cardX(i, 2) + PW - 55, cardY(i, 2, ASPECT) + ASPECT - 16, 51, 12, tr(i == v.aspect ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.ASPECT, i)).selected(i == v.aspect && able).active = able;
                }
            }
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    int i = p.ordinal();
                    button(cardX(i, 4) + PW - 55, cardY(i, 4, POWER) + 3, 51, 12, tr(i == v.selected ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.SELECT, i)).selected(i == v.selected);
                }
            }
            default -> { }
        }
    }

    private void turn(int by) {
        page += by;
        rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        BeastMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        int row = (int) Math.floor((y - Ui.TOP) / ROW), i = page * ROWS + row;
        if (v != null && tab() == TAB_PACK && x >= Ui.LX0 && x < Ui.LX1 && row >= 0 && row < ROWS && i < v.pack.size()) {
            send(Action.CHOOSE, v.pack.get(i).id);
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    protected @Nullable Status status() {
        BeastMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    // ------------------------------------------------------------------ kresba

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        BeastMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_PACK -> {
                for (int i = 0; i < ROWS && page * ROWS + i < v.pack.size(); i++) S.card(g, Ui.LX0, rowY(i), Ui.LX1, rowY(i) + ROW - 2, v.pack.get(page * ROWS + i).id == v.chosen);
                if (chosen(v) != null) stage(g);
            }
            case TAB_ASPECTS -> {
                for (int i = 0; i < Aspect.values().length; i++) S.card(g, cardX(i, 2), cardY(i, 2, ASPECT), cardX(i, 2) + PW, cardY(i, 2, ASPECT) + ASPECT - 1, i == v.worn);
            }
            case TAB_POWERS -> {
                for (int i = 0; i < Power.values().length; i++) S.card(g, cardX(i, 4), cardY(i, 4, POWER), cardX(i, 4) + PW, cardY(i, 4, POWER) + POWER - 1, i == v.selected);
            }
            case TAB_WILDS -> {
                for (int i = 0; i < Breed.values().length; i++) S.card(g, Ui.LX0, cardY(i, 4, BREED), Ui.LX1, cardY(i, 4, BREED) + BREED - 1, false);
            }
            default -> { }
        }
    }

    /** Jesenný súmrak za vybraným členom: teplá obloha a tmavý kraj lesa. */
    private static void stage(GuiGraphicsExtractor g) {
        g.fillGradient(Ui.RX0, STAGE_Y0, Ui.RX1, STAGE_Y1, 0xFF2A1420, 0xFF9A4A22);
        for (int i = 0; i < 30; i++) {
            int x = Ui.RX0 + i * 6, h = 12 + Math.floorMod(i * 37, 17);
            for (int k = 0; k < 3; k++) g.fill(Math.max(Ui.RX0, x + k), STAGE_Y1 - 6 - h + k * 5, Math.min(Ui.RX1, x + 5 - k + 1), STAGE_Y1 - 6, 0xFF24120F);
        }
        g.fill(Ui.RX0, STAGE_Y1 - 7, Ui.RX1, STAGE_Y1, 0xFF180C0B);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        BeastMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_PACK -> pack(g, v);
            case TAB_ASPECTS -> {
                for (Aspect a : Aspect.values()) {
                    int i = a.ordinal(), x = cardX(i, 2), y = cardY(i, 2, ASPECT);
                    boolean able = (v.able & 1 << i) != 0;
                    draw(g, icon(a.key()), x + 3, y + 5, 52, able ? -1 : 0x55FFFFFF);
                    Ui.bold(g, font, tr("aspect." + a.key()), x + 60, y + 6, PW - 64, able ? WHITE : S.inkSoft());
                    Ui.wrap(g, font, tr("aspect." + a.key() + ".text"), x + 60, y + 18, PW - 64, S.ink(), 2);
                    Ui.wrap(g, font, tr("aspect." + a.key() + ".weak"), x + 60, y + 41, PW - 64, GOLD, 2);
                    Ui.label(g, font, tr(able ? "aspect.from" : "aspect.need", type(BeastService.sourceOf(a))), x + 5, y + ASPECT - 13, PW - 62, able ? S.inkSoft() : S.ink());
                }
            }
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    int x = cardX(p.ordinal(), 4), y = cardY(p.ordinal(), 4, POWER);
                    draw(g, icon(p.key()), x + 3, y + 4, 32, -1);
                    Ui.bold(g, font, tr("power." + p.key()), x + 39, y + 4, PW - 97, WHITE);
                    Ui.wrap(g, font, tr("power." + p.key() + ".text"), x + 39, y + 17, PW - 42, S.ink(), 2);
                }
            }
            case TAB_WILDS -> wilds(g);
            default -> how(g, v);
        }
    }

    private void pack(GuiGraphicsExtractor g, BeastMenu.View v) {
        if (v.pack.isEmpty()) {
            Ui.wrap(g, font, tr("pack.none", BeastClient.KEY.getTranslatedKeyMessage()), Ui.LX0, Ui.TOP + 4, PW, S.ink(), 8);
            return;
        }
        for (int i = 0; i < ROWS && page * ROWS + i < v.pack.size(); i++) {
            Row r = v.pack.get(page * ROWS + i);
            int y = rowY(i);
            g.fill(Ui.LX0 + 4, y + 3, Ui.LX0 + 7, y + ROW - 5, r.home ? 0xFF6D5A4C : S.accent());
            Ui.bold(g, font, Folk.name(r.name), Ui.LX0 + 11, y + 3, 62, r.home ? S.inkSoft() : WHITE);
            Ui.label(g, font, type(r.type), Ui.LX0 + 76, y + 4, 56, S.inkSoft());
            Ui.labelRight(g, font, tr(r.home ? "pack.home" : "pack.out").getString(), Ui.LX1 - 5, y + 4, r.home ? S.inkSoft() : S.accent());
        }
        Row r = chosen(v);
        if (r == null) return;
        Ui.bold(g, font, Folk.name(r.name), Ui.RX0, Ui.RTOP, 90, WHITE);
        Ui.textRight(g, font, tr("pack.points", r.points).getString(), Ui.RX1, Ui.RTOP, S.accent());
        portrait(g, r.type);
        int y = STAGE_Y1 + 6;
        line(g, y, tr("pack.type"), type(r.type).getString());
        Ui.label(g, font, tr("pack.health"), Ui.RX0, y + 12, 70, S.inkSoft());
        g.fill(Ui.RX0 + 74, y + 13, Ui.RX1 - 30, y + 18, S.ruleColor());
        g.fill(Ui.RX0 + 74, y + 13, Ui.RX0 + 74 + (PW - 104) * r.health / 100, y + 18, r.health <= Beastlord.WEAK ? Ui.RED : S.accent());
        Ui.labelRight(g, font, r.health + " %", Ui.RX1, y + 12, S.ink());
        line(g, y + 24, tr("pack.where"), r.home ? tr("pack.where.home").getString() : r.distance < 0 ? tr("pack.where.world").getString() : tr("pack.where.here", r.distance, tr("side." + r.side)).getString());
        line(g, y + 36, tr("pack.with"), tr("pack.with.days", r.days, r.wins).getString());
    }

    private void line(GuiGraphicsExtractor g, int y, Component what, String value) {
        Ui.label(g, font, what, Ui.RX0, y, 70, S.inkSoft());
        Ui.labelRight(g, font, value, Ui.RX1, y, S.ink());
    }

    /** Vybraný člen ako živý; veľký aj malý vyplní javisko. */
    private void portrait(GuiGraphicsExtractor g, String type) {
        if (minecraft == null || minecraft.level == null) return;
        LivingEntity e = bodies.computeIfAbsent(type, k -> EntityType.byString(k).map(t -> t.create(minecraft.level, EntitySpawnReason.LOAD)).filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).orElse(null));
        if (e == null) return;
        // Parohy a krídla vlastných druhov siahajú vyššie než ich telo.
        float tall = Math.max(0.6F, e.getBbHeight() * (e instanceof Beast ? 1.35F : 1.1F));
        int size = (int) Math.min(66 / tall, 62 / Math.max(0.6F, e.getBbWidth() * 1.6F));
        int x0 = leftPos + Ui.RX0, x1 = leftPos + Ui.RX1, y0 = topPos + STAGE_Y0 + 2, y1 = topPos + STAGE_Y1, cx = (x0 + x1) / 2;
        g.pose().pushMatrix();
        g.pose().translate(-leftPos, -topPos);
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, (tall - e.getBbHeight()) / 2 - 0.04F, cx + 70, (y0 + y1) / 2F - 6, e);
        g.pose().popMatrix();
    }

    private void wilds(GuiGraphicsExtractor g) {
        for (Breed b : Breed.values()) {
            int y = cardY(b.ordinal(), 4, BREED);
            g.fillGradient(Ui.LX0 + 2, y + 1, Ui.LX0 + 38, y + 37, 0xFF6A3A28, 0xFFB8683A);
            draw(g, icon(b.key()), Ui.LX0 + 2, y + 1, 36, -1);
            Ui.bold(g, font, Component.translatable("entity.realms_elite." + b.key()), Ui.LX0 + 42, y + 4, 80, WHITE);
            Ui.labelRight(g, font, tr("pack.points", b.points).getString(), Ui.LX1 - 4, y + 5, S.accent());
            Ui.wrap(g, font, tr("wild." + b.key()), Ui.LX0 + 42, y + 16, PW - 45, S.ink(), 2);
        }
        Ui.bold(g, font, tr("wild.common"), Ui.RX0, Ui.RTOP, PW, WHITE);
        int y = Ui.RTOP + 14 + Ui.wrap(g, font, tr("wild.common.text"), Ui.RX0, Ui.RTOP + 13, PW, S.ink(), 3);
        int i = 0;
        for (var t : BeastService.wild()) {
            int x = Ui.RX0 + i % 2 * 90, yy = y + 3 + i / 2 * 11;
            Ui.label(g, font, t.getKey().getDescription(), x, yy, 66, S.ink());
            Ui.labelRight(g, font, Integer.toString(t.getValue()), x + 82, yy, S.accent());
            i++;
        }
        y += 8 + (i + 1) / 2 * 11;
        Ui.wrap(g, font, tr("wild.rest"), Ui.RX0, y, PW, S.inkSoft(), 4);
    }

    private void how(GuiGraphicsExtractor g, BeastMenu.View v) {
        Ui.label(g, font, tr("how"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.label(g, font, tr("how.limits"), Ui.RX0, Ui.RTOP, PW, GOLD);
        int y = Ui.TOP + 12;
        for (int i = 0; i < 10; i++) {
            if (i == 5) y = Ui.RTOP + 12;
            int x = i < 5 ? Ui.LX0 : Ui.RX0;
            Skin.diamond(g, x + 3, y + 4, 2, i < 5 ? S.accent() : GOLD, WHITE);
            y += Ui.wrap(g, font, i == 0 ? tr("how.0", BeastClient.KEY.getTranslatedKeyMessage()) : tr("how." + i), x + 10, y, PW - 10, S.ink(), 4) + 4;
        }
        Ui.bold(g, font, tr("how.count", v.joined, v.lost), Ui.RX0, Ui.ACTION_Y + 4, PW, WHITE);
    }
}

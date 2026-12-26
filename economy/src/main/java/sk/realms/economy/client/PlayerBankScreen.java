package sk.realms.economy.client;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.PlayerBankMenu;
import sk.realms.economy.net.PlayerBankRequest;
import sk.realms.economy.net.PlayerBankSnapshot;
import sk.realms.economy.npc.BankProducts;

/**
 * Banka hráča na jednom okne (docs/economy/59): deväť čísel v troch skupinách, pri každom to isté číslo Mestskej banky, pod nimi čo zmena
 * spraví a vpravo z čoho banka žije. Pôžičky rozhoduje hranica, majiteľ ich neschvaľuje. Kto banku nevlastní, vidí jej ceny a svoj účet.
 */
public class PlayerBankScreen extends PageScreen<PlayerBankMenu> {
    /** Polia {@link BankProducts#field} po skupinách. */
    private static final int[][] GROUPS = {{1, 0, 2}, {4, 6, 5}, {8, 9, 10}};
    private static final String[] GROUP_KEYS = {"accounts", "loans", "cards"}, GROUP_ICONS = {"coins", "loan", "card"};
    /** Jednotka poľa: 0 €, 1 %, 2 týždne. */
    private static final int[] UNIT = {0, 1, 0, 1, 1, 2, 0, 1, 0, 0, 1, 0};
    private static final int WAIT = 14, FIELD = 46;

    private int selected = 1;
    private final Map<Integer, EditBox> boxes = new LinkedHashMap<>();
    /** Napísané čísla, ktoré ešte neodišli, a odoslané, ktoré server ešte nepotvrdil. */
    private final Map<Integer, Long> pending = new HashMap<>(), sent = new HashMap<>();
    private int sendIn = -1, askIn = -1;
    private float shown;

    public PlayerBankScreen(PlayerBankMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "pbank"); }

    /** Prehľad zo servera: otvorená obrazovka si ho vezme, inak sa nič nedeje. */
    public static void accept(PlayerBankSnapshot s) {
        if (!(Minecraft.getInstance().screen instanceof PlayerBankScreen screen)) return;
        screen.menu.setSnapshot(s);
        boolean writing = screen.box != null && screen.box.isFocused();
        for (EditBox b : screen.boxes.values()) writing |= b.isFocused();
        screen.sent.clear();
        if (!writing) screen.refreshView();
    }

    private @Nullable PlayerBankSnapshot snap() { return menu.snapshot(); }

    @Override protected boolean loaded() { return snap() != null; }
    @Override protected long balance() { return snap().balance(); }
    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected int wide() { return 600; }

    @Override
    protected Status message() {
        PlayerBankSnapshot s = snap();
        return s.message().isEmpty() ? null : new Status(Component.translatable(s.message(), money(s.messageAmount())), s.messageOk());
    }

    // ---------------------------------------------------------------- čísla

    /** Číslo s najviac dvomi desatinami, aj záporné. */
    static final String NUMBER = "[-−]?[0-9]*([.,][0-9]{0,2})?";
    /** {@link #parse} nerozumel. */
    static final long BAD = Long.MIN_VALUE;

    /** Celé eurá, alebo percentá s najviac dvomi desatinami (→ bázické body), aj záporné. {@link #BAD} pri chybe. */
    static long parse(String s, boolean percent) {
        if (s == null || s.isEmpty()) return BAD;
        String t = s.replace(',', '.').replace('−', '-');
        try {
            if (!percent) return t.contains(".") ? BAD : Long.parseLong(t);
            return Math.round(Double.parseDouble(t) * 100);
        } catch (NumberFormatException e) {
            return BAD;
        }
    }

    private static String plain(int field, long v) {
        return UNIT[field] != 1 ? Long.toString(v) : new java.math.BigDecimal(v).movePointLeft(2).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private String format(int field, long v) {
        return switch (UNIT[field]) {
            case 1 -> percent(v);
            case 2 -> tr("weeks", v).getString();
            default -> money(v);
        };
    }

    private long city(int field) { return field < snap().city().size() ? snap().city().get(field) : 0; }

    private long saved(int field) {
        long v = snap().product(field);
        return field >= 8 && v == BankProducts.Service.CITY ? city(field) : v;
    }

    private long value(int field) { return pending.getOrDefault(field, sent.getOrDefault(field, saved(field))); }

    private boolean ok(int field, long v) { return v != BAD && (v >= 0 || BankProducts.signed(field)); }

    /** Napíše číslo, akoby ho hráč naťukal (aj pre snímky). */
    public void write(int field, long v) {
        EditBox b = boxes.get(field);
        if (b != null) b.setValue(plain(field, v));
    }

    public void select(int field) {
        selected = field;
        askIn = 2;
    }

    private void step(int field, int dir) {
        long now = value(field), a = Math.abs(now);
        long by = UNIT[field] == 2 ? 1 : UNIT[field] == 1 ? a < 100 ? 1 : a < 500 ? 10 : 100 : a < 20 ? 1 : a < 100 ? 5 : a < 1_000 ? 50 : a < 10_000 ? 500 : a < 100_000 ? 5_000 : 50_000;
        if (minecraft.hasShiftDown()) by *= 10;
        write(field, Math.max(BankProducts.min(field), Math.min(BankProducts.max(field), now + dir * by)));
    }

    private void flush() {
        sendIn = -1;
        pending.forEach((f, v) -> send(PlayerBankRequest.SET_PRODUCT, f, v));
        sent.putAll(pending);
        pending.clear();
    }

    private void send(int action, int field, long value) { ClientPacketDistributor.sendToServer(new PlayerBankRequest(menu.pos(), action, field, value, "")); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!loaded() || !snap().owner()) return;
        if (askIn > 0 && --askIn == 0) send(PlayerBankRequest.PREVIEW, selected, value(selected));
        if (sendIn > 0 && --sendIn == 0) flush();
    }

    @Override
    public void removed() {
        flush();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox b : boxes.values()) if (AmountInput.consumesKey(b, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (loaded() && snap().owner() && dy != 0) {
            int c = (int) Math.floor((x - leftPos - x0) / (cell() + 6)), r = (int) Math.floor((y - topPos - top - 22) / FIELD);
            if (c >= 0 && c < 3 && r >= 0 && r < 3) {
                step(GROUPS[c][r], dy > 0 ? 1 : -1);
                return true;
            }
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    // ---------------------------------------------------------------- rozmery a tlačidlá

    private int side() { return 158; }
    private int cell() { return (x1 - side() - 10 - x0 - 12) / 3; }
    private int bandTop() { return top + 22 + 3 * FIELD + 6; }

    @Override
    protected void widgets(int tab) {
        layout();
        boxes.clear();
        PlayerBankSnapshot s = snap();
        if (s.bankId().isEmpty()) return;
        int sx = x1 - side() + 9, sw = side() - 18;
        if (s.owner()) {
            for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) field(GROUPS[c][r], x0 + c * (cell() + 6) + 8, top + 22 + r * FIELD + 11);
            amountBox(sx, bottom - 40, sw, 10);
            main = button(sx, bottom - 20, (sw - 4) / 2, 16, tr("take"), UiButton.Kind.SECONDARY, () -> send(PlayerBankRequest.WITHDRAW, 0, amount()));
            second = button(sx + (sw + 4) / 2, bottom - 20, (sw - 4) / 2, 16, tr("give"), UiButton.Kind.SECONDARY, () -> send(PlayerBankRequest.DEPOSIT, 0, amount()));
        } else {
            button(sx, bottom - 58, sw, 16, Component.translatable("realms_economy.loan.open"), UiButton.Kind.SECONDARY, () -> send(PlayerBankRequest.OPEN_LOANS, 0, 0));
        }
        int y = s.owner() ? bottom - 76 : bottom - 22;
        button(sx, y, sw, 16, tr(s.client() ? "client.counter" : "client.move"), s.owner() ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY,
                () -> send(s.client() ? PlayerBankRequest.OPEN_COUNTER : PlayerBankRequest.MOVE_ACCOUNT, 0, 0));
        if (s.owner() && s.stat(PlayerBankSnapshot.DRAFT_FIELD) != selected) askIn = 2;
    }

    private void field(int f, int x, int y) {
        int w = cell() - 16;
        button(x, y, 15, 16, Component.literal("−"), UiButton.Kind.SECONDARY, () -> step(f, -1));
        button(x + w - 15, y, 15, 16, Component.literal("+"), UiButton.Kind.SECONDARY, () -> step(f, 1));
        EditBox b = addRenderableWidget(new EditBox(font, gx(x + 18), gy(y), w - 36, 16, tr("number." + f)));
        b.setMaxLength(11);
        b.setFilter(v -> v.matches(NUMBER));
        b.setValue(plain(f, value(f)));
        b.setResponder(t -> {
            long n = parse(t, UNIT[f] == 1);
            selected = f;
            if (!ok(f, n)) return;
            pending.put(f, n);
            sendIn = WAIT;
            askIn = 4;
        });
        boxes.put(f, b);
    }

    @Override
    protected void refresh() {
        PlayerBankSnapshot s = snap();
        if (!s.owner() || main == null) return;
        long v = amount();
        main.active = v > 0 && v <= s.stat(PlayerBankSnapshot.WITHDRAWABLE);
        second.active = v > 0 && v <= s.balance();
    }

    // ---------------------------------------------------------------- kreslenie

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (!loaded()) return;
        for (int c = 0; c < 3; c++) g.fill(x0 + c * (cell() + 6), top, x0 + c * (cell() + 6) + cell(), top + 22 + 3 * FIELD, CARD);
        g.fill(x1 - side(), top - 2, x1, bottom + 2, DARK);
        if (!snap().owner()) return;
        for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) if (GROUPS[c][r] == selected) {
            int x = x0 + c * (cell() + 6), y = top + 22 + r * FIELD;
            g.fill(x, y - 3, x + cell(), y + FIELD - 5, 0x18FFFFFF);
            g.fill(x, y - 3, x + 2, y + FIELD - 5, skin().accent());
        }
        int left = x1 - side() - 10;
        g.fill(x0, bandTop(), left, bandTop() + 34, DARK);
        g.fill(x0, bandTop(), x0 + 2, bandTop() + 34, skin().accent());
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        PlayerBankSnapshot s = snap();
        if (s.bankId().isEmpty()) {
            Ui.wrap(g, font, tr("missing"), x0, top, x1 - x0, Ui.INK_SOFT, 4);
            return;
        }
        long people = s.stat(PlayerBankSnapshot.HOUSEHOLDS) + s.stat(PlayerBankSnapshot.PLAYERS), week = s.stat(PlayerBankSnapshot.THIS_WEEK) - s.stat(PlayerBankSnapshot.STAFF);
        header(g, s.name(), tr("under", people).getString(), s.owner() ? tr("week", signed(week)).getString() : "", week < 0 ? Ui.RED : skin().accent());
        for (int c = 0; c < 3; c++) {
            int x = x0 + c * (cell() + 6) + 8, w = cell() - 16;
            pic(g, HubPages.icon(GROUP_ICONS[c]), x, top + 3, 13, 13);
            Ui.title(g, font, tr("group." + GROUP_KEYS[c]), x + 18, top + 5, w - 18, Ui.INK);
            for (int r = 0; r < 3; r++) number(g, s, GROUPS[c][r], x, top + 22 + r * FIELD, w);
        }
        if (s.owner()) {
            effect(g, s);
            strip(g, s, bandTop() + 42);
            income(g, s);
        } else visitor(g, s);
    }

    private void number(GuiGraphicsExtractor g, PlayerBankSnapshot s, int f, int x, int y, int w) {
        Ui.tight(g, font, tr("number." + f).getString(), x, y, w, Ui.INK, Ui.BOLD);
        String other = tr(f == 5 || f == 6 ? "usually" : "in_city", format(f, city(f))).getString();
        Ui.tight(g, font, other, x, y + 29, w, Ui.INK_SOFT, Ui.BODY);
        if (s.owner()) {
            zone(x, y - 2, w, 12, () -> select(f));
            String unit = UNIT[f] == 1 ? "%" : UNIT[f] == 2 ? tr("weeks_short").getString() : "€";
            Ui.textRight(g, font, unit, x + w - 22, y + 15, Ui.INK_SOFT);
        } else {
            g.fill(x, y + 11, x + w, y + 27, DARK);
            Ui.text(g, font, format(f, saved(f)), x + 5, y + 15, w - 8, Ui.INK);
        }
    }

    /** Veta o vybranom čísle: koľko ľudí pribudne alebo odíde a čo to spraví s peniazmi za týždeň. */
    private void effect(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        long v = value(selected), now = s.stat(PlayerBankSnapshot.HOUSEHOLDS);
        boolean fresh = s.stat(PlayerBankSnapshot.DRAFT_FIELD) == selected && s.stat(PlayerBankSnapshot.DRAFT_VALUE) == v;
        long will = s.stat(fresh ? PlayerBankSnapshot.DRAFT_TARGET : PlayerBankSnapshot.TARGET), more = will - now;
        shown += (more - shown) * 0.2F;
        if (Math.abs(more - shown) < 0.6) shown = more;
        int x = x0 + 9, y = bandTop() + 7, w = x1 - side() - 10 - x - 6, d = Math.round(shown);
        Ui.tight(g, font, tr(d > 0 ? "effect.more" : d < 0 ? "effect.less" : "effect.same", tr("number." + selected), format(selected, v), Math.abs(d)).getString(), x, y, w, Ui.INK, Ui.BOLD);
        long all = s.stat(PlayerBankSnapshot.CITY_HOUSEHOLDS);
        long deposits = all <= 0 || now <= 0 ? s.stat(PlayerBankSnapshot.DEPOSITS) : s.stat(PlayerBankSnapshot.DEPOSITS) * will / Math.max(1, now);
        Component why = switch (selected) {
            case 1 -> v < 0 ? tr("why.negative") : tr("why.1", money(deposits * v / 10_000));
            case 0 -> tr(v < 0 ? "why.0.gift" : "why.0", money(Math.abs(v) * will));
            case 4 -> v < 0 ? tr("why.0.gift", money(-v * s.stat(PlayerBankSnapshot.LOANS) / 10_000)) : tr("why.4", money(s.stat(PlayerBankSnapshot.LOANS) * v / 10_000));
            default -> tr("why." + selected);
        };
        Ui.tight(g, font, why.getString(), x, y + 12, w, Ui.INK_SOFT, Ui.BODY);
    }

    /** Päť čísel o banke pod sebou v jednom páse. */
    private void strip(GuiGraphicsExtractor g, PlayerBankSnapshot s, int y) {
        if (y + 34 > bottom + 4) return;
        String[] keys = {"deposits", "loans", "share", "reputation", "places"};
        String[] vals = {money(s.stat(PlayerBankSnapshot.DEPOSITS)), money(s.stat(PlayerBankSnapshot.LOANS)), percent(s.stat(PlayerBankSnapshot.SHARE)), s.stat(PlayerBankSnapshot.REPUTATION) + " %",
                Long.toString(s.stat(PlayerBankSnapshot.BRANCHES) + s.stat(PlayerBankSnapshot.ATMS))};
        int all = x1 - side() - 10 - x0, w = (all - 4 * 4) / 5;
        for (int i = 0; i < keys.length; i++) {
            int x = x0 + i * (w + 4);
            g.fill(x, y, x + w, y + 30, CARD);
            Ui.tight(g, font, vals[i], x + 6, y + 5, w - 10, Ui.INK, Ui.BOLD);
            Ui.tight(g, font, tr("stat." + keys[i]).getString(), x + 6, y + 17, w - 10, Ui.INK_SOFT, Ui.BODY);
        }
        String now = advice(s);
        if (y + 44 < bottom) Ui.wrap(g, font, tr("why." + now), x0, y + 38, all, now.equals("ok") ? Ui.INK_SOFT : 0xFFF0B4A0, Math.max(1, (bottom - y - 36) / Ui.LINE));
    }

    /** Čo banke práve chýba najviac. */
    private String advice(PlayerBankSnapshot s) {
        if (!s.active()) return "failed";
        if (s.stat(PlayerBankSnapshot.BRANCHES) + s.stat(PlayerBankSnapshot.ATMS) == 0) return "no_network";
        if (s.stat(PlayerBankSnapshot.PANIC) > 0) return "panic";
        if (s.stat(PlayerBankSnapshot.RESERVES) < s.stat(PlayerBankSnapshot.REQUIRED)) return "reserves";
        if (s.stat(PlayerBankSnapshot.HOUSEHOLDS) == 0) return "no_clients";
        return s.stat(PlayerBankSnapshot.LAST_WEEK) < 0 ? "loss" : "ok";
    }

    private void income(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int x = x1 - side() + 9, w = side() - 18, y = top + 4;
        Ui.title(g, font, tr("income"), x, y, w, Ui.INK);
        Ui.text(g, font, tr("income.week"), x, y + 13, w, Ui.INK_SOFT);
        y += 28;
        String[] keys = {"earned", "fees", "paid", "staff"};
        long[] v = {s.stat(PlayerBankSnapshot.EARNED), s.stat(PlayerBankSnapshot.FEES), -s.stat(PlayerBankSnapshot.PAID), -s.stat(PlayerBankSnapshot.STAFF)};
        long max = 1, sum = 0;
        for (long n : v) {
            max = Math.max(max, Math.abs(n));
            sum += n;
        }
        for (int i = 0; i < v.length; i++) {
            Ui.text(g, font, tr("income." + keys[i]), x, y, w - 50, SOFT);
            Ui.boldRight(g, font, signed(v[i]), x + w, y, Ui.INK);
            g.fill(x, y + 11, x + w, y + 16, CARD);
            g.fill(x, y + 11, x + (int) (w * Math.abs(v[i]) / max * grown(120 + i * 120, 600)), y + 16, v[i] >= 0 ? skin().accent() : 0xFF8B8F9B);
            y += 21;
        }
        Ui.rule(g, x, x + w, y + 1);
        Ui.text(g, font, tr("income.profit"), x, y + 8, 50, Ui.INK);
        Ui.boldRight(g, font, signed(sum), x + w, y + 8, sum < 0 ? Ui.RED : skin().accent());
        y += 23;
        long deposits = s.stat(PlayerBankSnapshot.DEPOSITS), reserves = s.stat(PlayerBankSnapshot.RESERVES);
        long cover = deposits <= 0 ? 100 : reserves * 100 / deposits;
        Ui.wrap(g, font, tr("cover", cover), x, y, w, cover < 15 ? Ui.RED : Ui.INK, 1);
        Ui.wrap(g, font, tr(cover < 100 ? "cover.why" : "cover.full"), x, y + 11, w, Ui.INK_SOFT, 2);
        Ui.text(g, font, tr("free", money(s.stat(PlayerBankSnapshot.WITHDRAWABLE))), x, bottom - 53, w, Ui.INK_SOFT);
    }

    private void visitor(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int x = x1 - side() + 9, w = side() - 18;
        Ui.title(g, font, tr("client.balance"), x, top + 4, w, Ui.INK);
        Ui.big(g, font, money(s.balance()), x, top + 18, w, skin().accent());
        Ui.wrap(g, font, tr(s.client() ? "client.is_client" : "client.not_client"), x, top + 42, w, SOFT, 5);
        Ui.wrap(g, font, tr("prices_note"), x0, bandTop() + 6, x1 - side() - 10 - x0, Ui.INK_SOFT, 3);
    }
}

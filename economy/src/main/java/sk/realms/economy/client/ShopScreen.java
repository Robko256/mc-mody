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
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.commerce.Forecast;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.commerce.Wares;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Line;
import sk.realms.economy.net.CommerceSnapshot.More;
import sk.realms.economy.net.CommerceSnapshot.Panel;
import sk.realms.economy.net.CommerceSnapshot.View;

/**
 * Podnik na jednom okne (docs/economy/60): vľavo čo je na pulte a za koľko, pod tým čo zvolená cena spraví, vpravo šesť vecí, ktorými sa
 * podnik zlepšuje. Cena sa uloží sama, len čo hráč prestane písať. Kto podnik nevlastní, vidí ponuku a kupuje.
 */
public class ShopScreen extends WideScreen {
    /** Čo je otvorené v pravom stĺpci. */
    public enum Side { LIST, WAY, STAFF, ADVERT, QUALITY, TERMINAL, ACCOUNTANT, AUDIT, BRANCH, CLOSE, ADD }

    private static final int ROW = 23, WAIT = 12;
    private Side side = Side.LIST;
    private String selected = "";
    private int people = -1;
    private String wage = "", daily = "";
    private final Map<String, EditBox> prices = new LinkedHashMap<>();
    /** Napísané ceny, ktoré ešte neodišli na server, a tik, kedy odídu. */
    private final Map<String, Long> pending = new HashMap<>();
    /** Odoslané ceny, kým ich server nepotvrdí; bez nich by okno na chvíľu ukázalo starú. */
    private final Map<String, Long> sent = new HashMap<>();
    private int sendIn = -1;
    private @Nullable EditBox dailyBox, wageBox;
    /** Obrázok čísel v páse plynule dobieha skutočné. */
    private float shownPeople, shownMoney;

    public ShopScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "shop"); }

    // ---------------------------------------------------------------- ovládanie (aj pre snímky)

    public void select(String item) {
        if (item.equals(selected)) return;
        selected = item;
        daily = "";
        changed();
    }

    public void open(Side s) {
        side = s;
        people = -1;
        wage = "";
        changed();
    }

    /** Napíše cenu, akoby ju hráč naťukal. */
    public void price(String item, long price) {
        EditBox box = prices.get(item);
        if (box != null) box.setValue(Long.toString(price));
    }

    private @Nullable Line line() {
        View v = view();
        for (Line l : v.lines) if (l.item().equals(selected)) return l;
        return v.lines.isEmpty() ? null : v.lines.getFirst();
    }

    /** Cena, ktorú hráč práve vidí v políčku. */
    private long priceOf(Line l) { return pending.getOrDefault(l.item(), sent.getOrDefault(l.item(), l.price())); }

    private void flush() {
        sendIn = -1;
        pending.forEach((item, price) -> send(CommerceRequest.PRICE, item, 0, 0, price));
        sent.putAll(pending);
        pending.clear();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (sendIn > 0 && --sendIn == 0) flush();
    }

    @Override
    public void removed() {
        flush();
        super.removed();
    }

    /** Prehľad prišiel počas písania: okno ostane, zmenia sa len čísla. */
    @Override
    public void refreshView() {
        sent.clear();
        boolean writing = false;
        for (EditBox b : prices.values()) writing |= b.isFocused();
        View v = view();
        if (writing && v.mine && v.lines.size() == prices.size() && v.lines.stream().allMatch(l -> prices.containsKey(l.item()))) return;
        people = -1;
        super.refreshView();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox b : prices.values()) if (AmountInput.consumesKey(b, event)) return true;
        for (EditBox b : new EditBox[]{dailyBox, wageBox}) if (b != null && AmountInput.consumesKey(b, event)) return true;
        return super.keyPressed(event);
    }

    /** Koliesko nad riadkom mení cenu. */
    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (loaded() && view().mine && dy != 0 && x - leftPos < mid()) {
            int row = (int) Math.floor((y - topPos - rowsTop()) / ROW);
            if (row >= 0 && row < view().lines.size()) {
                step(view().lines.get(row), dy > 0 ? 1 : -1);
                return true;
            }
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    private void step(Line l, int dir) {
        long now = priceOf(l), by = now < 20 ? 1 : now < 100 ? 5 : now < 1_000 ? 25 : now < 10_000 ? 250 : 2_500;
        if (Minecraft.getInstance().hasShiftDown()) by *= 10;
        price(l.item(), Math.max(1, now + dir * by));
        selected = l.item();
    }

    // ---------------------------------------------------------------- rozmery

    private int mid() { return x0 + (x1 - x0) * 57 / 100; }
    private int right() { return mid() + 14; }
    private int rowsTop() { return top + 18; }
    private int bandTop() { return rowsTop() + Math.max(4, view().lines.size() + (view().lines.size() < ShopBook.MAX_PRODUCTS && !view().more.isEmpty() ? 1 : 0)) * ROW + 4; }
    private int nameWidth() { return Math.max(70, (mid() - x0) - 20 - 74 - 72); }
    private int priceX() { return x0 + 20 + nameWidth(); }

    // ---------------------------------------------------------------- tlačidlá

    @Override
    protected void wide(View v) {
        prices.clear();
        dailyBox = wageBox = null;
        if (!v.mine) {
            Line l = line();
            if (l == null) return;
            amountBox(right(), top + 92, 60, 4);
            box.setY(gy(top + 92));
            main = button(right(), top + 116, x1 - right(), 18, Component.empty(), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.BUY, line().item(), 0, 0, amount()));
            return;
        }
        int y = rowsTop();
        for (Line l : v.lines) {
            int x = priceX();
            button(x, y + 3, 15, 15, Component.literal("−"), UiButton.Kind.SECONDARY, () -> step(l, -1));
            EditBox b = addRenderableWidget(AmountInput.create(font, gx(x + 17), gy(y + 3), 38, 15));
            b.setHint(Component.empty());
            b.setValue(Long.toString(priceOf(l)));
            b.setResponder(s -> {
                long n = AmountInput.value(b);
                selected = l.item();
                if (n <= 0) return;
                pending.put(l.item(), n);
                sendIn = WAIT;
            });
            prices.put(l.item(), b);
            button(x + 57, y + 3, 15, 15, Component.literal("+"), UiButton.Kind.SECONDARY, () -> step(l, 1));
            y += ROW;
        }
        Line l = line();
        if (l != null) band(v, l);
        panel(v);
    }

    /** Ranný počet a tovar z batohu pre vybranú vec. */
    private void band(View v, Line l) {
        int y = bandTop() + 40, x = x0 + 8;
        if (daily.isEmpty()) daily = Integer.toString(l.refill());
        int lw = Ui.width(font, tr("every_morning").getString()) + 6;
        dailyBox = addRenderableWidget(AmountInput.create(font, gx(x + lw), gy(y), 36, 15));
        dailyBox.setHint(Component.empty());
        dailyBox.setMaxLength(4);
        dailyBox.setValue(daily);
        x += lw + 40;
        UiButton ok = button(x, y, 40, 15, tr("prepare"), UiButton.Kind.SECONDARY, () -> {
            long n = AmountInput.value(dailyBox);
            daily = "";
            send(CommerceRequest.DAILY, l.item(), 0, 0, n);
        });
        ok.active = false;
        dailyBox.setResponder(s -> {
            daily = s;
            ok.active = !s.isEmpty() && AmountInput.value(dailyBox) != l.refill();
        });
        x += 44;
        int room = mid() - x;
        if (l.carried() > 0) button(x, y, room, 15, tr("from_bag", l.carried()), UiButton.Kind.SECONDARY, () -> send(CommerceRequest.PUT, l.item(), 0, 0, l.carried()));
        else if (l.own() > 0) button(x, y, room, 15, tr("to_bag", l.own()), UiButton.Kind.SECONDARY, () -> send(CommerceRequest.TAKE, l.item(), 0, 0, l.own()));
        else button(x, y, room, 15, tr("drop"), UiButton.Kind.SECONDARY, () -> send(CommerceRequest.DROP, l.item(), 0, 0, 0));
    }

    private void panel(View v) {
        Panel p = v.panel;
        int x = right(), w = x1 - x;
        if (side != Side.LIST) button(x1 - 50, top - 1, 50, 14, tr("back"), UiButton.Kind.SECONDARY, () -> open(Side.LIST));
        switch (side) {
            case STAFF -> {
                if (people < 0) people = p.workers();
                if (wage.isEmpty()) wage = Long.toString(p.wage() > 0 ? p.wage() : p.usualWage());
                button(x + w - 74, top + 22, 16, 16, Component.literal("−"), UiButton.Kind.SECONDARY, () -> keep(() -> people = Math.max(0, people - 1)));
                button(x + w - 16, top + 22, 16, 16, Component.literal("+"), UiButton.Kind.SECONDARY, () -> keep(() -> people = Math.min(50, people + 1)));
                wageBox = addRenderableWidget(AmountInput.create(font, gx(x + w - 74), gy(top + 44), 74, 16));
                wageBox.setHint(Component.empty());
                wageBox.setValue(wage);
                main = button(x, top + 128, w, 18, tr("staff.save"), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.STAFF, "", people, 0, AmountInput.value(wageBox)));
                Runnable check = () -> main.active = (people != p.workers() || AmountInput.value(wageBox) != p.wage()) && (people == 0 || AmountInput.value(wageBox) > 0) && people + p.workers() > 0;
                wageBox.setResponder(s -> {
                    wage = s;
                    check.run();
                });
                check.run();
            }
            case QUALITY -> {
                if (p.equipmentCost() > 0) {
                    main = button(x, bottom - 20, w, 18, tr("equip", money(p.equipmentCost())), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.UPGRADE, "", 0, 0, 0));
                    main.active = v.balance >= p.equipmentCost();
                }
            }
            case TERMINAL -> {
                if (p.terminal()) return;
                main = button(x, top + 110, w, 18, tr("terminal.buy", money(p.terminalCost())), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.TERMINAL, "", 0, 0, 0));
                main.active = v.balance >= p.terminalCost();
            }
            case ACCOUNTANT -> main = button(x, top + 110, w, 18, p.accountant() ? tr("accountant.fire") : tr("accountant.hire", money(p.accountantWage())),
                    p.accountant() ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> send(CommerceRequest.ACCOUNTANT, "", 0, 0, 0));
            case AUDIT -> {
                main = button(x, bottom - 20, w, 18, tr(p.mark() < 0 ? "audit.go" : "audit.again", money(p.auditFee())), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.AUDIT, "", 0, 0, 0));
                main.active = v.balance >= p.auditFee();
            }
            case BRANCH -> {
                main = button(x, top + 88, w, 18, tr("branch.buy", money(p.branchCost())), UiButton.Kind.PRIMARY, () -> send(CommerceRequest.BRANCH, "", 0, 0, 0));
                main.active = v.balance >= p.branchCost();
            }
            case CLOSE -> {
                // Samotný panel je potvrdenie: hráč doň vošiel a vidí, čo sa stane.
                if (p.house()) {
                    button(x, bottom - 40, w, 18, tr("close.keep"), UiButton.Kind.DANGER, () -> send(CommerceRequest.CLOSE, "", 0, 0, 0)).active = p.debt() <= v.balance;
                    button(x, bottom - 18, w, 18, tr("close.raze"), UiButton.Kind.DANGER, () -> send(CommerceRequest.CLOSE, "", 1, 0, 0)).active = p.debt() <= v.balance;
                } else button(x, bottom - 18, w, 18, tr("close.go"), UiButton.Kind.DANGER, () -> send(CommerceRequest.CLOSE, "", 0, 0, 0)).active = p.debt() <= v.balance;
            }
            default -> { }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (v.mine || main == null || line() == null) return;
        long n = amount();
        main.active = n > 0 && n <= line().stock() && n * line().price() <= v.balance && !Wares.intangible(line().item());
        main.setMessage(n > 0 ? tr("buy_for", money(n * line().price())) : tr("buy"));
    }

    // ---------------------------------------------------------------- kreslenie

    /** Zvolený riadok a pás s odhadom sú pod políčkami a tlačidlami. */
    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (!loaded() || !view().mine) return;
        Line on = line();
        if (on == null) return;
        int y = rowsTop() + view().lines.indexOf(on) * ROW, b = bandTop();
        g.fill(x0 - 4, y, mid(), y + ROW - 1, 0x1CFFFFFF);
        g.fill(x0 - 4, y, x0 - 2, y + ROW - 1, skin().accent());
        g.fill(x0, b, mid(), b + 60, DARK);
        g.fill(x0, b, x0 + 2, b + 60, skin().accent());
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (!v.mine) {
            offer(g, v);
            return;
        }
        Panel p = v.panel;
        header(g, v.name, tr("under", p.came(), p.bought()).getString(), tr("today", signed(p.profit())).getString(), p.profit() < 0 ? Ui.RED : skin().accent());
        Ui.bold(g, font, tr("counter"), x0, top + 2, 120, Ui.INK_SOFT);
        int y = rowsTop();
        for (Line l : v.lines) {
            row(g, l, y);
            y += ROW;
        }
        if (v.lines.size() < ShopBook.MAX_PRODUCTS && !v.more.isEmpty()) {
            card(g, x0, y + 2, mid() - x0, ROW - 5, false, () -> open(Side.ADD));
            Ui.text(g, font, tr("add"), x0 + 8, y + 6, mid() - x0 - 10, side == Side.ADD ? skin().accent() : SOFT);
        }
        Line on = line();
        if (on != null) effect(g, on);
        else Ui.wrap(g, font, tr("nothing"), x0, bandTop(), mid() - x0, Ui.INK_SOFT, 3);
        if (bandTop() + 66 + Ui.LINE < bottom + 6) Ui.text(g, font, tr("any_number"), x0, bandTop() + 66, mid() - x0, Ui.INK_SOFT);
        if (bandTop() + 82 + 5 * 14 < bottom + 6) today(g, p, bandTop() + 84);
        Ui.bold(g, font, side == Side.LIST ? tr("firm") : tr("side." + side.name().toLowerCase(java.util.Locale.ROOT)), right(), top + 2, x1 - right() - 54, side == Side.LIST ? Ui.INK_SOFT : Ui.INK);
        side(g, v, p);
    }

    /** Dnešok v štyroch pásoch: čo prišlo a čo z toho odišlo. */
    private void today(GuiGraphicsExtractor g, Panel p, int y) {
        String[] names = {"sold", "goods", "wages", "running"};
        long max = Math.max(1, Math.max(p.flow().getFirst(), p.flow().get(1) + p.flow().get(2) + p.flow().get(3)));
        int nw = 62, bw = mid() - x0 - nw - 50, lost = p.left().get(0) + p.left().get(1) + p.left().get(2);
        Ui.bold(g, font, tr("so_far"), x0, y, 80, Ui.INK_SOFT);
        if (lost > 0) Ui.textRight(g, font, tr("left", p.left().get(0), p.left().get(1), p.left().get(2)).getString(), mid(), y, Ui.INK_SOFT);
        y += 14;
        for (int i = 0; i < names.length; i++) {
            long n = p.flow().get(i);
            Ui.text(g, font, Component.translatable("realms_economy.evening." + names[i]), x0, y + 1, nw - 4, SOFT);
            g.fill(x0 + nw, y, x0 + nw + bw, y + 10, CARD);
            g.fill(x0 + nw, y, x0 + nw + (int) (bw * n / max * grown(100 + i * 120, 600)), y + 10, i == 0 ? skin().accent() : 0xFF7D818C);
            Ui.boldRight(g, font, n == 0 ? money(0) : (i == 0 ? "+" : "−") + money(n), mid(), y + 1, Ui.INK);
            y += 14;
        }
    }

    private void row(GuiGraphicsExtractor g, Line l, int y) {
        zone(x0 - 4, y, priceX() - x0, ROW - 1, () -> select(l.item()));
        ware(g, l.item(), x0, y + 3, 16);
        int w = nameWidth() - 4;
        Ui.tight(g, font, item(l.item()), x0 + 21, y + 2, w, Ui.INK, Ui.BOLD);
        boolean out = l.stock() <= 0;
        Ui.tight(g, font, out ? tr("sold_out", l.missed()).getString() : tr("stock", l.stock(), l.sold()).getString(), x0 + 21, y + 12, w, out ? Ui.RED : Ui.INK_SOFT, Ui.BODY);
        int x = priceX() + 78, tw = mid() - x - 2;
        long made = Math.round(priceOf(l) - l.cost());
        Ui.tight(g, font, made >= 0 ? tr("made", money(made)).getString() : tr("lost", money(-made)).getString(), x, y + 2, tw, made > 0 ? Ui.INK : Ui.RED, Ui.BODY);
        Ui.tight(g, font, tr("elsewhere", money(l.usual())).getString(), x, y + 12, tw, Ui.INK_SOFT, Ui.BODY);
    }

    /** Čo spraví napísaná cena: veta, dve susedné ceny a krivka zisku s bodom, kde hráč práve je. */
    private void effect(GuiGraphicsExtractor g, Line l) {
        int y = bandTop() + 6, x = x0 + 9, curve = 64, w = mid() - x - curve - 10;
        Forecast f = l.forecast();
        long price = priceOf(l);
        if (f == null) return;
        double people = f.buyers(price);
        shownPeople += (float) (people - shownPeople) * 0.2F;
        shownMoney += (f.profit(price) - shownMoney) * 0.2F;
        if (Math.abs(people - shownPeople) < 0.6) shownPeople = (float) people;
        if (Math.abs(f.profit(price) - shownMoney) < 1.5) shownMoney = f.profit(price);
        Ui.tight(g, font, tr(shownMoney < 0 ? "effect.loss" : "effect", item(l.item()), money(price), Math.round(shownPeople), money(Math.abs(Math.round(shownMoney)))).getString(), x, y, w, Ui.INK, Ui.BOLD);
        long by = Math.max(1, price / 6), low = Math.max(1, price - by), high = price + by;
        Ui.tight(g, font, tr("beside", money(low), Math.round(f.buyers(low)), signed(f.profit(low))).getString(), x, y + 12, w, Ui.INK_SOFT, Ui.BODY);
        Ui.tight(g, font, tr("beside", money(high), Math.round(f.buyers(high)), signed(f.profit(high))).getString(), x, y + 22, w, Ui.INK_SOFT, Ui.BODY);
        // Krivka: vodorovne cena od 1 do trojnásobku bežnej, zvislo zisk.
        int cx = mid() - curve - 4, ch = 28, base = y + ch;
        long max = Math.max(price, Math.max(4, l.usual() * 5 / 2)), best = Math.max(1, f.profit(f.best()));
        int was = base;
        for (int i = 0; i <= curve; i += 2) {
            int h = base - (int) (ch * Math.max(0, f.profit(Math.max(1, max * i / curve))) / best);
            if (i > 0) Ui.segment(g, cx + i - 2, was, cx + i, h, 0x90FFFFFF);
            was = h;
        }
        int at = cx + (int) (curve * price / max), h = base - (int) (ch * Math.max(0, Math.min(best, f.profit(price))) / best);
        g.fill(at - 2, h - 2, at + 3, h + 3, skin().accent());
        g.fill(at, h + 3, at + 1, base + 1, (skin().accent() & 0xFFFFFF) | 0x80000000);
        Ui.text(g, font, tr("every_morning"), x0 + 8, bandTop() + 44, 120, SOFT);
    }

    // ---------------------------------------------------------------- pravý stĺpec

    private void side(GuiGraphicsExtractor g, View v, Panel p) {
        int x = right(), w = x1 - x, y = rowsTop();
        CompanyType type = CompanyType.valueOf(p.type());
        switch (side) {
            case LIST -> {
                String way = Trades.text(type, "way" + p.way());
                String[][] rows = {{"way", way, ""}, {"staff", p.workers() == 0 ? tr("staff.none").getString() : tr("staff.some", p.workers(), p.serves()).getString(), p.workers() == 0 ? tr("staff.add").getString() : tr("per_day", money(p.wage() * p.workers())).getString()},
                        {"advert", p.posterDays() > 0 ? tr("advert.poster", p.posterDays()).getString() : tr("advert.level." + Math.min(3, p.advert())).getString(), p.advert() == 0 ? tr("staff.add").getString() : tr("per_day", money(v.advertCost.get(p.advert()))).getString()},
                        {"quality", tr("quality.others", p.others()).getString(), p.quality() + " %"},
                        {"terminal", tr(p.terminal() ? "terminal.have" : "terminal.none").getString(), p.terminal() ? tr("have").getString() : money(p.terminalCost())},
                        {"accountant", tr(p.accountant() ? "accountant.have" : "accountant.none").getString(), p.accountant() ? tr("per_day", money(p.accountantWage())).getString() : tr("staff.add").getString()},
                        {"audit", p.mark() < 0 ? tr("audit.none").getString() : tr("audit.weak." + p.weak()).getString(), p.mark() < 0 ? money(p.auditFee()) : Character.toString("ABCDE".charAt(p.mark()))},
                        {"branch", tr("branch.count", p.places()).getString(), money(p.branchCost())},
                        {"close", tr("close.row").getString(), ""}};
                String[] icons = {"star", "people", "bell", "stats", "card", "scroll", "ballot", "house", "key"};
                int h = Math.min(30, (bottom - y) / rows.length);
                for (int i = 0; i < rows.length; i++) {
                    Side to = Side.values()[i + 1];
                    int at = y + i * h;
                    boolean hot = card(g, x, at, w, h - 3, false, () -> open(to));
                    if (hot) g.fill(x, at, x + 2, at + h - 3, skin().accent());
                    int k = Math.min(18, h - 9);
                    pic(g, HubPages.icon(icons[i]), x + 6, at + (h - 3 - k) / 2, k, k);
                    int rw = Ui.width(font, rows[i][2], Ui.BOLD);
                    Ui.boldRight(g, font, rows[i][2], x1 - 6, at + (h - 11) / 2, skin().accent());
                    Ui.tight(g, font, tr("side." + rows[i][0]).getString(), x + 12 + k, at + (h - 3) / 2 - 10, w - k - rw - 24, Ui.INK, Ui.BOLD);
                    Ui.tight(g, font, rows[i][1], x + 12 + k, at + (h - 3) / 2 + 1, w - k - rw - 24, Ui.INK_SOFT, Ui.BODY);
                }
            }
            case WAY -> {
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    option(g, x, y + i * 50, w, 46, Trades.text(type, "way" + i), Trades.text(type, "way" + i + ".text"), tr("way.effect." + i).getString(), i == p.way(), () -> send(CommerceRequest.WAY, "", n, 0, 0));
                }
            }
            case STAFF -> {
                Ui.text(g, font, tr("staff.count"), x, top + 26, w - 80, SOFT);
                Ui.snug(g, font, Integer.toString(people), x + w - 37, top + 26, 38, Ui.INK, Ui.BOLD);
                Ui.text(g, font, tr("staff.wage"), x, top + 48, w - 80, SOFT);
                Ui.text(g, font, tr("staff.usual", money(p.usualWage())), x, top + 66, w, Ui.INK_SOFT);
                Ui.wrap(g, font, tr("staff.text", p.serves()), x, top + 82, w, Ui.INK_SOFT, 4);
            }
            case ADVERT -> {
                for (int i = 0; i < v.advertCost.size(); i++) {
                    int n = i;
                    option(g, x, y + i * 36, w, 33, tr("advert.level." + i).getString(), "", i == 0 ? tr("advert.free").getString() : tr("per_day", money(v.advertCost.get(i))).getString(), i == p.advert(), () -> send(CommerceRequest.ADVERT, "", n, 0, 0));
                }
                Ui.wrap(g, font, tr("advert.text"), x, y + v.advertCost.size() * 36 + 4, w, Ui.INK_SOFT, 3);
            }
            case QUALITY -> {
                Ui.bar(g, x, y + 2, w, 8, p.quality() / 100.0, skin().accent());
                g.fill(x + w * p.others() / 100, y, x + w * p.others() / 100 + 2, y + 12, Ui.INK);
                Ui.text(g, font, tr("quality.me", p.quality(), p.others()), x, y + 15, w, Ui.INK_SOFT);
                for (int i = 0; i < v.materialsBps.size(); i++) {
                    int n = i;
                    option(g, x, y + 30 + i * 34, w, 31, tr("materials." + i).getString(), "", i == 0 ? tr("materials.base").getString() : tr("materials.more", percent(v.materialsBps.get(i))).getString(), i == p.materials(), () -> send(CommerceRequest.MATERIALS, "", n, 0, 0));
                }
                Ui.text(g, font, tr("equip.now", tr("equipment." + Math.min(3, p.equipment()))), x, bottom - 33, w, SOFT);
            }
            case TERMINAL -> Ui.wrap(g, font, tr(p.terminal() ? "terminal.on" : "terminal.text"), x, y + 4, w, SOFT, 7);
            case ACCOUNTANT -> Ui.wrap(g, font, tr("accountant.text"), x, y + 4, w, SOFT, 7);
            case AUDIT -> {
                for (int i = 0; i < 4; i++) {
                    int bx = x + i * (w + 4) / 4, bw = (w - 12) / 4;
                    boolean on = i == p.mark();
                    g.fill(bx, y, bx + bw, y + 30, on ? skin().accent() : CARD);
                    String s = Character.toString("ABCD".charAt(i));
                    Ui.big(g, font, s, bx + (bw - Ui.width(font, s, Ui.BIG)) / 2, y + 8, bw, on ? 0xFF16181D : Ui.INK_SOFT);
                }
                if (p.mark() < 0) {
                    Ui.wrap(g, font, tr("audit.text"), x, y + 40, w, SOFT, 6);
                    return;
                }
                int loan = sk.realms.economy.capital.AuditBook.LOAN_PCT[p.mark()] - 100, share = sk.realms.economy.capital.AuditBook.SHARE_PCT[p.mark()] - 100;
                Ui.text(g, font, tr("audit.loan"), x, y + 40, w - 50, SOFT);
                Ui.boldRight(g, font, (loan > 0 ? "+" : "") + loan + " %", x1, y + 40, Ui.INK);
                Ui.text(g, font, tr("audit.share"), x, y + 54, w - 50, SOFT);
                Ui.boldRight(g, font, (share > 0 ? "+" : "") + share + " %", x1, y + 54, Ui.INK);
                Ui.wrap(g, font, tr("audit.weak." + p.weak() + ".text"), x, y + 72, w, Ui.INK, 4);
                Ui.text(g, font, tr("audit.until", p.markDays()), x, bottom - 33, w, Ui.INK_SOFT);
            }
            case BRANCH -> {
                Ui.wrap(g, font, tr("branch.text"), x, y + 4, w, SOFT, 5);
            }
            case CLOSE -> {
                int at = y + 4;
                for (String k : new String[]{"money", "goods", "people", p.house() ? "house" : "counter"}) at += Ui.wrap(g, font, tr("close.what." + k), x, at, w, SOFT, 3) + 4;
                if (p.debt() > 0) Ui.wrap(g, font, tr(p.debt() > v.balance ? "close.debt.short" : "close.debt", money(p.debt())), x, at, w, p.debt() > v.balance ? Ui.RED : Ui.INK, 3);
            }
            case ADD -> {
                int h = Math.min(28, (bottom - y) / Math.max(1, v.more.size()));
                for (int i = 0; i < v.more.size(); i++) {
                    More m = v.more.get(i);
                    int at = y + i * h;
                    card(g, x, at, w, h - 3, false, () -> {
                        selected = m.item();
                        side = Side.LIST;
                        send(CommerceRequest.OFFER, m.item(), 0, 0, 0);
                    });
                    ware(g, m.item(), x + 5, at + (h - 19) / 2, 16);
                    Ui.tight(g, font, item(m.item()), x + 27, at + (h - 3) / 2 - 10, w - 90, Ui.INK, Ui.BOLD);
                    Ui.tight(g, font, tr("elsewhere", money(m.usual())).getString(), x + 27, at + (h - 3) / 2 + 1, w - 90, Ui.INK_SOFT, Ui.BODY);
                    Ui.boldRight(g, font, tr("about", signed(m.gain())).getString(), x1 - 6, at + (h - 11) / 2, m.gain() > 0 ? skin().accent() : Ui.INK_SOFT);
                }
            }
        }
    }

    /** Jedna z možností pod sebou: názov, veta a čo to spraví. */
    private void option(GuiGraphicsExtractor g, int x, int y, int w, int h, String name, String text, String effect, boolean on, Runnable action) {
        card(g, x, y, w, h, on, on ? null : action);
        Ui.tight(g, font, name, x + 7, y + 5, w - 14, on ? Ui.OUTLINE : Ui.INK, Ui.BOLD);
        if (!text.isEmpty()) Ui.wrap(g, font, Component.literal(text), x + 7, y + 16, w - 12, on ? 0xFF4A4D55 : Ui.INK_SOFT, h > 40 ? 2 : 1);
        Ui.tight(g, font, effect, x + 7, y + h - 12, w - 14, on ? 0xFFA0521F : skin().accent(), Ui.BODY);
    }

    // ---------------------------------------------------------------- zákazník

    private void offer(GuiGraphicsExtractor g, View v) {
        header(g, v.name, tr("offer").getString(), "", Ui.INK);
        Line on = line();
        if (on == null) {
            Ui.wrap(g, font, tr("empty_offer"), x0, top + 4, x1 - x0, Ui.INK_SOFT, 3);
            return;
        }
        int y = top + 2, w = mid() - x0;
        for (Line l : v.lines) {
            boolean sel = l == on;
            card(g, x0, y, w, 25, sel, () -> select(l.item()));
            ware(g, l.item(), x0 + 5, y + 4, 16);
            Ui.tight(g, font, item(l.item()), x0 + 28, y + 3, w - 90, sel ? Ui.OUTLINE : Ui.INK, Ui.BOLD);
            Ui.tight(g, font, (Wares.intangible(l.item()) ? tr("people_only") : l.stock() > 0 ? tr("on_counter", l.stock()) : tr("sold_out_short")).getString(), x0 + 28, y + 13, w - 90, sel ? 0xFF4A4D55 : Ui.INK_SOFT, Ui.BODY);
            Ui.boldRight(g, font, money(l.price()), mid() - 8, y + 8, sel ? Ui.OUTLINE : Ui.INK);
            y += 28;
        }
        ware(g, on.item(), right(), top + 4, 40);
        Ui.title(g, font, Component.literal(item(on.item())), right() + 50, top + 10, x1 - right() - 50, Ui.INK);
        Ui.text(g, font, tr("per_piece", money(on.price())), right() + 50, top + 26, x1 - right() - 50, Ui.INK_SOFT);
        Ui.text(g, font, tr("elsewhere", money(on.usual())), right(), top + 56, x1 - right(), Ui.INK_SOFT);
        Ui.label(g, font, tr("how_many"), right(), top + 82, x1 - right(), Ui.INK_SOFT);
    }
}

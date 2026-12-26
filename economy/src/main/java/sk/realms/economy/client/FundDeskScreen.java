package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import sk.realms.economy.invest.FundType;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.net.ExchangeSnapshot.Fund;
import sk.realms.economy.net.ExchangeSnapshot.Stock;
import sk.realms.economy.net.HubRequest;
import sk.realms.economy.world.HubService.Target;

/**
 * Fondy hráča na jednom okne (docs/economy/60): vľavo osem fondov s rizikom, v strede čo v ňom je v % a štyri poplatky, vpravo výsledok
 * proti mestu, ľudia a správa z burzy. Tri veľké fondy majú vlastnú hru, tu sa len vysvetlia a otvoria.
 */
public class FundDeskScreen extends PageScreen<ExchangeMenu> {
    private static final FundType[] SMALL = {FundType.MONEY, FundType.BOND, FundType.REAL_ESTATE, FundType.MIXED, FundType.EQUITY};
    private static final Target[] BIG = {Target.EQUITY, Target.HEDGE, Target.INFRA};
    private static final String[] ICONS = {"coins", "scroll", "house", "scales", "stats", "hammer", "cart", "road"};
    /** Riziko neotvoreného fondu: 1 pokojný, 2 stredný, 3 divoký. */
    private static final int[] RISK = {1, 1, 2, 2, 3, 3, 3, 2};
    private static final String[] FEES = {"entry", "manage", "perf", "exit"};
    private static final int[] COLORS = {0xFFFF9D45, 0xFFFFCB5C, 0xFFC86E58, 0xFF9094A8, 0xFF5F8FC9, 0xFFB98BC9, 0xFFE0C9A6, 0xFF8A5A44, 0xFFD7D9E0};
    private static final int CASH_COLOR = 0xFF555B68, WAIT = 14, SIDE = 134;
    /** Správy, ktoré hráč nechal tak (firma a deň). */
    private static final Set<String> DISMISSED = new HashSet<>();

    private int chosen = 4;
    private boolean adding;
    private int page;
    /** Kľúč je časť fondu alebo „#poradie“ poplatku. */
    private final Map<String, EditBox> boxes = new LinkedHashMap<>();
    private final Map<String, Long> pending = new LinkedHashMap<>(), sent = new HashMap<>();
    private int sendIn = -1;

    public FundDeskScreen(ExchangeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "funds"); }

    private ExchangeSnapshot.View view() { return menu.view(); }

    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected Skin skin() { return Skin.EXCHANGE; }
    @Override protected int wide() { return 640; }

    @Override
    protected Status message() {
        ExchangeSnapshot.View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    /** Nový prehľad: kým hráč píše, políčka sa nestavajú nanovo. */
    void updated() {
        for (EditBox b : boxes.values()) if (b.isFocused()) return;
        sent.clear();
        refreshView();
    }

    // ---------------------------------------------------------------- údaje

    private @Nullable Fund fund(int i) {
        if (i >= SMALL.length) return null;
        String id = view().focus + "_" + SMALL[i].key();
        for (Fund f : view().funds) if (f.id().equals(id)) return f;
        return null;
    }

    private @Nullable Fund fund() { return fund(chosen); }

    private static Component name(int i) { return tr0(i < SMALL.length ? "name." + SMALL[i].key() : "bigname." + BIG[i - SMALL.length].key()); }

    private static Component tr0(String key, Object... args) { return Component.translatable("realms_economy.funds." + key, args); }

    private int risk(int i) {
        Fund f = fund(i);
        return f == null ? RISK[i] : f.risk() <= 2 ? 1 : f.risk() <= 4 ? 2 : 3;
    }

    private @Nullable Stock stock(String id) {
        for (Stock s : view().stocks) if (s.id().equals(id)) return s;
        return null;
    }

    private Component part(String key) {
        if (key.equals(sk.realms.economy.invest.Fund.CASH) || sk.realms.economy.invest.Fund.KINDS.contains(key)) return tr("part." + key);
        Stock s = stock(key);
        return s == null ? tr("part.gone") : Component.translatable(s.npc() ? s.name() + ".short" : s.name());
    }

    private Map<String, Long> parts(Fund f) {
        Map<String, Long> m = new LinkedHashMap<>();
        f.parts().forEach((k, v) -> m.put(k, (long) v));
        sent.forEach((k, v) -> { if (!k.startsWith("#")) m.put(k, v); });
        pending.forEach((k, v) -> { if (!k.startsWith("#")) m.put(k, v); });
        return m;
    }

    private long cash(Fund f) { return 100 - parts(f).values().stream().mapToLong(Long::longValue).sum(); }

    private long fee(Fund f, int i) {
        String k = "#" + i;
        return pending.getOrDefault(k, sent.getOrDefault(k, (long) switch (i) { case 0 -> f.entryBps(); case 1 -> f.manageBps(); case 2 -> f.perfBps(); default -> f.exitBps(); }));
    }

    // ---------------------------------------------------------------- ovládanie

    private void send(int action, String id, String target, int a, long amount) {
        ClientPacketDistributor.sendToServer(new ExchangeRequest(menu.containerId, action, id, target, a, amount));
    }

    /** Vyberie fond podľa poradia v zozname (aj pre snímky). */
    public void choose(int i) {
        flush();
        sent.clear();
        chosen = i;
        adding = false;
        page = 0;
        rebuildWidgets();
    }

    public void add(boolean on) {
        flush();
        adding = on;
        page = 0;
        rebuildWidgets();
    }

    /** Napíše číslo, akoby ho hráč naťukal (aj pre snímky). */
    public void write(String key, long v) {
        EditBox b = boxes.get(key);
        if (b != null) b.setValue(key.startsWith("#") ? plain(v) : Long.toString(v));
    }

    private static String plain(long bps) { return new java.math.BigDecimal(bps).movePointLeft(2).stripTrailingZeros().toPlainString().replace('.', ','); }

    private void step(String key, int dir) {
        Fund f = fund();
        if (f == null) return;
        if (key.startsWith("#")) {
            long now = fee(f, key.charAt(1) - '0');
            write(key, Math.max(-InvestMarket.FEE_HARD, Math.min(InvestMarket.FEE_HARD, now + dir * (Math.abs(now) < 300 ? 10 : 100) * (minecraft.hasShiftDown() ? 10 : 1))));
        } else {
            long now = parts(f).getOrDefault(key, 0L);
            write(key, Math.max(0, Math.min(now + cash(f), now + dir * (minecraft.hasShiftDown() ? 1 : 5))));
        }
    }

    private void set(String key, long value) {
        pending.put(key, value);
        flush();
    }

    /** Najprv to, čo sa zmenšuje, aby na zvyšok bolo miesto. */
    private void flush() {
        sendIn = -1;
        Fund f = pending.isEmpty() ? null : fund();
        if (f != null) {
            List<String> keys = new ArrayList<>(pending.keySet());
            keys.sort(java.util.Comparator.comparingLong(k -> pending.get(k) - (k.startsWith("#") ? 0 : f.parts().getOrDefault(k, 0))));
            for (String k : keys) {
                if (k.startsWith("#")) send(ExchangeRequest.SET_FUND, f.id(), "", k.charAt(1) - '0', pending.get(k));
                else send(ExchangeRequest.PICK, f.id(), k, 0, pending.get(k));
            }
            sent.putAll(pending);
        }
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

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox b : boxes.values()) if (AmountInput.consumesKey(b, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy != 0) for (Map.Entry<String, EditBox> e : boxes.entrySet()) {
            EditBox b = e.getValue();
            if (x < b.getX() - 18 || x > b.getRight() + 18 || y < b.getY() - 2 || y > b.getBottom() + 2) continue;
            step(e.getKey(), dy > 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    // ---------------------------------------------------------------- rozmery a tlačidlá

    private int mx() { return x0 + SIDE + 8; }
    private int rx() { return x1 - (x1 - x0 - SIDE - 16) * 45 / 100; }
    private int mw() { return rx() - 8 - mx(); }
    private int feesTop() { return bottom - 46; }
    private int rowsTop() { return top + 52; }
    private int rowStep() { return Math.max(17, Math.min(20, (feesTop() - 26 - rowsTop()) / 8)); }
    private int rowsFit() { return Math.max(3, (feesTop() - 26 - rowsTop()) / rowStep() - 1); }

    @Override
    protected void widgets(int tab) {
        layout();
        boxes.clear();
        if (view().focus.isEmpty()) return;
        int x = mx() + 9, w = mw() - 18;
        if (chosen >= SMALL.length) {
            Target t = BIG[chosen - SMALL.length];
            main = button(x, bottom - 24, w, 18, tr("big.open"), UiButton.Kind.PRIMARY, () -> ClientPacketDistributor.sendToServer(new HubRequest(t.ordinal(), view().focus)));
            return;
        }
        Fund f = fund();
        if (f == null) {
            main = button(x, bottom - 24, w, 18, tr("open"), UiButton.Kind.PRIMARY, () -> send(ExchangeRequest.CREATE_FUND, view().focus, "", SMALL[chosen].ordinal(), 0));
            return;
        }
        if (adding) {
            button(x, bottom - 24, w, 18, tr("add.back"), UiButton.Kind.SECONDARY, () -> add(false));
            return;
        }
        List<String> keys = new ArrayList<>(parts(f).keySet());
        for (int i = 0; i < Math.min(rowsFit(), keys.size() - page * rowsFit()); i++) {
            String k = keys.get(page * rowsFit() + i);
            int y = rowsTop() + i * rowStep();
            button(x + w - 74, y, 15, 15, Component.literal("−"), UiButton.Kind.SECONDARY, () -> step(k, -1));
            button(x + w - 15, y, 15, 15, Component.literal("+"), UiButton.Kind.SECONDARY, () -> step(k, 1));
            box(k, x + w - 57, y, 40, parts(f).get(k), "[0-9]{0,3}");
        }
        button(x, feesTop() - 22, w, 16, tr("add"), UiButton.Kind.SECONDARY, () -> add(true));
        int cell = (w - 12) / 4;
        for (int i = 0; i < 4; i++) box("#" + i, x + i * (cell + 4), feesTop() + 25, cell, fee(f, i), PlayerBankScreen.NUMBER);
        ExchangeSnapshot.Stock hot = news(f);
        if (hot != null) {
            int nx = rx() + 9, nw = (x1 - rx() - 18 - 8) / 3;
            long now = parts(f).getOrDefault(hot.id(), 0L);
            button(nx, bottom - 22, nw, 16, tr("news.buy"), UiButton.Kind.SECONDARY, () -> more(f, hot.id(), now));
            button(nx + nw + 4, bottom - 22, nw, 16, tr("news.keep"), UiButton.Kind.SECONDARY, () -> {
                DISMISSED.add(hot.id() + view().day);
                rebuildWidgets();
            });
            button(nx + 2 * (nw + 4), bottom - 22, nw, 16, tr("news.sell"), UiButton.Kind.SECONDARY, () -> {
                DISMISSED.add(hot.id() + view().day);
                set(hot.id(), 0);
            });
        }
    }

    /** Dokúpi 10 bodov; keď fond nemá hotovosť, uberie z najväčšej inej časti. */
    private void more(Fund f, String id, long now) {
        DISMISSED.add(id + view().day);
        long free = cash(f), missing = 10 - free;
        if (missing > 0) {
            var big = parts(f).entrySet().stream().filter(e -> !e.getKey().equals(id)).max(Map.Entry.comparingByValue()).orElse(null);
            if (big != null) pending.put(big.getKey(), Math.max(0, big.getValue() - missing));
        }
        set(id, Math.min(100, now + 10));
    }

    private void box(String key, int x, int y, int w, long value, String filter) {
        boolean fee = key.startsWith("#");
        EditBox b = addRenderableWidget(new EditBox(font, gx(x), gy(y), w, 15, fee ? tr("fee." + FEES[key.charAt(1) - '0']) : part(key)));
        b.setMaxLength(7);
        b.setFilter(v -> v.matches(filter));
        b.setValue(fee ? plain(value) : Long.toString(value));
        b.setResponder(t -> {
            Fund f = fund();
            long n = PlayerBankScreen.parse(t, fee);
            if (f == null || n == PlayerBankScreen.BAD) return;
            pending.put(key, fee ? n : Math.min(n, parts(f).getOrDefault(key, 0L) + cash(f)));
            sendIn = WAIT;
        });
        boxes.put(key, b);
    }

    // ---------------------------------------------------------------- kreslenie

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (!loaded() || view().focus.isEmpty()) return;
        g.fill(mx(), top, mx() + mw(), bottom, CARD);
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        ExchangeSnapshot.View v = view();
        ExchangeSnapshot.Firm firm = v.firms.stream().filter(f -> f.id().equals(v.focus)).findFirst().orElse(null);
        if (firm == null) {
            Ui.wrap(g, font, tr("none"), x0, top, x1 - x0, Ui.INK_SOFT, 4);
            return;
        }
        long all = 0;
        for (Fund f : v.funds) if (f.id().startsWith(v.focus + "_")) all += f.assets();
        header(g, firm.name(), tr("under", money(all)).getString(), tr("week", signed(firm.earnedWeek())).getString(), firm.earnedWeek() < 0 ? Ui.RED : skin().accent());
        int h = (bottom - top + 3) / 8;
        for (int i = 0; i < 8; i++) {
            int at = i, y = top + i * h, ink = i == chosen ? 0xFF16181D : Ui.INK;
            card(g, x0, y, SIDE, h - 3, i == chosen, () -> choose(at));
            int s = Math.min(18, h - 9);
            pic(g, HubPages.icon(ICONS[i]), x0 + 6, y + (h - 3 - s) / 2, s, s);
            Ui.tight(g, font, name(i).getString(), x0 + 29, y + h / 2 - 11, SIDE - 32, ink, Ui.BOLD);
            int risk = risk(i);
            for (int k = 0; k < 3; k++) g.fill(x0 + 29 + k * 7, y + h / 2 + 3, x0 + 34 + k * 7, y + h / 2 + 8, k < risk ? i == chosen ? 0xFF33363F : skin().accent() : 0x40808590);
            Ui.text(g, font, i < SMALL.length && fund(i) == null ? tr("closed") : tr("risk." + risk), x0 + 53, y + h / 2 + 1, SIDE - 56, i == chosen ? 0xFF55585F : Ui.INK_SOFT);
        }
        if (chosen >= SMALL.length) big(g, chosen);
        else if (fund() == null) closed(g);
        else if (adding) adding(g, fund());
        else {
            middle(g, fund());
            chart(g, fund());
            people(g, fund());
        }
    }

    private int color(int i) { return COLORS[i % COLORS.length]; }

    /** Farebný pás zloženia; sadá si na miesto plynule. */
    private void band(GuiGraphicsExtractor g, java.util.Collection<Long> parts, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CASH_COLOR);
        float grow = grown(80, 500);
        long at = 0;
        int i = 0;
        for (long p : parts) {
            int a = x + (int) (w * Math.min(100, at) / 100 * grow), b = x + (int) (w * Math.min(100, at + p) / 100 * grow);
            if (b > a) g.fill(a, y, Math.max(a + 1, b - 1), y + h, color(i));
            at += p;
            i++;
        }
    }

    private void middle(GuiGraphicsExtractor g, Fund f) {
        int x = mx() + 9, w = mw() - 18;
        Ui.big(g, font, name(chosen).getString(), x, top + 6, w, Ui.INK);
        Map<String, Long> parts = parts(f);
        band(g, parts.values(), x, top + 31, w, 14);
        List<String> keys = new ArrayList<>(parts.keySet());
        int fit = rowsFit(), n = 0;
        for (int i = page * fit; i < Math.min(keys.size(), (page + 1) * fit); i++, n++) {
            int y = rowsTop() + n * rowStep();
            g.fill(x, y + 2, x + 6, y + 13, color(i));
            Ui.tight(g, font, part(keys.get(i)).getString(), x + 12, y + 4, w - 90, Ui.INK, Ui.BODY);
            Ui.textRight(g, font, "%", x + w - 21, y + 4, Ui.INK_SOFT);
        }
        int y = rowsTop() + n * rowStep();
        if (keys.size() > fit) {
            zone(x, y, w, 14, loud(() -> { flush(); page = (page + 1) * fit >= keys.size() ? 0 : page + 1; rebuildWidgets(); }));
            Ui.textRight(g, font, tr("more", keys.size() - fit).getString(), x + w, y + 4, skin().accent());
        }
        g.fill(x, y + 2, x + 6, y + 13, CASH_COLOR);
        Ui.text(g, font, part(sk.realms.economy.invest.Fund.CASH), x + 12, y + 4, 80, Ui.INK_SOFT);
        if (keys.size() <= fit) Ui.boldRight(g, font, cash(f) + " %", x + w - 21, y + 4, Ui.INK_SOFT);
        Ui.title(g, font, tr("fees"), x, feesTop() + 1, w, Ui.INK);
        int cell = (w - 12) / 4;
        for (int i = 0; i < 4; i++) {
            boolean high = fee(f, i) > InvestMarket.FUND_USUAL[i];
            Ui.tight(g, font, tr("fee." + FEES[i]).getString(), x + i * (cell + 4), feesTop() + 15, cell, high ? Ui.RED : Ui.INK_SOFT, Ui.BODY);
            Ui.textRight(g, font, "%", x + i * (cell + 4) + cell - 4, feesTop() + 29, Ui.INK_SOFT);
        }
    }

    /** Fond ešte nejestvuje: čo je zač a s čím začne. */
    private void closed(GuiGraphicsExtractor g) {
        int x = mx() + 9, w = mw() - 18;
        Ui.big(g, font, name(chosen).getString(), x, top + 6, w, Ui.INK);
        Ui.wrap(g, font, tr("desc." + SMALL[chosen].key()), x, top + 30, w, SOFT, 3);
        Map<String, Integer> start = sk.realms.economy.invest.Fund.start(SMALL[chosen]);
        band(g, start.values().stream().map(Integer::longValue).toList(), x, top + 66, w, 14);
        int i = 0;
        for (var e : start.entrySet()) {
            int y = top + 88 + i * 16;
            g.fill(x, y, x + 6, y + 11, color(i++));
            Ui.text(g, font, part(e.getKey()), x + 12, y + 2, w - 50, Ui.INK);
            Ui.boldRight(g, font, e.getValue() + " %", x + w, y + 2, Ui.INK);
        }
        Ui.wrap(g, font, tr("open.why"), rx() + 4, top + 6, x1 - rx() - 4, Ui.INK_SOFT, 6);
    }

    /** Čo sa dá do fondu pridať: druhy majetku a firmy z burzy. */
    private void adding(GuiGraphicsExtractor g, Fund f) {
        int x = mx() + 9, w = mw() - 18;
        Ui.big(g, font, tr("add").getString(), x, top + 6, w, Ui.INK);
        Ui.text(g, font, tr("add.from", cash(f)), x, top + 26, w, cash(f) <= 0 ? Ui.RED : Ui.INK_SOFT);
        List<String> all = new ArrayList<>(sk.realms.economy.invest.Fund.KINDS);
        for (Stock s : view().stocks) if (!s.halted()) all.add(s.id());
        all.removeAll(parts(f).keySet());
        int step = 18, fit = Math.max(1, (bottom - 32 - top - 40) / step), pages = Math.max(1, (all.size() + fit - 1) / fit);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < fit && page * fit + i < all.size(); i++) {
            String k = all.get(page * fit + i);
            int y = top + 40 + i * step;
            card(g, x, y, w, step - 2, false, cash(f) <= 0 ? null : () -> {
                set(k, Math.min(10, cash(f)));
                add(false);
            });
            Stock s = stock(k);
            Ui.text(g, font, part(k), x + 6, y + 4, w - 60, cash(f) <= 0 ? Ui.INK_SOFT : Ui.INK);
            if (s != null) Ui.textRight(g, font, signedPercent(s.week()), x + w - 6, y + 4, s.week() < 0 ? Ui.RED : skin().accent());
            else Ui.textRight(g, font, tr("add.kind").getString(), x + w - 6, y + 4, Ui.INK_SOFT);
        }
        if (pages > 1) {
            zone(x + w - 60, top + 6, 60, 14, loud(() -> page = (page + 1) % pages));
            Ui.textRight(g, font, tr("add.page", page + 1, pages).getString(), x + w, top + 10, skin().accent());
        }
        Ui.wrap(g, font, tr("add.why"), rx() + 4, top + 6, x1 - rx() - 4, Ui.INK_SOFT, 6);
    }

    private static String signedPercent(long bps) { return (bps > 0 ? "+" : bps < 0 ? "−" : "") + percent(Math.abs(bps)); }

    /** Tri veľké fondy: tri kroky a čo ťa zničí. */
    private void big(GuiGraphicsExtractor g, int i) {
        String k = BIG[i - SMALL.length].key();
        int x = mx() + 9, w = mw() - 18, y = top + 8;
        pic(g, HubPages.icon(ICONS[i]), x, y, 24, 24);
        Ui.tight(g, font, name(i).getString(), x + 31, y + 5, w - 31, Ui.INK, Ui.BIG);
        y += 34;
        Ui.wrap(g, font, tr("big." + k), x, y, w, SOFT, 2);
        y += 26;
        for (int n = 1; n <= 3; n++) {
            Ui.rule(g, x, x + w, y - 6);
            Ui.title(g, font, Component.literal(Integer.toString(n)), x, y, 12, skin().accent());
            Ui.wrap(g, font, tr("big." + k + "." + n), x + 18, y + 1, w - 18, Ui.INK, 2);
            y += 28;
        }
        int bx = rx(), bw = x1 - bx;
        pic(g, Trades.house(i == 7 ? sk.realms.economy.core.company.CompanyType.CONSTRUCTION : i == 6 ? sk.realms.economy.core.company.CompanyType.TRANSPORT
                : sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY), bx, top, bw, bw * 240 / 528);
        int ny = top + bw * 240 / 528 + 8;
        g.fill(bx, ny, x1, ny + 34, DARK);
        g.fill(bx, ny, bx + 2, ny + 34, Ui.RED);
        Ui.wrap(g, font, tr("big." + k + ".ruin"), bx + 10, ny + 7, bw - 18, Ui.INK, 2);
    }

    /** Hodnota fondu a celej burzy od rovnakého dňa. */
    private void chart(GuiGraphicsExtractor g, Fund f) {
        int x = rx(), w = x1 - x, h = Math.max(70, (bottom - top - 16) * 38 / 100);
        g.fill(x, top, x1, top + h, CARD);
        Ui.title(g, font, tr("result"), x + 9, top + 6, w - 18, Ui.INK);
        List<Long> nav = f.history(), index = view().index;
        int n = Math.min(nav.size(), index.size() + 1);
        if (n < 2) {
            Ui.wrap(g, font, tr("result.none"), x + 9, top + 24, w - 18, Ui.INK_SOFT, 3);
            return;
        }
        double[] mine = new double[n], city = new double[n];
        double level = 1, lo = 0, hi = 0.01;
        for (int i = 0; i < n; i++) {
            mine[i] = nav.get(nav.size() - n + i) / (double) nav.get(nav.size() - n) - 1;
            if (i > 0) level *= 1 + index.get(index.size() - n + i) / 10_000.0;
            city[i] = level - 1;
            lo = Math.min(lo, Math.min(mine[i], city[i]));
            hi = Math.max(hi, Math.max(mine[i], city[i]));
        }
        int gx0 = x + 9, gx1 = x1 - 66, y0 = top + 26, y1 = top + h - 9;
        int zero = y1 - (int) ((0 - lo) / (hi - lo) * (y1 - y0));
        g.fill(gx0, zero, gx1, zero + 1, 0x50FFFFFF);
        int cy = line(g, city, lo, hi, gx0, gx1, y0, y1, 0xFF8B90A2), my = line(g, mine, lo, hi, gx0, gx1, y0, y1, skin().accent());
        if (Math.abs(cy - my) < 11) {
            if (my <= cy) { my = (my + cy) / 2 - 5; cy = my + 11; }
            else { cy = (my + cy) / 2 - 5; my = cy + 11; }
        }
        Ui.tight(g, font, tr("result.mine", signedPercent(Math.round(mine[n - 1] * 1_000) * 10)).getString(), gx1 + 4, my - 4, 60, skin().accent(), Ui.BOLD);
        Ui.tight(g, font, tr("result.city", signedPercent(Math.round(city[n - 1] * 1_000) * 10)).getString(), gx1 + 4, cy - 4, 60, Ui.INK_SOFT, Ui.BODY);
    }

    /** Čiara sa pri otvorení dokreslí zľava; vráti výšku posledného bodu. */
    private int line(GuiGraphicsExtractor g, double[] v, double lo, double hi, int ax, int bx, int y0, int y1, int color) {
        int px = 0, py = 0;
        float shown = grown(150, 900) * (v.length - 1);
        for (int i = 0; i < v.length; i++) {
            int x = ax + i * (bx - ax - 2) / (v.length - 1), y = y1 - (int) ((v[i] - lo) / (hi - lo) * (y1 - y0));
            if (i > 0 && i <= Math.ceil(shown)) Ui.segment(g, px, py, x, y, color);
            px = x;
            py = y;
        }
        return py;
    }

    private void people(GuiGraphicsExtractor g, Fund f) {
        int x = rx() + 9, w = x1 - rx() - 18, y = top + Math.max(70, (bottom - top - 16) * 38 / 100) + 6, h = 66;
        g.fill(rx(), y, x1, y + h, CARD);
        Ui.title(g, font, tr("people", f.clients()), x, y + 6, w, Ui.INK);
        int joined = 0, left = 0;
        for (int i = 1; i < f.people().size(); i++) {
            int d = f.people().get(i) - f.people().get(i - 1);
            if (d > 0) joined += d;
            else left -= d;
        }
        String[] keys = {"put", "new", "left"}, vals = {money(f.assets()), "+" + joined, left == 0 ? "0" : "−" + left};
        int[] at = {0, w * 45 / 100, w * 75 / 100};
        for (int i = 0; i < 3; i++) {
            Ui.tight(g, font, tr("people." + keys[i]).getString(), x + at[i], y + 22, w * 3 / 10, Ui.INK_SOFT, Ui.BODY);
            Ui.tight(g, font, vals[i], x + at[i], y + 33, i == 0 ? w * 42 / 100 : w / 4, i == 2 && left > 0 ? Ui.RED : Ui.INK, Ui.BOLD);
        }
        int will = f.clients();
        for (ExchangeSnapshot.Offer o : view().offers) if (o.id().equals(f.id()) && o.kind().equals("fund")) will = o.clients();
        Ui.tight(g, font, tr(will > f.clients() ? "people.more" : will < f.clients() ? "people.less" : "people.same", will).getString(), x, y + 50, w, SOFT, Ui.BODY);
        y += h + 6;
        Stock hot = news(f);
        g.fill(rx(), y, x1, bottom, DARK);
        g.fill(rx(), y, rx() + 2, bottom, hot == null ? 0xFF555B68 : skin().accent());
        Ui.text(g, font, tr("news"), x, y + 7, w, hot == null ? Ui.INK_SOFT : skin().accent());
        if (hot == null) {
            Ui.wrap(g, font, tr(view().crisisBps < 0 ? "news.crisis" : view().crisisBps > 0 ? "news.boom" : "news.none"), x, y + 20, w, Ui.INK_SOFT, 3);
            return;
        }
        Ui.tight(g, font, tr(hot.day() < 0 ? "news.fell" : "news.rose", part(hot.id()), percent(Math.abs(hot.day()))).getString(), x, y + 19, w, Ui.INK, Ui.TITLE);
        Ui.wrap(g, font, tr("news.share", parts(f).getOrDefault(hot.id(), 0L)), x, y + 35, w, SOFT, 1);
    }

    /** Firma z fondu, ktorá sa dnes pohla o viac než 3 %. */
    private @Nullable Stock news(Fund f) {
        Stock best = null;
        for (String k : f.parts().keySet()) {
            Stock s = stock(k);
            if (s == null || Math.abs(s.day()) < 300 || DISMISSED.contains(k + view().day)) continue;
            if (best == null || Math.abs(s.day()) > Math.abs(best.day())) best = s;
        }
        return best;
    }
}

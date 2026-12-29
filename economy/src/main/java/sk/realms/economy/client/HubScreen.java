package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.net.CompanySnapshot;
import sk.realms.economy.net.HubRequest;
import sk.realms.economy.net.HubSnapshot.Firm;
import sk.realms.economy.net.HubSnapshot.Link;
import sk.realms.economy.net.HubSnapshot.Path;
import sk.realms.economy.net.HubSnapshot.Series;
import sk.realms.economy.net.HubSnapshot.Service;
import sk.realms.economy.net.HubSnapshot.Step;
import sk.realms.economy.net.HubSnapshot.View;
import sk.realms.economy.world.HubService.Target;
import sk.realms.economy.world.MarketTrend;

/**
 * Hlavné menu REALMS (docs/economy/58): vľavo časti, vpravo hneď ich stránky ako dlaždice. Stačí ukázať na časť a kliknúť na stránku.
 * Dole sú pripnuté stránky (pravý klik na dlaždicu). Otvára sa klávesom (predvolene B) kdekoľvek vo svete.
 */
public class HubScreen extends LedgerScreen<HubMenu> {
    public static final KeyMapping KEY = new KeyMapping("key.realms_economy.hub", GLFW.GLFW_KEY_B, KeyMapping.Category.INVENTORY);
    /** Krok sprievodcu je hotový; skryť alebo ukázať krok počas hry. */
    public static final KeyMapping KEY_DONE = new KeyMapping("key.realms_economy.guide_done", GLFW.GLFW_KEY_J, KeyMapping.Category.INVENTORY);
    public static final KeyMapping KEY_HIDE = new KeyMapping("key.realms_economy.guide_hide", GLFW.GLFW_KEY_H, KeyMapping.Category.INVENTORY);

    public static final String QUESTS = "quests", GUIDE = "guide", FIRMS = "firms", MONEY = "money", OTHER = "other";
    /** Stránky, ktoré menu kreslí samo: rady pre podnik a vývoj trhu. */
    public static final int TILES = 0, ADVICE = 1, MARKET = 2;
    private static final int GAP = 4, HOVER_TICKS = 2;

    /** Firma, ktorej karta sa má otvoriť hneď, ako príde register. */
    static String openFirm = "";
    /** Kde hráč menu opustil. */
    private static String section = QUESTS, firm = "";
    /** Časť, ktorá bola otvorená, než menu skúsilo začať na {@link HubPages#home}. */
    private static String last = QUESTS;

    /** Časť menu; {@code locked} = kľúč vety, prečo ešte nič neobsahuje. */
    private record Part(String id, Component name, Identifier icon, Skin skin, @Nullable String locked) { }

    /** Dlaždica: {@code id} na pripnutie (prázdne = nedá sa), {@code bar} 0–100 pás postupu, −1 bez neho. */
    private record Tile(String id, Component name, String note, Identifier icon, int tone, int bar, Runnable click) {
        Tile(String id, Component name, String note, Identifier icon, Runnable click) { this(id, name, note, icon, Ui.INK_SOFT, -1, click); }
    }

    /** Karta so stránkami pod sebou; {@code locked} = veta namiesto stránok. */
    private record Card(Component name, Identifier icon, List<Tile> pages, @Nullable String locked) { }

    private record Spot(int x, int y, int w, int h, String id) { }

    private final List<Spot> spots = new ArrayList<>();
    private int inner = TILES;
    private int desk, trend, trendPage, trendGroup, tip, tipScroll;
    private int firmScroll, stepScroll;
    private String path = "", step = "";
    private String over = "";
    private int overTicks;
    /** Rozmery v súradniciach okna: stĺpec častí a plocha stránok. */
    private int sideX, sideW, x0, x1, top, bottom;

    public HubScreen(HubMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "hub"); }

    /** Prišiel prehľad zo servera. */
    public static void updated() {
        if (Minecraft.getInstance().screen instanceof HubScreen screen) screen.refreshView();
    }

    /** Raz za tik klienta: klávesy, prechod na kartu vybranej firmy a na stránku, na ktorú hráč klikol. */
    static void tick(Minecraft mc) {
        boolean free = mc.player != null && mc.screen == null;
        while (KEY.consumeClick()) if (free) {
            if (!HubPages.home().isEmpty() && !section.equals(HubPages.home())) {
                last = section;
                section = HubPages.home();
            }
            send(Target.HUB, "");
        }
        while (KEY_HIDE.consumeClick()) if (free) send(Target.PATH_HUD, "");
        while (KEY_DONE.consumeClick()) {
            var now = GuideHudLayer.now();
            if (free && now != null && !now.chapter().isEmpty()) send(Target.PATH_MARK, now.chapter() + "|" + now.step());
        }
        if (!openFirm.isEmpty() && mc.screen instanceof CompanyScreen screen) {
            CompanySnapshot s = screen.getMenu().snapshot();
            if (s == null) return;
            for (int i = 0; i < s.companies().size(); i++) if (s.companies().get(i).id().equals(openFirm)) screen.select(i);
            openFirm = "";
        }
        if (mc.screen instanceof FramedScreen<?> screen) screen.land();
    }

    static void setup() { FramedScreen.home = () -> send(Target.HUB, ""); }

    public static void send(Target t, String id) {
        openFirm = t == Target.FIRM ? id : "";
        ClientPacketDistributor.sendToServer(new HubRequest(t.ordinal(), id));
    }

    private static void go(Target t, String id, int pages, Consumer<FramedScreen<?>> page) {
        FramedScreen.arrive(page, pages);
        send(t, id);
    }

    @Override protected boolean isHome() { return true; }
    @Override protected boolean fullPage() { return inner == TILES; }
    @Override protected int covered() { return 1; }
    @Override protected void goBack() { page(TILES); }
    @Override protected List<Component> tabs() { return List.of(inner == ADVICE ? tr("advice") : inner == MARKET ? tr("market") : title); }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view().balance; }
    @Override protected Skin skin() { return inner == TILES && loaded() ? part().skin() : Skin.BOOK; }

    @Override
    protected Status message() {
        View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    /** Rady majú vlastné rozloženie bez nadpisu strany: vľavo podnik, vpravo čo urobiť. */
    @Override protected Component subtitle() { return Component.empty(); }
    @Override protected Component heading() { return inner == ADVICE ? Component.empty() : super.heading(); }

    // ---------------------------------------------------------------- ovládanie (aj pre snímky)

    /** Stred {@code i}-tej nakreslenej dlaždice (snímky klikajú naozaj). */
    public double[] spot(int i) {
        Spot s = spots.get(i);
        return new double[] {leftPos + s.x + s.w / 2., topPos + s.y + s.h / 2.};
    }

    /** Otvorí časť menu ({@link #QUESTS}, {@link #GUIDE}, {@link #FIRMS}, {@link #MONEY} alebo časť iného modu). */
    public void open(String part) {
        inner = TILES;
        section = part;
        rebuildWidgets();
    }

    /** {@link #TILES}, {@link #ADVICE} alebo {@link #MARKET}. */
    public void page(int page) {
        inner = page;
        tip = tipScroll = 0;
        rebuildWidgets();
    }

    public void pickFirm(int i) {
        firm = menu.view().firms.get(i).id();
        rebuildWidgets();
    }

    /** Ukáže kroky cesty bez toho, aby ju hráč začal sledovať. */
    public void pickPath(String key) {
        path = key;
        step = "";
        stepScroll = 0;
        rebuildWidgets();
    }

    /** Vývoj trhu: skupina (mesto, tovar, akcie, fondy) a riadok v nej. */
    public void pickTrend(int group, int row) {
        inner = MARKET;
        trendGroup = group;
        trendPage = 0;
        trend = row;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Ukázanie na časť ju otvorí; krátke zdržanie, aby ju myš cestou k dlaždiciam neprepla. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (over.isEmpty() || over.equals(section)) {
            overTicks = 0;
            return;
        }
        if (++overTicks >= HOVER_TICKS) {
            overTicks = 0;
            open(over);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 1 && inner == TILES) {
            double mx = event.x() - leftPos, my = event.y() - topPos;
            for (Spot s : spots) {
                if (mx < s.x || mx >= s.x + s.w || my < s.y || my >= s.y + s.h) continue;
                click();
                send(Target.PIN, s.id);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return super.mouseScrolled(x, y, dx, dy);
        int by = dy < 0 ? 1 : -1;
        if (inner == ADVICE) tipScroll = Math.max(0, tipScroll + by);
        else if (inner == TILES && section.equals(GUIDE)) stepScroll = Math.max(0, stepScroll + by);
        else if (inner == TILES && section.equals(FIRMS)) firmScroll = Math.max(0, firmScroll + by);
        else return super.mouseScrolled(x, y, dx, dy);
        return true;
    }

    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F)); }

    private Runnable loud(Runnable action) {
        return () -> {
            click();
            action.run();
        };
    }

    // ---------------------------------------------------------------- čo je v menu

    private static Component name(String key) { return Component.translatable(key); }

    private List<Part> parts() {
        View v = menu.view();
        List<Part> out = new ArrayList<>(List.of(new Part(QUESTS, tr("part.quests"), HubPages.icon("quest"), Skin.BOOK, null),
                new Part(GUIDE, tr("part.guide"), HubPages.item(RealmsEconomy.MODID, "guide"), Skin.BOOK, null),
                new Part(FIRMS, tr("part.firms"), HubPages.item(RealmsEconomy.MODID, "venue_plan"), Skin.SHOP, null),
                new Part(MONEY, tr("part.money"), HubPages.item(RealmsEconomy.MODID, "banknote_100"), Skin.BANK, null)));
        for (HubPages.Section s : HubPages.sections()) {
            String locked = null;
            boolean any = false, open = false;
            for (HubPages.Window w : HubPages.windows(s.id())) {
                Service e = extra(v, w.entry);
                if (e == null) continue;
                if (!any) locked = w.entry + ".locked";
                any = true;
                open |= e.open();
            }
            if (any) out.add(new Part(s.id(), name(s.name()), s.icon(), s.skin(), open ? null : locked));
        }
        if (v.extras.stream().anyMatch(e -> HubPages.window(e.id()) == null)) out.add(new Part(OTHER, tr("part.other"), HubPages.icon("star"), Skin.BOOK, null));
        return out;
    }

    private Part part() {
        List<Part> all = parts();
        for (Part p : all) if (p.id().equals(section)) return p;
        section = section.equals(HubPages.home()) ? last : QUESTS;
        for (Part p : all) if (p.id().equals(section)) return p;
        section = QUESTS;
        return all.getFirst();
    }

    private static @Nullable Service extra(View v, String id) {
        for (Service s : v.extras) if (s.id().equals(id)) return s;
        return null;
    }

    /** Živá poznámka zo servera: „kľúč prekladu|doplnok“; {@code null} = dlaždica je skrytá. */
    private @Nullable String note(String id, String fallback) {
        String n = menu.view().notes.get(id);
        if (n == null) return fallback;
        if (n.equals("-")) return null;
        int cut = n.indexOf('|');
        return cut < 0 ? I18n.get(n) : I18n.get(n.substring(0, cut), (Object[]) n.substring(cut + 1).split("\\|"));
    }

    private void add(List<Tile> out, String id, Component name, String fallback, Identifier icon, Runnable click) {
        String note = note(id, fallback);
        if (note != null) out.add(new Tile(id, name, note, icon, loud(click)));
    }

    /** Stránky okna iného modu. */
    private List<Tile> pages(HubPages.Window w) {
        List<Tile> out = new ArrayList<>();
        Service s = extra(menu.view(), w.entry);
        if (s == null || !s.open()) return out;
        if (w.pages.isEmpty()) add(out, w.entry, name(w.entry), I18n.get(w.entry + ".short"), w.icon, () -> go(Target.EXTRA, w.entry, 0, x -> { }));
        for (HubPages.Page p : w.pages) add(out, w.entry + "#" + p.name(), name(p.name()), w.named ? I18n.get(w.entry) : "", p.icon(), () -> go(Target.EXTRA, w.entry, w.pages.size(), p.go()));
        return out;
    }

    /** Záložky okien Economy, ktoré majú vlastné dlaždice: kľúč názvu a ikona v poradí záložiek. */
    private static final Map<Target, String[][]> TABS = new LinkedHashMap<>();

    static {
        TABS.put(Target.FIRM, new String[][] {{"company.tab.result", "stats"}, {"company.tab.staff", "people"}, {"company.tab.info", "scroll"}, {"hub.tile.build", "house"}});
        TABS.put(Target.PLACE, new String[][] {{"place.tab.overview", "tent"}, {"place.tab.fees", "tax"}, {"place.tab.sellers", "people"}});
        TABS.put(Target.PRESS, new String[][] {{"press.tab.issue", "news"}, {"press.tab.ads", "tag"}, {"press.tab.sales", "coins"}, {"press.tab.staff", "people"}});
        TABS.put(Target.BUILDING, new String[][] {{"building.tab.run", "house"}, {"building.tab.access", "key"}, {"building.tab.log", "scroll"}});
        TABS.put(Target.CARD, new String[][] {{"ui.tab.card", "card"}, {"ui.tab.terminal", "tag"}, {"ui.tab.large", "coins"}, {"ui.tab.terms", "scroll"}});
        TABS.put(Target.LOANS, new String[][] {{"loan.tab.new", "plus"}, {"loan.tab.mine", "loan"}});
        TABS.put(Target.EXCHANGE, new String[][] {{"exchange.tab.stocks", "stats"}, {"exchange.tab.funds", "coins"}, {"exchange.tab.portfolio", "scroll"}, {"exchange.tab.broker", "people"}});
        TABS.put(Target.TRADE, new String[][] {{"tradeui.tab.prices", "tag"}, {"tradeui.tab.send", "cart"}, {"tradeui.tab.road", "road"}});
    }

    private static final Map<Target, String> ICONS = Map.of(Target.SHOP, "tent", Target.CARD, "card", Target.LOANS, "loan", Target.EXCHANGE, "stats", Target.TRADE, "cart", Target.OFFICE, "office", Target.HOLDING, "crown", Target.FUNDS, "stats", Target.WEALTH, "crown");

    /** Dlaždice jedného okna Economy; {@code who} = id firmy alebo prázdne. */
    private void window(List<Tile> out, Target t, String who, String from) {
        String[][] tabs = TABS.get(t);
        String tail = who.isEmpty() ? "" : "|" + who;
        if (tabs == null) { // okno bez vlastných dlaždíc: záložky ostanú v ňom
            String whole = I18n.get("realms_economy.hub.go." + t.key());
            int cut = whole.indexOf(':');
            add(out, t.key() + tail, Component.literal(cut < 0 ? whole : whole.substring(0, cut)), "", HubPages.icon(ICONS.getOrDefault(t, "coins")), () -> go(t, who, 0, x -> { }));
            return;
        }
        for (int i = 0; i < tabs.length; i++) {
            int at = i;
            String key = tabs[i][0];
            // Ľudí má podnik s pultom vo svojom okne.
            if (key.equals("company.tab.staff") && sells(who)) continue;
            if (key.equals("hub.tile.build")) {
                Firm f = firm(who);
                if (f == null || !f.builds() || !f.venue().isEmpty()) continue;
            }
            add(out, t.key() + "." + key.substring(key.lastIndexOf('.') + 1) + tail, name("realms_economy." + key), from, HubPages.icon(tabs[i][1]), () -> go(t, who, tabs.length, x -> x.selectTab(at)));
        }
    }

    private boolean sells(String id) {
        Firm f = firm(id);
        return f != null && f.links().stream().anyMatch(l -> l.target() == Target.SHOP.ordinal());
    }

    private @Nullable Firm firm(String id) {
        for (Firm f : menu.view().firms) if (f.id().equals(id)) return f;
        return null;
    }

    private @Nullable Firm firm() {
        Firm f = firm(firm);
        return f != null || menu.view().firms.isEmpty() ? f : menu.view().firms.getFirst();
    }

    private List<Tile> tiles(Firm f) {
        List<Tile> out = new ArrayList<>();
        for (int i = 0; i < menu.view().desks.size(); i++) {
            int at = i;
            var d = menu.view().desks.get(i);
            if (!d.id().equals(f.id())) continue;
            add(out, "advice|" + f.id(), tr("advice"), tr("note.advice", d.report().tips().size()).getString(), HubPages.icon("bulb"), () -> {
                desk = at;
                page(ADVICE);
            });
        }
        // Predajňa patrí dopredu, tá sa otvára najčastejšie.
        List<Link> links = new ArrayList<>(f.links());
        links.sort(java.util.Comparator.comparingInt(l -> l.target() == Target.SHOP.ordinal() ? 0 : l.target() == Target.BUILDING.ordinal() ? 2 : 1));
        for (Link l : links) {
            Target t = Target.values()[l.target()];
            // Veľké fondy sa otvárajú z okna Fondy.
            if (t == Target.EQUITY || t == Target.HEDGE || t == Target.INFRA) continue;
            String from = "realms_economy.hub.from." + t.key();
            window(out, t, l.id(), I18n.exists(from) ? I18n.get(from) : "");
        }
        return out;
    }

    private List<Card> money() {
        View v = menu.view();
        List<Card> out = new ArrayList<>();
        for (Service s : v.services) {
            Target t = Target.values()[s.target()];
            List<Tile> pages = new ArrayList<>();
            if (s.open()) window(pages, t, "", "");
            out.add(new Card(tr("go." + t.key()), HubPages.icon(ICONS.getOrDefault(t, "coins")), pages, s.open() ? null : "realms_economy.hub.go." + t.key() + ".locked"));
        }
        List<Tile> trends = new ArrayList<>();
        for (int i = 0; i < GROUPS.length; i++) {
            int at = i;
            add(trends, "market." + GROUPS[i], tr("trend.group." + GROUPS[i]), "", HubPages.icon("news"), () -> pickTrend(at, 0));
        }
        out.add(new Card(tr("market"), HubPages.icon("news"), trends, null));
        return out;
    }

    private List<Card> cards(String part) {
        List<Card> out = new ArrayList<>();
        for (HubPages.Window w : HubPages.windows(part)) {
            Service s = extra(menu.view(), w.entry);
            if (s != null) out.add(new Card(name(w.entry), w.icon, pages(w), s.open() ? null : w.entry + ".locked"));
        }
        return out;
    }

    /** Dlaždica podľa id, aby pripnutá vedela to isté čo pôvodná. */
    private Map<String, Tile> known() {
        Map<String, Tile> out = new HashMap<>();
        for (Firm f : menu.view().firms) for (Tile t : tiles(f)) {
            out.put(t.id(), new Tile(t.id(), t.name(), f.name(), t.icon(), t.click()));
        }
        for (Card c : money()) for (Tile t : c.pages()) out.put(t.id(), t);
        for (HubPages.Section s : HubPages.sections()) for (HubPages.Window w : HubPages.windows(s.id())) for (Tile t : pages(w)) out.put(t.id(), t);
        return out;
    }

    private Path path() {
        View v = menu.view();
        for (String key : List.of(path, v.chosen, v.tracked)) for (Path p : v.paths) if (p.key().equals(key)) return p;
        return v.paths.isEmpty() ? null : v.paths.getFirst();
    }

    private Path tracked() {
        for (Path p : menu.view().paths) if (p.key().equals(menu.view().tracked)) return p;
        return null;
    }

    private static final Map<String, String> PATH_ICONS = Map.of("realms_economy.guide.start", "coins", "realms_economy.guide.firm", "office", "realms_economy.guide.invest", "stats", "realms_economy.guide.big", "crown");

    /** Cesta cudzieho modu má ikonu svojej časti menu. */
    private static Identifier icon(Path p) {
        String own = PATH_ICONS.get(p.key());
        if (own != null) return HubPages.icon(own);
        String mod = p.key().substring(0, p.key().indexOf('.') + 1);
        for (HubPages.Section s : HubPages.sections()) if (s.name().startsWith(mod)) return s.icon();
        return HubPages.icon("quest");
    }

    private static Component goal(Path p) { return name(I18n.exists(p.key() + ".goal") ? p.key() + ".goal" : p.key() + ".tab"); }

    private @Nullable Step step(Path p) {
        for (String key : List.of(step, p.step())) for (Step s : p.steps()) if (s.key().equals(key)) return s;
        return p.steps().isEmpty() ? null : p.steps().getFirst();
    }

    // ---------------------------------------------------------------- rozmery

    private void layout() {
        int w = Math.min(width, 640), h = Math.min(height, 340);
        sideW = width < 450 ? 96 : 118;
        sideX = (width - w) / 2 - leftPos;
        x0 = sideX + sideW + (width < 450 ? 10 : 16);
        x1 = sideX + w - (width < 450 ? 8 : 16);
        int y = (height - h) / 2 - topPos;
        top = y + 40;
        bottom = y + h - 8;
    }

    /** Spodok stránok nad pripnutým riadkom. */
    private int floor() { return bottom - 26; }

    private int chipRows() { return (menu.view().paths.size() + 3) / 4; }
    private int stepsTop() { return top + chipRows() * 21 + 6; }
    private int stepsMid() { return x0 + (x1 - x0) / 2 + 4; }

    @Override
    protected void widgets(int tab) {
        View v = menu.view();
        if (inner == ADVICE) {
            var d = at(v.desks, desk);
            if (d == null || d.report().tips().isEmpty()) return;
            int on = Math.min(tip, d.report().tips().size() - 1);
            var t = d.report().tips().get(on);
            main = primary(PW, DeskPanel.action(t), () -> send(Target.ADVICE, on + "|" + d.id() + "|" + t.key()));
            main.active = t.go() != sk.realms.economy.commerce.Advisor.Go.NONE;
            return;
        }
        if (inner == MARKET) return;
        layout();
        part();
        if (section.equals(QUESTS)) {
            Path p = tracked();
            if (p == null) return;
            int w = Math.min(104, (x1 - x0 - 20) / 2), y = top + 42;
            if (p.open()) {
                button(x1 - w - 8, y, w, 16, tr("path.do"), UiButton.Kind.PRIMARY, () -> send(Target.PATH_DO, p.key()));
                button(x1 - 2 * w - 14, y, w, 16, tr("path.mark"), UiButton.Kind.SECONDARY, () -> send(Target.PATH_MARK, p.key() + "|" + p.step()));
            } else button(x1 - w - 8, y, w, 16, tr("path.mark"), UiButton.Kind.PRIMARY, () -> send(Target.PATH_MARK, p.key() + "|" + p.step()));
            return;
        }
        if (section.equals(GUIDE)) {
            Path p = path();
            Step s = p == null ? null : step(p);
            if (s == null || s.state() == Guide.INFO) return;
            int x = stepsMid(), w = x1 - x, half = (w - 4) / 2, y = bottom - 34;
            boolean open = s.open() && s.state() == Guide.TODO;
            if (s.state() != Guide.DONE) button(x, y, open ? half : w, 16, tr(s.state() == Guide.MINE ? "path.unmark" : "path.mark"), open || s.state() == Guide.MINE ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> send(Target.PATH_MARK, p.key() + "|" + s.key()));
            if (open) button(x + half + 4, y, w - half - 4, 16, tr("path.do"), UiButton.Kind.PRIMARY, () -> send(Target.PATH_DO, p.key() + "|" + s.key()));
        }
    }

    // ---------------------------------------------------------------- kreslenie

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        if (inner == TILES) {
            layout();
            skin().frame(g, 0xDC, 0xCC);
            g.fill(0, 0, leftPos + sideX + sideW, height, 0x90000000);
        }
        super.extractBackground(g, mouseX, mouseY, a);
    }

    private static void pic(GuiGraphicsExtractor g, Identifier art, int x, int y, int w, int h) { g.blit(art, x, y, x + w, y + h, 0, 1, 0, 1); }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        View v = menu.view();
        spots.clear();
        over = "";
        if (inner == ADVICE) {
            advice(g, v);
            return;
        }
        if (inner == MARKET) {
            market(g, v);
            return;
        }
        Part on = part();
        side(g, v, on);
        Ui.title(g, font, on.name(), x0, top - 24, x1 - x0 - 100, Ui.INK);
        purse(g, v);
        switch (on.id()) {
            case QUESTS -> quests(g, v);
            case GUIDE -> guide(g, v);
            case FIRMS -> firms(g, v);
            case MONEY -> cards(g, money());
            default -> other(g, v, on);
        }
        if (!on.id().equals(GUIDE)) pins(g, v);
        Status said = status();
        if (said != null) {
            String text = said.text().getString();
            int w = Math.min(x1 - x0, Ui.width(font, text) + 12);
            g.fill(x1 - w, top - 12, x1, top + 1, 0xF0121317);
            Ui.text(g, font, text, x1 - w + 6, top - 10, w - 12, said.ok() ? Ui.STAMP : Ui.RED);
        }
    }

    private void purse(GuiGraphicsExtractor g, View v) {
        String all = money(v.balance);
        int w = Ui.width(font, all, Ui.BOLD);
        // Klik na peniaze otvorí celý majetok.
        if (zone(x1 - w - 20, top - 28, w + 22, 16, loud(() -> go(Target.WEALTH, "", 0, s -> { })))) g.fill(x1 - w - 20, top - 28, x1 + 2, top - 12, 0x3CFFFFFF);
        pic(g, HubPages.item(RealmsEconomy.MODID, "banknote_100"), x1 - w - 17, top - 26, 14, 14);
        Ui.boldRight(g, font, all, x1, top - 23, Ui.INK);
        if (v.today != 0 && message() == null) Ui.textRight(g, font, tr("today", signed(v.today)).getString(), x1, top - 11, Ui.STAMP);
    }

    private void side(GuiGraphicsExtractor g, View v, Part on) {
        List<Part> all = parts();
        int from = top - 32, h = Math.min(31, (bottom - from) / all.size()), y = from;
        for (Part p : all) {
            boolean here = p.id().equals(on.id()), hot = zone(sideX, y, sideW, h - 2, loud(() -> open(p.id())));
            if (hot) over = p.id();
            if (here || hot) g.fill(sideX, y, sideX + sideW, y + h - 2, here ? 0x34FFFFFF : 0x18FFFFFF);
            if (here) g.fill(sideX, y, sideX + 3, y + h - 2, p.skin().accent());
            int k = Math.min(20, h - 6), mid = y + (h - 2) / 2;
            pic(g, p.icon(), sideX + 10, mid - k / 2, k, k);
            Ui.bold(g, font, p.name(), sideX + 16 + k, mid - 4, sideW - k - 26, here ? Ui.INK : p.locked() != null ? Ui.INK_DISABLED : 0xFFC9CCD2);
            if (p.id().equals(FIRMS) && v.firms.stream().anyMatch(f -> !f.alert().isEmpty())) g.fill(sideX + sideW - 9, mid - 2, sideX + sideW - 5, mid + 2, Ui.RED);
            y += h;
        }
    }

    private void tile(GuiGraphicsExtractor g, Tile t, int x, int y, int w, int h) {
        boolean hot = zone(x, y, w, h, t.click()), pinned = menu.view().pins.contains(t.id());
        g.fill(x, y, x + w, y + h, hot ? 0x3CFFFFFF : 0x1CFFFFFF);
        if (hot) g.fill(x, y + h - 2, x + w, y + h, skin().accent());
        int k = h >= 58 ? 24 : 16;
        pic(g, t.icon(), x + w - k - 5, y + 5, k, k);
        boolean one = t.note().isEmpty();
        Ui.tight(g, font, t.name().getString(), x + 6, y + h - (one ? 15 : 25), w - 10, Ui.INK, Ui.BOLD);
        if (!one) Ui.tight(g, font, t.note(), x + 6, y + h - 13, w - 10, t.tone(), Ui.BODY);
        if (t.bar() >= 0) Ui.bar(g, x, y + h - 2, w, 2, t.bar() / 100.0, Ui.STAMP);
        pin(g, t, x, y, hot, pinned);
        if (!t.id().isEmpty()) spots.add(new Spot(x, y, w, h, t.id()));
    }

    /** Špendlík v rohu: na dlaždici pod myšou a na pripnutej. */
    private void pin(GuiGraphicsExtractor g, Tile t, int x, int y, boolean hot, boolean pinned) {
        if (t.id().isEmpty() || !hot && !pinned) return;
        int c = pinned ? Ui.STAMP : Ui.INK_SOFT;
        g.fill(x + 5, y + 5, x + 9, y + 9, c);
        g.fill(x + 4, y + 9, x + 10, y + 10, c);
        g.fill(x + 6, y + 10, x + 8, y + 13, c);
    }

    private void grid(GuiGraphicsExtractor g, List<Tile> all, int x, int y, int w, int h, int cols, int max) {
        if (all.isEmpty()) return;
        int rows = (all.size() + cols - 1) / cols, tw = (w - (cols - 1) * GAP) / cols, th = Math.min(max, (h - (rows - 1) * GAP) / rows);
        for (int i = 0; i < all.size(); i++) tile(g, all.get(i), x + i % cols * (tw + GAP), y + i / cols * (th + GAP), tw, th);
    }

    /** Karty so stránkami pod sebou: celé okno je jedna karta, každý riadok jeden klik. */
    private void cards(GuiGraphicsExtractor g, List<Card> all) {
        int cols = all.size() > 6 ? 4 : 3, rows = (all.size() + cols - 1) / cols, w = (x1 - x0 - (cols - 1) * GAP) / cols, h = Math.min(108, (floor() - top - (rows - 1) * GAP) / rows);
        for (int i = 0; i < all.size(); i++) {
            Card c = all.get(i);
            int x = x0 + i % cols * (w + GAP), y = top + i / cols * (h + GAP);
            g.fill(x, y, x + w, y + h, 0x1CFFFFFF);
            pic(g, c.icon(), x + w - 19, y + 3, 14, 14);
            Ui.tight(g, font, c.name().getString(), x + 6, y + 5, w - 27, c.locked() == null ? Ui.INK : Ui.INK_SOFT, Ui.BOLD);
            if (c.locked() != null) {
                Ui.wrap(g, font, name(c.locked()), x + 6, y + 20, w - 10, Ui.INK_SOFT, Math.max(1, (h - 22) / Ui.LINE));
                continue;
            }
            int line = Math.min(14, (h - 20) / Math.max(1, c.pages().size())), at = y + 19;
            for (Tile t : c.pages()) {
                boolean hot = zone(x, at, w, line, t.click()), pinned = menu.view().pins.contains(t.id());
                if (hot) {
                    g.fill(x, at, x + w, at + line, 0x3CFFFFFF);
                    g.fill(x, at, x + 2, at + line, skin().accent());
                }
                Ui.tight(g, font, t.name().getString(), x + 6, at + (line - 9) / 2, w - 16, hot ? Ui.INK : 0xFFC9CCD2, Ui.BODY);
                if (pinned) g.fill(x + w - 8, at + line / 2 - 2, x + w - 4, at + line / 2 + 2, Ui.STAMP);
                spots.add(new Spot(x, at, w, line, t.id()));
                at += line;
            }
        }
    }

    /** Pripnuté stránky dole, vždy na jeden klik. */
    private void pins(GuiGraphicsExtractor g, View v) {
        int y = bottom - 18;
        Map<String, Tile> known = known();
        List<Tile> all = v.pins.stream().map(known::get).filter(java.util.Objects::nonNull).toList();
        if (all.isEmpty()) {
            Ui.text(g, font, tr("pin.hint"), x0, y + 5, x1 - x0, Ui.INK_SOFT);
            return;
        }
        int w = (x1 - x0 - 4 * GAP) / 5;
        for (int i = 0; i < all.size(); i++) {
            Tile t = all.get(i);
            int x = x0 + i * (w + GAP);
            boolean hot = zone(x, y, w, 18, t.click());
            g.fill(x, y, x + w, y + 18, hot ? 0x3CFFFFFF : 0x1CFFFFFF);
            pic(g, t.icon(), x + 3, y + 3, 12, 12);
            Ui.tight(g, font, t.name().getString(), x + 18, y + 5, w - 21, Ui.INK, Ui.BODY);
            spots.add(new Spot(x, y, w, 18, t.id()));
        }
    }

    /** Questy: hore krok, ktorý je na rade, pod ním čo v podnikoch horí a ostatné rozrobené cesty. */
    private void quests(GuiGraphicsExtractor g, View v) {
        Path p = tracked();
        int y = top;
        if (p != null) {
            g.fill(x0, y, x1, y + 64, 0x1CFFFFFF);
            g.fill(x0, y, x0 + 2, y + 64, Ui.STAMP);
            String key = p.key() + "." + p.step();
            Ui.text(g, font, tr("path.on", goal(p), p.done() + 1, p.all()), x0 + 9, y + 6, x1 - x0 - 16, Ui.INK_SOFT);
            Ui.title(g, font, name(key), x0 + 9, y + 18, x1 - x0 - 16, Ui.INK);
            if (I18n.exists(key + ".where")) Ui.tight(g, font, I18n.get(key + ".where"), x0 + 9, y + 32, x1 - x0 - 16, 0xFFC9CCD2, Ui.BODY);
            y += 68;
        }
        List<Tile> all = new ArrayList<>();
        if (v.firms.stream().anyMatch(f -> sells(f.id()))) all.add(new Tile("", tr("evening"), tr("evening.note").getString(), HubPages.icon("bulb"), loud(() -> go(Target.EVENING, "", 0, x -> { }))));
        for (Firm f : v.firms) {
            if (f.alert().isEmpty()) continue;
            boolean shop = f.links().stream().anyMatch(l -> l.target() == Target.SHOP.ordinal()) && !f.alert().equals("debt");
            all.add(new Tile("", Component.literal(f.name()), tr("alert." + f.alert() + ".short").getString(), HubPages.icon("bell"), Ui.RED, -1,
                    loud(() -> go(shop ? Target.SHOP : Target.FIRM, f.id(), shop ? 0 : 4, x -> { }))));
        }
        for (Path q : v.paths) {
            if (q == p || q.locked() || q.step().isEmpty()) continue;
            all.add(new Tile("", name(q.key() + "." + q.step()), goal(q).getString() + ", " + net.minecraft.client.resources.language.I18n.get("realms_economy.ui.page", q.done(), q.all()), icon(q), Ui.INK_SOFT, 100 * q.done() / Math.max(1, q.all()), loud(() -> {
                send(Target.PATH_TRACK, q.key());
                path = q.key();
                step = "";
                open(GUIDE);
            })));
        }
        for (int i = 0; i < v.desks.size() && all.size() < 6; i++) {
            var d = v.desks.get(i);
            if (d.report().tips().isEmpty() || !firmAlert(d.id()).isEmpty()) continue;
            int at = i;
            all.add(new Tile("", DeskPanel.text(d.report().tips().getFirst(), ""), d.name(), HubPages.icon("bulb"), loud(() -> {
                desk = at;
                page(ADVICE);
            })));
        }
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr(p == null ? "quests.none" : "quests.calm"), x0, y + 6, x1 - x0, Ui.INK_SOFT, 3);
            return;
        }
        List<Tile> show = all.size() > 6 ? all.subList(0, 6) : all;
        grid(g, show, x0, y, x1 - x0, floor() - y, show.size() > 4 ? 3 : 2, 52);
    }

    private String firmAlert(String id) {
        Firm f = firm(id);
        return f == null ? "" : f.alert();
    }

    /** Sprievodca: hore čo chce hráč robiť, vľavo kroky na odškrtnutie, vpravo ako na vybraný krok. */
    private void guide(GuiGraphicsExtractor g, View v) {
        Path on = path();
        if (on == null) return;
        int w = (x1 - x0 - 3 * GAP) / 4;
        for (int i = 0; i < v.paths.size(); i++) {
            Path p = v.paths.get(i);
            int x = x0 + i % 4 * (w + GAP), y = top + i / 4 * 21;
            boolean here = p == on, hot = zone(x, y, w, 18, loud(() -> {
                if (!p.step().isEmpty()) send(Target.PATH_TRACK, p.key());
                pickPath(p.key());
            }));
            g.fill(x, y, x + w, y + 18, here || hot ? 0x3CFFFFFF : 0x1CFFFFFF);
            Ui.bar(g, x, y + 16, w, 2, p.done() / (double) Math.max(1, p.all()), here ? Ui.STAMP : 0xFF8C7A52);
            Ui.snug(g, font, goal(p).getString(), x + w / 2, y + 4, w - 8, here ? Ui.INK : 0xFFC9CCD2, here ? Ui.BOLD : Ui.BODY);
        }
        int y = stepsTop(), mid = stepsMid(), rows = Math.max(1, (bottom - 14 - y) / 15), max = Math.max(0, on.steps().size() - rows);
        Step sel = step(on);
        int at = on.steps().indexOf(sel);
        // Bez výberu hráča je krok, ktorý je na rade, vždy na očiach.
        if (step.isEmpty() && stepScroll == 0 && at >= rows) stepScroll = at - rows / 2;
        stepScroll = Math.min(stepScroll, max);
        for (int i = 0; i < rows && i + stepScroll < on.steps().size(); i++) {
            Step s = on.steps().get(i + stepScroll);
            int cy = y + i * 15;
            String key = on.key() + "." + s.key();
            if (s.state() != Guide.INFO) zone(x0, cy, 16, 14, loud(() -> send(Target.PATH_MARK, on.key() + "|" + s.key())));
            boolean hot = zone(x0 + 16, cy, mid - x0 - 26, 14, loud(() -> {
                step = s.key();
                rebuildWidgets();
            }));
            if (s == sel || hot) g.fill(x0, cy, mid - 10, cy + 14, s == sel ? 0x34FFFFFF : 0x18FFFFFF);
            box(g, x0 + 4, cy + 3, s.state(), s.key().equals(on.step()));
            Ui.tight(g, font, I18n.get(key), x0 + 18, cy + 3, mid - x0 - 32, s.state() == Guide.TODO ? Ui.INK : Ui.INK_SOFT, s.key().equals(on.step()) ? Ui.BOLD : Ui.BODY);
        }
        if (max > 0) {
            int h = rows * 15, bar = Math.max(10, h * rows / on.steps().size());
            g.fill(mid - 7, y, mid - 5, y + h, 0x18FFFFFF);
            g.fill(mid - 7, y + (h - bar) * stepScroll / max, mid - 5, y + (h - bar) * stepScroll / max + bar, 0x60FFFFFF);
        }
        if (sel != null) {
            String key = on.key() + "." + sel.key();
            Ui.title(g, font, name(key), mid, y + 1, x1 - mid, Ui.INK);
            String state = sel.state() == Guide.MINE ? "path.by_you" : sel.state() == Guide.DONE ? "path.done" : sel.state() == Guide.INFO ? "path.tip" : sel.key().equals(on.step()) ? "path.now" : "";
            if (!state.isEmpty()) Ui.text(g, font, tr(state), mid, y + 14, x1 - mid, Ui.STAMP);
            int from = y + (state.isEmpty() ? 16 : 28);
            Ui.wrap(g, font, name(key + ".text"), mid, from, x1 - mid, 0xFFD9DAD6, Math.max(1, (bottom - (sel.state() == Guide.INFO ? 16 : 38) - from) / Ui.LINE));
        }
        int right = x1, ty = bottom - 11;
        zone(mid, ty - 2, x1 - mid, 13, loud(() -> send(Target.PATH_HUD, "")));
        g.fill(right - 22, ty - 1, right, ty + 9, v.hud ? Ui.STAMP : 0xFF3B3E46);
        g.fill(v.hud ? right - 10 : right - 20, ty + 1, v.hud ? right - 2 : right - 12, ty + 7, 0xFFFFFFFF);
        Ui.textRight(g, font, tr("path.hud").getString(), right - 27, ty, Ui.INK);
        Ui.text(g, font, tr("path.hint"), x0, ty, mid - x0 - 10, Ui.INK_SOFT);
    }

    /** Štvorček kroku: čaká, na rade, splnila hra (biely), odškrtol hráč (mosadzný); rada má len bodku. */
    private static void box(GuiGraphicsExtractor g, int x, int y, int state, boolean next) {
        if (state == Guide.INFO) {
            g.fill(x + 3, y + 3, x + 6, y + 6, Ui.INK_DISABLED);
            return;
        }
        boolean done = state != Guide.TODO;
        g.fill(x, y, x + 9, y + 9, next || state == Guide.MINE ? Ui.STAMP : 0xFF8A8E97);
        g.fill(x + 1, y + 1, x + 8, y + 8, done ? state == Guide.MINE ? Ui.STAMP : 0xFFD9DAD6 : 0xFF17181C);
        if (!done) return;
        for (int i = 0; i < 2; i++) g.fill(x + 2 + i, y + 4 + i, x + 3 + i, y + 6 + i, Ui.OUTLINE);
        for (int i = 0; i < 4; i++) g.fill(x + 4 + i - 1, y + 6 - i, x + 5 + i - 1, y + 8 - i, Ui.OUTLINE);
    }

    /** Podniky: hore firmy s ich budovou, dole všetko, čo sa dá s vybranou robiť. */
    private void firms(GuiGraphicsExtractor g, View v) {
        Firm on = firm();
        int lead = v.firms.isEmpty() ? 0 : 1, n = v.firms.size() + 1 + lead, cols = n > 3 ? 4 : 3, w = (x1 - x0 - (cols - 1) * GAP) / cols, h = Math.min(66, Math.max(44, (floor() - top) * 3 / 10));
        firmScroll = Math.min(firmScroll, Math.max(0, n - cols));
        for (int i = 0; i < cols && i + firmScroll < n; i++) {
            int x = x0 + i * (w + GAP);
            int at = i + firmScroll - lead;
            if (at < 0 || at == v.firms.size()) {
                // Prvé políčko sú všetky podniky naraz, posledné nový podnik.
                boolean empire = at < 0, hot = zone(x, top, w, h, loud(() -> go(empire ? Target.EMPIRE : Target.OPEN, "", 0, s -> { })));
                g.fill(x, top, x + w, top + h, hot ? 0x3CFFFFFF : 0x1CFFFFFF);
                pic(g, HubPages.icon(empire ? "crown" : "plus"), x + w / 2 - 8, top + h / 2 - 15, 16, 16);
                Ui.snug(g, font, tr(empire ? "empire" : "found").getString(), x + w / 2, top + h / 2 + 5, w - 8, Ui.INK, Ui.BOLD);
                continue;
            }
            Firm f = v.firms.get(at);
            boolean here = f == on, hot = zone(x, top, w, h, loud(() -> {
                firm = f.id();
                rebuildWidgets();
            }));
            g.fill(x, top, x + w, top + h, 0xFF22242B);
            if (f.venue().isEmpty()) pic(g, HubPages.item(RealmsEconomy.MODID, "venue_plan"), x + w - 25, top + 5, 20, 20);
            else {
                // Obrázok má pomer 300 : 192, prebytok sa oreže, aby sa budova nedeformovala.
                float want = w / (float) h, has = 300F / 192F, cut = want > has ? (1 - has / want) / 2 : (1 - want / has) / 2;
                Identifier art = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/venue/" + f.venue() + ".png");
                if (want > has) g.blit(art, x, top, x + w, top + h, 0, 1, cut, 1 - cut);
                else g.blit(art, x, top, x + w, top + h, cut, 1 - cut, 0, 1);
            }
            g.fillGradient(x, top, x + w, top + h, here || hot ? 0x180B0C0F : 0x800B0C0F, 0xF40B0C0F);
            if (here) g.fill(x, top + h - 2, x + w, top + h, skin().accent());
            boolean bad = !f.alert().isEmpty();
            Ui.tight(g, font, f.name(), x + 6, top + h - 26, w - 10, Ui.INK, Ui.BOLD);
            Ui.tight(g, font, bad ? tr("alert." + f.alert() + ".short").getString() : tr("week", signed(f.week())).getString(), x + 6, top + h - 14, w - 10, bad || f.week() < 0 ? Ui.RED : 0xFFC9CCD2, Ui.BODY);
        }
        if (on == null) {
            Ui.wrap(g, font, tr("no_firm"), x0, top + h + 10, x1 - x0, Ui.INK_SOFT, 6);
            return;
        }
        List<Tile> all = tiles(on);
        grid(g, all, x0, top + h + GAP + 2, x1 - x0, floor() - top - h - GAP - 2, all.size() > 15 ? 5 : 4, 62);
    }

    /** Časť iného modu: dlaždice, karty alebo veta, ako ju hráč získa. */
    private void other(GuiGraphicsExtractor g, View v, Part on) {
        if (on.id().equals(OTHER)) {
            List<Tile> all = new ArrayList<>();
            for (Service s : v.extras) {
                if (HubPages.window(s.id()) != null) continue;
                String key = s.id();
                all.add(new Tile("", name(key), I18n.get(key + (s.open() ? ".short" : ".locked")), HubPages.icon("star"), s.open() ? loud(() -> go(Target.EXTRA, key, 0, x -> { })) : () -> { }));
            }
            grid(g, all, x0, top, x1 - x0, floor() - top, 3, 62);
            return;
        }
        if (on.locked() != null) {
            Ui.wrap(g, font, name(on.locked()), x0, top + 4, Math.min(260, x1 - x0), Ui.INK, 6);
            return;
        }
        List<HubPages.Window> windows = HubPages.windows(on.id());
        if (windows.stream().anyMatch(w -> w.card)) {
            cards(g, cards(on.id()));
            return;
        }
        List<Tile> all = new ArrayList<>();
        for (HubPages.Window w : windows) all.addAll(pages(w));
        int x = x0;
        if (portrait(on)) {
            Tile look = all.removeFirst();
            int w = portraitW(), h = floor() - top;
            boolean hot = zone(x0, top, w, h, look.click());
            g.fillGradient(x0, top + h - 60, x0 + w, top + h, 0x000B0C0F, 0xF80B0C0F);
            if (hot) g.fill(x0, top + h - 2, x0 + w, top + h, skin().accent());
            Ui.tight(g, font, look.name().getString(), x0 + 7, top + h - (look.note().isEmpty() ? 16 : 26), w - 12, Ui.INK, Ui.BOLD);
            if (!look.note().isEmpty()) Ui.tight(g, font, look.note(), x0 + 7, top + h - 14, w - 12, Ui.INK_SOFT, Ui.BODY);
            pin(g, look, x0, top, hot, v.pins.contains(look.id()));
            spots.add(new Spot(x0, top, w, h, look.id()));
            x += w + GAP;
        }
        int cols = x > x0 ? all.size() > 12 ? 4 : 3 : all.size() > 9 ? 4 : 3;
        grid(g, all, x, top, x1 - x, floor() - top, cols, 76);
    }

    private boolean portrait(Part on) {
        for (HubPages.Window w : HubPages.windows(on.id())) {
            Service s = extra(menu.view(), w.entry);
            if (s != null && s.open()) return w.portrait;
        }
        return false;
    }

    private int portraitW() { return (x1 - x0) / 4; }

    /** Postava hráča patrí pod texty dlaždice, preto sa kreslí pred nimi. */
    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (inner != TILES || !loaded() || minecraft.player == null) return;
        Part on = part();
        if (on.locked() != null || !portrait(on)) return;
        int w = portraitW(), ax = leftPos + x0, ay = topPos + top, bx = ax + w, by = topPos + floor();
        g.pose().pushMatrix();
        g.pose().translate(-leftPos, -topPos);
        g.fillGradient(ax, ay, bx, by, 0x30FFFFFF, 0x10FFFFFF);
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, ax + 1, ay + 4, bx - 1, by - 4, Math.min(78, (by - ay) * 2 / 5), 0.0625F, Math.clamp(mouseX(), ax - 40, bx + 90), Math.clamp(mouseY(), ay + 30, by - 30), minecraft.player);
        g.pose().popMatrix();
    }

    // ---------------------------------------------------------------- rady a trh

    /** Rady: vľavo zisk a smer podniku, vpravo čo teraz urobiť. Podnik prepína riadok hore. */
    private void advice(GuiGraphicsExtractor g, View v) {
        var d = at(v.desks, desk);
        if (d == null) {
            Ui.wrap(g, font, tr("advice.none"), LX0, 24, PW, Ui.INK_SOFT, 5);
            return;
        }
        if (v.desks.size() > 1) {
            Ui.textRight(g, font, tr("advice.next").getString(), LX1, 34, Ui.STAMP);
            row(g, LX0 - 3, 30, PW + 6, 18, false, () -> pick(() -> { desk = (v.desks.indexOf(d) + 1) % v.desks.size(); tip = tipScroll = 0; }));
        }
        DeskPanel panel = new DeskPanel(this, font, skin().accent());
        panel.summary(g, d.report(), tr("advice.profit", d.name()), LX0, 20, PW, null);
        Ui.text(g, font, Component.translatable("realms_economy.seal.desk.todo"), RX0, 20, PW, Ui.INK_SOFT);
        List<sk.realms.economy.commerce.Advisor.Tip> tips = d.report().tips();
        tipScroll = panel.tips(g, tips, RX0, 38, PW, Ui.ACTION_Y - 5, Math.min(tip, Math.max(0, tips.size() - 1)), tipScroll, i -> pick(() -> tip = i));
    }

    private static final String[] GROUPS = {MarketTrend.CITY, MarketTrend.GOOD, MarketTrend.STOCK, MarketTrend.FUND};

    private static String trendName(Series s) {
        return switch (s.group()) {
            case MarketTrend.CITY -> Component.translatable("realms_economy.hub.trend." + s.name()).getString();
            case MarketTrend.GOOD -> item(s.name());
            case MarketTrend.FUND -> {
                int cut = s.name().indexOf('|');
                String firm = s.name().substring(cut + 1);
                yield Component.translatable(s.name().substring(0, cut)).getString() + (firm.isEmpty() ? "" : " · " + firm);
            }
            default -> Component.translatable(s.name()).getString();
        };
    }

    private static String trendValue(Series s, long v) {
        return switch (s.unit()) {
            case MarketTrend.PERCENT -> (v < 0 ? "−" : "") + percent(Math.abs(v));
            case MarketTrend.COUNT -> Long.toString(v);
            case MarketTrend.PRICE -> MarketScreen.price(v);
            default -> money(v);
        };
    }

    /** Zmena od prvej po poslednú hodnotu: pri percentách rozdiel v bodoch, inak v % z prvej hodnoty. */
    private static long trendChange(Series s) {
        if (s.values().size() < 2) return 0;
        long first = s.values().getFirst(), last = s.values().getLast();
        return s.unit() == MarketTrend.PERCENT ? last - first : first == 0 ? 0 : (last - first) * 10_000 / Math.abs(first);
    }

    /** Trh: vľavo čo sa dá sledovať (mesto, tovar, akcie, fondy), vpravo graf vývoja a zmena za zapísané dni. */
    private void market(GuiGraphicsExtractor g, View v) {
        int x = LX0;
        for (int i = 0; i < GROUPS.length; i++) {
            int n = i;
            Component name = tr("trend.group." + GROUPS[i]);
            int w = Ui.width(font, name.getString(), Ui.BOLD) + 8;
            boolean on = i == trendGroup;
            row(g, x, Ui.TOP - 2, w, 13, on, () -> pick(() -> { trendGroup = n; trendPage = 0; trend = 0; }));
            Ui.text(g, font, name, x + 4, Ui.TOP + 1, w, on ? Ui.INK : Ui.INK_SOFT);
            x += w + 2;
        }
        List<Series> all = v.market.stream().filter(s -> s.group().equals(GROUPS[trendGroup])).toList();
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("trend.none"), LX0, Ui.TOP + 20, PW, Ui.INK_SOFT, 4);
            return;
        }
        int rows = 7, top = Ui.TOP + 17;
        int p = pager(g, trendPage, all.size(), rows, 206, n -> trendPage = n);
        int sel = Math.min(trend, all.size() - 1);
        for (int i = 0; i < rows && p * rows + i < all.size(); i++) {
            int n = p * rows + i;
            Series s = all.get(n);
            long change = trendChange(s);
            String arrow = change > 0 ? "▲ " : change < 0 ? "▼ " : "";
            one(g, top + i * 19, trendName(s), s.values().isEmpty() ? "–" : arrow + trendValue(s, s.values().getLast()), change > 0 ? Ui.GREEN : change < 0 ? Ui.RED : Ui.INK, n == sel, () -> pick(() -> trend = n));
        }
        Series s = all.get(sel);
        label(g, tr("trend.group." + s.group()), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(trendName(s)), RX0, 33, PW, Ui.INK);
        if (s.values().isEmpty()) {
            Ui.wrap(g, font, tr("trend.wait"), RX0, 57, PW, Ui.INK_SOFT, 5);
            return;
        }
        long change = trendChange(s);
        big(g, trendValue(s, s.values().getLast()), tr("trend.now"), 57, Ui.INK);
        String delta = (change > 0 ? "+" : change < 0 ? "−" : "") + percent(Math.abs(change));
        Ui.text(g, font, tr(s.values().size() < 2 ? "trend.first" : "trend.change", delta, s.values().size()), RX0, 74, PW, change > 0 ? Ui.GREEN : change < 0 ? Ui.RED : Ui.INK_SOFT);
        long min = s.values().stream().mapToLong(Long::longValue).min().orElse(0), max = s.values().stream().mapToLong(Long::longValue).max().orElse(0);
        Ui.lineChart(g, s.values(), RX0, 92, RX1, 166, change < 0 ? Ui.RED : Ui.STAMP, false);
        Ui.text(g, font, tr("trend.days", s.values().size()), RX0, 170, PW / 2, Ui.INK_SOFT);
        Ui.textRight(g, font, tr("trend.today").getString(), RX1, 170, Ui.INK_SOFT);
        right(g, tr("trend.min"), trendValue(s, min), 184, Ui.INK);
        right(g, tr("trend.max"), trendValue(s, max), 184 + Ui.LINE, Ui.INK);
        Ui.wrap(g, font, tr("trend.hint." + s.group()), RX0, 208, PW, Ui.INK_SOFT, 2);
    }
}

package sk.realms.civilization.client;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Infra;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Priority;
import sk.realms.civilization.core.Recipe;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.RealmSnapshot;
import sk.realms.civilization.world.WorkService;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/**
 * Správa osady v spoločnom rámci REALMS. Podľa miesta, kde ju hráč otvoril, má iný rám a záložky: radnica a kronika
 * všetko, rysovacia doska stavby a plány, sklad zásoby s inventárom, kniha domácností obyvateľov domu.
 */
public class CivScreen extends FramedScreen<CivMenu> {
    public enum Tab { OVERVIEW, CITIZENS, WORK, SITES, CATALOG, STORE, MOVES, HOME, LAND, GUESTS, ROADS, FAMILY, EVENTS, MEMORIAL, GOODS, SUPPLY, MONEY, WAGES, TRADE, CADASTRE, EMPLOYER, TOWN, STEWARDS, UPKEEP, LAW, DEN, PEOPLE, SECRETS, CELLAR, LAB, STREETS, RIVALS, HOLDINGS, DEBTORS, REHAB, RAID, REALM, HAULS, NETHER }

    private static final int ROWS = 9, ROW_H = 15, COLS = 9, GRID_ROWS = 7, CELL = 19, GOOD_H = 18;
    private static final int[] TAKE = {1, 16, 64};

    private boolean built;
    private String typed = "";
    private int scroll;
    private @Nullable UUID citizen, site;
    private @Nullable ItemStackTemplate good;
    private @Nullable Focus viewed;
    private Blueprint.Kind kind = Blueprint.Kind.HOUSE;
    /** Ktorá podoba domu sa v katalógu ukazuje. */
    private int look;
    private boolean confirm;
    /** Podstránka záložky (plány v Stavbách, pozemky a hostia v Práci), {@code null} = záložka sama. */
    private @Nullable Tab sub;
    private @Nullable UUID work, zone, guest, road;
    private ZoneUse use = ZoneUse.WHEAT;
    /** Vybraný výrobok dielne a výber práce obyvateľa. */
    private @Nullable Recipe recipe;
    private boolean picking;
    private String search = "";
    final TerritoryMap map = new TerritoryMap();
    private final MoneyPages money = new MoneyPages(this);
    final TownPages town = new TownPages(this);
    private final DenPages den = new DenPages(this);
    private final RingPages ring = new RingPages(this);
    private final RealmPages realm = new RealmPages(this);
    /** Ťahaný pozemok: začiatok a koniec v blokoch. */
    int @Nullable [] drag;
    /** Čo ovplyvňuje tlačidlá; pri zmene sa ovládanie prestavia. */
    private String shape = "";

    public CivScreen(CivMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    // ------------------------------------------------------------------ rám a záložky

    private Place place() {
        CivSnapshot s = menu.snapshot();
        return s == null ? Place.CHRONICLE : Place.values()[Math.floorMod(s.place(), Place.values().length)];
    }

    List<Tab> tabNames() { return tabList(); }

    private List<Tab> tabList() {
        return switch (place()) {
            case BUILDER -> List.of(Tab.SITES, Tab.CATALOG, Tab.ROADS);
            case STORE -> List.of(Tab.STORE, Tab.MOVES, Tab.SUPPLY);
            case HOME -> List.of(Tab.HOME);
            case MEMORIAL -> List.of(Tab.MEMORIAL);
            case WORK -> {
                CivSnapshot.SiteLine x = hereLine(menu.snapshot());
                Blueprint b = x == null ? null : Blueprint.get(x.plan());
                yield b != null && b.kind().land() ? List.of(Tab.WORK, Tab.LAND) : b != null && b.kind().workshop() ? List.of(Tab.WORK, Tab.GOODS) : b != null && b.kind() == Blueprint.Kind.MARKET ? List.of(Tab.WORK, Tab.TRADE) : List.of(Tab.WORK);
            }
            case TAVERN -> List.of(Tab.GUESTS, Tab.WORK);
            case TREASURY -> List.of(Tab.MONEY, Tab.WAGES, Tab.TRADE, Tab.CADASTRE);
            case CADASTRE -> List.of(Tab.CADASTRE);
            case DEN, DEN_PEOPLE, DEN_SECRETS, DEN_CELLAR -> menu.snapshot() != null && menu.snapshot().owner() ? List.of(Tab.DEN, Tab.PEOPLE, Tab.SECRETS, Tab.CELLAR, Tab.DEBTORS, Tab.HOLDINGS) : List.of(Tab.DEN, Tab.PEOPLE);
            case LAB -> menu.snapshot() != null && menu.snapshot().owner() ? List.of(Tab.LAB, Tab.STREETS, Tab.RIVALS, Tab.HOLDINGS) : List.of(Tab.LAB);
            case REHAB -> List.of(Tab.REHAB, Tab.WORK);
            default -> List.of(Tab.OVERVIEW, Tab.CITIZENS, Tab.WORK, Tab.SITES, Tab.STORE, Tab.MONEY);
        };
    }

    private static CivSnapshot.@Nullable SiteLine hereLine(@Nullable CivSnapshot s) {
        if (s != null) for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(s.here())) return x;
        return null;
    }

    public Tab current() {
        CivSnapshot s = menu.snapshot();
        // Kým stráž búcha, kniha podsvetia ukazuje len rozhodnutie.
        if (s != null && s.ring().raid() > 0 && (skin() == Skin.VELVET)) return Tab.RAID;
        if (sub != null) return sub;
        return tabList().get(Math.min(tab(), tabList().size() - 1));
    }

    /** Klik na otvorenú záložku zavrie jej podstránku. */
    @Override
    public void selectTab(int index) {
        if (sub != null && index == tab()) page(null);
        else super.selectTab(index);
    }

    /** Otvorí záložku podľa mena (aj pre scenár snímok). */
    public void open(Tab t) {
        int i = tabList().indexOf(t);
        if (i >= 0) selectTab(i);
        else {
            Tab parent = t == Tab.CATALOG || t == Tab.ROADS ? Tab.SITES : t == Tab.FAMILY ? Tab.CITIZENS : t == Tab.EVENTS || TownPages.has(t) || RealmPages.has(t) || t == Tab.LAW ? Tab.OVERVIEW : t == Tab.WAGES || t == Tab.TRADE || t == Tab.CADASTRE ? Tab.MONEY : Tab.WORK;
            selectTab(tabList().indexOf(parent));
            page(t);
        }
    }

    void page(@Nullable Tab t) {
        sub = t;
        picking = false;
        scroll = 0;
        drag = null;
        rebuildWidgets();
    }

    @Override
    public void removed() {
        super.removed();
        map.close();
    }

    @Override protected boolean ready() { return built; }

    @Override
    protected List<Component> tabs() {
        if (menu.snapshot() == null) return List.of();
        return tabList().stream().map(t -> (Component) Component.translatable("realms_civilization.tab." + t.name().toLowerCase(java.util.Locale.ROOT))).toList();
    }

    @Override
    protected Skin skin() {
        return switch (place()) {
            case HALL, CADASTRE -> Skin.CITY;
            case TREASURY -> Skin.BANK;
            case BUILDER -> Skin.BOARD;
            case STORE, WORK, TAVERN -> Skin.TRADE;
            case DEN, DEN_PEOPLE, DEN_SECRETS, DEN_CELLAR, LAB -> Skin.VELVET;
            default -> Skin.BOOK;
        };
    }

    @Override
    protected Component heading() {
        Tab t = current();
        // Strana otvorená z dlaždice (Sídla, Správcovia, Mzdy…) nesie svoje meno, nie meno záložky, pod ktorú patrí.
        return t != null ? Component.translatable("realms_civilization.tab." + t.name().toLowerCase(java.util.Locale.ROOT)) : super.heading();
    }

    @Override
    protected Component subtitle() {
        CivSnapshot s = menu.snapshot();
        return s == null ? title : s.name().isEmpty() ? Component.translatable("realms_civilization.settlement.default", s.ownerName()) : Component.literal(s.name());
    }

    @Override
    protected List<Chip> chips() {
        CivSnapshot s = menu.snapshot();
        return s == null ? List.of() : List.of(new Chip(Component.translatable("realms_civilization.day", s.day()), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        CivSnapshot s = menu.snapshot();
        if (s != null && !s.notice().isEmpty()) return new Status(Component.translatable(s.notice()), false);
        return s == null || s.owner() ? null : new Status(Component.translatable("realms_civilization.not_owner", s.ownerName()), false);
    }

    @Override
    protected boolean showsInventory(int tab) { return place() == Place.STORE && current() == Tab.STORE; }

    @Override
    protected void beforeTabChange(int from, int to) {
        scroll = 0;
        confirm = false;
        picking = false;
        sub = null;
        drag = null;
    }

    void send(CivAction.Kind action, @Nullable UUID target, int amount, String text) {
        ClientPacketDistributor.sendToServer(CivAction.of(menu.containerId, action, target, amount, text));
    }

    // ------------------------------------------------------------------ výbery

    private CivSnapshot.@Nullable CitizenLine citizen(CivSnapshot s) {
        for (CivSnapshot.CitizenLine c : s.citizens()) if (c.id().equals(citizen)) return c;
        List<CivSnapshot.CitizenLine> found = found(s);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Obyvatelia podľa hľadaného mena alebo práce. */
    private List<CivSnapshot.CitizenLine> found(CivSnapshot s) {
        String q = plain(search);
        return q.isEmpty() ? s.citizens() : s.citizens().stream().filter(c -> plain(c.name()).contains(q) || plain(tr(Job.values()[c.job()].translationKey(c.female()))).contains(q)).toList();
    }

    /** Hľadanie bez ohľadu na diakritiku a veľkosť písmen. */
    private static String plain(String s) { return Normalizer.normalize(s.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT); }

    private CivSnapshot.@Nullable WorkLine work(CivSnapshot s) {
        for (CivSnapshot.WorkLine w : s.works()) if (w.id().equals(work)) return w;
        for (CivSnapshot.WorkLine w : s.works()) if (w.id().equals(s.here())) return w;
        return s.works().isEmpty() ? null : s.works().getFirst();
    }

    static @Nullable Blueprint plan(CivSnapshot s, UUID siteId) {
        for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(siteId)) return Blueprint.get(x.plan());
        return null;
    }

    private CivSnapshot.@Nullable ZoneLine zone(CivSnapshot s) {
        for (CivSnapshot.ZoneLine z : s.zones()) if (z.id().equals(zone)) return z;
        return null;
    }

    private CivSnapshot.@Nullable GuestLine guest(CivSnapshot s) {
        for (CivSnapshot.GuestLine v : s.guests()) if (v.id().equals(guest)) return v;
        return s.guests().isEmpty() ? null : s.guests().getFirst();
    }

    /** Stavba, na ktorej človek robí, stojí pre chýbajúci materiál. */
    private boolean waiting(UUID site) {
        CivSnapshot s = menu.snapshot();
        if (s != null) for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(site)) return x.status() == sk.realms.civilization.core.Site.Status.WAITING_MATERIAL.ordinal();
        return false;
    }

    private CivSnapshot.@Nullable SiteLine site(CivSnapshot s) {
        for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(site)) return x;
        return s.sites().isEmpty() ? null : s.sites().getFirst();
    }

    private CivSnapshot.@Nullable StockLine good(CivSnapshot s) {
        for (CivSnapshot.StockLine l : s.stock()) if (l.item().equals(good)) return l;
        return null;
    }

    private Focus viewed(CivSnapshot s) { return viewed == null ? Focus.values()[s.focus()] : viewed; }

    private String shape(CivSnapshot s) {
        CivSnapshot.CitizenLine c = citizen(s);
        CivSnapshot.SiteLine x = site(s);
        CivSnapshot.StockLine g = good(s);
        return s.place() + "|" + s.owner() + s.mode() + s.auto() + s.focus() + s.focusLocked() + "|" + (c == null ? "" : c.id().toString() + c.job() + c.chosen())
                + "|" + (x == null ? "" : x.id().toString() + x.state() + s.sites().indexOf(x)) + s.sites().size() + "|" + (g == null ? "" : g.item() + ":" + Math.min(64, g.count()))
                + "|" + workShape(s) + "|" + money.shape(s) + "|" + town.shape(s) + "|" + den.shape(s) + "|" + ring.shape(s) + "|" + realm.shape(s);
    }

    // Prístup pre stránky peňazí (MoneyPages).
    UiButton add(int x, int y, int w, int h, Component text, UiButton.Kind kind, Runnable action) { return button(x, y, w, h, text, kind, action); }
    void refresh() { rebuildWidgets(); }
    net.minecraft.client.gui.Font font() { return font; }
    boolean onPage() { return sub != null; }
    boolean confirm() { return confirm; }
    void confirm(boolean on) { confirm = on; }
    int scrolled() { return scroll; }
    boolean over(int x0, int y0, int x1, int y1) { return mouseX() >= leftPos + x0 && mouseX() < leftPos + x1 && mouseY() >= topPos + y0 && mouseY() < topPos + y1; }
    /** Pre scenár snímok: vyberie tovar v Obchode alebo parcelu v Katastri. */
    /** Pre scenár snímok: režim mapy mesta (štvrť, hradby, vlastná budova, hranice), výber správcu a ťahaná plocha. */
    public void showTown(String mode, sk.realms.civilization.core.Admin.@Nullable Office pick, int... area) {
        drag = area.length == 4 ? area : null;
        town.show(TownPages.Mode.valueOf(mode), pick);
    }
    /** Pre scenár snímok: vybraný človek alebo tajomstvo paláca, prípadne nábor. */
    public void showRival(int rival) { ring.show(rival); }
    /** Pre scenár snímok: výber druhu nového sídla, vybrané sídlo a tovar. */
    public void showRealm(boolean founding, int place, int good) { realm.show(menu.snapshot(), founding, place, good); }

    public void showDen(@Nullable UUID pick, boolean hire) { den.show(pick, hire); }
    /** Otvorí výber firmy, ktorej stavba {@code site} patrí. */
    void employer(UUID site) {
        work = site;
        page(Tab.EMPLOYER);
    }
    public void showDeal(int row) { money.show(menu.snapshot(), row, -1); }
    public void showParcel(int row) { money.show(menu.snapshot(), -1, row); }

    EditBox field(int x, int y, int w, int h, String label, int max, String value, Consumer<String> responder) {
        EditBox box = addRenderableWidget(new EditBox(font, gx(x), gy(y), w, h, Component.translatable(label)));
        box.setMaxLength(max);
        box.setHint(Ui.hint(Component.translatable(label)));
        box.setValue(value);
        box.setResponder(responder);
        return box;
    }

    private CivSnapshot.@Nullable RoadLine road(CivSnapshot s) {
        for (CivSnapshot.RoadLine r : s.roads()) if (r.id().equals(road)) return r;
        return null;
    }

    /** Pre scenár snímok: vyberie cestu podľa poradia. */
    public void showRoad(int row) {
        road = row < 0 || row >= menu.snapshot().roads().size() ? null : menu.snapshot().roads().get(row).id();
        rebuildWidgets();
    }

    private String workShape(CivSnapshot s) {
        CivSnapshot.WorkLine w = work(s);
        CivSnapshot.GuestLine v = guest(s);
        return (w == null ? "" : w.id().toString() + w.wanted() + w.drink() + w.craft().priority() + w.craft().level() + (w.craft().digging() > 0) + (current() == Tab.GOODS ? s.materials().hashCode() : "")) + s.works().size() + "|" + s.zones().size() + (zone(s) == null) + "|" + s.roadStyle() + s.roads().size() + (road(s) == null) + "|" + (v == null ? "" : v.id().toString() + (v.have() >= v.count()));
    }

    /** Pre scenár snímok: vyberie pracovisko podľa druhu a pozemok na ňom. */
    public void showWork(Blueprint.Kind kind, int zoneRow) {
        CivSnapshot s = menu.snapshot();
        for (CivSnapshot.WorkLine w : s.works()) if (plan(s, w.id()) != null && plan(s, w.id()).kind() == kind) work = w.id();
        List<CivSnapshot.ZoneLine> own = s.zones().stream().filter(z -> z.site().equals(work)).toList();
        zone = zoneRow < 0 || zoneRow >= own.size() ? null : own.get(zoneRow).id();
        rebuildWidgets();
    }

    private CivSnapshot.@Nullable SiteLine line(CivSnapshot s, UUID id) {
        for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(id)) return x;
        return null;
    }

    /** Výrobky vybranej dielne. */
    private List<Recipe> goods(CivSnapshot s) {
        CivSnapshot.WorkLine w = work(s);
        Blueprint b = w == null ? null : plan(s, w.id());
        return b == null || !b.kind().workshop() ? List.of() : Recipe.of(b.kind().job());
    }

    private @Nullable Recipe recipe(CivSnapshot s) {
        List<Recipe> all = goods(s);
        return all.contains(recipe) ? recipe : all.isEmpty() ? null : all.getFirst();
    }

    /** O koľko mení cieľ jedno kliknutie. */
    private static int step(Recipe r) { return r.target >= 64 ? 32 : r.target >= 16 ? 8 : 2; }

    /** Pre scenár snímok: vyberie výrobok a otvorí výber práce obyvateľa. */
    public void showGood(int row) {
        List<Recipe> all = goods(menu.snapshot());
        recipe = all.isEmpty() ? null : all.get(Math.min(row, all.size() - 1));
        rebuildWidgets();
    }

    public void showJobs() {
        picking = true;
        rebuildWidgets();
    }

    /** Pre scenár snímok: vyberie človeka s najväčšou rodinou alebo dieťa. */
    public void showParent() {
        CivSnapshot s = menu.snapshot();
        s.citizens().stream().max(java.util.Comparator.comparingInt(c -> kin(s, c).size())).ifPresent(c -> citizen = c.id());
    }

    public void showPerson(UUID id) { citizen = id; }

    public void showChild() { menu.snapshot().citizens().stream().filter(c -> c.age() < Citizen.ADULT && c.age() >= Citizen.SCHOOL_AGE).findFirst().ifPresent(c -> citizen = c.id()); }

    /** Pre scenár snímok: vyberie stavbu, obyvateľa či plán bez klikania. */
    public void show(@Nullable Focus focus, Blueprint.Kind kind, int row) {
        CivSnapshot s = menu.snapshot();
        viewed = focus;
        this.kind = kind;
        if (row < s.sites().size()) site = s.sites().get(row).id();
        if (row < s.citizens().size()) citizen = s.citizens().get(row).id();
        if (row < s.stock().size()) good = s.stock().get(row).item();
        rebuildWidgets();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        String now = shape(s);
        if (!built || !now.equals(shape)) {
            boolean first = !built;
            built = true;
            shape = now;
            // Truhlica, skriňa aj okrúhly stôl otvoria knihu paláca na svojej strane.
            int page = place().ordinal() - Place.DEN.ordinal();
            if (first && page > 0 && page < 4 && page < tabList().size()) selectTab(page);
            // Klik na obyvateľa otvorí knihu rovno na jeho karte.
            if (first && place() == Place.CHRONICLE && s.citizens().stream().anyMatch(c -> c.id().equals(s.here()))) {
                citizen = s.here();
                selectTab(tabList().indexOf(Tab.CITIZENS));
            }
            rebuildWidgets();
        }
    }

    // ------------------------------------------------------------------ ovládanie

    @Override
    protected void initTab(int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        boolean own = s.owner();
        switch (current()) {
            case OVERVIEW -> {
                button(Ui.LX0, Ui.ACTION_Y - 18, 57, 15, Component.translatable("realms_civilization.tab.town"), UiButton.Kind.SECONDARY, () -> page(Tab.TOWN));
                button(Ui.LX0 + 59, Ui.ACTION_Y - 18, 57, 15, Component.translatable("realms_civilization.tab.realm"), UiButton.Kind.SECONDARY, () -> page(Tab.REALM));
                button(Ui.LX0 + 118, Ui.ACTION_Y - 18, 58, 15, Component.translatable("realms_civilization.tab.events"), UiButton.Kind.SECONDARY, () -> page(Tab.EVENTS));
                if (!own) return;
                for (MigrationMode m : MigrationMode.values()) {
                    button(Ui.RX0 + m.ordinal() * 59, 62, 57, 15, Component.translatable(m.translationKey()), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MIGRATION, null, m.ordinal(), ""))
                            .selected(m.ordinal() == s.mode());
                }
                button(Ui.LX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(s.auto() ? "realms_civilization.auto.on" : "realms_civilization.auto.off"), UiButton.Kind.SECONDARY,
                        () -> send(CivAction.Kind.AUTO, null, 0, "")).selected(s.auto());
                EditBox box = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(Ui.ACTION_Y), 94, Ui.ACTION_H, Component.translatable("realms_civilization.rename.field")));
                box.setMaxLength(Settlement.MAX_NAME);
                box.setHint(Ui.hint(Component.translatable("realms_civilization.rename.hint")));
                box.setValue(typed);
                box.setResponder(v -> typed = v);
                button(Ui.RX0 + 98, Ui.ACTION_Y, 78, Ui.ACTION_H, Component.translatable("realms_civilization.rename.button"), UiButton.Kind.PRIMARY, this::rename);
            }
            case CITIZENS -> {
                EditBox box = addRenderableWidget(new EditBox(font, gx(Ui.LX0), gy(Ui.TOP - 2), Ui.PAGE_W, 15, Component.translatable("realms_civilization.search")));
                box.setMaxLength(32);
                box.setHint(Ui.hint(Component.translatable("realms_civilization.search")));
                box.setValue(search);
                box.setResponder(v -> {
                    search = v;
                    scroll = 0;
                });
                CivSnapshot.CitizenLine c = citizen(s);
                if (c != null) {
                    button(Ui.LX0, 194, 98, 15, Component.translatable("realms_civilization.tab.family"), UiButton.Kind.SECONDARY, () -> {
                        citizen = c.id();
                        page(Tab.FAMILY);
                    });
                    button(Ui.LX0 + 101, 194, 75, 15, Component.translatable("realms_civilization.citizen.person"), UiButton.Kind.SECONDARY, () -> sk.realms.economy.client.PersonScreen.open(c.id()));
                }
                if (!own || c == null || c.age() < Citizen.ADULT) return;
                if (!picking) {
                    button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.job.change"), UiButton.Kind.PRIMARY, () -> {
                        citizen = c.id();
                        picking = true;
                        rebuildWidgets();
                    });
                    return;
                }
                button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> {
                    picking = false;
                    rebuildWidgets();
                });
                button(Ui.RX0, 58, 176, 15, Component.translatable("realms_civilization.job.auto_long"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.AUTO, c.id(), 0, "")).selected(!c.chosen());
                int at = 0;
                for (Job j : Job.values()) {
                    if (j == Job.STEWARD || j == Job.HOST) continue; // určujú ich stránky Správcovia a Ľudia paláca
                    Blueprint.Kind where = Blueprint.Kind.of(j);
                    button(Ui.RX0 + at % 3 * 59, 78 + at++ / 3 * 13, 57, 12, Component.translatable(j == Job.NONE ? "realms_civilization.job.free" : "realms_civilization.job.title." + j.key() + (I18n.exists("realms_civilization.job.title." + j.key() + ".short") ? ".short" : "")), UiButton.Kind.SECONDARY,
                            () -> send(CivAction.Kind.JOB, c.id(), j.ordinal(), "")).selected(c.chosen() && c.job() == j.ordinal())
                            .active = where == null || s.works().stream().anyMatch(w -> plan(s, w.id()) != null && plan(s, w.id()).kind() == where);
                }
            }
            case WORK -> {
                CivSnapshot.WorkLine w = work(s);
                Blueprint b = w == null ? null : plan(s, w.id());
                if (b == null) return;
                if (b.kind().land() && !tabList().contains(Tab.LAND)) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.work.land"), UiButton.Kind.PRIMARY, () -> {
                    work = w.id();
                    page(Tab.LAND);
                });
                if (!tabList().contains(Tab.SUPPLY) && place() != Place.WORK && place() != Place.TAVERN) button(Ui.LX0, 193, 176, 15, Component.translatable("realms_civilization.supply.open"), UiButton.Kind.SECONDARY, () -> page(Tab.SUPPLY));
                if (b.kind().workshop() && !tabList().contains(Tab.GOODS)) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.goods.open"), UiButton.Kind.PRIMARY, () -> {
                    work = w.id();
                    page(Tab.GOODS);
                });
                if (b.kind() == Blueprint.Kind.WAREHOUSE) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.supply.trips"), UiButton.Kind.PRIMARY, () -> page(Tab.SUPPLY));
                if (b.kind() == Blueprint.Kind.TAVERN && !tabList().contains(Tab.GUESTS)) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.work.guests"), UiButton.Kind.PRIMARY, () -> page(Tab.GUESTS));
                if (!own) return;
                if (b.kind() == Blueprint.Kind.PALACE) {
                    button(Ui.RX0, 160, 176, Ui.ACTION_H, Component.translatable("realms_civilization.den.owner"), UiButton.Kind.SECONDARY, () -> employer(w.id()));
                    return;
                }
                if (!s.money().companies().isEmpty()) button(Ui.RX0 + 100, 110, 76, 14, Component.translatable("realms_civilization.work.owner"), UiButton.Kind.SECONDARY, () -> {
                    work = w.id();
                    page(Tab.EMPLOYER);
                });
                int seats = b.kind().seats();
                for (int i = 0; i <= seats; i++) {
                    int n = i;
                    button(Ui.RX0 + i * 25, 150, 23, 15, Component.literal(Integer.toString(i)), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.STAFF, w.id(), n, "")).selected(w.wanted() == i);
                }
                if (b.kind() == Blueprint.Kind.BREWERY) for (Drink d : Drink.values()) {
                    button(Ui.RX0 + d.ordinal() * 59, Ui.ACTION_Y, 57, 15, Component.translatable(d.translationKey()), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.PRODUCT, w.id(), d.ordinal(), "")).selected(w.drink() == d.ordinal());
                }
            }
            case LAND -> {
                CivSnapshot.WorkLine w = work(s);
                Blueprint b = w == null ? null : plan(s, w.id());
                if (b == null || !b.kind().land()) return;
                if (sub != null) button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                if (!own) return;
                List<ZoneUse> uses = ZoneUse.of(b.kind().job());
                if (!uses.contains(use)) use = uses.getFirst();
                for (int i = 0; i < uses.size(); i++) {
                    ZoneUse u = uses.get(i);
                    button(Ui.RX0 + i % 2 * 89, 54 + i / 2 * 17, 87, 15, Component.translatable(u.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        use = u;
                        zone = null;
                        rebuildWidgets();
                    }).selected(zone(s) == null && u == use);
                }
                CivSnapshot.ZoneLine z = zone(s);
                if (z != null) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(confirm ? "realms_civilization.land.remove_sure" : "realms_civilization.land.remove"), UiButton.Kind.DANGER, () -> {
                    if (confirm) {
                        send(CivAction.Kind.ZONE_DEL, z.id(), 0, "");
                        zone = null;
                    }
                    confirm = !confirm;
                    rebuildWidgets();
                });
            }
            case GOODS -> {
                CivSnapshot.WorkLine w = work(s);
                Recipe r = recipe(s);
                if (sub != null) button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                if (!own || w == null || r == null) return;
                int step = step(r);
                button(Ui.RX0, 156, 42, 15, Component.literal("− " + step), UiButton.Kind.SECONDARY, () -> goal(w.id(), r, -step));
                button(Ui.RX0 + 44, 156, 42, 15, Component.literal("+ " + step), UiButton.Kind.SECONDARY, () -> goal(w.id(), r, step));
                button(Ui.RX0 + 88, 156, 42, 15, Component.translatable("realms_civilization.goods.off"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.GOAL, w.id(), 0, r.name()));
                button(Ui.RX0 + 132, 156, 44, 15, Component.translatable("realms_civilization.goods.default"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.GOAL, w.id(), -1, r.name()));
                if (r.job == Job.MINER) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(w.craft().level() >= WorkService.MAX_LEVEL ? "realms_civilization.mine.deepest" : "realms_civilization.mine.deepen"), UiButton.Kind.PRIMARY,
                        () -> send(CivAction.Kind.DEEPEN, w.id(), 0, "")).active = w.craft().digging() == 0 && w.craft().level() < WorkService.MAX_LEVEL
                        && WorkService.digCost(w.craft().level()).entrySet().stream().allMatch(e -> s.materials().get(e.getKey().ordinal()) >= e.getValue());
            }
            case SUPPLY -> {
                CivSnapshot.WorkLine w = work(s);
                if (sub != null) button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                if (!own || w == null) return;
                for (Priority p : Priority.values()) button(Ui.RX0 + p.ordinal() % 2 * 89, 66 + p.ordinal() / 2 * 17, 87, 15, Component.translatable(p.translationKey()), UiButton.Kind.SECONDARY,
                        () -> send(CivAction.Kind.PRIORITY, w.id(), p.ordinal(), "")).selected(w.craft().priority() == p.ordinal());
            }
            case FAMILY, EVENTS -> button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
            case GUESTS -> {
                if (sub != null) button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                CivSnapshot.GuestLine v = guest(s);
                if (own && v != null) primary(176, Component.translatable("realms_civilization.guest.accept"), () -> send(CivAction.Kind.ACCEPT, v.id(), 0, "")).active = v.have() >= v.count();
            }
            case SITES -> {
                if (!tabList().contains(Tab.CATALOG)) {
                    button(Ui.LX0, Ui.ACTION_Y - 5, 86, Ui.ACTION_H, Component.translatable("realms_civilization.sites.plans"), UiButton.Kind.PRIMARY, () -> page(Tab.CATALOG));
                    button(Ui.LX0 + 90, Ui.ACTION_Y - 5, 86, Ui.ACTION_H, Component.translatable("realms_civilization.tab.roads"), UiButton.Kind.SECONDARY, () -> page(Tab.ROADS));
                }
                CivSnapshot.SiteLine x = site(s);
                if (!own || x == null) return;
                boolean active = x.state() != Site.State.DONE.ordinal();
                long queue = s.sites().stream().filter(o -> o.state() != Site.State.DONE.ordinal()).count();
                if (active && queue > 1) {
                    int at = s.sites().indexOf(x);
                    button(Ui.RX0, Ui.ACTION_Y - 19, 86, 15, Component.translatable("realms_civilization.site.earlier"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MOVE_SITE, x.id(), -1, "")).active = at > 0;
                    button(Ui.RX0 + 90, Ui.ACTION_Y - 19, 86, 15, Component.translatable("realms_civilization.site.later"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MOVE_SITE, x.id(), 1, "")).active = at < queue - 1;
                }
                if (x.state() != Site.State.RAZING.ordinal()) {
                    button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(confirm ? "realms_civilization.site.raze_sure" : active ? "realms_civilization.site.cancel" : "realms_civilization.site.raze"),
                            UiButton.Kind.DANGER, () -> {
                                if (confirm) send(CivAction.Kind.RAZE, x.id(), 0, "");
                                confirm = !confirm;
                                rebuildWidgets();
                            });
                }
            }
            case ROADS -> {
                if (sub != null) button(Ui.RX0 + 116, Ui.RTOP - 2, 60, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                if (!own) return;
                for (RoadStyle r : RoadStyle.values()) {
                    button(Ui.RX0 + r.ordinal() * 59, 54, 57, 15, Component.translatable(r.translationKey()), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.ROAD_STYLE, null, r.ordinal(), ""))
                            .selected(r.ordinal() == s.roadStyle());
                }
                CivSnapshot.RoadLine r = road(s);
                if (r == null) for (Infra i : Infra.values()) {
                    boolean on = (s.streets().mask() & i.bit()) != 0;
                    button(Ui.RX1 - 52, INFRA_Y + i.ordinal() * 17, 52, 15, Component.translatable(on ? "realms_civilization.infra.on" : "realms_civilization.infra.off"), UiButton.Kind.SECONDARY,
                            () -> send(CivAction.Kind.INFRA, null, i.ordinal(), "")).selected(on);
                }
                if (r == null) button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable("realms_civilization.road.connect"), UiButton.Kind.PRIMARY, () -> send(CivAction.Kind.ROAD_ALL, null, 0, ""))
                        .active = s.roadStyle() != RoadStyle.OFF.ordinal() && s.sites().stream().anyMatch(x -> x.state() == Site.State.DONE.ordinal());
                else button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(confirm ? "realms_civilization.land.remove_sure" : "realms_civilization.road.remove"), UiButton.Kind.DANGER, () -> {
                    if (confirm) {
                        send(CivAction.Kind.ROAD_DEL, r.id(), 0, "");
                        road = null;
                    }
                    confirm = !confirm;
                    rebuildWidgets();
                });
            }
            case TOWN, STEWARDS, UPKEEP -> town.init(s, current());
            case LAW -> {
                town.init(s, current());
                den.init(s, current());
            }
            case DEN, PEOPLE, SECRETS, CELLAR -> den.init(s, current());
            case LAB, STREETS, RIVALS, HOLDINGS, DEBTORS, REHAB, RAID -> ring.init(s, current());
            case REALM, HAULS, NETHER -> realm.init(s, current());
            case MONEY, WAGES, TRADE, CADASTRE, EMPLOYER -> money.init(s, current(), work(s));
            case CATALOG -> {
                Focus now = viewed(s);
                if (sub != null) button(Ui.LX0, Ui.ACTION_Y + 3, 176, 15, Component.translatable("realms_civilization.back"), UiButton.Kind.SECONDARY, () -> page(null));
                for (Focus f : Focus.values()) {
                    button(Ui.LX0 + f.ordinal() % 3 * 59, Ui.TOP - 1 + f.ordinal() / 3 * 13, 57, 12, Component.translatable(I18n.exists(f.translationKey() + ".short") ? f.translationKey() + ".short" : f.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        viewed = f;
                        rebuildWidgets();
                    }).selected(f == now);
                }
                for (Blueprint.Kind k : Blueprint.Kind.values()) {
                    button(Ui.LX0 + k.ordinal() % 3 * 59, 92 + k.ordinal() / 3 * 11, 57, 11, Component.translatable(I18n.exists(k.translationKey() + ".short") ? k.translationKey() + ".short" : k.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        kind = k;
                        rebuildWidgets();
                    }).selected(k == kind);
                }
                int looks = Blueprint.looks(now, kind).size();
                if (looks > 1) button(Ui.RX1 - 62, Ui.RTOP + 87, 62, 11, Component.translatable("realms_civilization.catalog.look", Math.floorMod(look, looks) + 1, looks), UiButton.Kind.SECONDARY, () -> {
                    look = Math.floorMod(look, looks) + 1;
                    rebuildWidgets();
                });
                if (!own) return;
                if (now.ordinal() == s.focus()) primary(176, Component.translatable("realms_civilization.catalog.take"), () -> {
                    send(CivAction.Kind.TAKE_PLAN, null, 0, Blueprint.of(now, kind, look).id());
                    onClose();
                });
                else if (!s.focusLocked()) primary(176, Component.translatable("realms_civilization.catalog.choose"), () -> send(CivAction.Kind.FOCUS, null, now.ordinal(), ""));
            }
            case STORE -> {
                if (!own || place() != Place.STORE) return;
                CivSnapshot.StockLine g = good(s);
                for (int i = 0; i < TAKE.length; i++) {
                    int n = TAKE[i];
                    button(Ui.RX0 + i * 38, 64, 35, 15, Component.literal(Integer.toString(n)), UiButton.Kind.SECONDARY, () -> take(n)).active = g != null && (i == 0 || g.count() > TAKE[i - 1]);
                }
                button(Ui.RX0, 86, 176, 15, Component.translatable("realms_civilization.stock.put_all"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.PUT_ALL, null, 0, ""));
            }
            default -> { }
        }
    }

    private void take(int n) {
        if (good != null) ClientPacketDistributor.sendToServer(new CivAction(menu.containerId, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, n, "", Optional.of(good)));
    }

    /** Odošle napísané meno (aj pre scenár snímok). */
    public void rename() {
        if (typed.isBlank()) return;
        send(CivAction.Kind.RENAME, null, 0, typed.strip());
        typed = "";
        rebuildWidgets();
    }

    private int listSize(CivSnapshot s) {
        return switch (current()) {
            case CITIZENS -> found(s).size();
            case WORK, SUPPLY -> s.works().size();
            case GUESTS -> s.guests().size();
            case HOME -> residents(s).size();
            case SITES -> s.sites().size();
            case STORE -> (s.stock().size() + COLS - 1) / COLS;
            case MOVES -> s.moves().size();
            case EVENTS, MEMORIAL -> events(s).size();
            case TRADE -> s.money().deals().size();
            case STEWARDS, UPKEEP -> town.listSize(s, current());
            case PEOPLE, SECRETS -> den.listSize(s, current());
            case DEBTORS, REHAB -> ring.listSize(s, current());
            case REALM, HAULS -> realm.listSize(s, current());
            default -> 0;
        };
    }

    private int page() { return RealmPages.has(current()) ? realm.page(current()) : current() == Tab.TRADE ? MoneyPages.GOODS : current() == Tab.STORE ? GRID_ROWS : current() == Tab.MOVES ? 24 : current() == Tab.EVENTS || current() == Tab.MEMORIAL ? 13 : current() == Tab.CITIZENS ? ROWS - 1 : ROWS; }

    /** Horný okraj zoznamu: nad obyvateľmi je hľadanie. */
    private int listTop() { return Ui.TOP + (current() == Tab.CITIZENS ? 17 : 0); }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        CivSnapshot s = menu.snapshot();
        if (s != null && listSize(s) > page()) {
            scroll = Math.max(0, Math.min(listSize(s) - page(), scroll + (sy > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        CivSnapshot s = menu.snapshot();
        int x = (int) event.x() - leftPos, y = (int) event.y() - topPos - Ui.TOP;
        if (s != null && current() == Tab.LAND && map.inside(event.x(), event.y())) {
            int bx = map.blockX(event.x()), bz = map.blockZ(event.y());
            zone = null;
            for (CivSnapshot.ZoneLine z : s.zones()) if (bx >= z.x0() && bx <= z.x1() && bz >= z.z0() && bz <= z.z1()) zone = z.id();
            CivSnapshot.ZoneLine hit = zone(s);
            if (hit != null) work = hit.site();
            drag = zone == null && s.owner() ? new int[]{bx, bz, bx, bz} : null;
            confirm = false;
            rebuildWidgets();
            return true;
        }
        if (s != null && money.click(s, current(), event.x(), event.y(), x, y)) return true;
        if (s != null && town.click(s, current(), event.x(), event.y(), x, y)) return true;
        if (s != null && den.click(s, current(), x, y)) return true;
        if (s != null && RealmPages.has(current()) && realm.click(s, current(), x, y)) return true;
        if (s != null && RingPages.has(current()) && ring.click(s, current(), x, y)) return true;
        if (s != null && current() == Tab.ROADS && map.inside(event.x(), event.y())) {
            int bx = map.blockX(event.x()), bz = map.blockZ(event.y());
            road = null;
            double best = 9;
            for (CivSnapshot.RoadLine r : s.roads()) for (int c : r.cells()) {
                double dx = roadX(s, c) - bx, dz = roadZ(s, c) - bz;
                if (dx * dx + dz * dz >= best) continue;
                best = dx * dx + dz * dz;
                road = r.id();
            }
            drag = s.owner() ? new int[]{bx, bz, bx, bz} : null;
            confirm = false;
            rebuildWidgets();
            return true;
        }
        if (s != null && current() == Tab.FAMILY && x >= Ui.RX0 && x < Ui.RX1 && y >= 0) {
            List<Kin> kin = kin(s, citizen(s));
            if (y / ROW_H < kin.size()) {
                citizen = kin.get(y / ROW_H).who().id();
                rebuildWidgets();
                return true;
            }
        }
        if (s != null && x >= Ui.LX0 && x < Ui.LX1 && y >= 0) {
            if (current() == Tab.STORE && y < GRID_ROWS * CELL) {
                if (!menu.getCarried().isEmpty()) {
                    send(CivAction.Kind.PUT_HELD, null, 0, "");
                    return true;
                }
                int i = (scroll + y / CELL) * COLS + (x - Ui.LX0) / CELL;
                if (i < s.stock().size() && (x - Ui.LX0) / CELL < COLS) {
                    good = s.stock().get(i).item();
                    if (event.hasShiftDown()) take(64);
                    rebuildWidgets();
                    return true;
                }
            }
            if (current() == Tab.GOODS && y / GOOD_H < goods(s).size()) {
                recipe = goods(s).get(y / GOOD_H);
                rebuildWidgets();
                return true;
            }
            y -= listTop() - Ui.TOP;
            int row = scroll + y / ROW_H;
            if (y >= 0 && y < page() * ROW_H && row < listSize(s)) {
                if (current() == Tab.CITIZENS) citizen = found(s).get(row).id();
                else if (current() == Tab.SUPPLY) work = s.works().get(row).id();
                else if (current() == Tab.WORK) work = s.works().get(row).id();
                else if (current() == Tab.GUESTS) guest = s.guests().get(row).id();
                else if (current() == Tab.SITES) site = s.sites().get(row).id();
                else return super.mouseClicked(event, doubleClick);
                confirm = false;
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == null) return super.mouseDragged(event, dx, dy);
        drag[2] = map.blockX(event.x());
        drag[3] = map.blockZ(event.y());
        if (current() == Tab.ROADS && road != null && longDrag()) {
            road = null;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        CivSnapshot s = menu.snapshot();
        int[] d = drag;
        drag = null;
        if (d == null || s == null) return super.mouseReleased(event);
        if (current() == Tab.ROADS) {
            drag = d;
            if (longDrag()) send(CivAction.Kind.ROAD_ADD, null, 0, "0 " + d[0] + " " + d[1] + " " + d[2] + " " + d[3]);
            drag = null;
            return true;
        }
        if (current() == Tab.CADASTRE) {
            money.drop(s, d);
            return true;
        }
        if (current() == Tab.TOWN) {
            town.drop(s, d);
            return true;
        }
        CivSnapshot.WorkLine w = work(s);
        if (w != null && (d[0] != d[2] || d[1] != d[3])) addZone(w.id(), use, d);
        return true;
    }

    /** Zmení cieľovú zásobu výrobku. */
    private void goal(UUID place, Recipe r, int by) {
        CivSnapshot s = menu.snapshot();
        CivSnapshot.WorkLine w = work(s);
        int i = goods(s).indexOf(r);
        if (w != null && i >= 0) send(CivAction.Kind.GOAL, place, Math.max(0, Math.min(CivMenu.MAX_GOAL, w.craft().goods().get(i * 3) + by)), r.name());
    }

    private void addZone(UUID place, ZoneUse u, int[] d) { send(CivAction.Kind.ZONE_ADD, place, 0, u.ordinal() + " " + d[0] + " " + d[1] + " " + d[2] + " " + d[3]); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof EditBox box && box.isFocused() && !event.isEscape()) {
            if (event.isConfirmation() && current() == Tab.OVERVIEW) rename();
            else box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    // ------------------------------------------------------------------ kreslenie

    static String tr(String key, Object... args) { return I18n.get(key, args); }

    private static final int SOFT = Ui.INK_SOFT;

    void row(GuiGraphicsExtractor g, String label, String value, int x0, int x1, int y, int color) {
        String v = Ui.fit(font, value, (x1 - x0) * 2 / 3);
        Ui.textRight(g, font, v, x1, y, color);
        Ui.text(g, font, tr(label), x0, y, x1 - x0 - Ui.width(font, v) - 6, SOFT);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        Tab t = current();
        if (t == Tab.CITIZENS || t == Tab.SITES || t == Tab.HOME || t == Tab.WORK || t == Tab.SUPPLY || t == Tab.GUESTS) {
            int n = listSize(s);
            for (int i = 0; i < page() && scroll + i < n; i++) {
                int y = listTop() - 2 + i * ROW_H;
                boolean on = t == Tab.CITIZENS && found(s).get(scroll + i) == citizen(s) || (t == Tab.WORK || t == Tab.SUPPLY) && s.works().get(scroll + i) == work(s) || t == Tab.GUESTS && s.guests().get(scroll + i) == guest(s) || t == Tab.SITES && s.sites().get(scroll + i) == site(s);
                if (on) Ui.selected(g, Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H);
                else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, Ui.ZEBRA);
            }
        }
        if (t == Tab.STORE) grid(g, s);
        if (t == Tab.GOODS) for (int i = 0; i < goods(s).size(); i++) {
            int y = Ui.TOP - 2 + i * GOOD_H;
            if (goods(s).get(i) == recipe(s)) Ui.selected(g, Ui.LX0 - 2, y, Ui.LX1 + 2, y + GOOD_H);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + GOOD_H, Ui.ZEBRA);
        }
        if (t == Tab.WORK && work(s) != null) {
            Blueprint b = plan(s, work(s).id());
            if (b != null) picture(g, b);
        }
        if (t == Tab.LAND) land(g, s);
        money.background(g, s, t);
        if (TownPages.has(t)) town.background(g, s, t);
        if (DenPages.has(t)) den.background(g, s, t);
        if (RingPages.has(t)) ring.background(g, s, t);
        if (RealmPages.has(t)) realm.background(g, s, t);
        if (t == Tab.ROADS) roads(g, s);
        if (t == Tab.CATALOG) photo(g, Blueprint.of(viewed(s), kind, look));
        if (t == Tab.SITES && site(s) != null) {
            CivSnapshot.SiteLine x = site(s);
            Blueprint b = Blueprint.get(x.plan());
            if (b != null) picture(g, b);
        }
        if (t == Tab.HOME) for (CivSnapshot.SiteLine x : s.sites()) {
            Blueprint b = Blueprint.get(x.plan());
            if (x.id().equals(s.here()) && b != null) picture(g, b);
        }
    }

    /** Budova hráča snímku nemá, namiesto nej je štítok. */
    private void picture(GuiGraphicsExtractor g, Blueprint b) {
        if (!b.own()) {
            photo(g, b);
            return;
        }
        Ui.card(g, Ui.RX0, Ui.RTOP, Ui.RX1, Ui.RTOP + 84);
        Ui.title(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0 + 8, Ui.RTOP + 10, 160, Ui.INK);
        Ui.wrap(g, font, Component.translatable("realms_civilization.own.card", b.width(), b.depth()), Ui.RX0 + 8, Ui.RTOP + 28, 160, SOFT, 4);
    }

    /** Skutočná snímka stavby z hry (textures/gui/stavby). */
    private void photo(GuiGraphicsExtractor g, Blueprint b) {
        Identifier id = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "textures/gui/stavby/" + b.id() + ".png");
        g.fill(Ui.RX0 - 1, Ui.RTOP - 1, Ui.RX1 + 1, Ui.RTOP + 85, Ui.CARD_EDGE);
        g.blit(RenderPipelines.GUI_TEXTURED, id, Ui.RX0, Ui.RTOP, 0, 0, 176, 84, 352, 168, 352, 168);
    }

    private void grid(GuiGraphicsExtractor g, CivSnapshot s) {
        int over = -1;
        for (int i = 0; i < COLS * GRID_ROWS; i++) {
            int x = Ui.LX0 + 1 + i % COLS * CELL, y = Ui.TOP + i / COLS * CELL, at = scroll * COLS + i;
            Ui.slot(g, x, y);
            if (at >= s.stock().size()) continue;
            CivSnapshot.StockLine l = s.stock().get(at);
            if (l.item().equals(good)) g.fill(x, y, x + 16, y + 16, 0x80D9A92B);
            g.item(l.item().create(), x, y);
            if (mouseX() >= leftPos + x && mouseX() < leftPos + x + 16 && mouseY() >= topPos + y && mouseY() < topPos + y + 16) over = at;
        }
        hovered = over < 0 ? null : s.stock().get(over);
    }

    private CivSnapshot.@Nullable StockLine hovered;

    static String compact(long n) {
        return n < 1000 ? Long.toString(n) : n < 10_000 ? n / 1000 + "," + n % 1000 / 100 + "k" : n / 1000 + "k";
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) {
            Ui.text(g, font, Component.translatable("realms_civilization.loading"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT);
            return;
        }
        switch (current()) {
            case OVERVIEW -> overview(g, s);
            case CITIZENS -> citizens(g, s);
            case SITES -> sites(g, s);
            case CATALOG -> catalog(g, s);
            case STORE -> store(g, s);
            case MOVES -> moves(g, s);
            case HOME -> home(g, s);
            case WORK -> works(g, s);
            case GOODS -> goodsText(g, s);
            case SUPPLY -> supply(g, s);
            case LAND -> landText(g, s);
            case ROADS -> roadText(g, s);
            case GUESTS -> guests(g, s);
            case FAMILY -> family(g, s);
            case EVENTS, MEMORIAL -> events(g, s);
            case TOWN, STEWARDS, UPKEEP -> town.draw(g, s, current());
            case LAW, DEN, PEOPLE, SECRETS, CELLAR -> den.draw(g, s, current());
            case LAB, STREETS, RIVALS, HOLDINGS, DEBTORS, REHAB, RAID -> ring.draw(g, s, current());
            case REALM, HAULS, NETHER -> realm.draw(g, s, current());
            case MONEY, WAGES, TRADE, CADASTRE, EMPLOYER -> money.draw(g, s, current(), work(s));
        }
        int n = listSize(s);
        if (n > page() && current() != Tab.STORE && current() != Tab.STEWARDS && current() != Tab.REHAB && !RealmPages.has(current())) {
            Ui.label(g, font, Component.translatable("realms_civilization.scroll", scroll + 1, Math.min(n, scroll + page()), n), Ui.LX0, 212, Ui.PAGE_W, SOFT);
        }
    }

    private void overview(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.Numbers n = s.numbers();
        int y = Ui.TOP, x0 = Ui.LX0, x1 = Ui.LX1, step = 13;
        row(g, "realms_civilization.stat.population", Integer.toString(n.population()), x0, x1, y, Ui.INK);
        row(g, "realms_civilization.stat.beds", tr("realms_civilization.stat.beds_value", n.beds(), Math.max(0, n.beds() - (n.population() - n.homeless()))), x0, x1, y += step, Ui.INK);
        row(g, "realms_civilization.stat.homeless", Integer.toString(n.homeless()), x0, x1, y += step, n.homeless() > 0 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.food", n.foodDaysTenths() < 0 ? "0" : tr("realms_civilization.stat.food_value", n.foodDaysTenths() / 10, n.foodDaysTenths() % 10), x0, x1, y += step, n.foodDaysTenths() < 20 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.warehouses", n.warehouses() == 0 ? tr("realms_civilization.stat.none") : tr("realms_civilization.stat.slots", percent(n.slotsUsed(), n.slotsTotal())), x0, x1, y += step, n.warehouses() == 0 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.free", Long.toString(s.citizens().stream().filter(c -> c.job() == Job.NONE.ordinal()).count()), x0, x1, y += step, Ui.INK);
        if (!s.guests().isEmpty()) row(g, "realms_civilization.stat.guests", Integer.toString(s.guests().size()), x0, x1, y += step, Ui.INK);
        long done = s.sites().stream().filter(x -> x.state() == Site.State.DONE.ordinal()).count();
        row(g, "realms_civilization.stat.buildings", tr("realms_civilization.stat.buildings_value", done, s.sites().size() - done), x0, x1, y += step, Ui.INK);
        row(g, "realms_civilization.stat.focus", tr(Focus.values()[s.focus()].translationKey()), x0, x1, y += step, Ui.INK);
        int mood = (int) s.citizens().stream().mapToInt(c -> c.life().mood()).average().orElse(0);
        row(g, "realms_civilization.stat.mood", mood + " %", x0, x1, y += step, tone(mood));

        Ui.bold(g, font, Component.translatable("realms_civilization.migration.title"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        Migration.Status st = Migration.Status.values()[Math.floorMod(s.migration(), Migration.Status.values().length)];
        boolean good = st == Migration.Status.ARRIVES || st == Migration.Status.REGULATED || st == Migration.Status.ALREADY_TODAY;
        Ui.wrap(g, font, Component.translatable(st.translationKey()), Ui.RX0, Ui.RTOP + 14, 176, good ? Ui.GREEN : Ui.RED, 2);
        Ui.bold(g, font, Component.translatable("realms_civilization.problems.title"), Ui.RX0, 90, 176, Ui.INK);
        int py = 104;
        for (CivSnapshot.ProblemLine p : s.problems()) {
            if (py > 176) break;
            Problem pr = Problem.values()[Math.floorMod(p.problem(), Problem.values().length)];
            String lack = pr == Problem.NO_MATERIAL ? lacking(s) : "";
            py += Ui.wrap(g, font, lack.isEmpty() ? Component.translatable(pr.translationKey(), p.value()) : Component.translatable("realms_civilization.problem.no_material_what", lack), Ui.RX0, py, 176, Ui.INK, 3) + 3;
        }
        // Nie je to chyba, ale osada stojí na mieste: hra povie, čím ju posunúť ďalej.
        List<Component> hints = new ArrayList<>();
        if (s.sites().stream().anyMatch(x -> x.state() != Site.State.DONE.ordinal() && x.status() == Site.Status.BLOCKED.ordinal())) hints.add(Component.translatable("realms_civilization.hint.blocked"));
        if (st == Migration.Status.NO_FREE_BED && s.problems().stream().noneMatch(p -> p.problem() == Problem.HOMELESS.ordinal())) hints.add(Component.translatable("realms_civilization.hint.beds"));
        long idle = s.citizens().stream().filter(c -> c.job() == Job.NONE.ordinal()).count();
        if (idle > 0 && s.works().isEmpty()) hints.add(Component.translatable("realms_civilization.hint.work", idle));
        for (Component hint : hints) {
            if (py > 176) break;
            py += Ui.wrap(g, font, hint, Ui.RX0, py, 176, Ui.INK, 3) + 3;
        }
        if (s.problems().isEmpty() && hints.isEmpty()) Ui.text(g, font, Component.translatable("realms_civilization.problems.none"), Ui.RX0, py, 176, Ui.GREEN);
    }

    /** Čo a koľko chýba prvej stavbe, ktorá čaká na materiál: „pšenica 18, železo 1“. */
    private String lacking(CivSnapshot s) {
        for (CivSnapshot.SiteLine x : s.sites()) {
            if (x.state() == Site.State.DONE.ordinal() || x.status() != Site.Status.WAITING_MATERIAL.ordinal()) continue;
            List<String> out = new ArrayList<>();
            for (Material m : Material.values()) {
                int want = x.need().get(m.ordinal()), got = s.materials().get(m.ordinal());
                if (want > got) out.add(tr(m.translationKey()).toLowerCase(java.util.Locale.ROOT) + " " + compact(want - got));
            }
            // Celý zoznam je v Stavbách; sem sa zmestia tri najdôležitejšie.
            if (out.size() > 3) return String.join(", ", out.subList(0, 3)) + " " + tr("realms_civilization.problem.and_more");
            if (!out.isEmpty()) return String.join(", ", out);
        }
        return "";
    }

    private static String percent(long part, long whole) { return whole <= 0 ? "0 %" : Math.min(100, (part * 100 + whole - 1) / whole) + " %"; }

    private String state(CivSnapshot.CitizenLine c) {
        return tr("realms_civilization.state." + (menu.snapshot().realm().nether().members().contains(c.id()) ? "away" : c.hungry() ? "hungry" : c.life().sick() > 0 ? "sick" : c.sleeping() ? "sleeping" : !c.site().equals(CivSnapshot.NONE) ? (waiting(c.site()) ? "waiting" : "building") : !c.work().equals(CivSnapshot.NONE) ? "working" : c.home().isEmpty() ? "homeless" : c.age() < Citizen.SCHOOL_AGE ? "small" : c.age() < Citizen.ADULT ? "child" : c.age() >= Citizen.ELDER ? "retired" : "ok"));
    }

    private void people(GuiGraphicsExtractor g, List<CivSnapshot.CitizenLine> list) {
        for (int i = 0; i < page() && scroll + i < list.size(); i++) {
            CivSnapshot.CitizenLine c = list.get(scroll + i);
            String st = c.job() == 0 || c.hungry() || current() != Tab.CITIZENS ? state(c) : tr(Job.values()[c.job()].translationKey(c.female()));
            int y = listTop() + 1 + i * ROW_H;
            Ui.textRight(g, font, st, Ui.LX1, y, c.hungry() || c.home().isEmpty() ? Ui.RED : SOFT);
            Ui.text(g, font, c.name(), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, st) - 6, Ui.INK);
        }
    }

    private void citizens(GuiGraphicsExtractor g, CivSnapshot s) {
        people(g, found(s));
        CivSnapshot.CitizenLine c = citizen(s);
        if (c == null) return;
        Ui.title(g, font, Component.literal(c.name()), Ui.RX0, Ui.RTOP, picking ? 112 : 176, Ui.INK);
        if (picking) {
            row(g, "realms_civilization.citizen.job", tr(Job.values()[c.job()].translationKey(c.female())) + (c.job() > Job.BUILDER.ordinal() ? " " + c.skill() + " %" : ""), Ui.RX0, Ui.RX1, Ui.RTOP + 21, Ui.INK);
            return;
        }
        int y = Ui.RTOP + 22, x0 = Ui.RX0, x1 = Ui.RX1;
        row(g, "realms_civilization.citizen.age", tr("realms_civilization.citizen.years", c.age()) + (c.role() == Role.FOUNDER.ordinal() ? ", " + tr(Role.FOUNDER.translationKey(c.female())) : ""), x0, x1, y, Ui.INK);
        if (c.age() >= Citizen.ADULT) row(g, "realms_civilization.citizen.job", tr(Job.values()[c.job()].translationKey(c.female())) + (c.job() > Job.BUILDER.ordinal() ? " " + c.skill() + " %" : ""), x0, x1, y += 14, Ui.INK);
        row(g, "realms_civilization.citizen.lives", c.home().isEmpty() ? tr("realms_civilization.citizen.no_home") : c.home().equals("own") ? tr("realms_civilization.citizen.own_home") : tr("realms_civilization.building." + c.home()),
                x0, x1, y += 14, c.home().isEmpty() ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.citizen.state", state(c), x0, x1, y += 14, c.hungry() || c.life().sick() > 0 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.citizen.mood", c.life().mood() + " %", x0, x1, y += 14, tone(c.life().mood()));
        row(g, "realms_civilization.citizen.health", c.life().health() + " %", x0, x1, y += 14, tone(c.life().health()));
        if (s.money().open()) {
            MoneyPages.person(this, g, s, c, y + 14);
            y += 28;
        }
        if (c.age() < Citizen.ADULT) {
            row(g, "realms_civilization.citizen.schooling", c.life().schooling() + " %", x0, x1, y += 14, Ui.INK);
            Ui.wrap(g, font, Component.translatable("realms_civilization.citizen.child_note"), x0, y + 18, 176, SOFT, 3);
        }
    }

    // ------------------------------------------------------------------ rodina a udalosti

    private static int tone(int percent) { return percent < 35 ? Ui.RED : percent >= 60 ? Ui.GREEN : Ui.INK; }

    private record Kin(String relation, CivSnapshot.CitizenLine who) {
    }

    /** Žijúci príbuzní v osade: partner, rodičia, deti, súrodenci. */
    private static List<Kin> kin(CivSnapshot s, CivSnapshot.@Nullable CitizenLine c) {
        List<Kin> out = new ArrayList<>();
        if (c == null) return out;
        for (CivSnapshot.CitizenLine o : s.citizens()) if (o.id().equals(c.life().partner())) out.add(new Kin("partner", o));
        for (CivSnapshot.CitizenLine o : s.citizens()) if (c.life().parents().contains(o.id())) out.add(new Kin("parent", o));
        for (CivSnapshot.CitizenLine o : s.citizens()) if (o.life().parents().contains(c.id())) out.add(new Kin("child", o));
        for (CivSnapshot.CitizenLine o : s.citizens()) if (!o.id().equals(c.id()) && o.life().parents().stream().anyMatch(c.life().parents()::contains)) out.add(new Kin("sibling", o));
        return out.size() > 9 ? out.subList(0, 9) : out;
    }

    private void family(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.CitizenLine c = citizen(s);
        if (c == null) return;
        int y = Ui.TOP;
        Ui.bold(g, font, Component.literal(c.name()), Ui.LX0, y, Ui.PAGE_W, Ui.INK);
        row(g, "realms_civilization.citizen.mood", c.life().mood() + " %", Ui.LX0, Ui.LX1, y += 16, tone(c.life().mood()));
        Ui.bar(g, Ui.LX0, y + 11, Ui.PAGE_W, 5, c.life().mood() / 100.0, tone(c.life().mood()));
        row(g, "realms_civilization.citizen.health", c.life().health() + " %", Ui.LX0, Ui.LX1, y += 21, tone(c.life().health()));
        Ui.bar(g, Ui.LX0, y + 11, Ui.PAGE_W, 5, c.life().health() / 100.0, tone(c.life().health()));
        y += 24;
        Ui.label(g, font, Component.translatable("realms_civilization.mood.title"), Ui.LX0, y, Ui.PAGE_W, SOFT);
        y += 11;
        for (int i = 0; i + 1 < c.life().why().size() && y < 205; i += 2, y += 12) {
            int v = c.life().why().get(i + 1);
            Ui.textRight(g, font, (v > 0 ? "+" : "−") + Math.abs(v) + " %", Ui.LX1, y, v > 0 ? Ui.GREEN : Ui.RED);
            Ui.text(g, font, tr(Mood.Reason.values()[c.life().why().get(i)].translationKey()), Ui.LX0, y, Ui.PAGE_W - 36, Ui.INK);
        }
        if (c.life().why().isEmpty()) Ui.wrap(g, font, Component.translatable("realms_civilization.mood.later"), Ui.LX0, y, Ui.PAGE_W, SOFT, 2);
        Ui.title(g, font, Component.translatable("realms_civilization.family.title"), Ui.RX0, Ui.RTOP, 112, Ui.INK);
        List<Kin> kin = kin(s, c);
        for (int i = 0; i < kin.size(); i++) {
            CivSnapshot.CitizenLine o = kin.get(i).who();
            int at = Ui.TOP + i * ROW_H;
            if (i % 2 == 0) g.fill(Ui.RX0 - 2, at - 3, Ui.RX1 + 2, at + ROW_H - 3, Ui.ZEBRA);
            String rel = tr("realms_civilization.family." + kin.get(i).relation() + (o.female() ? ".f" : ".m")) + ", " + o.age();
            Ui.textRight(g, font, rel, Ui.RX1, at, SOFT);
            Ui.text(g, font, o.name(), Ui.RX0, at, 176 - Ui.width(font, rel) - 6, Ui.INK);
        }
        if (kin.isEmpty()) Ui.wrap(g, font, Component.translatable("realms_civilization.family.none"), Ui.RX0, Ui.TOP, 176, SOFT, 3);
        if (c.age() >= Citizen.ADULT) {
            var partner = s.citizens().stream().filter(o -> o.id().equals(c.life().partner())).map(CivSnapshot.CitizenLine::female).findFirst();
            row(g, "realms_civilization.citizen.likes", tr(sk.realms.civilization.core.People.likesKey(c.id(), c.female(), partner)), Ui.RX0, Ui.RX1, 194, Ui.INK);
        }
        if (c.life().schooling() > 0) row(g, "realms_civilization.citizen.schooling", c.life().schooling() + " %", Ui.RX0, Ui.RX1, 208, Ui.INK);
    }

    /** Kronika osady; pamätná stena ukazuje len zosnulých. */
    private List<CivSnapshot.EventLine> events(CivSnapshot s) {
        return current() == Tab.MEMORIAL ? s.events().stream().filter(e -> e.kind() == LifeEvent.Kind.DEATH.ordinal()).toList() : s.events();
    }

    private void events(GuiGraphicsExtractor g, CivSnapshot s) {
        List<CivSnapshot.EventLine> all = events(s);
        boolean memorial = current() == Tab.MEMORIAL;
        if (!memorial) Ui.title(g, font, Component.translatable("realms_civilization.tab.events"), Ui.RX0, Ui.RTOP, 112, Ui.INK);
        if (all.isEmpty()) Ui.wrap(g, font, Component.translatable(memorial ? "realms_civilization.memorial.empty" : "realms_civilization.events.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 4);
        for (int i = 0; i < page() && scroll + i < all.size(); i++) {
            CivSnapshot.EventLine e = all.get(scroll + i);
            int left = 7, x = i < left ? Ui.LX0 : Ui.RX0, y = Ui.TOP - 4 + (i < left ? i : i - left) * 23;
            LifeEvent.Kind k = LifeEvent.Kind.values()[e.kind()];
            g.fill(x - 2, y - 2, x + 178, y - 1, 0x30704020);
            int color = switch (k) {
                case WEDDING -> 0xFFB04A6A;
                case BIRTH, ADOPTION -> Ui.GREEN;
                case DEATH -> 0xFF9A9AA6;
                case LEFT, SPLIT -> Ui.RED;
                default -> SOFT;
            };
            Ui.textRight(g, font, tr("realms_civilization.day", e.day()), x + 176, y, SOFT);
            Ui.text(g, font, tr("realms_civilization.event.title." + k.name().toLowerCase(java.util.Locale.ROOT)), x, y, 110, color);
            String line = switch (k) {
                case WEDDING -> e.who() + " + " + e.other();
                case SPLIT -> e.who() + ", " + e.other();
                case DEATH -> e.who() + ", " + tr("realms_civilization.citizen.years", e.years());
                case ARRIVED -> e.years() > 1 ? tr("realms_civilization.event.with_family", e.who(), e.years()) : e.who();
                case MOVED_IN, MOVED_OUT -> tr("realms_civilization.event.moved_line", e.who(), e.years(), e.other());
                case EXPEDITION -> tr("realms_civilization.event.with_family", e.who(), e.years());
                default -> e.who();
            };
            Ui.text(g, font, line, x, y + 10, 176, Ui.INK);
        }
    }

    // ------------------------------------------------------------------ práca

    private void works(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.works().isEmpty()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.work.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 6);
            return;
        }
        for (int i = 0; i < ROWS && scroll + i < s.works().size(); i++) {
            CivSnapshot.WorkLine w = s.works().get(scroll + i);
            Blueprint b = plan(s, w.id());
            Workplace.Status st = Workplace.Status.values()[w.status()];
            String v = tr("realms_civilization.work.people", w.staff(), w.wanted());
            int y = Ui.TOP + 1 + i * ROW_H;
            g.fill(Ui.LX0, y + 2, Ui.LX0 + 5, y + 7, st.trouble() ? Ui.RED : Ui.GREEN);
            Ui.textRight(g, font, v, Ui.LX1, y, SOFT);
            Ui.text(g, font, b == null ? "?" : tr(b.kind().translationKey()), Ui.LX0 + 9, y, Ui.PAGE_W - Ui.width(font, v) - 15, Ui.INK);
        }
        CivSnapshot.WorkLine w = work(s);
        Blueprint b = plan(s, w.id());
        if (b == null) return;
        Workplace.Status st = Workplace.Status.values()[w.status()];
        Ui.bold(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0, 112, s.money().companies().isEmpty() ? 176 : 96, Ui.INK);
        Ui.wrap(g, font, Component.translatable(st.translationKey()), Ui.RX0, 124, 176, st.trouble() ? Ui.RED : Ui.GREEN, 1);
        Ui.label(g, font, Component.translatable("realms_civilization.work.staff", w.staff()), Ui.RX0, 139, 176, SOFT);
        String made = b.kind() == Blueprint.Kind.SCHOOL ? "realms_civilization.work.pupils" : b.kind() == Blueprint.Kind.INFIRMARY ? "realms_civilization.work.patients" : b.kind() == Blueprint.Kind.TAVERN || b.kind().institution() && b.kind().care() > 0 ? "realms_civilization.work.served" : "realms_civilization.work.made";
        // Tržnica nič nevyrába: jej dnešok (čo sa predalo a kúpilo) je v záložke Obchod.
        if (b.kind() == Blueprint.Kind.MARKET) return;
        row(g, made, tr("realms_civilization.work.made_value", w.today(), w.yesterday()), Ui.RX0, Ui.RX1, 171, Ui.INK);
        if (b.kind().land()) row(g, "realms_civilization.work.zones", tr("realms_civilization.site.lives", s.zones().stream().filter(z -> z.site().equals(w.id())).count(), 4), Ui.RX0, Ui.RX1, 184, Ui.INK);
        if (b.kind() == Blueprint.Kind.BREWERY) row(g, "realms_civilization.work.vats", w.brewing() == 0 ? "0" : tr("realms_civilization.work.vats_value", w.brewing(), w.ready()), Ui.RX0, Ui.RX1, 184, Ui.INK);
        if (b.kind() != Blueprint.Kind.WAREHOUSE && b.kind().care() == 0 && b.kind() != Blueprint.Kind.TAVERN && !b.kind().land() && b.kind() != Blueprint.Kind.BREWERY && b.kind() != Blueprint.Kind.PORT)
            row(g, "realms_civilization.supply.waiting", Integer.toString(w.craft().waiting()), Ui.RX0, Ui.RX1, 184, Ui.INK);
        if (b.kind() == Blueprint.Kind.WAREHOUSE) row(g, "realms_civilization.supply.trips", Long.toString(s.trips().stream().filter(x -> x.store().equals(w.id())).count()), Ui.RX0, Ui.RX1, 184, Ui.INK);
        if (b.kind() == Blueprint.Kind.TAVERN) row(g, "realms_civilization.stat.guests", Integer.toString(s.guests().size()), Ui.RX0, Ui.RX1, 184, Ui.INK);
        if (!b.kind().institution()) return;
        RealmSnapshot.Note note = s.realm().notes().stream().filter(n -> n.site().equals(w.id())).findFirst().orElse(null);
        if (b.kind() == Blueprint.Kind.PORT && note != null) row(g, "realms_civilization.work.water", note.water() < 0 ? "?" : note.water() + " %", Ui.RX0, Ui.RX1, 184, Ui.INK);
        int y = b.kind().care() > 0 ? 184 : 197;
        // Aréna: kedy sú najbližšie hry, pod tým čo budova robí.
        if (b.kind() == Blueprint.Kind.ARENA && note != null && note.lines().size() == 1) {
            Ui.text(g, font, note.lines().getFirst().getString(), Ui.RX0, y, 176, Ui.INK);
            Ui.wrap(g, font, Component.translatable("realms_civilization.work.effect.arena"), Ui.RX0, y + 12, 176, SOFT, 2);
        } else if (note != null && !note.lines().isEmpty()) for (Component l : note.lines()) {
            Ui.text(g, font, l.getString(), Ui.RX0, y, 176, Ui.INK);
            y += 12;
        }
        else if (b.kind() != Blueprint.Kind.SHIPYARD || tabList().contains(Tab.GOODS)) Ui.wrap(g, font, Component.translatable("realms_civilization.work.effect." + b.kind().key()), Ui.RX0, y, 176, SOFT, 3);
    }

    /** Výroba dielne: zásoba a cieľ každého výrobku, vpravo suroviny vybraného; pri bani kvalita ložiska a štôlne. */
    private void goodsText(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.WorkLine w = work(s);
        Recipe chosen = recipe(s);
        if (w == null || chosen == null) return;
        List<Recipe> all = goods(s);
        CivSnapshot.SiteLine site = line(s, w.id());
        long seed = site == null ? 0 : site.at().asLong();
        boolean mine = chosen.job == Job.MINER;
        for (int i = 0; i < all.size(); i++) {
            Recipe r = all.get(i);
            int y = Ui.TOP - 1 + i * GOOD_H, goal = w.craft().goods().get(i * 3), have = w.craft().goods().get(i * 3 + 1);
            boolean none = mine && Recipe.quality(r, seed) == 0;
            g.item(new ItemStack(r.out), Ui.LX0, y);
            String v = none ? tr("realms_civilization.mine.none") : goal == 0 ? tr("realms_civilization.goods.stopped") : net.minecraft.client.resources.language.I18n.get("realms_economy.ui.page", compact(have), compact(goal));
            Ui.textRight(g, font, v, Ui.LX1, y + 4, none || goal == 0 ? SOFT : have >= goal ? Ui.GREEN : Ui.INK);
            Ui.text(g, font, new ItemStack(r.out).getHoverName().getString(), Ui.LX0 + 20, y + 4, Ui.PAGE_W - 26 - Ui.width(font, v), none ? SOFT : Ui.INK);
        }
        int i = all.indexOf(chosen), goal = w.craft().goods().get(i * 3), have = w.craft().goods().get(i * 3 + 1);
        Ui.title(g, font, new ItemStack(chosen.out).getHoverName(), Ui.RX0, Ui.RTOP, 112, Ui.INK);
        int y = 50;
        row(g, "realms_civilization.goods.have", Integer.toString(have), Ui.RX0, Ui.RX1, y, Ui.INK);
        row(g, "realms_civilization.goods.goal", goal == 0 ? tr("realms_civilization.goods.stopped") : goal + " · " + percent(have, goal), Ui.RX0, Ui.RX1, y += 13, Ui.INK);
        if (mine) {
            int q = Recipe.quality(chosen, seed), limit = chosen.limit(seed, w.craft().level());
            row(g, "realms_civilization.mine.quality", q + " %", Ui.RX0, Ui.RX1, y += 13, q == 0 ? Ui.RED : q >= 100 ? Ui.GREEN : Ui.INK);
            row(g, "realms_civilization.mine.limit", Integer.toString(limit), Ui.RX0, Ui.RX1, y += 13, Ui.INK);
            row(g, "realms_civilization.mine.used", percent(w.craft().goods().get(i * 3 + 2), limit), Ui.RX0, Ui.RX1, y += 13, Ui.INK);
            row(g, "realms_civilization.mine.level", tr("realms_civilization.site.lives", w.craft().level(), WorkService.MAX_LEVEL), Ui.RX0, Ui.RX1, y += 13, Ui.INK);
            if (w.craft().digging() > 0) {
                int whole = 1500 * w.craft().level();
                row(g, "realms_civilization.mine.digging", (whole - w.craft().digging()) * 100 / whole + " %", Ui.RX0, Ui.RX1, 182, Ui.INK);
            } else if (w.craft().level() < WorkService.MAX_LEVEL) {
                List<Integer> need = new ArrayList<>();
                for (Material m : Material.values()) need.add(WorkService.digCost(w.craft().level()).getOrDefault(m, 0));
                materials(g, need, s.materials(), 175);
            }
        } else {
            Ui.label(g, font, Component.translatable("realms_civilization.goods.recipe", chosen.yield), Ui.RX0, y += 16, 176, SOFT);
            int x = Ui.RX0;
            y += 12;
            for (Recipe.Input in : chosen.inputs) {
                g.item(new ItemStack(in.icon()), x, y);
                Ui.text(g, font, in.count() + "×", x + 18, y + 4, 24, Ui.INK);
                x += 46;
            }
            if (chosen.fuel) Ui.wrap(g, font, Component.translatable("realms_civilization.goods.fuel"), Ui.RX0, y + 21, 176, SOFT, 2);
        }
        Ui.label(g, font, Component.translatable("realms_civilization.goods.change"), Ui.RX0, 145, 176, SOFT);
        if (!mine) Ui.wrap(g, font, Component.translatable("realms_civilization.goods.about"), Ui.RX0, 178, 176, SOFT, 3);
    }

    /** Zásobovanie: dôležitosť pracovísk, tovar čakajúci na odvoz a kuriéri na ceste. */
    private void supply(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.works().isEmpty()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.work.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 6);
            return;
        }
        for (int i = 0; i < ROWS && scroll + i < s.works().size(); i++) {
            CivSnapshot.WorkLine w = s.works().get(scroll + i);
            Blueprint b = plan(s, w.id());
            Priority p = Priority.values()[w.craft().priority()];
            String v = tr(p.translationKey());
            int y = Ui.TOP + 1 + i * ROW_H;
            Ui.textRight(g, font, v, Ui.LX1, y, p == Priority.CRITICAL ? Ui.RED : p == Priority.NORMAL ? SOFT : Ui.INK);
            Ui.text(g, font, b == null ? "?" : tr(b.kind().translationKey()), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, v) - 6, Ui.INK);
        }
        CivSnapshot.WorkLine w = work(s);
        Blueprint b = plan(s, w.id());
        if (b != null) Ui.title(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0, Ui.RTOP, 112, Ui.INK);
        Ui.label(g, font, Component.translatable("realms_civilization.supply.priority"), Ui.RX0, 53, 176, SOFT);
        row(g, "realms_civilization.supply.waiting", Integer.toString(w.craft().waiting()), Ui.RX0, Ui.RX1, 104, Ui.INK);
        Ui.bold(g, font, Component.translatable("realms_civilization.supply.trips"), Ui.RX0, 120, 176, Ui.INK);
        boolean couriers = s.citizens().stream().anyMatch(c -> c.job() == Job.COURIER.ordinal() && !c.work().equals(CivSnapshot.NONE));
        if (s.trips().isEmpty()) Ui.wrap(g, font, Component.translatable(couriers ? "realms_civilization.supply.idle" : "realms_civilization.supply.none"), Ui.RX0, 134, 176, SOFT, 4);
        for (int i = 0; i < Math.min(5, s.trips().size()); i++) {
            CivSnapshot.TripLine t = s.trips().get(i);
            Blueprint from = plan(s, t.from());
            int y = 132 + i * 17;
            g.item(t.item().create(), Ui.RX0, y);
            String v = t.percent() + " %";
            Ui.textRight(g, font, v, Ui.RX1, y + 4, SOFT);
            Ui.text(g, font, t.count() + "× " + (from == null ? "" : tr(from.kind().translationKey()) + ", ") + t.courier(), Ui.RX0 + 20, y + 4, 156 - Ui.width(font, v) - 4, Ui.INK);
        }
    }

    // ------------------------------------------------------------------ pozemky

    void frame(GuiGraphicsExtractor g, int x0, int z0, int x1, int z1, int fill, int edge) {
        int ax = map.px(x0), ay = map.py(z0), bx = Math.max(ax + 2, map.px(x1 + 1)), by = Math.max(ay + 2, map.py(z1 + 1));
        g.fill(ax, ay, bx, by, fill);
        g.fill(ax, ay, bx, ay + 1, edge);
        g.fill(ax, by - 1, bx, by, edge);
        g.fill(ax, ay, ax + 1, by, edge);
        g.fill(bx - 1, ay, bx, by, edge);
    }

    /** Dôvod, prečo sa ťahaný pozemok nedá prideliť (posledné slovo má server). */
    private String dragProblem(CivSnapshot s) {
        int x0 = Math.min(drag[0], drag[2]), x1 = Math.max(drag[0], drag[2]), z0 = Math.min(drag[1], drag[3]), z1 = Math.max(drag[1], drag[3]);
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        if (w < Zone.MIN || d < Zone.MIN) return "realms_civilization.land.small";
        if (w > Zone.MAX || d > Zone.MAX) return "realms_civilization.land.big";
        for (CivSnapshot.ZoneLine z : s.zones()) if (x0 <= z.x1() && z.x0() <= x1 && z0 <= z.z1() && z.z0() <= z1) return "realms_civilization.land.overlap";
        CivSnapshot.WorkLine own = work(s);
        if (own != null && s.zones().stream().filter(z -> z.site().equals(own.id())).count() >= 4) return "realms_civilization.land.many";
        return "";
    }

    private static int roadX(CivSnapshot s, int cell) { return s.center().getX() - s.radius() + cell / (s.radius() * 2 + 1); }
    private static int roadZ(CivSnapshot s, int cell) { return s.center().getZ() - s.radius() + cell % (s.radius() * 2 + 1); }

    /** Krátke trhnutie myšou je klik, nie nová cesta. */
    private boolean longDrag() { return drag != null && Math.abs(drag[2] - drag[0]) + Math.abs(drag[3] - drag[1]) >= 4; }

    private static final int INFRA_Y = 100;

    /** Cesty osady na mape. */
    void streets(GuiGraphicsExtractor g, CivSnapshot s) {
        for (CivSnapshot.RoadLine r : s.roads()) {
            boolean on = r.id().equals(road);
            for (int c : r.cells()) {
                int x = map.px(roadX(s, c)), y = map.py(roadZ(s, c));
                g.fill(x, y, x + 2, y + 2, on ? 0xFFFFFFFF : r.percent() < 100 ? 0xFFE0A030 : 0xFF7A4A1E);
            }
        }
    }

    private void roads(GuiGraphicsExtractor g, CivSnapshot s) {
        land(g, s);
        streets(g, s);
        for (int c : s.streets().lamps()) {
            int x = map.px(roadX(s, c)), y = map.py(roadZ(s, c));
            g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF5A3A10);
            g.fill(x, y, x + 1, y + 1, 0xFFFFE070);
        }
        if (longDrag()) {
            int n = Math.max(Math.abs(drag[2] - drag[0]), Math.abs(drag[3] - drag[1]));
            for (int i = 0; i <= n; i += 2) {
                int x = map.px(drag[0] + (drag[2] - drag[0]) * i / n), y = map.py(drag[1] + (drag[3] - drag[1]) * i / n);
                g.fill(x, y, x + 2, y + 2, 0xFFFFFFFF);
            }
        }
    }

    private void roadText(GuiGraphicsExtractor g, CivSnapshot s) {
        Ui.title(g, font, Component.translatable("realms_civilization.tab.roads"), Ui.RX0, Ui.RTOP, sub == null ? 176 : 112, Ui.INK);
        Ui.label(g, font, Component.translatable("realms_civilization.road.surface"), Ui.RX0, 43, 176, SOFT);
        int y = 75;
        CivSnapshot.RoadLine r = road(s);
        if (longDrag()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.road.drop"), Ui.RX0, y, 176, Ui.GREEN, 2);
        } else if (r != null) {
            Blueprint b = plan(s, r.site());
            Ui.bold(g, font, r.site().equals(Road.SQUARE) ? Component.translatable("realms_civilization.infra.square") : b == null ? Component.translatable("realms_civilization.road.drawn") : Component.translatable("realms_civilization.road.to", Component.translatable(b.kind().translationKey())), Ui.RX0, y, 176, Ui.INK);
            row(g, "realms_civilization.road.length", tr("realms_civilization.road.blocks", r.cells().size()), Ui.RX0, Ui.RX1, y + 15, Ui.INK);
            row(g, "realms_civilization.road.laid", r.percent() + " %", Ui.RX0, Ui.RX1, y + 29, Ui.INK);
            Ui.bar(g, Ui.RX0, y + 43, 176, 6, r.percent() / 100.0, Ui.GREEN);
            if (r.waiting()) Ui.text(g, font, tr("realms_civilization.road.waiting"), Ui.RX0, y + 53, 176, Ui.RED);
        } else {
            int lit = s.streets().lit();
            row(g, "realms_civilization.infra.lit", lit + " %", Ui.RX0, Ui.RX1, y, Ui.INK);
            Ui.bar(g, Ui.RX0, y + 13, 176, 6, lit / 100.0, lit >= 80 ? Ui.GREEN : Ui.RED);
            for (Infra i : Infra.values()) {
                int p = s.streets().percent().get(i.ordinal()), at = INFRA_Y + 3 + i.ordinal() * 17;
                Ui.text(g, font, tr(i.translationKey()), Ui.RX0, at, 92, Ui.INK);
                Ui.textRight(g, font, p < 0 ? "–" : p + " %", Ui.RX1 - 56, at, p >= 100 ? Ui.GREEN : SOFT);
            }
            if (s.streets().waiting()) Ui.text(g, font, tr("realms_civilization.infra.waiting"), Ui.RX0, INFRA_Y + 86, 176, Ui.RED);
            else Ui.text(g, font, tr("realms_civilization.infra.help"), Ui.RX0, INFRA_Y + 86, 176, SOFT);
        }
    }

    void land(GuiGraphicsExtractor g, CivSnapshot s) {
        map.place(s.center(), s.radius(), Ui.LX0 + 8, Ui.TOP);
        g.fill(Ui.LX0 + 7, Ui.TOP - 1, Ui.LX0 + 9 + TerritoryMap.VIEW, Ui.TOP + 1 + TerritoryMap.VIEW, Ui.CARD_EDGE);
        map.draw(g);
        for (CivSnapshot.SiteLine x : s.sites()) {
            Blueprint b = Blueprint.get(x.plan());
            if (b == null) continue;
            BoundingBox box = b.box(x.at(), Direction.values()[Math.floorMod(x.facing(), 6)]);
            frame(g, box.minX(), box.minZ(), box.maxX(), box.maxZ(), work(s) != null && x.id().equals(work(s).id()) ? 0xC07B2A20 : 0x905A4326, 0xFF2A1D10);
        }
        for (CivSnapshot.ZoneLine z : s.zones()) {
            int c = ZoneUse.values()[z.use()].color();
            boolean on = z.id().equals(zone);
            frame(g, z.x0(), z.z0(), z.x1(), z.z1(), c & 0xFFFFFF | 0xA0000000, on ? 0xFFFFFFFF : 0xFF2A1D10);
        }
        if (drag != null && current() == Tab.LAND) frame(g, Math.min(drag[0], drag[2]), Math.min(drag[1], drag[3]), Math.max(drag[0], drag[2]), Math.max(drag[1], drag[3]),
                dragProblem(s).isEmpty() ? use.color() & 0xFFFFFF | 0xC0000000 : 0xB09B2C1F, 0xFFFFFFFF);
    }

    private void landText(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.WorkLine w = work(s);
        Blueprint b = w == null ? null : plan(s, w.id());
        if (b == null) return;
        Ui.title(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0, Ui.RTOP, sub == null ? 176 : 112, Ui.INK);
        Ui.label(g, font, Component.translatable("realms_civilization.land.use"), Ui.RX0, 43, 176, SOFT);
        int y = 112;
        CivSnapshot.ZoneLine z = zone(s);
        if (drag != null) {
            String p = dragProblem(s);
            Ui.bold(g, font, Component.translatable("realms_civilization.catalog.size", Math.abs(drag[2] - drag[0]) + 1, Math.abs(drag[3] - drag[1]) + 1), Ui.RX0, y, 176, Ui.INK);
            Ui.wrap(g, font, Component.translatable(p.isEmpty() ? "realms_civilization.land.drop" : p), Ui.RX0, y + 14, 176, p.isEmpty() ? Ui.GREEN : Ui.RED, 3);
        } else if (z != null) {
            ZoneUse u = ZoneUse.values()[z.use()];
            Ui.bold(g, font, Component.translatable(u.translationKey()), Ui.RX0, y, 176, Ui.INK);
            row(g, "realms_civilization.land.size", tr("realms_civilization.catalog.size", z.x1() - z.x0() + 1, z.z1() - z.z0() + 1), Ui.RX0, Ui.RX1, y + 15, Ui.INK);
            row(g, u.forest() ? "realms_civilization.land.trees" : u == ZoneUse.PASTURE ? "realms_civilization.land.animals" : "realms_civilization.land.cells", Integer.toString(z.cells()), Ui.RX0, Ui.RX1, y + 29, Ui.INK);
            row(g, u.forest() ? "realms_civilization.land.grown" : z.working() ? "realms_civilization.land.done" : "realms_civilization.land.growth", z.percent() + " %", Ui.RX0, Ui.RX1, y + 43, Ui.INK);
            Ui.bar(g, Ui.RX0, y + 57, 176, 6, z.percent() / 100.0, Ui.GREEN);
            if (z.status() >= 0) Ui.wrap(g, font, Component.translatable(Workplace.Status.values()[z.status()].translationKey()), Ui.RX0, y + 67, 176, Ui.RED, 1);
        } else {
            y += Ui.wrap(g, font, Component.translatable("realms_civilization.land.help"), Ui.RX0, y, 176, Ui.INK, 4) + 5;
            Ui.wrap(g, font, Component.translatable("realms_civilization.land.about." + use.name().toLowerCase(java.util.Locale.ROOT)), Ui.RX0, y, 176, SOFT, 4);
        }
    }

    // ------------------------------------------------------------------ hostia krčmy

    private void guests(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.GuestLine v = guest(s);
        Ui.title(g, font, v == null ? Component.translatable("realms_civilization.tab.guests") : Component.literal(v.name()), Ui.RX0, Ui.RTOP, sub == null ? 176 : 112, Ui.INK);
        if (v == null) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.guest.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 7);
            return;
        }
        for (int i = 0; i < ROWS && scroll + i < s.guests().size(); i++) {
            CivSnapshot.GuestLine o = s.guests().get(scroll + i);
            String t = tr(Job.values()[o.trade()].translationKey(o.female()));
            int y = Ui.TOP + 1 + i * ROW_H;
            Ui.textRight(g, font, t, Ui.LX1, y, SOFT);
            Ui.text(g, font, o.name(), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, t) - 6, Ui.INK);
        }
        int y = Ui.RTOP + 24;
        row(g, "realms_civilization.citizen.age", tr("realms_civilization.citizen.years", v.age()), Ui.RX0, Ui.RX1, y, Ui.INK);
        row(g, "realms_civilization.guest.trade", tr(Job.values()[v.trade()].translationKey(v.female())), Ui.RX0, Ui.RX1, y += 14, Ui.INK);
        row(g, "realms_civilization.guest.skill", v.skill() + " %", Ui.RX0, Ui.RX1, y += 14, Ui.INK);
        row(g, "realms_civilization.guest.leaves", tr("realms_civilization.guest.days", v.days()), Ui.RX0, Ui.RX1, y += 14, v.days() <= 1 ? Ui.RED : Ui.INK);
        Ui.bold(g, font, Component.translatable("realms_civilization.guest.wish"), Ui.RX0, y += 24, 176, Ui.INK);
        g.item(v.wish().create(), Ui.RX0, y + 14);
        Ui.text(g, font, tr("realms_civilization.guest.wish_value", v.count(), v.wish().create().getHoverName().getString()), Ui.RX0 + 21, y + 14, 155, Ui.INK);
        Ui.text(g, font, tr("realms_civilization.stock.count", v.have()), Ui.RX0 + 21, y + 25, 155, v.have() >= v.count() ? Ui.GREEN : Ui.RED);
        Ui.wrap(g, font, Component.translatable("realms_civilization.guest.help"), Ui.RX0, y + 42, 176, SOFT, 3);
    }

    private static String planName(CivSnapshot.SiteLine x) {
        Blueprint b = Blueprint.get(x.plan());
        return b == null ? x.plan() : tr(b.kind().translationKey());
    }

    private void sites(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.sites().isEmpty()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.sites.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
            return;
        }
        for (int i = 0; i < ROWS && scroll + i < s.sites().size(); i++) {
            CivSnapshot.SiteLine x = s.sites().get(scroll + i);
            boolean done = x.state() == Site.State.DONE.ordinal();
            String v = done ? tr("realms_civilization.site.done") : x.percent() + " %";
            int y = Ui.TOP + 1 + i * ROW_H;
            Ui.textRight(g, font, v, Ui.LX1, y, done ? Ui.GREEN : Ui.INK);
            Ui.text(g, font, planName(x), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, v) - 6, Ui.INK);
        }
        CivSnapshot.SiteLine x = site(s);
        int y = Ui.RTOP + 90;
        Ui.bold(g, font, Component.literal(planName(x)), Ui.RX0, y, 120, Ui.INK);
        Ui.textRight(g, font, x.at().getX() + ", " + x.at().getZ(), Ui.RX1, y, SOFT);
        if (x.state() == Site.State.DONE.ordinal()) {
            Blueprint b = Blueprint.get(x.plan());
            long live = s.citizens().stream().filter(c -> c.homeSite().equals(x.id())).count();
            s.town().states().stream().filter(l -> l.site().equals(x.id()) && !l.own()).findFirst().ifPresent(l -> row(g, "realms_civilization.upkeep.state", l.percent() + " %", Ui.RX0, Ui.RX1, y + 28, l.percent() < 40 ? Ui.RED : Ui.INK));
            if (b != null && b.beds() > 0) row(g, "realms_civilization.stat.population", tr("realms_civilization.site.lives", live, b.beds()), Ui.RX0, Ui.RX1, y + 14, Ui.INK);
            return;
        }
        boolean razing = x.state() == Site.State.RAZING.ordinal();
        Site.Status st = Site.Status.values()[x.status()];
        String text = razing && st == Site.Status.WORKING ? tr("realms_civilization.site.razing") : tr(st.translationKey());
        boolean stuck = st == Site.Status.WAITING_MATERIAL || st == Site.Status.NO_BUILDER || st == Site.Status.BLOCKED;
        Ui.text(g, font, text + (x.crew() > 0 ? " · " + tr("realms_civilization.site.crew", x.crew()) : ""), Ui.RX0, y + 12, 176, stuck ? Ui.RED : Ui.GREEN);
        Ui.bar(g, Ui.RX0, y + 25, 176, 7, x.percent() / 100.0, Ui.GREEN);
        materials(g, x.need(), s.materials(), y + 36);
    }

    /** Suroviny v dvoch stĺpcoch: koľko treba a koľko je v sklade. */
    private void materials(GuiGraphicsExtractor g, List<Integer> need, List<Integer> have, int y) {
        int n = 0;
        for (Material m : Material.values()) {
            int want = need.get(m.ordinal()), got = have.get(m.ordinal());
            if (want <= 0) continue;
            int x = Ui.RX0 + n % 2 * 90, at = y + n / 2 * 12;
            g.pose().pushMatrix();
            g.pose().translate(x, at - 2);
            g.pose().scale(0.7F, 0.7F);
            g.item(new ItemStack(m.item()), 0, 0);
            g.pose().popMatrix();
            Ui.textRight(g, font, compact(want), x + 84, at, got >= want ? Ui.GREEN : Ui.RED);
            Ui.text(g, font, tr(m.translationKey()), x + 14, at, 44, Ui.INK);
            n++;
        }
    }

    private void catalog(GuiGraphicsExtractor g, CivSnapshot s) {
        Focus f = viewed(s);
        Blueprint b = Blueprint.of(f, kind, look);
        int y = Ui.RTOP + 89;
        String size = tr("realms_civilization.catalog.size", b.width(), b.depth()) + (b.beds() > 0 ? " · " + tr("realms_civilization.catalog.beds", b.beds()) : "");
        Ui.text(g, font, size, Ui.RX0, y, Blueprint.looks(f, kind).size() > 1 ? 110 : 176, SOFT);
        Ui.wrap(g, font, Component.translatable("realms_civilization.about." + kind.key()), Ui.RX0, y + 12, 176, Ui.INK, 2);
        List<Integer> need = new ArrayList<>();
        for (Material m : Material.values()) need.add(Material.pieces(b.materials().getOrDefault(m, 0)));
        materials(g, need, s.materials(), y + 36);
        if (f.ordinal() != s.focus() && s.focusLocked()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.catalog.locked", tr(Focus.values()[s.focus()].translationKey())), Ui.RX0, Ui.ACTION_Y - 4, 176, SOFT, 2);
        }
    }

    private void store(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.Numbers n = s.numbers();
        for (int i = 0; i < COLS * GRID_ROWS; i++) {
            int at = scroll * COLS + i;
            if (at >= s.stock().size()) break;
            long many = s.stock().get(at).count();
            String c = many < 1000 ? Long.toString(many) : many / 1000 + "k";
            // Trojmiestne číslo je širšie než políčko: zmenší sa, aby neliezlo do susedného.
            int wide = Ui.width(font, c, Ui.LABEL);
            float k = wide > 15 ? 15F / wide : 1F;
            g.pose().pushMatrix();
            g.pose().translate(Ui.LX0 + 18 + i % COLS * CELL, Ui.TOP + 17 + i / COLS * CELL);
            g.pose().scale(k, k);
            Ui.labelRight(g, font, c, 1, -7, 0xFF000000);
            Ui.labelRight(g, font, c, 0, -8, 0xFFFFFFFF);
            g.pose().popMatrix();
        }
        int y = Ui.TOP + GRID_ROWS * CELL + 3;
        if (n.warehouses() == 0) Ui.wrap(g, font, Component.translatable("realms_civilization.problem.no_warehouse"), Ui.LX0, y, Ui.PAGE_W, Ui.RED, 2);
        else {
            Ui.text(g, font, tr("realms_civilization.stock.space", percent(n.slotsUsed(), n.slotsTotal()), n.slotsUsed(), n.slotsTotal()), Ui.LX0, y, Ui.PAGE_W, n.slotsUsed() >= n.slotsTotal() ? Ui.RED : SOFT);
            Ui.bar(g, Ui.LX0, y + 13, Ui.PAGE_W, 6, n.slotsTotal() == 0 ? 0 : (double) n.slotsUsed() / n.slotsTotal(), n.slotsUsed() >= n.slotsTotal() ? Ui.RED : Ui.GREEN);
        }
        if (place() == Place.STORE) {
            CivSnapshot.StockLine l = good(s);
            if (l == null) Ui.wrap(g, font, Component.translatable("realms_civilization.stock.help"), Ui.RX0, Ui.RTOP, 176, SOFT, 3);
            else {
                g.item(l.item().create(), Ui.RX0, Ui.RTOP);
                Ui.bold(g, font, l.item().create().getHoverName(), Ui.RX0 + 21, Ui.RTOP - 1, 155, Ui.INK);
                Ui.text(g, font, tr("realms_civilization.stock.count", l.count()), Ui.RX0 + 21, Ui.RTOP + 10, 155, SOFT);
                Ui.label(g, font, Component.translatable("realms_civilization.stock.take"), Ui.RX0, 53, 176, SOFT);
            }
        } else {
            Ui.bold(g, font, Component.translatable("realms_civilization.stock.moves"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
            for (int i = 0; i < Math.min(14, s.moves().size()); i++) move(g, s.moves().get(i), Ui.RX0, Ui.RX1, Ui.RTOP + 15 + i * 13);
        }
        if (hovered != null && menu.getCarried().isEmpty()) g.setTooltipForNextFrame(font, hovered.item().create(), mouseX(), mouseY());
    }

    private void move(GuiGraphicsExtractor g, CivSnapshot.MoveLine m, int x0, int x1, int y) {
        String v = (m.count() > 0 ? "+" : "−") + compact(Math.abs(m.count()));
        String why = tr(Stock.Reason.values()[m.reason()].translationKey());
        Ui.textRight(g, font, v, x1, y, m.count() > 0 ? Ui.GREEN : Ui.RED);
        Ui.text(g, font, tr("realms_civilization.stock.move", m.day(), m.item().create().getHoverName().getString(), why), x0, y, x1 - x0 - Ui.width(font, v) - 5, Ui.INK);
    }

    private void moves(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.moves().isEmpty()) Ui.text(g, font, Component.translatable("realms_civilization.stock.no_moves"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT);
        for (int i = 0; i < 24 && scroll + i < s.moves().size(); i++) {
            boolean left = i < 11;
            move(g, s.moves().get(scroll + i), left ? Ui.LX0 : Ui.RX0, left ? Ui.LX1 : Ui.RX1, left ? Ui.TOP + i * 14 : Ui.RTOP + (i - 11) * 14);
        }
    }

    private List<CivSnapshot.CitizenLine> residents(CivSnapshot s) {
        return s.here().equals(CivSnapshot.NONE) ? List.of() : s.citizens().stream().filter(c -> c.homeSite().equals(s.here())).toList();
    }

    private void home(GuiGraphicsExtractor g, CivSnapshot s) {
        List<CivSnapshot.CitizenLine> live = residents(s);
        people(g, live);
        CivSnapshot.SiteLine here = s.sites().stream().filter(x -> x.id().equals(s.here())).findFirst().orElse(null);
        if (here == null) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.home.no_building"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
            return;
        }
        if (live.isEmpty()) Ui.wrap(g, font, Component.translatable("realms_civilization.home.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 4);
        Blueprint b = Blueprint.get(here.plan());
        if (b == null) return;
        int y = Ui.RTOP + 90;
        Ui.title(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0, y, 176, Ui.INK);
        row(g, "realms_civilization.stat.beds", tr("realms_civilization.site.lives", live.size(), b.beds()), Ui.RX0, Ui.RX1, y + 20, Ui.INK);
        row(g, "realms_civilization.stat.focus", tr(b.focus().translationKey()), Ui.RX0, Ui.RX1, y + 34, Ui.INK);
        if (s.money().open()) row(g, "realms_civilization.home.owner", MoneyPages.owner(s, here.id()), Ui.RX0, Ui.RX1, y + 48, Ui.INK);
    }
}

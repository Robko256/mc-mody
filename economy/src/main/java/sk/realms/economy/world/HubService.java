package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import sk.realms.economy.guide.Guide;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.PlaceBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.HubSnapshot;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.power.PressBook;

/**
 * Podnikateľský zápisník (docs/economy/43): hráč si odkiaľkoľvek otvorí okná svojich firiem, banky, karty, úverov a poistenia.
 * Hotovosť, tovar z rúk a zakladanie prevádzok ostávajú pri blokoch.
 */
public final class HubService {
    /** Okno, ktoré sa dá otvoriť; poradie posiela klient. */
    public enum Target {
        HUB, FIRM, SHOP, PLACE, PRESS, BANK, EQUITY, HEDGE, INFRA, OFFICE, CARD, LOANS, INSURANCE, HOLDING, EXCHANGE, TRADE, BUILDING,
        /** Cesta: urob ďalší krok, sleduj cestu, ukáž všetky kroky, zapni alebo vypni pás na obrazovke, okno iného modu. */
        PATH_DO, PATH_TRACK, PATH_STEPS, PATH_HUD, EXTRA,
        /** Urob radu; id = „poradie|firma|kľúč rady“. */
        ADVICE,
        /** Odškrtni krok sprievodcu („kapitola|krok“), pripni alebo odopni dlaždicu (jej id). */
        PATH_MARK, PIN,
        /** Výber nového podniku a večerná karta (docs/economy/60). */
        OPEN, EVENING,
        /** Fondy investičnej spoločnosti na jednom okne. */
        FUNDS,
        /** Appka centrálnej banky; id = čo sa v nej kliklo. */
        CENTRAL,
        /** Všetky podniky na jednom okne a ich riaditelia. */
        EMPIRE,
        /** Majetok hráča a ocenenie firiem. */
        WEALTH;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Čo sa na diaľku nedá: potrebné je prísť k bloku. */
    public static final EconomyService.Outcome AT_BLOCK = new EconomyService.Outcome(false, "realms_economy.hub.at_block", 0, 0);

    /**
     * Okno iného modu v zápisníku (osada, štát). {@code key} = kľúč prekladu názvu; pod ním {@code .short}, {@code .text} a {@code .locked}.
     * {@code has} = či ho hráč smie otvoriť (má osadu, je hlavou štátu).
     */
    public record Entry(String key, Predicate<ServerPlayer> has, Consumer<ServerPlayer> open) {
    }

    private static final List<Entry> EXTRAS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Tajné okná (Elita): kto ich nemá, nevidí ich ani ako zamknuté. */
    private static final java.util.Set<String> SECRET = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void secret(String key) { SECRET.add(key); }

    public static void add(Entry entry) {
        EXTRAS.removeIf(e -> e.key().equals(entry.key()));
        EXTRAS.add(entry);
    }

    private static final List<java.util.function.BiConsumer<ServerPlayer, java.util.Map<String, String>>> NOTES = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Živé poznámky na dlaždiciach iného modu: id dlaždice ({@code kľúč okna#kľúč stránky}) → „kľúč prekladu|doplnok“; „-“ dlaždicu skryje. */
    public static void notes(java.util.function.BiConsumer<ServerPlayer, java.util.Map<String, String>> source) { NOTES.add(source); }

    /** Hráč už otvoril okno Majetok (krok sprievodcu). */
    static final String SEEN_WEALTH = "realms_seen_wealth";
    private static final String PINS = "realms_menu_pins";
    public static final int MAX_PINS = 5;

    public static List<String> pins(ServerPlayer p) {
        String all = GuideTrack.kept(p).getStringOr(PINS, "");
        return all.isEmpty() ? List.of() : List.of(all.split("\n"));
    }

    /** Pripne dlaždicu alebo ju odopne; šiesta vytlačí najstaršiu. */
    private static void pin(ServerPlayer p, String id) {
        if (id.isEmpty() || id.indexOf('\n') >= 0) return;
        List<String> all = new ArrayList<>(pins(p));
        if (!all.remove(id)) all.add(id);
        while (all.size() > MAX_PINS) all.removeFirst();
        GuideTrack.keep(p, t -> t.putString(PINS, String.join("\n", all)));
    }

    private HubService() {
    }

    /** Čo v podniku hráča horí: {@code key} pod {@code realms_economy.hub.alert.}, {@code who} = meno firmy, {@code firm} = jej id. */
    public record Alert(String key, String who, String firm) {
    }

    /** Najviac jedna vec na firmu, najvážnejšia prvá: dlh na účte, prázdny pult, zákazníci odchádzajú od vypredaného tovaru. */
    public static List<Alert> alerts(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        List<Alert> out = new ArrayList<>();
        var shops = CommerceService.state(server).shops.shops;
        for (Company co : CompanyService.companiesOf(p)) {
            if (!co.active()) continue;
            String key = alert(co, shops.get(co.id()), EconomyService.state(server).ledger().balance(co.accountId()));
            if (key != null) out.add(new Alert(key, co.name(), co.id()));
        }
        out.sort(Comparator.comparing(a -> a.key().equals("debt") ? 0 : a.key().equals("empty") ? 1 : 2));
        return out;
    }

    static @org.jspecify.annotations.Nullable String alert(Company co, ShopBook.@org.jspecify.annotations.Nullable Shop shop, long balance) {
        if (balance < 0) return "debt";
        if (shop == null || shop.places.isEmpty() || shop.lines.isEmpty()) return null;
        if (shop.lines.stream().allMatch(l -> l.stock + l.bulk <= 0)) return "empty";
        int bought = shop.bought[0] + shop.bought[1] + shop.bought[2];
        return shop.leftStock > 0 && shop.leftStock >= bought ? "short" : null;
    }

    private static void paths(ServerPlayer p, HubSnapshot.View v) {
        GuideTrack.Now now = GuideTrack.now(p);
        v.hud = !GuideTrack.hidden(p);
        v.tracked = now == null ? "" : now.chapter().key();
        v.chosen = GuideTrack.chosen(p);
        for (Guide.Chapter c : Guide.chapters(p)) {
            GuideTrack.Now n = GuideTrack.of(c, p);
            if (n.all() == 0) continue;
            boolean locked = !Guide.unlocked(c, p);
            Guide.Step s = n.step();
            v.paths.add(new HubSnapshot.Path(c.key(), n.done(), n.all(), locked, s == null ? "" : s.key(), s != null && s.open() != null,
                    c.steps().stream().map(x -> new HubSnapshot.Step(x.key(), Guide.look(c, x, p), x.open() != null)).toList()));
        }
        for (Entry e : EXTRAS) if (!SECRET.contains(e.key()) || e.has().test(p)) v.extras.add(new HubSnapshot.Service(Target.EXTRA.ordinal(), e.key(), "", e.has().test(p)));
    }

    public static HubSnapshot.View view(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        HubSnapshot.View v = new HubSnapshot.View();
        v.balance = EconomyService.account(p).balance();
        NpcBank bank = PlayerBankService.ownedBy(p);
        for (Company co : CompanyService.companiesOf(p)) {
            if (!co.active()) continue;
            long balance = EconomyService.state(server).ledger().balance(co.accountId());
            String alert = alert(co, CommerceService.state(server).shops.shops.get(co.id()), balance);
            v.firms.add(new HubSnapshot.Firm(co.id(), co.name(), co.type().translationKey(), sk.realms.economy.commerce.DirectorBook.week(FinanceService.ctx(server), CommerceService.state(server), co.id()), links(server, co, bank), alert == null ? "" : alert, site(server, co), !VenueSite.offers(co.type()).isEmpty()));
            notes(server, co, v);
        }
        v.firms.sort(Comparator.comparing(HubSnapshot.Firm::name, String.CASE_INSENSITIVE_ORDER));
        String home = BankService.home(p).id();
        NpcBank homeBank = PlayerBankService.bank(server, home);
        v.services.add(service(Target.WEALTH, "", true));
        v.services.add(service(Target.CARD, homeBank == null ? "" : homeBank.displayName(), true));
        v.services.add(service(Target.LOANS, "", true));
        v.services.add(service(Target.CENTRAL, "", true));
        v.services.add(service(Target.EXCHANGE, "", true));
        v.services.add(service(Target.TRADE, "", true));
        v.market = MarketTrend.series(server);
        v.desks = AdviceService.desks(p);
        paths(p, v);
        v.pins = pins(p);
        v.today = PurseService.of(p).today();
        for (var n : NOTES) n.accept(p, v.notes);
        return v;
    }

    private static String site(MinecraftServer server, Company co) {
        VenueData.Site s = VenueAccess.building(server, co.id());
        return s == null ? "" : s.venue;
    }

    /** Čísla na dlaždiciach firmy. */
    private static void notes(MinecraftServer server, Company co, HubSnapshot.View v) {
        int people = EconomyService.state(server).companies().employees(co.id()).size();
        v.notes.put("firm.staff|" + co.id(), "realms_economy.hub.note.staff|" + people);
        ShopBook.Shop s = CommerceService.state(server).shops.shops.get(co.id());
        if (s == null) return;
        v.notes.put("shop|" + co.id(), "realms_economy.hub.note.shop|" + s.now.items);
    }

    private static HubSnapshot.Service service(Target t, String note, boolean open) { return new HubSnapshot.Service(t.ordinal(), "", note, open); }

    private static HubSnapshot.Link link(Target t, String id) { return new HubSnapshot.Link(t.ordinal(), id); }

    private static List<HubSnapshot.Link> links(MinecraftServer server, Company co, NpcBank bank) {
        List<HubSnapshot.Link> out = new ArrayList<>(List.of(link(Target.FIRM, co.id())));
        CommerceState trade = CommerceService.state(server);
        if (VenueAccess.building(server, co.id()) != null) out.add(link(Target.BUILDING, co.id()));
        ShopBook.Shop shop = trade.shops.shops.get(co.id());
        if (shop != null && !shop.places.isEmpty()) out.add(link(Target.SHOP, co.id()));
        PlaceBook.Place place = trade.places.places.get(co.id());
        if (place != null && !place.pos.isEmpty()) out.add(link(Target.PLACE, co.id()));
        PressBook.Paper paper = PowerService.state(server).press.papers.get(co.id());
        if (paper != null && !paper.press.isEmpty()) out.add(link(Target.PRESS, co.id()));
        if (co.type() == CompanyType.BANK && bank != null) out.add(link(Target.BANK, co.id()));
        if (co.type() == CompanyType.HOLDING) out.add(link(Target.HOLDING, co.id()));
        if (office(co) != null) out.add(link(Target.OFFICE, co.id()));
        if (co.type() == CompanyType.INVESTMENT_COMPANY) for (Target t : List.of(Target.FUNDS, Target.EQUITY, Target.HEDGE, Target.INFRA)) out.add(link(t, co.id()));
        return out;
    }

    private static CapitalMenu.Kind office(Company co) {
        return switch (co.type()) {
            case MONEYLENDER -> CapitalMenu.Kind.LENDER;
            case BAILIFF -> CapitalMenu.Kind.BAILIFF;
            case AUDITOR -> CapitalMenu.Kind.AUDIT;
            default -> null;
        };
    }

    /** Hlavné okno podniku: jeho pult, banka alebo fondy; ostatné podniky majú prehľad firmy. */
    public static void openMain(ServerPlayer p, String id) {
        Company co = CompanyService.owned(p, id).filter(Company::active).orElse(null);
        if (co == null) return;
        List<HubSnapshot.Link> links = links(p.level().getServer(), co, PlayerBankService.ownedBy(p));
        Target t = Target.FIRM;
        for (Target x : List.of(Target.SHOP, Target.BANK, Target.FUNDS)) if (links.stream().anyMatch(l -> l.target() == x.ordinal())) t = x;
        open(p, t.ordinal(), id);
    }

    /** Otvorí okno, ak naň hráč má právo; inak nespraví nič. */
    public static void open(ServerPlayer p, int target, String id) {
        if (target < 0 || target >= Target.values().length || p.isSpectator() || !p.isAlive()) return;
        Target t = Target.values()[target];
        if (t == Target.HUB) {
            HubMenu.open(p);
            return;
        }
        switch (t) {
            case PATH_DO -> {
                GuideTrack.act(p, id);
                return;
            }
            case PATH_TRACK -> {
                GuideTrack.choose(p, id);
                HubMenu.refresh(p);
                return;
            }
            case PATH_STEPS -> {
                sk.realms.economy.content.GuideContent.open(p);
                return;
            }
            case PATH_HUD, PATH_MARK, PIN -> {
                if (t == Target.PATH_HUD) GuideTrack.hide(p, !GuideTrack.hidden(p));
                else if (t == Target.PATH_MARK) GuideTrack.mark(p, id);
                else pin(p, id);
                // Klávesy počas hry menia to isté bez okna, vtedy sa nič neotvára.
                if (p.containerMenu instanceof HubMenu) HubMenu.refresh(p);
                return;
            }
            case EXTRA -> {
                for (Entry e : EXTRAS) if (e.key().equals(id) && e.has().test(p)) e.open().accept(p);
                return;
            }
            case ADVICE -> {
                int cut = id.indexOf('|');
                if (cut <= 0 || cut > 2 || !id.substring(0, cut).chars().allMatch(Character::isDigit)) return;
                EconomyService.Outcome done = AdviceService.act(p, id.substring(cut + 1), Integer.parseInt(id.substring(0, cut)));
                if (done != null) HubMenu.refresh(p, done);
                return;
            }
            default -> { }
        }
        if (t == Target.CENTRAL) {
            CentralBankService.app(p, id);
            return;
        }
        if (t == Target.WEALTH) {
            GuideTrack.keep(p, k -> k.putBoolean(SEEN_WEALTH, true));
            CommerceMenu.open(p, CommerceMenu.Kind.WEALTH);
            return;
        }
        if (t == Target.OPEN || t == Target.EVENING || t == Target.EMPIRE || t == Target.FIRM && id.isEmpty()) {
            CommerceMenu.open(p, t == Target.EVENING ? CommerceMenu.Kind.EVENING : t == Target.EMPIRE ? CommerceMenu.Kind.EMPIRE : CommerceMenu.Kind.OPEN);
            return;
        }
        if (t == Target.BUILDING) {
            VenueData.Site s = VenueAccess.building(p.level().getServer(), id);
            if (s != null) sk.realms.economy.menu.BuildingMenu.open(p, s);
            return;
        }
        if (t != Target.FUNDS && t.ordinal() >= Target.CARD.ordinal()) {
            service(p, t);
            return;
        }
        Company co = CompanyService.owned(p, id).filter(Company::active).orElse(null);
        if (co == null) return;
        MinecraftServer server = p.level().getServer();
        NpcBank bank = PlayerBankService.ownedBy(p);
        if (links(server, co, bank).stream().noneMatch(l -> l.target() == target)) return;
        switch (t) {
            case FIRM -> registry(p);
            case SHOP -> CommerceMenu.openAway(p, CommerceMenu.Kind.SHOP, CommerceService.state(server).shops.shops.get(id).places.iterator().next());
            case PLACE -> CommerceMenu.openAway(p, CommerceMenu.Kind.MARKETPLACE, CommerceService.state(server).places.places.get(id).pos);
            case PRESS -> PowerMenu.openAway(p, PowerMenu.Kind.PRESS, PowerService.state(server).press.papers.get(id).press);
            case BANK -> PlayerBankNet.openAway(p, bank.id());
            case FUNDS -> ExchangeMenu.openDesk(p, id);
            case EQUITY -> CapitalMenu.open(p, CapitalMenu.Kind.EQUITY, null, null, id);
            case HEDGE -> CapitalMenu.open(p, CapitalMenu.Kind.HEDGE, null, null, id);
            case INFRA -> CapitalMenu.open(p, CapitalMenu.Kind.INFRA, null, null, id);
            case OFFICE -> CapitalMenu.open(p, office(co), null, null, id);
            default -> { }
        }
    }

    private static void registry(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((c, inv, x) -> new CompanyMenu(c, inv, ContainerLevelAccess.NULL), Component.translatable("container.realms_economy.company_registry")));
        if (p.containerMenu instanceof CompanyMenu menu) menu.sendSnapshot(p);
    }

    private static void service(ServerPlayer p, Target t) {
        switch (t) {
            case CARD -> PlayerBankNet.openCounterAway(p, BankService.home(p).id());
            case LOANS -> FinanceMenu.openAway(p, FinanceMenu.Kind.LOANS, BankService.home(p).id());
            case HOLDING -> FinanceMenu.openAway(p, FinanceMenu.Kind.HOLDING, "");
            case TRADE -> FinanceMenu.openAway(p, FinanceMenu.Kind.TRADE, "");
            case EXCHANGE -> {
                p.openMenu(new SimpleMenuProvider((c, inv, x) -> ExchangeMenu.remote(c, inv), Component.translatable("container.realms_economy.broker_book")));
                if (p.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(p);
            }
            default -> { }
        }
    }
}

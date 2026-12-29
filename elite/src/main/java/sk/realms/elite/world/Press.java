package sk.realms.elite.world;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.PowerSavedData;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.net.EliteView;
import sk.realms.elite.net.PressPage;
import sk.realms.elite.trial.Trial;

/**
 * EliNews – noviny Elity (docs/elite/06). Sú to obyčajné vydavateľstvo zakladateľa; prevahu nad ostatnými im drží Economy cez
 * {@link sk.realms.economy.api.Prestige#press}. Tu sa rozhoduje, čo majú čitatelia cítiť, a členom sa posiela tajná strana.
 */
public final class Press {
    /** Pocit drží dva dni, noviny vychádzajú každý deň: kým atrament píše, nikdy nevyprchá. */
    public static final int DAYS = 2;
    private static final int EVERY = 20;
    /** Deň, pre ktorý už členovia tajnú stranu majú. */
    private static long sent = -1;
    /** Kto má tajnú stranu otvorenú. Ostatným sa neposiela vôbec nič, ani zatvorená. */
    private static final java.util.Set<UUID> READERS = new java.util.HashSet<>();

    private Press() {
    }

    static void reset() {
        sent = -1;
        READERS.clear();
    }

    /** Noviny zakladateľa, ktoré majú lis. */
    private static PressBook.@Nullable Paper paper(MinecraftServer server) {
        UUID f = EliteService.order(server).founder();
        if (f == null) return null;
        for (Company co : owned(server, f)) {
            PressBook.Paper p = PowerService.state(server).press.paper(co.id());
            if (p != null && !p.press.isEmpty()) return p;
        }
        return null;
    }

    private static List<Company> owned(MinecraftServer server, UUID who) {
        return EconomySavedData.get(server).state().companies().ownedBy(OwnerKind.PLAYER, who.toString()).stream().filter(co -> co.active() && co.type() == CompanyType.PUBLISHER).toList();
    }

    private static String name(MinecraftServer server, String company) {
        Optional<Company> co = EconomySavedData.get(server).state().companies().company(company);
        return co.map(sk.realms.economy.api.Prestige::pressName).orElse("");
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY != 0) return;
        if (EliteService.order(server).founder() == null) return;
        PressBook.Paper p = paper(server);
        long day = PowerService.lastDay(server);
        if (p != null && p.latest() != null) published(server, p);
        if (day == sent) return;
        sent = day;
        sendAll(server);
    }

    /** Nové číslo vyšlo: čitatelia prijmú pocit, ktorým je napísané. */
    private static void published(MinecraftServer server, PressBook.Paper p) {
        Order o = EliteService.order(server);
        String issue = p.company + "#" + p.latest().no;
        if (issue.equals(o.issue)) return;
        o.issue = issue;
        o.inked = o.ink;
        o.inkedPeople = 0;
        if (o.ink != Order.PLAIN) {
            int reach = reach(server, p);
            List<UUID> readers = Influence.read(server, reach, o.ink);
            o.inkedPeople = readers.size();
            o.members.get(o.seats.get(0)).inked = true;
            EliteApi.printed(server, Influence.emotion(o.ink), DAYS, reach, readers);
        }
        EliteService.dirty(server);
        sent = -1;
    }

    private static int reach(MinecraftServer server, PressBook.Paper p) { return Math.round(PressBook.reachBps(FinanceService.ctx(server), p) / 100F); }

    /** Zvolí atrament pre ďalšie čísla. */
    public static boolean ink(ServerPlayer sp, int ink) {
        if (!EliteService.acting(sp) || !ink(sp.level().getServer(), ink)) return false;
        if (ink != Order.PLAIN) sk.realms.elite.supreme.SupremeService.act(sp, sk.realms.elite.core.Term.NO_INK);
        return true;
    }

    private static boolean ink(MinecraftServer server, int ink) {
        PressBook.Paper p = paper(server);
        Order o = EliteService.order(server);
        if (p == null || o.ink(ink) != Order.Refusal.NONE) return false;
        tint(server, p, o.ink);
        EliteService.dirty(server);
        sendAll(server);
        return true;
    }

    /** Atrament podľa pocitu, pre príkazy cez {@link EliteApi}; {@code null} = bez zásahu. */
    public static boolean ink(MinecraftServer server, @Nullable Emotion emotion) {
        if (emotion == null) return ink(server, Order.PLAIN);
        for (int i = 0; i < Order.INKS; i++) if (Influence.emotion(i) == emotion) return ink(server, i);
        return false;
    }

    /** O čom titulka píše, dopadne podľa pocitu: strach a hnev škodia, pokoj a nadšenie pomáhajú. */
    private static void tint(MinecraftServer server, PressBook.Paper p, int ink) {
        p.tint = ink == Order.PLAIN ? 0 : ink == Order.FEAR || ink == Order.ANGER ? -1 : 1;
        PowerSavedData.get(server).setDirty();
    }

    /** Kto pozíciu stratí, jeho noviny píšu ďalej už len pravdu. */
    static void dismissed(MinecraftServer server, @Nullable UUID was) {
        Order o = EliteService.order(server);
        o.ink = Order.PLAIN;
        if (was != null) for (Company co : owned(server, was)) {
            PressBook.Paper p = PowerService.state(server).press.paper(co.id());
            if (p != null) tint(server, p, Order.PLAIN);
        }
        sendAll(server);
    }

    /** Titulka ďalšieho čísla. */
    public static boolean headline(ServerPlayer sp, int story) {
        if (!EliteService.acting(sp)) return false;
        MinecraftServer server = sp.level().getServer();
        PressBook.Paper p = paper(server);
        if (p == null || !PowerService.state(server).press.print(FinanceService.ctx(server), p, story, p.comment).ok()) return false;
        PowerSavedData.get(server).setDirty();
        return true;
    }

    // ------------------------------------------------------------------ čo je vidno

    private static final int STORIES = 5;

    public static void view(MinecraftServer server, ServerPlayer sp, EliteView.Paper v) {
        v.firm = !owned(server, sp.getUUID()).isEmpty();
        PressBook.Paper p = paper(server);
        if (p == null) return;
        PressBook book = PowerService.state(server).press;
        Finance.Ctx c = FinanceService.ctx(server);
        Order o = EliteService.order(server);
        v.name = name(server, p.company);
        v.no = p.nextNo;
        v.days = (int) Math.max(0, p.nextDay - c.day());
        v.reach = reach(server, p);
        v.trust = (int) Math.round(p.trust * 100);
        v.copies = p.last.sold + p.last.subscribers;
        v.adverts = p.last.adCount;
        v.profit = p.last.profit();
        v.ink = o.ink;
        v.inked = o.inked;
        v.people = o.inkedPeople;
        // Najsilnejší súper, nech je vidno, čo mu ostalo.
        for (PressBook.Paper x : book.papers.values()) {
            int r = x == p ? -1 : reach(server, x);
            if (r <= v.rivalReach && !(v.rivalReach == 0 && x.city())) continue;
            v.rivalReach = r;
            v.rival = x.city() ? "" : name(server, x.company);
        }
        v.stories.addAll(book.available(c, p).stream().limit(STORIES).toList());
        v.headline = p.ready ? p.headline : v.stories.isEmpty() ? 0 : v.stories.getFirst().id;
    }

    private static int seat(MinecraftServer server, UUID who) {
        for (int i = 0; i < Order.SEATS; i++) if (who.equals(Trial.holder(server, i))) return i;
        return -1;
    }

    /** Tajná strana pre jedného hráča; kto do Elity nepatrí, dostane prázdnu a zavretú. */
    public static PressPage page(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        PressPage out = new PressPage();
        Order o = EliteService.order(server);
        int seat = o.isFounder(sp.getUUID()) ? 0 : seat(server, sp.getUUID());
        PressBook.Paper p = paper(server);
        if (seat < 0 || p == null) return out;
        PressBook book = PowerService.state(server).press;
        Finance.Ctx c = FinanceService.ctx(server);
        out.open = true;
        out.company = p.company;
        out.name = name(server, p.company);
        out.no = p.latest() == null ? 0 : p.latest().no;
        out.inked = o.inked;
        out.ink = o.ink;
        out.people = o.inkedPeople;
        out.reach = reach(server, p);
        for (PressBook.Paper x : book.papers.values()) if (x != p) out.rivals += reach(server, x);
        // Peniaze sú vec zakladateľa: ostatní členovia správy z burzy vopred nedostanú.
        for (PressBook.Story s : book.stories) if (s.publicDay > c.day() && (seat == 0 || s.topic.equals("city")) && out.tomorrow.size() < 4) out.tomorrow.add(s);
        return out;
    }

    public static void send(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(EliteNetwork.Page.TYPE)) return;
        PressPage page = page(sp);
        boolean had = page.open ? !READERS.add(sp.getUUID()) : READERS.remove(sp.getUUID());
        if (!page.open && !had) return;
        PacketDistributor.sendToPlayer(sp, new EliteNetwork.Page(EliteNetwork.GSON.toJson(page), page.open ? EliteApi.page(sp.level().getServer()) : List.of()));
    }

    public static void sendAll(MinecraftServer server) { for (ServerPlayer sp : server.getPlayerList().getPlayers()) send(sp); }
}

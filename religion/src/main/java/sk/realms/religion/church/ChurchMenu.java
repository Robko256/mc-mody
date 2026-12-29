package sk.realms.religion.church;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.world.EconomyService;
import sk.realms.religion.compat.StateLink;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.core.Estate;
import sk.realms.religion.core.God;
import sk.realms.religion.core.Grain;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.world.CultService;

/** Okno cirkvi bez slotov, otvorí ho každý. Čo smie vedieť len kult, dostane len jeho boh. */
public class ChurchMenu extends AbstractContainerMenu {
    public static final class Town {
        public String id = "", name = "";
    }

    public static final class Motion {
        public int id, yes, needed;
        public String kind = "", law = "";
        public boolean done;
    }

    public static final class Runner {
        public int party;
        public String name = "";
    }

    public static final class Candidate {
        public String id = "", name = "", program = "";
        public int age, votes;
    }

    public static final class Rite {
        public String kind = "", who = "", town = "";
        public int ago;
    }

    public static final int MAX_RITES = 6;

    public static final class Scandal {
        public String kind = "", name = "", reply = "";
        public boolean open;
    }

    public static final class Line {
        public String key = "", arg = "";
    }

    public static final class House {
        public String order = "", town = "";
    }

    public static final class View {
        /** O koľko dní je ďalšia nedeľa a koľko ľudí v meste chodí na omše. */
        public int sunday, faithful;
        public List<Rite> rites = new ArrayList<>();
        /** Štyri rehole v poradí; {@code town} prázdne = ešte neprišli. */
        public List<House> houses = new ArrayList<>();
        /** Posol Úsvitu, povesť cirkvi a škandály (skryté vidí len zakladateľ s kultom). */
        public List<Line> issue = new ArrayList<>();
        public List<Scandal> scandals = new ArrayList<>();
        public int reputation;
        public boolean bought, planted;
        public long printer;
        /** Mená štyroch pomocníkov pápeža. */
        public List<String> officers = new ArrayList<>();
        /** Pokladnica, posledný týždeň, kostoly a kláštory. */
        public long treasury, income, spent;
        public int churches, cloisters;
        /** O koľko dní je sviatok a aký; o koľko dní začína výkup (0 = vykupujú teraz). */
        public int feastIn, supplyIn;
        public String feast = "";
        public long[] prices = new long[3];
        public int[] stock = new int[3];
        public boolean weddings, marriage, cursed, concordat, shunned;
        public List<Runner> runners = new ArrayList<>();
        public boolean endorsed;
        /** Zrnká vidí len zakladateľ: ktoré má a ktoré sa dá práve vziať. */
        public boolean[] grains = new boolean[7], ready = new boolean[7];
        public int retreat;
        /** Exorcista mesta; prázdne meno = žiadny. */
        public String exorcist = "";
        public int doubt, seen;
        public boolean fallen;
        public List<Town> towns = new ArrayList<>();
        public int town;
        public String priest = "", bishop = "", archbishop = "", cardinal = "", seminarian = "", pope = "", program = "", state = "";
        public long favour, balance, sermon, vote, recognition;
        public long[] gifts = new long[3];
        public boolean founder, head, recognised;
        public int sermonWait, cardinals, believers, gift;
        /** Ako blízko je pápež k menu; dostane ho len zakladateľ. */
        public int suspicion;
        /** Konkláve: {@code round} je počet hotových kôl. */
        public boolean conclave, canPush;
        public int round, needed;
        public List<Candidate> candidates = new ArrayList<>();
        public List<Motion> motions = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    public enum Action { TOWN, DONATE, PRAISE, PEACE, YES, NO, RECOGNISE, PUSH, SPREAD, INVENT, BUY, PLANT, SUPPLY, PENANCE, CONCORDAT, ENDORSE, GRAIN }

    private @Nullable View view;
    private @Nullable UUID town;

    public ChurchMenu(int containerId) { super(CultContent.CHURCH_MENU.get(), containerId); }

    /** {@code at} = mesto kostola; {@code null} = prvé. */
    public static boolean open(ServerPlayer sp, @Nullable UUID at) {
        if (ChurchService.parishes(sp.level().getServer()).isEmpty()) return false;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChurchMenu(id), Component.translatable("realms_religion.church.window")));
        if (!(sp.containerMenu instanceof ChurchMenu m)) return false;
        m.town = at;
        m.send(sp, null, Church.Answer.NONE);
        return true;
    }

    /** Ukáže dané mesto (aj pre testy). */
    public ChurchMenu at(UUID town) {
        this.town = town;
        return this;
    }

    public @Nullable View view() { return view; }

    public void setView(View v) { this.view = v; }

    public void handle(ServerPlayer sp, Action a, int number) {
        MinecraftServer server = sp.level().getServer();
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        if (all.isEmpty()) return;
        ChurchService.Parish p = here(all);
        Church.Answer r = switch (a) {
            case TOWN -> {
                town = all.get(Math.floorMod(number, all.size())).town();
                yield Church.Answer.NONE;
            }
            case DONATE -> ChurchService.donate(sp, p.town(), number);
            case PRAISE -> ChurchService.preach(sp, p.town(), false);
            case PEACE -> ChurchService.preach(sp, p.town(), true);
            case YES -> ChurchService.sway(sp, p.town(), number, true);
            case NO -> ChurchService.sway(sp, p.town(), number, false);
            case RECOGNISE -> ChurchService.recognise(sp, p.town());
            case SPREAD -> ChurchService.spread(sp, p.town());
            case INVENT -> ChurchService.invent(sp, p.town());
            case BUY -> ChurchService.printer(sp, p.town(), false);
            case PLANT -> ChurchService.printer(sp, p.town(), true);
            case SUPPLY -> Treasury.supply(sp);
            case GRAIN -> ChurchService.grain(sp, p.town(), number);
            case PENANCE -> Treasury.penance(sp);
            case CONCORDAT -> Treasury.concordat(sp, p.town());
            case ENDORSE -> ChurchService.endorse(sp, p.town(), number);
            case PUSH -> {
                View now = view(sp);
                yield number >= 0 && number < now.candidates.size() ? ChurchService.push(sp, now.candidates.get(number).id) : Church.Answer.NO_CONCLAVE;
            }
        };
        send(sp, a, r);
    }

    private ChurchService.Parish here(List<ChurchService.Parish> all) { return all.stream().filter(x -> x.town().equals(town)).findFirst().orElse(all.getFirst()); }

    private void send(ServerPlayer sp, @Nullable Action a, Church.Answer r) {
        View v = view(sp);
        v.ok = r == Church.Answer.NONE;
        v.message = !v.ok ? "realms_religion.church.no." + r.name().toLowerCase(java.util.Locale.ROOT)
                : a == null || a == Action.TOWN ? "" : "realms_religion.church.ok." + a.name().toLowerCase(java.util.Locale.ROOT);
        CultNetwork.send(sp, new CultNetwork.ChurchSnapshot(containerId, CultNetwork.GSON.toJson(v)));
    }

    public View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        if (all.isEmpty()) return v;
        ChurchService.Parish p = here(all);
        town = p.town();
        for (ChurchService.Parish x : all) {
            Town t = new Town();
            t.id = x.town().toString();
            t.name = x.name();
            v.towns.add(t);
        }
        v.town = all.indexOf(p);
        ChurchService.staff(server);
        Church church = ChurchData.get(server).church;
        Church.Diocese d = church.diocese(p.town().toString());
        long day = EconomyService.day(server);
        String who = sp.getUUID().toString(), town_ = p.town().toString();
        v.treasury = Treasury.balance(server);
        v.income = church.income;
        v.spent = church.spent;
        v.churches = all.size();
        v.cloisters = church.houses.size();
        long feast = Estate.next(day);
        v.feastIn = (int) (feast - day);
        v.feast = Estate.of(feast).key();
        long supply = Estate.supplyFor(day);
        long start = day;
        while (Estate.supplyFor(start) < 0) start++;
        v.supplyIn = (int) (start - day);
        long[] base = {Estate.BREAD, Estate.CANDLE, Estate.BERRIES};
        for (int i = 0; i < 3; i++) {
            v.prices[i] = PriceLevel.live(base[i]);
            v.stock[i] = supply >= 0 && church.stocked == supply ? church.stock[i] : 0;
        }
        v.weddings = church.weddings;
        v.marriage = church.marriage;
        v.cursed = church.excommunicated.contains(who);
        if (CultService.commands(sp, God.FOUNDER)) {
            var now = ChurchService.now(sp, p);
            for (Grain g : Grain.values()) {
                v.grains[g.ordinal()] = g.has(church);
                v.ready[g.ordinal()] = !g.has(church) && g.ready(church, now);
            }
        }
        v.shunned = Treasury.shunned(server) > 0;
        StateLink.State state = ChurchService.state(server, p);
        if (state != null) {
            v.concordat = church.concordats.contains(state.id().toString());
            v.endorsed = church.endorsed.contains(state.id() + ":" + state.election());
            for (var r : state.runners().stream().limit(3).toList()) {
                Runner x = new Runner();
                x.party = r.party();
                x.name = r.name();
                v.runners.add(x);
            }
        }
        v.priest = p.priest() == null ? ChurchService.name(Church.body("priest:" + town_)) : p.priestName();
        v.bishop = named(church.find(Church.Rank.BISHOP, town_));
        v.seminarian = named(church.find(Church.Rank.SEMINARIAN, town_));
        StateLink.State here = ChurchService.state(server, p);
        v.archbishop = here == null ? "" : named(church.find(Church.Rank.ARCHBISHOP, here.id().toString()));
        var cardinals = church.of(Church.Rank.CARDINAL);
        v.cardinals = cardinals.size();
        v.cardinal = cardinals.isEmpty() ? "" : cardinals.getFirst().name;
        v.pope = church.popeName;
        v.program = church.program().key();
        v.believers = ChurchService.believers(all);
        v.gift = church.gift(v.believers);
        v.favour = church.favour(d, who, day);
        v.balance = CultService.balance(sp);
        for (int i = 0; i < 3; i++) v.gifts[i] = PriceLevel.live(Church.GIFTS[i]);
        v.sermon = PriceLevel.live(Church.SERMON);
        v.vote = PriceLevel.live(Church.VOTE);
        v.recognition = PriceLevel.live(Church.RECOGNITION);
        v.founder = CultService.commands(sp, sk.realms.religion.core.God.FOUNDER);
        v.suspicion = v.founder ? church.suspicion : 0;
        v.sermonWait = (int) Math.max(0, d.preached + Church.WEEK - day);
        if (church.conclave != null) {
            v.conclave = true;
            v.round = church.conclave.round;
            v.needed = church.needed(day);
            v.canPush = ChurchService.cult(sp) != null && church.conclave.pushed != church.conclave.round;
            var tally = church.tally();
            for (Church.Clergy c : church.electors(day)) {
                Candidate out = new Candidate();
                out.id = c.id;
                out.name = c.name;
                out.program = c.program.key();
                out.age = c.age(day);
                out.votes = tally.getOrDefault(c.id, 0);
                v.candidates.add(out);
            }
        }
        v.sunday = (int) Math.floorMod(Church.WEEK - day % Church.WEEK, (long) Church.WEEK);
        v.faithful = (int) sk.realms.civilization.api.CivilizationApi.people(server, p.town()).stream().filter(x -> church.faithful(x.id().toString(), day)).count();
        for (Church.Order o : Church.Order.values()) {
            House out = new House();
            out.order = o.key();
            Church.House h = church.house(o);
            if (h != null) out.town = all.stream().filter(x -> x.town().toString().equals(h.town)).map(ChurchService.Parish::name).findFirst().orElse("");
            v.houses.add(out);
        }
        v.reputation = church.reputation;
        v.bought = church.bought;
        v.planted = church.planted;
        v.printer = PriceLevel.live(sk.realms.religion.core.Gazette.PRINTER);
        for (var l : church.issue) {
            Line out = new Line();
            out.key = l.key;
            out.arg = l.arg;
            v.issue.add(out);
        }
        boolean ears = v.founder && CultService.cult(server).level >= 1;
        for (var x : sk.realms.religion.core.Gazette.visible(church, ears)) {
            if (v.scandals.size() >= 3) break;
            Scandal out = new Scandal();
            out.kind = x.kind.key();
            out.name = x.name;
            out.open = x.open;
            out.reply = x.reply.key();
            v.scandals.add(out);
        }
        for (Church.Office o : Church.Office.values()) v.officers.add(named(church.officer(o)));
        v.retreat = (int) church.retreats.stream().filter(x -> x.town.equals(town_)).count();
        Church.Exorcist e = church.exorcist(town_);
        if (e != null) {
            v.exorcist = e.name;
            v.doubt = e.doubt;
            v.seen = e.seen.size();
            v.fallen = e.fallen;
        }
        for (int i = church.rites.size() - 1; i >= 0 && v.rites.size() < MAX_RITES; i--) {
            Church.Rite r = church.rites.get(i);
            if (!r.town.equals(p.name())) continue;
            Rite out = new Rite();
            out.kind = r.kind;
            out.who = r.who;
            out.ago = (int) Math.max(0, day - r.day);
            v.rites.add(out);
        }
        StateLink.State s = ChurchService.state(server, p);
        if (s != null) {
            v.state = s.name();
            v.head = s.head().equals(sp.getUUID());
            v.recognised = church.recognised.contains(who);
            for (StateLink.Motion m : s.motions()) {
                if (v.motions.size() >= 6) break;
                Motion out = new Motion();
                out.id = m.id();
                out.kind = m.kind();
                out.law = m.law();
                out.yes = m.yes();
                out.needed = m.needed();
                out.done = d.swayed.contains(s.id() + ":" + m.id());
                v.motions.add(out);
            }
        }
        return v;
    }

    private static String named(Church.Clergy c) { return c == null ? "" : c.name; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

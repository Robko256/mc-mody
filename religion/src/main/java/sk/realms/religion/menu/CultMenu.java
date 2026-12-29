package sk.realms.religion.menu;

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
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.Inner;
import sk.realms.religion.core.Words;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.world.CultService;
import sk.realms.religion.world.InnerService;
import sk.realms.religion.world.People;

/** Okno kultu bez slotov. Údaje dostane len boh, ktorému kult patrí. */
public class CultMenu extends AbstractContainerMenu {
    /** Pocity, ktorými vie pápež dať napísať EliNews (EliteApi.ink); poradie = tlačidlá a atramenty v Order Elity. */
    public static final List<Emotion> INKS = List.of(Emotion.FEAR, Emotion.ANGER, Emotion.CONTENT, Emotion.AMBITION);

    /** Poradie záložky s archívom a koľko najnovších tajomstiev ukáže. */
    public static final int PEOPLE = 1, ARCHIVE = 4, COCOONS = 5, NIGHT = 6, SECRETS = 48;

    /** Človek v ktoromkoľvek zozname; {@code percent} a {@code days} znamenajú podľa zoznamu pripravenosť, vplyv alebo dni. */
    public static final class Row {
        public String id = "", name = "", role = "", place = "", emotion = "", cause = "", who = "";
        public int rank, percent, days, power;
        /** Stupeň 1 až 5, moc kardinála (−1 = žiadna), koľko dní ešte zrastá so symbiontom a či ho lieči cirkev. */
        public int depth, held = -1, fuse;
        public boolean healed;
        public boolean silent, reader, ripe, busy, known, picked;
    }

    public static final class Line {
        public long day;
        public String key = "";
        public List<String> args = new ArrayList<>();
    }

    /** Vnútorný poriadok kultu zakladateľa: kukly, súd, obrad a váha oproti cirkvi. */
    public static final class Rule {
        /** {@code days} = noci do dozretia, {@code percent} = koľko ľudí smúti, {@code power} = v koľkých ľuďoch symbiont žil. */
        public List<Row> cocoons = new ArrayList<>();
        /** Zradca; {@code days} = koľká noc súdu, {@code ripe} = tretiu noc príde exorcista. */
        public @Nullable Row trial;
        /** Koho lieči cirkev a koľko nocí ostáva. */
        public String patient = "", mood = "";
        public int patientDays, moodDays, omen = -1, omenDays, omenWait, weight, church, strength, reach, seats;
        public boolean parson, ripe;
        /** Ktoré moci už niekto drží. */
        public List<Integer> held = new ArrayList<>();
        /** Koľko ľudí je na ktorom stupni. */
        public int[] depth = new int[6];
    }

    public static final class View {
        /** Len kult zakladateľa. */
        public @Nullable Rule rule;
        /** Pozícia boha, ktorému kult patrí, a koľko duší mu priniesol a koľko ľudí mu dušu zasvätilo. */
        public int seat, souls, pledged;
        /** Pocit, ktorým práve píšu EliNews (poradie v {@link #INKS}), −1 = žiadny. */
        public int wish = -1;
        /** Záložka, ktorá sa má otvoriť, a krycí obchod: −1 nemá miesto, 0 stavia sa, 1 stojí. */
        public int tab = -1, city = -1, deeds;
        /** Moc kardinála (−1 = žiadna) a o koľko dní ju môže zmeniť. */
        public int power = -1, powerWait;
        public int level, influence, crypt, people, slots, hands, freedom, rite, task, reach, taken, sent, done;
        /** {@code crypt}: −1 nemá miesto, inak hotová úroveň. {@code quiet} = dni do tíchnutia. */
        public long quiet, price, upkeep, order, balance, given;
        public String up = "", ink = "", vacancy = "";
        public boolean here, dark, gather;
        public List<Row> members = new ArrayList<>(), subjects = new ArrayList<>(), found = new ArrayList<>(), chosen = new ArrayList<>(), targets = new ArrayList<>(), secrets = new ArrayList<>(), orders = new ArrayList<>();
        public List<Line> reports = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    private @Nullable View view;
    /** Ktorého kultu je toto okno; len na serveri. */
    private int seat;

    public CultMenu(int containerId) { super(CultContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) { open(sp, -1); }

    public static void open(ServerPlayer sp, int tab) {
        if (!CultService.god(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CultMenu(id), Words.tr(java.util.Objects.requireNonNull(CultService.cult(sp)), "window")));
        if (sp.containerMenu instanceof CultMenu m) m.send(sp, null, Refusal.NONE, tab);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    public void handle(ServerPlayer sp, CultNetwork.Action a, int number, String person) {
        Cult c = CultService.cult(sp);
        // Kým bolo okno otvorené, zakladateľ mohol začať skúšať iného člena.
        if (c == null || c.seat != seat) return;
        MinecraftServer server = sp.level().getServer();
        UUID id = null;
        try {
            if (!person.isEmpty()) id = UUID.fromString(person);
        } catch (IllegalArgumentException bad) {
            return;
        }
        boolean needs = switch (a) {
            case FOUND, SEAL, GRANT, LEVEL, FREEDOM, RITE, INK, GATHER, POWER, MERCY, MOOD, OMEN -> false;
            default -> true;
        };
        if (needs && id == null) return;
        Refusal r = switch (a) {
            case FOUND -> CultService.found(sp);
            case SEAL -> {
                if (c.pope() == null) yield Refusal.NO_POPE;
                if (c.site != null && (c.level < 3 || c.city != null)) yield Refusal.ALREADY;
                CultService.seal(sp);
                yield Refusal.NONE;
            }
            case GRANT -> CultService.grant(sp, false);
            case LEVEL -> CultService.grant(sp, true);
            case FREEDOM -> {
                c.freedom = Cult.Freedom.values()[Math.floorMod(number, 3)];
                yield Refusal.NONE;
            }
            case RITE -> CultService.rite(sp);
            case GATHER -> CultService.gather(sp);
            case POWER -> CultService.wield(sp, Cult.Power.values()[Math.floorMod(number, Cult.Power.values().length)]);
            case PROMOTE -> {
                Refusal up = c.promote(person);
                sk.realms.religion.crypt.Wall.show(server, c);
                yield up;
            }
            case EXPEL -> CultService.expel(sp, id);
            case CALL -> CultService.call(sp, person);
            case PICK -> c.favour(person);
            case TAKE -> CultService.take(sp, id);
            case DROP -> c.drop(person, EconomyService.day(server));
            case CLAIM -> CultService.claim(sp, id);
            case SEND -> CultService.send(sp, id, true);
            case FREE -> CultService.send(sp, id, false);
            case ORDER -> CultService.order(sp, Cult.Task.of(number), id);
            case ORDAIN -> InnerService.ordain(sp, person, Cult.Power.values()[Math.floorMod(number, Cult.Power.values().length)]);
            case RECALL -> InnerService.recall(sp, id);
            case WRAP -> InnerService.wrap(sp, id);
            case BURN -> InnerService.burn(sp, person);
            case MERCY -> InnerService.mercy(sp);
            case MOOD -> c.inner() == null ? Refusal.NOT_YOURS : CultService.rite(sp, Inner.MOODS.get(Math.floorMod(number, Inner.MOODS.size())));
            case OMEN -> InnerService.prophesy(sp, Inner.Omen.of(number));
            case INK -> CultService.ink(sp, number >= 0 && number < INKS.size() ? INKS.get(number) : null);
        };
        CultData.get(server).setDirty();
        send(sp, a, r, -1);
    }

    private void send(ServerPlayer sp, CultNetwork.@Nullable Action a, Refusal r, int tab) {
        View v = view(sp);
        seat = v.seat;
        v.tab = tab;
        v.ok = r == Refusal.NONE;
        v.message = !v.ok ? "realms_religion." + CultService.key(r) : a == null || a == CultNetwork.Action.FREEDOM ? "" : "realms_religion.ok." + a.name().toLowerCase(java.util.Locale.ROOT);
        CultNetwork.send(sp, new CultNetwork.Snapshot(containerId, CultNetwork.GSON.toJson(v)));
    }

    private static Row row(MinecraftServer server, String id, String name) {
        Row r = new Row();
        r.id = id;
        r.name = name;
        Folk.Person p = Folk.find(server, UUID.fromString(id));
        if (p != null && !p.roles().isEmpty()) {
            r.role = p.roles().getFirst().key();
            r.place = p.roles().getFirst().place();
        }
        return r;
    }

    private static Row row(MinecraftServer server, Folk.Person p) { return row(server, p.id().toString(), p.name()); }

    private static @Nullable Rule rule(MinecraftServer server, Cult c, long day) {
        Inner in = c.inner();
        if (in == null) return null;
        Rule u = new Rule();
        for (Inner.Cocoon x : in.cocoons) {
            Row r = row(server, x.id, x.name);
            r.days = x.nights(day);
            r.ripe = x.ripe(day);
            r.percent = x.kin.size();
            r.power = x.lives;
            u.cocoons.add(r);
        }
        u.ripe = in.next(day) != null;
        if (in.trial != null) {
            u.trial = row(server, in.trial.id, in.trial.name);
            u.trial.days = Math.min(Inner.TRIAL, in.trial.nights + 1);
            u.trial.ripe = in.rescue(c);
        }
        Cult.Member p = in.patient(c);
        if (p != null) {
            u.patient = p.name;
            u.patientDays = (int) Math.max(1, p.healed + in.patience(c) - day);
        }
        if (in.mood != null && day - in.moodDay < Cult.WEEK) {
            u.mood = in.mood.key();
            u.moodDays = (int) (in.moodDay + Cult.WEEK - day);
        }
        if (in.omen != null) u.omen = in.omen.ordinal();
        u.omenDays = (int) Math.max(0, in.omenDay + Inner.PROPHECY - day);
        u.omenWait = in.omenWait(day);
        u.weight = in.weight(c);
        u.church = in.church;
        u.strength = in.strength(c);
        u.reach = Math.min(in.reach(c), Folk.all(server).size());
        u.seats = Inner.seats(c.level);
        u.parson = in.parson;
        for (Cult.Member m : c.members) {
            if (m.rank == Cult.Rank.CARDINAL && m.power != null) u.held.add(m.power.ordinal());
            if (!c.made(m)) u.depth[Math.clamp(m.depth, 0, 5)]++;
        }
        return u;
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        Cult c = CultService.cult(sp);
        if (c == null) return v;
        MinecraftServer server = sp.level().getServer();
        v.seat = c.seat;
        v.souls = c.souls;
        v.pledged = c.pledged.size();
        long day = EconomyService.day(server);
        v.level = c.level;
        v.balance = CultService.balance(sp);
        if (c.level == 0) return v;
        v.influence = c.influence;
        v.crypt = c.site == null ? -1 : c.site.built;
        v.city = c.city == null ? -1 : c.city.built;
        v.power = c.power == null ? -1 : c.power.ordinal();
        v.powerWait = (int) Math.max(0, c.powered + Cult.WEEK - day);
        v.deeds = Cult.deeds(c.level + 1);
        v.people = c.most();
        v.rule = rule(server, c, day);
        v.slots = c.slots();
        v.hands = c.hands();
        v.freedom = c.freedom.ordinal();
        v.rite = (int) Math.max(0, c.rite + Cult.WEEK - day);
        v.quiet = c.quiet(day);
        v.price = CultService.price(sp);
        v.upkeep = c.upkeep(PriceLevel::live);
        v.order = Cult.orderPrice(PriceLevel::live);
        v.given = c.given;
        v.taken = c.taken;
        v.sent = c.sent;
        v.done = c.done;
        v.up = c.ready() == Refusal.NONE ? "" : CultService.key(c.ready());
        v.wish = EliteService.order(server).ink;
        v.vacancy = c.vacancy() == null ? "" : c.vacancy().name().toLowerCase(java.util.Locale.ROOT);
        v.gather = c.mayGather(day) == Refusal.NONE;
        v.here = CultService.present(sp);
        v.dark = sp.level().isDarkOutside();
        if (c.ink != null && day < c.inkUntil) {
            v.ink = c.ink.key();
            v.reach = c.inkReach;
        }
        for (Cult.Member m : c.members) {
            Row r = row(server, m.id, m.name);
            r.rank = m.rank.ordinal();
            r.days = (int) (day - m.since);
            r.silent = m.silent;
            r.busy = c.busy(m.id);
            r.picked = m.id.equals(c.favoured);
            r.depth = m.depth;
            r.healed = m.healed >= 0;
            if (c.inner() != null && m.power != null && m.rank == Cult.Rank.CARDINAL) {
                r.held = m.power.ordinal();
                r.fuse = (int) Math.max(0, m.fused - day);
            }
            v.members.add(r);
        }
        for (Cult.Subject s : c.subjects) {
            Row r = row(server, s.id, s.name);
            r.emotion = s.emotion.key();
            r.cause = s.cause;
            r.percent = (int) s.ready;
            r.ripe = s.ripe();
            r.power = s.power;
            r.days = (int) Math.ceil((100 - s.ready) / (100.0 / s.days * (1 + c.press(s.emotion, day) / 100.0)));
            v.subjects.add(r);
        }
        for (People.Pick p : People.subjects(server, c, 6)) {
            Row r = row(server, p.person());
            r.emotion = p.emotion().key();
            r.cause = p.cause();
            r.who = p.who();
            r.percent = p.level();
            r.days = c.prepare(p.level(), p.stubborn());
            r.reader = p.reader();
            v.found.add(r);
        }
        for (Cult.Chosen h : c.chosen) {
            Row r = row(server, h.id, h.name);
            r.emotion = h.emotion.key();
            r.power = h.power;
            v.chosen.add(r);
        }
        for (Folk.Person p : People.targets(server, c, 24)) {
            Row r = row(server, p);
            r.percent = p.standing();
            r.known = c.knows(r.id);
            v.targets.add(r);
        }
        if (c.level > 2) for (String id : c.confessed.reversed()) {
            Folk.Person p = v.secrets.size() < SECRETS ? Folk.find(server, UUID.fromString(id)) : null;
            if (p == null) continue;
            Row r = row(server, p);
            List<String> told = CultService.secret(server, p);
            r.emotion = told.get(1).substring(1);
            r.percent = p.wealth();
            r.cause = told.get(3).substring(1);
            r.who = told.get(4);
            r.busy = c.orders.stream().anyMatch(o -> o.target.equals(id));
            v.secrets.add(r);
        }
        for (Cult.Order o : c.orders) {
            Row r = row(server, o.target, o.name);
            r.rank = o.task.ordinal();
            r.who = o.doerName;
            r.days = (int) Math.ceil(o.left);
            v.orders.add(r);
        }
        for (Cult.Report p : c.reports) {
            Line l = new Line();
            l.day = day - p.day;
            l.key = p.key;
            l.args = p.args;
            v.reports.add(l);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

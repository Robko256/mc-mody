package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.PowerService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.NpcService;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.core.Order;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;
import sk.realms.religion.core.Words;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.crypt.Shop;
import sk.realms.religion.crypt.Wall;
import sk.realms.religion.menu.CultMenu;

/** Všetko, čo kult robí vo svete. O všetkom rozhoduje server a rozkazuje len boh, ktorému kult patrí. */
public final class CultService {
    public static final String MEMBER = "cult", CHOSEN = "chosen";
    /** Koľko dní drží, čo príkaz alebo vyslaný človek spustí. */
    static final int DAYS = 7;
    /** Najviac ľudí, na ktorých sa prenesie emócia vyslaného. */
    static final int CROWD = 40;
    /** Dar jedného člena pri obrade. */
    private static final long GIFT = 10;
    /** Tak ďaleko od chatrče ešte siaha krypta. */
    private static final int NEAR = 60;

    private CultService() {
    }

    /** Kult zakladateľa. */
    public static Cult cult(MinecraftServer server) { return CultData.get(server).cult(0); }

    /**
     * Kult, ktorému hráč práve velí; {@code null} = žiadnemu. Zakladateľ, ktorý skúša iného člena (kláves N), velí jeho kultu
     * a jeho vlastný medzitým len beží. Kým kult toho člena ešte nie je, ostáva zakladateľovi jeho.
     */
    public static @Nullable Cult cult(ServerPlayer sp) {
        Order o = EliteService.order(server(sp));
        God g = God.at(o.role(sp.getUUID()));
        if (g == null && EliteService.founder(sp)) g = God.FOUNDER;
        return g == null ? null : CultData.get(server(sp)).cult(g.seat);
    }

    public static boolean commands(ServerPlayer sp, God g) {
        Cult c = cult(sp);
        return c != null && c.kind() == g;
    }

    /** Kult, do ktorého krypty alebo obchodu toto miesto patrí; {@code null} = žiadnemu. */
    public static @Nullable Cult at(ServerLevel level, BlockPos pos) {
        Cult best = null;
        double near = NEAR * NEAR;
        String world = level.dimension().identifier().toString();
        for (Cult c : CultData.get(level.getServer()).cults()) for (Cult.Site s : new Cult.Site[]{c.site, c.city}) {
            if (s == null || !s.world.equals(world)) continue;
            double d = Math.pow(s.x - pos.getX(), 2) + Math.pow(s.z - pos.getZ(), 2);
            if (d >= near) continue;
            near = d;
            best = c;
        }
        return best;
    }

    /** Je hráč bohom tohto miesta? V cudzej krypte je aj iný boh len hosť. */
    private static boolean master(ServerPlayer sp, BlockPos pos) {
        Cult mine = cult(sp), here = at(sp.level(), pos);
        return mine != null && (here == null || here == mine);
    }

    static void dirty(MinecraftServer server) { CultData.get(server).setDirty(); }

    /** Velí hráč práve niektorému kultu? */
    public static boolean god(ServerPlayer sp) { return cult(sp) != null; }

    /** Kult hráča, o ktorom už vieme, že niektorému velí. */
    private static Cult mine(ServerPlayer sp) { return java.util.Objects.requireNonNull(cult(sp)); }

    private static MinecraftServer server(ServerPlayer sp) { return sp.level().getServer(); }

    private static long day(MinecraftServer server) { return EconomyService.day(server); }

    /** Boh tohto kultu, ak práve hrá. */
    static @Nullable ServerPlayer god(MinecraftServer server, Cult c) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (cult(p) == c) return p;
        return null;
    }

    public static void say(ServerPlayer sp, String key, Object... args) {
        Cult c = cult(sp);
        sp.sendOverlayMessage(Words.tr(c == null ? God.FOUNDER : c.kind(), key, args));
    }

    public static String key(Refusal r) { return "refusal." + r.name().toLowerCase(java.util.Locale.ROOT); }

    // ------------------------------------------------------------------ založenie a členovia

    /** Z podstaty boha sa zrodí pápež; telo dostane, keď jeho boh prvýkrát vojde do krypty. */
    public static Refusal found(ServerPlayer sp) {
        Cult c = cult(sp);
        if (c == null) return Refusal.NOT_YOURS;
        MinecraftServer server = server(sp);
        if (c.level == 0 && c.pope() == null && !pay(sp, PriceLevel.live(Cult.FOUNDING), "realms_religion.memo.level")) return Refusal.NO_MONEY;
        Refusal r = c.found(sp.getUUID().toString(), day(server));
        if (r != Refusal.NONE) return r;
        if (c.site == null) seal(sp);
        dirty(server);
        return r;
    }

    /** Svet z prvej verzie mal za pápeža vybraného človeka: ten dostane slobodu a nahradí ho pápež zrodený z boha. */
    private static void reborn(MinecraftServer server, Cult c) {
        Cult.Member p = c.pope();
        if (p == null || p.id.equals(Cult.popeId(c.seat))) return;
        free(server, c, p.uuid());
        p.id = Cult.popeId(c.seat);
        p.name = Cult.popeName(c.seat);
        p.silent = false;
        dirty(server);
    }

    /** Pozícia dostala iného držiteľa: kult aj jeho ľudia odteraz slúžia jemu. */
    private static void inherit(MinecraftServer server, Cult c) {
        UUID now = Trial.holder(server, c.seat);
        if (c.level == 0 || now == null || now.toString().equals(c.god)) return;
        String old = c.god;
        c.god = now.toString();
        for (Cult.Member m : c.members) rebind(server, c, m.uuid(), old, MEMBER, 80);
        for (Cult.Chosen h : c.chosen) rebind(server, c, h.uuid(), old, CHOSEN, will(c));
        dirty(server);
    }

    private static void rebind(MinecraftServer server, Cult c, UUID who, String old, String power, int freedom) {
        if (!Minds.obeys(server, who, old)) return;
        Minds.unbind(server, who);
        Minds.bind(server, who, c.god, power, freedom);
    }

    /** Koľko vlastnej vôle ostane vyvolenému: zakladateľ si ho berie celého, ostatným stačí jeho duša alebo slovo. */
    private static int will(Cult c) { return c.kind() == God.FOUNDER ? 0 : 80; }

    /** Dá pečať krypty, ak ju boh pri sebe nemá. */
    public static void seal(ServerPlayer sp) {
        Cult c = cult(sp);
        if (c == null) return;
        var seal = CultContent.SEALS.get(c.kind().ordinal()).get();
        if (sp.getInventory().contains(s -> s.is(seal))) return;
        ItemStack s = new ItemStack(seal);
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    public static boolean place(ServerPlayer sp, ServerLevel level, BlockPos ground) {
        Cult c = cult(sp);
        boolean shop = c != null && c.site != null;
        Refusal r = c == null ? Refusal.NOT_YOURS : shop ? Shop.found(level, c, ground, sp.getDirection()) : Crypt.found(level, c, ground, sp.getDirection());
        say(sp, r == Refusal.NONE ? shop ? "shop.started" : "crypt.started" : shop && r == Refusal.PLACE ? "refusal.place.shop" : key(r));
        return r == Refusal.NONE;
    }

    static boolean join(MinecraftServer server, Cult c, Folk.Person p) {
        String id = p.id().toString();
        if (CultData.get(server).taken(id) || Minds.of(server, p.id()).grip != null || c.join(id, p.name(), day(server)) != Refusal.NONE) return false;
        Minds.bind(server, p.id(), c.god, MEMBER, 80);
        InnerService.turned(server, c, p.id());
        return true;
    }

    public static Refusal expel(ServerPlayer sp, UUID person) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        Refusal r = c.expel(person.toString());
        if (r == Refusal.NONE) free(server, c, person);
        return r;
    }

    static void free(MinecraftServer server, Cult c, UUID person) { if (Minds.obeys(server, person, c.god)) Minds.unbind(server, person); }

    /** Patrí niektorému kultu? */
    public static boolean member(MinecraftServer server, UUID person) { return CultData.get(server).cults().stream().anyMatch(c -> c.member(person.toString()) != null); }

    public static boolean serves(MinecraftServer server, UUID person, ServerPlayer god) {
        Cult c = cult(god);
        return c != null && c.has(person.toString());
    }

    /** Osada sa dozvedela, že patrí kultu: kult o neho príde. */
    public static void exposed(MinecraftServer server, UUID person) {
        for (Cult c : CultData.get(server).cults()) {
            Cult.Member m = c.member(person.toString());
            if (m == null || c.expel(m.id) != Refusal.NONE) continue;
            free(server, c, person);
            c.report(day(server), "exposed", m.name);
            dirty(server);
        }
    }

    /** Človek zomrel alebo odišiel. */
    public static void lost(MinecraftServer server, UUID person) {
        String id = person.toString();
        for (Cult c : CultData.get(server).cults()) {
            String name = c.pledged.remove(id);
            if (name != null) {
                if (c.kind() == God.NECROMANCER) Souls.arrive(server, c, name);
                else c.report(day(server), "witness", name);
                if (c.kind() == God.DIMENSIONIST) Roads.count(server);
                if (c.kind() == God.PHANTOM) Stage.count(server);
            }
            InnerService.death(server, c, person);
            if (name == null && !c.has(id)) continue;
            c.lost(id, day(server));
            dirty(server);
        }
    }

    // ------------------------------------------------------------------ peniaze

    public static long wealth(ServerPlayer sp) {
        MinecraftServer server = server(sp);
        // Bez ocenenia firiem: dar kultu sa platí hneď, hodnotou podniku sa zaplatiť nedá.
        return StandingBook.parts(FinanceService.ctx(server), PowerService.state(server), EconomyService.account(sp).id()).liquid();
    }

    public static long balance(ServerPlayer sp) { return EconomyService.state(server(sp)).ledger().balance(EconomyService.account(sp).id()); }

    public static long price(ServerPlayer sp) { return mine(sp).level == 0 ? PriceLevel.live(Cult.FOUNDING) : mine(sp).level >= Cult.LEVELS ? 0 : Cult.price(mine(sp).level + 1, wealth(sp), PriceLevel::live); }

    /** Nenávratne zaplatí: peniaze dostanú domácnosti ľudí, ktorí kryptu kopú a kultu slúžia. */
    private static boolean pay(ServerPlayer sp, long amount, String memo) {
        MinecraftServer server = server(sp);
        Ledger ledger = EconomyService.state(server).ledger();
        String from = EconomyService.account(sp).id();
        List<HouseholdGroup> homes = List.copyOf(NpcService.city(server).groups());
        if (amount <= 0 || homes.isEmpty() || ledger.balance(from) < amount) return false;
        long time = EconomyService.time(server), day = day(server), left = amount;
        for (int i = 0; i < homes.size(); i++) {
            long part = left / (homes.size() - i);
            if (part > 0 && !ledger.transfer(TxType.TRANSFER, from, homes.get(i).accountId(), part, memo, null, day, time).ok()) break;
            left -= part;
        }
        EconomySavedData.get(server).setDirty();
        return left < amount;
    }

    /** Dotácia: {@code up} = na ďalšiu úroveň, inak len na udržanie. */
    public static Refusal grant(ServerPlayer sp, boolean up) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        if (c.level == 0) return Refusal.NO_POPE;
        if (up && c.ready() != Refusal.NONE) return c.ready();
        long sum = up ? price(sp) : c.upkeep(PriceLevel::live);
        if (!pay(sp, sum, "realms_religion.memo." + (up ? "level" : "grant"))) return Refusal.NO_MONEY;
        c.grant(sum, up, day(server));
        if (up && c.level == 3) seal(sp);
        Crypt.lights(server, c);
        dirty(server);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ pripravení ľudia

    public static Refusal take(ServerPlayer sp, UUID person) { return take(server(sp), mine(sp), person); }

    private static Refusal take(MinecraftServer server, Cult c, UUID person) {
        Folk.Person p = Folk.find(server, person);
        if (p == null || !p.adult()) return Refusal.NOBODY;
        if (Minds.of(server, person).grip != null || CultData.get(server).taken(person.toString()) || c.pledged.containsKey(person.toString())) return Refusal.TAKEN;
        People.Pick k = People.pick(server, c, p);
        Refusal r = c.take(person.toString(), p.name(), k.emotion(), k.level(), k.cause(), k.stubborn(), day(server));
        if (r == Refusal.NONE) dirty(server);
        return r;
    }

    public static boolean present(ServerPlayer sp) {
        Cult.Site s = mine(sp).site;
        return s != null && Crypt.inside(s, sp.level(), sp.position());
    }

    /** Zakladateľ si vezme pripraveného; musí po neho prísť do krypty. */
    public static Refusal claim(ServerPlayer sp, UUID person) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        Cult.Subject s = c.subject(person.toString());
        if (s != null && s.ripe() && !present(sp)) return Refusal.COME;
        if (s != null && s.ripe() && !Minds.bind(server, person, c.god, CHOSEN, will(c))) return Refusal.TAKEN;
        Refusal r = c.claim(person.toString(), day(server));
        if (r != Refusal.NONE) return r;
        InnerService.turned(server, c, person);
        if (c.kind() == God.JUDGE) {
            // Krivda, s ktorou prišiel, je vypočutá; prisahal z vlastnej vôle a je svedkom, kým žije.
            for (Emotion e : People.WRONGED) Minds.impose(server, person, e, 0, "", "", DAYS);
            c.swear(person.toString(), s.name);
        } else if (c.kind() == God.DIMENSIONIST) {
            // Dostal miesto, ktoré mu chýbalo: stráži bránu a sieť vďaka nemu unesie viac.
            for (Emotion e : People.RESTLESS) Minds.impose(server, person, e, 0, "", "", DAYS);
            c.swear(person.toString(), s.name);
            Roads.count(server);
        } else if (c.kind() == God.PHANTOM) {
            // Už nemusí závidieť cudzí život: požičia mu tvár a odteraz hrá preňho.
            for (Emotion e : People.MASKED) Minds.impose(server, person, e, 0, "", "", DAYS);
            c.swear(person.toString(), s.name);
            sk.realms.elite.api.EliteApi.lend(server, person);
            Stage.count(server);
        } else if (c.kind() == God.NECROMANCER) {
            // Strach zo smrti z neho spadne; pocity mu Nekromant nevkladá, tie patria zakladateľovi.
            Minds.impose(server, person, s.emotion, 0, "", "", DAYS);
            Souls.give(server, c.pledge(person.toString(), s.name, s.power));
        } else Minds.impose(server, person, s.emotion, s.power, "", sp.getGameProfile().name(), -1);
        Wall.show(server, c);
        dirty(server);
        return r;
    }

    /** Vyšle vyvoleného: jeho emócia sa prenesie na ľudí, s ktorými žije, a on sa vráti do života. */
    public static Refusal send(ServerPlayer sp, UUID person, boolean act) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        Cult.Chosen h = c.release(person.toString(), act, day(server));
        if (h == null) return Refusal.NOBODY;
        Minds.release(server, person, h.emotion);
        free(server, c, person);
        int n = !act ? 0 : switch (c.kind()) {
            case NECROMANCER -> console(server, c, person, sp);
            case JUDGE -> Oaths.testify(server, c, person, sp);
            case DIMENSIONIST -> Roads.map(server, c, person);
            case PHANTOM -> Stage.play(server, person);
            case FOUNDER -> spread(server, person, h);
        };
        c.report(day(server), act ? "sent" : "freed", h.name, Integer.toString(n), "#" + h.emotion.key());
        dirty(server);
        return Refusal.NONE;
    }

    /** Zasvätený utešuje ľudí okolo seba: týždeň sa neboja, uveria Nekromantovi a on dostane duše. Vráti ich počet. */
    private static int console(MinecraftServer server, Cult c, UUID person, ServerPlayer god) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        List<Folk.Person> near = around(server, p, CROWD);
        for (Folk.Person o : near) {
            Minds.impose(server, o.id(), Emotion.FEAR, 0, "", "", DAYS);
            Minds.edit(server, o.id()).bond(c.god, god.getGameProfile().name(), 8, 8, day(server));
        }
        int n = c.console(near.size());
        Souls.give(server, n);
        return n;
    }

    private static int spread(MinecraftServer server, UUID person, Cult.Chosen h) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        List<Folk.Person> near = around(server, p, CROWD);
        for (Folk.Person o : near) Minds.impose(server, o.id(), h.emotion, h.power * 6 / 10, person.toString(), h.name, DAYS);
        return near.size();
    }

    // ------------------------------------------------------------------ príkazy

    /** Boh niekoho zavolá na diaľku: odpovie mu mora. Mlčiaci neodpovie. */
    public static Refusal call(ServerPlayer sp, String id) {
        Cult c = mine(sp);
        Cult.Member m = c.member(id);
        if (m == null) return Refusal.NOBODY;
        Cult.Order o = c.orders.stream().filter(x -> x.doer.equals(id)).findFirst().orElse(null);
        Component name = Folk.name(m.name);
        Component line = c.made(m) ? Words.tr(c.kind(), "call.pope", name, (int) c.members.stream().filter(x -> !c.made(x)).count(), c.orders.size(), c.subjects.size())
                : m.silent ? Words.tr(c.kind(), "call.silent", name)
                : o != null ? Words.tr(c.kind(), "call.busy", name, Folk.name(o.name), (int) Math.ceil(o.left))
                : Words.tr(c.kind(), "call.free", name);
        sp.closeContainer();
        Mail.send(sp, c.kind(), List.of(line));
        return Refusal.NONE;
    }

    public static Refusal order(ServerPlayer sp, Cult.Task task, UUID target) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        Folk.Person p = Folk.find(server, target);
        if (p == null) return Refusal.NOBODY;
        Refusal r = !c.kind().tasks.contains(task) ? Refusal.NOT_YOURS : CultData.get(server).taken(target.toString()) && !c.has(target.toString()) ? Refusal.TAKEN : c.mayOrder(target.toString());
        if (r != Refusal.NONE) return r;
        long sum = Cult.orderPrice(PriceLevel::live);
        if (!pay(sp, sum, "realms_religion.memo.order")) return Refusal.NO_MONEY;
        c.order(task, target.toString(), p.name(), sum, p.standing() >= Cult.MIGHTY);
        dirty(server);
        return r;
    }

    private static void finish(MinecraftServer server, Cult c, Cult.Order o) {
        UUID id = UUID.fromString(o.target);
        Folk.Person p = Folk.find(server, id);
        long day = day(server);
        if (p == null) return;
        ServerPlayer sp = god(server, c);
        String god = sp == null ? "" : sp.getGameProfile().name();
        List<String> args = new ArrayList<>(List.of(o.name));
        String key = o.task.key();
        if (o.task == Cult.Task.SECRET) {
            args = secret(server, p);
            c.learn(o.target);
        } else if (o.task == Cult.Task.FUNERAL) {
            int n = c.funeral(around(server, p, c.wide()).size());
            Souls.give(server, n);
            args.add(Integer.toString(n));
        } else if (o.task == Cult.Task.PEACE) {
            key = Oaths.reconcile(server, c, p, args);
        } else if (o.task == Cult.Task.PART) {
            key = Roads.part(server, c, p, args);
        } else if (o.task == Cult.Task.SCANDAL) {
            key = Stage.scandal(server, c, p, args);
        } else {
            effect(server, c, o.task, id, god);
            List<Folk.Person> near = around(server, p, c.wide());
            for (Folk.Person n : near) effect(server, c, o.task, n.id(), god);
            if (!near.isEmpty()) c.report(day, "wide", o.name, Integer.toString(near.size()));
        }
        c.report(day, "done." + key, args.toArray(String[]::new));
    }

    /** Ľudia, ktorí s ním žijú alebo pracujú na jednom mieste, bez členov kultu. */
    static List<Folk.Person> around(MinecraftServer server, Folk.Person p, int most) {
        List<Folk.Person> l = new ArrayList<>();
        for (Folk.Person o : Folk.all(server).values()) {
            if (l.size() >= most) break;
            if (!o.id().equals(p.id()) && !CultData.get(server).taken(o.id().toString()) && o.roles().stream().anyMatch(r -> p.roles().stream().anyMatch(q -> q.place().equals(r.place())))) l.add(o);
        }
        return l;
    }

    private static void effect(MinecraftServer server, Cult c, Cult.Task task, UUID id, String god) {
        switch (task) {
            case FAVOUR -> {
                Minds.edit(server, id).bond(c.god, god, 25, 20, day(server));
                for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) if (Townsfolk.magnate(m.id).equals(id)) PowerService.like(server, m, c.god, 15);
            }
            case CALM -> {
                Minds.impose(server, id, Emotion.CONTENT, 70, "", "", DAYS);
                for (Emotion e : List.of(Emotion.ANGER, Emotion.FEAR, Emotion.REVENGE)) Minds.impose(server, id, e, 0, "", "", DAYS);
            }
            case RAGE -> Minds.impose(server, id, Emotion.ANGER, 80, "", "", DAYS);
            case SECRET, FUNERAL, PEACE, PART, SCANDAL -> { }
        }
    }

    /** Kardinál prejde na inú moc; v jeho kabinete sa rozsvieti jej znak. */
    public static Refusal wield(ServerPlayer sp, Cult.Power p) {
        MinecraftServer server = server(sp);
        Cult c = cult(sp);
        Refusal r = c == null ? Refusal.NOT_YOURS : c.wield(p, day(server));
        if (r != Refusal.NONE) return r;
        Wall.show(server, c);
        dirty(server);
        return r;
    }

    /** Klik na znak moci v kabinete; u zakladateľa má každá moc svojho kardinála, preto len povie, či ju niekto drží. */
    public static Refusal wield(ServerPlayer sp, BlockPos pos, Cult.Power p) {
        if (!master(sp, pos)) return Refusal.NOT_YOURS;
        Cult c = mine(sp);
        return c.inner() == null ? wield(sp, p) : c.cardinal(p) != null ? Refusal.ALREADY : Refusal.NO_CARDINAL;
    }

    /** Meno, najsilnejší pocit, majetok v % a najhlbší zážitok človeka. */
    public static List<String> secret(MinecraftServer server, Folk.Person p) {
        Mind m = Minds.of(server, p.id());
        Mind.Feeling f = m.strongest(day(server));
        Mind.Memory deep = m.memories.stream().max(java.util.Comparator.comparingInt(x -> Math.abs(x.weight))).orElse(null);
        return List.of(p.name(), f == null ? "#realms_religion.report.calm" : "#" + f.emotion.key(), Integer.toString(p.wealth()), deep == null ? "#realms_religion.report.clean" : "#" + deep.key, deep == null ? "" : deep.who);
    }

    /** Spoveď: raz za týždeň pápež povie bohu tajomstvo jedného človeka; prví idú tí s najhlbším zážitkom. */
    static @Nullable Component confession(MinecraftServer server, Cult c) {
        if (!c.born || c.members.stream().noneMatch(m -> !c.made(m) && !m.silent)) return null;
        java.util.Map<String, Integer> depth = new java.util.HashMap<>();
        for (Folk.Person p : Folk.all(server).values()) if (p.adult() && !CultData.get(server).taken(p.id().toString()))
            depth.put(p.id().toString(), Minds.of(server, p.id()).memories.stream().mapToInt(x -> Math.abs(x.weight)).max().orElse(0));
        String who = c.confess(depth.keySet().stream().sorted(java.util.Comparator.comparingInt((String s) -> -depth.get(s)).thenComparing(s -> s)).toList());
        Folk.Person p = who == null ? null : Folk.find(server, UUID.fromString(who));
        if (p == null) return null;
        List<String> args = secret(server, p);
        c.report(c.day, "confession", args.toArray(String[]::new));
        return Words.tr(c, "letter.confession", args.stream().map(CultEvents::word).toArray());
    }

    /** Pápež dá EliNews napísať pocitom; {@code null} = nech píšu, ako chcú. */
    public static Refusal ink(ServerPlayer sp, @Nullable Emotion e) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        if (c.kind() != God.FOUNDER) return Refusal.NOT_YOURS;
        if (c.pope() == null) return Refusal.NO_POPE;
        if (!EliteApi.ink(server, e)) return Refusal.NO_PAPER;
        c.report(day(server), e == null ? "ink.none" : "ink", e == null ? "" : "#" + e.key());
        dirty(server);
        return Refusal.NONE;
    }

    /** Vyšlo číslo EliNews písané pocitom. */
    static void printed(MinecraftServer server, Emotion e, int days, int reach, List<UUID> readers) {
        People.readers(readers);
        for (Cult c : CultData.get(server).cults()) if (c.level > 0) c.printed(e, days, reach, day(server));
        dirty(server);
    }

    // ------------------------------------------------------------------ obrad

    public static Refusal rite(ServerPlayer sp) { return rite(sp, null); }

    /** {@code mood} = pocit, ktorým zakladateľ na týždeň naladí mesto. */
    public static Refusal rite(ServerPlayer sp, @Nullable Emotion mood) {
        MinecraftServer server = server(sp);
        Cult c = mine(sp);
        if (c.pope() == null) return Refusal.NO_POPE;
        if (!present(sp)) return Refusal.COME;
        if (!sp.level().isDarkOutside()) return Refusal.DAY;
        Refusal r = c.rite(day(server), mood);
        if (r != Refusal.NONE) return r;
        if (mood != null && c.inner() != null) InnerService.mood(server, c, mood);
        long sum = gifts(server, sp, c);
        if (sum > 0) c.report(day(server), "gifts", Long.toString(sum));
        CryptLife.rite(server, c);
        dirty(server);
        return r;
    }

    /** Každý hovoriaci člen prinesie dar z domácnosti; kto nemá, nedá. */
    private static long gifts(MinecraftServer server, ServerPlayer sp, Cult c) {
        Ledger ledger = EconomyService.state(server).ledger();
        long one = PriceLevel.live(GIFT), sum = 0;
        int givers = (int) c.members.stream().filter(m -> !m.silent).count();
        for (HouseholdGroup g : NpcService.city(server).groups()) {
            if (givers == 0) break;
            if (ledger.balance(g.accountId()) < one * 20 || !ledger.transfer(TxType.TRANSFER, g.accountId(), EconomyService.account(sp).id(), one, "realms_religion.memo.gift", null, day(server), EconomyService.time(server)).ok()) continue;
            sum += one;
            givers--;
        }
        EconomySavedData.get(server).setDirty();
        return sum;
    }

    // ------------------------------------------------------------------ deň

    public static void daily(MinecraftServer server) {
        for (Cult c : CultData.get(server).cults()) daily(server, c);
        Roads.count(server);
        Stage.count(server);
    }

    private static void daily(MinecraftServer server, Cult c) {
        long today = day(server);
        reborn(server, c);
        inherit(server, c);
        if (c.level == 0 || c.day >= today) return;
        ServerPlayer sp = god(server, c);
        List<Component> news = new ArrayList<>();
        boolean gift = c.gift(c.day);
        InnerService.look(server, c);
        // Po dlhom spánku alebo /pretoc sa dni odohrajú jeden po druhom, najviac mesiac naraz.
        for (long d = Math.max(c.day + 1, today - 28); d <= today; d++) {
            Cult.Dawn w = c.dawn(d);
            w.finished.forEach(o -> finish(server, c, o));
            InnerService.night(server, c, w.night, news);
            if (w.faded) Crypt.lights(server, c);
            // Väčší kult hľadá ľudí na dvoch miestach naraz.
            for (int i = 0; i < Math.clamp(c.level - 1, 1, 3) && c.vacancy() != null; i++) {
                Folk.Person p = People.recruit(server, c);
                if (p != null) join(server, c, p);
            }
            if (c.freedom != Cult.Freedom.ASKS && c.site != null && c.site.built > 0) while (c.subjects.size() < c.slots()) {
                List<People.Pick> l = People.subjects(server, c, 1);
                if (l.isEmpty() || take(server, c, l.getFirst().person().id()) != Refusal.NONE) break;
                c.report(d, "took", l.getFirst().person().name());
            }
            if (c.freedom == Cult.Freedom.FREE && sp != null && d - c.spree >= Cult.WEEK && c.orders.isEmpty() && balance(sp) >= 10 * Cult.orderPrice(PriceLevel::live)) {
                List<Folk.Person> l = People.targets(server, c, 1);
                if (!l.isEmpty() && order(sp, Cult.Task.FAVOUR, l.getFirst().id()) == Refusal.NONE) c.spree = d;
            }
            if (w.week) {
                news.add(letter(c));
                Component told = confession(server, c);
                if (told != null) news.add(told);
            }
            for (Cult.Subject s : w.ripe) news.add(Words.tr(c, "letter.ripe", Folk.name(s.name)));
        }
        if (!gift && c.gift(c.day)) news.add(Words.tr(c, "letter.gift", c.giftSum(PriceLevel::live)));
        if (sp != null) Mail.send(sp, c.kind(), news);
        Wall.show(server, c);
        dirty(server);
    }

    /** Týždenná správa: koľko ľudí máme a čo treba. */
    private static Component letter(Cult c) {
        long quiet = c.quiet(c.day);
        return Words.tr(c, "letter", Folk.name(Cult.popeName(c.seat)), c.members.size(), c.subjects.size(),
                Words.tr(c, quiet > 0 ? "letter.fine" : "letter.quiet", quiet));
    }

    // ------------------------------------------------------------------ trón a rozhovor

    /** Na trón si sadne len boh kultu; sieň kľačí, kým nevstane. */
    public static void sit(ServerPlayer sp, BlockPos pos, Direction face) {
        if (!master(sp, pos)) {
            say(sp, "throne.locked");
            return;
        }
        if (!CentralSeat.sit(sp, pos) || sp.getVehicle() == null) return;
        sp.getVehicle().setPos(pos.getX() + .5, pos.getY() + .75, pos.getZ() + .5);
        sp.forceSetRotation(face.toYRot(), false, 8, false);
        sp.setYHeadRot(face.toYRot());
        clicked = sp.level().getGameTime();
        say(sp, "throne.exit");
    }

    /** Čas posledného kliku na tróne: držané tlačidlo po sadnutí boha hneď neprenesie. */
    private static long clicked;

    /** Tajný východ: klik na tróne prenesie boha do chatrče nad kryptou. */
    public static boolean leave(ServerPlayer sp) {
        Cult c = cult(sp);
        Cult.Site s = c == null ? null : c.site;
        if (s == null || !enthroned(sp, s)) return false;
        long now = sp.level().getGameTime(), before = clicked;
        clicked = now;
        if (now - before < 10) return false;
        Vec3 to = Crypt.pos(s, .5, 1, CryptPlan.EXIT_Z);
        sp.stopRiding();
        sp.level().playSound(null, sp.blockPosition(), CultContent.WINGS.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
        sp.teleportTo(sp.level(), to.x, to.y, to.z, java.util.Set.of(), Crypt.yaw(s) + 180, 0, true);
        sp.level().playSound(null, sp.blockPosition(), CultContent.WINGS.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.2F);
        return true;
    }

    /** Boh si vyzdvihne týždenný dar: peniaze prídu z domácností mesta na jeho účet, nevznikajú z ničoho. */
    public static long collect(ServerPlayer sp, BlockPos pos) {
        MinecraftServer server = server(sp);
        if (!master(sp, pos)) {
            say(sp, "gift.locked");
            return 0;
        }
        Cult c = mine(sp);
        if (!c.gift(day(server))) return 0;
        long sum = tithe(server, sp, c.giftSum(PriceLevel::live));
        c.gifted = day(server);
        c.report(day(server), "gifts", Long.toString(sum));
        CryptLife.offering(sp.level(), c, java.util.Objects.requireNonNull(c.site));
        sp.level().playSound(null, sp.blockPosition(), net.minecraft.sounds.SoundEvents.CHEST_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, .8F, .9F);
        say(sp, "gift.taken", sum);
        dirty(server);
        return sum;
    }

    /** Mimoriadna zbierka: ten istý dar hneď, ale kult pri nej stratí 10 % vplyvu. */
    public static Refusal gather(ServerPlayer sp) {
        MinecraftServer server = server(sp);
        Cult c = cult(sp);
        long day = day(server);
        Refusal r = c == null ? Refusal.NOT_YOURS : c.mayGather(day);
        if (r != Refusal.NONE) return r;
        long sum = tithe(server, sp, c.giftSum(PriceLevel::live));
        c.gather(day);
        c.report(day, "gathered", Long.toString(sum), Integer.toString(c.influence));
        Crypt.lights(server, c);
        dirty(server);
        return r;
    }

    private static long tithe(MinecraftServer server, ServerPlayer sp, long amount) {
        Ledger ledger = EconomyService.state(server).ledger();
        List<HouseholdGroup> homes = List.copyOf(NpcService.city(server).groups());
        long left = amount;
        for (int i = 0; i < homes.size(); i++) {
            // Nikomu nezoberie viac než desatinu úspor.
            long part = Math.min(Math.ceilDiv(left, homes.size() - i), ledger.balance(homes.get(i).accountId()) / 10);
            if (part > 0 && ledger.transfer(TxType.TRANSFER, homes.get(i).accountId(), EconomyService.account(sp).id(), part, "realms_religion.memo.gift", null, day(server), EconomyService.time(server)).ok()) left -= part;
        }
        EconomySavedData.get(server).setDirty();
        return amount - left;
    }

    /** Sedí teraz boh na tróne svojej siene? */
    static boolean enthroned(ServerPlayer god, Cult.Site s) {
        return s.built > 1 && god.getVehicle() instanceof CentralSeat && god.getVehicle().position().distanceToSqr(Vec3.atCenterOf(Crypt.pos(s, CryptPlan.THRONE))) < 2;
    }

    /** Klik na kuklu otvorí bohu stránku s kuklami. */
    public static void cocoons(ServerPlayer sp, BlockPos pos) {
        if (!master(sp, pos)) say(sp, "silent");
        else CultMenu.open(sp, CultMenu.COCOONS);
    }

    /** Biskupov stôl a skriňa archívu; cudzí v nich nič nenájde. */
    public static void read(ServerPlayer sp, BlockPos pos, int tab) {
        if (!master(sp, pos)) say(sp, "archive.locked");
        else CultMenu.open(sp, tab);
    }

    /** Bohu pápež alebo biskup otvorí okno, ostatní sa poklonia; cudzí nikoho nepočuje. */
    public static void speak(ServerPlayer sp, Cultist who) {
        if (!master(sp, who.blockPosition())) say(sp, "silent");
        else if (who.role() == Cult.Rank.CARDINAL.ordinal() || who.role() == Cult.Rank.ARCHCARDINAL.ordinal() && cult(sp) == CultData.get(server(sp)).cult(0)) CultMenu.open(sp, CultMenu.PEOPLE);
        else if (who.role() <= Cult.Rank.BISHOP.ordinal()) CultMenu.open(sp);
        else if (who.person == null || !sk.realms.economy.menu.PersonMenu.open(sp, who.person)) say(sp, "bow");
    }
}

package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.NpcService;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.menu.CultMenu;

/** Všetko, čo kult robí vo svete. O všetkom rozhoduje server a rozkazuje len zakladateľ Elity. */
public final class CultService {
    public static final String POPE = "pope", MEMBER = "cult", CHOSEN = "chosen";
    /** Bystrosť pápeža a koľko dní drží, čo príkaz alebo vyslaný človek spustí. */
    private static final int WIT = 95, DAYS = 7;
    /** Najviac ľudí, na ktorých sa prenesie emócia vyslaného. */
    private static final int CROWD = 40;
    /** Dar jedného člena pri obrade. */
    private static final long GIFT = 10;

    private CultService() {
    }

    public static Cult cult(MinecraftServer server) { return CultData.get(server).cult(); }

    static void dirty(MinecraftServer server) { CultData.get(server).setDirty(); }

    public static boolean god(ServerPlayer sp) { return EliteService.founder(sp); }

    private static MinecraftServer server(ServerPlayer sp) { return sp.level().getServer(); }

    private static long day(MinecraftServer server) { return EconomyService.day(server); }

    static @Nullable ServerPlayer god(MinecraftServer server) {
        UUID id = EliteApi.holder(server, 0);
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    public static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_religion." + key, args)); }

    public static String key(Refusal r) { return "refusal." + r.name().toLowerCase(java.util.Locale.ROOT); }

    // ------------------------------------------------------------------ založenie a členovia

    public static Refusal found(ServerPlayer sp, UUID person) {
        if (!god(sp)) return Refusal.NOT_YOURS;
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        Folk.Person p = Folk.find(server, person);
        if (p == null || !p.adult()) return Refusal.NOBODY;
        if (c.pope() != null) return Refusal.HAS_POPE;
        if (Minds.of(server, person).grip != null && c.member(person.toString()) == null) return Refusal.TAKEN;
        Refusal r = c.found(sp.getUUID().toString(), person.toString(), p.name(), day(server));
        if (r != Refusal.NONE) return r;
        crown(server, person);
        if (c.site == null) seal(sp);
        dirty(server);
        return r;
    }

    /** Pápež je mimoriadne bystrý a patrí svojmu bohu; piatina vôle mu ostala, aby vedel myslieť. */
    private static void crown(MinecraftServer server, UUID person) {
        Mind m = Minds.edit(server, person);
        m.setTrait(Trait.WIT, Math.max(WIT, m.trait(person, Trait.WIT)));
        Minds.bind(server, person, cult(server).god, POPE, 20);
    }

    /** Dá pečať krypty, ak ju zakladateľ pri sebe nemá. */
    public static void seal(ServerPlayer sp) {
        if (sp.getInventory().contains(s -> s.is(CultContent.SEAL.get()))) return;
        ItemStack s = new ItemStack(CultContent.SEAL.get());
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    public static boolean place(ServerPlayer sp, ServerLevel level, BlockPos ground) {
        Refusal r = god(sp) ? Crypt.found(level, ground, sp.getDirection()) : Refusal.NOT_YOURS;
        say(sp, r == Refusal.NONE ? "crypt.started" : key(r));
        return r == Refusal.NONE;
    }

    static boolean join(MinecraftServer server, Folk.Person p) {
        Cult c = cult(server);
        String id = p.id().toString();
        if (Minds.of(server, p.id()).grip != null || c.join(id, p.name(), day(server)) != Refusal.NONE) return false;
        Minds.bind(server, p.id(), c.god, MEMBER, 80);
        return true;
    }

    public static Refusal expel(ServerPlayer sp, UUID person) {
        MinecraftServer server = server(sp);
        Refusal r = cult(server).expel(person.toString());
        if (r == Refusal.NONE) free(server, person);
        return r;
    }

    private static void free(MinecraftServer server, UUID person) { if (Minds.obeys(server, person, cult(server).god)) Minds.unbind(server, person); }

    /** Človek zomrel alebo odišiel; zomrelého pápeža nahradí najvyšší z jeho ľudí. */
    static void lost(MinecraftServer server, UUID person) {
        Cult c = cult(server);
        if (!c.has(person.toString())) return;
        Cult.Member heir = c.lost(person.toString(), day(server));
        if (heir != null) crown(server, heir.uuid());
        dirty(server);
    }

    // ------------------------------------------------------------------ peniaze

    public static long wealth(ServerPlayer sp) {
        MinecraftServer server = server(sp);
        return StandingBook.parts(FinanceService.ctx(server), FinanceService.state(server), EconomyService.account(sp).id()).total();
    }

    public static long balance(ServerPlayer sp) { return EconomyService.state(server(sp)).ledger().balance(EconomyService.account(sp).id()); }

    public static long price(ServerPlayer sp) { return cult(server(sp)).level >= Cult.LEVELS ? 0 : Cult.price(cult(server(sp)).level + 1, wealth(sp), PriceLevel::live); }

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
        Cult c = cult(server);
        if (c.level == 0) return Refusal.NO_POPE;
        if (up && c.ready() != Refusal.NONE) return c.ready();
        long sum = up ? price(sp) : c.upkeep(PriceLevel::live);
        if (!pay(sp, sum, "realms_religion.memo." + (up ? "level" : "grant"))) return Refusal.NO_MONEY;
        c.grant(sum, up, day(server));
        Crypt.lights(server);
        dirty(server);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ pripravení ľudia

    public static Refusal take(ServerPlayer sp, UUID person) { return take(server(sp), person); }

    private static Refusal take(MinecraftServer server, UUID person) {
        Folk.Person p = Folk.find(server, person);
        if (p == null || !p.adult()) return Refusal.NOBODY;
        if (Minds.of(server, person).grip != null) return Refusal.TAKEN;
        People.Pick k = People.pick(server, p);
        Refusal r = cult(server).take(person.toString(), p.name(), k.emotion(), k.level(), k.cause(), k.stubborn(), day(server));
        if (r == Refusal.NONE) dirty(server);
        return r;
    }

    public static boolean present(ServerPlayer sp) {
        Cult.Site s = cult(server(sp)).site;
        return s != null && Crypt.inside(s, sp.level(), sp.position());
    }

    /** Zakladateľ si vezme pripraveného; musí po neho prísť do krypty. */
    public static Refusal claim(ServerPlayer sp, UUID person) {
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        Cult.Subject s = c.subject(person.toString());
        if (s != null && s.ripe() && !present(sp)) return Refusal.COME;
        if (s != null && s.ripe() && !Minds.bind(server, person, c.god, CHOSEN, 0)) return Refusal.TAKEN;
        Refusal r = c.claim(person.toString(), day(server));
        if (r != Refusal.NONE) return r;
        Minds.impose(server, person, s.emotion, s.power, "", sp.getGameProfile().name(), -1);
        dirty(server);
        return r;
    }

    /** Vyšle vyvoleného: jeho emócia sa prenesie na ľudí, s ktorými žije, a on sa vráti do života. */
    public static Refusal send(ServerPlayer sp, UUID person, boolean act) {
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        Cult.Chosen h = c.release(person.toString(), act, day(server));
        if (h == null) return Refusal.NOBODY;
        Minds.release(server, person, h.emotion);
        free(server, person);
        int n = act ? spread(server, person, h) : 0;
        c.report(day(server), act ? "sent" : "freed", h.name, Integer.toString(n), "#" + h.emotion.key());
        dirty(server);
        return Refusal.NONE;
    }

    private static int spread(MinecraftServer server, UUID person, Cult.Chosen h) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        int n = 0;
        for (Folk.Person o : Folk.all(server).values()) {
            if (n >= CROWD || o.id().equals(person) || cult(server).has(o.id().toString()) || o.roles().stream().noneMatch(r -> p.roles().stream().anyMatch(q -> q.place().equals(r.place())))) continue;
            Minds.impose(server, o.id(), h.emotion, h.power * 6 / 10, person.toString(), h.name, DAYS);
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ príkazy

    public static Refusal order(ServerPlayer sp, Cult.Task task, UUID target) {
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        Folk.Person p = Folk.find(server, target);
        if (p == null) return Refusal.NOBODY;
        Refusal r = c.mayOrder(target.toString());
        if (r != Refusal.NONE) return r;
        long sum = Cult.orderPrice(PriceLevel::live);
        if (!pay(sp, sum, "realms_religion.memo.order")) return Refusal.NO_MONEY;
        c.order(task, target.toString(), p.name(), sum);
        dirty(server);
        return r;
    }

    private static void finish(MinecraftServer server, Cult.Order o) {
        Cult c = cult(server);
        UUID id = UUID.fromString(o.target);
        Folk.Person p = Folk.find(server, id);
        long day = day(server);
        if (p == null) return;
        ServerPlayer sp = god(server);
        String god = sp == null ? c.members.getFirst().name : sp.getGameProfile().name();
        List<String> args = new ArrayList<>(List.of(o.name));
        switch (o.task) {
            case FAVOUR -> {
                Minds.edit(server, id).bond(c.god, god, 25, 20, day);
                for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) if (Townsfolk.magnate(m.id).equals(id)) PowerService.like(server, m, c.god, 15);
            }
            case CALM -> {
                Minds.impose(server, id, Emotion.CONTENT, 70, "", "", DAYS);
                for (Emotion e : List.of(Emotion.ANGER, Emotion.FEAR, Emotion.REVENGE)) Minds.impose(server, id, e, 0, "", "", DAYS);
            }
            case RAGE -> Minds.impose(server, id, Emotion.ANGER, 80, "", "", DAYS);
            case SECRET -> {
                Mind m = Minds.of(server, id);
                Mind.Feeling f = m.strongest(day);
                Mind.Memory deep = m.memories.stream().max(java.util.Comparator.comparingInt(x -> Math.abs(x.weight))).orElse(null);
                args.add(f == null ? "#realms_religion.report.calm" : "#" + f.emotion.key());
                args.add(Integer.toString(p.wealth()));
                args.add(deep == null ? "#realms_religion.report.clean" : "#" + deep.key);
                args.add(deep == null ? "" : deep.who);
            }
        }
        c.report(day, "done." + o.task.key(), args.toArray(String[]::new));
    }

    /** Pápež dá EliNews napísať pocitom; {@code null} = nech píšu, ako chcú. */
    public static Refusal ink(ServerPlayer sp, @Nullable Emotion e) {
        MinecraftServer server = server(sp);
        if (cult(server).pope() == null) return Refusal.NO_POPE;
        if (!EliteApi.ink(server, e)) return Refusal.NO_PAPER;
        cult(server).report(day(server), e == null ? "ink.none" : "ink", e == null ? "" : "#" + e.key());
        dirty(server);
        return Refusal.NONE;
    }

    /** Vyšlo číslo EliNews písané pocitom. */
    static void printed(MinecraftServer server, Emotion e, int days, int reach, List<UUID> readers) {
        Cult c = cult(server);
        if (c.level == 0) return;
        People.readers(readers);
        c.printed(e, days, reach, day(server));
        dirty(server);
    }

    // ------------------------------------------------------------------ obrad

    public static Refusal rite(ServerPlayer sp) {
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        if (c.pope() == null) return Refusal.NO_POPE;
        if (!present(sp)) return Refusal.COME;
        if (!sp.level().isDarkOutside()) return Refusal.DAY;
        Refusal r = c.rite(day(server));
        if (r != Refusal.NONE) return r;
        long sum = gifts(server, sp, c);
        if (sum > 0) c.report(day(server), "gifts", Long.toString(sum));
        CryptLife.rite(server);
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

    static void daily(MinecraftServer server) {
        Cult c = cult(server);
        long today = day(server);
        if (c.level == 0 || c.day >= today) return;
        ServerPlayer sp = god(server);
        // Po dlhom spánku alebo /pretoc sa dni odohrajú jeden po druhom, najviac mesiac naraz.
        for (long d = Math.max(c.day + 1, today - 28); d <= today; d++) {
            Cult.Dawn w = c.dawn(d);
            w.finished.forEach(o -> finish(server, o));
            if (w.faded) Crypt.lights(server);
            if (c.vacancy() != null) {
                Folk.Person p = People.recruit(server, c);
                if (p != null) join(server, p);
            }
            if (c.freedom != Cult.Freedom.ASKS && c.site != null && c.site.built > 0) while (c.subjects.size() < c.slots()) {
                List<People.Pick> l = People.subjects(server, c, 1);
                if (l.isEmpty() || take(server, l.getFirst().person().id()) != Refusal.NONE) break;
                c.report(d, "took", l.getFirst().person().name());
            }
            if (c.freedom == Cult.Freedom.FREE && sp != null && d - c.spree >= Cult.WEEK && c.orders.isEmpty() && balance(sp) >= 10 * Cult.orderPrice(PriceLevel::live)) {
                List<Folk.Person> l = People.targets(server, c, 1);
                if (!l.isEmpty() && order(sp, Cult.Task.FAVOUR, l.getFirst().id()) == Refusal.NONE) c.spree = d;
            }
            if (sp != null && w.week) letter(sp, c);
            if (sp != null) for (Cult.Subject s : w.ripe) sp.sendSystemMessage(Component.translatable("realms_religion.letter.ripe", Folk.name(s.name)));
        }
        dirty(server);
    }

    /** Týždenná správa: komu, čo sa podarilo a čo treba. Vidí ju len zakladateľ. */
    private static void letter(ServerPlayer sp, Cult c) {
        Cult.Member p = c.pope();
        if (p == null) return;
        long quiet = c.quiet(c.day);
        sp.sendSystemMessage(Component.translatable("realms_religion.letter", Folk.name(p.name), c.members.size(), c.subjects.size(),
                Component.translatable(quiet > 0 ? "realms_religion.letter.fine" : "realms_religion.letter.quiet", quiet)));
    }

    // ------------------------------------------------------------------ rozhovor

    /** Zakladateľovi pápež otvorí okno, ostatní sa poklonia; cudzí nikoho nepočuje. */
    public static void speak(ServerPlayer sp, Cultist who) {
        if (!god(sp)) say(sp, "silent");
        else if (who.role() == 0) CultMenu.open(sp);
        else if (who.person == null || !sk.realms.economy.menu.PersonMenu.open(sp, who.person)) say(sp, "bow");
    }
}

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
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.crypt.Shop;
import sk.realms.religion.crypt.Wall;
import sk.realms.religion.menu.CultMenu;

/** Všetko, čo kult robí vo svete. O všetkom rozhoduje server a rozkazuje len zakladateľ Elity. */
public final class CultService {
    public static final String MEMBER = "cult", CHOSEN = "chosen";
    /** Koľko dní drží, čo príkaz alebo vyslaný človek spustí. */
    private static final int DAYS = 7;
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

    /** Z podstaty boha sa zrodí pápež; telo dostane, keď jeho boh prvýkrát vojde do krypty. */
    public static Refusal found(ServerPlayer sp) {
        if (!god(sp)) return Refusal.NOT_YOURS;
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        Refusal r = c.found(sp.getUUID().toString(), day(server));
        if (r != Refusal.NONE) return r;
        if (c.site == null) seal(sp);
        dirty(server);
        return r;
    }

    /** Svet z prvej verzie mal za pápeža vybraného človeka: ten dostane slobodu a nahradí ho pápež zrodený z boha. */
    private static void reborn(MinecraftServer server, Cult c) {
        Cult.Member p = c.pope();
        if (p == null || p.id.equals(Cult.POPE_ID)) return;
        free(server, p.uuid());
        p.id = Cult.POPE_ID;
        p.name = Cult.POPE_NAME;
        p.silent = false;
        dirty(server);
    }

    /** Dá pečať krypty, ak ju zakladateľ pri sebe nemá. */
    public static void seal(ServerPlayer sp) {
        if (sp.getInventory().contains(s -> s.is(CultContent.SEAL.get()))) return;
        ItemStack s = new ItemStack(CultContent.SEAL.get());
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    public static boolean place(ServerPlayer sp, ServerLevel level, BlockPos ground) {
        boolean shop = cult(level.getServer()).site != null;
        Refusal r = !god(sp) ? Refusal.NOT_YOURS : shop ? Shop.found(level, ground, sp.getDirection()) : Crypt.found(level, ground, sp.getDirection());
        say(sp, r == Refusal.NONE ? shop ? "shop.started" : "crypt.started" : shop && r == Refusal.PLACE ? "refusal.place.shop" : key(r));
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

    /** Človek zomrel alebo odišiel. */
    static void lost(MinecraftServer server, UUID person) {
        Cult c = cult(server);
        if (!c.has(person.toString())) return;
        c.lost(person.toString(), day(server));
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
        if (up && c.level == 3) seal(sp);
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
        Wall.show(server);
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
        List<Folk.Person> near = around(server, p, CROWD);
        for (Folk.Person o : near) Minds.impose(server, o.id(), h.emotion, h.power * 6 / 10, person.toString(), h.name, DAYS);
        return near.size();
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
        c.order(task, target.toString(), p.name(), sum, p.standing() >= Cult.MIGHTY);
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
        String god = sp == null ? "" : sp.getGameProfile().name();
        List<String> args = new ArrayList<>(List.of(o.name));
        if (o.task == Cult.Task.SECRET) {
            args = secret(server, p);
            c.learn(o.target);
        } else {
            effect(server, o.task, id, god);
            List<Folk.Person> near = around(server, p, c.wide());
            for (Folk.Person n : near) effect(server, o.task, n.id(), god);
            if (!near.isEmpty()) c.report(day, "wide", o.name, Integer.toString(near.size()));
        }
        c.report(day, "done." + o.task.key(), args.toArray(String[]::new));
    }

    /** Ľudia, ktorí s ním žijú alebo pracujú na jednom mieste, bez členov kultu. */
    private static List<Folk.Person> around(MinecraftServer server, Folk.Person p, int most) {
        List<Folk.Person> l = new ArrayList<>();
        for (Folk.Person o : Folk.all(server).values()) {
            if (l.size() >= most) break;
            if (!o.id().equals(p.id()) && !cult(server).has(o.id().toString()) && o.roles().stream().anyMatch(r -> p.roles().stream().anyMatch(q -> q.place().equals(r.place())))) l.add(o);
        }
        return l;
    }

    private static void effect(MinecraftServer server, Cult.Task task, UUID id, String god) {
        Cult c = cult(server);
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
            case SECRET -> { }
        }
    }

    /** Kardinál prejde na inú moc; v jeho kabinete sa rozsvieti jej znak. */
    public static Refusal wield(ServerPlayer sp, Cult.Power p) {
        MinecraftServer server = server(sp);
        Refusal r = god(sp) ? cult(server).wield(p, day(server)) : Refusal.NOT_YOURS;
        if (r != Refusal.NONE) return r;
        Wall.show(server);
        dirty(server);
        return r;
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
        if (!c.born || c.members.stream().noneMatch(m -> m.rank != Cult.Rank.POPE && !m.silent)) return null;
        java.util.Map<String, Integer> depth = new java.util.HashMap<>();
        for (Folk.Person p : Folk.all(server).values()) if (p.adult() && !c.has(p.id().toString()))
            depth.put(p.id().toString(), Minds.of(server, p.id()).memories.stream().mapToInt(x -> Math.abs(x.weight)).max().orElse(0));
        String who = c.confess(depth.keySet().stream().sorted(java.util.Comparator.comparingInt((String s) -> -depth.get(s)).thenComparing(s -> s)).toList());
        Folk.Person p = who == null ? null : Folk.find(server, UUID.fromString(who));
        if (p == null) return null;
        List<String> args = secret(server, p);
        c.report(c.day, "confession", args.toArray(String[]::new));
        return Component.translatable("realms_religion.letter.confession", args.stream().map(CultEvents::word).toArray());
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

    public static void daily(MinecraftServer server) {
        Cult c = cult(server);
        long today = day(server);
        reborn(server, c);
        if (c.level == 0 || c.day >= today) return;
        ServerPlayer sp = god(server);
        List<Component> news = new ArrayList<>();
        boolean gift = c.gift(c.day);
        // Po dlhom spánku alebo /pretoc sa dni odohrajú jeden po druhom, najviac mesiac naraz.
        for (long d = Math.max(c.day + 1, today - 28); d <= today; d++) {
            Cult.Dawn w = c.dawn(d);
            w.finished.forEach(o -> finish(server, o));
            if (w.faded) Crypt.lights(server);
            // Väčší kult hľadá ľudí na dvoch miestach naraz.
            for (int i = 0; i < Math.clamp(c.level - 1, 1, 3) && c.vacancy() != null; i++) {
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
            if (w.week) {
                news.add(letter(c));
                Component told = confession(server, c);
                if (told != null) news.add(told);
            }
            for (Cult.Subject s : w.ripe) news.add(Component.translatable("realms_religion.letter.ripe", Folk.name(s.name)));
        }
        if (!gift && c.gift(c.day)) news.add(Component.translatable("realms_religion.letter.gift", c.giftSum(PriceLevel::live)));
        if (sp != null) Mail.send(sp, news);
        Wall.show(server);
        dirty(server);
    }

    /** Týždenná správa: koľko ľudí máme a čo treba. */
    private static Component letter(Cult c) {
        long quiet = c.quiet(c.day);
        return Component.translatable("realms_religion.letter", Folk.name(Cult.POPE_NAME), c.members.size(), c.subjects.size(),
                Component.translatable(quiet > 0 ? "realms_religion.letter.fine" : "realms_religion.letter.quiet", quiet));
    }

    // ------------------------------------------------------------------ trón a rozhovor

    /** Na trón si sadne len boh kultu; sieň kľačí, kým nevstane. */
    public static void sit(ServerPlayer sp, BlockPos pos, Direction face) {
        if (!god(sp)) {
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
        Cult.Site s = cult(server(sp)).site;
        if (s == null || !god(sp) || !enthroned(sp, s)) return false;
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
    public static long collect(ServerPlayer sp) {
        MinecraftServer server = server(sp);
        Cult c = cult(server);
        if (!god(sp)) say(sp, "gift.locked");
        if (!god(sp) || !c.gift(day(server))) return 0;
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
        Cult c = cult(server);
        long day = day(server);
        Refusal r = god(sp) ? c.mayGather(day) : Refusal.NOT_YOURS;
        if (r != Refusal.NONE) return r;
        long sum = tithe(server, sp, c.giftSum(PriceLevel::live));
        c.gather(day);
        c.report(day, "gathered", Long.toString(sum), Integer.toString(c.influence));
        Crypt.lights(server);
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

    /** Biskupov stôl a skriňa archívu; cudzí v nich nič nenájde. */
    public static void read(ServerPlayer sp, boolean archive) {
        if (!god(sp)) say(sp, "archive.locked");
        else CultMenu.open(sp, archive ? CultMenu.ARCHIVE : -1);
    }

    /** Zakladateľovi pápež alebo biskup otvorí okno, ostatní sa poklonia; cudzí nikoho nepočuje. */
    public static void speak(ServerPlayer sp, Cultist who) {
        if (!god(sp)) say(sp, "silent");
        else if (who.role() == Cult.Rank.CARDINAL.ordinal()) CultMenu.open(sp, CultMenu.PEOPLE);
        else if (who.role() <= Cult.Rank.BISHOP.ordinal()) CultMenu.open(sp);
        else if (who.person == null || !sk.realms.economy.menu.PersonMenu.open(sp, who.person)) say(sp, "bow");
    }
}

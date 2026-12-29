package sk.realms.religion.church;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.religion.compat.StateLink;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.Church.Answer;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.core.Estate;

/** Pokladnica cirkvi, sviatky, výkup, štát a vylúčenie (docs/religion/06). Všetko sú prevody v účtovnej knihe. */
public final class Treasury {
    public static final String ACCOUNT = "church:treasury";
    private static final Item[] GOODS = {Items.BREAD, Items.CANDLE, Items.SWEET_BERRIES};
    private static final long[] PRICES = {Estate.BREAD, Estate.CANDLE, Estate.BERRIES};
    private static final int FEAST_SECONDS = 180;

    private Treasury() {
    }

    private static Church church(MinecraftServer server) { return ChurchService.church(server); }

    private static Ledger ledger(MinecraftServer server) { return EconomyService.state(server).ledger(); }

    public static long balance(MinecraftServer server) { return ledger(server).hasAccount(ACCOUNT) ? ledger(server).balance(ACCOUNT) : 0; }

    private static void open(MinecraftServer server) {
        if (!ledger(server).hasAccount(ACCOUNT)) ledger(server).openAccount(ACCOUNT, AccountKind.CITY, "", "realms_religion.church.account", ChurchService.day(server));
    }

    private static boolean move(MinecraftServer server, String from, String to, long sum, String memo) {
        if (sum <= 0 || ledger(server).balance(from) < sum || !ledger(server).transfer(TxType.TRANSFER, from, to, sum, memo, null, ChurchService.day(server), EconomyService.time(server)).ok()) return false;
        EconomySavedData.get(server).setDirty();
        return true;
    }

    /** Domácnosti zaplatia cirkvi spolu najviac {@code sum}; vráti, koľko naozaj. */
    private static long collect(MinecraftServer server, long sum, String memo) {
        open(server);
        List<HouseholdGroup> homes = List.copyOf(NpcService.city(server).groups());
        long left = sum, got = 0;
        for (int i = 0; i < homes.size(); i++) {
            long part = Math.min(left / (homes.size() - i), Math.max(0, ledger(server).balance(homes.get(i).accountId())));
            if (part > 0 && move(server, homes.get(i).accountId(), ACCOUNT, part, memo)) {
                left -= part;
                got += part;
            }
        }
        return got;
    }

    /** Pokladnica zaplatí ľuďom. */
    private static long pay(MinecraftServer server, long sum, String memo) {
        List<HouseholdGroup> homes = List.copyOf(NpcService.city(server).groups());
        long left = Math.min(sum, balance(server)), paid = 0;
        for (int i = 0; i < homes.size(); i++) {
            long part = left / (homes.size() - i);
            if (part > 0 && move(server, ACCOUNT, homes.get(i).accountId(), part, memo)) {
                left -= part;
                paid += part;
            }
        }
        return paid;
    }

    /** Raz pri vzniku: majetok predkov. Cirkev je od začiatku bohatšia než hráč. */
    public static void endow(MinecraftServer server) {
        Church church = church(server);
        if (church.endowed || church.clergy.isEmpty()) return;
        long all = 0;
        for (HouseholdGroup g : NpcService.city(server).groups()) all += Math.max(0, ledger(server).balance(g.accountId()));
        if (all <= 0) return;
        church.endowed = true;
        collect(server, all * Estate.ENDOWMENT_BPS / 10_000, "realms_religion.memo.endowment");
        ChurchData.get(server).setDirty();
    }

    /** Pohreb: časť pozostalosti ide cirkvi. */
    public static void will(MinecraftServer server) { collect(server, PriceLevel.live(Estate.WILL), "realms_religion.memo.will"); }

    /** Týždenné účtovníctvo. */
    public static void week(MinecraftServer server, List<ChurchService.Parish> all) {
        Church church = church(server);
        if (all.isEmpty()) return;
        long day = ChurchService.day(server);
        long faithful = church.attended.values().stream().filter(last -> day - last <= Church.WEEK).count();
        long in = faithful * PriceLevel.live(Estate.COLLECTION) + church.houses.size() * PriceLevel.live(Estate.WORKSHOP) + all.size() * PriceLevel.live(Estate.RENT);
        if (church.officer(Church.Office.CHAMBERLAIN) != null) in += in / 10;
        church.income = collect(server, in, "realms_religion.memo.income") + schools(server, church);
        long due = church.clergy.size() * PriceLevel.live(Estate.WAGE) + all.size() * PriceLevel.live(Estate.REPAIR);
        church.spent = pay(server, due, "realms_religion.memo.wages");
        church.broke = church.spent < due ? church.broke + 1 : 0;
        if (church.broke >= Estate.BROKE && !church.houses.isEmpty()) {
            Church.House gone = church.houses.removeLast();
            church.founded = day;
            church.broke = 0;
            church.reputation = Math.max(0, church.reputation - 5);
            church.record("closed", all.stream().filter(p -> p.town().toString().equals(gone.town)).map(ChurchService.Parish::name).findFirst().orElse(""), gone.order.key(), day);
        }
        ChurchData.get(server).setDirty();
    }

    /** Štát so zmluvou platí cirkvi za školy: 2 % svojej pokladnice, najviac pevnú sumu. */
    private static long schools(MinecraftServer server, Church church) {
        if (!ModList.get().isLoaded("realms_governance")) return 0;
        open(server);
        long sum = 0;
        for (String id : church.concordats) {
            String from = StateLink.account(server, id);
            if (from == null) continue;
            long part = Math.min(Math.max(0, ledger(server).balance(from)) / 50, PriceLevel.live(2_000));
            if (church.officer(Church.Office.SECRETARY) != null) part = Math.min(Math.max(0, ledger(server).balance(from)), part * 3 / 2);
            if (move(server, from, ACCOUNT, part, "realms_religion.memo.schools")) sum += part;
        }
        return sum;
    }

    // ------------------------------------------------------------------ sviatky

    /** Raz za sekundu dopoludnia: keď je dnes sviatok a ešte sa neslávil. */
    public static void second(MinecraftServer server) {
        long hour = server.overworld().getOverworldClockTime() % 24_000;
        if (hour >= 1_000 && hour < 12_000) celebrate(server, ChurchService.day(server));
    }

    public static void celebrate(MinecraftServer server, long day) {
        Church church = church(server);
        Estate.Feast feast = Estate.of(day);
        if (feast == Estate.Feast.NONE || church.celebrated >= day) return;
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        if (all.isEmpty() || church.clergy.isEmpty()) return;
        church.celebrated = day;
        String who = "";
        if (feast == Estate.Feast.SYNOD) who = Estate.synod(church, day);
        else {
            for (ChurchService.Parish p : all) {
                var flock = CivilizationApi.people(server, p.town()).stream().filter(x -> x.health() >= 40 && x.species().isEmpty() && !x.job().equals("guard")).limit(Rites.PEWS)
                        .map(CivilizationApi.Person::id).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
                if (flock.isEmpty()) continue;
                CivilizationApi.assemble(server, p.town(), "mass", flock, p.center(), p.priest() != null && flock.contains(p.priest()) ? 1 : 0, FEAST_SECONDS);
                flock.forEach(x -> CivilizationApi.cheer(server, x, 6));
            }
            // Na jubileum prídu pútnici: cirkev ich hostí a mestá na tom zarobia.
            if (feast == Estate.Feast.JUBILEE) {
                pay(server, balance(server) * Estate.PILGRIMS_BPS / 10_000, "realms_religion.memo.pilgrims");
                church.reputation = Math.min(100, church.reputation + 10);
            }
        }
        church.record(feast.key(), all.getFirst().name(), who, day);
        for (ServerPlayer sp : server.getPlayerList().getPlayers())
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news." + feast.key()));
        ChurchData.get(server).setDirty();
    }

    // ------------------------------------------------------------------ hráč

    /** Dodávka na sviatok: z inventára vezmú chlieb, sviečky a plody a zaplatia z pokladnice. */
    public static Answer supply(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Church church = church(server);
        if (church.excommunicated.contains(sp.getUUID().toString())) return Answer.CURSED;
        long feast = Estate.supplyFor(ChurchService.day(server));
        if (feast < 0) return Answer.NOT_YET;
        if (church.stocked != feast) {
            church.stocked = feast;
            church.stock = new int[3];
        }
        String mine = EconomyService.account(sp).id();
        int taken = 0;
        var inv = sp.getInventory();
        for (int g = 0; g < GOODS.length; g++) {
            long price = PriceLevel.live(PRICES[g]);
            for (int i = 0; i < inv.getContainerSize() && church.stock[g] < Estate.STOCK; i++) {
                var stack = inv.getItem(i);
                if (!stack.is(GOODS[g])) continue;
                int n = (int) Math.min(Math.min(stack.getCount(), Estate.STOCK - church.stock[g]), balance(server) / Math.max(1, price));
                if (n <= 0 || !move(server, ACCOUNT, mine, n * price, "realms_religion.memo.supply")) continue;
                stack.shrink(n);
                church.stock[g] += n;
                taken += n;
            }
        }
        if (taken == 0) return Answer.NO_GOODS;
        ChurchData.get(server).setDirty();
        return Answer.NONE;
    }

    /** Pokánie: veľký dar pokladnici zruší vylúčenie. */
    public static Answer penance(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Church church = church(server);
        if (!church.excommunicated.contains(sp.getUUID().toString())) return Answer.NOTHING;
        open(server);
        if (!move(server, EconomyService.account(sp).id(), ACCOUNT, PriceLevel.live(Church.RECOGNITION), "realms_religion.memo.penance")) return Answer.NO_MONEY;
        church.excommunicated.remove(sp.getUUID().toString());
        ChurchData.get(server).setDirty();
        return Answer.NONE;
    }

    /** Meno prečítajú na omši a ľudia sa od neho odvrátia. */
    public static void excommunicate(MinecraftServer server, ServerPlayer sp) {
        Church church = church(server);
        String who = sp.getUUID().toString();
        if (church.excommunicated.contains(who)) return;
        church.excommunicated.add(who);
        church.recognised.remove(who);
        church.record("excommunication", "", sp.getGameProfile().name(), ChurchService.day(server));
        sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news.excommunicated").withStyle(net.minecraft.ChatFormatting.GOLD));
        for (ChurchService.Parish p : ChurchService.parishes(server)) ChurchService.turn(server, p.town(), sp, -15, -10);
        ChurchData.get(server).setDirty();
    }

    /** Hlava uznaného vládcu podpíše zmluvu o školách a daniach. */
    public static Answer concordat(ServerPlayer sp, java.util.UUID town) {
        MinecraftServer server = sp.level().getServer();
        var p = ChurchService.parish(server, town);
        StateLink.State s = p == null ? null : ChurchService.state(server, p);
        if (s == null) return Answer.NO_STATE;
        if (!s.head().equals(sp.getUUID())) return Answer.NOT_HEAD;
        Church church = church(server);
        if (church.excommunicated.contains(sp.getUUID().toString())) return Answer.CURSED;
        if (!church.recognised.contains(sp.getUUID().toString())) return Answer.NOT_RECOGNISED;
        if (church.concordats.contains(s.id().toString())) return Answer.ALREADY;
        church.concordats.add(s.id().toString());
        open(server);
        ChurchData.get(server).setDirty();
        return Answer.NONE;
    }

    /** O koľko percent menej hostí chodí do kasína: arcibiskup proti nemu káže, keď pápež tuší meno a štát nemá zmluvu. */
    public static int shunned(MinecraftServer server) {
        Church church = church(server);
        boolean friend = !church.concordats.isEmpty() || !church.recognised.isEmpty();
        return church.suspicion >= 60 && !friend && church.pope() != null ? Estate.SHUN : 0;
    }
}

package sk.realms.governance.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.governance.api.GovernanceApi;
import sk.realms.governance.config.GovernanceConfig;
import sk.realms.governance.content.GovBlock;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Voting;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovView;

/** Štáty vo svete: založenie, denná dávka, územie, súd a okno štátu. Všetko len na serveri. */
public final class GovService {
    /** Na území ktorého štátu hráč naposledy bol; len na oznámenie pri prechode hranice. */
    private static final Map<UUID, String> LAST = new HashMap<>();

    private GovService() {
    }

    public static Realm realm(MinecraftServer server) { return GovSavedData.get(server).realm(); }

    public static long day(MinecraftServer server) { return EconomyService.day(server); }

    public static void reset() { LAST.clear(); }

    private static @Nullable State at(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && level.getServer() != null ? realm(level.getServer()).at(pos.getX(), pos.getZ()) : null;
    }

    // ------------------------------------------------------------------ čas

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        advance(server, day(server));
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            border(sp);
            if (sp.containerMenu instanceof GovMenu m) m.refresh(sp);
        }
    }

    /** Raz za herný deň; vynechané dni sa nedobiehajú, lebo pri vypnutej hre herný čas stojí. */
    public static void advance(MinecraftServer server, long day) {
        Realm realm = realm(server);
        if (realm.lastDay >= day) return;
        realm.lastDay = day;
        for (State s : realm.states) realm.newDay(s, population(server, s), day);
        GovSavedData.get(server).setDirty();
    }

    /** Obyvatelia: z Civilization, ak ich dodá; inak mesto z Economy patrí najstaršiemu štátu. */
    public static int population(MinecraftServer server, @Nullable State s) {
        var source = GovernanceApi.populationSource();
        if (source != null && s != null) return Math.max(0, source.applyAsInt(server, GovernanceApi.info(s)));
        Realm realm = realm(server);
        if (!realm.states.isEmpty() && realm.states.getFirst() != s) return 0;
        long households = 0;
        for (var c : NpcService.snapshot(server).classes()) households += c.households();
        return (int) (households * GovernanceConfig.peoplePerHousehold());
    }

    private static void border(ServerPlayer sp) {
        State s = at(sp.level(), sp.blockPosition());
        String now = s == null ? "" : s.id.toString(), was = LAST.put(sp.getUUID(), now);
        if (was == null || was.equals(now)) return;
        State old = was.isEmpty() ? null : realm(sp.level().getServer()).byId(UUID.fromString(was));
        if (s != null) sp.sendOverlayMessage(Component.translatable("realms_governance.border.enter", s.name));
        else if (old != null) sp.sendOverlayMessage(Component.translatable("realms_governance.border.leave", old.name));
    }

    // ------------------------------------------------------------------ bloky

    public static String flagAt(ServerLevel level, BlockPos pos) {
        State s = at(level, pos);
        return s == null ? "-" : s.flag.code();
    }

    public static void courtPlaced(ServerPlayer sp, BlockPos pos) {
        State s = at(sp.level(), pos);
        if (s == null || !s.head.equals(sp.getUUID())) {
            sp.sendOverlayMessage(Component.translatable("realms_governance.court.outside"));
            return;
        }
        s.courtX = pos.getX();
        s.courtY = pos.getY();
        s.courtZ = pos.getZ();
        s.record(day(sp.level().getServer()), "court");
        GovSavedData.get(sp.level().getServer()).setDirty();
        sp.sendOverlayMessage(Component.translatable("realms_governance.court.placed", s.name));
    }

    /** Štátne bloky na území štátu smie rozbiť len jeho hlava (a hráč v tvorivom režime). */
    public static boolean mayBreak(ServerPlayer sp, BlockPos pos) {
        State s = at(sp.level(), pos);
        return s == null || s.head.equals(sp.getUUID()) || sp.gameMode.isCreative();
    }

    /** Rozbitý sudcovský stolec: súd zasadá zasa pri štátnom stole. */
    private static void checkCourt(MinecraftServer server, State s) {
        if (s.courtX == null || s.courtY == null || s.courtZ == null) return;
        BlockPos p = new BlockPos(s.courtX, s.courtY, s.courtZ);
        if (!server.overworld().isLoaded(p) || server.overworld().getBlockState(p).getBlock() instanceof GovBlock b && b.place() == Place.COURT) return;
        s.courtX = s.courtY = s.courtZ = null;
        GovSavedData.get(server).setDirty();
    }

    public static void openBlock(ServerPlayer sp, BlockPos pos, Place place) {
        if (sp.level().dimension() != Level.OVERWORLD) {
            sp.sendOverlayMessage(Component.translatable("realms_governance.open.overworld"));
            return;
        }
        State here = at(sp.level(), pos);
        if (here == null && (place != Place.DESK || realm(sp.level().getServer()).ofHead(sp.getUUID()) != null)) {
            sp.sendOverlayMessage(Component.translatable(place == Place.DESK ? "realms_governance.open.outside" : "realms_governance.open.no_state"));
            return;
        }
        GovMenu.open(sp, place, here == null ? null : here.id, pos);
    }

    public static void openSeal(ServerPlayer sp) {
        State own = realm(sp.level().getServer()).ofHead(sp.getUUID());
        if (own == null) sp.sendOverlayMessage(Component.translatable("realms_governance.open.seal_empty"));
        else GovMenu.open(sp, Place.SEAL, own.id, null);
    }

    // ------------------------------------------------------------------ okno

    public static GovView view(ServerPlayer sp, GovMenu menu) {
        MinecraftServer server = sp.level().getServer();
        GovView v = new GovView();
        State s = realm(server).byId(menu.state());
        v.place = menu.place();
        v.day = day(server);
        v.cost = GovernanceConfig.foundingDeposit();
        v.radius = GovernanceConfig.radius();
        v.population = population(server, s);
        v.funds = EconomyService.account(sp).balance();
        if (s == null) return v;
        checkCourt(server, s);
        v.state = s;
        v.head = s.head.equals(sp.getUUID());
        v.sovereign = s.founder.equals(sp.getUUID()) && s.constitution.regime == Regime.SOVEREIGN;
        v.treasury = EconomyService.state(server).ledger().balance(s.account());
        for (Motion m : s.motions) if (m.status == Motion.Status.OPEN) v.estimates.put(m.id, Realm.estimate(s, m).percent());
        return v;
    }

    public static void handle(ServerPlayer sp, GovMenu menu, GovNetwork.Action action, GovNetwork.Request r) {
        MinecraftServer server = sp.level().getServer();
        if (action == GovNetwork.Action.FOUND) {
            GovView.Draft d = r.draft();
            if (menu.state() != null || menu.pos() == null || d == null || d.constitution == null || d.flag == null) return;
            tell(menu, found(sp, menu, d), "founded");
            return;
        }
        Realm realm = realm(server);
        State s = realm.byId(menu.state());
        if (s == null) return;
        UUID who = sp.getUUID();
        long day = day(server);
        Constitution before = s.constitution;
        Realm.Refusal out = switch (action) {
            case RENAME -> realm.rename(s, who, r.text());
            case FLAG -> {
                GovView.Draft d = r.draft();
                yield d == null || d.flag == null ? Realm.Refusal.NOT_FOUND : realm.setFlag(s, who, d.flag, day);
            }
            case AMEND -> {
                GovView.Draft d = r.draft();
                yield d == null || d.constitution == null ? Realm.Refusal.NOT_FOUND : realm.amend(s, who, d.constitution, day);
            }
            case CHANCELLOR -> realm.appoint(s, who, Motion.Kind.CHANCELLOR, r.number(), day);
            case JUDGE -> realm.appoint(s, who, Motion.Kind.JUDGE, r.number(), day);
            case WITHDRAW -> realm.withdraw(s, who, r.number());
            case FORCE -> realm.force(s, who, r.number(), day);
            case FOUND -> Realm.Refusal.NOT_FOUND;
        };
        boolean waits = switch (action) {
            case AMEND, CHANCELLOR, JUDGE -> out == Realm.Refusal.NONE && s.motions.getLast().status == Motion.Status.OPEN;
            default -> false;
        };
        tell(menu, out, waits ? "proposed" : action.name().toLowerCase(java.util.Locale.ROOT));
        if (out != Realm.Refusal.NONE) return;
        if (before != s.constitution) news(server, "state_constitution", s);
        GovSavedData.get(server).setDirty();
    }

    private static void tell(GovMenu menu, Realm.Refusal out, String done) {
        boolean ok = out == Realm.Refusal.NONE;
        menu.say("realms_governance." + (ok ? "done." + done : "refusal." + out.name().toLowerCase(java.util.Locale.ROOT)), ok);
    }

    /** Založenie: najprv sa overia pravidlá, potom vklad prejde do pokladnice a až potom vznikne štát. */
    private static Realm.Refusal found(ServerPlayer sp, GovMenu menu, GovView.Draft d) {
        MinecraftServer server = sp.level().getServer();
        BlockPos pos = menu.pos();
        Realm realm = realm(server);
        int radius = GovernanceConfig.radius(), cost = GovernanceConfig.foundingDeposit();
        Realm.Refusal no = realm.check(sp.getUUID(), d.name, pos.getX(), pos.getZ(), radius);
        if (no != Realm.Refusal.NONE) return no;
        String from = EconomyService.account(sp).id();
        EconomyState eco = EconomyService.state(server);
        if (eco.ledger().balance(from) < cost) return Realm.Refusal.MONEY;
        long day = day(server);
        State s = realm.found(sp.getUUID(), sp.getGameProfile().name(), d.name, d.constitution, d.flag, pos.getX(), pos.getY(), pos.getZ(), radius, population(server, null), day);
        eco.ledger().openAccount(s.account(), AccountKind.CITY, sp.getUUID().toString(), s.name, day);
        if (cost > 0 && !eco.ledger().transfer(TxType.TRANSFER, from, s.account(), cost, "state", null, day, server.overworld().getGameTime()).ok()) {
            realm.states.remove(s);
            return Realm.Refusal.MONEY;
        }
        menu.founded(s.id);
        news(server, "state_founded", s);
        EconomySavedData.get(server).setDirty();
        GovSavedData.get(server).setDirty();
        return Realm.Refusal.NONE;
    }

    /** Verejná správa do denníka udalostí; odtiaľ ju berie nástenka a noviny. */
    private static void news(MinecraftServer server, String type, State s) {
        EconomyService.state(server).events().record(day(server), type, EventVisibility.PUBLIC, s.account(), 0, Map.of("name", s.name));
        EconomySavedData.get(server).setDirty();
    }
}

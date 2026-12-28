package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.config.CommerceConfig;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.CommerceContent;
import sk.realms.economy.content.PanelBlock;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;

/**
 * Konkurent v uliciach (docs/civilization/39): skutočné podniky iných majiteľov s budovou, pultom a cenami, za ktorými hráč vidí
 * človeka. Magnát, ktorý hráčovi konkuruje, stojí pred svojím podnikom, chodí si pozrieť hráčovu cenovú tabuľu a cez deň zlacňuje.
 */
public final class RivalService {
    /** Ako často si konkurent všimne ceny (tiky sveta) a z akej diaľky ho hráč vidí. */
    private static final int REACT_TICKS = 600, NEAR = 56, STREET_TICKS = 200;
    private static final double SPEED = .11;

    /** Postava magnáta: kde stojí, kam ide a dokedy tam ostane. */
    private static final class Boss {
        VenueVisitor body;
        List<Vec3> path = List.of();
        Vec3 look;
        int at, wait = 200;
        boolean spying;
    }

    /** Miesto pred vchodom podniku a koľko ľudí k nemu dnes ťahá. */
    public record Door(String company, BlockPos at, Direction facing, int buyers) { }

    private static final Map<String, Boss> BOSSES = new HashMap<>();
    /** Deň, keď konkurenta niekto zložil. */
    private static final Map<String, Long> AWAY = new HashMap<>();
    private static List<Door> street = List.of();
    private static long streetAt = Long.MIN_VALUE;

    private RivalService() {
    }

    static void reset() {
        BOSSES.clear();
        AWAY.clear();
        street = List.of();
        streetAt = Long.MIN_VALUE;
    }

    // ---------------------------------------------------------------- založenie podnikov

    /**
     * Postaví a otvorí podnik v jednom kroku: firma, budova, tovar, predavač a cenová tabuľa na ulici. Peniaze doň vložia bohaté
     * domácnosti mesta, nič sa netlačí. {@code owner} je UUID hráča, účet magnáta ({@code magnate:…}) alebo iný kľúč.
     */
    public static Company open(ServerLevel level, String venue, CompanyType type, String name, OwnerKind kind, String owner, long money, BlockPos front, Direction facing) {
        MinecraftServer server = level.getServer();
        Finance.Ctx c = FinanceService.ctx(server);
        LegalForm form = type.allows(LegalForm.JOINT_STOCK) ? LegalForm.JOINT_STOCK : type.allowedForms().iterator().next();
        var made = c.companies().registerNpc(name, type, form, owner, "city", c.day());
        for (int n = 2; !made.ok() && n < 20; n++) made = c.companies().registerNpc(name + " " + n, type, form, owner, "city", c.day());
        if (!made.ok()) throw new IllegalStateException("Podnik " + name + ": " + made.refusal());
        Company co = kind == OwnerKind.PLAYER ? c.companies().transfer(made.company().id(), kind, owner) : made.company();
        fund(c, co, money);
        VenuePlan.Info info = VenuePlan.info(venue);
        VenueSite.buildNow(level, venue, co.id(), co.name(), kind == OwnerKind.PLAYER ? owner : "", info.origin(front, facing), facing);
        ShopBook.Shop shop = CommerceService.state(server).shops.shops.get(co.id());
        if (shop != null) {
            CommerceService.state(server).shops.stockUp(c, CommerceConfig.rules(), shop, CommerceService.state(server).live);
            String account = CompanyService.workersAccount(0);
            c.ledger().openAccount(account, AccountKind.HOUSEHOLD, "", "npc.group." + account.substring(account.lastIndexOf(':') + 1), c.day());
            c.companies().employ(co.id(), new Employment(CompanyService.NPC_WORKERS, account, true, 1, c.companies().marketWage(0), c.day(), 0), c.day());
        }
        board(level, front, facing);
        CommerceService.dirty(server);
        EconomySavedData.get(server).setDirty();
        streetAt = Long.MIN_VALUE;
        return co;
    }

    /** Postaví prázdnu budovu, na ktorej pulte si ktokoľvek otvorí vlastný podnik; dovtedy je zatvorená a nikomu nepatrí. */
    public static VenueData.Site vacant(ServerLevel level, String venue, BlockPos front, Direction facing) {
        VenueData.Site s = VenueSite.buildNow(level, venue, "", Component.translatable("realms_economy.venue.vacant").getString(), "", VenuePlan.info(venue).origin(front, facing), facing);
        VenueSite.vacate(level.getServer(), s);
        board(level, front, facing);
        return s;
    }

    /** Cenová tabuľa stojí vedľa dverí, čelom do ulice. */
    private static void board(ServerLevel level, BlockPos front, Direction facing) {
        PanelBlock.placeAt(level, CommerceContent.PRICE_BOARD.get(), front.relative(facing).relative(facing.getClockWise(), 3), facing);
    }

    private static void fund(Finance.Ctx c, Company co, long money) {
        long left = money;
        for (HouseholdClass k : new HouseholdClass[]{HouseholdClass.RICH, HouseholdClass.MIDDLE}) for (HouseholdGroup g : c.npc().groupsOf(k)) {
            long part = Math.min(left, c.ledger().balance(g.accountId()) / 5);
            if (part > 0 && c.pay(TxType.COMPANY_CAPITAL, g.accountId(), co.accountId(), part, "first town")) left -= part;
        }
    }

    /** Riaditeľ podniku; {@code against} = hráč, ktorému má konkurovať (prázdne = nikomu). */
    public static void manage(MinecraftServer server, String company, String name, DirectorBook.Goal goal, String against) {
        CommerceService.state(server).directors.hire(company, name, goal, EconomyService.day(server)).against = against;
        CommerceService.dirty(server);
    }

    /** Prestane hráčovi konkurovať; podnik vedie ďalej. */
    public static void release(MinecraftServer server, String company) {
        DirectorBook.Director d = CommerceService.state(server).directors.directors.get(company);
        if (d == null) return;
        d.against = "";
        d.goal = DirectorBook.Goal.EARN;
        CommerceService.dirty(server);
    }

    /** Obchody mesta, ktoré nepatria hráčovi ani magnátovi a nikto ich ešte proti nikomu nevedie. */
    public static List<Company> independent(MinecraftServer server) {
        List<Company> out = new ArrayList<>();
        for (VenueData.Site s : VenueData.get(server).sites) {
            Company co = s.done && CommerceService.state(server).shops.shops.containsKey(s.company) ? EconomyService.state(server).companies().company(s.company).orElse(null) : null;
            DirectorBook.Director d = co == null ? null : CommerceService.state(server).directors.of(co.id());
            if (co != null && co.active() && co.ownerKind() != OwnerKind.PLAYER && !co.owner().startsWith("magnate:") && (d == null || d.against.isEmpty())) out.add(co);
        }
        return out;
    }

    /** Podnik, ktorým magnát hráčovi konkuruje najviac (prvý založený); {@code null} = hráč konkurenta nemá. */
    public static @Nullable String rivalOf(MinecraftServer server, String player) {
        for (var e : CommerceService.state(server).directors.directors.entrySet()) if (e.getValue().against.equals(player)) return e.getKey();
        return null;
    }

    /** Miesto pred vchodom podniku; {@code null} = nemá budovu. */
    public static @Nullable BlockPos door(MinecraftServer server, String company) {
        VenueData.Site s = site(server, company);
        return s == null ? null : front(s, 0);
    }

    /** Test po sebe upratuje: podniky v okolí zmiznú aj s ľuďmi a stavbou, aby neplatili mzdy do ďalších skúšok. */
    public static void devClear(ServerLevel level, BlockPos near, int radius) {
        MinecraftServer server = level.getServer();
        Finance.Ctx c = FinanceService.ctx(server);
        for (VenueData.Site s : List.copyOf(VenueData.get(server).sites)) {
            if (!s.origin.closerThan(near, radius)) continue;
            for (Employment e : List.copyOf(c.companies().employees(s.company))) c.companies().dismiss(s.company, e.employeeId(), c.day());
            CommerceService.state(server).directors.directors.remove(s.company);
            CommerceService.state(server).shops.shops.remove(s.company);
            VenueSite.razeNow(level, s);
        }
        streetAt = Long.MIN_VALUE;
    }

    /** Podnik hráča s pultom; {@code null} = žiadny nemá. */
    public static @Nullable String shopOf(MinecraftServer server, String player) {
        for (Company c : EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, player)) {
            ShopBook.Shop s = c.active() ? CommerceService.state(server).shops.shops.get(c.id()) : null;
            if (s != null && !s.places.isEmpty()) return c.id();
        }
        return null;
    }

    /** Predbehol už hráč aspoň raz svojho konkurenta? */
    public static boolean beaten(MinecraftServer server, String player) {
        return CommerceService.state(server).directors.directors.values().stream().anyMatch(d -> d.against.equals(player) && d.beaten);
    }

    /** Nastavil si hráč v niektorom podniku vlastnú cenu? */
    public static boolean priced(MinecraftServer server, String player) {
        return EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, player).stream().map(c -> CommerceService.state(server).shops.shops.get(c.id())).anyMatch(s -> s != null && s.priced);
    }

    // ---------------------------------------------------------------- ulica

    private static VenueData.@Nullable Site site(MinecraftServer server, String company) {
        for (VenueData.Site s : VenueData.get(server).of(company)) if (s.done) return s;
        return null;
    }

    private static BlockPos front(VenueData.Site s, int side) { return s.origin.offset(new BlockPos(side, 0, VenuePlan.info(s.venue).z1() + 2).rotate(VenuePlan.turn(s.facing))); }

    /** Otvorené obchody mesta; kto dnes a včera predal viac, k tomu chodí viac ľudí. */
    public static List<Door> street(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (streetAt != Long.MIN_VALUE && now - streetAt < STREET_TICKS && now >= streetAt) return street;
        List<Door> out = new ArrayList<>();
        for (VenueData.Site s : VenueData.get(server).sites) {
            ShopBook.Shop shop = s.done && !s.company.isEmpty() ? CommerceService.state(server).shops.shops.get(s.company) : null;
            if (shop != null && VenueLife.open(server.overworld(), s)) out.add(new Door(s.company, front(s, 0), s.facing, VenueLife.buyers(shop)));
        }
        street = List.copyOf(out);
        streetAt = now;
        return street;
    }

    /** Kam ide človek nakupovať; {@code salt} rozhoduje, takže ten istý človek ide v tej istej chvíli na jedno miesto. */
    public static @Nullable Door pick(MinecraftServer server, BlockPos near, int radius, long salt) {
        List<Door> open = street(server).stream().filter(d -> d.at.closerThan(near, radius)).toList();
        int all = open.stream().mapToInt(d -> d.buyers + 2).sum();
        if (all == 0) return null;
        int roll = new Random(salt * 0x9E3779B97F4A7C15L).nextInt(all);
        for (Door d : open) if ((roll -= d.buyers + 2) < 0) return d;
        return null;
    }

    static void tick(MinecraftServer server) {
        var directors = CommerceService.state(server).directors.directors;
        if (directors.isEmpty()) return;
        ServerLevel level = server.overworld();
        if (level.getGameTime() % REACT_TICKS == 0 && !level.isDarkOutside()) react(server);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var e : directors.entrySet()) {
            String player = e.getValue().against;
            if (player.isEmpty() || !seen.add(player)) continue;
            boss(level, e.getKey(), player);
        }
    }

    /** Konkurent zlacnil: majiteľ podniku naproti to počuje, aj keď práve nestojí na ulici. */
    public static List<DirectorBook.Cut> react(MinecraftServer server) {
        if (CommerceService.lastDay(server) < 0) return List.of();
        List<DirectorBook.Cut> cuts = CommerceService.state(server).directors.react(FinanceService.ctx(server), CommerceConfig.rules(), CommerceService.state(server));
        if (cuts.isEmpty()) return cuts;
        CommerceService.dirty(server);
        Map<String, MutableComponent> say = new HashMap<>();
        for (DirectorBook.Cut x : cuts) {
            String player = CommerceService.state(server).directors.of(x.company()).against;
            Component one = Component.translatable("realms_economy.rival.cut.item", MarketService.name(x.item()), CompanyService.money(x.from()), CompanyService.money(x.to()));
            MutableComponent all = say.get(player);
            if (all == null) say.put(player, Component.empty().append(one));
            else all.append(", ").append(one);
        }
        say.forEach((player, text) -> {
            ServerPlayer p = online(server, player);
            String rival = rivalOf(server, player);
            if (p != null && rival != null) p.sendSystemMessage(Component.translatable("realms_economy.rival.cut", owner(server, rival), text).withStyle(ChatFormatting.GOLD));
            Boss b = rival == null ? null : BOSSES.get(rival);
            if (b != null) speak(b, "cut." + server.overworld().getRandom().nextInt(3));
        });
        return cuts;
    }

    private static @Nullable ServerPlayer online(MinecraftServer server, String player) {
        try {
            return server.getPlayerList().getPlayer(UUID.fromString(player));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static @Nullable String magnate(MinecraftServer server, String company) {
        String owner = EconomyService.state(server).companies().company(company).map(Company::owner).orElse("");
        return owner.startsWith("magnate:") ? owner.substring(8) : null;
    }

    /** Meno majiteľa konkurenčného podniku. */
    public static Component owner(MinecraftServer server, String company) {
        String m = magnate(server, company);
        return m == null ? Component.literal(CommerceService.state(server).directors.of(company).name) : Component.translatable("realms_economy.magnate." + m);
    }

    // ---------------------------------------------------------------- postava konkurenta

    private static void boss(ServerLevel level, String company, String player) {
        MinecraftServer server = level.getServer();
        Boss b = BOSSES.get(company);
        if (b == null || level.getGameTime() % 20 == 0) {
            VenueData.Site s = site(server, company);
            String m = magnate(server, company);
            boolean here = s != null && m != null && VenueLife.open(level, s) && VenueSite.loaded(level, s.lot(), 2)
                    && level.players().stream().anyMatch(p -> p.blockPosition().closerThan(s.origin, NEAR));
            if (!here) {
                if (b != null) b.body.discard();
                BOSSES.remove(company);
                return;
            }
            // Porazený konkurent sa vráti až na druhý deň; podnik mu medzitým beží ďalej.
            if (b != null && b.body.isDeadOrDying()) {
                AWAY.put(company, EconomyService.day(server));
                BOSSES.remove(company);
                return;
            }
            if (AWAY.getOrDefault(company, -1L) == EconomyService.day(server)) return;
            if (b == null || b.body.isRemoved()) {
                b = arrive(level, s, m);
                if (b == null) return;
                BOSSES.put(company, b);
            }
        }
        walk(level, b, company, player);
    }

    private static Vec3 post(VenueData.Site s) { return Vec3.atBottomCenterOf(front(s, 3)); }

    private static @Nullable Boss arrive(ServerLevel level, VenueData.Site s, String magnate) {
        VenueVisitor v = BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT);
        if (v == null) return null;
        Vec3 at = post(s);
        v.snapTo(at.x, at.y, at.z, s.facing.toYRot(), 0);
        v.setNoAi(true);
        v.setNoGravity(true);
        v.setSilent(true);
        v.sheltered = true;
        v.returns = true;
        v.addTag(VenueSite.TAG);
        v.person = Townsfolk.magnate(magnate);
        v.setCustomName(Component.translatable("realms_economy.magnate." + magnate));
        v.setCustomNameVisible(true);
        Boss b = new Boss();
        b.body = v;
        b.look = at.add(s.facing.getUnitVec3().scale(4));
        return level.addFreshEntity(v) ? b : null;
    }

    private static void speak(Boss b, String key) { b.body.setCustomName(Component.translatable("realms_economy.rival.say." + key)); }

    private static void walk(ServerLevel level, Boss b, String company, String player) {
        MinecraftServer server = level.getServer();
        VenueVisitor v = b.body;
        if (b.at < b.path.size()) {
            Vec3 to = b.path.get(b.at), from = v.position(), way = to.subtract(from);
            double flat = way.horizontalDistance();
            if (flat <= SPEED) {
                v.setPos(to);
                b.at++;
                if (b.at == b.path.size() && b.spying) speak(b, spied(server, company, player));
            } else {
                v.setPos(from.add(way.scale(SPEED / flat)));
                turn(v, Mth.rotLerp(.3F, v.getYRot(), yaw(from, to)));
            }
            return;
        }
        LivingEntity near = level.getNearestPlayer(v, 6);
        float want = yaw(v.position(), b.look);
        turn(v, Mth.rotLerp(.2F, v.getYRot(), want));
        if (near != null && !b.spying) v.setYHeadRot(want + Mth.clamp(Mth.wrapDegrees(yaw(v.position(), near.position()) - want), -70, 70));
        if (--b.wait > 0) return;
        VenueData.Site home = site(server, company), theirs = facing(server, home, player);
        if (home == null) return;
        String m = magnate(server, company);
        v.setCustomName(Component.translatable("realms_economy.magnate." + m));
        b.spying = !b.spying && theirs != null;
        b.wait = b.spying ? 240 : 500 + level.getRandom().nextInt(500);
        VenueData.Site to = b.spying ? theirs : home;
        // Hráčovu tabuľu si číta z ulice, tvárou k domu; doma stojí chrbtom k svojmu podniku.
        Vec3 goal = b.spying ? Vec3.atBottomCenterOf(front(to, -3)).add(to.facing.getUnitVec3().scale(1.6)) : post(to);
        b.look = b.spying ? Vec3.atBottomCenterOf(front(to, -3)) : goal.add(to.facing.getUnitVec3().scale(4));
        Vec3 at = v.position(), out = b.spying ? at.add(home.facing.getUnitVec3().scale(2)) : post(home).add(home.facing.getUnitVec3().scale(2));
        b.path = List.of(out, goal);
        b.at = 0;
    }

    /** Hráčov podnik v dohľade, ku ktorému sa dá prejsť cez ulicu (rovnaká výška, najviac 28 blokov). */
    private static VenueData.@Nullable Site facing(MinecraftServer server, VenueData.@Nullable Site home, String player) {
        if (home == null) return null;
        for (VenueData.Site s : VenueData.get(server).sites) {
            if (s.done && s.owner.equals(player) && s.facing == home.facing.getOpposite() && s.origin.getY() == home.origin.getY() && front(s, 0).closerThan(front(home, 0), 28)
                    && CommerceService.state(server).shops.shops.containsKey(s.company)) return s;
        }
        return null;
    }

    /** Čo povie pri hráčovej tabuli: je lacnejší on, alebo hráč? */
    private static String spied(MinecraftServer server, String company, String player) {
        Finance.Ctx c = FinanceService.ctx(server);
        ShopBook.Shop mine = CommerceService.state(server).shops.shops.get(company);
        int cheaper = 0, same = 0;
        if (mine != null) for (ShopBook.Line l : mine.lines) {
            long theirs = DirectorBook.theirs(c, CommerceService.state(server), player, l.item);
            if (theirs <= 0) continue;
            same++;
            if (theirs < l.price) cheaper++;
        }
        return (same == 0 ? "other." : cheaper > 0 ? "worse." : "better.") + server.overworld().getRandom().nextInt(2);
    }

    private static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)); }

    private static void turn(LivingEntity e, float yaw) {
        e.setYRot(yaw);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
    }

    /** Pre testy a snímky: postava konkurenta, ak práve stojí na ulici. */
    public static @Nullable VenueVisitor body(String company) { return BOSSES.containsKey(company) ? BOSSES.get(company).body : null; }

    /** Pre snímky: konkurent sa hneď vyberie k hráčovmu podniku alebo späť. */
    public static void devMove(String company) { if (BOSSES.containsKey(company)) BOSSES.get(company).wait = 0; }
}

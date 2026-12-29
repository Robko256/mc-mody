package sk.realms.elite.supreme;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.core.Deed;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.core.Supreme.Target;
import sk.realms.elite.core.Term;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.world.Influence;

/** Čo Supreme vo svete vidí: skutočné čísla z Economy, ľudí, Elity a štátov. Žije jeden deň, preto si opakované počty pamätá. */
public final class Omens implements Supreme.World {
    /** Miesto s menším počtom ľudí ho nezaujíma. */
    private static final int CROWD = 5;
    private final MinecraftServer server;
    private final UUID founder;
    private final Finance.Ctx c;
    private final PowerState power;
    private @Nullable Map<String, List<UUID>> places;

    public Omens(MinecraftServer server, UUID founder) {
        this.server = server;
        this.founder = founder;
        c = FinanceService.ctx(server);
        power = PowerService.state(server);
    }

    private Map<String, List<UUID>> places() { return places == null ? places = Influence.byPlace(server) : places; }

    private List<Company> firms() { return c.companies().ownedBy(OwnerKind.PLAYER, founder.toString()).stream().filter(Company::active).toList(); }

    private List<NpcBank> banks() { return c.npc().banks().stream().filter(b -> b.active() && !b.isPlayer()).toList(); }

    private long money(NpcBank b) { return c.npc().allDeposits(c.ledger(), b.id()); }

    /** Firmy mesta, v ktorých nemá podiel žiadny skutočný hráč. */
    private List<NpcFirm> rivals() { return c.npc().activeFirms().stream().filter(f -> f.owners().keySet().stream().noneMatch(o -> o.startsWith("player:"))).toList(); }

    private String name(NpcFirm f) { return c.companies().company(f.companyId()).map(Company::name).orElse("#" + f.nameKey() + "|" + f.nameArg()); }

    private static List<Target> one(boolean fits) { return fits ? List.of(Target.NONE) : List.of(); }

    @Override
    public List<Target> targets(Deed d) {
        List<Target> out = new ArrayList<>();
        switch (d) {
            case MY_BANK -> firms().stream().filter(x -> x.type() == CompanyType.BANK).forEach(x -> out.add(new Target(x.id(), x.name())));
            case MY_FIRM -> firms().stream().filter(x -> x.type() != CompanyType.BANK && x.type() != CompanyType.PUBLISHER).forEach(x -> out.add(new Target(x.id(), x.name())));
            case READERS -> firms().stream().filter(x -> power.press.paper(x.id()) != null).forEach(x -> out.add(new Target(x.id(), x.name())));
            case WEALTH, FOUND, KNOWN, LOYAL -> { return one(d != Deed.LOYAL && d != Deed.KNOWN || !Folk.all(server).isEmpty()); }
            case BREAD_DOWN, BREAD_UP -> { return one(price() > 0); }
            case WORK -> { return one(c.npc().unemploymentBps() >= 600); }
            case EYES -> { return one(Folk.all(server).size() >= 12); }
            case MASKED, BEINGS -> { return one(true); }
            // Mieri vysoko: najsilnejšia banka a najbohatšia firma, chráni naopak najslabšie.
            case BANK_DOWN -> { if (banks().size() > 1) banks().stream().max(Comparator.comparingLong(this::money)).filter(b -> money(b) > 1000).ifPresent(b -> out.add(new Target(b.id(), "#realms_economy." + b.nameKey()))); }
            case BANK_UP -> banks().stream().filter(b -> b.reputation() <= 70).min(Comparator.comparingInt(NpcBank::reputation)).ifPresent(b -> out.add(new Target(b.id(), "#realms_economy." + b.nameKey())));
            case FIRM_DOWN -> { if (rivals().size() > 3) rivals().stream().sorted(Comparator.comparingLong((NpcFirm f) -> -c.ledger().balance(f.accountId()))).limit(3).filter(f -> c.ledger().balance(f.accountId()) > 500).forEach(f -> out.add(new Target(f.id(), name(f)))); }
            case FIRM_UP -> rivals().stream().filter(f -> f.workers() > 0).sorted(Comparator.comparingInt(NpcFirm::workers)).limit(3).forEach(f -> out.add(new Target(f.id(), name(f))));
            case FEAR, CALM, ENVY -> places().forEach((key, all) -> { if (all.size() >= CROWD) out.add(new Target(key, key.substring(key.indexOf(':') + 1))); });
            default -> { return Realms.get() == null ? List.of() : Realms.get().targets(server, founder, d); }
        }
        return out;
    }

    private long price() { return c.npc().sectorPrice(Sector.FOOD); }

    private @Nullable NpcBank bank(String id) { return banks().stream().filter(b -> b.id().equals(id)).findFirst().orElse(null); }

    @Override
    public long value(Deed d, String target) {
        switch (d) {
            case MY_BANK, MY_FIRM, READERS -> {
                Company co = c.companies().company(target).filter(Company::active).orElse(null);
                if (co == null) return GONE;
                if (d != Deed.READERS) return StandingBook.shareBps(c, power, co) / 100;
                PressBook.Paper p = power.press.paper(co.id());
                return p == null ? GONE : PressBook.reachBps(c, p) / 100;
            }
            case WEALTH -> { return Worth.of(server, founder); }
            case FOUND -> { return firms().size(); }
            case BANK_DOWN -> {
                // Skrachovaná banka je splnený cieľ, nie zrušený.
                NpcBank b = bank(target);
                return b == null ? 0 : money(b);
            }
            case BANK_UP -> {
                NpcBank b = bank(target);
                return b == null ? GONE : b.reputation();
            }
            case FIRM_DOWN -> {
                NpcFirm f = c.npc().firm(target);
                return f == null || !f.active() ? 0 : Math.max(0, c.ledger().balance(f.accountId()));
            }
            case FIRM_UP -> {
                NpcFirm f = c.npc().firm(target);
                return f == null || !f.active() ? GONE : f.workers();
            }
            case BREAD_DOWN, BREAD_UP -> { return price(); }
            case WORK -> { return c.npc().unemploymentBps() / 100; }
            case FEAR -> { return mood(target, Emotion.FEAR); }
            case CALM -> { return mood(target, Emotion.CONTENT); }
            case ENVY -> { return mood(target, Emotion.ENVY); }
            case KNOWN -> { return Minds.standing(server, founder.toString()).known(); }
            case LOYAL -> {
                long day = Minds.day(server);
                return Folk.all(server).keySet().stream().filter(id -> Minds.of(server, id).level(Emotion.LOYALTY, day) >= 50).count();
            }
            case EYES -> { return ReignService.reign(server).flock.sleepers.size(); }
            case MASKED -> { return count(true); }
            case BEINGS -> { return count(false); }
            default -> { return Realms.get() == null ? GONE : Realms.get().value(server, founder, d, target); }
        }
    }

    private long count(boolean akuma) {
        Reign r = ReignService.reign(server);
        return r.servants.stream().filter(s -> !s.halted && (akuma ? s.akuma > 0 : s.senti > 0)).count();
    }

    private long mood(String place, Emotion e) {
        List<UUID> all = places().get(place);
        return all == null || all.isEmpty() ? GONE : average(all, e);
    }

    private long average(List<UUID> all, Emotion e) {
        long day = Minds.day(server), sum = 0;
        for (UUID id : all) sum += Minds.of(server, id).level(e, day);
        return sum / all.size();
    }

    @Override
    public long guard(Term t) {
        return switch (t) {
            // Krach sa pozná podľa firiem a bánk, ktoré kedy skončili; ich počet len rastie.
            case NO_RUIN -> c.npc().firms().stream().filter(f -> !f.active()).count();
            case BANKS -> c.npc().banks().stream().filter(b -> !b.active()).count();
            case NO_DEBT -> StandingBook.parts(c, power, Ledger.playerAccountId(founder)).debt;
            case RICH -> Worth.of(server, founder);
            case NO_FEAR -> {
                List<UUID> all = new ArrayList<>(Folk.all(server).keySet());
                yield all.isEmpty() ? GONE : average(all, Emotion.FEAR);
            }
            case PRICES -> price() > 0 ? price() : GONE;
            case JOBS -> c.npc().unemploymentBps() / 100;
            case PEACE -> Realms.get() == null ? GONE : Realms.get().wars(server);
            default -> GONE;
        };
    }

    // ------------------------------------------------------------------ rada

    /** Pravdivá rada z toho, čo je vo svete práve otvorené; {@code n} = koľkú si pýta. Kľúč a jeho slová. */
    public List<String> advice(int n) {
        List<List<String>> all = new ArrayList<>();
        List<Company> mine = firms();
        StandingBook.Parts p = StandingBook.parts(c, power, Ledger.playerAccountId(founder));
        if (mine.isEmpty()) all.add(List.of("firm"));
        if (p.debt > p.cash) all.add(List.of("debt"));
        banks().stream().filter(b -> b.panicDays() > 0).findFirst().ifPresent(b -> all.add(List.of("panic", "#realms_economy." + b.nameKey())));
        if (mine.stream().noneMatch(x -> x.type() == CompanyType.BANK) && p.cash > 200_000) all.add(List.of("bank"));
        rivals().stream().filter(f -> f.lossWeeks() > 0).findFirst().ifPresent(f -> all.add(List.of("weak", name(f))));
        places().entrySet().stream().filter(e -> e.getValue().size() >= CROWD).max(Comparator.comparingLong(e -> average(e.getValue(), Emotion.ANGER))).filter(e -> average(e.getValue(), Emotion.ANGER) >= 15)
                .ifPresent(e -> all.add(List.of("anger", e.getKey().substring(e.getKey().indexOf(':') + 1))));
        if (ReignService.reign(server).flock.sleepers.isEmpty()) all.add(List.of("eyes"));
        if (count(false) == 0) all.add(List.of("amok"));
        if (c.npc().unemploymentBps() >= 800) all.add(List.of("hands"));
        if (p.cash > p.firms + p.shares + p.funds && p.cash > 100_000) all.add(List.of("idle"));
        if (Realms.get() != null && !Realms.get().targets(server, founder, Deed.SEAT).isEmpty()) all.add(List.of("council", Realms.get().targets(server, founder, Deed.SEAT).getFirst().name()));
        if (all.isEmpty()) all.add(List.of("wait"));
        List<String> out = new ArrayList<>(all.get(Math.floorMod(n, all.size())));
        out.set(0, "supreme.advice." + out.getFirst());
        return out;
    }
}

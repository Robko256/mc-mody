package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.capital.InfraBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;

/**
 * Čísla, na ktoré siaha cisárska pečať. Každé má ID {@code druh|koho}, vie sa prečítať a zapísať. Peniaze sa nikdy neprepisujú:
 * rozdiel ide cez účtovnú knihu ako zápis operátora.
 */
public final class Numbers {
    private Numbers() {
    }

    public enum Unit { EURO, PERCENT, PIECES, PEOPLE }

    public enum Category { MARKET, BANKS, FIRMS, EXCHANGE, PEOPLE, CITY }

    /**
     * @param id      {@code druh|koho}
     * @param key     názov: {@code realms_economy.<key>}, dostane {@code subject} ako parameter
     * @param subject slovo ({@link Words}), koho sa číslo týka; prázdne = celého mesta
     * @param topic   o čom noviny píšu, keď sa číslo pohne: goods, share, bank, firm, people, city
     */
    public record Num(String id, String key, String subject, Unit unit, long value, long min, long max, String topic) {
    }

    /** Technické stropy pečate: peniaze, ceny a sadzby. Pečať nemá „rozumné“ hranice (docs/economy/51), len ochranu pred pretečením. */
    private static final long MONEY = 100_000_000_000L, PRICE = 1_000_000_000L, RATE = 100_000;

    public static List<Num> list(Finance.Ctx c, PowerState all, Category cat) {
        List<Num> out = new ArrayList<>();
        CityMarket market = c.economy().market();
        switch (cat) {
            case MARKET -> {
                for (MarketGood g : c.marketRules().goods()) {
                    String w = Words.item(g.id());
                    out.add(num("price|" + g.id(), "price", w, Unit.EURO, market.mid(g.id(), c.marketRules()) / 100, 1, PRICE, "goods"));
                    out.add(num("stock|" + g.id(), "stock", w, Unit.PIECES, market.stockOf(g.id()), 0, PRICE, "goods"));
                    out.add(num("demand|" + g.id(), "demand", w, Unit.PERCENT, Math.round(all.seal.demand(g.id()) * 10_000), 0, 10_000_000, "goods"));
                }
                out.add(num("fee|", "fee", "", Unit.PERCENT, c.marketRules().feeBps(), 0, RATE, "city"));
            }
            case BANKS -> {
                out.add(num("cbrate|", "cbrate", "", Unit.PERCENT, c.economy().centralBank().baseRateBps(), 0, RATE, "city"));
                List<NpcBank> banks = new ArrayList<>(c.npc().banks());
                banks.sort(java.util.Comparator.comparing((NpcBank b) -> !b.isPlayer()));
                for (NpcBank b : banks) {
                    if (!b.active()) continue;
                    String w = Words.bank(b);
                    out.add(num("trust|" + b.id(), "trust", w, Unit.PERCENT, b.reputation() * 100L, 0, 10_000, "bank"));
                    if (!b.isPlayer()) out.add(num("deposit|" + b.id(), "deposit", w, Unit.PERCENT, b.depositRateBps(), 0, RATE, "bank"));
                    out.add(num("reserves|" + b.id(), "reserves", w, Unit.EURO, c.ledger().balance(b.accountId()), 0, MONEY, "bank"));
                }
            }
            case FIRMS -> {
                for (Company co : c.companies().all()) {
                    if (!co.active() || co.ownerKind() != OwnerKind.PLAYER) continue;
                    String w = Words.text(co.name());
                    out.add(num("company|" + co.id(), "cash", w, Unit.EURO, c.ledger().balance(co.accountId()), 0, MONEY, "firm"));
                    ShopBook.Shop s = all.shops().shops.get(co.id());
                    if (s != null) {
                        out.add(num("name|" + co.id(), "name", w, Unit.PERCENT, Math.round(s.name * 10_000), 0, 10_000, "firm"));
                        for (ShopBook.Line l : s.lines) {
                            out.add(num("shopprice|" + co.id() + "|" + l.item, "shopprice", w, Unit.EURO, l.price, 1, PRICE, "firm"));
                            out.add(num("shopstock|" + co.id() + "|" + l.item, "shopstock", w, Unit.PIECES, l.stock, 0, ShopBook.MAX_STOCK, "firm"));
                        }
                    }
                    PressBook.Paper p = all.press.paper(co.id());
                    if (p != null) out.add(num("paper|" + co.id(), "paper_trust", w, Unit.PERCENT, Math.round(p.trust * 10_000), 0, 10_000, "firm"));
                    if (all.capital() != null && co.type() == CompanyType.AUDITOR) out.add(num("auditor|" + co.id(), "auditor", w, Unit.PERCENT, all.capital().audits.name(co.id()), 500, 10_000, "firm"));
                    if (all.capital() != null && co.type() == CompanyType.INVESTMENT_COMPANY) out.add(num("fundtrust|" + co.id(), "fundtrust", w, Unit.PERCENT, all.capital().funds.trust(co.id()), 500, 10_000, "firm"));
                }
                for (NpcFirm f : c.npc().activeFirms()) {
                    String w = Words.firm(f);
                    out.add(num("cash|" + f.id(), "cash", w, Unit.EURO, c.ledger().balance(f.accountId()), 0, MONEY, "firm"));
                    out.add(num("firmname|" + f.id(), "name", w, Unit.PERCENT, Math.round(all.shops().npcNames.getOrDefault(f.id(), 0.5) * 10_000), 0, 10_000, "firm"));
                    out.add(num("workers|" + f.id(), "workers", w, Unit.PEOPLE, f.workers(), 1, 100_000, "firm"));
                    out.add(num("firmprice|" + f.id(), "firmprice", w, Unit.EURO, Math.max(1, f.priceCenti() / 100), 1, PRICE, "firm"));
                }
            }
            case EXCHANGE -> {
                for (Listing l : c.invest().listings.values()) if (l.price > 0) out.add(num("share|" + l.id, "share", Words.listing(c, l), Unit.EURO, Math.max(1, Math.round(l.price / 100.0)), 1, PRICE, "share"));
                // Fondy: hodnota podielu a vstupný poplatok; najprv fondy hráčov, potom mestské.
                List<sk.realms.economy.invest.Fund> funds = new ArrayList<>(c.invest().funds.values());
                funds.sort(java.util.Comparator.comparing((sk.realms.economy.invest.Fund f) -> f.companyId.isEmpty()));
                for (sk.realms.economy.invest.Fund f : funds) {
                    String w = f.companyId.isEmpty() ? Words.key("fund.city." + f.type.key())
                            : Words.text(c.companies().company(f.companyId).map(Company::name).orElse("?") + " " + (f.type.ordinal() + 1));
                    out.add(num("fundnav|" + f.id, "fundnav", w, Unit.EURO, Math.max(1, Math.round(f.nav / 10_000.0)), 1, PRICE, "share"));
                    out.add(num("fundentry|" + f.id, "fundentry", w, Unit.PERCENT, f.entryBps, 0, 10_000, "share"));
                    out.add(num("fundmanage|" + f.id, "fundmanage", w, Unit.PERCENT, f.manageBps, 0, 10_000, "share"));
                }
                var r = c.investCtx().rules();
                out.add(num("xfee|", "xfee", "", Unit.EURO, r.listingFee(), 0, PRICE, "city"));
                out.add(num("xevent|", "xevent", "", Unit.PERCENT, r.eventChanceBps(), 0, 10_000, "city"));
                out.add(num("xcrisis|", "xcrisis", "", Unit.PERCENT, r.crisisChanceBps(), 0, 10_000, "city"));
            }
            case PEOPLE -> {
                // Účty hráčov: najrýchlejšia cesta, ako dať niekomu peniaze.
                for (sk.realms.economy.core.Account a : c.ledger().accounts()) {
                    if (a.kind() == sk.realms.economy.core.AccountKind.PLAYER) out.add(num("purse|" + a.owner(), "purse", Words.text(a.name()), Unit.EURO, a.balance(), 0, MONEY, "people"));
                }
                for (HouseholdClass k : HouseholdClass.values()) {
                    String w = Words.key("npc.class." + k.key());
                    long sum = 0;
                    for (HouseholdGroup g : c.npc().groupsOf(k)) sum += Math.max(0, c.ledger().balance(g.accountId()));
                    out.add(num("money|" + k.name(), "money", w, Unit.EURO, sum, 0, MONEY, "people"));
                }
                out.add(num("basewage|", "basewage", "", Unit.EURO, c.npc().baseWageEuro(), 1, PRICE, "people"));
                out.add(num("school|", "school", "", Unit.PIECES, c.npc().school(), 0, 100, "people"));
                out.add(num("university|", "university", "", Unit.PIECES, c.npc().university(), 0, 100, "people"));
                out.add(num("invest|", "invest", "", Unit.PERCENT, c.investCtx().rules().npcInvestBps(), 0, 10_000, "people"));
            }
            case CITY -> {
                out.add(num("treasury|", "treasury", "", Unit.EURO, c.ledger().balance(c.cityTreasury()), 0, MONEY, "city"));
                out.add(num("registry|", "registry", "", Unit.EURO, Tuning.get("city.registry", c.companies().rules().registryFee()), 0, PRICE, "city"));
                if (all.capital() != null) {
                    for (InfraBook.Site x : all.capital().infra.sites) {
                        if (x.project.city != null) out.add(num("traffic|" + x.project.name(), "traffic", x.project.word(), Unit.PIECES, Math.round(x.traffic), 0, 1_000_000, "city"));
                    }
                }
                out.add(num("citypaper|", "citypaper", "", Unit.PERCENT, Math.round(all.press.city().trust * 10_000), 0, 10_000, "city"));
            }
        }
        return out;
    }

    /** Čísla, ktoré patria hráčovi s pečaťou: jeho účet, jeho firmy, banka a fondy. Pečať ich ukazuje ako prvé. */
    public static List<Num> mine(Finance.Ctx c, PowerState all, java.util.UUID player) {
        String me = player.toString();
        java.util.Set<String> firms = new java.util.HashSet<>();
        for (Company co : c.companies().all()) if (co.active() && co.ownedBy(OwnerKind.PLAYER, me)) firms.add(co.id());
        java.util.Set<String> funds = new java.util.HashSet<>();
        for (sk.realms.economy.invest.Fund f : c.invest().funds.values()) if (firms.contains(f.companyId)) funds.add(f.id);
        List<Num> out = new ArrayList<>();
        for (Num n : list(c, all, Category.PEOPLE)) if (n.id().equals("purse|" + me)) out.add(n);
        for (Num n : list(c, all, Category.FIRMS)) if (firms.contains(of(n))) out.add(n);
        for (Num n : list(c, all, Category.BANKS)) {
            NpcBank b = of(n).isEmpty() ? null : c.npc().bank(of(n));
            if (b != null && b.isPlayer() && (me.equals(b.owner()) || firms.contains(b.owner()) || firms.contains(b.id()))) out.add(n);
        }
        for (Num n : list(c, all, Category.EXCHANGE)) if (firms.contains(of(n)) || funds.contains(of(n))) out.add(n);
        return out;
    }

    /** Čie je číslo; pri cene v predajni ({@code shopprice|firma|tovar}) firma. */
    private static String of(Num n) { return n.id().split("\\|", 3)[1]; }

    private static Num num(String id, String key, String subject, Unit u, long value, long min, long max, String topic) {
        return new Num(id, "power.num." + key, subject, u, value, min, Math.max(max, value), topic);
    }

    static Category category(String id) {
        return switch (id.split("\\|", 2)[0]) {
            case "price", "stock", "demand", "fee" -> Category.MARKET;
            case "cbrate", "trust", "deposit", "reserves" -> Category.BANKS;
            case "company", "name", "firmname", "paper", "shopprice", "shopstock", "cash", "workers", "firmprice", "auditor", "fundtrust" -> Category.FIRMS;
            case "share", "xfee", "xevent", "xcrisis", "fundnav", "fundentry", "fundmanage" -> Category.EXCHANGE;
            case "money", "basewage", "school", "university", "invest", "purse" -> Category.PEOPLE;
            default -> Category.CITY;
        };
    }

    public static Num find(Finance.Ctx c, PowerState all, String id) {
        for (Num n : list(c, all, category(id))) if (n.id().equals(id)) return n;
        return null;
    }

    /** Hodnota, ktorú určuje pravidlo alebo trh, sa po pustení sama vracia; stav (peniaze, zásoba, dôvera) ostane tam, kam sa posunul. */
    static boolean returns(String id) { return id.startsWith("price|") || id.startsWith("demand|") || tuned(id) != null; }

    /** Kľúč v {@link Tuning} pre čísla z configu. */
    private static String tuned(String id) {
        String[] s = id.split("\\|", 2);
        return switch (s[0]) {
            case "fee" -> "market.fee";
            case "xfee" -> "exchange.fee";
            case "xevent" -> "exchange.event";
            case "xcrisis" -> "exchange.crisis";
            case "invest" -> "people.invest";
            case "registry" -> "city.registry";
            default -> null;
        };
    }

    static void write(Finance.Ctx c, PowerState all, String id, long v) {
        SealBook seal = all.seal;
        String[] s = id.split("\\|", 2);
        String of = s[1], tuned = tuned(id);
        if (tuned != null) {
            seal.values.put(tuned, v);
            return;
        }
        switch (s[0]) {
            case "price" -> price(c, seal, of, v);
            case "stock" -> c.economy().market().moveCityStock(of, v - c.economy().market().stockOf(of));
            case "demand" -> seal.demands.put(of, v);
            case "cbrate" -> c.economy().centralBank().setBaseRate((int) v);
            case "trust" -> c.npc().setReputation(c.npc().bank(of), (int) (v / 100));
            case "deposit" -> c.npc().setDepositRate(c.npc().bank(of), (int) v);
            case "reserves" -> money(c, c.npc().bank(of).accountId(), v);
            case "purse" -> money(c, sk.realms.economy.core.Ledger.playerAccountId(java.util.UUID.fromString(of)), v);
            case "company" -> money(c, Company.accountId(of), v);
            case "name" -> all.shops().shops.get(of).name = v / 10_000.0;
            case "firmname" -> all.shops().npcNames.put(of, v / 10_000.0);
            case "shopstock" -> {
                int cut = of.indexOf('|');
                ShopBook.Line l = all.shops().shops.get(of.substring(0, cut)).line(of.substring(cut + 1));
                if (l != null) {
                    l.stock = (int) v;
                    l.bulk = Math.min(l.bulk, l.stock);
                }
            }
            case "shopprice" -> {
                int cut = of.indexOf('|');
                ShopBook.Line l = all.shops().shops.get(of.substring(0, cut)).line(of.substring(cut + 1));
                if (l != null) l.price = v;
            }
            case "paper" -> all.press.paper(of).trust = v / 10_000.0;
            case "citypaper" -> all.press.city().trust = v / 10_000.0;
            case "cash" -> money(c, c.npc().firm(of).accountId(), v);
            case "workers" -> c.npc().setWorkers(c.npc().firm(of), (int) v);
            case "firmprice" -> c.npc().setPrice(c.npc().firm(of), v * 100);
            case "share" -> share(c.invest().listings.get(of), v * 100);
            case "fundnav" -> c.invest().funds.get(of).nav = v * 10_000;
            case "fundentry" -> c.invest().funds.get(of).entryBps = (int) v;
            case "fundmanage" -> c.invest().funds.get(of).manageBps = (int) v;
            case "money" -> people(c, HouseholdClass.valueOf(of), v);
            case "basewage" -> c.npc().setBaseWage(v);
            case "school" -> c.npc().setSchool((int) v);
            case "university" -> c.npc().setUniversity((int) v);
            case "auditor" -> all.capital().audits.names.put(of, (int) v);
            case "fundtrust" -> all.capital().funds.trust.put(of, (int) v);
            case "traffic" -> all.capital().infra.site(InfraBook.Project.valueOf(of)).traffic = v;
            case "treasury" -> money(c, c.cityTreasury(), v);
            default -> {
            }
        }
    }

    private static void money(Finance.Ctx c, String account, long v) { PowerState.operatorMoney(c, account, v - c.ledger().balance(account)); }

    private static void people(Finance.Ctx c, HouseholdClass k, long v) {
        List<HouseholdGroup> groups = c.npc().groupsOf(k);
        long have = 0, homes = 0;
        for (HouseholdGroup g : groups) {
            have += Math.max(0, c.ledger().balance(g.accountId()));
            homes += g.households();
        }
        long left = v - have;
        for (int i = 0; i < groups.size() && homes > 0; i++) {
            HouseholdGroup g = groups.get(i);
            // Pridané peniaze sa delia podľa počtu domácností, odobraté podľa toho, koľko kto má.
            long part = i == groups.size() - 1 ? left : v >= have ? (v - have) * g.households() / homes : (v - have) * Math.max(0, c.ledger().balance(g.accountId())) / Math.max(1, have);
            PowerState.operatorMoney(c, g.accountId(), part);
            left -= part;
        }
    }

    /** Cena akcie: hodnota firmy ostáva, rozdiel je nálada trhu, preto sa po pustení cena sama vracia k hodnote. */
    private static void share(Listing l, long cents) {
        l.price = cents;
        l.mood = Math.max(-0.5, Math.min(0.5, cents / (double) Math.max(1, l.value) - 1));
    }

    /** Cenu tovaru určuje zásoba; pečať posunie základ, okolo ktorého sa hýbe. */
    private static void price(Finance.Ctx c, SealBook seal, String good, long euro) {
        MarketGood g = c.marketRules().good(good);
        if (g == null) return;
        if (!seal.prices.containsKey(good)) seal.bases.put(good, g.basePrice());
        // Koľkonásobok základu dáva dnešná zásoba: pri základe 1 000 € sa zaokrúhlenie na celé eurá stratí.
        MarketGood probe = new MarketGood(good, g.category(), 100_000, g.targetStock(), g.dailyConsumption());
        double byStock = CityMarket.midAt(probe, c.economy().market().stockOf(good), c.marketRules()) / 100_000.0;
        seal.prices.put(good, euro * 100 / byStock / seal.bases.get(good));
    }

    /** Krok späť k prirodzenej hodnote; {@code true}, keď je vrátené. */
    static boolean ease(SealBook seal, String id, SealBook.Pin p) {
        String of = id.split("\\|", 2)[1], tuned = tuned(id);
        if (tuned != null) {
            long now = seal.values.getOrDefault(tuned, p.original), next = now + Math.round((p.original - now) * 0.2);
            if (next == now || Math.abs(next - p.original) * 50 <= Math.abs(p.original)) {
                seal.values.remove(tuned);
                return true;
            }
            seal.values.put(tuned, next);
            return false;
        }
        if (id.startsWith("price|")) {
            double f = seal.prices.getOrDefault(of, 1.0), next = f + (1 - f) * 0.2;
            if (Math.abs(next - 1) < 0.02) {
                seal.release(of);
                return true;
            }
            seal.prices.put(of, next);
            return false;
        }
        long now = seal.demands.getOrDefault(of, 10_000L), next = now + (10_000 - now) / 5;
        if (Math.abs(next - 10_000) < 200) {
            seal.demands.remove(of);
            return true;
        }
        seal.demands.put(of, next);
        return false;
    }

    /** Vrátenie zásahu: číslo z configu alebo trhu sa uvoľní úplne, ak to pred ním nikto neprepísal. */
    static void forget(SealBook seal, String id, long value, Num now) {
        String of = id.split("\\|", 2)[1], tuned = tuned(id);
        boolean first = seal.log.stream().filter(e -> e.number.equals(id) && !e.undone).count() <= 1;
        if (!first) return;
        if (tuned != null) seal.values.remove(tuned);
        else if (id.startsWith("price|")) seal.release(of);
        else if (id.startsWith("demand|")) seal.demands.remove(of);
    }
}

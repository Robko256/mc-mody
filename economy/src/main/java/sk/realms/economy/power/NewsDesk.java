package sk.realms.economy.power;

import java.util.List;
import java.util.Map;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomicEvent;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.PressBook.Row;
import sk.realms.economy.power.PressBook.Story;

/** Z herných dát robí správy a strany novín. Nič si nevymýšľa: každá správa má za sebou udalosť alebo číslo. */
final class NewsDesk {
    private NewsDesk() {
    }

    static void gather(PressBook book, Finance.Ctx c, PowerState all) {
        for (EconomicEvent e : c.events().since(book.lastEvent, x -> x.visibility() == EventVisibility.PUBLIC)) {
            book.lastEvent = Math.max(book.lastEvent, e.id());
            if (e.gameDay() >= c.day() - 3) story(book, c, all, e);
        }
        // Udalosť, ktorá začne zajtra: redakcia s licenciou o nej píše skôr než ostatní.
        for (MarketEvents.Event e : all.marketEvents()) {
            if (e.start() == c.day() + 1 && !all.seal.silent(e.kind(), e.start()) && book.stories.stream().noneMatch(s -> s.type.equals("event." + e.kind().key()) && s.day >= c.day() - 1)) event(book, c, e.kind(), e.start());
        }
        prices(book, c);
    }

    private static void event(PressBook book, Finance.Ctx c, MarketEvents.Kind kind, long publicDay) {
        String good = kind.goods.getFirst();
        long now = c.economy().market().mid(good, c.marketRules()) / 100;
        Story s = book.add(c.day(), "event." + kind.key(), "market", 3, "good:" + good, kind.sign, Words.item(good), Words.money(now), Words.money(before(c, good) / 100));
        s.publicDay = publicDay;
    }

    /** Cena pred tromi dňami (stotiny eura). */
    private static long before(Finance.Ctx c, String good) {
        List<CityMarket.DayStat> h = c.economy().market().history(good);
        return h.isEmpty() ? c.economy().market().mid(good, c.marketRules()) : h.get(Math.max(0, h.size() - 4)).mid();
    }

    private static void prices(PressBook book, Finance.Ctx c) {
        CityMarket market = c.economy().market();
        String best = "";
        double move = 0.12;
        for (MarketGood g : c.marketRules().goods()) {
            long was = before(c, g.id()), now = market.mid(g.id(), c.marketRules());
            if (was <= 0 || Math.abs(now - was) < 100) continue;
            double d = Math.abs(now / (double) was - 1);
            if (d <= move || book.stories.stream().anyMatch(s -> s.target.equals("good:" + g.id()) && s.day > c.day() - 4)) continue;
            best = g.id();
            move = d;
        }
        if (best.isEmpty()) return;
        long was = before(c, best), now = market.mid(best, c.marketRules());
        book.add(c.day(), now > was ? "price_up" : "price_down", "market", move > 0.35 ? 3 : 2, "good:" + best, now > was ? -1 : 1,
                Words.item(best), Words.money(was / 100), Words.money(now / 100), Words.whole(Math.round(Math.abs(now / (double) was - 1) * 10_000)));
    }

    private static void story(PressBook book, Finance.Ctx c, PowerState all, EconomicEvent e) {
        Map<String, String> d = e.data();
        long day = e.gameDay();
        String type = e.type();
        NpcFirm f = d.containsKey("firm") ? c.npc().firm(d.get("firm")) : null;
        String firm = f == null ? "" : Words.firm(f), target = f == null ? "" : "firm:" + f.id();
        NpcBank b = d.containsKey("bank") ? c.npc().bank(d.get("bank")) : null;
        String name = named(d.getOrDefault("name", ""));
        switch (type) {
            case "market_start" -> {
                MarketEvents.Kind k = MarketEvents.Kind.valueOf(d.get("kind").toUpperCase(java.util.Locale.ROOT));
                if (!all.seal.silent(k, day) && book.stories.stream().noneMatch(s -> s.type.equals("event." + k.key()) && s.day >= day - 1)) event(book, c, k, day);
            }
            case "npc_firm_founded" -> { if (f != null) book.add(day, type, "city", 1, target, 1, firm, Words.key("npc.sector." + f.sector().key())); }
            case "npc_firm_bankrupt" -> { if (f != null) book.add(day, type, "exchange", 3, target, -1, firm, Words.bank(b), Words.money(e.amount())); }
            case "npc_firm_distress" -> { if (f != null && !book.told(day, type, target)) book.add(day, type, "exchange", 2, target, -1, firm, Words.text(d.getOrDefault("laid_off", "0"))); }
            case "npc_firm_week" -> {
                if (f == null || f.lastWeekRevenue() <= 0 || Math.abs(e.amount()) * 100 / f.lastWeekRevenue() < 14) return;
                if (book.stories.stream().anyMatch(s -> s.type.startsWith("firm_") && s.day == day)) return;
                boolean up = e.amount() > 0;
                book.add(day, up ? "firm_profit" : "firm_loss", "exchange", 1, target, up ? 1 : -1, firm, Words.money(Math.abs(e.amount())),
                        Words.whole(Math.abs(e.amount()) * 10_000 / f.lastWeekRevenue()));
            }
            case "npc_bank_emergency", "npc_bank_rescued" -> { if (b != null && !book.told(day, "bank_debts", "bank:" + b.id())) book.add(day, "bank_debts", "exchange", 3, "bank:" + b.id(), -1, Words.bank(b), Words.money(e.amount())); }
            case "npc_bank_failed" -> { if (b != null) book.add(day, type, "exchange", 3, "", 0, Words.bank(b), Words.bank(c.npc().bank(d.get("heir"))), Words.money(e.amount())); }
            case "exchange_crisis", "exchange_boom" -> book.add(day, type, "exchange", 3, "", 0, Words.whole(Math.abs(e.amount())));
            case "exchange_listed", "company_sold", "holding_caught", "fund_opened" -> book.add(day, type, type.startsWith("exchange") ? "exchange" : "city", 2, "", 0, name, Words.money(e.amount()));
            case "state_founded" -> book.add(day, type, "city", 3, "", 0, name);
            case "state_constitution" -> { if (!book.told(day, type, e.subject())) book.add(day, type, "city", 2, e.subject(), 0, name); }
            // Politika z Governance: štát, človek alebo strana, podiel hlasov v %.
            case "state_election", "state_head", "state_government", "state_crisis", "state_law" -> {
                if (!book.told(day, type, e.subject())) book.add(day, type, "city", type.equals("state_law") ? 1 : 3, e.subject(), 0, name, Words.text(d.getOrDefault("who", "")), Words.whole(e.amount() * 100));
            }
            // Korupcia v štáte: kto je podozrivý, obžalovaný alebo odsúdený.
            case "state_rumour", "state_charged", "state_guilty" -> book.add(day, type, "city", type.equals("state_rumour") ? 2 : 3, "", 0, name, Words.text(d.getOrDefault("who", "")));
            // Zahraničie: {@code who} je cudzí štát (so zavináčom kľúč prekladu), spolok alebo firma.
            case "state_treaty", "state_treaty_end", "state_embargo", "state_embargo_end", "state_league", "state_nationalised",
                    "state_strike", "state_protest", "state_revolt", "state_coup", "state_calm", "state_toppled", "state_plot", "state_raid", "state_war", "state_peace", "state_threat", "state_offer", "state_province", "state_secede" -> {
                String who = d.getOrDefault("who", "");
                book.add(day, type, "city", type.equals("state_embargo") || type.equals("state_nationalised") || type.equals("state_coup") || type.equals("state_revolt") || type.equals("state_toppled") ? 3 : 2, "", 0, name, who.startsWith("@") ? Words.key("trade.city." + who.substring(1)) : who.startsWith("#") ? "k:" + who.substring(1) : Words.text(who));
            }
            // Daň štátu: {@code who} je kľúč dane, suma je nová sadzba v %.
            case "state_tax_up", "state_tax_down" -> {
                if (!book.told(day, type, e.subject())) book.add(day, type, "city", 2, e.subject(), type.endsWith("up") ? -1 : 1, name, Words.key("news.tax." + d.getOrDefault("who", "")), Words.whole(e.amount() * 100));
            }
            case "exchange_dividend" -> book.add(day, type, "exchange", 1, "", 0, name, Words.money(e.amount()));
            case "company_founded" -> { if ("PLAYER".equalsIgnoreCase(d.getOrDefault("owner_kind", "NPC"))) book.add(day, type, "city", 1, "", 0, name); }
            case "loan_default" -> book.add(day, type, "exchange", 2, "", 0, name, Words.money(e.amount()), Words.bank(b));
            case "fund_manipulation" -> book.add(day, type, "exchange", 2, "", 0, name);
            case "cb_rate" -> { if ("true".equals(d.get("changed"))) book.add(day, "rate", "city", 2, "", 0, Words.percent(e.amount()), Words.percent(num(d.get("previous")))); }
            default -> {
                // Magnáti, prevzatia a zásahy píšu do denníka rovno so slovami.
                if (type.startsWith("power_")) {
                    List<String> args = new java.util.ArrayList<>();
                    for (int i = 0; d.containsKey("a" + i); i++) args.add(d.get("a" + i));
                    book.add(day, type.substring(6), d.getOrDefault("topic", "exchange"), (int) num(d.getOrDefault("strength", "2")), d.getOrDefault("target", ""),
                            (int) num(d.getOrDefault("tone", "0")), args.toArray(new String[0]));
                }
            }
        }
    }

    private static String named(String name) { return name.startsWith("realms_economy.") ? "f:" + name + "|" : Words.text(name); }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Deň bez udalosti: titulka o práci a cenách v meste. */
    static Story quiet(PressBook book, Finance.Ctx c) {
        var h = c.npc().history();
        int work = h.isEmpty() ? 9_000 : h.getLast().employmentBps();
        return book.add(c.day(), "quiet", "city", 1, "", 0, Words.whole(work), Words.money(c.economy().market().mid("minecraft:bread", c.marketRules()) / 100));
    }

    static void pages(PressBook.Issue i, Finance.Ctx c, PowerState all) {
        CityMarket market = c.economy().market();
        for (MarketGood g : c.marketRules().goods()) {
            i.market.add(new Row(Words.item(g.id()), Words.money(market.mid(g.id(), c.marketRules()) / 100), market.changeBps(g.id(), 7, c.marketRules())));
        }
        for (Listing l : c.invest().listings.values()) {
            if (l.halted) continue;
            i.exchange.add(new Row(Words.listing(c, l), Words.money(Math.round(l.price / 100.0)), l.changeBps(7)));
        }
        i.exchange.sort(java.util.Comparator.comparingLong((Row r) -> Math.abs(r.changeBps())).reversed());
        while (i.exchange.size() > 12) i.exchange.removeLast();
        var h = c.npc().history();
        if (!h.isEmpty()) {
            i.city.add(new Row(Words.key("press.city.work"), Words.whole(h.getLast().employmentBps()), PressBook.FLAT));
        }
        i.city.add(new Row(Words.key("press.city.rate"), Words.percent(c.economy().centralBank().baseRateBps()), PressBook.FLAT));
        i.city.add(new Row(Words.key("press.city.inflation"), Words.whole(market.inflationBps(7)), PressBook.FLAT));
        i.city.add(new Row(Words.key("press.city.treasury"), Words.money(c.ledger().balance(c.cityTreasury())), PressBook.FLAT));
        i.city.add(new Row(Words.key("press.city.firms"), Words.text(Integer.toString(c.npc().activeFirms().size())), PressBook.FLAT));
        for (NpcBank b : c.npc().banks()) if (b.active()) i.city.add(new Row(Words.bank(b), Words.percent(b.depositRateBps()), PressBook.FLAT));
        i.ranking.addAll(all.standing.ranking(c, all));
    }
}

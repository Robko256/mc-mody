package sk.realms.economy.finance;

import java.util.Random;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Spoločné typy poisťovne, holdingu, úverového registra a obchodu medzi mestami (Fáza 2, míľnik 2). */
public final class Finance {
    private Finance() {
    }

    /** Dôvod odmietnutia; kľúč prekladu {@code realms_economy.finance.refusal.<name>}. */
    public enum Refusal {
        NONE, NOT_FOUND, NOT_OWNER, AMOUNT, FUNDS, COMPANY_FUNDS, GRADE, LIMIT, BANK_ROOM, AUTO_LIMIT, NO_GOODS, NO_SHARES, ALREADY,
        NOT_ALLOWED, NO_ZONE, TOO_BIG, TOO_MANY, INSURER_FULL, INSURER_FUNDS, OVERLAP, TOO_EARLY, PAY_FIRST, MANAGER, ROAD_CLOSED,
        /** Embargo: štát alebo cudzie mesto nepustí tovar cez hranicu. */
        BORDER_CLOSED,
        /** Platinovú kartu dá banka len klientovi so známkou A alebo B. */
        CARD_GRADE;

        public String translationKey() { return "realms_economy.finance.refusal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Result(Refusal refusal, long amount) {
        public static Result ok(long amount) { return new Result(Refusal.NONE, amount); }
        public static Result no(Refusal r) { return new Result(r, 0); }
        public boolean ok() { return refusal == Refusal.NONE; }
    }

    /** Všetko, čo tieto systémy čítajú a kam píšu. */
    public record Ctx(EconomyState economy, NpcEconomy npc, NpcRules npcRules, InvestMarket invest, InvestMarket.Ctx investCtx,
                      MarketRules marketRules, FinanceRules rules, Random random, long day) {
        public Ledger ledger() { return economy.ledger(); }
        public EventJournal events() { return economy.events(); }
        public CompanyRegistry companies() { return economy.companies(); }
        public long time() { return day * 24_000L; }

        /** Prevod v knihe; {@code false}, ak platiteľ nemá peniaze. Nulová suma je v poriadku. */
        public boolean pay(TxType type, String from, String to, long amount, String memo) {
            if (amount == 0) return true;
            return amount > 0 && ledger().transfer(type, from, to, amount, memo, null, day, time()).ok();
        }

        public String cityTreasury() { return CompanyRegistry.cityAccountId(npc.city()); }

        public void publicEvent(String type, String subject, long amount, java.util.Map<String, String> data) {
            events().record(day, type, EventVisibility.PUBLIC, subject, amount, data);
        }
    }

    static long ceil(long a, long b) { return (a + b - 1) / b; }
}

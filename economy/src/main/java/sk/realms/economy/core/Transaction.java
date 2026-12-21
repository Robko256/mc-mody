package sk.realms.economy.core;

import java.util.List;

/** Zapísaná (nemenná) transakcia. Všetky nohy sa zapísali naraz alebo vôbec. */
public record Transaction(long id, long gameDay, long gameTime, TxType type, List<Leg> legs, String memo, String requestId) {
    public Transaction {
        legs = List.copyOf(legs);
        memo = memo == null ? "" : memo;
        requestId = requestId == null ? "" : requestId;
    }

    /** Čistá zmena zostatku daného účtu v tejto transakcii. */
    public long netFor(String accountId) {
        long net = 0;
        for (Leg leg : legs) {
            if (leg.to().equals(accountId)) net += leg.amount();
            if (leg.from().equals(accountId)) net -= leg.amount();
        }
        return net;
    }

    public boolean touches(String accountId) {
        for (Leg leg : legs) {
            if (leg.to().equals(accountId) || leg.from().equals(accountId)) return true;
        }
        return false;
    }

    /** Hlavná protistrana pre výpis (prvý iný účet v nohách). */
    public String counterpartFor(String accountId) {
        for (Leg leg : legs) {
            if (leg.from().equals(accountId)) return leg.to();
            if (leg.to().equals(accountId)) return leg.from();
        }
        return "";
    }

    public long total() {
        long sum = 0;
        for (Leg leg : legs) sum += leg.amount();
        return sum;
    }
}

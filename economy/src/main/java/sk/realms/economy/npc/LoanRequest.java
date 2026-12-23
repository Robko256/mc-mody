package sk.realms.economy.npc;

/** Žiadosť NPC firmy o úver nad hranicou automatu banky hráča; čaká na rozhodnutie vlastníka (najviac {@code EXPIRE_DAYS}). */
public record LoanRequest(String firmId, long amount, long day) {
    public static final int EXPIRE_DAYS = 3;
}

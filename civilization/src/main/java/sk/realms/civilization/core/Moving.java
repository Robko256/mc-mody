package sk.realms.civilization.core;

import java.util.List;

/** Rozhodovanie rodiny, či sa oplatí presťahovať do iného sídla toho istého hráča. Čistý výpočet bez sveta. */
public final class Moving {
    /** O koľko bodov musí byť inde lepšie, aby sa rodina pohla. */
    public static final int INERTIA = 20;

    /** Čo sídlo dnes ponúka: voľné postele, voľné miesta, priemerná spokojnosť a mzda v % mzdy mesta. */
    public record Offer(int beds, int jobs, int mood, int wage) {
    }

    private Moving() {
    }

    /** Ako sa rodine žije doma, 0 až 100: práca 40, strecha 30, spokojnosť 30. */
    public static int here(List<Citizen> family) {
        int workers = 0, working = 0, homes = 0, mood = 0;
        for (Citizen c : family) {
            if (c.worker()) {
                workers++;
                if (c.job() != Job.NONE) working++;
            }
            if (c.home() != null) homes++;
            mood += c.mood;
        }
        return (workers == 0 ? 40 : 40 * working / workers) + 30 * homes / family.size() + 30 * mood / family.size() / 100;
    }

    /** Čo by rodina mala tam; −1 = nezmestí sa. Vyššia mzda pridá najviac 15 bodov. */
    public static int there(List<Citizen> family, Offer o, int wageHere) {
        if (o.beds < family.size()) return -1;
        int workers = (int) family.stream().filter(Citizen::worker).count();
        return (workers == 0 ? 40 : 40 * Math.min(workers, Math.max(0, o.jobs)) / workers) + 30 + 30 * o.mood / 100 + Math.max(-15, Math.min(15, (o.wage - wageHere) / 4));
    }

    /** Koľko rodín smie za deň odísť z jedného sídla. */
    public static int perDay(int people) { return 1 + people / 50; }
}

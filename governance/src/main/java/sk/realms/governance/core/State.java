package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Jeden štát. Peniaze tu nie sú: pokladnica je účet {@link #account()} v účtovnej knihe Economy. */
public final class State {
    public static final int MAX_NAME = 28, RECORDS = 200;

    /** Záznam v kronike štátu: kľúč textu a jeho údaje. */
    public record Entry(long day, String key, List<String> args) {
    }

    public UUID id = UUID.randomUUID();
    public String name = "";
    /** Hráč, ktorý štát založil, a hráč, ktorý je hlavou štátu (do prvých volieb ten istý). */
    public UUID founder = id, head = id;
    public String founderName = "", headName = "";
    public long founded;
    public int x, y, z, radius;
    /** Miesto súdu; kým sudcovský stolec nestojí, súd zasadá pri štátnom stole. */
    public @Nullable Integer courtX, courtY, courtZ;
    public Flag flag = new Flag();
    public Constitution constitution = new Constitution();
    public List<Constitution> past = new ArrayList<>();
    public List<Person> council = new ArrayList<>();
    /** Kedy sa rada naposledy obnovila (počet kresiel sa mení len pri obnove). */
    public long councilSince;
    public @Nullable Person chancellor, judge;
    /** Uchádzači o úrad kancelára a sudcu; menia sa raz za 7 dní. */
    public List<Person> chancellors = new ArrayList<>(), judges = new ArrayList<>();
    public long candidatesSince;
    public List<Motion> motions = new ArrayList<>();
    public int nextMotion = 1;
    public List<Entry> records = new ArrayList<>();
    public int population;

    public String account() { return "state:" + id; }

    /** Štvorcové územie v celej výške sveta. */
    public boolean contains(int px, int pz) { return Math.abs(px - x) <= radius && Math.abs(pz - z) <= radius; }

    public boolean overlaps(int ox, int oz, int other) { return Math.abs(ox - x) <= radius + other && Math.abs(oz - z) <= radius + other; }

    public @Nullable Motion motion(int motionId) {
        for (Motion m : motions) if (m.id == motionId) return m;
        return null;
    }

    public @Nullable Motion open(Motion.Kind kind) {
        for (Motion m : motions) if (m.kind == kind && m.status == Motion.Status.OPEN) return m;
        return null;
    }

    public void record(long day, String key, String... args) {
        records.add(new Entry(day, key, List.of(args)));
        if (records.size() > RECORDS) records.removeFirst();
    }
}

package sk.realms.elite.phantom;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.people.Look;

/** Prízrak ako dátový záznam: kto ním je, jeho tváre a kedy použil veľké klamy. Čistá logika bez Minecraftu. */
public final class Phantom {
    /** Koľko tvárí sa zmestí do siene zrkadiel. */
    public static final int FACES = 6, NAME = 24;
    /** Odevy, v ktorých môže vystupovať vymyslená postava; ukradnutá tvár si berie odev predlohy. */
    public static final String[] GARBS = {"", "trader", "scholar", "guard", "priest", "clerk", "farmer", "smith"};

    /** Začiatok odevu ukradnutej tváre obyčajného dedinčana: villager|povolanie|kraj. */
    public static final String VILLAGER = "villager|";

    public enum Refusal { NONE, ALREADY, TAKEN, EMPTY, NOT_YOURS, COOLDOWN, TOMORROW, NO_ROOM, NO_TARGET, BUSY, NO_FACE, FULL, PLAYER, CHILD, UNKNOWN }

    /** Klamy v poradí kolesa. Čísla: čakanie a trvanie v sekundách, dosah v blokoch; čakanie 0 = raz za herný deň (docs/magic/elite/phantom-1.md). */
    public enum Power {
        FACE(3, 0, 0), STEAL(10, 0, 8), DECOYS(40, 20, 0), WALL(30, 60, 8), ARMY(0, 60, 14), DEATH(0, 10, 0);

        public final int wait, lasts, reach;

        Power(int wait, int lasts, int reach) {
            this.wait = wait;
            this.lasts = lasts;
            this.reach = reach;
        }

        public boolean daily() { return wait == 0; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Čakanie po tom, čo Prízrakovi tvár niekto strhol. */
    public static final int TORN = 60;
    /** O koľko sekúnd ho skráti každý herec z jeho kultu a pod čo nikdy neklesne. */
    public static final int COVER = 10, SOONEST = 10;

    /** Jedna tvár: vymyslená postava, alebo podoba skutočného obyvateľa ({@code real} = ID jeho postavy). */
    public static final class Face {
        public int id;
        /** Meno; na začiatku „#“ znamená kľúč prekladu. */
        public String name = "";
        public int look, stage = 1;
        public String garb = "";
        public String real = "";
        /** Kto je to v očiach ľudí (vzťahy a spomienky); pri skutočnom človeku jeho vlastné ID. */
        public String person = "";

        public boolean stolen() { return !real.isEmpty(); }
    }

    private String holder = "";
    private int next = 1;
    public Power selected = Power.FACE;
    public List<Face> faces = new ArrayList<>();
    /** ID vybranej a práve nasadenej tváre; 0 = žiadna. */
    public int chosen, worn;
    /** Denný klam → deň, keď ho použil. */
    public Map<String, Long> days = new HashMap<>();
    /** Ktoré klamy už použil (bity) a či pod cudzou tvárou s niekým hovoril; kroky sprievodcu. */
    public int used;
    public boolean spoke;
    /** Koľko hercov ho kryje; nastavuje ho Religion. */
    public int actors;
    /** Koľkokrát niekto naletel. */
    public long fooled;

    public Phantom sane() {
        if (holder == null) holder = "";
        if (selected == null) selected = Power.FACE;
        if (faces == null) faces = new ArrayList<>();
        faces.removeIf(f -> f == null);
        for (Face f : faces) {
            if (f.name == null) f.name = "";
            if (f.garb == null) f.garb = "";
            if (f.real == null) f.real = "";
            if (f.person == null) f.person = "";
            next = Math.max(next, f.id + 1);
        }
        if (face(worn) == null) worn = 0;
        if (face(chosen) == null) chosen = faces.isEmpty() ? 0 : faces.getFirst().id;
        if (days == null) days = new HashMap<>();
        return this;
    }

    public @Nullable UUID id() { return holder.isEmpty() ? null : UUID.fromString(holder); }

    public boolean is(UUID who) { return who.toString().equals(holder); }

    public Refusal appoint(UUID who) {
        if (is(who)) return Refusal.ALREADY;
        if (!holder.isEmpty()) return Refusal.TAKEN;
        holder = who.toString();
        return Refusal.NONE;
    }

    public Refusal dismiss() {
        if (holder.isEmpty()) return Refusal.EMPTY;
        holder = "";
        worn = 0;
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ tváre

    public @Nullable Face face(int id) {
        for (Face f : faces) if (f.id == id) return f;
        return null;
    }

    public @Nullable Face worn() { return worn == 0 ? null : face(worn); }

    /** Pridá vymyslenú postavu; {@code null} = sieň je plná. */
    public @Nullable Face create(String name, int look, int stage, String garb) {
        if (faces.size() >= FACES) return null;
        Face f = new Face();
        f.id = next++;
        f.name = name;
        f.look = look;
        f.stage = Math.clamp(stage, 1, 3);
        f.garb = garb;
        f.person = UUID.nameUUIDFromBytes(("realms_elite:face/" + holder + "/" + f.id).getBytes(StandardCharsets.UTF_8)).toString();
        faces.add(f);
        chosen = f.id;
        return f;
    }

    /** Ukradne podobu skutočného človeka. Tú istú tvár nemá v sieni dvakrát. */
    public @Nullable Face steal(String real, String person, String name, int look, int stage, String garb) {
        for (Face f : faces) if (f.real.equals(real)) {
            f.name = name;
            f.look = look;
            f.garb = garb;
            chosen = f.id;
            return f;
        }
        Face f = create(name, look, stage, garb);
        if (f == null) return null;
        f.real = real;
        f.person = person;
        return f;
    }

    public Refusal rename(int id, String name) {
        Face f = face(id);
        if (f == null || f.stolen()) return Refusal.EMPTY;
        String n = name.strip().replaceAll("[\\p{Cntrl}§#]", "");
        if (n.isEmpty()) return Refusal.EMPTY;
        f.name = n.length() > NAME ? n.substring(0, NAME) : n;
        return Refusal.NONE;
    }

    /** Zmení podobu vymyslenej postavy. Povesť jej ostane, ľudia poznajú meno. */
    public Refusal reshape(int id, int look, int stage, String garb) {
        Face f = face(id);
        if (f == null || f.stolen()) return Refusal.EMPTY;
        if (worn == id) return Refusal.BUSY;
        if (!List.of(GARBS).contains(garb)) return Refusal.UNKNOWN;
        f.look = look & 0xFFFFF;
        f.stage = Math.clamp(stage, 1, 3);
        f.garb = garb;
        return Refusal.NONE;
    }

    public Refusal burn(int id) {
        if (face(id) == null) return Refusal.EMPTY;
        if (worn == id) return Refusal.BUSY;
        faces.removeIf(f -> f.id == id);
        if (chosen == id) chosen = faces.isEmpty() ? 0 : faces.getFirst().id;
        return Refusal.NONE;
    }

    /** Ako dlho po strhnutí tváre nemôže nasadiť ďalšiu, v sekundách. */
    public int torn() { return Math.max(SOONEST, TORN - COVER * Math.max(0, actors)); }

    /** Ďalšia tvár v poradí. */
    public @Nullable Face next() {
        if (faces.isEmpty()) return null;
        int at = faces.indexOf(face(chosen));
        Face f = faces.get((at + 1) % faces.size());
        chosen = f.id;
        return f;
    }

    /** Tá istá osoba s inou tvárou: pohlavie, pleť a vlasy z {@code seed}. */
    public static int another(long seed, boolean female) { return Look.random(new java.util.Random(seed), female); }

    // ------------------------------------------------------------------ denné klamy

    public boolean spent(Power p, long day) { return p.daily() && days.getOrDefault(p.name(), -1L) >= day; }

    public void spend(Power p, long day) { if (p.daily()) days.put(p.name(), day); }
}

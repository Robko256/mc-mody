package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Elita sveta ako dátový záznam: sedem pozícií a údaje členov. Čistá logika bez Minecraftu.
 * Prvá verzia pozná len zakladateľa (pozícia I.), ostatných šesť ostáva voľných (docs/elite/01, bod 12.54).
 */
public final class Order {
    public static final int SEATS = 7;
    /** Palica hmyz len prenáša; zakladateľ určil najviac tri kusy. */
    public static final int CANE = 3;
    public static final int MOTH = 0, BUTTERFLY = 1;
    /** Koľko druhov má mora a koľko motýľ (tools/art/elite/vox/insects.mjs). */
    public static final int SPECIES = 6;

    /** Kus v palici je jedno číslo: posledný bit mora/motýľ, zvyšok druh. Staré záznamy 0 a 1 sú prvý druh. */
    public static int piece(int kind, int species) { return (kind & 1) | Math.floorMod(species, SPECIES) << 1; }

    public static int kind(int piece) { return piece & 1; }

    public static int species(int piece) { return Math.floorMod(piece >> 1, SPECIES); }

    /** Najlepší stupeň vyšľachtenej vlastnosti (0 = divý kus). */
    public static final int BEST = 3;
    /** Vyšľachtené vlastnosti sú nad číslom druhu: sila (účinok vplyvu) a výdrž (koľko dní drží). */
    public static final int KINDS = 2 * SPECIES;

    /** Ten istý druh s danou silou a výdržou. */
    public static int bred(int piece, int strength, int stamina) { return Math.floorMod(piece, KINDS) + KINDS * (strength + (BEST + 1) * stamina); }

    public static int strength(int piece) { return Math.floorDiv(piece, KINDS) & BEST; }

    public static int stamina(int piece) { return Math.floorDiv(piece, KINDS) >> 2 & BEST; }

    /** Na koľko percent vnúti emóciu a koľko dní drží. */
    public static int power(int piece) { return 80 + 5 * strength(piece); }

    public static int days(int piece) { return 7 + 3 * stamina(piece); }

    /** Počet magických podôb zakladateľa (kabát zrušil 25. 12.). */
    public static final int LOOKS = 1;
    /** Astrálne podoby zakladateľa: počet a prvý index v client/Looks.NAMES. */
    public static final int SPIRITS = 3, SPIRIT = 6;

    /** Číslo vzhľadu (client/Looks.NAMES) pre podobu zakladateľa. */
    public static int model(boolean astral, int choice) { return (astral ? SPIRIT : 0) + choice; }

    public enum Refusal { NONE, NOT_FOUNDER, TAKEN, FULL, EMPTY, BUSY, NOT_YOURS, ALREADY }

    /** Jeden člen Elity. Hmyz v palici je záznam, nie predmet: nedá sa zduplikovať. */
    public static final class Member {
        public List<Integer> cane = new ArrayList<>();
        public boolean magic;
        public int look;
        /** Zvolená astrálna podoba; ukáže sa sama v Astráli. */
        public int spirit;
        /** Koľko hmyzu už premenil na svoj a či už niekedy niesol hmyz a premenil sa (kroky sprievodcu). */
        public int changed;
        public boolean carried, transformed;
        /** Koľkokrát pohol svetom (krok sprievodcu). */
        public int swayed;
        /** Či si už zakladateľ vyskúšal iného člena (krok sprievodcu). */
        public boolean tried;
        /** Zbierka: bit {@link #piece} za každý druh, ktorý už premenil. */
        public int seen;
        /** Odkiaľ vstúpil do Astrálu: svet a x, y, z, natočenie; null = brána ho pošle domov. */
        public String back;
        public double[] backAt;
        /** Vošiel už za niekým do Astrálu (krok sprievodcu). */
        public boolean met;
        /** Už raz nechal vyjsť noviny napísané svojím atramentom (krok sprievodcu). */
        public boolean inked;
        /** Už v Astráli bol (krok sprievodcu). */
        public boolean astral;

        /** Nesie v palici aspoň jeden kus tohto druhu? */
        public boolean has(int kind) { return cane.stream().anyMatch(p -> kind(p) == kind); }
    }

    /** Vplyv na miesto: druh hmyzu, ktorý ho nesie, a deň, keď doznie. */
    public static final class Sway {
        public int kind;
        public long until;
    }

    /** Miesto (kľúč {@code druh:meno}) → vplyv, ktorý tam práve drží. */
    public Map<String, Sway> sways = new HashMap<>();

    /** Odkiaľ prišiel človek, ktorého zakladateľ vtiahol do Astrálu (aj sám zakladateľ): kľúč je UUID hráča. */
    public static final class Origin {
        public String level;
        /** x, y, z, natočenie. */
        public double[] at;
    }

    public Map<String, Origin> origins = new HashMap<>();

    /** Dom zakladateľa vo svete ľudí; null = nestojí. */
    public Manor manor;

    public static final class Manor {
        public String level;
        /** Stred pôdorysu na úrovni trávnika a natočenie priečelia (poradie v Rotation). */
        public int x, y, z, turn;
        /** Ktorý krok stavby je na rade; po dokončení −1. */
        public int layer;
        /** Ktorý dom to je: 0 = prvý, 1 = dom na kopci. */
        public int plan;
    }
    /** Atramenty EliNews: čo majú čitatelia cítiť. {@link #PLAIN} = číslo vyjde bez zásahu. */
    public static final int PLAIN = -1, FEAR = 0, ANGER = 1, CALM = 2, JOY = 3, INKS = 4;
    /** Zvolený atrament; píše ním každé ďalšie číslo, kým ho zakladateľ nezmení. */
    public int ink = PLAIN;
    /** Posledné spracované vydanie ({@code firma#číslo}), čím bolo napísané a koľko ľudí to cíti. */
    public String issue = "";
    public int inked = PLAIN, inkedPeople;

    /** Deň ekonomiky + 1, keď sa naposledy doplnil skleník; 0 = nikdy. */
    public long greenhouseDay;
    /** Pozícia, ktorú si zakladateľ práve skúša; 0 = je sám sebou. Vlastný záznam zakladateľa medzitým nemenne čaká. */
    public int trial;
    /** Či je pri skúšaní v podobe skúšaného člena. */
    public boolean trialForm;

    /** Členovia (UUID), ktorí sa klávesom premeny vrátili do civilu; kto tu nie je, nosí podobu svojej pozície. */
    public java.util.Set<String> civil = new java.util.HashSet<>();

    /** UUID členov podľa pozície, prázdny text = voľná pozícia. */
    public List<String> seats = new ArrayList<>();
    public Map<String, Member> members = new HashMap<>();

    public Order() {
        for (int i = 0; i < SEATS; i++) seats.add("");
    }

    /** Staré alebo poškodené uloženie doplní na sedem pozícií. */
    public Order sane() {
        if (seats == null) seats = new ArrayList<>();
        while (seats.size() < SEATS) seats.add("");
        if (members == null) members = new HashMap<>();
        if (sways == null) sways = new HashMap<>();
        if (origins == null) origins = new HashMap<>();
        if (issue == null) issue = "";
        if (ink < PLAIN || ink >= INKS) ink = PLAIN;
        if (trial < 0 || trial >= SEATS) trial = 0;
        for (Member m : members.values()) {
            if (m.cane == null) m.cane = new ArrayList<>();
            // Motýle zakladateľ už nenosí, z tých, čo ostali v palici, sú mory toho istého druhu.
            m.cane.replaceAll(p -> kind(p) == BUTTERFLY ? p - 1 : p);
            m.look = Math.floorMod(m.look, LOOKS);
            m.spirit = Math.floorMod(m.spirit, SPIRITS);
        }
        return this;
    }

    public UUID founder() { return seats.get(0).isEmpty() ? null : UUID.fromString(seats.get(0)); }

    public boolean isFounder(UUID who) { return who.toString().equals(seats.get(0)); }

    /** Pozícia, za ktorú hráč práve koná: jeho vlastná, alebo tá, ktorú zakladateľ skúša; −1 = nepatrí do Elity. */
    public int role(UUID who) {
        if (isFounder(who)) return trial > 0 && seats.get(trial).isEmpty() ? trial : 0;
        return seats.indexOf(who.toString());
    }

    /** Či hráč práve koná za danú pozíciu. Zakladateľ má naraz moc len jedného člena. */
    public boolean acts(UUID who, int seat) { return seat >= 0 && role(who) == seat; }

    /** Zakladateľ začne skúšať inú pozíciu alebo sa vráti k sebe (0). Obsadená pozícia sa skúšať nedá. */
    public Refusal tryOn(UUID who, int seat) {
        if (!isFounder(who)) return Refusal.NOT_FOUNDER;
        if (seat < 0 || seat >= SEATS) return Refusal.EMPTY;
        if (seat == trial) return Refusal.ALREADY;
        if (seat > 0 && !seats.get(seat).isEmpty()) return Refusal.TAKEN;
        trial = seat;
        trialForm = seat > 0;
        return Refusal.NONE;
    }

    public Member member(UUID who) { return members.get(who.toString()); }

    /** Zakladateľ je jeden; zmeniť ho smie len operátor po uvoľnení pozície. */
    public Refusal appoint(UUID who) {
        if (isFounder(who)) return Refusal.ALREADY;
        if (!seats.get(0).isEmpty()) return Refusal.TAKEN;
        seats.set(0, who.toString());
        members.computeIfAbsent(who.toString(), k -> new Member());
        return Refusal.NONE;
    }

    /** Uvoľní pozíciu zakladateľa; jeho záznam ostáva pre prípad návratu. */
    public Refusal dismiss() {
        if (seats.get(0).isEmpty()) return Refusal.EMPTY;
        Member m = members.get(seats.get(0));
        if (m != null) m.magic = false;
        trial = 0;
        trialForm = false;
        seats.set(0, "");
        return Refusal.NONE;
    }

    /** Premenený hmyz ({@link #piece}) vojde do palice. */
    public Refusal store(UUID who, int piece) {
        if (!acts(who, 0)) return Refusal.NOT_FOUNDER;
        Member m = member(who);
        if (m.cane.size() >= CANE) return Refusal.FULL;
        m.cane.add(Math.floorMod(piece, KINDS * (BEST + 1) * (BEST + 1)));
        m.carried = true;
        return Refusal.NONE;
    }

    /** Vypustí naposledy vložený kus; vráti ho ({@link #piece}) alebo −1. */
    public int release(UUID who) {
        if (!acts(who, 0)) return -1;
        Member m = member(who);
        return m.cane.isEmpty() ? -1 : m.cane.remove(m.cane.size() - 1);
    }

    /** Najlepší kus daného druhu v palici; −1 = žiadny. */
    public int best(UUID who, int kind) {
        Member m = member(who);
        int best = -1;
        if (m != null) for (int p : m.cane) if (kind(p) == kind && (best < 0 || strength(p) + stamina(p) > strength(best) + stamina(best))) best = p;
        return best;
    }

    /** Minie z palice najlepší kus daného druhu (vyletí do sveta a nevráti sa). */
    public Refusal spend(UUID who, int kind) {
        if (!acts(who, 0)) return Refusal.NOT_FOUNDER;
        Member m = member(who);
        int at = m.cane.indexOf(best(who, kind));
        if (at < 0) return Refusal.EMPTY;
        m.cane.remove(at);
        m.swayed++;
        return Refusal.NONE;
    }

    /** Vplyv, ktorý na mieste ešte drží, alebo {@code null}; doznené záznamy zmaže. */
    public Sway sway(String place, long day) {
        Sway s = sways.get(place);
        if (s != null && s.until <= day) {
            sways.remove(place);
            return null;
        }
        return s;
    }

    public void sway(String place, int kind, long until) {
        Sway s = new Sway();
        s.kind = kind;
        s.until = until;
        sways.put(place, s);
    }

    /** Zvolí atrament pre ďalšie čísla. Nič nestojí a nikde po ňom neostane stopa. */
    public Refusal ink(int ink) {
        if (ink < PLAIN || ink >= INKS) return Refusal.EMPTY;
        this.ink = ink;
        return Refusal.NONE;
    }

    public Refusal look(UUID who, int look) {
        if (!isFounder(who)) return Refusal.NOT_FOUNDER;
        if (look < 0 || look >= LOOKS) return Refusal.EMPTY;
        member(who).look = look;
        return Refusal.NONE;
    }

    public Refusal spirit(UUID who, int spirit) {
        if (!isFounder(who)) return Refusal.NOT_FOUNDER;
        if (spirit < 0 || spirit >= SPIRITS) return Refusal.EMPTY;
        member(who).spirit = spirit;
        return Refusal.NONE;
    }

    /** Prepne podobu po skončení premeny v kŕdli. */
    public Refusal flip(UUID who) {
        if (!acts(who, 0)) return Refusal.NOT_FOUNDER;
        Member m = member(who);
        m.magic = !m.magic;
        if (m.magic) m.transformed = true;
        return Refusal.NONE;
    }
}

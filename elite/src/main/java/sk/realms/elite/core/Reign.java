package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Autorita a Esencia ako dátové záznamy: premenení ľudia (agenti) a stvorené bytosti. Čistá logika bez Minecraftu. Pravdu má
 * {@link Servant}; telo vo svete (reign/FormEntity) je len jeho podoba a predmet (ultrakuma, amok) len odkaz so správnym číslom.
 */
public final class Reign {
    /** Len ochrana výkonu servera, nie pravidlo hry (docs/elite/01, 12.38). */
    public static final int LIMIT = 40;
    /** Po strate alebo zničení ultrakumy ostáva toľko sekúnd (docs/elite/01, 12.21). */
    public static final int GRACE = 180;
    /** Prvé číslo vzhľadu agentov (client/Looks.NAMES) a vzhľad, ktorý znamená „tento hráč ťa nevidí“. */
    public static final int LOOK = 11, HIDDEN = -2, MOTH = 29;
    /** Koľko sekúnd porazený agent kľačí, kým sa pozbiera. */
    public static final int DOWN = 20;

    /** Totožnosť agenta: jedna moc, jej prestávka v sekundách, základné zdravie a sila, ako láka a ako je nebezpečná (pre ponuku). */
    public enum Power {
        HEROLD(60, 40, 6, 65, 40, true), KADIDLAR(60, 34, 4, 60, 30, true), PRACH(45, 34, 5, 45, 45, true), NAKAZA(60, 40, 5, 40, 60, true),
        FATAMORGANA(60, 34, 6, 60, 35, false), KOLOS(12, 80, 9, 70, 55, false), LOVEC(10, 46, 9, 60, 50, false), STRAZCA(150, 60, 7, 60, 25, false),
        ROJ(25, 40, 6, 55, 50, false), BURKAR(30, 44, 6, 75, 55, false), ZVONAR(40, 40, 6, 50, 40, false), PRIECHODNIK(60, 36, 6, 70, 40, false);

        public final int rest, health, damage, gain, risk;
        /** Pôsobí na ľudí aj tam, kde nikto nie je nablízku (stačia záznamy). */
        public final boolean minds;

        Power(int rest, int health, int damage, int gain, int risk, boolean minds) {
            this.rest = rest;
            this.health = health;
            this.damage = damage;
            this.gain = gain;
            this.risk = risk;
            this.minds = minds;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Šablóny stvorených bytostí: zdravie, sila a rýchlosť v % človeka. */
    public enum Form {
        HUMAN(20, 3, 100), GUARD(80, 9, 85), HOUND(36, 7, 135), RAVEN(18, 4, 150);

        public final int health, damage, speed;

        Form(int health, int damage, int speed) {
            this.health = health;
            this.damage = damage;
            this.speed = speed;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Form of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Pripravené povahy; čísla sú v poradí {@code sk.realms.economy.mind.Trait} (odvaha, ctižiadosť, čestnosť, láskavosť, tvrdohlavosť, vznetlivosť, bystrosť). */
    public enum Nature {
        LOYAL(75, 40, 80, 60, 30, 25, 60), CRUEL(85, 70, 25, 8, 70, 80, 55), KIND(50, 35, 85, 92, 35, 15, 60), SLY(45, 85, 10, 35, 55, 35, 90);

        public final int[] traits;

        Nature(int... traits) { this.traits = traits; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Nature of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Rozkaz: ži po svojom, nasleduj ma, stráž miesto, choď za cieľom, zaútoč naň, použi naň moc. */
    public enum Order {
        LIVE, FOLLOW, GUARD, GO, ATTACK, USE;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public boolean aims() { return this == GO || this == ATTACK || this == USE; }

        public static Order of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Kde je predmet, na ktorý je moc naviazaná: pri agentovi, niekde vo svete, zničený. */
    public static final int WITH = 0, LOOSE = 1, BROKEN = 2;

    public enum Refusal { NONE, NOT_FOUNDER, MAGIC, NO_INSECT, NO_PERSON, CHILD, TAKEN, REFUSED, LIMIT, GONE, RESTING, NO_TARGET, NO_POWER, BUSY, NEAR, NO_PLACE, HALTED, NO_FEATHER, NO_COCOONS, PLAYER, EMPTY, NO_EYES, NO_ITEM, NO_SLEEPERS, INSIDE }

    public static final class Servant {
        public int id;
        /** Stvorená bytosť (amok), inak premenený človek (ultrakuma). */
        public boolean being;
        /** ID človeka v adresári ľudí; bytosť má vlastné. */
        public String person = "", name = "";
        public boolean female;
        public int look, stage = 1, age = 25;
        /** Podoba bytosti ({@link Form}) a jej veľkosť v %. */
        public int form, size = 100;
        /** Totožnosť agenta a moci ako bity {@link Power}; bytosť ich môže mať viac alebo žiadnu. */
        public int identity, powers;
        public int[] rest = new int[Power.values().length];
        /** Kus hmyzu, ktorý moc nesie ({@link sk.realms.elite.core.Order#piece}). */
        public int piece;
        /** Koľko % vlastnej vôle mu ostáva; 0 = absolútna poslušnosť. */
        public int freedom;
        public int nature;
        /** Je v magickej podobe (bytosť vždy). */
        public boolean magic;
        /** Číslo platného predmetu, kde je a koľko sekúnd ostáva po jeho strate (−1 = nič neplynie). */
        public int serial = 1, anchor, left = -1;
        /** Deň, keď spojenie samo skončí (−1 = nikdy) a či sa má skončiť po splnení rozkazu. */
        public long until = -1;
        public boolean once;
        public int order;
        /** Cieľ rozkazu: ID človeka alebo hráča, alebo entity, a jeho meno. */
        public String target = "", targetName = "";
        /** Kde je teraz a kde stráži. */
        public String level = "minecraft:overworld";
        public double x, y, z, px, py, pz;
        public int health = 100;
        /** Sekundy, kým porazený vstane. */
        public int down;
        /** Zakladateľ je práve v jeho tele. */
        public boolean driven;
        /** Komu zakladateľ zveril velenie (UUID hráča), prázdne = nikomu. */
        public String deputy = "", deputyName = "";
        /** O koľko % narástol Kolos alebo amok. */
        public int grown;
        /** Amok: 1 + poradie v {@link Senti}, 0 = iná bytosť alebo agent. */
        public int senti;
        /** Miesto, na ktoré pôsobí ({@code druh:meno}); prázdne = len okolie. */
        public String place = "";
        /** Žije s údelom, inak splní rozkaz a čaká. */
        public boolean purpose;
        /** Našla sa jeho slabina: stojí, kým ho zakladateľ nezobudí. */
        public boolean halted;
        /** Koľko % údelu má splneného a posledný spracovaný deň alebo hodina. */
        public int progress;
        public long clock = -1, hour = -1;
        /** Vnútorný stav: dni, stupeň, počet výhier alebo sekundy zúrivosti podľa druhu amoku. */
        public int count;
        /** Koho držali sentimonštrá starých svetov (ID človeka); nové amoky majú {@link #notes}. */
        public List<String> held = new ArrayList<>();
        /** Ľudia, ktorých sa jeho moc týka, a tí, ktorých drží. */
        public List<Note> notes = new ArrayList<>();
        /** Meno alebo číslo, na ktoré sa práve sústredí: koho podobu má, komu patrí dom, ktorú firmu ničí. */
        public String told = "", toldName = "";
        /** Kto ho zastavil (UUID a meno); keď ho Argos stvorí znova, ide najprv po ňom. */
        public String foe = "", foeName = "";
        /** Vzniklo z vytrhnutého pierka, neberie teda pierko pávovi. */
        public boolean loan;
        /** Budova alebo miesto, na ktoré ukázal zakladateľ. */
        public int[] spot;
        /** Číslo agenta, ktorého amok sprevádza (mora a pierko na tom istom človeku). */
        public int escort;

        public Note note(String id) {
            for (Note n : notes) if (n.id.equals(id)) return n;
            return null;
        }

        /** Zapíše človeka alebo hráča; keď ho už má, vráti jeho záznam. */
        public Note mark(String id, String name) {
            Note n = note(id);
            if (n == null) {
                n = new Note();
                n.id = id;
                notes.add(n);
            }
            n.name = name;
            return n;
        }

        /** Koľko ľudí a hráčov práve drží. */
        public int holds() {
            int n = 0;
            for (Note x : notes) if (x.held) n++;
            return n;
        }

        public Power power() { return Power.of(identity); }
        public Form body() { return Form.of(form); }
        public Order command() { return Order.of(order); }
        public boolean has(Power p) { return (powers >> p.ordinal() & 1) != 0; }
        public UUID uuid() { return UUID.fromString(person); }
        /** Zosilnenie podľa vyšľachtenej sily hmyzu v %. */
        public int boost() { return 100 + 12 * sk.realms.elite.core.Order.strength(piece); }
        public Senti monster() { return senti == 0 ? null : Senti.of(senti - 1); }
        public boolean is(Senti k) { return senti == k.ordinal() + 1; }
        public int maxHealth() { return (senti > 0 ? monster().health : being ? body().health * size / 100 : power().health) * boost() / 100; }
        public int damage() { return Math.max(1, (senti > 0 ? monster().damage : being ? body().damage * size / 100 : power().damage) * boost() / 100); }
        /** Druh predmetu a jeho platnosť. */
        public boolean valid(int serial) { return anchor == LOOSE && serial == this.serial; }

        /** Prvá moc, ktorá je pripravená; −1 = žiadna. */
        public int ready() {
            for (Power p : Power.values()) if (has(p) && rest[p.ordinal()] <= 0) return p.ordinal();
            return -1;
        }

        /** Predmet padol alebo ho niekto vzal; vráti jeho nové číslo. */
        public int drop() {
            anchor = LOOSE;
            serial++;
            if (!being && left < 0) left = GRACE;
            return serial;
        }

        /** Predmet je späť pri ňom, odpočet prestal. */
        public void regain() {
            anchor = WITH;
            left = -1;
        }

        /** Predmet zničený. Bytosť zaniká hneď, agentovi beží odpočet; amok žije ďalej, len mu už nikto iný nevelí. */
        public void shatter() {
            anchor = BROKEN;
            left = senti > 0 ? -1 : being ? 0 : left < 0 ? GRACE : left;
        }

        /** Uplynula sekunda; {@code true} = spojenie sa končí. */
        public boolean second() {
            for (int i = 0; i < rest.length; i++) if (rest[i] > 0) rest[i]--;
            if (down > 0) down--;
            if (left > 0) left--;
            return left == 0;
        }
    }

    /** Človek alebo hráč v moci amoka: miesto sochy či podoby a číslo, ktorého význam určuje druh (šialenstvo, dni, výhry). */
    public static final class Note {
        public String id = "", name = "";
        /** Zo sveta je preč a drží ho amok; {@code player} = je to skutočný hráč. */
        public boolean held, player;
        public int n;
        public double x, y, z;
        public String level = "";
    }

    /** Skutočný hráč na mesiaci alebo v bruchu a miesto, odkiaľ prišiel. */
    public static final class Captive {
        public String player = "", level = "";
        public int servant;
        public double x, y, z;
        public float yaw;
        /** Prišiel z vlastnej vôle (Argos). */
        public boolean guest;
        public long since;
    }

    /** Nákaza: emócia, ktorá sa šíri z človeka na človeka. */
    public static final class Plague {
        public int emotion, days;
        public List<String> carriers = new ArrayList<>();
    }

    /** Spôsob, akým je Argos mimo svojho tela: astrálna projekcia, let akumou, pohľad cudzími očami, vedenie cudzieho tela. */
    public static final int PROJECT = 0, FLY = 1, WATCH = 2, STEER = 3;

    /** Argos mimo svojho tela. */
    public static final class Away {
        public int mode;
        public int servant;
        /** Človek so spiacou morou, cez ktorého sa pozerá (namiesto služobníka). */
        public String person = "";
        /** Letí ultrakumou: nesie dva city a prejde každou vôľou. */
        public boolean ultra;
        /** Herný režim, ktorý mal pred odchodom. */
        public int game = -1;
        /** Kto projekciu vidí: 0 nikto z hráčov, 1 Elita, 2 všetci. */
        public int seen;
        public String level = "";
        public double x, y, z;
        public float yaw, health;
        /** Telo, ktoré ostalo na mieste. */
        public String husk = "";
    }

    public int next = 1;
    public List<Servant> servants = new ArrayList<>();
    public List<Plague> plagues = new ArrayList<>();
    public Away away;
    public List<Captive> captives = new ArrayList<>();
    /** Svet už pozná sedemnásť amokov; staré sentimonštrá sa pri prvom spustení prepustia. */
    public boolean amoks;
    /** Deň, keď sa naposledy šírila nákaza. */
    public long day;
    /** Pávy, mory a moci kolesa. */
    public Flock flock = new Flock().sane();
    /** Kroky sprievodcu. */
    public boolean offered, ordered, driven, created, stepped, projected, flown, glided;

    /** Staré alebo poškodené uloženie. */
    public Reign sane() {
        if (servants == null) servants = new ArrayList<>();
        if (plagues == null) plagues = new ArrayList<>();
        if (flock == null) flock = new Flock();
        if (captives == null) captives = new ArrayList<>();
        flock.sane();
        for (Servant s : servants) {
            if (s.held == null) s.held = new ArrayList<>();
            if (s.notes == null) s.notes = new ArrayList<>();
            if (s.told == null) s.told = "";
            if (s.toldName == null) s.toldName = "";
        }
        for (Servant s : servants) if (s.rest == null || s.rest.length != Power.values().length) s.rest = java.util.Arrays.copyOf(s.rest == null ? new int[0] : s.rest, Power.values().length);
        return this;
    }

    public Servant servant(int id) {
        for (Servant s : servants) if (s.id == id) return s;
        return null;
    }

    public Servant of(UUID person) {
        String key = person.toString();
        for (Servant s : servants) if (s.person.equals(key)) return s;
        return null;
    }

    /** Amoky, ktoré držia pierko pávovi. */
    public int living() {
        int n = 0;
        for (Servant s : servants) if (s.senti > 0 && !s.loan) n++;
        return n;
    }

    public int feathers() { return flock.feathers(living()); }

    /** Živý amok tohto druhu; naraz je z každého jeden. */
    public Servant of(Senti k) {
        for (Servant s : servants) if (s.is(k)) return s;
        return null;
    }

    public Captive captive(UUID player) {
        String key = player.toString();
        for (Captive c : captives) if (c.player.equals(key)) return c;
        return null;
    }

    public Servant add(Servant s) {
        s.id = next++;
        servants.add(s);
        return s;
    }
}

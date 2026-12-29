package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * Obyvateľ ako dátový záznam (jediný zdroj pravdy). Entita vo svete je len jeho telo – ak zanikne, záznam
 * ostáva a telo sa obnoví pri radnici. Nikdy nevzniknú dve telá ani dvaja obyvatelia z jedného záznamu.
 */
public final class Citizen {
    /** 1 herný deň (24 000 tickov) = pol roka, teda 1 h hrania = 1,5 roka (návrh z docs/civilization/05). */
    public static final long TICKS_PER_YEAR = 48_000L;

    public static final Codec<Citizen> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(c -> c.id),
            UUIDUtil.CODEC.fieldOf("settlement").forGetter(c -> c.settlement),
            Codec.STRING.fieldOf("first_name").forGetter(c -> c.firstName),
            Codec.STRING.fieldOf("last_name").forGetter(c -> c.lastName),
            Codec.BOOL.fieldOf("female").forGetter(c -> c.female),
            Codec.INT.fieldOf("skin").forGetter(c -> c.skin),
            Codec.INT.fieldOf("age_at_join").forGetter(c -> c.ageAtJoin),
            Codec.LONG.fieldOf("joined_tick").forGetter(c -> c.joinedTick),
            Codec.STRING.xmap(s -> Role.valueOf(s), Role::name).fieldOf("role").forGetter(c -> c.role),
            BlockPos.CODEC.optionalFieldOf("home").forGetter(c -> Optional.ofNullable(c.home)),
            UUIDUtil.CODEC.optionalFieldOf("body").forGetter(c -> Optional.ofNullable(c.body)),
            Codec.BOOL.optionalFieldOf("hungry", false).forGetter(c -> c.hungry),
            Codec.STRING.xmap(Job::of, Job::name).optionalFieldOf("job", Job.NONE).forGetter(c -> c.job),
            Labor.CODEC.optionalFieldOf("labor").forGetter(c -> Optional.of(new Labor(Optional.ofNullable(c.work), c.chosen, c.hungryDays, c.cheer, Map.copyOf(c.skills), c.tool, c.away, c.species))),
            Kin.CODEC.optionalFieldOf("kin").forGetter(c -> Optional.of(new Kin(Optional.ofNullable(c.partner), List.copyOf(c.parents), c.lastBirth, c.mood, c.health, c.sick, c.schooling, c.grief, c.gloom, c.purse, List.copyOf(c.godparents)))),
            Habits.Habit.CODEC.optionalFieldOf("habit").forGetter(c -> c.habit.empty() ? Optional.empty() : Optional.of(c.habit))
    ).apply(i, (id, settlement, first, last, female, skin, age, joined, role, home, body, hungry, job, labor, kin, habit) -> {
        Citizen c = new Citizen(id, settlement, first, last, female, skin, age, joined, role);
        c.home = home.orElse(null);
        habit.ifPresent(h -> c.habit = h);
        c.body = body.orElse(null);
        c.hungry = hungry;
        c.job = job;
        labor.ifPresent(l -> {
            c.work = l.work.orElse(null);
            c.chosen = l.chosen;
            c.hungryDays = l.hungryDays;
            c.cheer = l.cheer;
            c.skills.putAll(l.skills);
            c.tool = l.tool;
            c.away = l.away;
            c.species = l.species;
        });
        kin.ifPresent(k -> {
            c.partner = k.partner.orElse(null);
            c.parents.addAll(k.parents);
            c.lastBirth = k.lastBirth;
            c.mood = k.mood;
            c.health = k.health;
            c.sick = k.sick;
            c.schooling = k.schooling;
            c.grief = k.grief;
            c.gloom = k.gloom;
            c.purse = k.purse;
            c.godparents.addAll(k.godparents);
        });
        return c;
    }));

    /** Údaje od míľnika C4 (rodina, zdravie, spokojnosť, škola). */
    private record Kin(Optional<UUID> partner, List<UUID> parents, long lastBirth, int mood, int health, int sick, int schooling, int grief, int gloom, long purse, List<UUID> godparents) {
        static final Codec<Kin> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.optionalFieldOf("partner").forGetter(Kin::partner),
                UUIDUtil.CODEC.listOf().optionalFieldOf("parents", List.of()).forGetter(Kin::parents),
                Codec.LONG.optionalFieldOf("last_birth", -1000L).forGetter(Kin::lastBirth),
                Codec.INT.optionalFieldOf("mood", 50).forGetter(Kin::mood),
                Codec.INT.optionalFieldOf("health", 80).forGetter(Kin::health),
                Codec.INT.optionalFieldOf("sick", 0).forGetter(Kin::sick),
                Codec.INT.optionalFieldOf("schooling", 0).forGetter(Kin::schooling),
                Codec.INT.optionalFieldOf("grief", 0).forGetter(Kin::grief),
                Codec.INT.optionalFieldOf("gloom", 0).forGetter(Kin::gloom),
                Codec.LONG.optionalFieldOf("purse", 0L).forGetter(Kin::purse),
                UUIDUtil.CODEC.listOf().optionalFieldOf("godparents", List.of()).forGetter(Kin::godparents)).apply(i, Kin::new));
    }

    /** Údaje od míľnika C3 (práca, hlad, zručnosti). */
    private record Labor(Optional<UUID> work, boolean chosen, int hungryDays, boolean cheer, Map<Job, Integer> skills, int tool, boolean away, String species) {
        static final Codec<Labor> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.optionalFieldOf("work").forGetter(Labor::work),
                Codec.BOOL.optionalFieldOf("chosen", false).forGetter(Labor::chosen),
                Codec.INT.optionalFieldOf("hungry_days", 0).forGetter(Labor::hungryDays),
                Codec.BOOL.optionalFieldOf("cheer", false).forGetter(Labor::cheer),
                Codec.unboundedMap(Codec.STRING.xmap(Job::of, Job::name), Codec.INT).optionalFieldOf("skills", Map.of()).forGetter(Labor::skills),
                Codec.INT.optionalFieldOf("tool", 0).forGetter(Labor::tool),
                Codec.BOOL.optionalFieldOf("away", false).forGetter(Labor::away),
                Codec.STRING.optionalFieldOf("species", "").forGetter(Labor::species)).apply(i, Labor::new));
    }

    private final UUID id;
    private UUID settlement;
    private final String firstName;
    private String lastName;
    private final boolean female;
    private final int skin;
    private final int ageAtJoin;
    private final long joinedTick;
    private Role role;
    private BlockPos home;
    /** UUID entity, ktorá je telom obyvateľa; {@code null} = telo treba vytvoriť. */
    private UUID body;
    private boolean hungry;
    private Job job = Job.NONE;
    /** Stavba, na ktorej dnes robí (neukladá sa, čaty sa skladajú každú sekundu). */
    public transient UUID site;
    /** Stavba, v ktorej býva (neukladá sa, určí sa pri prideľovaní postelí). */
    public transient UUID homeSite;
    /** Odpracoval dnes aspoň niečo? (neukladá sa) */
    public transient boolean worked;
    /** Dostal dnes večer v krčme nápoj? (neukladá sa) */
    public transient boolean drank;
    /** Pracovisko, kde je zamestnaný. */
    private UUID work;
    /** Prácu určil hráč: automatické rozdeľovanie ju nemení. */
    private boolean chosen;
    private int hungryDays;
    /** Včera večer si v krčme vypil: dnes sa mu robí lepšie. */
    private boolean cheer;
    private final Map<Job, Integer> skills = new EnumMap<>(Job.class);

    /** Koľko dní práce ešte vydrží jeho železný nástroj. */
    public int tool;
    public static final int TOOL_DAYS = 20;

    public UUID partner;
    /** Rodičia (vlastní alebo adoptívni), najviac dvaja; môžu už nežiť. */
    public final List<UUID> parents = new ArrayList<>();
    /** Deň, keď pribudlo posledné dieťa. */
    public long lastBirth = -1000;
    /** Spokojnosť a zdravie v percentách. */
    public int mood = 50, health = 80;
    /** Koľko dní ešte bude chorý. */
    public int sick;
    /** Návyk na látky a jeho liečba. */
    public Habits.Habit habit = new Habits.Habit();
    /** Leží: je chorý alebo na odvykačke. */
    public boolean laid() { return sick > 0 || habit.detox > 0; }
    /** Je na výprave: nepracuje, neje zo skladu a nemá vo svete postavu. */
    public boolean away;
    /** Druh bytosti z modu World ({@link Species}); prázdne = človek. */
    public String species = "";
    /** Vzdelanie zo školy v percentách. */
    public int schooling;
    /** Koľko dní ešte smúti a koľko dní po sebe je veľmi nespokojný. */
    public int grief, gloom;
    /** Podiel obyvateľa na spoločnom účte ľudí osady v knihe Economy (€); mení ho len {@link Purses}. */
    long purse;
    /** Krstní rodičia: ujmú sa dieťaťa prví. */
    public final List<UUID> godparents = new java.util.ArrayList<>();
    public long purse() { return purse; }
    /** Koľko percent dnešnej mzdy dostal; −1 = mzda sa ho netýka (neukladá sa). */
    public transient int paid = -1;
    /** Nemal na nájom alebo jedlo; kúpil si niečo na trhu; býva vo vlastnom (neukladá sa). */
    public transient boolean poor, treated, ownHome;
    /** Býva v schátranom dome; pocit bezpečia: 1 = stráže a hradby, −1 = väčšia osada bez stráží. */
    public transient boolean shabby;
    public transient int safe;
    /** Dnes ho obslúžil kostol a úrad; dôvody spokojnosti od ďalších modov (neukladá sa). */
    public transient boolean blessed, attended;
    /** Včera bol v teplých kúpeľoch; pamätá si nedávne hry; má lístok na dnešné (neukladá sa). */
    public transient boolean bathed, amused, ticket;
    public transient List<Mood> extra = List.of();
    /** O koľko % menia výkon jeho emócie (neukladá sa, počíta {@code MindLink}). */
    public transient int drive;
    /** Vonku je vojna gangov alebo priveľa závislých (neukladá sa). */
    public transient boolean streets;
    /** Dnešné dôvody spokojnosti (neukladá sa). */
    public transient List<Mood> why = List.of();
    /** Vek naposledy spočítaný osadou (neukladá sa). */
    public transient int years;
    /** Lôžko v ošetrovni, kým je chorý (neukladá sa). */
    public transient BlockPos careBed;

    /** Kde dnes spí alebo leží. */
    public BlockPos bed() { return laid() && careBed != null ? careBed : home; }

    public Citizen(UUID id, UUID settlement, String firstName, String lastName, boolean female, int skin,
                   int ageAtJoin, long joinedTick, Role role) {
        this.id = id;
        this.settlement = settlement;
        this.firstName = firstName;
        this.lastName = lastName;
        this.female = female;
        this.skin = skin;
        this.ageAtJoin = ageAtJoin;
        this.years = ageAtJoin;
        this.joinedTick = joinedTick;
        this.role = role;
    }

    public UUID id() { return id; }
    public UUID settlement() { return settlement; }
    /** Mení len {@link CivilizationState#moveCitizen}, aby bol človek vždy v jednom zozname. */
    void setSettlement(UUID settlement) { this.settlement = settlement; }
    public String firstName() { return firstName; }
    public String lastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String fullName() { return firstName + " " + lastName; }
    public boolean female() { return female; }
    public int skin() { return skin; }
    public Role role() { return role; }
    public void setRole(Role role) { this.role = role; }
    public long joinedTick() { return joinedTick; }
    public BlockPos home() { return home; }
    public void setHome(BlockPos home) { this.home = home == null ? null : home.immutable(); }
    public UUID body() { return body; }
    public void setBody(UUID body) { this.body = body; }
    public boolean hungry() { return hungry; }
    public void setHungry(boolean hungry) { this.hungry = hungry; }
    public Job job() { return job; }
    public void setJob(Job job) {
        // Nástroj patrí k remeslu: pri zmene práce ostáva opotrebovaný na starom mieste.
        if (job != this.job && (job == null || job.tool() != this.job.tool())) tool = 0;
        this.job = job == null ? Job.NONE : job;
        if (!this.job.workplace()) work = null;
    }
    public UUID work() { return work; }
    public void setWork(UUID work) { this.work = work; }
    public boolean chosen() { return chosen; }
    public void setChosen(boolean chosen) { this.chosen = chosen; }
    public int hungryDays() { return hungryDays; }
    public void setHungryDays(int days) { this.hungryDays = days; }
    public boolean cheer() { return cheer; }
    public void setCheer(boolean cheer) { this.cheer = cheer; }

    /** Zručnosť v povolaní v percentách. */
    public int skill(Job j) { return skills.getOrDefault(j, 0); }
    public void setSkill(Job j, int percent) { skills.put(j, Math.max(0, Math.min(100, percent))); }

    /** Deň praxe: začiatočník sa učí rýchlo, majster už pomaly. */
    public void practice() {
        if (job.workplace()) setSkill(job, skill(job) + Math.max(1, (100 - skill(job)) / 20));
    }

    /** Výkon v práci v percentách: 75 % bez praxe až 125 % majster, hladný polovica, po večeri v krčme o desatinu viac. */
    public int output() {
        if (laid() || away) return 0;
        int p = 75 + skill(job) / 2;
        if (cheer) p = p * 110 / 100;
        if (tool > 0 && job.tool() != null) p = p * 120 / 100;
        if (!species.isEmpty()) p = p * Species.of(species).talent(job) / 100;
        if (elder()) p = p * 70 / 100;
        // Spokojný človek urobí o desatinu viac, nespokojný o desatinu menej.
        p = p * (90 + mood / 5) / 100;
        p = p * (100 + drive) / 100;
        // Od 30 % návyku vynecháva, pri 100 % spraví polovicu.
        if (habit.level >= Habits.OPEN) p = p * (100 - habit.level / 2) / 100;
        return hungry ? p / 2 : p;
    }

    public static final int SCHOOL_AGE = 6, ADULT = 16, ELDER = 62;

    public boolean child() { return years < ADULT; }
    public boolean pupil() { return years >= SCHOOL_AGE && years < ADULT; }
    public boolean elder() { return bodyAge() >= ELDER; }
    /** Vek tela v ľudskej mierke: dlhoveký druh starne pomalšie, detstvo majú všetci rovnako dlhé. */
    public int bodyAge() { return species.isEmpty() || years <= ADULT ? years : ADULT + (years - ADULT) * 100 / Species.of(species).life(); }
    /** Môže dostať prácu? Seniora radnica do práce neposiela, môže ho však vybrať hráč. */
    public boolean worker() { return !child() && !laid() && !away && (!elder() || chosen); }

    /** Prepočíta vek; volá sa pred každým rozhodovaním osady. */
    public int grow(long gameTime) { return years = age(gameTime); }

    /** Vek v rokoch podľa času osád (odohraný čas a prespané noci). */
    public int age(long gameTime) {
        return ageAtJoin + (int) (Math.max(0, gameTime - joinedTick) / TICKS_PER_YEAR);
    }
}

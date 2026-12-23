package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
            Codec.STRING.xmap(Job::valueOf, Job::name).optionalFieldOf("job", Job.NONE).forGetter(c -> c.job)
    ).apply(i, (id, settlement, first, last, female, skin, age, joined, role, home, body, hungry, job) -> {
        Citizen c = new Citizen(id, settlement, first, last, female, skin, age, joined, role);
        c.home = home.orElse(null);
        c.body = body.orElse(null);
        c.hungry = hungry;
        c.job = job;
        return c;
    }));

    private final UUID id;
    private final UUID settlement;
    private final String firstName;
    private final String lastName;
    private final boolean female;
    private final int skin;
    private final int ageAtJoin;
    private final long joinedTick;
    private final Role role;
    private BlockPos home;
    /** UUID entity, ktorá je telom obyvateľa; {@code null} = telo treba vytvoriť. */
    private UUID body;
    private boolean hungry;
    private Job job = Job.NONE;
    /** Stavba, na ktorej dnes robí (neukladá sa, čaty sa skladajú každú sekundu). */
    public transient UUID site;

    public Citizen(UUID id, UUID settlement, String firstName, String lastName, boolean female, int skin,
                   int ageAtJoin, long joinedTick, Role role) {
        this.id = id;
        this.settlement = settlement;
        this.firstName = firstName;
        this.lastName = lastName;
        this.female = female;
        this.skin = skin;
        this.ageAtJoin = ageAtJoin;
        this.joinedTick = joinedTick;
        this.role = role;
    }

    public UUID id() { return id; }
    public UUID settlement() { return settlement; }
    public String firstName() { return firstName; }
    public String lastName() { return lastName; }
    public String fullName() { return firstName + " " + lastName; }
    public boolean female() { return female; }
    public int skin() { return skin; }
    public Role role() { return role; }
    public long joinedTick() { return joinedTick; }
    public BlockPos home() { return home; }
    public void setHome(BlockPos home) { this.home = home == null ? null : home.immutable(); }
    public UUID body() { return body; }
    public void setBody(UUID body) { this.body = body; }
    public boolean hungry() { return hungry; }
    public void setHungry(boolean hungry) { this.hungry = hungry; }
    public Job job() { return job; }
    public void setJob(Job job) { this.job = job == null ? Job.NONE : job; }

    /** Vek v rokoch podľa odohraného času sveta (spánok ani /time ho neposúvajú). */
    public int age(long gameTime) {
        return ageAtJoin + (int) (Math.max(0, gameTime - joinedTick) / TICKS_PER_YEAR);
    }
}

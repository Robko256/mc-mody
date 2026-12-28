package sk.realms.economy.content;

import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Harm;
import sk.realms.economy.people.Life;
import sk.realms.economy.people.Look;
import sk.realms.economy.people.Person;
import sk.realms.economy.world.EconomyService;

/**
 * Zamestnanec budovy (úradník, predavač, stavbár poisťovne). Správa sa ako dedinčan bez vôle, vyzerá ako človek REALMS. Pri prepážke starne
 * a po šesťdesiatke ho vystrieda mladší, iný človek; miesto ostáva to isté.
 */
public class StaffPerson extends Villager implements Person {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(StaffPerson.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(StaffPerson.class, EntityDataSerializers.INT);

    public StaffPerson(EntityType<? extends Villager> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, -1);
        b.define(AGE, -1);
    }

    private static int first(UUID id) { return 20 + Look.roll(Person.lookOf(id), 8, 40); }

    @Override
    public void tick() {
        super.tick();
        // Zamestnanci zo starších svetov majú ešte značku nezraniteľnosti.
        if (tickCount == 1 && isInvulnerable() && entityTags().contains(sk.realms.economy.world.VenueSite.TAG)) setInvulnerable(false);
        if (tickCount % 40 != 1 || !(level() instanceof ServerLevel level)) return;
        UUID id = getUUID();
        Life.Turn t = Life.turn(id.getLeastSignificantBits(), first(id), 20, 60, 8, EconomyService.day(level.getServer()) / Life.DAYS_PER_YEAR);
        entityData.set(LOOK, Person.lookOf(Life.heir(id, t.generation())));
        entityData.set(AGE, t.age());
    }

    /** Zraní ho len ten, kto to chcel; na druhý deň stojí pri pulte náhrada. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Harm.meant(source)) && super.hurtServer(level, source, damage); }

    @Override
    public int look() {
        int look = entityData.get(LOOK);
        return look < 0 ? Person.lookOf(getUUID()) : look;
    }

    @Override
    public int age() {
        int age = entityData.get(AGE);
        return age < 0 ? first(getUUID()) : age;
    }

    /** Len klient: posledné gesto a vek bytosti, keď sa začalo. */
    private @Nullable Gesture gesture;
    private int gestureAt;

    @Override
    public void handleEntityEvent(byte id) {
        Gesture g = Gesture.of(id);
        if (g == null) {
            super.handleEntityEvent(id);
            return;
        }
        gesture = g;
        gestureAt = tickCount;
    }

    @Override public @Nullable Gesture gesture() { return gesture; }
    @Override public int gestureAt() { return gestureAt; }
    @Override public boolean isPushable() { return false; }

    @Override public String garb() { return getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).filter(s -> !s.equals("none")).orElse(""); }
}

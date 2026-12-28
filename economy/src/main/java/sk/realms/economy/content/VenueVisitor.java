package sk.realms.economy.content;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import sk.realms.economy.mind.Harm;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.people.Life;
import sk.realms.economy.people.Look;
import sk.realms.economy.people.Person;

/**
 * Návštevník budovy podniku. Vedie ho {@link sk.realms.economy.world.VenueLife}; neukladá sa. Telo je podoba konkrétneho človeka z adresára
 * ({@link Folk}): vzhľad, pohlavie aj vek má vždy podľa jeho záznamu, aby sedeli s tým, čo ukáže okno.
 */
public class VenueVisitor extends Villager implements Person {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(VenueVisitor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SEATED = SynchedEntityData.defineId(VenueVisitor.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(VenueVisitor.class, EntityDataSerializers.INT);

    /** Kto to je ({@link sk.realms.economy.mind.Townsfolk}); len na serveri. */
    public java.util.@Nullable UUID person;
    private final sk.realms.economy.mind.Reactions.Seen seen = new sk.realms.economy.mind.Reactions.Seen();
    /** Koho telo práve ukazuje. */
    private java.util.@Nullable UUID shown;

    public VenueVisitor(EntityType<? extends Villager> type, Level level) { super(type, level); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, -1);
        b.define(AGE, -1);
        b.define(SEATED, false);
    }

    /** Telo podľa záznamu človeka; volá sa sama pri zmene osoby a potom každé dve sekundy, lebo ľudia starnú. */
    private void refresh() {
        if (person == null || !(level() instanceof ServerLevel level)) return;
        Folk.Face f = Folk.face(level.getServer(), person);
        shown = person;
        if (f == null) return;
        entityData.set(LOOK, f.look());
        entityData.set(AGE, f.age());
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null && scale.getBaseValue() != Life.growth(f.age())) {
            scale.setBaseValue(Life.growth(f.age()));
            refreshDimensions();
        }
    }

    @Override
    public void tick() {
        if (!level().isClientSide() && (tickCount % 40 == 0 || !java.util.Objects.equals(person, shown))) refresh();
        if (person != null && !seated() && level() instanceof ServerLevel sl && tickCount % 20 == 7) sk.realms.economy.mind.Reactions.look(sl, this, person, seen);
        super.tick();
    }

    @Override
    public int look() {
        if (!java.util.Objects.equals(person, shown)) refresh();
        int look = entityData.get(LOOK);
        return look < 0 ? Person.lookOf(getUUID()) : look;
    }

    @Override
    public int age() {
        if (!java.util.Objects.equals(person, shown)) refresh();
        int age = entityData.get(AGE);
        return age < 0 ? 18 + Look.roll(look(), 8, 60) : age;
    }

    /** Hosť podniku: zraní ho len ten, kto to chcel ({@link Harm}), nie pád ani zver. */
    public boolean sheltered;
    /** Magnát sa po porážke na druhý deň vráti; z mesta nezmizne. */
    public boolean returns;

    /** Deťom sa neublíži nikdy. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (person == null || sheltered && !Harm.meant(source) || age() < Life.ADULT)) return false;
        return super.hurtServer(level, source, damage);
    }

    /** Zabitý mešťan je preč z mesta, kým nedorastie ďalší z jeho rodu. */
    @Override
    public void die(DamageSource source) {
        boolean was = dead;
        super.die(source);
        if (was || !dead || person == null || returns || !(level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        java.util.UUID who = person;
        look();
        person = null;
        sk.realms.economy.mind.Minds.end(level.getServer(), who, sk.realms.economy.mind.MindEvent.Kind.KILLED);
    }

    @Override public boolean seated() { return entityData.get(SEATED); }

    public void seat(boolean on) { entityData.set(SEATED, on); }

    @Override public boolean shouldBeSaved() { return false; }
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

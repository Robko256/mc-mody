package sk.realms.economy.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import sk.realms.economy.people.Look;
import sk.realms.economy.people.Person;

/** Návštevník budovy podniku. Vyzerá ako človek REALMS, vedie ho {@link sk.realms.economy.world.VenueLife}; neukladá sa. */
public class VenueVisitor extends Villager implements Person {
    private int look = -1;

    /** Kto to je ({@link sk.realms.economy.mind.Townsfolk}); len na serveri. */
    public java.util.@org.jspecify.annotations.Nullable UUID person;

    public VenueVisitor(EntityType<? extends Villager> type, Level level) { super(type, level); }

    @Override
    public int look() {
        if (look < 0) look = Person.lookOf(getUUID());
        return look;
    }

    /** Každý šiesty návštevník je starec, každý štvrtý starší človek. */
    @Override
    public int stage() {
        int r = Look.roll(look(), 8, 12);
        return r < 2 ? 3 : r < 5 ? 2 : 1;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public String garb() { return getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).filter(s -> !s.equals("none")).orElse(""); }
}

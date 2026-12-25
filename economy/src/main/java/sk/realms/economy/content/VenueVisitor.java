package sk.realms.economy.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;

/** Návštevník budovy podniku. Vyzerá ako dedinčan, vedie ho {@link sk.realms.economy.world.VenueLife}; neukladá sa. */
public class VenueVisitor extends Villager {
    /** Kto to je ({@link sk.realms.economy.mind.Townsfolk}); len na serveri. */
    public java.util.@org.jspecify.annotations.Nullable UUID person;

    public VenueVisitor(EntityType<? extends Villager> type, Level level) { super(type, level); }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
}

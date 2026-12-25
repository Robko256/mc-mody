package sk.realms.economy.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import sk.realms.economy.people.Look;
import sk.realms.economy.people.Person;

/** Zamestnanec budovy (úradník, predavač, stavbár poisťovne). Správa sa ako dedinčan bez vôle, vyzerá ako človek REALMS. */
public class StaffPerson extends Villager implements Person {
    private int look = -1;

    public StaffPerson(EntityType<? extends Villager> type, Level level) { super(type, level); }

    @Override
    public int look() {
        if (look < 0) look = Person.lookOf(getUUID());
        return look;
    }

    @Override public int stage() { return Look.roll(look(), 8, 4) == 0 ? 2 : 1; }

    @Override public boolean isPushable() { return false; }

    @Override public String garb() { return getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).filter(s -> !s.equals("none")).orElse(""); }
}

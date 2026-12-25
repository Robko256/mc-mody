package sk.realms.religion.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import sk.realms.economy.content.VenueVisitor;

/**
 * Veriaci alebo fanatik cez deň v meste: obyčajný obyvateľ, spozná ho len drobný odznak mory na hrudi. Chodí vlastnými nohami
 * (hľadanie cesty), nie dedinčanskými zvykmi; riadi ho {@link sk.realms.religion.world.TownLife}. Neukladá sa.
 */
public class Townsman extends VenueVisitor {
    public Townsman(EntityType<? extends Villager> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setSilent(true);
    }

    /** Bez dedinčanského rozumu: nehľadá posteľ, prácu ani sa nemnoží. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
    }
}

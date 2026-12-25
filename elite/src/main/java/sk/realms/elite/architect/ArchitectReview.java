package sk.realms.elite.architect;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.Architect.Refusal;

/** Pomôcky pre snímky z hry (REVIEW_SCENE=architekt); hra ich sama nevolá. */
public final class ArchitectReview {
    private ArchitectReview() {
    }

    public static Refusal use(ServerPlayer sp, Power p, boolean sneaking) {
        Psyche.select(sp, p.ordinal());
        return Psyche.use(sp, sneaking);
    }

    public static void free(ServerPlayer sp) { Psyche.stop(sp.level().getServer()); }

    /** Každý prežije niečo iné, aby bolo v hlavách čo čítať. */
    public static void lives(ServerPlayer sp, List<? extends LivingEntity> people) {
        MinecraftServer server = sp.level().getServer();
        Happening[][] all = {{Happening.LOSS, Happening.WEDDING, Happening.LOST_JOB}, {Happening.QUARREL, Happening.UNPAID}, {Happening.WEDDING, Happening.CHILD, Happening.NEW_HOME},
                {Happening.PASSED_OVER, Happening.FRIEND}, {Happening.HUNGER, Happening.HOMELESS, Happening.ILLNESS}, {Happening.GOT_JOB, Happening.OATH_KEPT}};
        Architect a = ArchitectService.architect(server);
        int mid = people.size() / 2;
        for (int i = 0; i < people.size(); i++) {
            UUID id = ArchitectService.person(people.get(i)), other = ArchitectService.person(people.get((i + 1) % people.size()));
            for (Happening h : all[(i + all.length - mid) % all.length]) Minds.happen(server, id, h, other.toString(), Folk.find(server, other).name());
            a.enter(id.toString());
        }
        UUID first = ArchitectService.person(people.get(mid));
        long day = Minds.day(server);
        Mind m = Minds.edit(server, first);
        a.plant(first.toString(), m, Happening.FRIEND, Minds.guise(sp).id(), Minds.guise(sp).name(), day);
        m.memories.stream().filter(x -> x.key.equals(Happening.LOST_JOB.key())).findFirst().ifPresent(x -> a.lock(first.toString(), m, x.id, day));
        a.chosen = first.toString();
        a.draft = new Dream(4, 6, 0, 0).number();
        ArchitectService.dirty(server);
    }

    public static void draft(ServerPlayer sp, Dream d) {
        ArchitectService.architect(sp.level().getServer()).draft = d.number();
        ArchitectMenu.open(sp, ArchitectMenu.DREAMS);
    }
}

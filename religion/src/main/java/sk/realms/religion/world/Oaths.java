package sk.realms.religion.world;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.judge.Judge;
import sk.realms.elite.judge.JudgeService;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;

/** Práca Sudcovho kultu: prisažní svedkovia roznesú každý znak porušenia a kult zmieri ľudí skutočnou prísahou v jeho knihe. */
public final class Oaths {
    /** Koľko dní platí mier, ktorý kult dohodol, a o koľko % si zmierení viac veria. */
    static final int TRUCE = 28, TRUST = 25;

    private Oaths() {
    }

    /** Svedok hovorí o svojej prísahe: ľudia okolo neho pustia krivdu z hlavy a Sudcovi viac veria. Vráti ich počet. */
    static int testify(MinecraftServer server, Cult c, UUID person, ServerPlayer god) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        List<Folk.Person> near = CultService.around(server, p, CultService.CROWD);
        for (Folk.Person o : near) {
            settle(server, o.id());
            Minds.edit(server, o.id()).bond(c.god, god.getGameProfile().name(), 8, 8, Minds.day(server));
        }
        return near.size();
    }

    private static void settle(MinecraftServer server, UUID id) { for (Emotion e : People.WRONGED) Minds.impose(server, id, e, 0, "", "", CultService.DAYS); }

    /**
     * Kult privedie človeka k tomu, s kým má najväčší spor, a obaja prisahajú mier. Vráti koniec kľúča správy: {@code peace},
     * alebo prečo k prísahe neprišlo. Koho niekto ovláda, ten prisahať nemôže.
     */
    static String reconcile(MinecraftServer server, Cult c, Folk.Person p, List<String> args) {
        for (Folk.Person o : CultService.around(server, p, c.wide())) settle(server, o.id());
        Folk.Person foe = People.rival(server, p);
        if (foe == null) {
            settle(server, p.id());
            return "peace.alone";
        }
        args.add(foe.name());
        Judge.Refusal r = JudgeService.truce(server, p, foe, TRUCE);
        if (r == Judge.Refusal.FULL) return "peace.full";
        if (r != Judge.Refusal.NONE && r != Judge.Refusal.ALREADY) return "peace.bound";
        long day = Minds.day(server);
        settle(server, p.id());
        settle(server, foe.id());
        Minds.edit(server, p.id()).bond(foe.id().toString(), foe.name(), TRUST, TRUST, day);
        Minds.edit(server, foe.id()).bond(p.id().toString(), p.name(), TRUST, TRUST, day);
        c.reap(1);
        return "peace";
    }

    /** Sudca niekomu vypálil znak: dozvie sa to každý prisažný a ľudia, s ktorými žije alebo pracuje. */
    static void marked(MinecraftServer server, String id, String name) {
        Cult c = CultData.get(server).cult(God.JUDGE.seat);
        Set<UUID> told = new HashSet<>();
        for (String w : c.pledged.keySet()) {
            Folk.Person p = Folk.find(server, UUID.fromString(w));
            if (p == null) continue;
            told.add(p.id());
            for (Folk.Person o : CultService.around(server, p, CultService.CROWD)) told.add(o.id());
        }
        told.removeIf(x -> x.toString().equals(id));
        for (UUID x : told) Minds.edit(server, x).bond(id, name, -12, -4, Minds.day(server));
        if (told.isEmpty()) return;
        c.report(Minds.day(server), "told", name, Integer.toString(told.size()));
        CultData.get(server).setDirty();
    }
}

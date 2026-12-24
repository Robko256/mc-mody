package sk.realms.civilization.world;

import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.api.CitizenEvent;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.api.SettlementEvent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;

/** Oznamy ďalším modom. Chyba v cudzom mode sa zapíše a osada beží ďalej. */
public final class Hooks {
    private Hooks() {
    }

    public static void guarded(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            RealmsCivilization.LOGGER.error("Ďalší mod zlyhal ({})", what, e);
        }
    }

    public static void citizen(MinecraftServer server, Citizen c, CitizenEvent.Kind kind) {
        guarded("obyvateľ", () -> NeoForge.EVENT_BUS.post(new CitizenEvent(server, CivilizationApi.info(c), kind)));
    }

    public static void settlement(MinecraftServer server, Settlement s, SettlementEvent.Kind kind) {
        guarded("sídlo", () -> NeoForge.EVENT_BUS.post(new SettlementEvent(server, CivilizationApi.info(s), null, kind)));
    }

    public static void building(MinecraftServer server, Settlement s, Site x, boolean built) {
        if (x.kind() == null) return;
        guarded("budova", () -> NeoForge.EVENT_BUS.post(new SettlementEvent(server, CivilizationApi.info(s), CivilizationApi.info(CivilizationService.state(server), x), built ? SettlementEvent.Kind.BUILT : SettlementEvent.Kind.RAZED)));
    }
}

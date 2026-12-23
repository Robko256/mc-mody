package sk.realms.civilization.api;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;

/**
 * Verejné rozhranie Civilization pre ostatné mody REALMS (Economy: realitný fond, mzdy; Governance: územie).
 * Iné mody nečítajú SavedData Civilization priamo, len toto rozhranie. Volať len na serveri.
 */
public final class CivilizationApi {
    private CivilizationApi() {
    }

    /** Základné údaje osady: stabilné ID, vlastník, stred a polomer územia (štvorec), počet obyvateľov. */
    public record SettlementInfo(UUID id, String name, UUID owner, BlockPos center, int radius, int population) {
    }

    /** Osada, v ktorej území leží blok (Svet; ostatné dimenzie zatiaľ nemajú osady). */
    public static Optional<SettlementInfo> settlementAt(MinecraftServer server, BlockPos pos) {
        return CivilizationService.state(server).at(pos).map(CivilizationApi::info);
    }

    public static Optional<SettlementInfo> settlement(MinecraftServer server, UUID id) {
        return Optional.ofNullable(CivilizationService.state(server).settlement(id)).map(CivilizationApi::info);
    }

    private static SettlementInfo info(Settlement s) {
        return new SettlementInfo(s.id(), s.name(), s.owner(), s.center(), s.radius(), s.citizens().size());
    }
}

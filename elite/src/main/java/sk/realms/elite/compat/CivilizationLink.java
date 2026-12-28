package sk.realms.elite.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.core.Order;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/**
 * Most do Civilization (docs/civilization/40): obyvatelia môžu po Elite pátrať a tajná strana EliNews hovorí členom, kto to je a kto sa
 * na nich chystá. Načíta sa len vtedy, keď Civilization v hre je.
 */
public final class CivilizationLink {
    private static final int LINES = 2;

    private CivilizationLink() {
    }

    public static void init() {
        CivilizationApi.setCircle(new CivilizationApi.Circle() {
            @Override
            public boolean active(MinecraftServer server) { return EliteService.order(server).founder() != null; }

            @Override
            public boolean member(MinecraftServer server, UUID player) { return CivilizationLink.member(server, player); }
        });
        EliteApi.addPage(CivilizationLink::lines);
    }

    private static boolean member(MinecraftServer server, UUID player) {
        if (EliteService.order(server).isFounder(player)) return true;
        for (int i = 0; i < Order.SEATS; i++) if (player.equals(Trial.holder(server, i))) return true;
        return false;
    }

    private static List<Component> lines(MinecraftServer server) {
        List<Component> out = new ArrayList<>();
        for (CivilizationApi.Whisper w : CivilizationApi.whispers(server)) {
            if (out.size() == LINES) break;
            String key = "realms_elite.press.people." + w.kind();
            out.add(w.kind().equals("seeker") ? Component.translatable(key, w.name(), w.town(), w.progress()) : Component.translatable(key, w.name(), w.town(), w.about()));
        }
        return out;
    }
}

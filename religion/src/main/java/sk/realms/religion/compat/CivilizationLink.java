package sk.realms.religion.compat;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.religion.world.CultService;

/** Prepojenie s Civilization: člen kultu v osade má tajomstvo, na ktoré sa dá v noci prísť. Trieda sa načíta, len keď je Civilization v hre. */
public final class CivilizationLink {
    private CivilizationLink() {
    }

    public static void init() {
        CivilizationApi.setFaith(new CivilizationApi.Faith() {
            @Override
            public boolean member(MinecraftServer server, UUID person) { return CultService.member(server, person); }

            @Override
            public boolean serves(MinecraftServer server, UUID person, ServerPlayer god) { return CultService.serves(server, person, god); }

            @Override
            public void exposed(MinecraftServer server, UUID person) { CultService.exposed(server, person); }
        });
    }
}

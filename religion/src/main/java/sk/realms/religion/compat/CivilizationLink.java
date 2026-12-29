package sk.realms.religion.compat;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.api.InstitutionRules;
import sk.realms.economy.world.HubService;
import sk.realms.religion.church.ChurchLife;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.church.ChurchService;
import sk.realms.religion.world.CultService;

/** Prepojenie s Civilization: katolícka cirkev v kostoloch osád a tajomstvo člena kultu, na ktoré sa dá v noci prísť. Trieda sa načíta, len keď je Civilization v hre. */
public final class CivilizationLink {
    private CivilizationLink() {
    }

    public static void init() {
        // Kostol: pult otvorí okno cirkvi. Útechu veriacim nechávame na Civilization (replaces = false).
        CivilizationApi.setRules("church", new InstitutionRules() {
            @Override
            public boolean open(ServerPlayer player, CivilizationApi.Building building) { return ChurchMenu.open(player, building.settlement()); }
        });
        sk.realms.elite.api.EliteApi.addSanctuary(sk.realms.religion.church.Orders::sheltered, sk.realms.religion.church.Orders::schooled);
        CivilizationApi.setChapel(new sk.realms.religion.church.Rites());
        sk.realms.economy.api.CasinoApi.setShame(sk.realms.religion.church.Treasury::shunned);
        sk.realms.economy.mind.Minds.addWard((server, id) -> ChurchService.church(server).faithful(id.toString(), ChurchService.day(server)));
        CivilizationApi.setMood(CivilizationApi.MoodFrom.FAITH, (server, person) -> ChurchService.mood(server, person.settlement()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (e.getServer().getTickCount() % 20 != 3) return;
            ChurchService.daily(e.getServer());
            sk.realms.religion.church.Rites.second(e.getServer());
            sk.realms.religion.church.Treasury.second(e.getServer());
            sk.realms.religion.church.Orders.second(e.getServer());
            ChurchLife.second(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> ChurchLife.reset());
        HubService.add(new HubService.Entry("realms_religion.church.hub", p -> !ChurchService.parishes(p.level().getServer()).isEmpty(), p -> ChurchMenu.open(p, null)));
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

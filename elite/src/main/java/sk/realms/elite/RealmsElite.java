package sk.realms.elite;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.dev.EliteGameTests;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.world.EliteEvents;
import sk.realms.elite.world.EliteGuide;

/** Vstupný bod modu REALMS Elite. Prvá časť: zakladateľ, mory a motýle, palica a premena v kŕdli (docs/elite/02). */
@Mod(RealmsElite.MODID)
public final class RealmsElite {
    public static final String MODID = "realms_elite";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsElite(IEventBus modBus, ModContainer container) {
        sk.realms.elite.astral.AstralContent.register(modBus);
        EliteContent.register(modBus);
        EliteGuide.register();
        EliteGameTests.register(modBus);
        modBus.addListener(EliteNetwork::register);
        EliteEvents.register();
        sk.realms.elite.astral.AstralService.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        // Prepojenie so svetom (docs/elite/03): výsadné meno v Economy, pohľad do ľudí, hlasovanie v štáte.
        sk.realms.elite.world.EliteService.prestige();
        sk.realms.economy.mind.Minds.addSight(sk.realms.elite.world.EliteService::founder);
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) sk.realms.elite.compat.GovernanceLink.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) sk.realms.elite.client.EliteClient.init(modBus);
        LOGGER.info("REALMS Elite načítaný (zakladateľ, 1. časť).");
    }
}

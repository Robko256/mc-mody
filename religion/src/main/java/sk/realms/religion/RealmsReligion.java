package sk.realms.religion;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.dev.CultGameTests;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.world.CultEvents;
import sk.realms.religion.world.CultGuide;

/** Vstupný bod modu REALMS Religion. Prvá časť: Kult Siedmich pod zakladateľom Elity (docs/religion/05). */
@Mod(RealmsReligion.MODID)
public final class RealmsReligion {
    public static final String MODID = "realms_religion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsReligion(IEventBus modBus) {
        CultContent.register(modBus);
        CultGameTests.register(modBus);
        modBus.addListener(CultNetwork::register);
        CultEvents.register();
        CultGuide.register();
        if (net.neoforged.fml.ModList.get().isLoaded("realms_civilization")) sk.realms.religion.compat.CivilizationLink.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) sk.realms.religion.client.CultClient.init(modBus);
        LOGGER.info("REALMS Religion načítaný (Kult Siedmich, 1. časť).");
    }
}

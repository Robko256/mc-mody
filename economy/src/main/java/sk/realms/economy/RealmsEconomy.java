package sk.realms.economy;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import sk.realms.economy.dev.DevContent;
import sk.realms.economy.dev.DevGameTests;

/**
 * Vstupný bod modu REALMS Economy (MAGNÁT).
 *
 * <p>Stav: technická kostra pripravená pre Fázu 1. Ekonomické mechaniky ešte nie sú implementované
 * (čaká sa na finálne zadanie Fázy 1). Obsahuje len vývojový skúšobný blok a GameTest,
 * ktoré overujú pipeline modelov, textúr, buildu a testov.</p>
 */
@Mod(RealmsEconomy.MODID)
public final class RealmsEconomy {
    public static final String MODID = "realms_economy";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsEconomy(IEventBus modBus, ModContainer container) {
        DevContent.register(modBus);
        DevGameTests.register(modBus);
        LOGGER.info("REALMS Economy načítaný (kostra, bez ekonomických mechaník).");
    }
}

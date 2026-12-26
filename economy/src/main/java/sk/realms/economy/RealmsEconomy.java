package sk.realms.economy;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.dev.DevContent;
import sk.realms.economy.dev.DevGameTests;
import sk.realms.economy.dev.EconomyGameTests;
import sk.realms.economy.net.EconomyNetwork;
import sk.realms.economy.world.EconomyService;

/**
 * Vstupný bod modu REALMS Economy (MAGNÁT).
 *
 * <p>Fáza 1, míľnik 1: mena (zlatý), mince, účty, jedna účtovná kniha s históriou, fiktívna centrálna banka,
 * kontrolovaný vznik a zánik peňazí, výkup vzácnych surovín, pokladňa CB a denník ekonomických udalostí.
 * Míľnik 2: Mestská banka (NPC) – prepážka, bankomat, trezor, platobná karta a terminál.
 * Míľnik 3: mestský trh (ceny podľa zásob a spotreby), trhovisko s objednávkami a skladom, mestská nástenka, sadzba CB podľa cien.
 * Fáza 2, míľnik 1: burza, päť fondov, investičná spoločnosť, vstup hráčskych firiem na burzu a zmena právnej formy.
 * Fáza 2, míľnik 2: poisťovňa, holding s manažérmi, úvery a úverový register, obchod s dvoma cudzími mestami.
 * Fáza 2, míľnik 3: predajne so zákazníkmi, súkromné trhoviská, udalosti na trhu, dodávka vopred a zmluvný stôl.
 * Fáza 2, míľnik 4: noviny a vydavateľstvo, magnáti a prevzatia, šachový stôl s postavením a cisárska pečať operátora.</p>
 */
@Mod(RealmsEconomy.MODID)
public final class RealmsEconomy {
    public static final String MODID = "realms_economy";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsEconomy(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, EconomyConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.NpcConfig.SPEC, MODID + "-npc.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.BurzaConfig.SPEC, MODID + "-burza.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.FinanceConfig.SPEC, MODID + "-financie.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.CommerceConfig.SPEC, MODID + "-obchod.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.PowerConfig.SPEC, MODID + "-noviny.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.CapitalConfig.SPEC, MODID + "-fondy.toml");
        container.registerConfig(ModConfig.Type.SERVER, sk.realms.economy.config.CentralConfig.SPEC, MODID + "-centralna-banka.toml");
        modBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Loading.class, EconomyConfig::onLoad);
        EconomyContent.register(modBus);
        sk.realms.economy.content.CompanyContent.register(modBus);
        sk.realms.economy.content.ExchangeContent.register(modBus);
        sk.realms.economy.content.FinanceContent.register(modBus);
        sk.realms.economy.content.CommerceContent.register(modBus);
        sk.realms.economy.content.PowerContent.register(modBus);
        sk.realms.economy.content.CapitalContent.register(modBus);
        sk.realms.economy.content.CasinoContent.register(modBus);
        sk.realms.economy.content.CentralBankContent.register(modBus);
        sk.realms.economy.content.VenueContent.register(modBus);
        sk.realms.economy.content.BuildingContent.register(modBus);
        sk.realms.economy.content.CityContent.register(modBus);
        sk.realms.economy.content.GuideContent.register(modBus);
        sk.realms.economy.world.EconomyGuide.register();
        sk.realms.economy.world.CasinoService.register();
        sk.realms.economy.world.FinanceWorld.register(NeoForge.EVENT_BUS);
        sk.realms.economy.world.PowerService.register(NeoForge.EVENT_BUS);
        sk.realms.economy.world.PlayerEvents.register(NeoForge.EVENT_BUS);
        sk.realms.economy.world.CentralBankEvents.register(NeoForge.EVENT_BUS);
        sk.realms.economy.world.VenueEvents.register(NeoForge.EVENT_BUS);
        sk.realms.economy.world.EconomyClock.register(NeoForge.EVENT_BUS);
        sk.realms.economy.content.HubContent.register(modBus);
        sk.realms.economy.content.PersonContent.register(modBus);
        DevContent.register(modBus);
        // Funkčné bloky REALMS (radnica, sklad, štátny stôl, priehradky…) výbuch nezničí: creeper nesmie zrušiť osadu ani úrad.
        // Ozdobné mestské bloky city_* sa správajú ako obyčajný stavebný materiál.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class, e ->
                e.getAffectedBlocks().removeIf(pos -> {
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getLevel().getBlockState(pos).getBlock());
                    return id.getNamespace().startsWith("realms_") && !id.getPath().startsWith("city_");
                }));
        DevGameTests.register(modBus);
        EconomyGameTests.register(modBus);
        sk.realms.economy.dev.BankGameTests.register(modBus);
        sk.realms.economy.dev.NpcGameTests.register(modBus);
        sk.realms.economy.dev.PlayerBankGameTests.register(modBus);
        sk.realms.economy.dev.MarketGameTests.register(modBus);
        sk.realms.economy.dev.CompanyGameTests.register(modBus);
        sk.realms.economy.dev.ExchangeGameTests.register(modBus);
        sk.realms.economy.dev.FinanceGameTests.register(modBus);
        sk.realms.economy.dev.CommerceGameTests.register(modBus);
        sk.realms.economy.dev.PowerGameTests.register(modBus);
        sk.realms.economy.dev.CapitalGameTests.register(modBus);
        sk.realms.economy.dev.CentralBankGameTests.register(modBus);
        sk.realms.economy.dev.VenueGameTests.register(modBus);
        sk.realms.economy.dev.MindGameTests.register(modBus);
        sk.realms.economy.dev.CasinoGameTests.register(modBus);
        modBus.addListener(EconomyNetwork::register);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, event -> EconomyService.tick(event.getServer()));
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            sk.realms.economy.client.EconomyClient.init(modBus);
        }
        LOGGER.info("REALMS Economy načítaný (Fáza 2: burza, poisťovňa, holding, register, obchod medzi mestami, predajne a trhoviská, noviny a magnáti).");
    }
}

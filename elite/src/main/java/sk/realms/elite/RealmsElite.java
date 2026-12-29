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
import sk.realms.elite.necro.NecroConfig;
import sk.realms.elite.necro.NecroContent;
import sk.realms.elite.necro.NecroEvents;
import sk.realms.elite.necro.NecroGuide;
import sk.realms.elite.necro.NecroNetwork;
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
        sk.realms.elite.home.HomeContent.register(modBus);
        EliteContent.register(modBus);
        EliteGuide.register();
        sk.realms.elite.reign.ReignContent.register(modBus);
        sk.realms.elite.reign.ReignService.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        EliteGameTests.register(modBus);
        sk.realms.elite.dev.ReignGameTests.register(modBus);
        sk.realms.elite.necro.NecroGameTests.register(modBus);
        sk.realms.elite.dimen.DimenGameTests.register(modBus);
        sk.realms.elite.phantom.PhantomGameTests.register(modBus);
        sk.realms.elite.judge.JudgeGameTests.register(modBus);
        sk.realms.elite.architect.ArchitectGameTests.register(modBus);
        sk.realms.elite.beast.BeastGameTests.register(modBus);
        sk.realms.elite.supreme.SupremeGameTests.register(modBus);
        modBus.addListener(EliteNetwork::register);
        EliteEvents.register();
        sk.realms.elite.astral.AstralService.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        // Nekromant (docs/magic/elite/necromancer-1.md): Kosa smrti, duše a armáda nemŕtvych.
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, NecroConfig.SPEC, MODID + "-nekromant.toml");
        NecroContent.register(modBus);
        NecroGuide.register();
        modBus.addListener(NecroNetwork::register);
        NecroEvents.register();
        // Skúšanie členov Elity zakladateľom, kým ich pozície nemajú hráčov (docs/elite/05-skusanie.md).
        sk.realms.elite.trial.Trial.register(modBus);
        // Dimenzionista (docs/magic/elite/dimensionist-1.md): vlastné moci, brány a kotva.
        sk.realms.elite.dimen.DimenContent.register(modBus);
        sk.realms.elite.dimen.DimenGuide.register();
        modBus.addListener(sk.realms.elite.dimen.DimenNetwork::register);
        sk.realms.elite.dimen.DimenEvents.register();
        // Prízrak (docs/magic/elite/phantom-1.md): cudzie tváre a klamy.
        sk.realms.elite.phantom.PhantomContent.register(modBus);
        sk.realms.elite.phantom.PhantomGuide.register();
        modBus.addListener(sk.realms.elite.phantom.PhantomNetwork::register);
        sk.realms.elite.phantom.PhantomEvents.register();
        // Sudca (docs/magic/elite/judge-1.md): prísahy, znak porušenia, zverenec, súboj, vlastný záväzok a tribunál.
        sk.realms.elite.judge.JudgeContent.register(modBus);
        sk.realms.elite.judge.JudgeGuide.register();
        modBus.addListener(sk.realms.elite.judge.JudgeNetwork::register);
        sk.realms.elite.judge.JudgeEvents.register();
        // Architekt mysle (docs/magic/elite/architect-1.md): vstup do hlavy, spomienky, príkaz, úder, uspatie, štít a sny.
        sk.realms.elite.architect.ArchitectContent.register(modBus);
        sk.realms.elite.architect.ArchitectGuide.register();
        modBus.addListener(sk.realms.elite.architect.ArchitectNetwork::register);
        sk.realms.elite.architect.ArchitectEvents.register();
        // Vládca svorky (docs/magic/elite/beastlord-1.md): Alfa, svorka, stopy, aspekty, divočina a brána z parohov.
        sk.realms.elite.beast.BeastContent.register(modBus);
        sk.realms.elite.beast.BeastGuide.register();
        modBus.addListener(sk.realms.elite.beast.BeastNetwork::register);
        sk.realms.elite.beast.BeastEvents.register();
        // Štyri spoločné činy šiestich členov na jednom klávese (docs/elite/15): platia na každého tvora.
        sk.realms.elite.arts.ArtsContent.register(modBus);
        modBus.addListener(sk.realms.elite.arts.ArtsNetwork::register);
        sk.realms.elite.arts.ArtsEvents.register();
        sk.realms.elite.arts.ArtsGameTests.register(modBus);
        // Supreme (docs/elite/18): úvodná scéna, pokoj do hranice majetku, ciele a dôvera. Vidí ho len zakladateľ.
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, sk.realms.elite.supreme.SupremeConfig.SPEC, MODID + "-supreme.toml");
        sk.realms.elite.supreme.SupremeMenu.register(modBus);
        modBus.addListener(sk.realms.elite.supreme.SupremeNetwork::register);
        sk.realms.elite.supreme.SupremeService.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        // Prepojenie so svetom (docs/elite/03): výsadné meno v Economy, pohľad do ľudí, hlasovanie v štáte.
        sk.realms.elite.world.EliteService.prestige();
        sk.realms.economy.mind.Minds.addGuise(sk.realms.elite.reign.Shape::guise);
        // Vojaci, svorka, bábky, amoky a vyvolení konajú za svojho pána, preto ľuďom ublížiť môžu.
        sk.realms.economy.mind.Harm.add(e -> sk.realms.elite.necro.Bond.of(e) != null || sk.realms.elite.beast.Kin.of(e) != null || e instanceof sk.realms.elite.reign.FormEntity
                || e instanceof net.minecraft.world.entity.Mob m && (sk.realms.elite.arts.Brawl.fights(m) || sk.realms.elite.reign.Beasts.swayed(m)));
        sk.realms.economy.mind.Minds.addSight(sk.realms.elite.world.EliteService::founder);
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) sk.realms.elite.compat.GovernanceLink.init();
        if (net.neoforged.fml.ModList.get().isLoaded("realms_civilization")) sk.realms.elite.compat.CivilizationLink.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) sk.realms.elite.client.EliteClient.init(modBus);
        LOGGER.info("REALMS Elite načítaný (zakladateľ, 1. časť).");
    }
}

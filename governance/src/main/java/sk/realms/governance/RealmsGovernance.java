package sk.realms.governance;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import sk.realms.governance.config.GovernanceConfig;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.dev.GovGameTests;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.world.GovService;

/** Vstupný bod modu REALMS Governance. G1: štát, ústava, úrady, súd a vlajka (docs/governance/04); G2: občania, strany, voľby, vláda a zákony (05); G3: dane, rozpočet a súd (06). */
@Mod(RealmsGovernance.MODID)
public final class RealmsGovernance {
    public static final String MODID = "realms_governance";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsGovernance(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, GovernanceConfig.SPEC);
        GovContent.register(modBus);
        sk.realms.governance.world.GovGuide.register();
        sk.realms.governance.world.StateHouse.register();
        sk.realms.governance.world.PeopleLink.register(NeoForge.EVENT_BUS);
        GovGameTests.register(modBus);
        modBus.addListener(GovNetwork::register);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> GovService.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> GovService.reset());
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, RealmsGovernance::onBreak);
        if (FMLEnvironment.getDist() == Dist.CLIENT) sk.realms.governance.client.GovClient.init(modBus);
        LOGGER.info("REALMS Governance načítaný (míľniky G1 a G2).");
    }

    private static void onBreak(BreakBlockEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer sp) || !BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()).getNamespace().equals(MODID)) return;
        if (GovService.mayBreak(sp, e.getPos())) return;
        e.setCanceled(true);
        e.setNotifyClient(true);
        sp.sendSystemMessage(Component.translatable("realms_governance.break.not_head"));
    }
}

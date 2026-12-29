package sk.realms.civilization;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.dev.CivGameTests;
import sk.realms.civilization.net.CivNetwork;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivilizationService;

/**
 * Vstupný bod modu REALMS Civilization.
 *
 * <p>Míľnik C1 – založenie osady: radnica (stred územia), kronika, centrálny sklad, dvaja zakladajúci obyvatelia,
 * bývanie podľa postelí, denná spotreba jedla a príchod nových obyvateľov.</p>
 * <p>Míľnik C2 – staviteľ a prvý dom: sklad ako evidencia, 30 plánov v šiestich zameraniach miest, stavebné čaty.
 * Stavebné bloky miest a rámec obrazoviek sú z modu Economy, preto je povinnou závislosťou.</p>
 * <p>Míľnik C3 – práca a jedlo: pozemky lesníka a statku, kuchyňa, krčma s hosťami, pivovar, hlad a stovky obyvateľov
 * vedené ako záznamy s postavami len pri hráčovi.</p>
 */
@Mod(RealmsCivilization.MODID)
public final class RealmsCivilization {
    public static final String MODID = "realms_civilization";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsCivilization(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, CivilizationConfig.SPEC);
        CivContent.register(modBus);
        sk.realms.civilization.world.CivGuide.register();
        sk.realms.civilization.world.MindLink.register(NeoForge.EVENT_BUS);
        sk.realms.civilization.world.LawService.register();
        sk.realms.civilization.world.LivesService.register();
        sk.realms.civilization.world.TaleService.register();
        sk.realms.civilization.world.FirstTown.register(NeoForge.EVENT_BUS);
        CivGameTests.register(modBus);
        modBus.addListener(CivNetwork::register);
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) sk.realms.civilization.compat.GovernanceLink.init();
        // Najstaršia osada sveta je mesto Economy; jeho domácnosti sú okolie (Q5-A).
        sk.realms.economy.api.CityApi.setSeat(server -> {
            var civ = sk.realms.civilization.world.CivilizationService.state(server);
            for (var s : civ.settlements()) return new sk.realms.economy.api.CityApi.Seat(s.name(), civ.citizensOf(s).size(), s.center());
            return null;
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            CivilizationService.tick(e.getServer());
            sk.realms.civilization.world.LawService.tick(e.getServer());
            sk.realms.civilization.world.TaleService.tick(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.entity.player.AttackEntityEvent.class, e -> {
            if (e.getTarget() instanceof CitizenEntity c && e.getEntity() instanceof ServerPlayer sp) sk.realms.civilization.world.LawService.struck(sp, c);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class, e -> {
            sk.realms.civilization.build.BuildService.reset();
            sk.realms.civilization.world.LawService.reset();
            sk.realms.civilization.world.LivesService.reset();
            sk.realms.civilization.world.TaleService.reset();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % 100 == 0) sk.realms.civilization.world.Drunkenness.tick(sp);
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % 100 == 50) sk.realms.civilization.world.PlayerHabits.tick(sp);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class, e -> {
            if (e.getLevel() instanceof ServerLevel sl) sk.realms.civilization.world.TownService.exploded(sl, e.getAffectedBlocks());
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer sp
                    && (sk.realms.civilization.world.TaleService.use(sp, e.getPos()) || sk.realms.civilization.world.Seats.use(sp, e.getPos()) || sk.realms.civilization.world.Furnishings.use(sp, e.getPos()))) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS_SERVER);
            }
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, RealmsCivilization::onPlace);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.isCanceled() && e.getEntity() instanceof ServerPlayer sp && e.getPlacedBlock().getBlock() instanceof sk.realms.civilization.content.TownHallBlock) CivilizationService.townHallRefused(sp, e.getPos());
        });
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, RealmsCivilization::onBreak);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
            if (e.getEntity() instanceof CitizenEntity c && e.getLevel() instanceof ServerLevel sl && !CivilizationService.acceptBody(sl, c)) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                CivilizationService.respawnChanged(sp.level().getServer(), sp.getUUID(), e.getSpawnLevel() == net.minecraft.world.level.Level.OVERWORLD ? e.getNewSpawn() : null);
            }
        });
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            sk.realms.civilization.client.CivClient.init(modBus);
        }
        LOGGER.info("REALMS Civilization načítaný (míľniky C1 až C9).");
    }

    /** Postele v území sa hneď započítajú (platnosť miesta radnice overuje TownHallBlock pred položením). */
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (e.getEntity() instanceof ServerPlayer sp && !sk.realms.civilization.world.MoneyService.mayBuild(sp, e.getPos())) {
            e.setCanceled(true);
            sp.sendSystemMessage(Component.translatable("realms_civilization.parcel.foreign"));
            return;
        }
        var block = e.getPlacedBlock().getBlock();
        if (block instanceof net.minecraft.world.level.block.BedBlock) {
            CivilizationService.markRescan(level, e.getPos());
        }
    }

    private static void onBreak(BreakBlockEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer player)) return;
        var block = e.getState().getBlock();
        if (!sk.realms.civilization.world.MoneyService.mayBuild(player, e.getPos())) {
            e.setCanceled(true);
            e.setNotifyClient(true);
            player.sendSystemMessage(Component.translatable("realms_civilization.parcel.foreign"));
        } else if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(MODID) && !CivilizationService.mayBreak(player, e.getPos())) {
            e.setCanceled(true);
            e.setNotifyClient(true);
            player.sendSystemMessage(Component.translatable("realms_civilization.break.not_owner"));
        } else if (block instanceof net.minecraft.world.level.block.BedBlock) {
            CivilizationService.markRescan(level, e.getPos());
        }
    }
}

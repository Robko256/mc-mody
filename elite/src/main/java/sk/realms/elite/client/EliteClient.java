package sk.realms.elite.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import sk.realms.economy.client.HubPages;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.voxel.CanePose;
import sk.realms.elite.client.voxel.VoxelItem;
import sk.realms.elite.client.voxel.VoxelLayer;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.net.EliteNetwork;

/** Klientska registrácia (len na klientovi). */
public final class EliteClient {
    /** Premena zakladateľa. U hráča, ktorý zakladateľom nie je, server želanie zahodí. */
    public static final KeyMapping KEY_CHANGE = new KeyMapping("key.realms_elite.change", GLFW.GLFW_KEY_V, KeyMapping.Category.GAMEPLAY);

    private EliteClient() {
    }

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "textures/gui/" + name + ".png"); }

    /** Elita v hlavnom menu: podoba zakladateľa naživo a vedľa nej každá stránka na jeden klik. Kto do Elity nepatrí, nevidí nič. */
    private static void menu() {
        String e = "realms_elite.", s = e + "screen.tab.", r = e + "reign.tab.";
        HubPages.section("elite", e + "hub.part", HubPages.item("realms_elite", "ultrakuma"), sk.realms.economy.client.ui.Skin.ELITE, 30);
        HubPages.home("elite");
        // V hlave človeka, na mesiaci a v bruchu nemá čo robiť pás s peniazmi.
        sk.realms.economy.client.GuideHudLayer.quiet(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return AstralSky.mind() || level != null && (level.dimension() == sk.realms.elite.reign.Abyss.MOON || level.dimension() == sk.realms.elite.reign.Abyss.BELLY);
        });
        HubPages.window(e + "hub", "elite", HubPages.item("realms_elite", "ring")).portrait()
                .tab(s + "look", art("moth_0")).tab(s + "cane", HubPages.item("realms_elite", "cane")).tab(s + "order", HubPages.item("realms_elite", "ring"))
                .tab(s + "world", art("tab_city")).tab(s + "name", art("tab_name")).tab(s + "press", HubPages.icon("news"));
        HubPages.window(e + "hub.reign", "elite", art("tab_offer"))
                .tab(r + "people", art("tab_people")).tab(r + "offer", art("tab_offer")).tab(r + "servants", art("tab_servants")).tab(r + "senti", art("moc/amok_idol"));
        HubPages.window(e + "supreme.hub", "elite", art("supreme"));
        HubPages.window(e + "trial.hub", "elite", art("look_mask"));
        member("necro", "scythe", "star", "army", "swords", "orders", "scroll");
        member("dimen", "net", "globe", "powers", "star", "how", "key");
        member("phantom", "faces", "mask", "powers", "star", "how", "key");
        member("judge", "oaths", "scales", "write", "treaty", "powers", "star", "tribunal", "gavel", "how", "key");
        member("architect", "head", "people", "memories", "scroll", "dreams", "bulb", "powers", "star", "how", "key");
        member("beast", "pack", "people", "aspects", "shield", "powers", "star", "wilds", "map", "how", "key");
        HubPages.window(e + "judge.oaths", "elite", HubPages.icon("scales"));
    }

    /** Okno iného člena; {@code pages} = záložka a ikona za sebou. */
    private static void member(String key, String... pages) {
        HubPages.Window w = HubPages.window("realms_elite." + key + ".hub", "elite", HubPages.icon("star")).named();
        for (int i = 0; i < pages.length; i += 2) w.tab("realms_elite." + key + ".tab." + pages[i], HubPages.icon(pages[i + 1]));
    }

    public static void init(IEventBus modBus) {
        EliteNetwork.onSwarm = sk.realms.elite.reign.client.Morphs::change;
        EliteNetwork.onLook = Looks::set;
        EliteNetwork.onShift = Metamorph::ready;
        sk.realms.economy.client.motion.Motions.stance(Poise::of);
        HomeGhost.register(NeoForge.EVENT_BUS);
        EliteNetwork.onPage = MidnightPage::set;
        sk.realms.economy.client.PaperScreen.secret = MidnightPage.PAGE;
        menu();
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(EliteContent.MENU.get(), EliteScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(EliteContent.MEETING.get(), MeetingScreen::new);
            e.register(sk.realms.elite.home.HomeContent.LIFT_MENU.get(), LiftScreen::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(EliteContent.MOTH.get(), InsectRenderer::new);
            e.registerEntityRenderer(EliteContent.BUTTERFLY.get(), InsectRenderer::new);
            e.registerEntityRenderer(EliteContent.BROOD.get(), BroodRenderer::new);
            e.registerEntityRenderer(EliteContent.ECHO.get(), sk.realms.economy.client.people.PersonRenderer::new);
            e.registerBlockEntityRenderer(sk.realms.elite.astral.AstralContent.FURNITURE.get(), context -> new HallRenderer());
            e.registerBlockEntityRenderer(sk.realms.elite.astral.AstralContent.STATUE_ENTITY.get(), StatueRenderer::new);
            e.registerBlockEntityRenderer(sk.realms.elite.home.HomeContent.MOTOR.get(), context -> new HomeRenderers.Motor());
            e.registerEntityRenderer(sk.realms.elite.home.HomeContent.CAR.get(), HomeRenderers.Car::new);
        });
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> {
            for (var type : e.getSkins()) {
                var renderer = e.getPlayerRenderer(type);
                if (renderer != null) renderer.addLayer(new VoxelLayer(renderer));
            }
        });
        modBus.addListener(RegisterSpecialModelRendererEvent.class, e -> e.register(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "voxel"), VoxelItem.Unbaked.CODEC));
        modBus.addListener(AddClientReloadListenersEvent.class, e -> e.addListener(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "voxel"), (ResourceManagerReloadListener) manager -> {
            VoxelModel.clear();
            sk.realms.elite.client.mesh.MeshModel.clear();
        }));
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent.class, e -> {
            var still = new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "block/acid_still"));
            var flow = new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "block/acid_flow"));
            e.register(new net.minecraft.client.renderer.block.FluidModel.Unbaked(still, flow, null, (net.neoforged.neoforge.client.fluid.FluidTintSource) null), sk.realms.elite.reign.Acid.STILL, sk.realms.elite.reign.Acid.FLOWING);
        });
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override
            public void modifyFogColor(net.minecraft.client.Camera camera, float partial, net.minecraft.client.multiplayer.ClientLevel level, int far, float dark, org.joml.Vector4f color) { color.set(0.62F, 0.36F, 0.05F, 1); }
        }, sk.realms.elite.reign.Acid.TYPE.get()));
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity holder, InteractionHand hand, ItemStack stack) { return CanePose.PROXY.getValue(); }
        }, EliteContent.CANE.get()));
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity holder, InteractionHand hand, ItemStack stack) { return (holder.isUsingItem() && holder.getUsedItemHand() == hand ? sk.realms.elite.client.voxel.FanPose.WARD : sk.realms.elite.client.voxel.FanPose.REST).getValue(); }
        }, EliteContent.FAN.get()));
        NeoForge.EVENT_BUS.addListener(RenderArmEvent.class, e -> {
            int look = Looks.of(e.getPlayer().getUUID());
            if (look < 0) return;
            VoxelLayer.arm(e.getPoseStack(), e.getSubmitNodeCollector(), e.getPackedLight(), look, e.getArm());
            e.setCanceled(true);
        });
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent.class, e -> {
            AstralSky sky = new AstralSky();
            e.registerSkyboxRenderer(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "astral"), sky);
            e.registerCloudRenderer(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "astral"), sky);
        });
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY_CHANGE));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new Looks()));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            while (KEY_CHANGE.consumeClick()) if (Minecraft.getInstance().screen == null) ClientPacketDistributor.sendToServer(EliteNetwork.Request.of(-1, EliteNetwork.Action.CHANGE, 0));
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            Looks.clear();
            MidnightPage.set(null, java.util.List.of());
        });
        sk.realms.elite.reign.client.ReignClient.init(modBus);
        sk.realms.elite.necro.client.NecroClient.init(modBus);
        sk.realms.elite.dimen.client.DimenClient.init(modBus);
        sk.realms.elite.phantom.client.PhantomClient.init(modBus);
        sk.realms.elite.judge.client.JudgeClient.init(modBus);
        sk.realms.elite.architect.client.ArchitectClient.init(modBus);
        sk.realms.elite.beast.client.BeastClient.init(modBus);
        sk.realms.elite.arts.client.ArtsClient.init(modBus);
        sk.realms.elite.supreme.client.SupremeClient.init(modBus);
        sk.realms.elite.trial.client.TrialClient.init(modBus);
        sk.realms.elite.client.review.ReviewCapture.initIfEnabled();
    }
}

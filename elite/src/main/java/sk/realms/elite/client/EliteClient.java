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
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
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

    public static void init(IEventBus modBus) {
        EliteNetwork.onSwarm = Swarm::play;
        EliteNetwork.onLook = Looks::set;
        EliteNetwork.onShift = Metamorph::ready;
        sk.realms.economy.client.motion.Motions.stance(Poise::of);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, Metamorph::tick);
        EliteNetwork.onPage = MidnightPage::set;
        sk.realms.economy.client.PaperScreen.secret = MidnightPage.PAGE;
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(EliteContent.MENU.get(), EliteScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(EliteContent.MEETING.get(), MeetingScreen::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(EliteContent.MOTH.get(), InsectRenderer::new);
            e.registerEntityRenderer(EliteContent.BUTTERFLY.get(), InsectRenderer::new);
            e.registerEntityRenderer(EliteContent.BROOD.get(), BroodRenderer::new);
            e.registerEntityRenderer(EliteContent.ECHO.get(), sk.realms.economy.client.people.PersonRenderer::new);
            e.registerBlockEntityRenderer(sk.realms.elite.astral.AstralContent.FURNITURE.get(), context -> new HallRenderer());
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
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent.class, e -> e.registerSkyboxRenderer(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "astral"), new AstralSky()));
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY_CHANGE));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new Looks()));
        // Častice kŕdľa vytvára Swarm sám; tu si len vezme ich obrázky.
        modBus.addListener(RegisterParticleProvidersEvent.class, e -> {
            e.registerSpriteSet(EliteContent.SWARM_MOTH.get(), sprites -> {
                Swarm.moths = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
            e.registerSpriteSet(EliteContent.SWARM_BUTTERFLY.get(), sprites -> {
                Swarm.butterflies = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
            e.registerSpriteSet(EliteContent.SWARM_FX.get(), sprites -> {
                Swarm.fx = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
        });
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
        sk.realms.elite.trial.client.TrialClient.init(modBus);
        sk.realms.elite.client.review.ReviewCapture.initIfEnabled();
    }
}

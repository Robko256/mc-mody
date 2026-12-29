package sk.realms.religion.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import sk.realms.economy.client.HubPages;
import sk.realms.economy.client.ui.Skin;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.economy.content.CentralSeat;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.net.CultNetwork;

/** Klientska registrácia (len na klientovi). */
public final class CultClient {
    private CultClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsReligion.MODID, path); }

    public static final KeyMapping VOICE = new KeyMapping("key.realms_religion.voice", GLFW.GLFW_KEY_K, KeyMapping.Category.GAMEPLAY);

    public static void init(IEventBus modBus) {
        String t = "realms_religion.tab.";
        HubPages.section("cult", "realms_religion.hub.part", HubPages.item("realms_religion", "crypt_seal"), Skin.ELITE, 40);
        HubPages.window("realms_religion.hub", "cult", HubPages.item("realms_religion", "crypt_seal"))
                .tab(t + "cult", HubPages.item("realms_religion", "crypt_seal")).tab(t + "people", HubPages.icon("people")).tab(t + "ready", HubPages.icon("star"))
                .tab(t + "orders", HubPages.icon("scroll")).tab(t + "archive", HubPages.icon("key")).tab(t + "cocoons", HubPages.icon("people")).tab(t + "night", HubPages.icon("star"));
        HubPages.section("church", "realms_religion.church.part", HubPages.icon("cross"), Skin.OATH, 41);
        HubPages.window("realms_religion.church.hub", "church", HubPages.icon("cross"))
                .tab("realms_religion.church.tab.church", HubPages.icon("people")).tab("realms_religion.church.tab.parish", HubPages.icon("star"))
                .tab("realms_religion.church.tab.votes", HubPages.icon("scroll")).tab("realms_religion.church.tab.sins", HubPages.icon("key"));
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(VOICE));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            while (VOICE.consumeClick()) if (Minecraft.getInstance().screen == null) ClientPacketDistributor.sendToServer(new CultNetwork.Voice());
        });
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(CultContent.MENU.get(), CultScreen::new);
            e.register(CultContent.CHURCH_MENU.get(), ChurchScreen::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CultContent.CULTIST.get(), CultistRenderer::new);
            e.registerEntityRenderer(CultContent.COCOON.get(), CocoonRenderer::new);
            e.registerEntityRenderer(CultContent.COURIER.get(), CourierRenderer::new);
            e.registerEntityRenderer(CultContent.TOWNSMAN.get(), TownsmanRenderer::new);
            e.registerEntityRenderer(CultContent.CLERIC.get(), sk.realms.economy.client.people.PersonRenderer<sk.realms.religion.content.Cleric>::new);
            e.registerBlockEntityRenderer(CultContent.FURNITURE.get(), context -> new FurnitureRenderer());
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            var p = Minecraft.getInstance().player;
            if (!e.isUseItem() || p == null || !(p.getVehicle() instanceof CentralSeat seat) || !p.level().getBlockState(BlockPos.containing(seat.getX(), seat.getY() - .5, seat.getZ())).is(CultContent.THRONE)) return;
            e.setCanceled(true);
            e.setSwingHand(false);
            ClientPacketDistributor.sendToServer(new CultNetwork.Leave());
        });
        sk.realms.religion.client.review.ReviewCapture.initIfEnabled();
    }
}

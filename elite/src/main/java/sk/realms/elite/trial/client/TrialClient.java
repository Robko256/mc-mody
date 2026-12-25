package sk.realms.elite.trial.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.trial.TrialNetwork;

/** Kláves a okno výberu členov (len na klientovi). */
public final class TrialClient {
    /** Komu okno nepatrí, tomu server neodpovie. */
    public static final KeyMapping KEY = new KeyMapping("key.realms_elite.members", GLFW.GLFW_KEY_N, KeyMapping.Category.GAMEPLAY);

    private TrialClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(Trial.MENU.get(), TrialScreen::new));
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            while (KEY.consumeClick()) if (Minecraft.getInstance().screen == null) send(TrialNetwork.Action.OPEN, 0);
        });
    }

    static void send(TrialNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(new TrialNetwork.Request(action.ordinal(), number)); }
}

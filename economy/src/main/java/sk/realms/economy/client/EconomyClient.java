package sk.realms.economy.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.economy.content.EconomyContent;

/** Klientska registrácia (len na klientovi). */
public final class EconomyClient {
    private EconomyClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(EconomyContent.COUNTER_MENU.get(), CounterScreen::new));
        sk.realms.economy.client.review.ReviewCapture.initIfEnabled();
    }
}

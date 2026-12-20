package sk.realms.economy.api;

import net.neoforged.bus.api.Event;
import sk.realms.economy.core.EconomicEvent;

/**
 * Udalosť na {@code NeoForge.EVENT_BUS} pri každej novej ekonomickej udalosti. Na ňu sa neskôr napojí
 * mestská nástenka, noviny, magazín a iné moduly REALMS (bez čítania cudzích SavedData).
 */
public final class EconomicEventPosted extends Event {
    private final EconomicEvent event;

    public EconomicEventPosted(EconomicEvent event) {
        this.event = event;
    }

    public EconomicEvent event() {
        return event;
    }
}

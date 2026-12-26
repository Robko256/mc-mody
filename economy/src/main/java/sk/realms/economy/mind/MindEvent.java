package sk.realms.economy.mind;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/** Čo sa zmenilo v živote človeka. {@code GONE} = zomrel alebo navždy odišiel; myseľ v tej chvíli ešte existuje. {@code SWAYED} = niekto mu zmenil emócie mocou, {@code ORDERED} = pán mu dal príkaz, {@code KILLED} = niekto ho zabil, {@code ERASED} = zmizol a nikto si naňho nespomenie; na posledné dve zomrie aj v mode, ktorému patrí. */
public final class MindEvent extends Event {
    public enum Kind { GONE, BOUND, FREED, SWAYED, ORDERED, KILLED, ERASED }

    private final MinecraftServer server;
    private final UUID person;
    private final Kind kind;

    public MindEvent(MinecraftServer server, UUID person, Kind kind) {
        this.server = server;
        this.person = person;
        this.kind = kind;
    }

    public MinecraftServer server() { return server; }
    public UUID person() { return person; }
    public Kind kind() { return kind; }
}

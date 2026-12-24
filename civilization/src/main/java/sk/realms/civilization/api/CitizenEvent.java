package sk.realms.civilization.api;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/**
 * Zmena v evidencii obyvateľov, posiela sa na {@code NeoForge.EVENT_BUS} až po zápise. Mod, ktorý si o ľuďoch vedie vlastné
 * údaje (viera, mana, občianstvo), podľa nej záznam založí, presunie alebo zmaže; kľúčom je {@code person().id()}.
 */
public final class CitizenEvent extends Event {
    public enum Kind { ARRIVED, BORN, MOVED, LEFT, DIED }

    private final MinecraftServer server;
    private final CivilizationApi.Person person;
    private final Kind kind;

    public CitizenEvent(MinecraftServer server, CivilizationApi.Person person, Kind kind) {
        this.server = server;
        this.person = person;
        this.kind = kind;
    }

    public MinecraftServer server() { return server; }
    public CivilizationApi.Person person() { return person; }
    public Kind kind() { return kind; }
    /** Človek už v osade nie je. */
    public boolean gone() { return kind == Kind.LEFT || kind == Kind.DIED; }
}

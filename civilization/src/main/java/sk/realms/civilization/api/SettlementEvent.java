package sk.realms.civilization.api;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;
import org.jspecify.annotations.Nullable;

/** Založené sídlo a dokončená alebo zbúraná budova; posiela sa na {@code NeoForge.EVENT_BUS}. */
public final class SettlementEvent extends Event {
    public enum Kind { FOUNDED, BUILT, RAZED }

    private final MinecraftServer server;
    private final CivilizationApi.SettlementInfo settlement;
    private final CivilizationApi.@Nullable Building building;
    private final Kind kind;

    public SettlementEvent(MinecraftServer server, CivilizationApi.SettlementInfo settlement, CivilizationApi.@Nullable Building building, Kind kind) {
        this.server = server;
        this.settlement = settlement;
        this.building = building;
        this.kind = kind;
    }

    public MinecraftServer server() { return server; }
    public CivilizationApi.SettlementInfo settlement() { return settlement; }
    /** Len pri {@code BUILT} a {@code RAZED}. */
    public CivilizationApi.@Nullable Building building() { return building; }
    public Kind kind() { return kind; }
}

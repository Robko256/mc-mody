package sk.realms.elite.api;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

import java.util.List;
import java.util.UUID;

/**
 * Verejné rozhranie Elity pre ďalšie mody (Religion, Magic). Volať len na serveri. Kto v Elite sedí, je tajomstvo: výsledok
 * týchto volaní nesmie odísť klientovi, ktorý do Elity nepatrí. Supreme tu nie je a nebude.
 */
public final class EliteApi {
    /** Stále ID božskej domény podľa pozície; prázdne = doména ešte nie je určená (docs/religion/03, cirkev Elity). */
    private static final String[] DOMAINS = {"authority", "", "", "", "", "", ""};

    private EliteApi() {
    }

    /** Pozícia hráča v Elite (0 = zakladateľ), alebo −1. */
    public static int seat(MinecraftServer server, UUID player) { return EliteService.order(server).seats.indexOf(player.toString()); }

    public static boolean member(MinecraftServer server, UUID player) { return seat(server, player) >= 0; }

    /** Kto drží pozíciu; {@code null} = voľná. */
    public static @Nullable UUID holder(MinecraftServer server, int seat) {
        Order o = EliteService.order(server);
        return seat < 0 || seat >= o.seats.size() || o.seats.get(seat).isEmpty() ? null : UUID.fromString(o.seats.get(seat));
    }

    public static String domain(int seat) { return seat < 0 || seat >= DOMAINS.length ? "" : DOMAINS[seat]; }

    /** Miesta sveta s tým, čo ich ľudia cítia a či tam drží vplyv Elity. */
    public static List<Influence.Place> places(MinecraftServer server) { return Influence.places(server); }

    /**
     * Skutočný zásah člena (odpoveď na prosbu veriacich): pokoj alebo strach na celé miesto. Stojí hmyz z palice ako v okne
     * Elity; bez neho sa nestane nič a cirkev nesmie zásah predstierať.
     */
    public static Influence.Refusal sway(ServerPlayer member, String place, boolean calm) { return Influence.sway(member, place, calm ? Order.BUTTERFLY : Order.MOTH); }
}

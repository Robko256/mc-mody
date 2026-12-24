package sk.realms.civilization.api;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Pravidlá inštitúcie (prístav, lodenica, kostol, fakulta, úrad), ktoré dodá ďalší mod. Civilization budovu postaví, obsadí
 * ľuďmi a vyplatí im mzdu; čo sa v nej deje, určujú tieto metódy. Všetky sa volajú na serveri. Výnimka v cudzom mode sa
 * zapíše do logu a osadu nezastaví.
 */
public interface InstitutionRules {
    /** Vypne základné správanie Civilization (rybolov, útecha, prednášky, vybavovanie). */
    default boolean replaces() { return false; }

    /** Raz za herný deň pre každú obsadenú budovu; {@code staff} = kto v nej dnes robí. */
    default void day(MinecraftServer server, CivilizationApi.Building building, List<CivilizationApi.Person> staff) {
    }

    /** Hráč klikol na pult budovy. {@code true} = mod otvoril vlastnú obrazovku. */
    default boolean open(ServerPlayer player, CivilizationApi.Building building) { return false; }

    /** Najviac dva krátke riadky na stránku pracoviska. */
    default List<Component> lines(MinecraftServer server, CivilizationApi.Building building) { return List.of(); }
}

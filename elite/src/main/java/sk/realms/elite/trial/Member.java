package sk.realms.elite.trial;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Čo musí naprogramovaný člen Elity vedieť, aby si ho zakladateľ mohol vyskúšať. Všetko beží na serveri. */
public interface Member {
    /** Zakladateľ preberá pozíciu: vydaj artefakt. Vráti {@code false}, ak to nejde. */
    boolean enter(ServerPlayer sp);

    /** Zakladateľ odchádza (môže byť aj odpojený): odvolaj, čo je vo svete, a zober artefakt. */
    void leave(MinecraftServer server);

    /** Otvorí vlastné okno člena. */
    void open(ServerPlayer sp);

    /** Kto pozíciu drží podľa vlastného záznamu člena; {@code null} = nikto. */
    @Nullable UUID holder(MinecraftServer server);

    /** Zvolená farebná podoba; počet podôb je daný vzhľadmi v {@link Trial#LOOKS}. */
    default int color(MinecraftServer server) { return 0; }

    default void color(ServerPlayer sp, int color) { }

    /** Podoba, ktorá sa mení aj inak než farbou (aspekty Vládcu svorky); −1 = podľa farby. */
    default int look(MinecraftServer server) { return -1; }
}

package sk.realms.elite.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.reign.client.Morphs;

/**
 * Premena členov Elity medzi podobami. Telo sa mení morfingom ({@link Morphs}) ako u Argosa, každý člen má vlastnú farbu kože, pohyb a zvuk.
 * Je to len obraz; kto má akú podobu a moc, určuje server.
 */
public final class Metamorph {
    /** Ako sa člen mení: animácia a zvuk {@code premena_<key>} a farba, ktorá ide po hrane kože. */
    public enum Style {
        NECRO("necro", 0xD03040), TEAL("necro", 0x3FD8D0), DIMEN("dimen", 0x6FA0FF), PRIZRAK("prizrak", 0xE6E0FF),
        ARCHITEKT("architekt", 0x7FF0E6), SUDCA("sudca", 0xFFD870), SVORKA("svorka", 0xFF8A3A);

        public final String key;
        final int edge;

        Style(String key, int edge) {
            this.key = key;
            this.edge = edge;
        }
    }

    /** Komu server ohlásil premenu; ďalšia správa o podobe ju spustí. */
    private static final Map<UUID, Integer> READY = new ConcurrentHashMap<>();

    private Metamorph() {
    }

    /** Spôsob premeny podľa podoby člena; {@code null} = zakladateľ, jeho agenti a civil. */
    public static @Nullable Style style(int look) {
        return switch (look) {
            case 2 -> Style.NECRO;
            case 3 -> Style.TEAL;
            case 4 -> Style.DIMEN;
            case 5 -> Style.PRIZRAK;
            case 9 -> Style.ARCHITEKT;
            case 10 -> Style.SUDCA;
            default -> look >= 23 && look <= 28 ? Style.SVORKA : null;
        };
    }

    public static void ready(UUID who) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) READY.put(who, mc.player.tickCount);
    }

    static void changed(UUID who, int from, int to) {
        Minecraft mc = Minecraft.getInstance();
        if (from == to || mc.player == null) return;
        Integer told = READY.remove(who);
        if (told == null || Math.abs(mc.player.tickCount - told) > 20) return;
        Style style = style(to) != null ? style(to) : to == -1 ? style(from) : null;
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(who);
        if (style == null || p == null) return;
        Morphs.member(p, style(from) == null ? -1 : from, to, style.edge, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "premena_" + style.key));
        mc.level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "premena." + style.key)), SoundSource.PLAYERS, 1, 1, false);
    }

    static void clear() { READY.clear(); }
}

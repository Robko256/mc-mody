package sk.realms.religion.world;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import sk.realms.religion.content.Courier;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.God;

/** List od pápeža, nech je boh kdekoľvek: najviac jedna mora za deň, v nej všetko dôležité naraz. */
public final class Mail {
    private static final int LINES = 4;

    private Mail() {
    }

    public static void send(ServerPlayer god, God kind, List<Component> letter) {
        if (letter.isEmpty()) return;
        List<Component> last = List.copyOf(letter.size() > LINES ? letter.subList(letter.size() - LINES, letter.size()) : letter);
        ServerLevel level = god.level();
        Courier m = CultContent.COURIER.get().create(level, EntitySpawnReason.EVENT);
        if (m == null) {
            last.forEach(god::sendSystemMessage);
            return;
        }
        m.god = god.getUUID();
        m.letter = last;
        m.kind(kind);
        // Priletí spredu zhora, aby ju bolo vidieť prichádzať; cez steny prejde.
        Vec3 look = Vec3.directionFromRotation(0, god.getYRot()), from = god.getEyePosition().add(look.scale(11)).add(-look.z * 4, 5, look.x * 4);
        m.snapTo(from.x, from.y, from.z, 0, 0);
        level.addFreshEntity(m);
    }
}

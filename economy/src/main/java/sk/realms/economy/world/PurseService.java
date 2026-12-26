package sk.realms.economy.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.net.PurseHud;

/** Peniaze stále na obrazovke. Zostatok je z účtovnej knihy, uložený je len zostatok na začiatku dňa kvôli dennej zmene. */
public final class PurseService {
    private static final String DAY = "realms_purse_day", START = "realms_purse_start";
    /** Ako často sa zostatok porovná (tiky); posiela sa, len keď sa zmenil. */
    public static final int EVERY = 10;
    private static final Map<UUID, PurseHud> SENT = new HashMap<>();

    private PurseService() {
    }

    public static PurseHud of(ServerPlayer p) {
        long balance = EconomyService.account(p).balance(), day = EconomyService.day(p.level().getServer());
        CompoundTag kept = GuideTrack.kept(p);
        if (kept.getLongOr(DAY, -1) != day) {
            GuideTrack.keep(p, t -> {
                t.putLong(DAY, day);
                t.putLong(START, balance);
            });
            return new PurseHud(balance, 0);
        }
        return new PurseHud(balance, balance - kept.getLongOr(START, balance));
    }

    public static void tick(ServerPlayer p) {
        if (p.connection == null || !p.connection.hasChannel(PurseHud.TYPE)) return;
        PurseHud now = of(p);
        if (!now.equals(SENT.put(p.getUUID(), now))) PacketDistributor.sendToPlayer(p, now);
    }

    public static void forget(UUID player) { SENT.remove(player); }
}

package sk.realms.elite.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.core.Order;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.Mights;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/**
 * Most do Civilization (docs/civilization/40): obyvatelia môžu po Elite pátrať a tajná strana EliNews hovorí členom, kto to je a kto sa
 * na nich chystá. Načíta sa len vtedy, keď Civilization v hre je.
 */
public final class CivilizationLink {
    private static final int LINES = 2;

    private CivilizationLink() {
    }

    public static void init() {
        CivilizationApi.setCircle(new CivilizationApi.Circle() {
            @Override
            public boolean active(MinecraftServer server) { return EliteService.order(server).founder() != null; }

            @Override
            public boolean member(MinecraftServer server, UUID player) { return CivilizationLink.member(server, player); }

            @Override
            public void tale(ServerPlayer hero, String tale, String moment, Vec3 at) { CivilizationLink.tale(hero, moment, at); }
        });
        Mights.hollowed = CivilizationLink::hollowed;
        EliteApi.addPage(CivilizationLink::lines);
    }

    private static boolean member(MinecraftServer server, UUID player) {
        if (EliteService.order(server).isFounder(player)) return true;
        for (int i = 0; i < Order.SEATS; i++) if (player.equals(Trial.holder(server, i))) return true;
        return false;
    }

    /**
     * Koho moc Hollow vznikla z Etelinho smútku (docs/civilization/41): kto jej ho vrátil, cíti pri každom ďalšom človeku to, čo ona.
     * Kto jej vzal aj zvyšok, vyprázdni ľudí na štyri týždne.
     */
    private static int hollowed(ServerPlayer p) {
        for (CivilizationApi.Story s : CivilizationApi.tales(p.level().getServer())) {
            if (!s.key().equals("etela") || !p.getUUID().equals(s.hero())) continue;
            if (s.end().equals("taken")) return 28;
            if (s.end().equals("returned")) {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2, false, false, false));
            }
        }
        return 7;
    }

    /** Obraz k chvíľam príbehu: mory nesú smútok tam, kam patrí. Pri „noticed“ ho priletí obzrieť jediná a zmizne. */
    private static void tale(ServerPlayer p, String moment, Vec3 at) {
        ServerLevel level = p.level();
        Vec3 chest = p.position().add(0, 1.2, 0);
        switch (moment) {
            case "truth" -> Arcana.burst(level, Act.MORA, chest.x, chest.y, chest.z, 7, 0.4);
            case "returned" -> {
                for (int i = -1; i < 2; i++) Arcana.fly(level, chest.add(i * .4, i * .2, 0), at, Act.MORA);
                Arcana.burst(level, Act.MORA, at.x, at.y, at.z, 9, 0.4);
            }
            case "taken" -> {
                for (int i = -1; i < 2; i++) Arcana.fly(level, at.add(i * .4, i * .2, 0), chest, Act.MORA);
                Arcana.burst(level, Act.MORA, chest.x, chest.y, chest.z, 9, 0.4);
            }
            case "noticed" -> Arcana.fly(level, at.add(p.getLookAngle().scale(6)).add(0, 2, 0), at.add(p.getLookAngle()), Act.MORA);
            default -> { }
        }
    }

    private static List<Component> lines(MinecraftServer server) {
        List<Component> out = new ArrayList<>();
        for (CivilizationApi.Whisper w : CivilizationApi.whispers(server)) {
            if (out.size() == LINES) break;
            String key = "realms_elite.press.people." + w.kind();
            out.add(w.kind().equals("seeker") ? Component.translatable(key, w.name(), w.town(), w.progress()) : Component.translatable(key, w.name(), w.town(), w.about()));
        }
        return out;
    }
}

package sk.realms.religion.church;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;

/** Rehole a exorcista vo svete (docs/religion/06): kláštor, chudobní, vyšetrovanie, školy a obrad nad akumom. */
public final class Orders {
    /** Od akej sily zlého pocitu si benediktíni človeka vezmú; koľkým pomôžu františkáni za deň. */
    private static final int HURT = 40, FED = 5;
    private static final double NEAR = 3.5;

    private Orders() {
    }

    /** K tomuto človeku sa Argos nedostane: je v kláštore. */
    public static boolean sheltered(MinecraftServer server, UUID who) { return ChurchService.church(server).retreat(who.toString()) != null; }

    /** Žiak jezuitov: vôľu mu nezlomí. */
    public static boolean schooled(MinecraftServer server, UUID who) {
        Church church = ChurchService.church(server);
        Church.House h = church.house(Church.Order.JESUIT);
        return h != null && CivilizationApi.person(server, who).map(p -> p.settlement().toString().equals(h.town)).orElse(false);
    }

    private static void tell(MinecraftServer server, String key, Object... args) {
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (EliteService.founder(p)) p.sendSystemMessage(Component.translatable("realms_religion.church." + key, args).withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    private static int pain(MinecraftServer server, UUID who, long day) {
        Mind m = Minds.of(server, who);
        int worst = 0;
        for (Emotion e : Emotion.values()) if (!e.good) worst = Math.max(worst, m.level(e, day));
        return worst;
    }

    private static List<CivilizationApi.Person> hurting(MinecraftServer server, UUID town, long day) {
        return CivilizationApi.people(server, town).stream().filter(p -> p.adult() && p.species().isEmpty() && Folk.find(server, p.id()) != null)
                .sorted(Comparator.<CivilizationApi.Person>comparingInt(p -> -pain(server, p.id(), day)).thenComparing(p -> p.id().toString())).toList();
    }

    // ------------------------------------------------------------------ deň

    public static void daily(MinecraftServer server) {
        Church church = ChurchService.church(server);
        long day = ChurchService.day(server);
        List<String> towns = ChurchService.parishes(server).stream().map(p -> p.town().toString()).toList();
        Church.House founded = church.establish(towns, day);
        if (founded != null) {
            ChurchService.Parish p = ChurchService.parish(server, UUID.fromString(founded.town));
            if (p != null) church.record("house", p.name(), founded.order.key(), day);
        }
        church.rest();
        church.release(day);
        for (ChurchService.Parish p : ChurchService.parishes(server)) {
            String town = p.town().toString();
            if (church.has(Church.Order.BENEDICTINE, town)) {
                for (var x : hurting(server, p.town(), day)) {
                    if (pain(server, x.id(), day) < HURT) break;
                    if (ReignService.reign(server).of(x.id()) == null) church.take(town, x.id().toString(), day);
                }
                for (Church.Retreat r : church.retreats) if (r.town.equals(town)) Minds.edit(server, UUID.fromString(r.who)).soothe(30, day);
            }
            if (church.has(Church.Order.FRANCISCAN, town)) hurting(server, p.town(), day).stream().limit(FED).forEach(x -> {
                Minds.edit(server, x.id()).soothe(20, day);
                CivilizationApi.cheer(server, x.id(), 3);
            });
        }
        investigate(server, church);
        ChurchData.get(server).setDirty();
    }

    /** Dominikáni: kto z Argosových je v ich meste, o tom vedia a druh akumy zapíšu do archívu pre exorcistov. */
    private static void investigate(MinecraftServer server, Church church) {
        Church.House h = church.house(Church.Order.DOMINICAN);
        if (h == null) return;
        boolean found = false;
        for (Reign.Servant s : ReignService.reign(server).servants) {
            FormEntity body = ReignService.body(s);
            BlockPos at = body == null ? BlockPos.containing(s.x, s.y, s.z) : body.blockPosition();
            var town = CivilizationApi.settlementAt(server, at).orElse(null);
            if (town == null || !town.id().toString().equals(h.town)) continue;
            found = true;
            if (s.akuma > 0) for (Church.Exorcist e : church.exorcists) church.learn(e, s.demon().key());
        }
        if (!found) return;
        church.suspicion = Math.min(100, church.suspicion + 10);
        tell(server, "news.inquiry");
    }

    // ------------------------------------------------------------------ sekunda: obrad nad akumom

    /** Akuma v meste, nad ktorým sa dá modliť: hotové telo v tom istom svete. */
    private static Reign.@Nullable Servant akuma(MinecraftServer server, ServerLevel level, UUID town) {
        for (Reign.Servant s : ReignService.reign(server).servants) {
            if (s.akuma <= 0) continue;
            FormEntity body = ReignService.body(s);
            if (body != null && body.level() == level && CivilizationApi.settlementAt(server, body.blockPosition()).map(x -> x.id().equals(town)).orElse(false)) return s;
        }
        return null;
    }

    public static void second(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Church church = ChurchService.church(server);
        long day = ChurchService.day(server);
        retreat(server, church);
        for (ChurchService.Parish p : ChurchService.parishes(server)) {
            Reign.Servant s = akuma(server, level, p.town());
            if (s == null) {
                Church.Exorcist e = church.exorcist(p.town().toString());
                if (e != null) e.target = e.seconds = 0;
                continue;
            }
            Church.Exorcist e = church.appoint(p.town().toString(), day, ChurchService::name);
            if (e == null || e.fallen) continue;
            // Už cestou k akume má cieľ, inak by ho ChurchLife odpratal skôr, než dôjde.
            if (e.target != s.id) {
                e.target = s.id;
                e.seconds = 0;
            }
            Cleric body = ChurchLife.exorcist(level, p, e, ReignService.body(s).blockPosition());
            if (body == null) continue;
            exorcise(server, level, church, e, body, s);
        }
    }

    private static void exorcise(MinecraftServer server, ServerLevel level, Church church, Church.Exorcist e, Cleric body, Reign.Servant s) {
        FormEntity foe = ReignService.body(s);
        Vec3 at = foe.position();
        if (body.position().distanceTo(at) > NEAR + 1) {
            body.getNavigation().moveTo(at.x, at.y, at.z, 0.7);
            return;
        }
        body.getNavigation().stop();
        body.getLookControl().setLookAt(foe);
        String key = s.demon().key();
        boolean done = church.pray(e, s.id, key);
        // Kruh svetla okolo akumu a svätožiara nad exorcistom: modely v pohybe, nie častice.
        if (done || e.seconds % 3 == 1) {
            Arcana.ring(level, at.add(0, 0.1, 0), Act.SVATOZIARA, 2.2);
            Arcana.burst(level, Act.KRIZ, body.getX(), body.getY() + 2.3, body.getZ(), 1, 0);
            level.playSound(null, body.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 0.8F, 1.4F);
        }
        if (!done) {
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                if (EliteService.founder(p) && p.distanceToSqr(at) < 64 * 64)
                    p.sendOverlayMessage(Component.translatable("realms_religion.church.exorcism.on", Component.translatable("realms_elite.akuma." + key), e.seconds, Church.prayer(e, key)));
            return;
        }
        Component name = Component.translatable("realms_elite.akuma." + key);
        ReignService.end(server, s, Map.of());
        var town = CivilizationApi.settlement(server, UUID.fromString(e.town)).orElse(null);
        church.record("exorcism", town == null ? "" : town.name(), e.name, ChurchService.day(server));
        tell(server, "news.exorcism", Folk.name(e.name), name);
        ChurchData.get(server).setDirty();
    }

    /** Argos udrel exorcistu. */
    public static void struck(MinecraftServer server, UUID town, ServerPlayer by) {
        Church church = ChurchService.church(server);
        Church.Exorcist e = church.exorcist(town.toString());
        if (e == null || e.fallen) return;
        church.interrupt(e);
        by.sendOverlayMessage(Component.translatable("realms_religion.church.exorcism.broken", e.doubt, Church.BROKEN));
        ChurchData.get(server).setDirty();
    }

    /** Argos sa ho dotkne, keď pochybuje: odvtedy je jeho. */
    public static boolean claim(MinecraftServer server, UUID town, ServerPlayer by) {
        Church church = ChurchService.church(server);
        Church.Exorcist e = church.exorcist(town.toString());
        if (e == null || !EliteService.acting(by) || !church.turn(e, ChurchService.day(server))) return false;
        tell(server, "news.fallen", Folk.name(e.name));
        ChurchData.get(server).setDirty();
        return true;
    }

    /** Kto je v kláštore, chodí cez deň do kostola: tam ho nájdeš. */
    private static void retreat(MinecraftServer server, Church church) {
        long time = server.overworld().getOverworldClockTime() % 24_000;
        if (time < 7_000 || time >= 11_000 || server.getTickCount() % 1_200 >= 20) return;
        for (ChurchService.Parish p : ChurchService.parishes(server)) {
            List<UUID> in = new ArrayList<>();
            for (Church.Retreat r : church.retreats) if (r.town.equals(p.town().toString())) in.add(UUID.fromString(r.who));
            if (!in.isEmpty() && p.desk() != null) CivilizationApi.assemble(server, p.town(), "confession", in, p.desk(), 0, 40);
        }
    }
}

package sk.realms.elite.supreme;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.world.EliteService;

/**
 * Úvodná scéna: nový svet, tma, Dvor a hráč na hviezde. Supreme mu dá mory a tým aj celú moc, povie, kedy ho začne zaujímať, a odvráti sa.
 * Koniec je na jednom mieste ({@link #finish}); čo má prísť po nej, sa pripojí cez {@link #after}.
 */
public final class Prologue {
    /** Zábery pre klienta. */
    public static final int END = 0, DARK = 1, STAR = 2, ARRIVAL = 3, FACE = 4, GIFT = 5, ARGOS = 6, LEAVING = 7, OUT = 8;

    /** Čo sa kedy stane: tik, záber (0 = nemení sa), veta (prázdna = žiadna) a ako dlho svieti. */
    private record Beat(int at, int shot, String line, int ticks) {
    }

    private static final List<Beat> BEATS = List.of(
            new Beat(0, DARK, "", 0), new Beat(20, 0, "before", 80), new Beat(110, STAR, "", 0), new Beat(170, 0, "worlds", 90),
            new Beat(270, ARRIVAL, "", 0), new Beat(330, 0, "last", 90), new Beat(430, FACE, "need", 100), new Beat(540, GIFT, "take", 60),
            new Beat(640, ARGOS, "", 0), new Beat(690, 0, "argos", 90), new Beat(790, 0, "yours", 90), new Beat(890, LEAVING, "wealth", 120), new Beat(1020, OUT, "", 0));
    /** Kedy sa hráč ocitne na Dvore, kedy sa z neho stane Argos a kedy je koniec. */
    private static final int MOVE = 40, CHANGE = 625, LAST = 1050;
    private static final List<Consumer<ServerPlayer>> AFTER = new ArrayList<>();
    private static @Nullable UUID who;
    private static int age, waiting;
    /** Hrá sa sama len v skutočnom novom svete; pri testoch a snímaní nie. */
    public static boolean auto = System.getProperties().stringPropertyNames().stream().noneMatch(p -> p.startsWith("realms.review."));

    private Prologue() {
    }

    /** Čo má nadviazať na scénu, keď hráč stojí späť vo svete ako Argos. */
    public static void after(Consumer<ServerPlayer> next) { AFTER.add(next); }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> {
            who = null;
            waiting = 0;
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp) || who != null) return;
            MinecraftServer server = sp.level().getServer();
            Supreme s = SupremeService.supreme(server);
            boolean fresh = auto && SupremeConfig.prologue() && !(server instanceof GameTestServer) && server.overworld().getGameTime() < 1200 && EliteService.order(server).founder() == null
                    && (PowerService.operator(sp) || server.isSingleplayerOwner(sp.nameAndId()));
            if (s.met || !fresh && !s.begun) return;
            // Hra ešte skladá svet a iné módy hráča presúvajú; dovtedy je tma.
            SupremeNetwork.send(sp, new SupremeNetwork.Scene(DARK));
            who = sp.getUUID();
            age = -30;
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> { if (e.getEntity().getUUID().equals(who)) who = null; });
        bus.addListener(LivingIncomingDamageEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer sp && playing(sp)) e.setCanceled(true); });
    }

    public static boolean playing(ServerPlayer sp) { return sp.getUUID().equals(who); }

    static int where(ServerPlayer sp) { return age >= 270 && age < 890 ? SupremeNetwork.NEAR : SupremeNetwork.FAR; }

    /** Spustí scénu; dá sa aj zopakovať príkazom, vtedy hráč nič nestratí. */
    public static boolean start(ServerPlayer sp) {
        Order o = EliteService.order(sp.level().getServer());
        if (who != null || sp.level().getServer().getLevel(AstralService.ASTRAL) == null || o.founder() != null && !EliteService.acting(sp)) return false;
        if (o.founder() != null && sk.realms.elite.reign.Possession.away(sp)) return false;
        who = sp.getUUID();
        age = -1;
        sp.closeContainer();
        return true;
    }

    public static void skip(ServerPlayer sp) { if (playing(sp) && age > MOVE) age = Math.max(age, LAST - 12); }

    static void tick(MinecraftServer server) {
        ServerPlayer sp = who == null ? null : server.getPlayerList().getPlayer(who);
        if (sp == null) return;
        age++;
        Supreme s = SupremeService.supreme(server);
        for (Beat b : BEATS) if (b.at == age) {
            if (b.shot > 0) SupremeNetwork.send(sp, new SupremeNetwork.Scene(b.shot));
            if (!b.line.isEmpty()) {
                List<String> words = b.line.equals("wealth") ? List.of("supreme.prologue." + b.line, String.format(java.util.Locale.ROOT, "%,d", SupremeConfig.rules().wealth()).replace(',', ' ')) : List.of("supreme.prologue." + b.line);
                SupremeNetwork.send(sp, new SupremeNetwork.Line(words, b.ticks, -1));
                if (b.at > MOVE) sp.level().playSound(null, sp.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.6F, 0.5F);
            }
        }
        if (age == MOVE) {
            s.begun = true;
            s.home = sp.level().dimension().identifier().toString();
            s.homeAt = new double[] {sp.getX(), sp.getY(), sp.getZ(), sp.getYRot()};
            SupremeService.dirty(server);
            // Pri opakovaní začne znova ako obyčajný človek.
            if (EliteService.founder(sp)) {
                EliteService.member(sp).magic = false;
                EliteService.dirty(server);
            }
            stand(server, sp);
            if (EliteService.founder(sp)) EliteService.apply(sp, false, 0, -1);
        }
        if (age > MOVE && age < LAST) {
            if (!SupremeService.onStar(sp, 0.7)) stand(server, sp);
            SupremeService.sight(sp);
        }
        if (age == CHANGE) become(server, sp);
        if (age >= LAST) finish(server, sp);
    }

    private static void stand(MinecraftServer server, ServerPlayer sp) { AstralService.go(sp, server.getLevel(AstralService.ASTRAL), SupremeService.STAR, 180); }

    private static void become(MinecraftServer server, ServerPlayer sp) {
        if (EliteService.order(server).founder() == null) EliteService.appoint(sp);
        if (EliteService.acting(sp) && !EliteService.magic(sp)) EliteService.change(sp);
    }

    /** Jediný koniec scény, aj preskočenej: hráč je Argos, stojí tam, odkiaľ prišiel, a Supreme si ho odteraz nevšíma. */
    static void finish(MinecraftServer server, ServerPlayer sp) {
        Supreme s = SupremeService.supreme(server);
        if (EliteService.order(server).founder() == null) EliteService.appoint(sp);
        if (EliteService.founder(sp) && !EliteService.magic(sp)) {
            EliteService.member(sp).magic = true;
            EliteService.member(sp).transformed = true;
            EliteService.dirty(server);
        }
        s.met = true;
        s.begun = false;
        who = null;
        ServerLevel to = s.home.isEmpty() ? server.overworld() : server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(s.home)));
        Vec3 at = s.homeAt.length == 4 ? new Vec3(s.homeAt[0], s.homeAt[1], s.homeAt[2]) : Vec3.atBottomCenterOf(server.overworld().getRespawnData().pos());
        AstralService.go(sp, to == null ? server.overworld() : to, at, s.homeAt.length == 4 ? (float) s.homeAt[3] : 0);
        EliteService.restore(sp);
        SupremeService.dirty(server);
        SupremeNetwork.send(sp, new SupremeNetwork.Scene(END));
        SupremeService.sight(sp);
        AFTER.forEach(a -> a.accept(sp));
    }
}

package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.world.EliteService;

/**
 * Argus a Possession: Argos vidí očami služobníka alebo človeka, v ktorom spí mora, a telo služobníka vie sám viesť. Jeho vlastné telo
 * zatiaľ stojí doma ({@link Possession#leave}). Hráč je počas toho divák, ktorého hra nesie s telom, preto nič neruší a nedá sa zasiahnuť;
 * pôvodný herný režim je v zázname a vráti sa aj po páde servera.
 */
public final class Eyes {
    /** Kým sa telo služobníka po presune objaví vo svete (tiky). */
    private static final int WAIT = 100, HIT = 10;
    private static int since, struck;
    private static boolean seen;

    private Eyes() {
    }

    static void reset() {
        since = struck = 0;
        seen = false;
    }

    /** Služobník, na ktorého sa práve pozerá alebo ho vedie. */
    public static @Nullable Servant servant(ServerPlayer sp) { return Possession.mode(sp) < Reign.WATCH ? null : ReignService.reign(sp.level().getServer()).servant(Possession.away(sp.level().getServer()).servant); }

    /** Človek so spiacou morou, cez ktorého sa práve pozerá. */
    public static @Nullable UUID sleeper(ServerPlayer sp) {
        if (Possession.mode(sp) != Reign.WATCH) return null;
        String who = Possession.away(sp.level().getServer()).person;
        return who.isEmpty() ? null : UUID.fromString(who);
    }

    static Refusal enter(ServerPlayer sp, Servant s, int mode) {
        MinecraftServer server = sp.level().getServer();
        if (!s.magic) return Refusal.NO_TARGET;
        if (mode == Reign.STEER && s.down > 0) return Refusal.RESTING;
        if (mode == Reign.STEER && s.halted) return Refusal.HALTED;
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null) return Refusal.NO_PLACE;
        FormEntity b = ReignService.body(s);
        Refusal r = enter(sp, mode, level, b != null ? b.position() : new Vec3(s.x, s.y, s.z));
        if (r != Refusal.NONE) return r;
        Possession.away(server).servant = s.id;
        if (mode == Reign.STEER) ReignService.reign(server).driven = true;
        ReignService.dirty(server);
        look(server, sp);
        sp.sendOverlayMessage(Component.translatable(mode == Reign.STEER ? "realms_elite.reign.driving" : "realms_elite.reign.watching", ReignService.name(s)));
        return Refusal.NONE;
    }

    /** Očami človeka, v ktorom spí mora. */
    static Refusal enter(ServerPlayer sp, Flock.Sleeper z) {
        MinecraftServer server = sp.level().getServer();
        UUID who = UUID.fromString(z.person);
        Folk.Where w = Folk.where(server, who);
        net.minecraft.world.entity.Mob m = w == null ? Beasts.find(server, who) : null;
        ServerLevel level = m != null ? (ServerLevel) m.level() : w == null ? null : server.getLevel(w.level());
        if (level == null) return Refusal.NO_PERSON;
        Refusal r = enter(sp, Reign.WATCH, level, m != null ? m.position() : w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos()));
        if (r != Refusal.NONE) return r;
        Possession.away(server).person = z.person;
        look(server, sp);
        sp.sendOverlayMessage(Component.translatable("realms_elite.reign.watching", Folk.name(z.name)));
        return Refusal.NONE;
    }

    private static Refusal enter(ServerPlayer sp, int mode, ServerLevel level, Vec3 at) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (sk.realms.elite.astral.Meeting.host(sp)) return Refusal.BUSY;
        Reign.Away a = Possession.away(server);
        if (a != null && a.mode < Reign.WATCH) return Refusal.BUSY;
        if (a == null) a = Possession.leave(sp, mode);
        else free(server, a);
        a.mode = mode;
        a.servant = 0;
        a.person = "";
        since = server.getTickCount();
        seen = false;
        sp.setCamera(sp);
        sp.setGameMode(GameType.SPECTATOR);
        if (sp.level() != level || sp.position().distanceToSqr(at) > 32 * 32) AstralService.go(sp, level, at, sp.getYRot());
        EliteService.restore(sp);
        return Refusal.NONE;
    }

    private static void free(MinecraftServer server, Reign.Away a) {
        Servant s = ReignService.reign(server).servant(a.servant);
        if (s == null) return;
        s.driven = false;
        FormEntity b = ReignService.body(s);
        if (b != null) b.steer(null);
    }

    static void leave(ServerPlayer sp, @Nullable Servant s, Reign.Away a) {
        if (s != null) free(sp.level().getServer(), a);
        if (a.mode < Reign.WATCH) return;
        sp.setCamera(sp);
        sp.setGameMode(GameType.byId(a.game < 0 ? 0 : a.game));
    }

    /** Telo, ktorého očami sa pozerá. */
    private static @Nullable Entity eyes(MinecraftServer server, Reign.Away a) {
        if (a.servant != 0) {
            Servant s = ReignService.reign(server).servant(a.servant);
            FormEntity b = s == null ? null : ReignService.body(s);
            return b == null && s != null ? ReignService.embody(server, s) : b;
        }
        Folk.Where w = a.person.isEmpty() ? null : Folk.where(server, UUID.fromString(a.person));
        if (w == null) return a.person.isEmpty() ? null : Beasts.find(server, UUID.fromString(a.person));
        return w.body() == null || w.body().isRemoved() ? null : w.body();
    }

    private static void look(MinecraftServer server, ServerPlayer sp) {
        Reign.Away a = Possession.away(server);
        Entity body = eyes(server, a);
        if (body == null || body.level() != sp.level()) return;
        seen = true;
        if (sp.getCamera() != body) sp.setCamera(body);
        Servant s = ReignService.reign(server).servant(a.servant);
        if (s != null && a.mode == Reign.STEER) {
            s.driven = true;
            if (body instanceof FormEntity b) {
                b.setTarget(null);
                b.getNavigation().stop();
                b.steer(new FormEntity.Steer(b.getYRot(), b.getXRot(), Vec3.ZERO, false, false));
            }
        }
        PlumeNetwork.near(body, new PlumeNetwork.Fx(s != null && s.being ? PlumeNetwork.GAZE_BLUE : PlumeNetwork.GAZE, body.getId(), 30));
    }

    static void tick(ServerPlayer sp, Reign.Away a) {
        MinecraftServer server = sp.level().getServer();
        int now = server.getTickCount();
        Servant s = ReignService.reign(server).servant(a.servant);
        boolean lost = a.servant != 0 && (s == null || !s.magic || a.mode == Reign.STEER && (s.down > 0 || s.halted));
        // Zakrádanie hra v tele diváka chápe ako odchod: kamera je zrazu zase jeho.
        if (lost || seen && sp.getCamera() == sp) {
            Possession.back(server);
            return;
        }
        if (sp.getCamera() == sp || now % 20 == 0) look(server, sp);
        if (!seen && now - since > WAIT) {
            Possession.back(server);
            sp.sendOverlayMessage(Component.translatable("realms_elite.reign.refusal.no_person"));
            return;
        }
        if (s != null && ReignService.body(s) instanceof FormEntity b) {
            s.level = ReignService.id((ServerLevel) b.level());
            s.x = b.getX();
            s.y = b.getY();
            s.z = b.getZ();
            s.health = Math.max(1, Math.round(b.getHealth() * 100 / b.getMaxHealth()));
        }
    }

    /** Čo hráč stláča, kým vedie cudzie telo. */
    public static void steer(ServerPlayer sp, float yaw, float pitch, int keys) {
        Servant s = Possession.mode(sp) == Reign.STEER ? servant(sp) : null;
        FormEntity b = s == null ? null : ReignService.body(s);
        if (b == null || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        int ahead = (keys & 1) - (keys >> 1 & 1), side = (keys >> 2 & 1) - (keys >> 3 & 1);
        b.steer(new FormEntity.Steer(yaw, Math.clamp(pitch, -90, 90), new Vec3(side, 0, ahead), (keys & 16) != 0, (keys & 32) != 0));
        MinecraftServer server = sp.level().getServer();
        if ((keys & 64) == 0 || server.getTickCount() - struck < HIT) return;
        struck = server.getTickCount();
        b.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        LivingEntity at = Possession.target(b, b.sight(), 3.5 + b.getBbWidth());
        if (at != null && b.canAttack(at)) b.doHurtTarget((ServerLevel) b.level(), at);
    }

    /** Moc vedeného tela na to, na čo sa pozerá. */
    static Refusal power(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = servant(sp);
        FormEntity b = s == null ? null : ReignService.body(s);
        if (b == null) return Refusal.NO_TARGET;
        LivingEntity at = Possession.target(b, b.sight(), 40);
        return s.ruled() ? Sentis.decree(server, s, at) : Refusal.NO_POWER;
    }

    /** Argus: ten, na koho sa díva; inak prvý, a kým sa pozerá, vždy ďalší. */
    static Refusal argus(ServerPlayer sp, int by) {
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        int mode = Possession.mode(sp);
        if (mode < Reign.WATCH && Possession.target(sp, Flock.Might.ARGUS.reach) instanceof LivingEntity at) {
            if (ReignService.of(at) instanceof Servant s) return enter(sp, s, Reign.WATCH);
            UUID who = Folk.of(at);
            if (who != null && f.sleeper(who.toString()) != null) return enter(sp, f.sleeper(who.toString()));
            // Očami tvora sa pozrie aj bez môry v ňom.
            if (Beasts.is(at)) return enter(sp, f.sleeper(at.getUUID().toString()) instanceof Flock.Sleeper z ? z : Flock.Sleeper.of(at.getUUID().toString(), Beasts.name(at)));
        }
        List<Object> all = new ArrayList<>();
        for (Servant s : ReignService.reign(server).servants) if (s.magic) all.add(s);
        all.addAll(f.sleepers);
        if (all.isEmpty()) return Refusal.NO_EYES;
        int at = -1;
        Reign.Away a = Possession.away(server);
        if (a != null) for (int i = 0; i < all.size(); i++) if (all.get(i) instanceof Servant s ? s.id == a.servant : ((Flock.Sleeper) all.get(i)).person.equals(a.person)) at = i;
        Refusal last = Refusal.NO_EYES;
        for (int k = 1; k <= all.size(); k++) {
            Object next = all.get(Math.floorMod(at + k * by, all.size()));
            last = next instanceof Servant s ? enter(sp, s, Reign.WATCH) : enter(sp, (Flock.Sleeper) next);
            if (last == Refusal.NONE) return last;
        }
        return last;
    }

    /** Possession: vstúpi do tela, cez ktoré sa pozerá alebo na ktoré sa díva; keď také nie je, do najbližšieho. */
    static Refusal possess(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = servant(sp);
        if (s == null && Possession.mode(sp) < Reign.WATCH && Possession.target(sp, Flock.Might.ARGUS.reach) instanceof LivingEntity at) s = ReignService.of(at);
        if (s == null && Possession.mode(sp) < Reign.WATCH && Possession.target(sp, Flock.Might.ARGUS.reach) instanceof LivingEntity at && Beasts.is(at)) return Mights.wear(sp, (net.minecraft.world.entity.Mob) at);
        if (s == null) for (Servant x : ReignService.reign(server).servants) {
            if (!x.magic || x.halted || x.down > 0) continue;
            if (s == null || far(sp, x) < far(sp, s)) s = x;
        }
        return s == null ? Refusal.NO_EYES : enter(sp, s, Reign.STEER);
    }

    private static double far(ServerPlayer sp, Servant s) { return s.level.equals(ReignService.id(sp.level())) ? sp.distanceToSqr(s.x, s.y, s.z) : Double.MAX_VALUE; }

    /** Ako keby to napísal do rozhovoru (skúšky a snímky). */
    public static boolean speak(ServerPlayer sp, String text) { return said(sp, text); }

    /** Po Intrusion sa vráti tam, odkiaľ sa s ním rozprával. */
    public static void resume(ServerPlayer sp, int servant, int mode) {
        Servant s = ReignService.reign(sp.level().getServer()).servant(servant);
        if (s != null) enter(sp, s, mode);
    }

    /** Čo povie, kým sa pozerá: so služobníkom sa rozpráva v Intrusion, človek so spiacou morou to počuje ako vlastnú myšlienku. */
    static boolean said(ServerPlayer sp, String text) {
        if (Possession.mode(sp) < Reign.WATCH) return false;
        MinecraftServer server = sp.level().getServer();
        Servant s = servant(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.meeting.says", Component.translatable("realms_elite.meeting.voice"), text).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        if (s == null) return true;
        int mode = Possession.mode(sp);
        Possession.back(server);
        command(sp, s, text);
        // Keď sa Intrusion neotvorí, ostane tam, kde bol; slová aj tak počul.
        if (sk.realms.elite.astral.Meeting.begin(sp, s, mode) != sk.realms.elite.astral.Meeting.Refusal.NONE) resume(sp, s.id, mode);
        return true;
    }

    /** Slová, ktoré služobník počuje v mysli, vykoná jeho telo vo svete; mieri na to, na čo sa práve pozerá. */
    public static void command(ServerPlayer sp, Servant s, String text) {
        MinecraftServer server = sp.level().getServer();
        String t = java.text.Normalizer.normalize(text.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        LivingEntity at = ReignService.body(s) instanceof FormEntity l ? Possession.target(l, l.getViewVector(1), 48) : null;
        String id = at == null ? "" : at instanceof ServerPlayer || Folk.of(at) == null ? at.getUUID().toString() : Folk.of(at).toString(), name = at == null ? "" : at.getDisplayName().getString();
        Refusal r;
        if (t.contains("utoc") || t.contains("znic") || t.contains("chyt")) r = ReignService.order(server, s, Reign.Order.ATTACK, id, name);
        else if (t.contains("moc")) r = ReignService.order(server, s, Reign.Order.USE, id, name);
        else if (t.contains("straz") || t.contains("stoj") || t.contains("cakaj")) r = ReignService.order(server, s, Reign.Order.GUARD, "", "");
        else if (t.contains("pod") || t.contains("ku mne")) r = ReignService.order(server, s, Reign.Order.FOLLOW, "", "");
        else if (t.contains("volno") || t.contains("zi si")) r = ReignService.order(server, s, Reign.Order.LIVE, "", "");
        else return;
        if (r == Refusal.NONE) sp.sendOverlayMessage(Component.translatable("realms_elite.reign.heard", ReignService.name(s)));
        else Plumes.say(sp, r);
    }
}

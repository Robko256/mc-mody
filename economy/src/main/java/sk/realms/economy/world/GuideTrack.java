package sk.realms.economy.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.net.GuideHud;

/**
 * Ďalší krok hráča: jeden krok sprievodcu, ktorý má stále pred očami (pás na obrazovke, značka vo svete, prvá strana zápisníka).
 * Hra sleduje cestu, ktorú si hráč zvolil (aj takú, ktorú by mu sama ešte neponúkla); bez voľby prvú odomknutú s nesplneným krokom.
 * Uložené je meno cesty, vypnutie pásu a kroky, ktoré si hráč odškrtol sám.
 */
public final class GuideTrack {
    private static final String TRACK = "realms_guide_track", HIDE = "realms_guide_hide", MARKS = "realms_guide_marks";
    /** Ako často sa stav hráča prepočíta (tiky). */
    public static final int EVERY = 40;
    private static final Map<UUID, GuideHud> SENT = new HashMap<>();

    /** @param step {@code null} = kapitola je hotová */
    public record Now(Guide.Chapter chapter, Guide.@Nullable Step step, int done, int all) {
    }

    private GuideTrack() {
    }

    static CompoundTag kept(ServerPlayer p) { return p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG); }

    static void keep(ServerPlayer p, java.util.function.Consumer<CompoundTag> change) {
        CompoundTag t = kept(p);
        change.accept(t);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, t);
    }

    /** Cesta, ktorú si hráč sám zvolil; prázdne = vyberá hra. */
    public static String chosen(ServerPlayer p) { return kept(p).getStringOr(TRACK, ""); }

    public static boolean hidden(ServerPlayer p) { return kept(p).getBooleanOr(HIDE, false); }

    public static void choose(ServerPlayer p, String chapter) {
        Guide.Chapter c = Guide.chapter(chapter);
        if (c != null && !visible(c, p)) return;
        keep(p, t -> t.putString(TRACK, c == null ? "" : chapter));
        tick(p);
    }

    /** Tajnú kapitolu (Elita, kult) nevidí ten, komu nepatrí. */
    private static boolean visible(Guide.Chapter c, ServerPlayer p) { return Guide.chapters(p).contains(c); }

    /** Či si hráč krok odškrtol sám. */
    public static boolean marked(ServerPlayer p, Guide.Chapter c, Guide.Step s) { return kept(p).getCompoundOrEmpty(MARKS).contains(c.key() + "." + s.key()); }

    /** Hráč si krok odškrtne, keď ho spravil inak, než hra čaká; druhý raz odškrtnutie zruší. {@code id} = „kapitola|krok“. */
    public static void mark(ServerPlayer p, String id) {
        int cut = id.indexOf('|');
        Guide.Chapter c = cut < 0 ? null : Guide.chapter(id.substring(0, cut));
        if (c == null || !visible(c, p)) return;
        for (Guide.Step s : c.steps()) {
            if (!s.key().equals(id.substring(cut + 1)) || s.done() == null) continue;
            String key = c.key() + "." + s.key();
            keep(p, t -> {
                CompoundTag marks = t.getCompoundOrEmpty(MARKS);
                if (marks.contains(key)) marks.remove(key);
                else marks.putBoolean(key, true);
                t.put(MARKS, marks);
            });
            tick(p);
        }
    }

    public static void hide(ServerPlayer p, boolean hide) {
        keep(p, t -> t.putBoolean(HIDE, hide));
        tick(p);
    }

    public static Now of(Guide.Chapter c, ServerPlayer p) {
        int done = 0, all = 0;
        Guide.Step next = null;
        for (Guide.Step s : c.steps()) {
            int state = Guide.state(c, s, p);
            if (state == Guide.INFO) continue;
            all++;
            if (state == Guide.DONE) done++;
            else if (next == null) next = s;
        }
        return new Now(c, next, done, all);
    }

    /** Krok, ktorý má hráč práve pred sebou; {@code null}, keď je všetko odomknuté hotové. */
    public static @Nullable Now now(ServerPlayer p) {
        Guide.Chapter mine = Guide.chapter(chosen(p));
        if (mine != null && visible(mine, p)) {
            Now n = of(mine, p);
            if (n.step() != null) return n;
        }
        for (Guide.Chapter c : Guide.chapters()) {
            if (!Guide.unlocked(c, p)) continue;
            Now n = of(c, p);
            if (n.step() != null) return n;
        }
        return null;
    }

    /** Otvorí okno, v ktorom sa robí ďalší krok danej cesty; {@code id} = „kapitola“ alebo „kapitola|krok“. */
    public static void act(ServerPlayer p, String id) {
        int cut = id.indexOf('|');
        Guide.Chapter c = Guide.chapter(cut < 0 ? id : id.substring(0, cut));
        if (c == null || !visible(c, p)) return;
        Guide.Step s = cut < 0 ? Guide.next(c, p) : c.steps().stream().filter(x -> x.key().equals(id.substring(cut + 1))).findFirst().orElse(null);
        if (s != null && s.open() != null) s.open().accept(p);
    }

    public static @Nullable BlockPos place(Guide.Step s, ServerPlayer p) {
        try {
            return s.where() == null ? null : s.where().apply(p);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Prepočíta krok hráča a pošle ho, len keď sa zmenil. */
    public static void tick(ServerPlayer p) {
        if (p.connection == null || !p.connection.hasChannel(GuideHud.TYPE)) return;
        Now n = hidden(p) ? null : now(p);
        GuideHud hud = GuideHud.NONE;
        if (n != null) {
            BlockPos at = place(n.step(), p);
            hud = new GuideHud(n.chapter().key(), n.step().key(), n.done(), n.all(), at != null, at == null ? BlockPos.ZERO : at, n.step().open() != null, "", "", "");
        }
        if (!hidden(p)) {
            var alerts = HubService.alerts(p);
            if (!alerts.isEmpty()) hud = hud.warn(alerts.getFirst().key(), alerts.getFirst().who());
        }
        GuideHud old = SENT.put(p.getUUID(), hud);
        if (hud.equals(old)) return;
        String finished = "";
        if (old != null && !old.chapter().isEmpty() && !(old.chapter().equals(hud.chapter()) && old.step().equals(hud.step())) && Guide.did(old.chapter(), old.step(), p)) {
            finished = old.chapter() + "." + old.step();
        }
        PacketDistributor.sendToPlayer(p, hud.with(finished));
    }

    public static void forget(UUID player) { SENT.remove(player); }
}

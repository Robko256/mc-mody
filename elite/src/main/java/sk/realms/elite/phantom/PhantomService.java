package sk.realms.elite.phantom;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.phantom.Phantom.Face;
import sk.realms.elite.phantom.Phantom.Refusal;
import sk.realms.elite.phantom.PhantomNetwork.Mask;
import sk.realms.elite.world.EliteService;

/** Pozícia Prízraka a kto čo o ňom vidí. Klamy rieši {@link Guile}. Klient dostane len obraz; práva, peniaze ani meno účtu sa nikdy nemenia. */
public final class PhantomService {
    private PhantomService() {
    }

    public static Phantom phantom(MinecraftServer server) { return PhantomSavedData.get(server).phantom(); }

    static void dirty(MinecraftServer server) { PhantomSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return phantom(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = phantom(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.phantom." + key, args)); }

    static String key(Refusal r) { return "refusal." + r.name().toLowerCase(java.util.Locale.ROOT); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        if (r != Refusal.NONE) say(sp, key(r));
        return r;
    }

    /** Dá sa tento hráč oklamať? Zakladateľ nikdy, Prízrak svoje klamy vidí. */
    static boolean deceived(ServerPlayer p) { return is(p) || !EliteService.founder(p); }

    /** Kult povedal, koľko hercov práve žije. */
    public static void actors(MinecraftServer server, int n) {
        Phantom p = phantom(server);
        if (p.actors == n) return;
        p.actors = n;
        dirty(server);
    }

    /** Človek mu požičal svoju tvár z vlastnej vôle. Vybraná tvár ostane; {@code false} = sieň je plná alebo človek nie je nablízku. */
    public static boolean lend(MinecraftServer server, UUID person) {
        Folk.Where w = Folk.where(server, person);
        if (w == null || w.body() == null) return false;
        Phantom p = phantom(server);
        int chosen = p.chosen;
        boolean ok = Guile.copy(server, w.body()) == Refusal.NONE;
        if (p.face(chosen) != null) p.chosen = chosen;
        return ok;
    }

    /** Vymyslené tváre: kto sú v očiach ľudí a ako sa volajú. */
    public static java.util.Map<String, String> roles(MinecraftServer server) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        for (Face f : phantom(server).faces) if (!f.stolen()) m.put(f.person, f.name);
        return m;
    }

    static void fooled(MinecraftServer server) {
        phantom(server).fooled++;
        dirty(server);
    }

    // ------------------------------------------------------------------ pozícia

    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Phantom p = phantom(server);
        Refusal r = p.appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        // Tri hotové životy na začiatok, aby si mal koho hrať hneď.
        if (p.faces.isEmpty()) {
            p.create("Matej Hruška", sk.realms.economy.people.Look.of(false, 1, 2, 1, 6, 0, 2, 1), 1, "trader");
            p.create("Ľudmila Sivá", sk.realms.economy.people.Look.of(true, 1, 1, 4, 12, 3, 0, 2), 3, "");
            p.create("Ctibor Vážny", sk.realms.economy.people.Look.of(false, 2, 0, 2, 10, 1, 3, 0), 2, "scholar");
            p.chosen = p.faces.getFirst().id;
        }
        dirty(server);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.phantom.appointed"));
        return r;
    }

    public static Refusal dismiss(MinecraftServer server) {
        ServerPlayer sp = player(server);
        Guile.reset();
        Refusal r = phantom(server).dismiss();
        if (r != Refusal.NONE) return r;
        dirty(server);
        if (sp != null) {
            show(sp);
            hud(sp);
        }
        return r;
    }

    // ------------------------------------------------------------------ čo kto vidí

    /** Pošle všetkým, ako má Prízrak vyzerať. */
    static void show(ServerPlayer sp) {
        for (ServerPlayer to : sp.level().getServer().getPlayerList().getPlayers()) show(sp, to);
    }

    static void show(ServerPlayer sp, ServerPlayer to) {
        Face f = is(sp) ? phantom(sp.level().getServer()).worn() : null;
        boolean hidden = is(sp) && Guile.hidden();
        if (f == null) PhantomNetwork.send(to, new Mask(sp.getUUID(), hidden && deceived(to) ? Mask.HIDDEN : 0, "", 0, 1, ""));
        // Zakladateľ vidí skutočného hráča a vedľa mena, za koho sa vydáva.
        else if (!deceived(to)) PhantomNetwork.send(to, new Mask(sp.getUUID(), Mask.TRUTH, f.name, 0, 1, ""));
        else PhantomNetwork.send(to, new Mask(sp.getUUID(), Mask.FACE | (hidden ? Mask.HIDDEN : 0), f.name, f.look, f.stage, f.garb));
    }

    public static void hud(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Phantom p = phantom(server);
        Face f = p.worn();
        PhantomNetwork.send(sp, new PhantomNetwork.Hud(p.is(sp.getUUID()) ? p.selected.ordinal() : -1, Guile.waits(sp), Guile.lasts(server), f == null ? "" : f.name));
    }

    /** Pre ľudí je prestrojený Prízrak naozaj tá osoba: pamätajú si ju a majú k nej vlastnú dôveru. */
    static Minds.@Nullable Guise guise(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Phantom p = phantom(server);
        Face f = p.is(sp.getUUID()) ? p.worn() : null;
        if (f == null) return null;
        if (!p.spoke) {
            p.spoke = true;
            dirty(server);
        }
        return new Minds.Guise(f.person, Folk.name(f.name).getString());
    }
}

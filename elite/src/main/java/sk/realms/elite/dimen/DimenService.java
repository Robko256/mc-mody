package sk.realms.elite.dimen;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.dimen.Dimen.Refusal;
import sk.realms.elite.world.EliteService;

/** Pozícia Dimenzionistu, kotvy a navštívené svety. Moci rieši {@link Powers}, brány {@link Gates}. O všetkom rozhoduje server. */
public final class DimenService {
    private DimenService() {
    }

    public static Dimen dimen(MinecraftServer server) { return DimenSavedData.get(server).dimen(); }

    /** Kult povedal, koľko strážcov brán práve žije. */
    public static void guards(MinecraftServer server, int n) {
        Dimen d = dimen(server);
        if (d.guards == n) return;
        d.guards = n;
        dirty(server);
    }

    static void dirty(MinecraftServer server) { DimenSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return dimen(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = dimen(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.dimen." + key, args)); }

    static String key(Refusal r) { return "refusal." + r.name().toLowerCase(java.util.Locale.ROOT); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        if (r != Refusal.NONE) say(sp, key(r));
        return r;
    }

    /** Zakladateľa nemožno zavrieť, vyhnať ani vymeniť. */
    static boolean untouchable(LivingEntity e) { return e instanceof ServerPlayer sp && EliteService.founder(sp); }

    static String world(Level level) { return level.dimension().identifier().toString(); }

    static @Nullable ServerLevel level(MinecraftServer server, String world) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(world))); }

    // ------------------------------------------------------------------ pozícia

    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Dimen d = dimen(server);
        Refusal r = d.appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        dirty(server);
        astrolabe(sp);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.dimen.appointed"));
        return r;
    }

    /** Uvoľní pozíciu. Sieť brán ostáva stáť, kým ju neprevezme ďalší. */
    public static Refusal dismiss(MinecraftServer server) {
        ServerPlayer sp = player(server);
        Powers.reset();
        Gates.unfold(server);
        Refusal r = dimen(server).dismiss();
        if (r != Refusal.NONE) return r;
        dirty(server);
        if (sp != null) {
            sp.getInventory().clearOrCountMatchingItems(s -> s.is(DimenContent.ASTROLABE.get()), -1, sp.inventoryMenu.getCraftSlots());
            hud(sp);
        }
        return r;
    }

    /** Astroláb je len mapa: stratený sa dá vziať znova, v cudzej ruke mlčí. */
    public static Refusal astrolabe(ServerPlayer sp) {
        if (!is(sp)) return Refusal.NOT_YOURS;
        if (sp.getInventory().contains(s -> s.is(DimenContent.ASTROLABE.get()))) return Refusal.ALREADY;
        ItemStack s = new ItemStack(DimenContent.ASTROLABE.get());
        if (!sp.getInventory().add(s)) return Refusal.NO_ROOM;
        return Refusal.NONE;
    }

    public static void hud(ServerPlayer sp) {
        Dimen d = dimen(sp.level().getServer());
        DimenNetwork.send(sp, new DimenNetwork.Hud(d.is(sp.getUUID()) ? d.selected.ordinal() : -1, Powers.waits(sp.level().getServer()), d.load()));
    }

    // ------------------------------------------------------------------ kotvy a svety

    static void anchor(ServerLevel level, BlockPos pos, boolean stands) {
        Dimen d = dimen(level.getServer());
        String spot = Dimen.spot(world(level), pos.getX(), pos.getY(), pos.getZ());
        if (stands ? d.anchors.add(spot) : d.anchors.remove(spot)) dirty(level.getServer());
    }

    static boolean anchored(ServerLevel level, double x, double y, double z) { return dimen(level.getServer()).anchored(world(level), x, y, z); }

    static void visited(ServerPlayer sp) {
        if (sp.level().dimension() != Level.OVERWORLD && dimen(sp.level().getServer()).visit(sp.getUUID(), world(sp.level()))) dirty(sp.level().getServer());
    }

    /** Bol hráč v tomto svete? Staré postavy to dokážu aj úspechom z hry. */
    static boolean knows(ServerPlayer sp, String world) {
        MinecraftServer server = sp.level().getServer();
        if (dimen(server).knows(sp.getUUID(), world)) return true;
        String advancement = world.equals("minecraft:the_nether") ? "story/enter_the_nether" : world.equals("minecraft:the_end") ? "story/enter_the_end" : null;
        if (advancement == null) return false;
        var holder = server.getAdvancements().get(Identifier.withDefaultNamespace(advancement));
        return holder != null && sp.getAdvancements().getOrStartProgress(holder).isDone();
    }
}

package sk.realms.elite.architect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.monster.Ravager;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.Architect.Refusal;
import sk.realms.elite.architect.Architect.Trace;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/** Architekt mysle na serveri: pozícia, čie myslenie sa dá osloviť, odpor a čo sa stane s novým dňom. */
public final class ArchitectService {
    private static final int FRIENDS = 8;

    private ArchitectService() {
    }

    public static Architect architect(MinecraftServer server) { return ArchitectSavedData.get(server).architect(); }

    public static void dirty(MinecraftServer server) { ArchitectSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return architect(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = architect(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static String key(Refusal r) { return "refusal." + r.name().toLowerCase(Locale.ROOT); }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.architect." + key, args)); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        say(sp, key(r));
        return r;
    }

    // ------------------------------------------------------------------ pozícia

    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Refusal r = architect(server).appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        dirty(server);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.architect.appointed"));
        return r;
    }

    public static Refusal dismiss(MinecraftServer server) {
        ServerPlayer sp = player(server);
        Psyche.stop(server);
        Refusal r = architect(server).dismiss();
        if (r != Refusal.NONE) return r;
        dirty(server);
        if (sp != null) {
            hud(sp);
            ArchitectNetwork.send(sp, new ArchitectNetwork.Sight(-1, List.of()));
        }
        return r;
    }

    public static void hud(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Architect a = architect(server);
        ArchitectNetwork.send(sp, new ArchitectNetwork.Hud(a.is(sp.getUUID()) ? a.selected.ordinal() : -1, Psyche.waits(sp), Psyche.lasts(server), a.command.ordinal()));
    }

    // ------------------------------------------------------------------ mysle

    /** Človek REALMS so záznamom mysle; {@code null} = niekto iný. */
    static @Nullable UUID person(@Nullable Entity e) { return e == null || e instanceof ServerPlayer ? null : Folk.of(e); }

    /** Odpor tvorov bez záznamu mysle. Niečo sa hýbe v každej hlave: nemŕtvy a zviera sa takmer nebránia, bossa nezlomí nikto; −1 = vec bez hlavy. */
    static int instinct(Entity e) {
        if (e instanceof net.minecraft.world.entity.decoration.ArmorStand || !(e instanceof net.minecraft.world.entity.LivingEntity)) return -1;
        if (e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss || e instanceof net.minecraft.world.entity.monster.warden.Warden) return 100;
        if (e instanceof Ravager) return 50;
        if (e instanceof Raider r) return r.isPatrolLeader() ? 60 : 45;
        if (e instanceof PiglinBrute) return 65;
        if (e instanceof AbstractPiglin) return 40;
        if (e instanceof EnderMan) return 65;
        if (e instanceof AbstractVillager) return 30;
        if (e instanceof net.minecraft.world.entity.animal.golem.AbstractGolem) return 50;
        return e.is(net.minecraft.tags.EntityTypeTags.UNDEAD) ? 10 : e instanceof net.minecraft.world.entity.monster.Enemy ? 25 : 5;
    }

    /** Koľko % odporu má táto bytosť práve teraz; −1 = nemá myseľ, do ktorej by sa dalo vstúpiť. */
    static int resistance(LivingEntity e) {
        UUID id = person(e);
        if (id == null) return instinct(e);
        MinecraftServer server = e.level().getServer();
        Mind m = Minds.of(server, id);
        boolean friend = false;
        if (!m.ties.isEmpty()) for (LivingEntity o : e.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(FRIENDS), x -> x != e)) {
            UUID other = o instanceof ServerPlayer p ? UUID.fromString(guise(p)) : person(o);
            if (other != null && m.tie(other.toString()).affection >= 20) friend = true;
        }
        return Architect.resistance(id, m, Minds.day(server), e.level().isDarkOutside(), friend);
    }

    private static String guise(ServerPlayer p) { return Minds.guise(p).id(); }

    /** Človeka drží vyššia moc (akuma Zakladateľa, veľkňaz), Architekt ju neprebije. */
    static boolean owned(MinecraftServer server, UUID id) { return Minds.of(server, id).grip != null; }

    /** Niekto mu už v hlave bol: puto, vnútená emócia alebo pozmenená spomienka. */
    static boolean touched(MinecraftServer server, UUID id) {
        Mind m = Minds.of(server, id);
        long day = Minds.day(server);
        return m.grip != null || m.feelings.stream().anyMatch(f -> f.held(day)) || m.memories.stream().anyMatch(x -> x.altered) || architect(server).trace(id.toString(), true) != null;
    }

    /** Do hlavy Zakladateľa sa nedostane nikto. */
    static boolean founder(Entity e) { return e instanceof ServerPlayer p && EliteService.founder(p); }

    // ------------------------------------------------------------------ sny a nový deň

    public static Refusal lay(ServerPlayer sp, UUID id, Dream d) {
        MinecraftServer server = sp.level().getServer();
        if (Folk.find(server, id) == null) return Refusal.NO_MIND;
        if (owned(server, id)) return Refusal.OWNED;
        Architect a = architect(server);
        // Kým človek nezaspal, môže mu sen prestavať.
        if (a.dreams.put(id.toString(), d.number()) == null) a.built++;
        a.laid.put(id.toString(), Minds.day(server));
        a.used |= 1 << Power.DREAM.ordinal();
        dirty(server);
        return Refusal.NONE;
    }

    /** Rovnaký sen pre všetkých, ktorí žijú na tom istom mieste ako {@code id}. Vráti, koľkým sa bude snívať. */
    public static int layCity(ServerPlayer sp, UUID id, Dream d) {
        MinecraftServer server = sp.level().getServer();
        Architect a = architect(server);
        long day = Minds.day(server);
        if (!sp.getAbilities().instabuild && a.city >= 0 && day - a.city < Architect.CITY_DAYS) return 0;
        int n = 0;
        for (UUID who : Influence.neighbours(server, id)) if (n < Architect.CITY && lay(sp, who, d) == Refusal.NONE) n++;
        if (n > 0) a.city = day;
        dirty(server);
        return n;
    }

    /** S novým dňom: dosnívané sny zanechajú pocit, staré zásahy pominú. */
    public static void dawn(MinecraftServer server) {
        Architect a = architect(server);
        long day = Minds.day(server);
        if (a.day == day) return;
        a.day = day;
        for (String who : new ArrayList<>(a.dreams.keySet())) {
            if (a.laid.getOrDefault(who, day) >= day) continue;
            Dream d = Dream.of(a.dreams.remove(who));
            a.laid.remove(who);
            UUID id = UUID.fromString(who);
            if (Folk.find(server, id) != null) Architect.wake(Minds.edit(server, id), d, "realms_elite.architect.memory.dream", "realms_elite.architect.memory.nightmare", day);
        }
        for (Trace t : new ArrayList<>(a.traces)) if (day >= t.until) a.undo(t, Minds.edit(server, UUID.fromString(t.who)), day);
        a.today.values().removeIf(d -> d < day);
        dirty(server);
    }
}

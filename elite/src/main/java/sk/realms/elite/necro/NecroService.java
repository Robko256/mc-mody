package sk.realms.elite.necro;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.necro.Necro.Refusal;
import sk.realms.elite.world.EliteService;

/** Čo Nekromant robí vo svete: pozícia, duše, Kosa a rozkazy. Vojakov riadi {@link NecroArmy}. O všetkom rozhoduje server. */
public final class NecroService {
    /** Duša čaká desať sekúnd; vidno ju na 32 blokov a vziať sa dá na 6. */
    public static final int SOUL_TICKS = 200, SOUL_SIGHT = 32, SOUL_REACH = 6;
    /** Kam dosiahne rozkaz k útoku. */
    public static final int COMMAND_REACH = 40;
    private static final int MAX_LOOSE = 48;
    private static final Identifier POWER = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "scythe");

    /** Voľná duša vo svete. Nie je bytosť a neukladá sa. */
    public record Loose(int id, ServerLevel level, Vec3 at, String name, boolean rare, Necro.@Nullable Kind kind, String type, int until) {
    }

    private static final List<Loose> SOULS = new ArrayList<>();
    /** Kto zomrel s Kosou pri sebe; dostane ju po oživení. */
    private static final Set<UUID> CARRIED = new HashSet<>();
    private static int nextSoul = 1;

    private NecroService() {
    }

    public static Necro necro(MinecraftServer server) { return NecroSavedData.get(server).necro(); }

    static void dirty(MinecraftServer server) { NecroSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return necro(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = necro(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.necro." + key, args)); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        if (r != Refusal.NONE) say(sp, "refusal." + r.name().toLowerCase(java.util.Locale.ROOT));
        return r;
    }

    public static void reset() {
        SOULS.clear();
        CARRIED.clear();
        NecroArmy.reset();
    }

    // ------------------------------------------------------------------ pozícia

    /** Operátor určí Nekromanta (dočasne, kým členstvo nezíska úrovňou v odvetví); dostane Kosu. */
    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Necro n = necro(server);
        Refusal r = n.appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        n.call(EconomyService.time(server), true);
        dirty(server);
        give(sp);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.necro.appointed"));
        return r;
    }

    public static Refusal dismiss(MinecraftServer server) {
        Necro n = necro(server);
        ServerPlayer sp = player(server);
        if (n.id() != null) NecroArmy.recallAll(server);
        Refusal r = n.dismiss();
        if (r != Refusal.NONE) return r;
        n.serial++;
        dirty(server);
        if (sp != null) {
            heft(sp);
            hud(sp);
        }
        return r;
    }

    public static Refusal color(ServerPlayer sp, int color) {
        MinecraftServer server = sp.level().getServer();
        necro(server).color = Math.floorMod(color, Necro.COLORS);
        dirty(server);
        NecroArmy.paint(server);
        hud(sp);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ dary kultu (docs/religion/05)

    /** Pripíše duše pozícii Nekromanta, aj keď ju práve nikto nedrží. */
    public static void offer(MinecraftServer server, int souls) {
        necro(server).offer(souls);
        changed(server);
    }

    /** Vzácna duša človeka, ktorý ju Nekromantovi zasvätil a zomrel; {@code false} = klietka je plná a rozpadla sa na obyčajné. */
    public static boolean offer(MinecraftServer server, String name) {
        boolean caged = necro(server).cage(name) == Refusal.NONE;
        if (!caged) necro(server).offer(Necro.RARE_WORTH);
        changed(server);
        return caged;
    }

    private static void changed(MinecraftServer server) {
        dirty(server);
        ServerPlayer sp = player(server);
        if (sp != null) hud(sp);
    }

    // ------------------------------------------------------------------ Kosa

    private static void give(ServerPlayer sp) {
        ItemStack s = ScytheItem.make(necro(sp.level().getServer()));
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    /** Privolá stratenú Kosu. Nový výtlačok zruší starý, nech je kdekoľvek. */
    public static Refusal call(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Necro n = necro(server);
        if (!n.is(sp.getUUID())) return Refusal.NOT_NECROMANCER;
        if (sp.getInventory().contains(s -> ScytheItem.valid(s, n))) return Refusal.ALREADY;
        Refusal r = n.call(EconomyService.time(server), false);
        if (r != Refusal.NONE) return r;
        dirty(server);
        give(sp);
        return r;
    }

    public static boolean armed(ServerPlayer sp) {
        Necro n = necro(sp.level().getServer());
        return n.is(sp.getUUID()) && ScytheItem.valid(sp.getMainHandItem(), n);
    }

    /** Sila Kosy platí len v ruke Nekromanta, holou rukou bije slabšie. V cudzej je to ťažký kov: neublíži a spomalí. */
    public static void heft(ServerPlayer sp) {
        boolean holds = sp.getMainHandItem().is(NecroContent.SCYTHE.get()), mine = holds && armed(sp);
        boolean bare = sp.getMainHandItem().isEmpty() && necro(sp.level().getServer()).is(sp.getUUID());
        power(sp, Attributes.ATTACK_DAMAGE, mine ? 11 : bare ? 6 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.ATTACK_SPEED, mine ? -2.8 : holds ? -3.4 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.ENTITY_INTERACTION_RANGE, mine ? 1.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.SWEEPING_DAMAGE_RATIO, mine ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
        power(sp, Attributes.MOVEMENT_SPEED, holds && !mine ? -0.15 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void power(ServerPlayer sp, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = sp.getAttribute(attribute);
        if (a == null) return;
        a.removeModifier(POWER);
        if (amount != 0) a.addOrUpdateTransientModifier(new AttributeModifier(POWER, amount, op));
    }

    static void carry(ServerPlayer sp) { CARRIED.add(sp.getUUID()); }

    static void respawned(ServerPlayer sp) {
        Necro n = necro(sp.level().getServer());
        if (CARRIED.remove(sp.getUUID()) && n.is(sp.getUUID()) && !sp.getInventory().contains(s -> ScytheItem.valid(s, n))) give(sp);
        heft(sp);
        hud(sp);
    }

    /** Želanie z ruky. Moc patrí Nekromantovi, nie Kose: rozkazuje, berie duše a posiela armádu aj s prázdnou rukou. */
    public static void wield(ServerPlayer sp, NecroNetwork.Action action, int number) {
        if (!sp.isAlive() || sp.isSpectator() || !necro(sp.level().getServer()).is(sp.getUUID())) return;
        switch (action) {
            case CLICK -> click(sp, false);
            case SNEAK_CLICK -> click(sp, true);
            case COMMAND -> command(sp, number);
            case RECALL -> NecroArmy.recallAll(sp.level().getServer());
            case OPEN -> NecroMenu.open(sp);
            default -> { }
        }
    }

    public static Refusal command(ServerPlayer sp, int number) {
        MinecraftServer server = sp.level().getServer();
        Necro n = necro(server);
        n.command = Necro.Command.values()[Math.floorMod(number, Necro.Command.values().length)];
        n.commanded = true;
        dirty(server);
        NecroArmy.ordered(sp);
        Motion.play(sp, Gesture.POVEL);
        say(sp, "command." + n.command.name().toLowerCase(java.util.Locale.ROOT) + ".said");
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.5F, 0.7F);
        hud(sp);
        return Refusal.NONE;
    }

    /** Klik Kosou: na dušu ju vezme (v zakrádaní vzkriesi vojaka), na bytosť pošle armádu (na vlastného vojaka v zakrádaní ho odvolá). */
    static void click(ServerPlayer sp, boolean sneaking) {
        Loose soul = aimed(sp);
        if (soul != null) {
            if (sneaking) raise(sp, soul);
            else take(sp, soul);
            return;
        }
        LivingEntity target = target(sp);
        if (target == null) return;
        Bond bond = Bond.of(target);
        if (bond != null && bond.owner().equals(sp.getUUID())) {
            if (sneaking) NecroArmy.recall(sp, bond.unit());
            return;
        }
        NecroArmy.attack(sp, target);
    }

    private static @Nullable LivingEntity target(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        HitResult wall = sp.level().clip(new ClipContext(eye, eye.add(look.scale(COMMAND_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? eye.add(look.scale(COMMAND_REACH)) : wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && !e.isSpectator() && e.isAlive(), 0.3F);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    // ------------------------------------------------------------------ duše

    /** Z ktorého druhu padlého vznikne ktorý vojak. */
    static Necro.@Nullable Kind raisable(EntityType<?> t) {
        if (t == EntityType.ZOMBIE || t == EntityType.HUSK) return Necro.Kind.ZOMBIE;
        if (t == EntityType.SKELETON || t == EntityType.STRAY || t == EntityType.BOGGED) return Necro.Kind.SKELETON;
        if (t == EntityType.DROWNED) return Necro.Kind.DROWNED;
        if (t == EntityType.SKELETON_HORSE) return Necro.Kind.SKELETON_HORSE;
        if (t == EntityType.PHANTOM) return Necro.Kind.PHANTOM;
        if (t == EntityType.WITHER_SKELETON) return Necro.Kind.WITHER_SKELETON;
        // Dedinčan a človek vstanú ako zombík, všetko ostatné vo vlastnom tele.
        if (t == EntityType.VILLAGER || t == EntityType.WANDERING_TRADER || BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace().startsWith("realms")) return Necro.Kind.ZOMBIE;
        return t == EntityType.PLAYER || t == EntityType.WITHER || t == EntityType.ENDER_DRAGON || t == EntityType.WARDEN || t == EntityType.ELDER_GUARDIAN ? null : Necro.Kind.OTHER;
    }

    /** Vzácne sú duše hráčov, obyvateľov, bossov a pomenovaných bytostí. */
    private static boolean rare(LivingEntity e) {
        EntityType<?> t = e.getType();
        return e instanceof Player || e.hasCustomName() || t == EntityType.WITHER || t == EntityType.ENDER_DRAGON || t == EntityType.WARDEN || t == EntityType.ELDER_GUARDIAN
                || BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace().equals("realms_civilization");
    }

    /** Bytosť zomrela na dohľad Nekromanta: jej duša desať sekúnd čaká. */
    static void died(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || e instanceof ArmorStand || Bond.of(e) != null) return;
        ServerPlayer sp = player(level.getServer());
        if (sp == null || sp == e || sp.level() != level || sp.distanceToSqr(e) > SOUL_SIGHT * SOUL_SIGHT || SOULS.size() >= MAX_LOOSE) return;
        Loose s = new Loose(nextSoul++, level, e.position().add(0, Math.min(1.1, e.getBbHeight() * 0.6), 0), e.getDisplayName().getString(), rare(e), e instanceof net.minecraft.world.entity.Mob ? raisable(e.getType()) : null, EntityType.getKey(e.getType()).toString(), level.getServer().getTickCount() + SOUL_TICKS);
        SOULS.add(s);
        NecroNetwork.send(sp, new NecroNetwork.Soul(s.id, s.at.x, s.at.y, s.at.z, s.rare, s.kind == null ? -1 : s.kind.ordinal(), SOUL_TICKS, necro(level.getServer()).color));
    }

    /** Padlý pod Kosou vstane hneď, bez duše vo svete; {@code true} = má nové telo alebo miesto v zálohe. */
    public static boolean reap(ServerPlayer sp, LivingEntity fallen) {
        MinecraftServer server = sp.level().getServer();
        Necro.Kind kind = fallen instanceof net.minecraft.world.entity.Mob ? raisable(fallen.getType()) : null;
        if (kind == null || rare(fallen) || Bond.of(fallen) != null) return false;
        Necro n = necro(server);
        Necro.Unit u = n.raise(kind, kind == Necro.Kind.OTHER ? EntityType.getKey(fallen.getType()).toString() : "", EconomyService.time(server));
        if (u == null) return false;
        SOULS.stream().filter(s -> s.at.distanceToSqr(fallen.position()) < 4 && !s.rare).findFirst().ifPresent(s -> gone(sp, s, true));
        if (NecroArmy.room(server, kind) == Refusal.NONE) NecroArmy.embody(sp, u, fallen.position(), true);
        dirty(server);
        hud(sp);
        return true;
    }

    public static List<Loose> souls() { return List.copyOf(SOULS); }

    private static void gone(ServerPlayer sp, Loose s, boolean taken) {
        SOULS.remove(s);
        NecroNetwork.send(sp, new NecroNetwork.Gone(s.id, taken));
    }

    /** Duša najbližšie k zameriavaču. */
    static @Nullable Loose aimed(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        Loose best = null;
        double bestOff = 0.9;
        for (Loose s : SOULS) {
            Vec3 d = s.at.subtract(eye);
            double along = d.dot(look);
            if (s.level != sp.level() || along < -0.5 || d.length() > SOUL_REACH) continue;
            double off = d.subtract(look.scale(Math.max(0, along))).length();
            if (off < bestOff) {
                bestOff = off;
                best = s;
            }
        }
        return best;
    }

    static Refusal take(ServerPlayer sp, Loose s) {
        MinecraftServer server = sp.level().getServer();
        Necro n = necro(server);
        if (s.rare) {
            Refusal r = n.cage(s.name);
            if (r != Refusal.NONE) {
                say(sp, "cage.full");
                return r;
            }
            say(sp, "soul.rare", s.name);
        } else {
            n.take();
            say(sp, "soul.taken", n.souls);
        }
        dirty(server);
        Motion.play(sp, Gesture.PRITIAHNI);
        gone(sp, s, true);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.4F, s.rare ? 0.6F : 1.1F);
        hud(sp);
        return Refusal.NONE;
    }

    /** Vzkriesi padlého tam, kde leží. Keď je armáda plná, ide rovno do zálohy. */
    static Refusal raise(ServerPlayer sp, Loose s) {
        MinecraftServer server = sp.level().getServer();
        if (s.kind == null || s.rare) {
            say(sp, "soul.not_undead");
            return Refusal.EMPTY;
        }
        long time = EconomyService.time(server);
        Necro n = necro(server);
        Necro.Unit u = n.raise(s.kind, s.kind == Necro.Kind.OTHER ? s.type : "", time);
        if (u == null) return refuse(sp, Refusal.FULL);
        dirty(server);
        Motion.play(sp, Gesture.ZDVIH);
        gone(sp, s, true);
        Refusal room = NecroArmy.room(server, s.kind);
        if (room == Refusal.NONE) NecroArmy.embody(sp, u, s.at.subtract(0, Math.min(1.1, 1), 0), true);
        else say(sp, "raised.reserve");
        hud(sp);
        return Refusal.NONE;
    }

    public static Refusal dissolve(ServerPlayer sp, int index) {
        MinecraftServer server = sp.level().getServer();
        Refusal r = necro(server).dissolve(index);
        dirty(server);
        hud(sp);
        return r;
    }

    // ------------------------------------------------------------------ chod

    static void hud(ServerPlayer sp) {
        Necro n = necro(sp.level().getServer());
        NecroNetwork.send(sp, n.is(sp.getUUID()) ? new NecroNetwork.Hud(n.command.ordinal(), n.color, n.souls, n.activePoints(), NecroConfig.personal(), n.cage.size()) : new NecroNetwork.Hud(-1, 0, 0, 0, 0, 0));
    }

    static void tick(MinecraftServer server) {
        ServerPlayer sp = player(server);
        int now = server.getTickCount();
        for (Iterator<Loose> it = SOULS.iterator(); it.hasNext(); ) {
            Loose s = it.next();
            if (now < s.until && sp != null) continue;
            it.remove();
            if (sp != null) NecroNetwork.send(sp, new NecroNetwork.Gone(s.id, false));
        }
        if (now % 100 == 0 && necro(server).rest(EconomyService.time(server))) dirty(server);
        if (sp != null) {
            NecroArmy.tick(sp, now);
            if (now % 20 == 0 && armed(sp)) hud(sp);
        }
    }

    /** Zakladateľa nemožno označiť ani napadnúť armádou. */
    static boolean untouchable(LivingEntity e) { return e instanceof ServerPlayer sp && EliteService.founder(sp); }
}

package sk.realms.elite.beast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.spider.Spider;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.world.EliteService;

/** Vládca svorky na serveri: pozícia, čo je zver, podoba a sila, ktorú z nej má. */
public final class BeastService {
    /** Vanilla zver, ktorá vie žiť vo svorke, a jej body. Ostatná ho poslúchne, ale ostane vo svojom lese. */
    static final Map<EntityType<?>, Integer> WILD = Map.of(EntityType.WOLF, 1, EntityType.FOX, 1, EntityType.OCELOT, 1, EntityType.POLAR_BEAR, 3, EntityType.PANDA, 3, EntityType.DOLPHIN, 2,
            EntityType.HORSE, 2, EntityType.DONKEY, 2, EntityType.SPIDER, 2, EntityType.CAVE_SPIDER, 2);
    private static final Identifier POWER = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "beastlord");
    private static final List<Holder<Attribute>> TOUCHED = List.of(Attributes.SCALE, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.MOVEMENT_SPEED,
            Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT, Attributes.OXYGEN_BONUS, NeoForgeMod.SWIM_SPEED, NeoForgeMod.CREATIVE_FLIGHT);

    private BeastService() {
    }

    public static Beastlord record(MinecraftServer server) { return BeastSavedData.get(server).beastlord(); }

    public static void dirty(MinecraftServer server) { BeastSavedData.get(server).setDirty(); }

    public static boolean is(ServerPlayer sp) { return record(sp.level().getServer()).is(sp.getUUID()) && !sk.realms.elite.reign.Plumes.muted(sp); }

    static boolean lord(@Nullable Entity e) { return e instanceof ServerPlayer sp && is(sp); }

    public static @Nullable ServerPlayer player(MinecraftServer server) {
        UUID id = record(server).id();
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    static String key(Refusal r) { return "refusal." + r.name().toLowerCase(Locale.ROOT); }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.beast." + key, args)); }

    static Refusal refuse(ServerPlayer sp, Refusal r) {
        say(sp, key(r));
        return r;
    }

    // ------------------------------------------------------------------ pozícia

    public static Refusal appoint(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Refusal r = record(server).appoint(sp.getUUID());
        if (r != Refusal.NONE) return r;
        dirty(server);
        Pack.adopted(server, sp);
        EliteNetwork.shift(sp);
        show(sp);
        hud(sp);
        sp.sendSystemMessage(Component.translatable("realms_elite.beast.appointed"));
        return r;
    }

    public static Refusal dismiss(MinecraftServer server) {
        if (record(server).id() == null) return Refusal.EMPTY;
        ServerPlayer sp = player(server);
        Wild.stop(server);
        Pack.sendAll(server);
        Refusal r = record(server).dismiss();
        dirty(server);
        if (sp != null) {
            strength(sp);
            show(sp);
            hud(sp);
        }
        Wild.border(server);
        return r;
    }

    public static void hud(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = record(server);
        BeastNetwork.send(sp, new BeastNetwork.Hud(b.is(sp.getUUID()) ? b.selected.ordinal() : -1, Wild.waits(sp), Wild.lasts(server), b.command.ordinal(), b.aspect.ordinal(), b.points(), b.count(Beastlord.State.FIELD)));
    }

    // ------------------------------------------------------------------ čo je zver

    static String id(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(); }

    /** Body tvora vo svorke; 0 = do svorky sa nehodí. */
    public static int points(EntityType<?> type) {
        for (Breed b : Breed.values()) if (BeastContent.type(b) == type) return b.points;
        return WILD.getOrDefault(type, 0);
    }

    /** Zviera niekoho iného: skrotené, na vodítku, pomenované alebo osedlané. */
    static boolean owned(Mob m) {
        if (Kin.of(m) != null) return false;
        return m instanceof OwnableEntity o && o.getOwnerReference() != null || m instanceof AbstractHorse h && h.isTamed() || m.isLeashed() || m.hasCustomName() || m.isSaddled();
    }

    /** Divoké stvorenie, ktoré Vládcu od začiatku pozná a nikdy naňho nezaútočí. */
    static boolean beast(Entity e) { return e instanceof Mob m && (m instanceof Animal || m instanceof Spider || points(m.getType()) > 0) && !owned(m); }

    // ------------------------------------------------------------------ podoba

    /** Číslo vzhľadu v {@code client/Looks.NAMES}: Lovec, Alfa a Alfa so štyrmi aspektmi. */
    public static final int LOOK = 23;

    public static int look(MinecraftServer server) { return LOOK + record(server).form(Wild.worn()); }

    static void show(ServerPlayer sp) {
        if (EliteService.founder(sp)) Trial.show(sp);
        else EliteNetwork.look(sp, is(sp) ? look(sp.level().getServer()) : -1);
    }

    private static void add(ServerPlayer sp, Holder<Attribute> a, double amount, Operation op) {
        AttributeInstance i = sp.getAttribute(a);
        if (i != null) i.addOrUpdateTransientModifier(new AttributeModifier(POWER, amount, op));
    }

    /** Sila Alfy a požičaného aspektu. Každý aspekt nesie aj slabinu zvieraťa. */
    static void strength(ServerPlayer sp) {
        for (Holder<Attribute> a : TOUCHED) {
            AttributeInstance i = sp.getAttribute(a);
            if (i != null) i.removeModifier(POWER);
        }
        Beastlord b = record(sp.level().getServer());
        if (!b.is(sp.getUUID())) return;
        Aspect worn = Wild.worn();
        boolean alpha = b.alpha || worn != null;
        if (!alpha) return;
        add(sp, Attributes.SCALE, Beastlord.ALPHA_SIZE, Operation.ADD_VALUE);
        add(sp, Attributes.ATTACK_DAMAGE, worn == Aspect.WINGS ? 1 : worn == Aspect.STONE ? 8 : 6, Operation.ADD_VALUE);
        add(sp, Attributes.ARMOR, worn == Aspect.STONE ? 16 : 6, Operation.ADD_VALUE);
        add(sp, Attributes.KNOCKBACK_RESISTANCE, worn == Aspect.STONE ? 1 : 0.4, Operation.ADD_VALUE);
        add(sp, Attributes.STEP_HEIGHT, 0.6, Operation.ADD_VALUE);
        add(sp, Attributes.MOVEMENT_SPEED, worn == Aspect.STONE ? -0.35 : worn == Aspect.EMBER ? 0.4 : worn == Aspect.DEEP ? -0.15 : 0.12, Operation.ADD_MULTIPLIED_BASE);
        if (worn == Aspect.STONE) {
            add(sp, Attributes.ARMOR_TOUGHNESS, 8, Operation.ADD_VALUE);
            add(sp, Attributes.JUMP_STRENGTH, -0.85, Operation.ADD_MULTIPLIED_TOTAL);
        }
        if (worn == Aspect.DEEP) {
            add(sp, Attributes.OXYGEN_BONUS, 1000, Operation.ADD_VALUE);
            add(sp, NeoForgeMod.SWIM_SPEED, 2.4, Operation.ADD_VALUE);
        }
        if (worn == Aspect.WINGS) add(sp, NeoForgeMod.CREATIVE_FLIGHT, 1, Operation.ADD_VALUE);
        if (worn == Aspect.EMBER) sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Beastlord.Power.ASPECT.lasts * 20, 0, true, false));
    }

    /** Od koho sa aspekt berie. */
    static List<String> source(Aspect a) {
        List<String> of = new ArrayList<>();
        switch (a) {
            case WINGS -> of.add(id(BeastContent.type(Breed.PEROROZEC)));
            case STONE -> of.add(id(BeastContent.type(Breed.BALVANEC)));
            case EMBER -> of.add(id(BeastContent.type(Breed.PAHREBNIK)));
            case DEEP -> of.add(id(EntityType.DOLPHIN));
        }
        return of;
    }

    /** Typ zvieraťa, ktoré aspekt požičiava (pre okno). */
    public static String sourceOf(Aspect a) { return source(a).getFirst(); }

    /** Bežná zver do svorky, od najľahšej. */
    public static List<Map.Entry<EntityType<?>, Integer>> wild() { return WILD.entrySet().stream().sorted(Map.Entry.<EntityType<?>, Integer>comparingByValue().thenComparing(e -> id(e.getKey()))).toList(); }

    static boolean has(MinecraftServer server, Aspect a) { return source(a).stream().anyMatch(record(server)::has); }

    static boolean founder(LivingEntity e) { return e instanceof ServerPlayer p && EliteService.founder(p); }
}

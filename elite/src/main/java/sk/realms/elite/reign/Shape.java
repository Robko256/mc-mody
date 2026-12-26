package sk.realms.elite.reign;

import io.netty.buffer.Unpooled;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.world.EliteService;

/**
 * Metamorphosis a Nameless: Argos v podobe čohokoľvek, čo videl. Podobu tvoria len údaje, ktoré hra o bytosti aj tak posiela klientom,
 * takže sa s ňou nič neskopíruje. Mení sa obraz, veľkosť tela a pohyb (let, voda), nie zdravie ani veci. Po odpojení je zase sebou.
 */
public final class Shape {
    private static Flock.@Nullable Sight now;
    private static boolean nameless;
    private static @Nullable EntityDimensions size;
    private static boolean flies, swims;

    private Shape() {
    }

    static void reset() {
        now = null;
        size = null;
        nameless = flies = swims = false;
    }

    public static boolean on(ServerPlayer sp) { return now != null && EliteService.founder(sp); }

    static boolean is(ServerPlayer sp, Flock.Sight s) { return on(sp) && now.same(s); }

    public static boolean nameless(ServerPlayer sp) { return nameless && on(sp); }

    static @Nullable EntityDimensions size(ServerPlayer sp) { return on(sp) ? size : null; }

    /** Ako kto ho berú ľudia; {@code null} = ako seba. */
    public static Minds.@Nullable Guise guise(ServerPlayer sp) { return nameless(sp) && !now.person.isEmpty() ? new Minds.Guise(now.person, now.name) : null; }

    // ------------------------------------------------------------------ pamäť na videné

    /** Zapamätá si bytosť, na ktorú sa díva; {@code null} = na toto sa zmeniť nedá. */
    static Flock.@Nullable Sight look(ServerPlayer sp, LivingEntity e) {
        // Drak ani hmyz nemajú telo, do ktorého sa dá prejsť.
        if (e instanceof sk.realms.elite.world.InsectEntity || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return null;
        Entity seen = e;
        Flock.Sight s = new Flock.Sight();
        if (e instanceof ServerPlayer p) {
            Mannequin m = EntityType.MANNEQUIN.create(sp.level(), EntitySpawnReason.TRIGGERED);
            if (m == null) return null;
            m.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
            seen = m;
            s.person = p.getUUID().toString();
            s.name = p.getGameProfile().name();
        } else {
            UUID who = Folk.of(e);
            Folk.Person p = who == null ? null : Folk.find(sp.level().getServer(), who);
            if (p != null) {
                s.person = who.toString();
                s.name = p.name();
            }
        }
        s.type = BuiltInRegistries.ENTITY_TYPE.getKey(seen.getType()).toString();
        s.data = pack(sp.level().getServer(), seen);
        Plumes.flock(sp.level().getServer()).see(s);
        ReignService.dirty(sp.level().getServer());
        return s;
    }

    private static String pack(MinecraftServer server, Entity e) {
        var values = e.getEntityData().getNonDefaultValues();
        RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        ClientboundSetEntityDataPacket.STREAM_CODEC.encode(b, new ClientboundSetEntityDataPacket(0, values == null ? List.of() : values));
        byte[] out = new byte[b.readableBytes()];
        b.readBytes(out);
        b.release();
        return Base64.getEncoder().encodeToString(out);
    }

    /** Bytosť podľa zápisu, len ako predloha, do sveta nejde. Zápis môže byť zo staršej verzie hry, preto sa čítať nemusí dať. */
    public static @Nullable LivingEntity model(net.minecraft.world.level.Level level, String type, byte[] data) {
        var kind = BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.Identifier.parse(type));
        if (kind.isEmpty() || !(kind.get().create(level, EntitySpawnReason.LOAD) instanceof LivingEntity e)) return null;
        RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), level.registryAccess());
        try {
            e.getEntityData().assignValues(ClientboundSetEntityDataPacket.STREAM_CODEC.decode(b).packedItems());
        } catch (RuntimeException x) {
            com.mojang.logging.LogUtils.getLogger().warn("Podoba {} sa nedá prečítať", type, x);
            return null;
        }
        e.refreshDimensions();
        return e;
    }

    /** Obor by v dome uviazol a vrana by nevidela ponad trávu, preto má telo hráča hranice. */
    public static EntityDimensions size(LivingEntity e) {
        EntityDimensions d = e.getDimensions(net.minecraft.world.entity.Pose.STANDING);
        float tall = Math.clamp(d.height(), 0.4F, 4), wide = Math.clamp(d.width(), 0.3F, 2.5F);
        return EntityDimensions.scalable(wide, tall).withEyeHeight(Math.clamp(e.getEyeHeight(), 0.3F, tall * 0.95F));
    }

    // ------------------------------------------------------------------ premena

    static Refusal become(ServerPlayer sp, Flock.Sight s, boolean named) {
        LivingEntity e = model(sp.level(), s.type, Base64.getDecoder().decode(s.data));
        if (e == null) return Refusal.NO_TARGET;
        now = s;
        nameless = named;
        size = size(e);
        flies = e instanceof FlyingAnimal || e instanceof Mob m && m.isNoGravity() || e.is(net.minecraft.tags.EntityTypeTags.FALL_DAMAGE_IMMUNE) && !(e instanceof net.minecraft.world.entity.animal.golem.AbstractGolem) && !(e instanceof net.minecraft.world.entity.animal.feline.Cat);
        swims = e.is(net.minecraft.tags.EntityTypeTags.AQUATIC) || e.canBreatheUnderwater();
        apply(sp);
        return Refusal.NONE;
    }

    /** Je zase sebou. */
    public static void shed(ServerPlayer sp) {
        Flock f = Plumes.flock(sp.level().getServer());
        if (f.worn != null && !f.worn.isEmpty()) {
            Beasts.release(sp.level(), f.worn, sp.position().add(Vec3.directionFromRotation(0, sp.getYRot()).scale(1.5)));
            f.worn = "";
            ReignService.dirty(sp.level().getServer());
        }
        if (!on(sp)) return;
        reset();
        apply(sp);
    }

    private static void apply(ServerPlayer sp) {
        sp.gameMode.getGameModeForPlayer().updatePlayerAbilities(sp.getAbilities());
        if (flies) sp.getAbilities().mayfly = true;
        sp.onUpdateAbilities();
        sp.refreshDimensions();
        PlumeNetwork.Morph m = morph(sp, true);
        Plumes.around(sp, m);
        Arcana.burst(sp.level(), Act.MORA, sp.getX(), sp.getY() + sp.getBbHeight() / 2, sp.getZ(), 8, 0.4);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 0.7F);
    }

    private static PlumeNetwork.Morph morph(ServerPlayer sp, boolean moves) {
        return now == null ? new PlumeNetwork.Morph(sp.getUUID(), "", new byte[0], "", moves) : new PlumeNetwork.Morph(sp.getUUID(), now.type, Base64.getDecoder().decode(now.data), nameless ? now.name : "", moves);
    }

    /** Kto ho uvidel až teraz. */
    static void seen(ServerPlayer watcher, ServerPlayer sp) { if (on(sp)) PlumeNetwork.send(watcher, morph(sp, false)); }

    /** Raz za sekundu. */
    static void second(ServerPlayer sp) {
        if (!on(sp)) return;
        if (!EliteService.magic(sp) || !EliteService.acting(sp)) {
            shed(sp);
            return;
        }
        if (flies && !sp.getAbilities().mayfly) {
            sp.getAbilities().mayfly = true;
            sp.onUpdateAbilities();
        }
        if (swims) {
            sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, false, false));
            if (sp.isInWater()) sp.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, false, false));
        }
    }
}

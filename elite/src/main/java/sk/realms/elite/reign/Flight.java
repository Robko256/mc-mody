package sk.realms.elite.reign;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.world.EliteService;

/** Let: akuma, ktorú Argos vedie sám a ktorá vletí do človeka, a kĺzanie na plášti. Pohyb počíta klient (client/Wings), server určuje, či smie. */
public final class Flight {
    private static final Identifier SMALL = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "akuma");
    /** Ako ďaleko akuma cíti ľudí (bloky). */
    private static final int SCENT = 40;
    private static boolean gliding;

    private Flight() {
    }

    static void reset() { gliding = false; }

    // ------------------------------------------------------------------ akuma

    /** Opustí telo a letí ako akuma. Ultrakuma nesie dva city a človek ju odmietnuť nemôže. */
    static Refusal launch(ServerPlayer sp, boolean ultra) {
        MinecraftServer server = sp.level().getServer();
        if (Possession.away(sp) || Meeting.host(sp)) return Refusal.BUSY;
        if (EliteService.order(server).best(sp.getUUID(), Order.MOTH) < 0) return Refusal.NO_INSECT;
        glide(sp, false);
        Reign.Away a = Possession.leave(sp, Reign.FLY);
        a.ultra = ultra;
        sp.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
        wings(sp, true);
        Vec3 out = sp.getEyePosition().add(sp.getViewVector(1).multiply(1, 0, 1).normalize().scale(1.2));
        sp.teleportTo(sp.level(), out.x, out.y, out.z, java.util.Set.of(), sp.getYRot(), sp.getXRot(), false);
        EliteService.restore(sp);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.BAT_TAKEOFF, 1, ultra ? 0.7F : 1.4F);
        return Refusal.NONE;
    }

    private static void wings(ServerPlayer sp, boolean on) {
        var size = sp.getAttribute(Attributes.SCALE);
        if (size != null) {
            size.removeModifier(SMALL);
            // Akuma preletí aj oknom.
            if (on) size.addTransientModifier(new AttributeModifier(SMALL, -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        // Rozmery tela platia hneď, nie až od ďalšieho tiku: inak by v prvej chvíli narazil do okna.
        sp.refreshDimensions();
        if (on) sp.getAbilities().mayfly = sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
    }

    /** Koniec letu: veľkosť a herný režim sú zase jeho. */
    static void land(ServerPlayer sp) {
        var size = sp.getAttribute(Attributes.SCALE);
        if (size == null || size.getModifier(SMALL) == null) return;
        wings(sp, false);
        MinecraftServer server = sp.level().getServer();
        int game = last < 0 ? server.getDefaultGameType().getId() : last;
        sp.getAbilities().flying = false;
        sp.setGameMode(net.minecraft.world.level.GameType.byId(game));
    }

    private static int last = -1;

    static void fly(ServerPlayer sp, Reign.Away a) {
        last = a.game;
        MinecraftServer server = sp.level().getServer();
        if (!sp.getAbilities().flying || !sp.getAbilities().mayfly) wings(sp, true);
        sp.resetFallDistance();
        int now = server.getTickCount();
        if (now % 12 == 0) Arcana.burst(sp.level(), a.ultra ? Act.MORA_BIELA : Act.MORA, sp.getX(), sp.getY() + 0.3, sp.getZ(), 1, 0.15);
        if (now % 6 == 0) scent(sp);
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(0.45), x -> x != sp && x.isAlive() && !x.isSpectator() && !Possession.husk(x))) {
            java.util.UUID who = e instanceof ServerPlayer p ? p.getUUID() : Folk.of(e);
            if (who == null && Beasts.is(e)) {
                Vec3 at = e.getEyePosition();
                Possession.back(server);
                Reign.Refusal r = ReignService.infest(sp, e, a.ultra, false);
                if (r == Refusal.NONE) {
                    ReignService.reign(server).flown = true;
                    Arcana.sound(sp.level(), at, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.6F);
                } else Plumes.say(sp, r);
                return;
            }
            if (who == null || ReignService.of(e) != null) continue;
            strike(sp, e, a.ultra);
            return;
        }
    }

    /** Akuma cíti ľudí: kto práve niečo silno prežíva, ten svieti. Vidí ho len Argos. */
    private static void scent(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        long day = Minds.day(server);
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(SCENT), x -> x != sp && x.isAlive() && ReignService.of(x) == null)) {
            java.util.UUID who = Folk.of(e);
            sk.realms.economy.mind.Mind.Feeling f = who == null ? null : Minds.of(server, who).strongest(day);
            if (f == null) continue;
            PlumeNetwork.send(sp, new PlumeNetwork.Fx(PlumeNetwork.SCENT, e.getId(), 12));
        }
    }

    /** Akuma do niekoho narazila: Argos sa vráti do tela a hneď vstúpi do jeho mysle. */
    static Meeting.Refusal strike(ServerPlayer sp, LivingEntity victim, boolean ultra) {
        MinecraftServer server = sp.level().getServer();
        ServerLevel level = (ServerLevel) victim.level();
        Vec3 at = victim.getEyePosition();
        Arcana.burst(level, Act.MORA, at.x, at.y, at.z, 9, 0.3);
        Arcana.sound(level, at, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.6F);
        Possession.back(server);
        Meeting.Refusal r = Meeting.begin(sp, victim, ultra);
        if (r == Meeting.Refusal.NONE) ReignService.reign(server).flown = true;
        else sp.sendOverlayMessage(Component.translatable("realms_elite.meeting." + r.name().toLowerCase(java.util.Locale.ROOT)));
        return r;
    }

    // ------------------------------------------------------------------ plášť

    public static boolean gliding(ServerPlayer sp) { return gliding && EliteService.founder(sp); }

    /** Druhé stlačenie skoku vo vzduchu roztvorí plášť, ďalšie ho zloží. Pri štíte sa kĺzať nedá. */
    public static void glide(ServerPlayer sp, boolean on) {
        boolean may = on && EliteService.magic(sp) && !Possession.away(sp) && !sp.onGround() && !sp.isInWater() && !sp.isPassenger() && !Plumes.warding(sp);
        if (gliding == may) return;
        gliding = may;
        Plumes.around(sp, new PlumeNetwork.Fx(PlumeNetwork.GLIDE, sp.getId(), may ? 1 : 0));
        if (may) Arcana.sound(sp.level(), sp.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.5F, 1.4F);
        if (!may) return;
        Reign r = ReignService.reign(sp.level().getServer());
        if (!r.glided) ReignService.dirty(sp.level().getServer());
        r.glided = true;
    }

    static void tick(ServerPlayer sp) {
        if (!gliding) return;
        sp.resetFallDistance();
        sp.connection.resetFlyingTicks();
        if (sp.onGround() || sp.isInWater() || sp.isPassenger() || !EliteService.magic(sp) || Plumes.warding(sp)) glide(sp, false);
    }
}

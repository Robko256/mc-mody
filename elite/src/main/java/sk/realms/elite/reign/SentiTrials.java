package sk.realms.elite.reign;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign.Servant;

/** Skratky pre herné testy a snímky z hry: sekundy, dni a držanie ľudí bez čakania. V hre ich nič nevolá. */
public final class SentiTrials {
    private SentiTrials() {
    }

    public static void fill(MinecraftServer server, Servant s, int people) {
        Amok.Here c = Amok.Here.of(server, s);
        int n = 0;
        for (UUID id : sk.realms.economy.mind.Folk.all(server).keySet()) {
            if (n >= people) return;
            if (c.hold(id) == null) continue;
            s.note(id.toString()).n = n++ * 12;
        }
    }

    public static sk.realms.elite.core.Reign.Refusal use(MinecraftServer server, Servant s) { return Amok.of(s).use(Amok.Here.of(server, s), Amok.Aimed.NOBODY); }

    public static sk.realms.elite.core.Reign.Refusal play(MinecraftServer server, Servant s, int kind) { return AmoksMind.Theatre.play(Amok.Here.of(server, s), kind); }

    public static boolean visit(MinecraftServer server, Servant s, ServerPlayer sp) { return Abyss.enter(Amok.Here.of(server, s), sp, true); }

    /** Rozkaz bez cieľa, ako keď Argos luskne do prázdna. */
    public static sk.realms.elite.core.Reign.Refusal decree(MinecraftServer server, Servant s, net.minecraft.world.entity.@Nullable LivingEntity at) { return Sentis.decree(server, s, at); }

    /** Nálada, ktorú tvor práve má; prázdne = žiadna. */
    public static String mood(net.minecraft.world.entity.Mob m) { return Beasts.of(m) == null ? "" : Beasts.of(m).name(); }

    public static void snap(ServerPlayer sp, int kind) { Mights.snap(sp, kind); }

    /** Zánik hmoty aj na tom, čo telo z kvádrov nemá; snímka stráži, že to hru nezhodí. */
    public static void vanish(net.minecraft.server.level.ServerLevel level) {
        for (var e : level.getAllEntities()) if (e instanceof sk.realms.elite.world.InsectEntity || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) Beasts.vanish(e, null);
    }

    public static void doom(ServerPlayer sp) { Mights.doom(sp); }

    public static String plan(ServerPlayer sp) { return Mights.plan(sp).act().name(); }

    public static sk.realms.elite.core.Reign.Refusal infest(ServerPlayer sp, net.minecraft.world.entity.LivingEntity e) { return ReignService.infest(sp, e, false, true); }

    public static void seconds(MinecraftServer server, Servant s, int n) { for (int i = 0; i < n; i++) Sentis.second(server, s, Minds.day(server)); }

    public static void days(MinecraftServer server, Servant s, int n) { for (int i = 0; i < n; i++) Amok.of(s).day(Amok.Here.of(server, s)); }

    public static boolean hold(MinecraftServer server, Servant s, UUID who) { return Amok.Here.of(server, s).hold(who) != null; }

    public static void free(MinecraftServer server, Servant s, UUID who) { Amok.Here.of(server, s).free(s.note(who.toString())); }

    public static void erase(MinecraftServer server, Servant s) { AmoksAbyss.RedMoon.erase(Amok.Here.of(server, s), null); }

    public static boolean swallow(MinecraftServer server, Servant s, ServerPlayer sp) { return Abyss.enter(Amok.Here.of(server, s), sp, false); }

    public static boolean inside(ServerPlayer sp) { return Abyss.inside(sp.level()); }

    /** Kto amokovi práve velí. */
    public static @Nullable ServerPlayer holder(MinecraftServer server, Servant s) {
        Sentis.holders(server);
        return ReignService.master(server, s);
    }

    /** Hrdina urobí presne to, čo sľubuje popis slabiny; Monte Cristo, Hyde a Forecast porazia sami seba, tí sem nepatria. */
    public static void cure(MinecraftServer server, Servant s, ServerPlayer hero) {
        FormEntity b = ReignService.body(s);
        b.setNoAi(true);
        var generic = hero.level().damageSources();
        net.minecraft.world.phys.Vec3 front = net.minecraft.world.phys.Vec3.directionFromRotation(0, b.yBodyRot).scale(2);
        switch (s.demon()) {
            case STRINGS -> say(hero, s, "Kto z nás tu klame?");
            case FROSTBITE -> {
                hero.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
                hero.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                for (int i = 0; i < 10; i++) hero.doTick();
                Sentis.trial(server, s, hero);
            }
            case GORGON -> {
                hero.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_PANE));
                Sentis.trial(server, s, hero);
            }
            case STITCHED -> {
                hero.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 200));
                Sentis.trial(server, s, hero);
            }
            case VERBATIM -> say(hero, s, "Kto ma zastaví?");
            case UNDERTOW -> give(hero, s, Items.IRON_CHAIN);
            case PLUSONE -> {
                for (int i = 0; i < AkumasHero.PlusOne.HITS; i++) strike(b, hero, 1);
            }
            case FREEFALL -> {
                hero.setPos(b.getX(), b.getY() + 2, b.getZ());
                strike(b, hero, 1);
            }
            case SISYPHUS -> {
                b.setHealth(b.getMaxHealth() * 0.1F);
                seconds(server, s, 1);
            }
            case GOVERNESS -> {
                Sentis.trial(server, s, hero);
                say(hero, s, String.valueOf(Curses.ASKED.get(hero.getUUID()).answer()));
                say(hero, s, "A čo sa učíš ty?");
            }
            case BRIDE -> give(hero, s, Items.GOLD_NUGGET);
            case MARTYR, ELDER -> {
                hero.setPos(b.position().subtract(front));
                give(hero, s, Items.AIR);
            }
            case BASTION -> {
                hero.setPos(b.position().add(front));
                give(hero, s, Items.AIR);
            }
            case MAJORITY -> give(hero, s, Items.PAPER);
            case OVERTIME -> give(hero, s, Items.CLOCK);
            case REMATCH -> {
                for (int i = 0; i < 3; i++) strike(b, hero, 10_000);
            }
            case POSTSCRIPT -> give(hero, s, Items.WRITABLE_BOOK);
            case BLACKOUT -> give(hero, s, Items.LANTERN);
            case BLUEPRINT -> give(hero, s, Items.MAP);
            case CERBERUS -> {
                give(hero, s, Items.BONE);
                give(hero, s, Items.AIR);
            }
            case INSOMNIA -> {
                var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(hero.level(), hero, new ItemStack(Items.ARROW), null);
                b.hurtServer(hero.level(), generic.arrow(arrow, hero), 1);
            }
            case ECHO -> give(hero, s, Items.WHEAT_SEEDS);
            case HEIST -> give(hero, s, Items.SWEET_BERRIES);
            case PAV -> give(hero, s, Items.GOLDEN_CARROT);
            case MONTECRISTO, HYDE, FORECAST -> { }
        }
    }

    private static void say(ServerPlayer hero, Servant s, String text) {
        if (ReignService.reign(hero.level().getServer()).servants.contains(s)) Sentis.said(hero, text);
    }

    private static void give(ServerPlayer hero, Servant s, net.minecraft.world.item.Item thing) {
        hero.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(thing));
        ReignService.touch(hero, ReignService.body(s));
    }

    private static void strike(FormEntity b, ServerPlayer hero, float damage) {
        if (b.isRemoved()) return;
        b.invulnerableTime = 0;
        b.hurtServer(hero.level(), hero.level().damageSources().playerAttack(hero), damage);
    }

    /** Argos klikne na telo prázdnou rukou. */
    public static boolean mount(ServerPlayer sp, Servant s) {
        ReignService.touch(sp, ReignService.body(s));
        return sp.isPassenger();
    }
}

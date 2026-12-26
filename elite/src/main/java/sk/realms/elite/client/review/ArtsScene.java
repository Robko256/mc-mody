package sk.realms.elite.client.review;

import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.elite.arts.Act;
import sk.realms.elite.arts.Arts;
import sk.realms.elite.beast.BeastReview;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.NecroContent;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Štyri činy a premena každého člena proti obyčajným tvorom: prerabka (všetci) alebo prerabka_&lt;1-6&gt;. */
final class ArtsScene {
    static final String[] NAMES = {"", "sudca", "dimen", "prizrak", "necro", "architekt", "svorka"};
    private static final List<String> CROWD = List.of("zombie", "skeleton", "cow", "spider", "creeper");
    private static final String CLEAR = "tick unfreeze";

    /** Pohľad zboku: o koľko stupňov je kamera otočená okolo hráča a ako ďaleko stojí; 0 = bežná kamera. */
    private static float turn, away;
    private static boolean hooked;

    private ArtsScene() {
    }

    private static void hook() {
        if (hooked) return;
        hooked = true;
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeCameraAngles e) -> {
            if (away <= 0) return;
            e.setYaw(e.getYaw() + turn);
            e.setPitch(14);
        });
        NeoForge.EVENT_BUS.addListener((CalculateDetachedCameraDistanceEvent e) -> { if (away > 0) e.setDistance(away); });
    }

    private static void side(ReviewCapture r, float degrees, float distance) {
        r.client("kamera zboku", mc -> {
            turn = degrees;
            away = distance;
        });
    }

    static void script(ReviewCapture r, String only) {
        hook();
        r.command("difficulty normal", "gamerule minecraft:show_advancement_messages false", "gamerule minecraft:mob_griefing false", "gamemode survival @a", "clear @a", CLEAR, "time set 1200", "weather clear", "effect give @a minecraft:resistance infinite 4 true", "fill " + ReviewCapture.at(-30, -1, -60) + " " + ReviewCapture.at(30, -1, -4) + " minecraft:grass_block");
        r.server(srv -> EliteService.appoint(ReviewCapture.player(srv)));
        for (int s = 1; s < NAMES.length; s++) if (only.isEmpty() || only.equals("" + s)) member(r, s);
    }

    private static void view(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    /** Hráč stojí na mieste a pozerá na juh; ciele stoja pred ním a nehýbu sa. */
    private static void stage(ReviewCapture r, int count) {
        r.command(CLEAR, "tp @a " + ReviewCapture.at(0.5, 0, -34) + " 0 6");
        r.waitTicks(8);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(60))) if (!(e instanceof LivingEntity l && (Bond.of(l) != null || BeastReview.mine(l)))) e.discard();
            for (int i = 0; i < count; i++) {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(CROWD.get(i % CROWD.size())));
                double a = count == 1 ? 0 : (i - (count - 1) / 2.0) * 0.42;
                BlockPos at = BlockPos.containing(p.getX() + Math.sin(a) * 5, p.getY(), p.getZ() + Math.cos(a) * 5 - (count == 1 ? 1.5 : 0));
                Entity e = type.spawn(p.level(), at, EntitySpawnReason.COMMAND);
                if (!(e instanceof Mob m)) continue;
                m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
                m.setYRot(180);
                m.setYHeadRot(180);
                m.setTarget(null);
            }
        });
        r.waitTicks(4);
    }

    /** Vojaci Nekromanta alebo vlci Vládcu, aby bolo vidno aj to, čo robia spolu. */
    private static void company(ReviewCapture r, boolean dead) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            for (int i = 0; i < 4; i++) {
                Entity e = (dead ? i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON : EntityType.WOLF).spawn(p.level(), p.blockPosition().offset(i * 2 - 3, 0, -3), EntitySpawnReason.COMMAND);
                if (dead && e instanceof Mob m) {
                    NecroService.reap(p, m);
                    m.discard();
                }
            }
            if (!dead) BeastReview.take(p);
        });
        r.waitTicks(30);
    }

    private static void act(ReviewCapture r, Act act) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Arts.rested(p);
            Arts.use(p, act);
        });
    }

    private static void member(ReviewCapture r, int seat) {
        String n = NAMES[seat];
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            p.getInventory().clearContent();
            Trial.play(p, seat);
        });
        stage(r, 0);
        r.waitTicks(60);
        r.server(srv -> Trial.change(ReviewCapture.player(srv)));
        r.waitTicks(60);
        view(r, CameraType.THIRD_PERSON_FRONT, 50, false);
        r.command("tick rate 5");
        r.waitTicks(6);
        r.server(srv -> Trial.change(ReviewCapture.player(srv)));
        r.film(n + "_premena", 50);
        if (n.equals("necro")) r.server(srv -> {
            var bag = ReviewCapture.player(srv).getInventory();
            for (int i = 0; i < 9; i++) if (bag.getItem(i).is(NecroContent.SCYTHE.get())) bag.setSelectedSlot(i);
        });
        view(r, CameraType.THIRD_PERSON_BACK, 62, true);
        side(r, 62, 6.5F);
        stage(r, 1);
        r.shot("clenovia/" + n + "_panel", "Nápoveda na obrazovke", "world", null, null);
        act(r, Act.STRIKE);
        r.film(n + "_uder", 0, 14);
        act(r, Act.STRIKE);
        r.film(n + "_uder", 14, 28);
        act(r, Act.STRIKE);
        r.film(n + "_uder", 28, 60);
        side(r, 38, 9);
        stage(r, 5);
        act(r, Act.CROWD);
        r.film(n + "_dav", 90);
        // Bludisko Architekta drží na múre, kým samo nespadne.
        if (n.equals("architekt")) r.waitTicks(420);
        side(r, 62, 7);
        if (n.equals("svorka") || n.equals("necro")) company(r, n.equals("necro"));
        if (n.equals("necro")) side(r, -58, 10);
        stage(r, 1);
        act(r, Act.FINISH);
        r.film(n + "_koniec", 80);
        side(r, 62, 7);
        stage(r, 1);
        act(r, Act.DASH);
        r.film(n + "_pohyb", 40);
        // Vlastné oči.
        side(r, 0, 0);
        view(r, CameraType.FIRST_PERSON, 70, true);
        stage(r, 1);
        act(r, Act.FINISH);
        r.film(n + "_oci", 60);
        view(r, CameraType.THIRD_PERSON_FRONT, 50, false);
        stage(r, 0);
        r.server(srv -> Trial.change(ReviewCapture.player(srv)));
        r.film(n + "_navrat", 44);
        r.command("tick rate 20");
    }
}

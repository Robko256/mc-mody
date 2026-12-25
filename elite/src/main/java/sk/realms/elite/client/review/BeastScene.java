package sk.realms.elite.client.review;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.BeastReview;
import sk.realms.elite.beast.BeastService;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.client.BeastClient;
import sk.realms.elite.beast.client.BeastScreen;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Snímky Vládcu svorky (REVIEW_SCENE=svorka): Lovec, Alfa a aspekty, štyri druhy, brána, stopy, oči zvieraťa, hranica, jazda, koleso a okno. */
final class BeastScene {
    private static final String[] BREEDS = {"pahrebnik", "sepotka", "perorozec", "balvanec"};

    private BeastScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void camera(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void use(ReviewCapture r, Power p, boolean sneaking) { r.server(srv -> RealmsElite.LOGGER.info("[review] moc {} -> {}", p, BeastReview.use(ReviewCapture.player(srv), p, sneaking))); }

    private static void summon(ReviewCapture r, String what, double x, double y, double z, float yaw) { r.command("summon " + what + " " + at(x, y, z) + " {Rotation:[" + yaw + "f,0f],NoAI:1b,OnGround:1b,PersistenceRequired:1b}"); }

    private static String corner(int x, int y, int z) {
        BlockPos p = BlockPos.containing(ReviewCapture.spot(x, y, z));
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static String biome(int x, int y, int z) { return "fillbiome " + corner(x, y, z) + " " + corner(x + 47, y + 7, z + 47) + " minecraft:badlands"; }

    /** Jesenná čistinka: hnedá zem, opadané lístie a stromy dookola. */
    private static void autumn(ServerLevel level) {
        RandomSource r = RandomSource.create(7);
        BlockPos o = BlockPos.containing(ReviewCapture.spot(0, 0, 0));
        for (int x = -48; x <= 48; x++) for (int z = -48; z <= 48; z++) {
            int k = r.nextInt(12);
            level.setBlock(o.offset(x, -1, z), (k < 7 ? Blocks.PODZOL : k < 9 ? Blocks.COARSE_DIRT : k < 11 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
            if (r.nextInt(9) == 0) level.setBlock(o.offset(x, 0, z), Blocks.LEAF_LITTER.defaultBlockState(), 2);
        }
        for (int i = 0; i < 70; i++) {
            double a = i * 2.4, d = 19 + i * 0.4 + r.nextInt(3);
            int x = (int) (Math.cos(a) * d), z = (int) (Math.sin(a) * d), h = 6 + r.nextInt(4);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -2; dy <= 3; dy++)
                if (dx * dx + dz * dz + dy * dy * 1.6 < 9.5 + r.nextInt(3)) level.setBlock(o.offset(x + dx, h + dy, z + dz), (i % 3 == 0 ? Blocks.DARK_OAK_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
            for (int y = 0; y < h; y++) level.setBlock(o.offset(x, y, z), (i % 3 == 0 ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_LOG).defaultBlockState(), 2);
        }
    }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode creative @a", "clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6", "time set 11800", "weather clear");
        r.waitTicks(40);
        r.server(srv -> autumn(ReviewCapture.player(srv).level()));
        r.command("kill @e[type=!player]", biome(-48, -4, -48), biome(0, -4, -48), biome(-48, -4, 0), biome(0, -4, 0), biome(-48, 4, -48), biome(0, 4, -48), biome(-48, 4, 0), biome(0, 4, 0));
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            EliteService.appoint(sp);
            Trial.play(sp, Trial.PACK_LORD);
            RealmsElite.LOGGER.info("[review] Vládca -> {}", BeastService.appoint(sp));
            sp.getInventory().clearContent();
        });
        r.waitTicks(70);

        // Lovec a Alfa spredu.
        camera(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 28 4");
        r.waitTicks(20);
        r.shot("svorka/lovec", "Lovec, bežná podoba", "world", null, null);
        for (String b : BREEDS) summon(r, "realms_elite:" + b, 0, 0, 8, 180);
        r.waitTicks(5);
        r.server(srv -> RealmsElite.LOGGER.info("[review] pridalo sa {}", BeastReview.take(ReviewCapture.player(srv))));
        r.server(srv -> BeastReview.use(ReviewCapture.player(srv), Power.ALPHA, false));
        r.command("tp @e[type=!player] " + at(0, 0, -14));
        r.command("tp @a " + at(0.5, 0, 0.5) + " 28 4");
        r.waitTicks(40);
        camera(r, CameraType.THIRD_PERSON_FRONT, 60, false);
        r.waitTicks(5);
        r.shot("svorka/alfa", "Alfa", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_BACK, 60, false);
        r.waitTicks(5);
        r.shot("svorka/alfa_chrbat", "Alfa zozadu", "world", null, null);
        for (Aspect a : new Aspect[]{Aspect.WINGS, Aspect.STONE, Aspect.EMBER}) {
            r.server(srv -> BeastReview.aspect(ReviewCapture.player(srv), a));
            camera(r, CameraType.THIRD_PERSON_FRONT, 60, false);
            r.waitTicks(30);
            r.shot("svorka/aspekt_" + a.key(), "Aspekt: " + a.key(), "world", null, null);
        }
        r.server(srv -> BeastReview.aspect(ReviewCapture.player(srv), Aspect.WINGS));
        r.command("tp @a " + at(0.5, 5, 0.5) + " 20 -4");
        r.client("let", mc -> mc.player.getAbilities().flying = true);
        camera(r, CameraType.THIRD_PERSON_BACK, 60, false);
        r.waitTicks(28);
        r.shot("svorka/let", "Alfa letí", "world", null, null);
        r.client("dole", mc -> mc.player.getAbilities().flying = false);
        use(r, Power.ASPECT, false);

        // Štyri druhy vedľa seba.
        r.command("kill @e[type=!player]");
        camera(r, CameraType.FIRST_PERSON, 50, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 6");
        double[] xs = {4.6, 1.6, -1.2, -5};
        for (int i = 0; i < 4; i++) summon(r, "realms_elite:" + BREEDS[i], xs[i], 0, 7.5, 215);
        r.waitTicks(25);
        r.shot("svorka/tvory", "Štyri druhy", "world", null, null);
        summon(r, "minecraft:wolf", 3.2, 0, 6.6, 205);
        summon(r, "minecraft:fox", 0.4, 0, 6.2, 180);
        r.waitTicks(5);
        use(r, Power.ALPHA, false);
        r.waitTicks(4);
        use(r, Power.ALPHA, false);
        camera(r, CameraType.THIRD_PERSON_BACK, 62, false);
        r.waitTicks(13);
        r.shot("svorka/rev", "Rev Alfy: zver skláňa hlavu", "world", null, null);
        r.server(srv -> RealmsElite.LOGGER.info("[review] pridalo sa {}", BeastReview.take(ReviewCapture.player(srv))));
        r.waitTicks(20);

        // Všetci domov a späť bránou z parohov.
        r.server(srv -> BeastReview.still(ReviewCapture.player(srv), false));
        use(r, Power.GATE, true);
        r.waitTicks(190);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 8");
        camera(r, CameraType.THIRD_PERSON_BACK, 75, false);
        r.waitTicks(10);
        use(r, Power.GATE, false);
        r.command("tp @a " + at(-2.8, 0, 2.2) + " -14 8");
        r.waitTicks(13);
        r.shot("svorka/brana_rastie", "Brána rastie zo zeme", "world", null, null);
        r.waitTicks(55);
        r.shot("svorka/brana", "Svorka prichádza bránou", "world", null, null);
        r.waitTicks(110);

        // Svorka ide za ním.
        r.command("tp @a " + at(0.5, 0, 14.5) + " 180 6");
        r.waitTicks(80);
        camera(r, CameraType.THIRD_PERSON_FRONT, 90, false);
        r.command("tp @a " + at(0.5, 0, 12.5) + " 150 16");
        r.waitTicks(15);
        r.shot("svorka/pochod", "Svorka za Vládcom", "world", null, null);

        // Stopy.
        r.command("summon minecraft:villager " + at(-3, 0, -12) + " {NoAI:1b,PersistenceRequired:1b}", "tp @a " + at(0.5, 0, 6.5) + " 180 24");
        r.waitTicks(10);
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            LivingEntity who = sp.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, sp.getBoundingBox().inflate(40)).getFirst();
            List<Vec3> path = new ArrayList<>();
            for (int i = 0; i < 26; i++) path.add(ReviewCapture.spot(0.5 + Math.sin(i * 0.22) * 3, 0, 6 - i * 0.72));
            BeastReview.walk(sp.level(), who, path);
        });
        use(r, Power.TRAIL, false);
        camera(r, CameraType.FIRST_PERSON, 75, false);
        r.waitTicks(20);
        r.shot("svorka/stopa", "Stopa toho, kto tadiaľ šiel", "world", null, null);
        use(r, Power.TRAIL, false);

        // Oči svorky v noci.
        r.command("time set 18000", "summon minecraft:zombie " + at(3, 0, -9) + " {NoAI:1b}", "summon minecraft:zombie " + at(-6, 0, -11) + " {NoAI:1b}", "summon minecraft:sheep " + at(6, 0, -7) + " {NoAI:1b}");
        camera(r, CameraType.FIRST_PERSON, 80, true);
        r.waitTicks(20);
        use(r, Power.EYES, false);
        r.waitTicks(10);
        r.client("pohľad", mc -> {
            mc.player.setYRot(180);
            mc.player.setXRot(8);
        });
        r.waitTicks(25);
        r.shot("svorka/oci", "Očami Šepotky v noci", "world", null, null);
        use(r, Power.EYES, false);
        r.command("time set 11800", "kill @e[type=minecraft:zombie]", "kill @e[type=minecraft:sheep]", "kill @e[type=minecraft:villager]");
        r.waitTicks(10);

        // Hranica divočiny.
        r.command("tp @a " + at(0.5, 0, -22.5) + " 0 4");
        r.waitTicks(5);
        use(r, Power.BORDER, false);
        r.waitTicks(30);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 8");
        camera(r, CameraType.FIRST_PERSON, 80, false);
        r.waitTicks(45);
        r.shot("svorka/hranica", "Hranica divočiny", "world", null, null);
        use(r, Power.BORDER, false);

        // Jazda na Perorožcovi.
        r.command("tp @a " + at(0.5, 0, 0.5) + " 28 4");
        r.waitTicks(40);
        r.server(srv -> BeastReview.use(ReviewCapture.player(srv), Power.ALPHA, false));
        r.command("execute as @a run ride @s mount @e[type=realms_elite:perorozec,limit=1]");
        r.waitTicks(20);
        camera(r, CameraType.THIRD_PERSON_FRONT, 85, false);
        r.waitTicks(5);
        r.shot("svorka/jazda", "Na Perorožcovi", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_BACK, 80, false);
        r.client("hore", mc -> {
            KeyMapping.set(mc.options.keyJump.getKey(), true);
            KeyMapping.set(mc.options.keyUp.getKey(), true);
        });
        r.waitTicks(30);
        r.shot("svorka/jazda_let", "Perorožec letí", "world", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(mc.options.keyJump.getKey(), false);
            KeyMapping.set(mc.options.keyUp.getKey(), false);
        });
        r.command("ride @a dismount", "tp @a " + at(0.5, 0, 0.5) + " 0 2");
        r.waitTicks(40);

        // Koleso a okno.
        r.server(srv -> BeastReview.lives(ReviewCapture.player(srv)));
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(20);
        r.shot("gui/svorka_hud", "Vybraná moc a stav svorky", "gui", null, null);
        r.client("drž kláves", mc -> {
            KeyMapping.click(BeastClient.KEY.getKey());
            KeyMapping.set(BeastClient.KEY.getKey(), true);
        });
        r.waitTicks(20);
        r.shot("gui/svorka_koleso", "Koleso mocí", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(BeastClient.KEY.getKey(), false);
            mc.setScreen(null);
        });
        r.waitTicks(5);
        r.server(srv -> sk.realms.elite.beast.BeastMenu.open(ReviewCapture.player(srv)));
        r.until("okno", mc -> mc.screen instanceof BeastScreen s && s.getMenu().view() != null);
        String[] tabs = {"clenovia", "aspekty", "moci", "divocina", "ovladanie"};
        for (int tab = 0; tab < tabs.length; tab++) {
            int t = tab;
            r.client("záložka", mc -> ((BeastScreen) mc.screen).selectTab(t));
            r.waitTicks(8);
            r.shot("gui/svorka_" + tabs[tab], "Okno Vládcu", "gui", null, null);
        }
        r.client("zavrieť", mc -> mc.player.closeContainer());
    }
}

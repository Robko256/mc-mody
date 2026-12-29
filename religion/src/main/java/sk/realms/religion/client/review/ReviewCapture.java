package sk.realms.religion.client.review;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.UUID;
import net.minecraft.core.Direction;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.client.CultScreen;
import sk.realms.religion.core.Cult;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.world.CultService;
import sk.realms.religion.world.People;

/**
 * Automatické snímky z reálneho klienta (len vývoj, vlastnosť {@code realms.review.religion}): výber pápeža, stavba krypty,
 * obe úrovne s ľuďmi, pokľaknutie pred zakladateľom a všetky záložky okna.
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.religion";
    private static final int TIMEOUT_TICKS = 20 * 30;
    /** Mimo budovy Centrálnej banky, ktorá sa v plochom svete postaví pri štarte. */
    private static final int X = 400, Z = 400;

    private final Path out;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final JsonArray shots = new JsonArray();
    private final List<String> errors = new ArrayList<>();
    private int pendingWrites;
    private volatile int ticks;
    private boolean started;
    private int stepTicks;

    private ReviewCapture(Path out) { this.out = out; }

    public static void initIfEnabled() {
        String dir = System.getProperty(PROPERTY);
        if (dir == null || dir.isBlank()) return;
        ReviewCapture capture = new ReviewCapture(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> capture.tick());
        RealmsReligion.LOGGER.info("[review] Snímanie screenshotov zapnuté → {}", dir);
    }

    private void script() {
        client("jazyk", mc -> {
            Path file = mc.gameDirectory.toPath().resolve("review-lang.txt");
            try {
                String lang = Files.isRegularFile(file) ? Files.readString(file).trim() : "";
                if (!lang.isEmpty() && !lang.equals(mc.getLanguageManager().getSelected())) {
                    mc.getLanguageManager().setSelected(lang);
                    mc.options.languageCode = lang;
                    mc.reloadResourcePacks();
                }
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        waitTicks(5);
        until("hlavné menu", mc -> mc.getOverlay() == null && mc.screen != null && mc.level == null && ticks > 20);
        client("nový plochý svet", mc -> {
            mc.options.onboardAccessibility = false;
            try {
                String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), "review", "");
                LevelSettings settings = new LevelSettings("review", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(20261225L, false, false), WorldPresets::createFlatWorldDimensions, mc.screen);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        until("hráč vo svete", mc -> mc.player != null && mc.level != null && mc.screen == null);
        command("time set 6000", "weather clear 100000", "difficulty peaceful", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false");
        waitTicks(60);
        client("nastavenia", mc -> {
            mc.options.hideGui = true;
            mc.options.particles().set(net.minecraft.server.level.ParticleStatus.ALL);
        });
        client("svetlo", mc -> mc.options.gamma().set(.6));
        if ("nekromant".equals(System.getenv("REVIEW_SCENE"))) necro();
        else if ("sudca".equals(System.getenv("REVIEW_SCENE"))) cult(sk.realms.religion.core.God.JUDGE, "j_",
                "Zapečatený pápež vzniká z prísah", "Pápež vzniká z prísah", "Prvá úroveň: pivnica", "Chatrč so súdnym zvonom", "Súdna sieň", "Oltár, Zapečatený pápež a kňaz", "Zapečatený pápež",
                "Pohľad od oltára", "Fanatici pri dverách", "Veriaci medzi lavicami", "Archív tajomstiev", "Notár vo svojom kabinete", "Sieň zasadnutí", "Žalobca na čele stola",
                "V meste: notárska kancelária", "Predajňa", "Za závesom sedí biskup", "Keď príde Sudca", "Sudca na svojej stolici", "Žalobca", "List prinesie sova", "Okno kultu prísah a zákona", "Ľudia",
                "Prisažní", "Zmierenie", "Archív");
        else if ("dimenzionista".equals(System.getenv("REVIEW_SCENE"))) cult(sk.realms.religion.core.God.DIMENSIONIST, "d_",
                "Pápež Brán vzniká z priestoru", "Pápež prechádza z iného priestoru", "Prvá úroveň: pivnica", "Chatrč so svietiacim míľnikom", "Hvezdáreň", "Oltár, Pápež Brán a kňaz", "Pápež Brán",
                "Pohľad od oltára", "Fanatici pri dverách", "Veriaci medzi lavicami", "Archív tajomstiev", "Mýtnik vo svojom kabinete", "Sieň zasadnutí", "Kartograf na čele stola",
                "V meste: obchod s mapami", "Predajňa", "Za závesom sedí biskup", "Keď príde Dimenzionista", "Dimenzionista na tróne v bráne", "Kartograf", "List prinesie lastovička",
                "Okno kultu priestoru a brán", "Ľudia", "Strážcovia", "Odlúčenie", "Archív");
        else if ("prizrak".equals(System.getenv("REVIEW_SCENE"))) cult(sk.realms.religion.core.God.PHANTOM, "p_",
                "Pápež Bez tváre vzniká z klamu", "Pápež si nasadzuje prvú tvár", "Prvá úroveň: pivnica", "Chatrč s bábkovým javiskom", "Divadlo", "Oltár, pápež Bez tváre a kňaz", "Pápež Bez tváre",
                "Pohľad od oltára", "Fanatici pri dverách", "Veriaci medzi lavicami", "Archív tajomstiev", "Dvojník vo svojom kabinete", "Sieň zasadnutí", "Režisér na čele stola",
                "V meste: maskéreň", "Predajňa", "Za závesom sedí biskup", "Keď príde Prízrak", "Prízrak na zrkadlovom tróne", "Režisér", "List prinesie straka",
                "Okno kultu klamu a tvárí", "Ľudia", "Herci", "Škandál", "Archív");
        else if (scene().equals("menu")) new MenuScene(this).script();
        else if (scene().equals("audit")) new AuditScene(this, out).script();
        else if (scene().equals("kukly")) inner();
        else if (scene().equals("cirkev")) new ChurchScene(this).script();
        else if (scene().equals("patraci")) new SeekerScene(this).script();
        else if (scene().startsWith("postavy")) people(scene().substring(7).replace("_", ""));
        else crypt();
        finish();
    }

    private static String scene() { return java.util.Objects.requireNonNullElse(System.getenv("REVIEW_SCENE"), ""); }

    /** Všetky hodnosti vedľa seba (REVIEW_SCENE=postavy, alebo postavy_0 až postavy_4 pre jedného boha): postoj, gesto s videom, chôdza, úklon a kľak. */
    private void people(String only) {
        command("gamemode spectator @a", "time set 5000", "tp @a 1000 92 1000");
        waitTicks(60);
        command("fill 990 90 990 1010 90 1012 minecraft:polished_blackstone_bricks", "fill 990 91 1011 1010 97 1012 minecraft:deepslate_tiles");
        for (sk.realms.religion.core.God god : sk.realms.religion.core.God.values()) {
            if (!only.isEmpty() && god.ordinal() != Integer.parseInt(only)) continue;
            String k = "postavy/" + god.ordinal() + "_";
            command("tp @a 1000 92 1000");
            waitTicks(30);
            var row = new java.util.ArrayList<sk.realms.religion.content.Cultist>();
            server(srv -> {
                var level = player(srv).level();
                for (int i = 0; i < 7; i++) {
                    var c = sk.realms.religion.content.CultContent.CULTIST.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    c.role(i);
                    c.kind(god);
                    int every = 300 + i * 30;
                    UUID id = UUID.randomUUID();
                    while (Math.floorMod(id.hashCode(), 4000) % every != every - 100) id = UUID.randomUUID();
                    c.setUUID(id);
                    c.snapTo(1006 - i * 2, 91, 1008, 180, 0);
                    c.setYBodyRot(180);
                    c.setYHeadRot(180);
                    level.addFreshEntity(c);
                    row.add(c);
                }
            });
            look(new Vec3(1000, 92.6, 1001), new Vec3(1000, 92, 1008));
            waitTicks(40);
            shot(k + "stoj", "Postoj", "world", null, null);
            film(god.ordinal() + "_gesto", 130);
            shot(k + "po_geste", "Po geste", "world", null, null);
            for (int i = 0; i < 7; i++) {
                double x = 1006 - i * 2;
                look(new Vec3(x - .9, 92.5, 1005.2), new Vec3(x, 92.05, 1008));
                waitTicks(6);
                shot(k + "zblizka_" + i, "Zblízka", "world", null, null);
            }
            look(new Vec3(1004.5, 93.2, 1002), new Vec3(1000.5, 91.6, 1008));
            server(srv -> row.forEach(c -> c.kneel(true)));
            waitTicks(50);
            shot(k + "klak", "Kľak", "world", null, null);
            server(srv -> row.forEach(c -> { c.kneel(false); c.greet(9); c.greet(3); }));
            waitTicks(40);
            shot(k + "uklon", "Úklon", "world", null, null);
            look(new Vec3(1000, 92.6, 1000), new Vec3(1000, 92, 1008));
            server(srv -> row.forEach(c -> { c.greet(9); c.greet(9); c.greet(9); c.greet(9); }));
            client("chôdza", mc -> walking = row);
            film(god.ordinal() + "_chod", 50);
            shot(k + "chod", "Chôdza", "world", null, null);
            client("stáť", mc -> walking = List.of());
            server(srv -> row.forEach(net.minecraft.world.entity.Entity::discard));
        }
    }

    private volatile List<sk.realms.religion.content.Cultist> walking = List.of();

    /** Snímka za každý tik hry; svet beží spomalene, aby ju stihol nakresliť. Video z nich zloží tools/review/video.sh. */
    private void film(String name, int frames) {
        command("tick rate 4");
        int[] n = {0};
        long[] last = {-1};
        steps.add(mc -> {
            if (mc.level.getGameTime() == last[0]) return n[0] >= frames;
            last[0] = mc.level.getGameTime();
            mc.getSingleplayerServer().execute(() -> walking.forEach(c -> c.setPos(c.getX(), c.getY(), c.getZ() - .06)));
            java.nio.file.Path file = out.resolve("video").resolve(name).resolve(String.format(Locale.ROOT, "%04d.png", n[0]++));
            pendingWrites++;
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                try (NativeImage img = image) {
                    Files.createDirectories(file.getParent());
                    img.writeToFile(file);
                } catch (IOException e) {
                    errors.add(file + ": " + e.getMessage());
                } finally {
                    pendingWrites--;
                }
            });
            return n[0] >= frames;
        });
        command("tick rate 20");
    }

    private static final int TOP = 80;
    private static final BlockPos GROUND = new BlockPos(X, TOP, Z);

    private static Vec3 spot(double x, double y, double z) { return new Vec3(X + x, TOP + y, Z + z); }

    /** Lúka na skale, pápež, stavba oboch úrovní, ľudia v krypte a všetky okná. */
    private void crypt() {
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, Z + 10));
        waitTicks(60);
        for (int y = TOP - 14; y <= TOP; y += 5) command("fill " + (X - 24) + " " + y + " " + (Z - 16) + " " + (X + 24) + " " + Math.min(TOP, y + 4) + " " + (Z + 42) + " minecraft:stone");
        command("fill " + (X - 24) + " " + TOP + " " + (Z - 16) + " " + (X + 24) + " " + TOP + " " + (Z + 42) + " minecraft:grass_block");
        for (int[] p : new int[][]{{-8, 5}, {9, 9}, {-9, 14}, {7, -4}, {12, 2}, {-13, -3}, {5, 17}, {-3, 13}}) command("place feature minecraft:spruce " + (X + p[0]) + " " + (TOP + 1) + " " + (Z + p[1]));
        waitTicks(30);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            EconomyService.state(srv).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 90_000)), "review", null, 0, 0);
            CultMenu.open(p);
        });
        window("vyber", "Pápež vzniká z podstaty boha", 0);
        server(srv -> {
            ServerPlayer p = player(srv);
            check(CultService.found(p));
            check(Crypt.found(p.level(), CultService.cult(srv), GROUND, Direction.SOUTH));
        });
        look(spot(-7, 7, -8), spot(.5, 1, 6));
        waitTicks(30);
        shot("krypta/stavba", "Najprv vyrastie chatrč, krypta sa pod ňou kope sama", "world", null, null);
        server(srv -> Crypt.finish(srv, CultService.cult(srv)));
        view("chatrc", "Zvonka nenápadná chatrč", -5.5, 3.4, -7, .5, 2, 4);
        view("schody", "Za dverami schody dole", .5, 2.4, 2, .5, -3, 8);
        server(srv -> fill(srv, CultService.cult(srv)));
        view("zrod", "Pri prvom príchode boha sa pápež zloží z kŕdľa", .5, -8.6, 15.2, .5, -9.2, 21.5);
        waitTicks(80);
        view("pivnica", "Prvá úroveň: pivnica a tvoj pápež", .5, -8, 14.5, .5, -9.2, 21.5);
        view("pivnica_papez", "Pápež Kŕdeľ", 1.7, -8.8, 16.6, .5, -8.9, 19.3);
        view("pivnica_urad", "Pápežov úrad", -2.2, -8.3, 20.4, -2.6, -9.2, 23.5);
        server(srv -> {
            ServerPlayer p = player(srv);
            Cult c = CultService.cult(srv);
            var l = People.subjects(srv, c, 3);
            Minds.happen(srv, l.get(2).person().id(), sk.realms.economy.mind.Happening.OUSTED);
            Minds.happen(srv, l.get(1).person().id(), sk.realms.economy.mind.Happening.LOSS);
            check(CultService.take(p, People.subjects(srv, c, 1).getFirst().person().id()));
        });
        waitTicks(30);
        view("pivnica_clovek", "Človek, ktorého pápež pripravuje", 2.4, -8.6, 16.4, -2.5, -9.4, 18.6);
        server(srv -> {
            Cult c = CultService.cult(srv);
            c.subjects.getFirst().ready = 64;
            CultMenu.open(player(srv));
        });
        window("kult1", "Kult: stav, dary a čo treba na ďalšiu úroveň", 0);
        client("pripravení", mc -> ((CultScreen) mc.screen).selectTab(CultScreen.TAB_READY));
        waitTicks(10);
        shot("okno/pripraveni", "Pripravení ľudia", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> {
            ServerPlayer p = player(srv);
            Cult c = CultService.cult(srv);
            c.subjects.getFirst().ready = 100;
            Vec3 in = spot(.5, -10, 17.5);
            p.teleportTo(in.x, in.y, in.z);
            check(CultService.claim(p, UUID.fromString(c.subjects.getFirst().id)));
            check(CultService.grant(p, true));
            Crypt.finish(srv, CultService.cult(srv));
            fill(srv, c);
        });
        waitTicks(50);
        server(srv -> {
            ServerPlayer p = player(srv);
            Cult c = CultService.cult(srv);
            for (int i = 0; i < 2; i++) CultService.take(p, People.subjects(srv, c, 1).getFirst().person().id());
            if (!c.subjects.isEmpty()) c.subjects.getFirst().ready = 100;
            CultService.order(p, Cult.Task.FAVOUR, People.targets(srv, c, 1).getFirst().id());
        });
        waitTicks(30);
        view("chatrc2", "Po dotácii: komín, drevo a svetlo v okne", -5.5, 3.4, -7, .5, 2, 4);
        view("sien", "Druhá úroveň: Sieň mory", .5, -8, 15.5, .5, -7.6, 34);
        view("sien_urad", "Úrad v sieni", -2.6, -8, 18.2, -3.7, -9.2, 15.5);
        view("sien_oltar", "Oltár, pápež a kňaz", 2.6, -7.8, 26.6, -.2, -7.8, 32);
        view("sien_dvere", "Pohľad od oltára", 2.8, -6.4, 28.6, .2, -9, 17);
        view("sien_fanatik", "Fanatici strážia dvere", 5.2, -8.6, 16.2, 3.5, -9, 17.9);
        view("sien_veriaci", "Veriaci medzi lavicami", 1.2, -8.2, 27.6, 4.3, -9.2, 24.2);
        view("sien_cela", "Cela, kde sa pripravuje človek", 6.6, -8.6, 24.3, 9.6, -9.2, 22.3);
        command("gamemode creative @a", String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f 8 -4", X + .5, TOP - 10.0, Z + 26.4));
        waitTicks(70);
        shot("krypta/sien_boh", "Keď príde ich boh: všetci kľaknú a kŕdeľ sa zdvihne", "world", null, null);
        waitTicks(80);
        server(srv -> {
            Cult c = CultService.cult(srv);
            c.gifted = c.day - Cult.WEEK;
        });
        waitTicks(25);
        view("dar", "Raz za týždeň: dar od ľudí pred oltárom", 3.4, -7.7, 27.2, 2.4, -8.7, 30.4);
        server(srv -> {
            Cult c = CultService.cult(srv);
            var l = People.subjects(srv, c, 3);
            Emotion[] e = {Emotion.ANGER, Emotion.ENVY, Emotion.SADNESS};
            for (int i = 0; i < 3; i++) {
                Cult.Candle x = new Cult.Candle();
                x.id = l.get(i).person().id().toString();
                x.name = l.get(i).person().name();
                x.emotion = e[i];
                x.since = c.day;
                c.candles.add(x);
            }
            sk.realms.religion.crypt.Wall.show(srv, CultService.cult(srv));
        });
        view("stena", "Stena vyvolených: sviečka s menom, po 28 dňoch zhasne", -3.4, -8, 17, -3.4, -8.2, 14.5);
        view("stena_siroko", "Stena vyvolených pri vchode", .5, -7.4, 23, .5, -8.4, 14);
        // Úklon pri prechode okolo.
        look(spot(-3.5, -7.8, 28), spot(-3.5, -9, 24.5));
        waitTicks(90);
        command("gamemode creative @a");
        look(spot(4.9, -8.4, 15.4), spot(3.6, -8.9, 17.8));
        waitTicks(45);
        shot("krypta/pozdrav", "Tajný pozdrav: ukloní sa, keď ideš okolo", "world", null, null);
        server(srv -> CultService.sit(player(srv), Crypt.pos(CultService.cult(srv).site, CryptPlan.THRONE), Direction.NORTH));
        waitTicks(110);
        shot("krypta/tron_pohlad", "Pohľad z trónu: sieň kľačí, kým nevstaneš", "world", null, null);
        client("zvonka", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        waitTicks(20);
        shot("krypta/tron", "Boh na tróne pod morou", "world", null, null);
        client("späť", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server(srv -> CultMenu.open(player(srv)));
        String[][] tabs = {{"kult", "Kult na 2. úrovni"}, {"ludia", "Ľudia kultu"}, {"pripraveni2", "Pripravený čaká na teba"}, {"prikazy", "Príkazy pápežovi a EliNews"}};
        for (int i = 0; i < tabs.length; i++) window(tabs[i][0], tabs[i][1], i);
        client("fanatik", mc -> {
            ((CultScreen) mc.screen).selectTab(CultScreen.TAB_PEOPLE);
            ((CultScreen) mc.screen).pick(2);
        });
        waitTicks(8);
        shot("okno/clen", "Fanatik v zozname", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> CultService.sit(player(srv), Crypt.pos(CultService.cult(srv).site, CryptPlan.THRONE), Direction.NORTH));
        waitTicks(30);
        server(srv -> {
            if (!CultService.leave(player(srv))) throw new IllegalStateException("tajný východ nefunguje");
        });
        waitTicks(40);
        shot("krypta/vychod", "Tajný východ: jedným klikom z trónu do chatrče", "world", null, null);
        command("gamemode creative @a", "time set 1000");
        look(spot(9, 3, -9), spot(-4, 2.4, 2));
        waitTicks(20);
        server(srv -> sk.realms.religion.world.Mail.send(player(srv), sk.realms.religion.core.God.FOUNDER, java.util.List.of(net.minecraft.network.chat.Component.translatable("realms_religion.letter.gift", 250), net.minecraft.network.chat.Component.translatable("realms_religion.letter.ripe", People.subjects(srv, CultService.cult(srv), 1).getFirst().person().name()))));
        waitTicks(70);
        shot("krypta/mora", "Mora prinesie list, nech si kdekoľvek", "world", null, null);
        // Znak pred domom vyhliadnutého a nočný sprievod.
        command("gamemode spectator @a", "time set midnight", String.format(Locale.ROOT, "place template minecraft:village/plains/houses/plains_small_house_1 %d %d %d", X - 22, TOP, Z - 14));
        waitTicks(10);
        command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d dirt_path replace minecraft:jigsaw", X - 30, TOP, Z - 22, X - 8, TOP + 5, Z - 2));
        look(spot(4.5, 3.4, -4), spot(-1, 1, -3));
        waitTicks(190);
        shot("krypta/sprievod", "Raz za týždeň: nočný sprievod so sviečkami", "world", null, null);
        look(spot(.5, -7.6, 15.6), spot(.5, -9, 9));
        waitTicks(95);
        shot("krypta/sprievod_schody", "Sprievod schádza do krypty", "world", null, null);
        server(srv -> {
            ServerPlayer p = player(srv);
            Cult c = CultService.cult(srv);
            UUID id = People.subjects(srv, c, 1).getFirst().person().id();
            var body = sk.realms.economy.content.BuildingContent.VISITOR.get().create(p.level(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
            body.person = id;
            body.snapTo(X - 18.5, TOP + 1, Z - 10.5);
            p.level().addFreshEntity(body);
            if (!sk.realms.religion.world.DoorMarks.draw(srv, c, id)) throw new IllegalStateException("znak sa nenakreslil");
            var m = c.marks.getLast();
            sk.realms.religion.world.DoorMarks.perch(srv, c);
            sk.realms.religion.world.DoorMarks.moths().forEach(e -> moth = e);
            mark = new Vec3(m.x + .5, m.y, m.z + .5);
        });
        client("k znaku", mc -> {
            Vec3 away = new Vec3(0, 0, 1);
            for (Direction d : Direction.Plane.HORIZONTAL) if (mc.level.getBlockState(net.minecraft.core.BlockPos.containing(mark).relative(d)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock) away = new Vec3(-d.getStepX(), 0, -d.getStepZ());
            Vec3 from = mark.add(away.scale(4)).add(away.z * 2, 3.4, away.x * 2);
            mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f", from.x, from.y - 1.62, from.z, mark.x, mark.y + .6, mark.z));
        });
        waitTicks(40);
        shot("krypta/znak", "Znak mory pred domom vyhliadnutého", "world", null, null);
        client("k more", mc -> {
            Vec3 c = new Vec3(X - 18.5, moth.y, Z - 10.5), d = moth.subtract(c).normalize(), from = moth.add(d.scale(3)).add(-d.z, .6, d.x);
            mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f", from.x, from.y - 1.62, from.z, moth.x, moth.y + .4, moth.z));
        });
        waitTicks(40);
        shot("krypta/okno", "V noci sadne na okno označeného domu mora", "world", null, null);
        look(spot(.5, -8, 15.5), spot(.5, -7.6, 34));
        waitTicks(60);
        // Scénu hrá sám boh, preto sa krypta do sekundy znova rozsvieti; snímka sa robí hneď.
        server(srv -> sk.realms.religion.world.CryptLife.vanish(srv, player(srv).level(), CultService.cult(srv)));
        waitTicks(3);
        shot("krypta/tma", "Úkryt: keď vojde cudzí, sviečky zhasnú a ľudia zmiznú", "world", null, null);
        waitTicks(5);
        third();
    }

    /** Obchod stojí v malej ulici ďaleko od krypty. */
    private static final int TOWN = -90;

    private static Vec3 town(double x, double y, double z) { return spot(x, y, z + TOWN); }

    private void shop(String name, String title, double x, double y, double z, double ax, double ay, double az) {
        look(town(x, y, z), town(ax, ay, az));
        waitTicks(30);
        shot("mesto/" + name, title, "world", null, null);
    }

    /** 3. úroveň: archív, viac ľudí v sieni, obchod v meste a biskup. */
    private void third() {
        command("gamemode spectator @a", "time set 1000");
        server(srv -> {
            Cult c = CultService.cult(srv);
            c.taken = 3;
            EconomyService.state(srv).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(player(srv)).id(), 200_000)), "review", null, 0, 0);
            CultMenu.open(player(srv));
        });
        window("kult3_pred", "Čo treba na 3. úroveň", 0);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> {
            Cult c = CultService.cult(srv);
            check(CultService.grant(player(srv), true));
            Crypt.finish(srv, CultService.cult(srv));
            fill(srv, c);
            List<sk.realms.economy.mind.Folk.Person> l = People.targets(srv, c, 60);
            for (int i = 0; i < 14; i++) c.learn(l.get(i * l.size() / 14).id().toString());
            for (int i = 0; i < 4 && c.subjects.size() < 4; i++) CultService.take(player(srv), People.subjects(srv, c, 1).getFirst().person().id());
            sk.realms.religion.crypt.Wall.show(srv, CultService.cult(srv));
        });
        waitTicks(40);
        view("sien3", "Tretia úroveň: sieň plná ľudí", .5, -8, 15.5, .5, -7.6, 34);
        view("archiv_vchod", "Archív má vchod zo siene", 2.4, -8.2, 27.4, 8, -9, 31.6);
        view("archiv", "Archív tajomstiev", 8.4, -8.4, 32, 13.6, -9.2, 32);
        view("archiv_skrine", "Skrine svietia, keď je v nich tajomstvo", 11.4, -8.4, 31.2, 11.2, -9.2, 34);
        int z0 = Z + TOWN;
        command(String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, z0));
        waitTicks(50);
        for (int y = TOP - 4; y <= TOP; y += 4) command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", X - 28, y, z0 - 18, X + 28, Math.min(TOP, y + 3), z0 + 20));
        command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:grass_block", X - 28, TOP, z0 - 18, X + 28, TOP, z0 + 20), String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:cobblestone", X - 28, TOP, z0 - 5, X + 28, TOP, z0 - 1),
                String.format(Locale.ROOT, "place template minecraft:village/plains/houses/plains_medium_house_1 %d %d %d", X + 9, TOP, z0 + 1), String.format(Locale.ROOT, "place template minecraft:village/plains/houses/plains_small_house_3 %d %d %d", X - 17, TOP, z0 + 2),
                String.format(Locale.ROOT, "fill %d %d %d %d %d %d air replace minecraft:jigsaw", X - 28, TOP, z0 - 8, X + 28, TOP + 9, z0 + 20));
        waitTicks(20);
        server(srv -> {
            check(sk.realms.religion.crypt.Shop.found(player(srv).level(), CultService.cult(srv), GROUND.offset(0, 0, TOWN), Direction.SOUTH));
            sk.realms.religion.crypt.Shop.finish(srv, CultService.cult(srv));
        });
        waitTicks(40);
        shop("obchod", "V meste: obchod so sviečkami", -6.5, 3, -9, .3, 4, 2);
        shop("predajna", "Predajňa s obyčajným predavačom", 2.2, 3, 2.4, -1, 1.8, 6.4);
        shop("zaves", "Za pultom je záves", .2, 2.8, 3.4, 3.4, 1.9, 7);
        shop("biskup", "Za závesom sedí biskup", 2.2, 2.9, 8.3, .2, 1.9, 11.6);
        shop("biskup_blizko", "Biskup pri modeli mesta", -.9, 2.8, 8.9, .5, 2, 11.7);
        command("time set midnight");
        shop("noc", "Obchod v noci", 7, 3, -8.5, -.4, 3.4, 2);
        command("time set 1000");
        look(town(5, 4, -12), town(0, 1, -6));
        waitTicks(200);
        shot("mesto/veriaci", "Veriaci sú cez deň obyčajní ľudia mesta", "world", null, null);
        client("k veriacemu", mc -> {
            sk.realms.religion.content.Townsman w = null;
            for (var e : mc.level.entitiesForRendering()) if (e instanceof sk.realms.religion.content.Townsman t && (w == null || t.distanceTo(mc.player) < w.distanceTo(mc.player))) w = t;
            if (w == null) throw new IllegalStateException("v meste nikto z kultu nechodí");
            Vec3 ahead = Vec3.directionFromRotation(0, w.yBodyRot), from = w.position().add(ahead.scale(1.6));
            mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f", from.x, from.y - .3, from.z, w.getX(), from.y - .75, w.getZ()));
        });
        waitTicks(8);
        shot("mesto/odznak", "Prezradí ho len malá mora na hrudi", "world", null, null);
        server(srv -> CultMenu.open(player(srv), CultMenu.ARCHIVE));
        waitTicks(20);
        shot("okno/archiv", "Archív tajomstiev", "gui", null, null);
        window("kult3", "Kult na 3. úrovni", 0);
        window("ludia3", "Dvadsať ľudí", 1);
        client("biskup", mc -> ((CultScreen) mc.screen).pick(1));
        waitTicks(8);
        shot("okno/biskup", "Biskup v zozname", "gui", null, null);
        window("pripraveni3", "Štyri miesta v celách", 2);
        window("prikazy3", "Tri príkazy naraz", 3);
        client("zavrieť", mc -> mc.player.closeContainer());
        fifth();
        client("zavrieť", mc -> mc.player.closeContainer());
    }

    /** 4. a 5. úroveň: kabinet kardinála a sieň zasadnutí s arcikardinálom. */
    private void fifth() {
        command(String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 3, Z));
        waitTicks(50);
        server(srv -> {
            Cult c = CultService.cult(srv);
            c.level = 5;
            fill(srv, c);
            Crypt.finish(srv, CultService.cult(srv));
            high(srv, c);
        });
        waitTicks(40);
        view("sien5", "Piata úroveň: sieň", .5, -8, 15.5, .5, -7.6, 34);
        view("kabinet", "Kabinet kardinála so štyrmi mocami", -8.4, -8.2, 31.4, -14, -9, 32.8);
        view("kardinal", "Kardináli, každý pri svojej moci", -10.6, -8.6, 30.9, -10.2, -9, 34.2);
        view("zasadnutie", "Sieň zasadnutí", -16.8, -7.6, 32.5, -24, -9.4, 32.5);
        view("arcikardinal", "Arcikardinál na čele stola", -21.6, -8.4, 30.2, -23.6, -8.9, 32.5);
        server(srv -> CultMenu.open(player(srv), CultMenu.PEOPLE));
        waitTicks(20);
        client("kardinál", mc -> ((CultScreen) mc.screen).pick(2));
        waitTicks(8);
        shot("okno/kardinal", "Kardinál a jeho moc", "gui", null, null);
        client("arcikardinál", mc -> ((CultScreen) mc.screen).pick(1));
        waitTicks(8);
        shot("okno/arcikardinal", "Arcikardinál", "gui", null, null);
        window("kult5", "Kult na 5. úrovni", 0);
    }

    private static Cult bones(net.minecraft.server.MinecraftServer srv) { return sk.realms.religion.core.CultData.get(srv).cult(4); }

    /** Kult Nekromanta (REVIEW_SCENE=nekromant): zrod, kostnica, všetky hodnosti, pohrebníctvo, havran a okná. */
    private void necro() {
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, Z + 10));
        waitTicks(60);
        for (int y = TOP - 14; y <= TOP; y += 5) command("fill " + (X - 24) + " " + y + " " + (Z - 16) + " " + (X + 24) + " " + Math.min(TOP, y + 4) + " " + (Z + 42) + " minecraft:stone");
        command("fill " + (X - 24) + " " + TOP + " " + (Z - 16) + " " + (X + 24) + " " + TOP + " " + (Z + 42) + " minecraft:grass_block");
        for (int[] p : new int[][]{{-9, 7}, {9, 9}, {7, -4}, {12, 2}, {-13, -3}, {5, 17}}) command("place feature minecraft:spruce " + (X + p[0]) + " " + (TOP + 1) + " " + (Z + p[1]));
        waitTicks(30);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            EconomyService.state(srv).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 400_000)), "review", null, 0, 0);
            if (sk.realms.elite.trial.Trial.play(p, 4) != sk.realms.elite.core.Order.Refusal.NONE) throw new IllegalStateException("Nekromanta sa nedá skúsiť");
            CultMenu.open(p);
        });
        window("n_vyber", "Kostený pápež vzniká zo smrti a duší", 0);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> {
            ServerPlayer p = player(srv);
            check(CultService.found(p));
            check(Crypt.found(p.level(), bones(srv), GROUND, Direction.SOUTH));
            Crypt.finish(srv, bones(srv));
            fill(srv, bones(srv));
        });
        view("n_zrod", "Pápež vstáva z duší", .5, -8.6, 15.2, .5, -9.2, 21.5);
        waitTicks(80);
        view("n_pivnica", "Prvá úroveň: pivnica", .5, -8, 14.5, .5, -9.2, 21.5);
        server(srv -> {
            Cult c = bones(srv);
            c.level = 5;
            fill(srv, c);
            Crypt.finish(srv, c);
            for (int i = 0; i < 4; i++) CultService.take(player(srv), People.subjects(srv, c, 1).getFirst().person().id());
            var l = People.targets(srv, c, 60);
            for (int i = 0; i < 14; i++) c.learn(l.get(i * l.size() / 14).id().toString());
            check(CultService.wield(player(srv), Cult.Power.MONEY));
            c.subjects.getFirst().ready = 100;
        });
        waitTicks(60);
        view("n_chatrc", "Chatrč pri dvoch hroboch", -5.5, 3.4, -7, .5, 2, 4);
        view("n_sien", "Kostnica", .5, -8, 15.5, .5, -7.6, 34);
        view("n_oltar", "Oltár, Kostený pápež a kňaz", 2.6, -7.8, 26.6, -.2, -7.8, 32);
        view("n_papez", "Kostený pápež", 1.9, -8.2, 27.4, .3, -8.4, 30);
        view("n_dvere", "Pohľad od oltára", 2.8, -6.4, 28.6, .2, -9, 17);
        view("n_fanatik", "Fanatici pri dverách", 5.2, -8.6, 16.2, 3.5, -9, 17.9);
        view("n_veriaci", "Veriaci medzi lavicami", 1.2, -8.2, 27.6, 4.3, -9.2, 24.2);
        view("n_archiv", "Archív tajomstiev", 8.4, -8.4, 32, 13.6, -9.2, 32);
        view("n_hrobar", "Hrobár vo svojom kabinete", -10.6, -8.6, 30.9, -10.2, -9, 34.2);
        view("n_zasadnutie", "Sieň zasadnutí", -16.8, -7.6, 32.5, -24, -9.4, 32.5);
        view("n_marsal", "Maršal mŕtvych na čele stola", -21.6, -8.4, 30.2, -23.6, -8.9, 32.5);
        command("gamemode creative @a", String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f 8 -4", X + .5, TOP - 10.0, Z + 26.4));
        waitTicks(70);
        shot("krypta/n_boh", "Keď príde Nekromant", "world", null, null);
        server(srv -> CultService.sit(player(srv), Crypt.pos(bones(srv).site, CryptPlan.THRONE), Direction.NORTH));
        waitTicks(60);
        client("zvonka", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        waitTicks(20);
        shot("krypta/n_tron", "Nekromant na kostenom tróne", "world", null, null);
        client("späť", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server(srv -> {
            Cult c = bones(srv);
            CultService.claim(player(srv), UUID.fromString(c.subjects.getFirst().id));
            CultService.order(player(srv), Cult.Task.FUNERAL, People.targets(srv, c, 1).getFirst().id());
            CultMenu.open(player(srv));
        });
        String[][] tabs = {{"n_kult", "Okno kultu smrti a duší"}, {"n_ludia", "Ľudia"}, {"n_pripraveni", "Zasvätení"}, {"n_prikazy", "Pohreb a duše"}, {"n_archiv", "Archív"}};
        for (int i = 0; i < tabs.length; i++) window(tabs[i][0], tabs[i][1], i);
        client("ľudia", mc -> {
            ((CultScreen) mc.screen).selectTab(CultScreen.TAB_PEOPLE);
            ((CultScreen) mc.screen).pick(1);
        });
        waitTicks(8);
        shot("okno/n_marsal", "Maršal mŕtvych", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        command("gamemode creative @a", "time set 1000");
        look(spot(9, 3, -9), spot(-4, 2.4, 2));
        waitTicks(20);
        server(srv -> sk.realms.religion.world.Mail.send(player(srv), sk.realms.religion.core.God.NECROMANCER, List.of(net.minecraft.network.chat.Component.translatable("realms_religion.letter.gift", 250))));
        waitTicks(70);
        shot("krypta/n_havran", "List prinesie havran", "world", null, null);
        int z0 = Z + TOWN;
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, z0));
        waitTicks(50);
        for (int y = TOP - 4; y <= TOP; y += 4) command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", X - 28, y, z0 - 18, X + 28, Math.min(TOP, y + 3), z0 + 20));
        command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:grass_block", X - 28, TOP, z0 - 18, X + 28, TOP, z0 + 20), String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:cobblestone", X - 28, TOP, z0 - 5, X + 28, TOP, z0 - 1));
        waitTicks(20);
        server(srv -> {
            check(sk.realms.religion.crypt.Shop.found(player(srv).level(), bones(srv), GROUND.offset(0, 0, TOWN), Direction.SOUTH));
            sk.realms.religion.crypt.Shop.finish(srv, bones(srv));
        });
        waitTicks(40);
        shop("n_obchod", "V meste: pohrebníctvo", -6.5, 3, -9, .3, 4, 2);
        shop("n_predajna", "Predajňa", 2.2, 3, 2.4, -1, 1.8, 6.4);
        shop("n_biskup", "Za závesom sedí biskup", 2.2, 2.9, 8.3, .2, 1.9, 11.6);
    }

    /** Kult ďalšieho boha: zrod, krypta, všetky hodnosti, krycí obchod, posol a okná; {@code k} = predpona snímok, {@code t} = popisky. */
    private void cult(sk.realms.religion.core.God god, String k, String... t) {
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, Z + 10));
        waitTicks(60);
        for (int y = TOP - 14; y <= TOP; y += 5) command("fill " + (X - 24) + " " + y + " " + (Z - 16) + " " + (X + 24) + " " + Math.min(TOP, y + 4) + " " + (Z + 42) + " minecraft:stone");
        command("fill " + (X - 24) + " " + TOP + " " + (Z - 16) + " " + (X + 24) + " " + TOP + " " + (Z + 42) + " minecraft:grass_block");
        for (int[] p : new int[][]{{-9, 7}, {9, 9}, {7, -4}, {12, 2}, {-13, -3}, {5, 17}}) command("place feature minecraft:spruce " + (X + p[0]) + " " + (TOP + 1) + " " + (Z + p[1]));
        waitTicks(30);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            EconomyService.state(srv).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 400_000)), "review", null, 0, 0);
            if (sk.realms.elite.trial.Trial.play(p, god.seat) != sk.realms.elite.core.Order.Refusal.NONE) throw new IllegalStateException("nedá sa skúsiť " + god);
            CultMenu.open(p);
        });
        window(k + "vyber", t[0], 0);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> {
            ServerPlayer p = player(srv);
            check(CultService.found(p));
            check(Crypt.found(p.level(), sk.realms.religion.core.CultData.get(srv).cult(god.seat), GROUND, Direction.SOUTH));
            Crypt.finish(srv, sk.realms.religion.core.CultData.get(srv).cult(god.seat));
            fill(srv, sk.realms.religion.core.CultData.get(srv).cult(god.seat));
        });
        view(k + "zrod", t[1], .5, -8.6, 15.2, .5, -9.2, 21.5);
        waitTicks(80);
        view(k + "pivnica", t[2], .5, -8, 14.5, .5, -9.2, 21.5);
        server(srv -> {
            Cult c = sk.realms.religion.core.CultData.get(srv).cult(god.seat);
            c.level = 5;
            fill(srv, c);
            Crypt.finish(srv, c);
            for (int i = 0; i < 4; i++) CultService.take(player(srv), People.subjects(srv, c, 1).getFirst().person().id());
            var l = People.targets(srv, c, 60);
            for (int i = 0; i < 14; i++) c.learn(l.get(i * l.size() / 14).id().toString());
            check(CultService.wield(player(srv), Cult.Power.MONEY));
            c.subjects.getFirst().ready = 100;
        });
        waitTicks(60);
        view(k + "chatrc", t[3], -5.5, 3.4, -7, .5, 2, 4);
        view(k + "sien", t[4], .5, -8, 15.5, .5, -7.6, 34);
        view(k + "oltar", t[5], 2.6, -7.8, 26.6, -.2, -7.8, 32);
        view(k + "papez", t[6], 1.9, -8.2, 27.4, .3, -8.4, 30);
        view(k + "dvere", t[7], 2.8, -6.4, 28.6, .2, -9, 17);
        view(k + "fanatik", t[8], 5.2, -8.6, 16.2, 3.5, -9, 17.9);
        view(k + "veriaci", t[9], 1.2, -8.2, 27.6, 4.3, -9.2, 24.2);
        view(k + "archiv", t[10], 8.4, -8.4, 32, 13.6, -9.2, 32);
        view(k + "kardinal", t[11], -10.6, -8.6, 30.9, -10.2, -9, 34.2);
        view(k + "zasadnutie", t[12], -16.8, -7.6, 32.5, -24, -9.4, 32.5);
        view(k + "arcikardinal", t[13], -21.6, -8.4, 30.2, -23.6, -8.9, 32.5);
        command("gamemode creative @a", String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f 8 -4", X + .5, TOP - 10.0, Z + 26.4));
        waitTicks(70);
        shot("krypta/" + k + "boh", t[17], "world", null, null);
        server(srv -> CultService.sit(player(srv), Crypt.pos(sk.realms.religion.core.CultData.get(srv).cult(god.seat).site, CryptPlan.THRONE), Direction.NORTH));
        waitTicks(60);
        client("zvonka", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        waitTicks(20);
        shot("krypta/" + k + "tron", t[18], "world", null, null);
        client("späť", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server(srv -> {
            Cult c = sk.realms.religion.core.CultData.get(srv).cult(god.seat);
            CultService.claim(player(srv), UUID.fromString(c.subjects.getFirst().id));
            CultService.order(player(srv), god.tasks.get(2), People.targets(srv, c, 1).getFirst().id());
            CultMenu.open(player(srv));
        });
        String[][] tabs = {{k + "kult", t[21]}, {k + "ludia", t[22]}, {k + "pripraveni", t[23]}, {k + "prikazy", t[24]}, {k + "archiv", t[25]}};
        for (int i = 0; i < tabs.length; i++) window(tabs[i][0], tabs[i][1], i);
        client("ľudia", mc -> {
            ((CultScreen) mc.screen).selectTab(CultScreen.TAB_PEOPLE);
            ((CultScreen) mc.screen).pick(1);
        });
        waitTicks(8);
        shot("okno/" + k + "arcikardinal", t[19], "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        command("gamemode creative @a", "time set 1000");
        look(spot(9, 3, -9), spot(-4, 2.4, 2));
        waitTicks(20);
        server(srv -> sk.realms.religion.world.Mail.send(player(srv), god, List.of(net.minecraft.network.chat.Component.translatable("realms_religion.letter.gift", 250))));
        waitTicks(70);
        shot("krypta/" + k + "posol", t[20], "world", null, null);
        int z0 = Z + TOWN;
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, z0));
        waitTicks(50);
        for (int y = TOP - 4; y <= TOP; y += 4) command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:stone", X - 28, y, z0 - 18, X + 28, Math.min(TOP, y + 3), z0 + 20));
        command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:grass_block", X - 28, TOP, z0 - 18, X + 28, TOP, z0 + 20), String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:cobblestone", X - 28, TOP, z0 - 5, X + 28, TOP, z0 - 1));
        waitTicks(20);
        server(srv -> {
            check(sk.realms.religion.crypt.Shop.found(player(srv).level(), sk.realms.religion.core.CultData.get(srv).cult(god.seat), GROUND.offset(0, 0, TOWN), Direction.SOUTH));
            sk.realms.religion.crypt.Shop.finish(srv, sk.realms.religion.core.CultData.get(srv).cult(god.seat));
        });
        waitTicks(40);
        shop(k + "obchod", t[14], -6.5, 3, -9, .3, 4, 2);
        shop(k + "predajna", t[15], 2.2, 3, 2.4, -1, 1.8, 6.4);
        shop(k + "biskup", t[16], 2.2, 2.9, 8.3, .2, 1.9, 11.6);
    }

    private Vec3 mark = Vec3.ZERO, moth = Vec3.ZERO;

    /** Biskup a štyria kardináli zakladateľa z dozretých kukiel. */
    private static void high(MinecraftServer srv, Cult c) {
        sk.realms.religion.core.Inner in = java.util.Objects.requireNonNull(c.inner());
        if (c.count(Cult.Rank.BISHOP) == 0) check(c.promote(priest(c)));
        for (Cult.Power w : Cult.Power.values()) {
            fill(srv, c);
            in.bury(c, java.util.UUID.randomUUID().toString(), "Zosnulý", List.of(), c.day - 20);
            check(in.ordain(c, priest(c), w, c.day - 10));
        }
        fill(srv, c);
    }

    private static String priest(Cult c) { return c.members.stream().filter(m -> m.rank == Cult.Rank.PRIEST).findFirst().orElseThrow().id; }

    /** Vnútorný poriadok kultu (REVIEW_SCENE=kukly): kukly na reťaziach, vysviacka, kardináli, súd nad zradcom a nové stránky okna. */
    private void inner() {
        command("gamemode spectator @a", String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP + 6, Z + 10));
        waitTicks(60);
        for (int y = TOP - 14; y <= TOP; y += 5) command("fill " + (X - 24) + " " + y + " " + (Z - 16) + " " + (X + 24) + " " + Math.min(TOP, y + 4) + " " + (Z + 42) + " minecraft:stone");
        waitTicks(20);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            EconomyService.state(srv).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 90_000)), "review", null, 0, 0);
            check(CultService.found(p));
            Cult c = CultService.cult(srv);
            check(Crypt.found(p.level(), c, GROUND, Direction.SOUTH));
            c.level = 5;
            Crypt.finish(srv, c);
            fill(srv, c);
            high(srv, c);
            sk.realms.religion.core.Inner in = java.util.Objects.requireNonNull(c.inner());
            check(in.recall(c, c.members.stream().filter(m -> m.power == Cult.Power.LAW).findFirst().orElseThrow().id, c.day - 9));
            for (int i = 0; i < 3; i++) {
                var who = People.subjects(srv, c, 1 + i).get(i).person();
                in.bury(c, who.id().toString(), who.name(), List.of(), c.day - 3 * i);
            }
        });
        command(String.format(Locale.ROOT, "tp @a %d %d %d", X, TOP - 9, Z + 22));
        waitTicks(80);
        view("kukly", "Štyri kukly na reťaziach pri oltári", .5, -8, 20.5, .5, -8.2, 31);
        view("kukla_zblizka", "Mŕtvy v kukle", .5, -7.7, 24.4, -3.5, -7.7, 27.5);
        view("kardinali", "Kardináli, každý pri znaku svojej moci", -8, -7.8, 32.3, -13, -9.2, 32.6);
        look(spot(2.6, -7.3, 23.4), spot(-1, -8.6, 28));
        waitTicks(30);
        server(srv -> {
            ServerPlayer p = player(srv);
            check(sk.realms.religion.world.InnerService.ordain(p, priest(CultService.cult(srv)), Cult.Power.LAW));
        });
        waitTicks(46);
        shot("krypta/vysviacka", "Vysviacka: kukla sa otvorí a symbiont vojde do kardinála", "world", null, null);
        waitTicks(60);
        shot("krypta/vysviacka2", "Vysviacka o tri sekundy neskôr", "world", null, null);
        waitTicks(200);
        server(srv -> {
            Cult c = CultService.cult(srv);
            Cult.Member m = c.members.stream().filter(x -> x.rank == Cult.Rank.BELIEVER).findFirst().orElseThrow();
            sk.realms.religion.core.Inner.Trial x = new sk.realms.religion.core.Inner.Trial();
            x.id = m.id;
            x.name = m.name;
            x.since = c.day;
            c.members.remove(m);
            java.util.Objects.requireNonNull(c.inner()).trial = x;
        });
        waitTicks(60);
        view("sud", "Zradca pred oltárom", 1.3, -8.3, 22.2, .4, -8.9, 26);
        server(srv -> CultMenu.open(player(srv), CultMenu.PEOPLE));
        window("ludia5", "Ľudia: stupne a kardináli", CultMenu.PEOPLE);
        client("kardinál", mc -> ((CultScreen) mc.screen).pick(2));
        waitTicks(8);
        shot("okno/kardinal", "Kardinál a jeho moc", "gui", null, null);
        client("kňaz", mc -> ((CultScreen) mc.screen).pick(7));
        waitTicks(8);
        shot("okno/vysvatit", "Kňaz: vymenovať alebo vysvätiť", "gui", null, null);
        window("kukly", "Kukly", CultMenu.COCOONS);
        window("obrad", "Obrad, proroctvo a boj s cirkvou", CultMenu.NIGHT);
    }

    private static void fill(net.minecraft.server.MinecraftServer srv, Cult c) {
        while (c.vacancy() != null) {
            var who = People.subjects(srv, c, 1).getFirst().person();
            check(c.join(who.id().toString(), who.name(), c.day));
        }
    }

    static void checkChurch(sk.realms.religion.core.Church.Answer r) { if (r != sk.realms.religion.core.Church.Answer.NONE) throw new IllegalStateException("cirkev odmietla: " + r); }

    static void check(Cult.Refusal r) { if (r != Cult.Refusal.NONE) throw new IllegalStateException("odmietnuté: " + r); }

    private void view(String name, String title, double x, double y, double z, double ax, double ay, double az) {
        look(spot(x, y, z), spot(ax, ay, az));
        waitTicks(45);
        shot("krypta/" + name, title, "world", null, null);
    }

    private void window(String name, String title, int tab) {
        until("okno", mc -> mc.screen instanceof CultScreen s && s.getMenu().view() != null);
        client("záložka", mc -> ((CultScreen) mc.screen).selectTab(tab));
        waitTicks(12);
        shot("okno/" + name, title, "gui", null, null);
        if (name.equals("vyber")) client("zavrieť", mc -> mc.player.closeContainer());
    }

    void look(Vec3 eye, Vec3 at) {
        Vec3 v = at.subtract(eye);
        command(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Math.atan2(-v.x, v.z)), -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
    }

    static ServerPlayer player(MinecraftServer srv) { return srv.getPlayerList().getPlayers().getFirst(); }

    private interface Step {
        boolean run(Minecraft mc);
    }

    void until(String name, Predicate<Minecraft> condition) {
        steps.add(mc -> {
            if (condition.test(mc)) return true;
            if (stepTicks > TIMEOUT_TICKS) throw new IllegalStateException("Časový limit: " + name);
            return false;
        });
    }

    /** Krok bez časového limitu (dlhá prehliadka na vlastnom vlákne). */
    void forever(Predicate<Minecraft> done) { steps.add(done::test); }

    /** Tiky klienta od začiatku. */
    int now() { return ticks; }

    void client(String name, Consumer<Minecraft> action) {
        steps.add(mc -> {
            action.accept(mc);
            return true;
        });
    }

    void waitTicks(int n) { steps.add(mc -> stepTicks >= n); }

    void server(Consumer<MinecraftServer> action) {
        client("server", mc -> {
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                try {
                    action.accept(server);
                } catch (RuntimeException e) {
                    errors.add("server: " + e);
                    throw e;
                }
            });
        });
        waitTicks(2);
    }

    void command(String... commands) {
        server(server -> {
            for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
        });
    }

    private void finish() {
        steps.add(mc -> {
            if (pendingWrites > 0 && stepTicks < 200) return false;
            writeIndex(null);
            mc.stop();
            return true;
        });
    }

    void guiMenu(String name, String title) { shot("menu/" + name, title, "gui", null, null); }

    void shot(String name, String title, String kind, String subject, Consumer<JsonObject> extra) {
        client("snímka " + name, mc -> {
            String file = name.replace('/', '_') + ".png";
            JsonObject meta = new JsonObject();
            meta.addProperty("name", name);
            meta.addProperty("file", file);
            meta.addProperty("title", title);
            meta.addProperty("kind", kind);
            if (subject != null) meta.addProperty("subject", subject);
            if (extra != null) extra.accept(meta);
            shots.add(meta);
            pendingWrites++;
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                try (NativeImage img = image) {
                    Files.createDirectories(out);
                    img.writeToFile(out.resolve(file));
                } catch (IOException e) {
                    errors.add(file + ": " + e.getMessage());
                } finally {
                    pendingWrites--;
                }
            });
        });
        waitTicks(2);
    }

    private void writeIndex(String failure) {
        JsonObject root = new JsonObject();
        root.addProperty("mod", RealmsReligion.MODID);
        root.addProperty("source", "Minecraft klient (NeoForge, Xvfb + Mesa llvmpipe)");
        root.addProperty("lang", Minecraft.getInstance().getLanguageManager().getSelected());
        root.add("shots", shots);
        JsonArray errs = new JsonArray();
        errors.forEach(errs::add);
        if (failure != null) errs.add(failure);
        root.add("errors", errs);
        try {
            Files.createDirectories(out);
            Files.writeString(out.resolve("captures.json"), new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (IOException e) {
            RealmsReligion.LOGGER.error("[review] Nepodarilo sa zapísať captures.json", e);
        }
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            started = true;
            script();
        }
        ticks++;
        stepTicks++;
        try {
            Step step = steps.peekFirst();
            if (step != null && step.run(mc)) {
                steps.pollFirst();
                stepTicks = 0;
            }
        } catch (RuntimeException e) {
            RealmsReligion.LOGGER.error("[review] Snímanie zlyhalo", e);
            steps.clear();
            writeIndex(e.toString());
            mc.stop();
        }
    }
}

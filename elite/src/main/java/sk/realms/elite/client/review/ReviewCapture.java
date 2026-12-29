package sk.realms.elite.client.review;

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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.EliteScreen;
import sk.realms.elite.client.Looks;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/**
 * Automatické snímky z reálneho klienta (len vývoj, vlastnosť {@code realms.review.elite}).
 * Plochý svet: divý a premenený hmyz, premena zakladateľa v kŕdli v piatich okamihoch, obe podoby a okno zakladateľa.
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.elite";
    private static final int TIMEOUT_TICKS = 20 * 30;
    /** Mimo budovy Centrálnej banky, ktorá sa v plochom svete postaví pri štarte. */
    private static final int X = 400, Y = -60, Z = 400;

    private final Path out;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final JsonArray shots = new JsonArray();
    private final List<String> errors = java.util.Collections.synchronizedList(new ArrayList<>());
    private int pendingWrites;
    private int ticks;
    private boolean started;
    private int stepTicks;

    private ReviewCapture(Path out) { this.out = out; }

    public static void initIfEnabled() {
        String dir = System.getProperty(PROPERTY);
        if (dir == null || dir.isBlank()) return;
        ReviewCapture capture = new ReviewCapture(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> capture.tick());
        RealmsElite.LOGGER.info("[review] Snímanie screenshotov zapnuté → {}", dir);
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
        steps.add(mc -> {
            String scene = scene();
            // REVIEW_SCENE: opravy (brána, portál, sedenie, B, vejár), opravy_vejar (len vejár), hmyz, podoba (sieň s oboma podobami), styl (všetky podoby), premena, okno, clenovia (skúšanie členov), nekromant, dimenzionista, prizrak, sudca, architekt, svorka, akumovia (podoby a okno; akumovia_ikony, akumovia_svety, akumovia_pohyb, akumovia_moc), pav (páv, mora a sentimonštrá), skaza (zborený dom a jeho obnova), pohyb alebo pohyb_<číslo pozície> (premeny, postoje a gestá členov s videami), kolesa (šesť kolies pri dvoch mierkach), tvory (štyri druhy svorky s videami), argos (Argos sám; časti argos_premena, argos_plast, argos_moci, argos_okna, argos_volne); bez hodnoty všetko okrem členov.
            if (scene.isEmpty() || scene.equals("hmyz")) insects();
            if (scene.isEmpty() || scene.equals("podoba")) stage();
            if (scene.isEmpty() || scene.equals("premena")) change();
            if (scene.isEmpty() || scene.equals("okno")) windows();
            if (scene.isEmpty() || scene.equals("astral")) astral(true);
            if (scene.equals("astralne")) astral(false);
            if (scene.equals("sidlo")) astral(true);
            if (scene.equals("sidlo_film")) astral(true);
            if (scene.equals("dom")) manor();
            if (scene.startsWith("opravy")) FixScene.script(this, scene.endsWith("vejar"));
            if (scene.equals("spojenie")) meeting();
            if (scene.equals("styl")) styles();
            if (scene.equals("clenovia")) members();
            if (scene.equals("polnoc")) midnight();
            if (scene.startsWith("akumovia")) ReignScene.script(this, scene);
            if (scene.startsWith("argos")) ArgosScene.script(this, scene.length() > 6 ? scene.substring(6) : "");
            if (scene.equals("pav") || scene.equals("skaza") || scene.equals("amoky") || scene.equals("svety") || scene.equals("predstavenie") || scene.equals("mory") || scene.equals("mesiac") || scene.equals("amoky_pohyb") || scene.equals("amoky_moc")) PlumeScene.script(this, scene);
            if (scene.equals("prerabka") || scene.startsWith("prerabka_")) ArtsScene.script(this, scene.length() > 9 ? scene.substring(9) : "");
            if (scene.equals("supreme") || scene.equals("uvod")) SupremeScene.script(this, scene);
            if (scene.equals("nekromant")) NecroScene.script(this);
            if (scene.equals("dimenzionista")) DimenScene.script(this);
            if (scene.equals("prizrak")) PhantomScene.script(this);
            if (scene.equals("sudca")) JudgeScene.script(this);
            if (scene.equals("architekt")) ArchitectScene.script(this);
            if (scene.equals("svorka")) BeastScene.script(this);
            if (scene.startsWith("pohyb")) MotionScene.script(this, scene);
            if (scene.equals("kolesa")) MotionScene.wheels(this);
            if (scene.equals("okna_clenov")) MotionScene.windows(this);
            if (scene.equals("tvory")) MotionScene.beasts(this);
            finish();
            return true;
        });
    }

    /** Bod domu podľa plánu (stred bloku x, y, z) a pohľad v smere plánu ako príkaz na presun; dom stojí čelom k hráčovi v [0, 0]. */
    private static String home(double x, double y, double z, double yaw, double pitch) { return String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", 0.5 - x, y - 149, 67.5 - z, yaw + 180, pitch); }

    /** Dom vo svete ľudí: ukážka miesta, stavba, vonkajšok a každá izba z výšky očí, potom výťah, okno a závesy v pohybe. */
    private void manor() {
        server(srv -> srv.getPlayerList().setViewDistance(14));
        client("dohľad", mc -> {
            mc.options.renderDistance().set(14);
            mc.options.broadcastOptions();
        });
        command("time set 6000", "tp @a 0.5 -60 0.5 0 -4");
        waitTicks(60);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            sk.realms.elite.menu.EliteMenu.open(p);
        });
        waitTicks(20);
        client("záložka Elita", mc -> ((sk.realms.economy.client.ui.FramedScreen<?>) mc.screen).selectTab(EliteScreen.TAB_ORDER));
        waitTicks(10);
        shot("dom/okno", "Dom v okne", "gui", null, null);
        server(srv -> {
            player(srv).closeContainer();
            sk.realms.elite.astral.ManorService.preview(player(srv));
        });
        waitTicks(60);
        shot("dom/ukazka", "Priesvitný dom pred stavbou", "world", null, null);
        client("pravý klik", mc -> net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()));
        until("dom stojí", mc -> {
            var m = EliteService.order(mc.getSingleplayerServer()).manor;
            return m != null && m.layer < 0;
        });
        command("gamemode spectator @a", "time set 6000");
        waitTicks(40);
        Object[][] views = {{"kopec", "Dom na kopci", -52.0, 122.0, 92.0, 210.0, 16.0}, {"priecelie", "Priečelie", 9.0, 104.0, 46.0, 170.0, -6.0}, {"zboku", "Zboku", 40.0, 118.0, 20.0, 110.0, 14.0}, {"vzadu", "Zozadu", -30.0, 120.0, -36.0, -40.0, 16.0}, {"brana", "Brána", 0.0, 101.0, 38.0, 180.0, -4.0}, {"zahrada", "Dvor", 13.0, 104.0, 28.0, 140.0, 8.0},
                {"hala", "Hala", 0.0, 102.0, 9.5, 180.0, -8.0}, {"hala_dvere", "Hala od výťahu", 0.0, 109.0, -5.0, 0.0, 18.0}, {"pracovna", "Pracovňa", -8.5, 102.0, 10.0, 130.0, 4.0}, {"pracovna2", "Pracovňa z druhej strany", -10.0, 102.0, -7.0, 40.0, 4.0}, {"jedalen", "Jedáleň", 8.5, 102.0, 10.0, 225.0, 4.0}, {"jedalen2", "Jedáleň z druhej strany", 14.0, 102.0, -8.0, 35.0, 4.0},
                {"kniznica", "Knižnica", -8.5, 109.0, 10.0, 130.0, 4.0}, {"kniznica2", "Knižnica z druhej strany", -16.5, 109.0, -10.0, -35.0, 4.0}, {"spalna", "Spálňa", 9.0, 109.0, 2.0, 300.0, 6.0}, {"spalna2", "Spálňa z druhej strany", 13.0, 109.0, -1.0, 20.0, 6.0}, {"kupelna", "Kúpeľňa", 8.5, 109.0, -5.0, 235.0, 8.0},
                {"komnata", "Tajná komnata", 0.0, 115.0, 10.0, 180.0, -4.0}, {"komnata_okno", "Okno mory", 0.0, 115.0, -4.0, 0.0, -14.0}, {"portal", "Portál", 4.0, 115.0, 0.0, 90.0, -6.0}, {"police", "Police s predmetmi", 0.0, 115.0, -1.0, 215.0, 4.0}, {"police2", "Druhá polica", 0.0, 115.0, -1.0, 145.0, 4.0}};
        for (Object[] v : views) {
            command(home((double) v[2], (double) v[3], (double) v[4], (double) v[5], (double) v[6]));
            waitTicks(v[0].equals("kopec") ? 100 : 34);
            shot("dom/" + v[0], (String) v[1], "world", null, null);
        }
        // Pohyb: skutočný hráč, nie divák, aby sa mu otvárali dvere.
        command("gamemode creative @a", home(0, 101, 45, 180, -4));
        waitTicks(40);
        film("dom_brana", 60, () -> command(home(0, 101, 36, 180, -4)));
        command(home(0, 102, -1.5, 180, 0));
        waitTicks(20);
        film("dom_vytah", 130, () -> {
            command(home(0, 102, -9, 0, 0));
            waitTicks(6);
            server(srv -> ((sk.realms.elite.home.MotorEntity) player(srv).level().getBlockEntity(sk.realms.elite.astral.ManorService.spot(srv, 0, 102, -9))).go(13));
        });
        command(home(0, 115, -3, 0, -12));
        waitTicks(30);
        film("dom_okno", 90, () -> click(0, 122, 12));
        command(home(-9, 102, 5, 0, -4));
        waitTicks(30);
        film("dom_zaves", 40, () -> server(srv -> {
            ServerPlayer p = player(srv);
            var at = java.util.stream.StreamSupport.stream(net.minecraft.core.BlockPos.betweenClosed(sk.realms.elite.astral.ManorService.spot(srv, -16, 102, 11), sk.realms.elite.astral.ManorService.spot(srv, -8, 107, 11)).spliterator(), false).filter(q -> p.level().getBlockState(q).is(sk.realms.elite.home.HomeContent.CURTAIN)).findFirst().orElseThrow().immutable();
            p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
        }));
        command("gamemode spectator @a", home(-30, 126, 60, 205, 8), "time set 14500");
        waitTicks(80);
        shot("dom/noc", "Dom v noci", "world", null, null);
    }

    private void film(String name, int frames, Runnable start) {
        start.run();
        film(name, frames);
    }

    private void click(int x, int y, int z) {
        server(srv -> {
            ServerPlayer p = player(srv);
            var at = sk.realms.elite.astral.ManorService.spot(srv, x, y, z);
            p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
        });
    }

    /** Spojenie s mešťanom. */
    private void meeting() {
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            var m = EliteService.member(p);
            m.magic = true;
            EliteService.restore(p);
            sk.realms.elite.core.Order o = EliteService.order(srv);
            var body = sk.realms.economy.content.BuildingContent.VISITOR.get().create(p.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            body.person = sk.realms.economy.mind.Townsfolk.pick(p.level().getServer(), p.getRandom());
            body.setNoAi(true);
            body.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
            p.level().addFreshEntity(body);
            var r = sk.realms.elite.astral.Meeting.begin(p, body);
            if (r != sk.realms.elite.astral.Meeting.Refusal.NONE) throw new IllegalStateException("spojenie: " + r);
        });
        until("miesto spojenia", mc -> mc.level != null && mc.level.dimension() == sk.realms.elite.astral.AstralService.ASTRAL && mc.screen == null);
        waitTicks(120);
        shot("spojenie/ocami", "Spojenie očami zakladateľa", "world", null, null);
        client("kamera", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        waitTicks(20);
        shot("spojenie/dvaja", "Len vy dvaja", "world", null, null);
        client("kamera späť", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server(srv -> sk.realms.elite.astral.MeetingMenu.open(player(srv)));
        waitTicks(30);
        shot("spojenie/okno", "Čo človek cíti", "gui", null, null);
        server(srv -> player(srv).closeContainer());
        command("gamemode spectator @a", "execute in realms_elite:astral run tp @a 4114 112 18 135 28");
        waitTicks(80);
        shot("spojenie/miesto", "Miesto spojenia", "world", null, null);
        server(srv -> sk.realms.elite.astral.Meeting.end(srv));
        waitTicks(20);
    }

    private void residence(String at) { command("execute in realms_elite:astral run tp @a " + at); }

    private void press(Iterable<net.minecraft.core.BlockPos> where, net.minecraft.world.level.block.Block what) {
        server(srv -> {
            ServerPlayer p = player(srv);
            for (var at : where) if (p.level().getBlockState(at).is(what)) {
                p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at.immutable(), false));
                return;
            }
            throw new IllegalStateException("nenašiel sa " + what);
        });
    }

    /** Astrál: vstup cez okno, most so sochami, rezidencia a sieň siedmich; kamera lieta ako divák. */
    private void astral(boolean world) {
        client("dohľad", mc -> {
            if (mc.screen != null) mc.player.closeContainer();
            mc.options.renderDistance().set(20);
            mc.options.broadcastOptions();
        });
        server(srv -> {
            ServerPlayer p = player(srv);
            srv.getPlayerList().setViewDistance(20);
            EliteService.appoint(p);
            var m = EliteService.member(p);
            m.magic = true;
            m.look = 0;
            EliteService.restore(p);
            if (!sk.realms.elite.astral.AstralService.cross(p)) throw new IllegalStateException("Astrál neotvoril");
        });
        until("svet Astrálu", mc -> mc.level != null && mc.level.dimension() == sk.realms.elite.astral.AstralService.ASTRAL && mc.screen == null);
        command("gamemode spectator @a");
        waitTicks(100);
        String[][] views = {{"ostrov", "46 150 118 150 18", "Rezidencia a most"}, {"zboku", "95 140 40 105 12", "Zboku"}, {"zozadu", "-40 142 -80 -30 14", "Zozadu"}, {"brana", "0.5 110 86 180 -4", "Od brány"}, {"most", "0.5 109.5 58 180 -5", "Most so sochami"}, {"most_sochy", "0.5 109.5 40 145 -4", "Sochy na moste"}, {"most_sochy2", "0.5 109.5 26 -145 -4", "Sochy na druhej strane"}, {"priecelie", "0.5 110 16 180 -22", "Priečelie"},
                {"lod", "0.5 110 -3 180 -4", "Loď so sochami amokov"}, {"lod_socha", "-4 110 -8 90 -4", "Amoky vľavo"}, {"lod_socha2", "4 110 -16 -90 -4", "Amoky vpravo"}, {"lod_zozadu", "0.5 111 -25 0 -8", "Loď od výťahu a Red Moon"}, {"vytah", "3.5 110 -21 160 -8", "Klietkový výťah"},
                {"jedalen", "3.5 124 -23 12 2", "Jedáleň členov"}, {"jedalen_okno", "0.5 124.5 -16 0 -8", "Jedáleň a okno mory"}, {"kabinet", "-7 125 -4 128 14", "Kabinet s mestom na stole"}, {"kabinet2", "-14 124.5 -17 -40 8", "Kabinet z druhej strany"}, {"kniznica", "-7 124.5 -20 145 6", "Knižnica"}, {"kniznica2", "-14 124.5 -32 -55 6", "Knižnica pri kozube"},
                {"spalna", "8.5 124.5 -17.5 -20 6", "Spálňa"}, {"spalna2", "14 124.5 -8 125 6", "Spálňa pri kozube"}, {"spalna3", "8 124.5 -13 -28 8", "Posteľ"}, {"kupele", "7.5 125 -20 -150 12", "Kúpele"},
                {"sien", "0.5 132.5 -27 0 -4", "Sieň siedmich od výťahu"}, {"sien_zozadu", "0.5 134 -3.5 180 6", "Sieň od okna"}, {"kupola", "0.5 132 -18 180 -68", "Nočná kupola"}, {"sien_bok", "-13 134 -30 -45 8", "Sieň z rohu"}};
        if (world && !scene().equals("sidlo_film")) for (String[] v : views) {
            command("execute in realms_elite:astral run tp @a " + v[1]);
            waitTicks(v[0].startsWith("ostrov") ? 200 : v[0].startsWith("z") ? 90 : 40);
            shot("astral/" + v[0], v[2], "astral", null, null);
        }
        command("gamemode creative @a", "clear @a");
        if (world) {
            // Socha sa prebudí, výťah vyvezie Argosa cez všetky podlažia, okno mory sa otvorí.
            for (int i : new int[] {0, 7}) {
                residence((i == 0 ? "1.5 109 " : "-0.5 109 ") + (72.5 - i * 5) + (i == 0 ? " 90 -14" : " -90 -14"));
                waitTicks(40);
                film("sidlo_socha" + i, 70, () -> server(srv -> {
                    ServerPlayer p = player(srv);
                    var at = net.minecraft.core.BlockPos.findClosestMatch(p.blockPosition().relative(p.getDirection(), 6), 6, 5, q -> p.level().getBlockState(q).is(sk.realms.elite.astral.AstralContent.STATUE.get())).orElseThrow();
                    p.gameMode.useItemOn(p, p.level(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
                }));
            }
            residence("0.5 109 -26 180 0");
            waitTicks(30);
            film("sidlo_vytah", 110, () -> {
                residence("0.5 109 -29.5 0 0");
                waitTicks(6);
                server(srv -> ((sk.realms.elite.home.MotorEntity) player(srv).level().getBlockEntity(new net.minecraft.core.BlockPos(0, 109, -30))).go(22));
            });
            residence("0.5 109 24 180 -40");
            waitTicks(60);
            film("sidlo_okno", 90, () -> press(net.minecraft.core.BlockPos.betweenClosed(3, 123, -5, 6, 127, -1), sk.realms.elite.home.HomeContent.PIECES.get(sk.realms.elite.home.Piece.WINDOW_CRANK).get()));
        }
        residence("0.5 109 -8 0 0");
        client("kamera", mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(45);
        });
        for (int i = 0; i < 3; i++) {
            int at = i;
            server(srv -> EliteService.spirit(player(srv), at));
            waitTicks(30);
            client("postoj", mc -> mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.yHeadRot = mc.player.getYRot());
            shot("astral/podoba_" + i, "Astrálna podoba " + (i + 1), "astral", null, null);
        }
        client("kamera zozadu", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        waitTicks(20);
        shot("astral/podoba_zozadu", "Astrálna podoba zozadu", "astral", null, null);
        client("kamera späť", mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
        });
        server(srv -> sk.realms.elite.menu.EliteMenu.open(player(srv)));
        waitTicks(30);
        shot("astral/okno", "Výber astrálnej podoby v okne", "astral", null, null);
        client("zavri", mc -> mc.player.closeContainer());
        waitTicks(5);
    }

    static String block(int x, int y, int z) { return (X + x) + " " + (Y + y) + " " + (Z + z); }

    /** Tmavá sieň so svetlom sviečok a ametystu: obe podoby zo všetkých strán, chôdza, zakrádanie a palica z vlastných očí. */
    private void stage() {
        hall();
        looks();
    }

    void hall() {
        server(srv -> EliteService.appoint(player(srv)));
        command("gamemode creative @a", "clear @a", "give @a realms_elite:cane", "tp @a " + at(0.5, 0, 12.5) + " 180 5");
        waitTicks(40);
        command("fill " + block(-9, -1, 3) + " " + block(9, 9, 22) + " minecraft:purpur_block hollow", "fill " + block(-8, -1, 4) + " " + block(8, -1, 21) + " minecraft:polished_blackstone",
                "fill " + block(-2, -1, 4) + " " + block(2, -1, 21) + " minecraft:purple_concrete", "fill " + block(-1, -1, 4) + " " + block(1, -1, 21) + " minecraft:polished_blackstone_bricks");
        for (int side = -1; side <= 1; side += 2) for (int z = 5; z <= 20; z += 5) command("fill " + block(7 * side, 0, z) + " " + block(7 * side, 8, z) + " minecraft:purpur_pillar",
                "setblock " + block(6 * side, 0, z) + " minecraft:amethyst_block", "setblock " + block(6 * side, 1, z) + " minecraft:amethyst_cluster", "setblock " + block(6 * side, 4, z) + " minecraft:pearlescent_froglight");
        for (int z = 3; z <= 22; z += 19) for (int x = -4; x <= 4; x += 4) command("fill " + block(x - 1, 2, z) + " " + block(x + 1, 6, z) + " minecraft:" + (x == 0 ? "magenta" : "purple") + "_stained_glass");
        for (int x = -4; x <= 4; x += 8) for (int z = 8; z <= 17; z += 3) command("setblock " + block(x, 0, z) + " minecraft:purple_candle[candles=4,lit=true]");
        command("fill " + block(-3, 4, 7) + " " + block(3, 4, 18) + " minecraft:light[level=15]", "time set 14000");
        waitTicks(60);
    }

    private void looks() {
        for (int look = 0; look < Order.LOOKS; look++) {
            int l = look;
            String name = "Maska a plášť";
            server(srv -> {
                ServerPlayer p = player(srv);
                EliteService.look(p, l);
                EliteService.apply(p, true, l);
            });
            client("spredu", mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                mc.options.fov().set(48);
            });
            int[] yaw = {180, 140, 90};
            for (int i = 0; i < yaw.length; i++) {
                command("tp @a " + at(0.5, 0, 12.5) + " " + yaw[i] + " 4");
                waitTicks(14);
                shot("podoba/" + look + "_" + i, name + new String[]{" spredu", " mierne zboku", " spredu, druhé svetlo"}[i], "world", null, null);
            }
            client("chôdza", mc -> mc.options.keyUp.setDown(true));
            command("tp @a " + at(0.5, 0, 15.5) + " 180 4");
            waitTicks(9);
            shot("podoba/" + look + "_chodza", name + ": chôdza", "world", null, null);
            client("stoj", mc -> mc.options.keyUp.setDown(false));
            command("tp @a " + at(0.5, 0, 10.5) + " 180 4");
            client("zozadu", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
            waitTicks(16);
            shot("podoba/" + look + "_chrbat", name + " zozadu", "world", null, null);
            client("bok", mc -> mc.options.keyShift.setDown(true));
            waitTicks(8);
            shot("podoba/" + look + "_zakradanie", name + ": zakrádanie", "world", null, null);
            client("vstaň", mc -> {
                mc.options.keyShift.setDown(false);
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.options.fov().set(70);
                mc.options.hideGui = false;
            });
            waitTicks(12);
            shot("palica/ruka" + look, "Palica z vlastných očí", "world", null, null);
            command("clear @a");
            waitTicks(12);
            shot("palica/prazdna" + look, "Rukavica z vlastných očí", "world", null, null);
            command("give @a realms_elite:cane");
            client("bez lišty", mc -> mc.options.hideGui = true);
        }
        server(srv -> EliteService.apply(player(srv), false, 0));
        command("time set 6000");
    }

    /** Všetky štyri podoby, vedľa nich obyčajný hráč ako mierka. */
    private void styles() {
        hall();
        command("clear @a", "summon minecraft:mannequin " + at(2.1, 0, 12.5) + " {Rotation:[180f,0f]}");
        client("kamera", mc -> mc.options.fov().set(50));
        for (int i = 0; i < Order.LOOKS + Order.SPIRITS; i++) {
            int look = Order.model(i >= Order.LOOKS, i >= Order.LOOKS ? i - Order.LOOKS : i);
            server(srv -> sk.realms.elite.net.EliteNetwork.look(player(srv), look));
            for (int side = 0; side < 3; side++) {
                int s = side;
                client("strana", mc -> mc.options.setCameraType(s < 2 ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.THIRD_PERSON_BACK));
                command("tp @a " + at(0.5, 0, 12.5) + " " + (side == 1 ? 145 : 180) + " 4");
                waitTicks(16);
                client("postoj", mc -> mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.yHeadRot = mc.player.getYRot());
                shot("styl/" + i + "_" + side, Looks.NAMES[look], "world", null, null);
            }
        }
        server(srv -> {
            ServerPlayer p = player(srv);
            var m = EliteService.member(p);
            m.magic = true;
            EliteService.restore(p);
            EliteMenu.open(p);
        });
        until("okno", mc -> mc.screen instanceof EliteScreen s && s.getMenu().view() != null);
        waitTicks(12);
        shot("styl/okno", "Podoba v okne", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
    }

    private static String scene() {
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("review-scene.txt");
            return Files.isRegularFile(file) ? Files.readString(file).trim() : "";
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Vec3 spot(double x, double y, double z) { return new Vec3(X + x, Y + y, Z + z); }

    static String at(double x, double y, double z) { return String.format(Locale.ROOT, "%.2f %.2f %.2f", X + x, Y + y, Z + z); }

    /** Lúka s kvetmi a lampou; hmyz stojí na mieste, aby ostal v zábere. */
    private void insects() {
        command("gamemode spectator @a");
        look(new Vec3(X + 0.5, Y + 2.3, Z - 0.6), new Vec3(X + 0.5, Y + 1.15, Z + 1.9));
        waitTicks(40);
        for (int i = 0; i < 7; i++) command("setblock " + block(i - 3, 0, 3 + i % 2) + " minecraft:" + new String[]{"poppy", "dandelion", "cornflower", "oxeye_daisy", "allium", "azure_bluet", "pink_tulip"}[i]);
        command("setblock " + block(4, 0, 3) + " minecraft:polished_blackstone_wall", "setblock " + block(4, 1, 3) + " minecraft:lantern");
        for (int i = 0; i < 6; i++) command("summon realms_elite:butterfly " + at(-1.9 + i * 0.95, 0.75 + (i & 1) * 0.12, 1.9) + " {NoAI:1b,Species:" + i + ",Rotation:[" + (160 + i * 8) + "f,0f]}",
                "summon realms_elite:moth " + at(-1.9 + i * 0.95, 1.6 + (i & 1) * 0.12, 1.9) + " {NoAI:1b,Species:" + i + ",Rotation:[" + (160 + i * 8) + "f,0f]}");
        waitTicks(30);
        shot("hmyz/divy", "Dvanásť druhov: hore mory, dole motýle", "world", null, null);
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            for (var e : p.level().getEntitiesOfClass(InsectEntity.class, p.getBoundingBox().inflate(16))) EliteService.touch(p, e);
        });
        waitTicks(80);
        shot("hmyz/tvoj", "Po tvojom dotyku: fialové akumy a ružové amoky", "world", null, null);
        look(new Vec3(X - 0.9, Y + 1.55, Z + 0.7), new Vec3(X - 0.95, Y + 1.2, Z + 1.9));
        waitTicks(15);
        shot("hmyz/zblizka", "Zblízka", "world", null, null);
        client("zásah", mc -> mc.level.entitiesForRendering().forEach(e -> {
            if (e instanceof InsectEntity i) i.hurtTime = 60;
        }));
        waitTicks(8);
        shot("hmyz/zasah", "Po zásahu sčervenejú", "world", null, null);
        command("kill @e[type=realms_elite:moth]", "kill @e[type=realms_elite:butterfly]");
    }

    /** Premena za súmraku pri pohľade spredu (osem okamihov), potom obe podoby a palica za dňa. */
    private void change() {
        server(srv -> EliteService.appoint(player(srv)));
        command("gamemode creative @a", "clear @a", "give @a realms_elite:cane", "tp @a " + at(0.5, 0, 12.5) + " 180 5", "time set 13000");
        client("kamera", mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(45);
        });
        waitTicks(40);
        shot("premena/0", "Pred premenou: civil s palicou", "world", null, null);
        int[] when = {7, 16, 26, 36, 44, 50, 58, 72};
        String[] what = {"Akumy a amoky vyletia z kryštálu", "Dve špirály stúpajú okolo teba", "Kŕdeľ sa sťahuje", "Zámotok ťa zahalí", "Tesne pred výmenou podoby", "Záblesk a rozlet", "Iskry a nová podoba", "Kŕdeľ sa vracia do kryštálu"};
        for (int round = 0; round < 2; round++) {
            String p = round == 0 ? "premena/" : "navrat/";
            server(srv -> {
                var no = EliteService.change(player(srv));
                if (no != sk.realms.elite.core.Order.Refusal.NONE) throw new IllegalStateException("premena sa nespustila: " + no);
            });
            int at = 2;
            for (int i = 0; i < when.length; i++) {
                waitTicks(Math.max(1, when[i] - at - 2));
                at = when[i];
                if (round == 0 || i == 3 || i == 5) shot(p + (i + 1), (round == 0 ? "" : "Návrat: ") + what[i], "world", null, null);
                else waitTicks(2);
            }
            waitTicks(30);
            if (round == 0) {
                shot("premena/9", "Magická podoba za súmraku: oči a kryštál svietia", "world", null, null);
                server(srv -> EliteService.look(player(srv), 0));
                client("kamera", mc -> {
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                    mc.options.fov().set(45);
                });
                command("time set 13000");
                waitTicks(30);
            }
        }
        command("time set 6000");
        client("kamera späť", mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
        });
    }

    /** Skúšanie členov: okno výberu, Nekromant s Kosou v oboch farbách, návrhy Dimenzionistu a Prízraka, obsadená pozícia. */
    private void members() {
        hall();
        server(srv -> sk.realms.elite.trial.TrialMenu.open(player(srv)));
        until("okno členov", mc -> mc.screen instanceof sk.realms.elite.trial.client.TrialScreen s && s.getMenu().view() != null);
        int[] seats = {0, sk.realms.elite.trial.Trial.NECROMANCER, sk.realms.elite.trial.Trial.DIMENSIONIST, sk.realms.elite.trial.Trial.PHANTOM, sk.realms.elite.trial.Trial.MIND_ARCHITECT, sk.realms.elite.trial.Trial.PACK_LORD};
        for (int seat : seats) {
            client("člen", mc -> ((sk.realms.elite.trial.client.TrialScreen) mc.screen).pick(seat));
            waitTicks(8);
            shot("clenovia/okno_" + seat, "Výber člena", "gui", null, null);
        }
        client("zavrieť", mc -> mc.player.closeContainer());
        for (int look : new int[]{2, 3, 4, 5, 9, 10, 23}) {
            int l = look, seat = look < 4 ? sk.realms.elite.trial.Trial.NECROMANCER : look == 4 ? sk.realms.elite.trial.Trial.DIMENSIONIST : look == 5 ? sk.realms.elite.trial.Trial.PHANTOM : look == 9 ? sk.realms.elite.trial.Trial.MIND_ARCHITECT : look == 23 ? sk.realms.elite.trial.Trial.PACK_LORD : sk.realms.elite.trial.Trial.JUDGE;
            command("clear @a");
            server(srv -> {
                sk.realms.elite.trial.Trial.play(player(srv), seat);
                sk.realms.elite.trial.Trial.color(player(srv), seat, l == 3 ? 1 : 0);
            });
            client("spredu", mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                mc.options.fov().set(50);
                mc.player.getInventory().setSelectedSlot(0);
            });
            for (int turn = 0; turn < 3; turn++) {
                if (turn == 2) client("zozadu", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
                command("tp @a " + at(0.5, 0, 12.5) + " " + (turn == 0 ? 165 : turn == 1 ? 120 : 200) + " 5");
                waitTicks(turn == 0 ? 50 : 14);
                shot("clenovia/" + Looks.NAMES[look] + "_" + turn, "Skúšaný člen: " + Looks.NAMES[look], "world", null, null);
            }
        }
        server(srv -> sk.realms.elite.trial.TrialMenu.open(player(srv)));
        until("okno členov", mc -> mc.screen instanceof sk.realms.elite.trial.client.TrialScreen s && s.getMenu().view() != null);
        waitTicks(8);
        shot("clenovia/okno_prizrak_teraz", "Keď si práve Prízrak", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> sk.realms.elite.trial.Trial.play(player(srv), 0));
    }

    private void windows() {
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            var m = EliteService.member(p);
            m.cane.clear();
            m.seen = 0b0110_1101_0011;
            m.magic = true;
            EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, 1));
            EliteService.order(srv).store(p.getUUID(), Order.piece(Order.BUTTERFLY, 0));
            EliteMenu.open(p);
        });
        until("okno", mc -> mc.screen instanceof EliteScreen s && s.getMenu().view() != null);
        client("palica do ruky", mc -> {
            var inv = mc.player.getInventory();
            for (int i = 0; i < 9; i++) if (inv.getItem(i).is(sk.realms.elite.content.EliteContent.CANE.get())) inv.setSelectedSlot(i);
        });
        waitTicks(12);
        shot("gui/podoba", "Okno zakladateľa: Podoba", "gui", "podoba", null);
        for (int tab = 1; tab < 3; tab++) {
            int t = tab;
            client("záložka", mc -> ((EliteScreen) mc.screen).selectTab(t));
            waitTicks(6);
            shot("gui/" + (tab == 1 ? "palica" : "elita"), "Okno zakladateľa: " + (tab == 1 ? "Palica" : "Elita"), "gui", null, null);
        }
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
        world();
    }

    /** EliNews: okno pred založením, prevaha po dvoch týždňoch, zvolený strach a tajná strana v novinách. */
    private void midnight() {
        server(srv -> {
            ServerPlayer p = player(srv);
            EliteService.appoint(p);
            EliteMenu.open(p);
        });
        until("okno", mc -> mc.screen instanceof EliteScreen s && s.getMenu().view() != null);
        client("polnoc", mc -> ((EliteScreen) mc.screen).selectTab(EliteScreen.TAB_PRESS));
        waitTicks(8);
        shot("polnoc/zaciatok", "EliNews pred založením", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        server(srv -> WorldScene.paper(srv, player(srv)));
        server(srv -> srv.getCommands().performPrefixedCommand(player(srv).createCommandSourceStack(), "pretoc 14"));
        waitTicks(340);
        server(srv -> {
            if (!sk.realms.elite.world.Press.ink(player(srv), Order.FEAR)) throw new IllegalStateException("atrament");
        });
        server(srv -> srv.getCommands().performPrefixedCommand(player(srv).createCommandSourceStack(), "pretoc 2"));
        waitTicks(100);
        server(srv -> EliteMenu.open(player(srv)));
        until("okno", mc -> mc.screen instanceof EliteScreen s && s.getMenu().view() != null);
        client("polnoc", mc -> ((EliteScreen) mc.screen).selectTab(EliteScreen.TAB_PRESS));
        waitTicks(8);
        shot("polnoc/strach", "EliNews: titulka, strach a prevaha nad mestskými novinami", "gui", null, null);
        client("nadšenie", mc -> ((EliteScreen) mc.screen).ink(Order.JOY));
        waitTicks(12);
        client("titulka", mc -> ((EliteScreen) mc.screen).headline(((EliteScreen) mc.screen).getMenu().view().paper.stories.size() - 1));
        waitTicks(12);
        shot("polnoc/nadsenie", "EliNews: iná titulka a nadšenie", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
        server(srv -> {
            ServerPlayer p = player(srv);
            var press = sk.realms.economy.world.PowerService.state(srv).press;
            for (var paper : press.papers.values()) if (!paper.city()) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sk.realms.economy.content.PowerItems.newspaper(paper.latest()));
            sk.realms.economy.menu.PowerMenu.open(p, sk.realms.economy.menu.PowerMenu.Kind.READ, null, null, sk.realms.economy.content.PowerItems.json(press.papers.values().stream().filter(x -> !x.city()).findFirst().orElseThrow().latest()));
        });
        until("noviny", mc -> mc.screen instanceof sk.realms.economy.client.PaperScreen);
        waitTicks(10);
        shot("polnoc/titulka", "Titulka, ako ju vidí mesto", "gui", null, null);
        client("tajná strana", mc -> ((sk.realms.economy.client.PaperScreen) mc.screen).selectTab(sk.realms.economy.client.PaperScreen.TAB_SECRET));
        waitTicks(8);
        shot("polnoc/strana", "Tajná strana, ktorú vidí len Elita", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
    }

    /** Záložky Svet a Meno: firmy zakladateľa, mesto, štát s otvoreným návrhom a amok vypustený na mesto. */
    private void world() {
        server(srv -> {
            ServerPlayer p = player(srv);
            WorldScene.firms(srv, p);
            if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) WorldScene.state(srv, p);
            Order o = EliteService.order(srv);
            while (o.member(p.getUUID()).cane.size() < Order.CANE) o.store(p.getUUID(), o.member(p.getUUID()).cane.size() == 1 ? Order.BUTTERFLY : Order.MOTH);
            EliteMenu.open(p);
        });
        until("okno", mc -> mc.screen instanceof EliteScreen s && s.getMenu().view() != null && !s.getMenu().view().places.isEmpty());
        client("svet", mc -> ((EliteScreen) mc.screen).selectTab(EliteScreen.TAB_WORLD));
        waitTicks(8);
        shot("gui/svet", "Svet: miesta a čo ich ľudia cítia", "gui", null, null);
        client("štát", mc -> ((EliteScreen) mc.screen).pick("state"));
        waitTicks(6);
        shot("gui/svet_stat", "Svet: štát a hlasovanie, ktorým vie akuma pohnúť", "gui", null, null);
        client("mesto", mc -> ((EliteScreen) mc.screen).pick("city"));
        waitTicks(4);
        client("amok", mc -> ((EliteScreen) mc.screen).press(sk.realms.elite.net.EliteNetwork.Action.CALM));
        waitTicks(12);
        shot("gui/svet_pokoj", "Svet: amok priniesol mestu týždeň pokoja", "gui", null, null);
        client("meno", mc -> ((EliteScreen) mc.screen).selectTab(EliteScreen.TAB_NAME));
        waitTicks(8);
        shot("gui/meno", "Meno: čo zakladateľovi vo svete peňazí nikto nevezme", "gui", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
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
                    RealmsElite.LOGGER.error("[review] server", e);
                    errors.add("server: " + e.getMessage());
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

    /** Snímka za každý tik hry; svet beží spomalene, aby ju stihol nakresliť. Video z nich zloží tools/review/video.sh. */
    void film(String name, int frames) { film(name, 0, frames); }

    /** Pokračuje v zázname od snímky {@code from}. */
    void film(String name, int from, int to) {
        int frames = to;
        int[] n = {from};
        long[] last = {-1};
        steps.add(mc -> {
            if (mc.level.getGameTime() == last[0]) return n[0] >= frames;
            last[0] = mc.level.getGameTime();
            Path file = out.resolve("video").resolve(name).resolve(String.format(Locale.ROOT, "%04d.png", n[0]++));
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
    }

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
        root.addProperty("mod", RealmsElite.MODID);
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
            RealmsElite.LOGGER.error("[review] Nepodarilo sa zapísať captures.json", e);
        }
    }

    /** Čo sa má diať každý tik popri scenári, napríklad chôdza na mieste. */
    Consumer<Minecraft> always = mc -> { };

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) always.accept(mc);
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
            RealmsElite.LOGGER.error("[review] Snímanie zlyhalo", e);
            steps.clear();
            writeIndex(e.toString());
            mc.stop();
        }
    }
}

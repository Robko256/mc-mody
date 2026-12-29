package sk.realms.civilization.client.review;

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
import java.util.UUID;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.client.CivScreen;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.economy.people.Look;
import sk.realms.civilization.core.Names;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Priority;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;
import sk.realms.civilization.world.FamilyService;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.WorkService;

/**
 * Automatické snímky z reálneho klienta pre vizuálny náhľad míľnika (len vývoj, vlastnosť {@code realms.review.civilization}).
 * Plochý svet: všetky stavby zvonka, osada od náhľadu plánu po hotové námestie, obrazovky, noc a bloky zblízka.
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.civilization";
    private static final int TIMEOUT_TICKS = 20 * 30;
    private static final String HALL = CivContent.TOWN_HALL.getId().toString();
    private static final String WAREHOUSE = CivContent.WAREHOUSE.getId().toString();

    private final Path out;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final JsonArray shots = new JsonArray();
    private final List<String> errors = new ArrayList<>();
    private int pendingWrites;
    private int ticks;
    private boolean started;
    private int stepTicks;

    private ReviewCapture(Path out) {
        this.out = out;
    }

    public static void initIfEnabled() {
        String dir = System.getProperty(PROPERTY);
        if (dir == null || dir.isBlank()) return;
        ReviewCapture capture = new ReviewCapture(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> capture.tick());
        RealmsCivilization.LOGGER.info("[review] Snímanie screenshotov zapnuté → {}", dir);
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
                worldFolder = folder;
                // hranie = obyčajný svet a hra na prežitie, všetko ostatné plochý svet v tvorivom režime.
                boolean play = scene().equals("hranie") || scene().equals("miesta") || scene().equals("prve_mesto") || scene().equals("prve_mesto_prikaz");
                // prve_mesto = nový obyčajný svet s hotovým mestom, prve_mesto_flat = to isté v plochom svete, prve_mesto_prikaz = len príchod a príkaz /mesto,
                // prve_mesto_zivot = koľko ľudí mesta pracuje a chodí, ráno a na obed.
                sk.realms.civilization.world.FirstTown.auto = scene().startsWith("prve_mesto");
                java.util.function.Function<net.minecraft.core.HolderLookup.Provider, net.minecraft.world.level.levelgen.WorldDimensions> world =
                        play ? WorldPresets::createNormalWorldDimensions : WorldPresets::createFlatWorldDimensions;
                LevelSettings settings = new LevelSettings("review", play ? GameType.SURVIVAL : GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(play ? 20261224L : 20261221L, false, false), world, mc.screen);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        until("hráč vo svete", mc -> mc.player != null && mc.level != null && mc.screen == null);
        if (scene().equals("hranie")) {
            playScript();
            finish();
            return;
        }
        if (scene().startsWith("prve_mesto_etela")) {
            etelaScript(!scene().endsWith("vziat"));
            finish();
            return;
        }
        if (scene().startsWith("prve_mesto")) {
            firstTownScript();
            finish();
            return;
        }
        if (scene().equals("miesta")) {
            spotsScript();
            finish();
            return;
        }
        if (scene().equals("dane")) {
            taxScript();
            finish();
            return;
        }
        command("time set 6000", "weather clear 100000", "difficulty peaceful", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule spawn_mobs false");
        waitTicks(60);

        client("skryť HUD", mc -> mc.options.hideGui = true);
        // REVIEW_SCENE: stavby = celý katalóg, podniky = len budovy s prácou, osada = stavanie (C2), praca = práca a jedlo (C3), c3 = podniky aj praca,
        // cesty = Hlavné mesto s cestami, mesto = jeho katalóg aj cesty, inak všetko.
        String scene = scene();
        boolean all = scene.isEmpty();
        if (all || scene.equals("stavby")) catalogScript(b -> true);
        // domy = len obytné domy do katalógu, domy_obchod = len jedno zameranie, domy_a = len jedna podoba.
        if (scene.startsWith("domy_")) catalogScript(b -> b.kind().home() && (b.id().startsWith(scene.substring(5) + "_") || b.id().endsWith(scene.substring(4))));
        // verejne = radnica, banka, kaviareň, kúpele a aréna do katalógu, verejne_trade = len jedno zameranie aj zvnútra.
        if (scene.startsWith("verejne")) catalogScript(b -> isPublic(b.kind()) && (scene.equals("verejne") ? b.focus() != Focus.CAPITAL || b.kind().institution() : b.id().startsWith(scene.substring(8) + "_")));
        // nove = ostatné budovy v novom vzhľade do katalógu, nove_trade = jedno zameranie aj zvnútra, nove_church = jeden druh.
        if (scene.startsWith("nove")) catalogScript(b -> b.id().endsWith("_m") && !isPublic(b.kind()) && (scene.equals("nove") || b.id().startsWith(scene.substring(5) + "_") || java.util.List.of(scene.split("_")).contains(b.kind().key()) && b.focus() == Focus.TRADE));
        if (scene.equals("zariadenie")) furnishedScript();
        // budovy = budovy podnikov s blokmi osady zo sikma, z ulice a zvnútra (REVIEW_VENUES = len niektoré).
        if (scene.equals("budovy")) venueScript();
        // hlavne = len katalóg stavieb Hlavného mesta z celých blokov (docs/economy/61).
        if (scene.equals("hlavne")) catalogScript(b -> b.focus() == Focus.CAPITAL);
        if (scene.equals("financne")) catalogScript(b -> b.focus() == Focus.FINANCE);
        if (scene.equals("domy")) catalogScript(b -> b.kind().home());
        if (scene.equals("podniky") || scene.equals("c3")) catalogScript(b -> b.kind().workplace());
        if (all || scene.equals("osada")) {
            settlementScript();
            blockScript();
        }
        // Hráč má len jednu osadu, preto práca beží vo vlastnom spustení.
        if (scene.equals("praca") || scene.equals("c3")) {
            workScript();
            workBlockScript();
        }
        if (scene.equals("mesto") || scene.equals("cesty")) {
            if (scene.equals("mesto")) catalogScript(b -> b.focus() == Focus.CAPITAL);
            roadScript();
        }
        // rodiny = škola, ošetrovňa a cintorín do katalógu a život ľudí (C4), ludia = to isté bez katalógu.
        if (scene.equals("rodiny")) catalogScript(b -> b.kind() == Blueprint.Kind.SCHOOL || b.kind() == Blueprint.Kind.INFIRMARY || b.kind() == Blueprint.Kind.CEMETERY);
        if (scene.equals("rodiny") || scene.equals("ludia")) familyScript();
        // remesla = dielne a baňa do katalógu, mesto s výrobou a kuriérmi (C5), dielne = to isté bez katalógu.
        if (scene.equals("vtaky")) birdScript();
        if (scene.equals("tvare")) populationScript();
        if (scene.equals("vek")) ageScript();
        if (scene.equals("ulica")) streetScript();
        // svedkovia = reakcie ľudí na ulici, krádež, svedok na ceste za strážou, stráž a plagáty (docs/civilization/38).
        if (scene.equals("svedkovia")) lawScript();
        // zivoty = reči nad hlavou, tajomstvo v noci, návrat, okno „Ľudia a ty“ a príbeh na karte (docs/civilization/40).
        if (scene.equals("zivoty")) livesScript();
        // robota = viditeľná práca: roľníci na poli a remeselníci v dielni, videá a koľko sa kto za minútu nachodí.
        if (scene.equals("robota")) choreScript();
        if (scene.equals("hry")) gamesScript();
        if (scene.equals("odevy")) outfitScript();
        if (scene.equals("remesla")) catalogScript(b -> b.kind().workshop());
        if (scene.equals("remesla") || scene.equals("dielne")) craftScript();
        // trznice = tržnica a pokladnica do katalógu, peniaze = osada s účtom, obchodom, parcelami a firmou (C6).
        if (scene.equals("trznice")) catalogScript(b -> b.kind() == Blueprint.Kind.MARKET || b.kind() == Blueprint.Kind.TREASURY);
        if (scene.equals("peniaze")) moneyScript();
        // straznice = strážnice do katalógu, sprava = štvrť, hradby, stráže, údržba a správcovia (C7).
        if (scene.equals("straznice")) catalogScript(b -> b.kind() == Blueprint.Kind.GUARDHOUSE);
        if (scene.equals("sprava")) townScript();
        // palac = palác do katalógu, vecer = večer v sále, tanec na video a obrazovky podsvetia (P2).
        if (scene.equals("palac")) catalogScript(b -> b.kind() == Blueprint.Kind.PALACE);
        if (scene.equals("vecer")) denScript();
        // dielna = bylinkáreň do katalógu, dielňa v pivnici a obrazovky látok, štvrtí, razie a liečby (P3).
        if (scene.equals("dielna")) {
            catalogScript(b -> b.kind() == Blueprint.Kind.HERBARY);
            labScript();
        }
        // sidla = dedina a stanica pri hlavnom meste, vozy, sťahovanie a výprava do Netheru (C8).
        if (scene.equals("sidla")) realmScript();
        // instituce = prístav, lodenica, kostol, fakulta a úrad do katalógu; haciky = osada, v ktorej fungujú, so štátom okolo (C9).
        if (scene.equals("instituce")) catalogScript(b -> b.kind().institution());
        if (scene.equals("haciky")) hookScript();
        if (scene.equals("clovek")) mindScript();
        finish();
    }

    private static String scene() {
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("review-scene.txt");
            return Files.isRegularFile(file) ? Files.readString(file).trim() : "";
        } catch (IOException e) {
            return "";
        }
    }

    // ---------------------------------------------------------------- stavby do katalógu

    /** Stavby zvonka; z týchto snímok sú aj obrázky v katalógu (tools/art/civ/katalog.py). */
    private void catalogScript(Predicate<Blueprint> wanted) {
        command("gamemode spectator @a");
        int i = 0;
        for (Blueprint plan : Blueprint.all().stream().filter(wanted).toList()) {
            BlockPos front = new BlockPos(1000 + i++ * 200, -60, 1000), origin = plan.origin(front, Direction.SOUTH);
            command("tp @a " + front.getX() + " -40 " + front.getZ());
            waitTicks(25);
            server(srv -> {
                Settlement s = new Settlement(UUID.randomUUID(), "", UUID.randomUUID(), "", front, 48, 0);
                for (Material m : Material.values()) s.stock().add(new ItemStackTemplate(m.item()), 20_000, Stock.Reason.PLAYER, 0);
                BuildService.devRush(srv.overworld(), s, new Site(UUID.randomUUID(), s.id(), plan.id(), origin, Direction.SOUTH));
            });
            aim(plan, origin, Direction.SOUTH, 0.6, 21);
            waitTicks(35);
            shot("stavby/" + plan.id(), plan.id(), "world", plan.id(), null);
            if (scene().startsWith("verejne") || scene().equals("hlavne")) {
                look(new Vec3(origin.getX() - 8.5, origin.getY() + 1.7, origin.getZ() + 15), new Vec3(origin.getX() + 1, origin.getY() + 5.2, origin.getZ()));
                waitTicks(15);
                shot("ulica/" + plan.id(), plan.id(), "world", plan.id(), null);
                if (scene().startsWith("verejne_")) {
                    int n = 0;
                    for (double[] c : rooms(plan.kind())) {
                        look(new Vec3(origin.getX() + c[0], origin.getY() + c[1], origin.getZ() + c[2]), new Vec3(origin.getX() + c[3], origin.getY() + c[4], origin.getZ() + c[5]));
                        waitTicks(15);
                        shot("izby/" + plan.id() + "_" + n++, plan.id(), "world", plan.id(), null);
                    }
                }
            }
            if (scene().startsWith("nove_")) {
                look(new Vec3(origin.getX() - 9.5, origin.getY() + 1.7, origin.getZ() + 17), new Vec3(origin.getX() + 1, origin.getY() + 5.2, origin.getZ()));
                waitTicks(15);
                shot("ulica/" + plan.id(), plan.id(), "world", plan.id(), null);
                interior(plan, origin, 2);
                int n = 2;
                for (double[] c : corners(plan.kind())) {
                    look(new Vec3(origin.getX() + c[0], origin.getY() + c[1], origin.getZ() + c[2]), new Vec3(origin.getX() + c[3], origin.getY() + c[4], origin.getZ() + c[5]));
                    waitTicks(15);
                    shot("izby/" + plan.id() + "_" + n++, plan.id(), "world", plan.id(), null);
                }
            }
            if (scene().startsWith("domy_") && plan.focus() != Focus.CAPITAL) {
                look(new Vec3(origin.getX() + 7.5, origin.getY() + 1.7, origin.getZ() + 11), new Vec3(origin.getX() - .5, origin.getY() + 4.2, origin.getZ()));
                waitTicks(15);
                shot("ulica/" + plan.id(), plan.id(), "world", plan.id(), null);
                BlockPos in = plan.entrance(origin, Direction.SOUTH);
                Vec3 eye = Vec3.atBottomCenterOf(in).add(0, 1.7, -1.4);
                for (int up = 0; up < 2; up++) {
                    Vec3 from = up == 0 ? eye : new Vec3(origin.getX() + .5, origin.getY() + 6.7, origin.getZ() - 2.5);
                    look(from, from.add(-3, -1.3, -3.5));
                    waitTicks(15);
                    shot("vnutri/" + plan.id() + "_" + up, plan.id(), "world", plan.id(), null);
                }
            }
        }
    }

    /** Zariadené izby (docs/civilization/30): domy všetkých zameraní a každý druh stavby raz, z miesta, odkiaľ vidno najviac nábytku. */
    private void furnishedScript() {
        command("gamemode spectator @a", "time set 6000");
        int i = 0;
        for (Blueprint plan : Blueprint.all().stream().filter(b -> b.focus() != Focus.CAPITAL && b.kind() != Blueprint.Kind.CEMETERY && (b.kind().home() || b.focus().ordinal() % 6 == b.kind().ordinal() % 6)).toList()) {
            BlockPos front = new BlockPos(1000 + i++ * 200, -60, 1000), origin = plan.origin(front, Direction.SOUTH);
            command("tp @a " + front.getX() + " -40 " + front.getZ());
            waitTicks(25);
            server(srv -> {
                Settlement s = new Settlement(UUID.randomUUID(), "", UUID.randomUUID(), "", front, 48, 0);
                for (Material m : Material.values()) s.stock().add(new ItemStackTemplate(m.item()), 20_000, Stock.Reason.PLAYER, 0);
                BuildService.devRush(srv.overworld(), s, new Site(UUID.randomUUID(), s.id(), plan.id(), origin, Direction.SOUTH));
            });
            waitTicks(20);
            interior(plan, origin, 2);
        }
    }

    private static boolean isPublic(Blueprint.Kind k) { return k == Blueprint.Kind.TOWN_HALL || k == Blueprint.Kind.TREASURY || k == Blueprint.Kind.TAVERN || k == Blueprint.Kind.BATHS || k == Blueprint.Kind.ARENA; }

    /** Miesta kamery vo verejných budovách (docs/civilization/35): oko a cieľ voči stavbe. */
    private static double[][] rooms(Blueprint.Kind kind) {
        return switch (kind) {
            case TOWN_HALL -> new double[][]{{2.5, 1.8, -.8, 0, 1.2, -7}, {4.8, 6.8, -1.3, -1, 5.8, -8}, {-5.8, 6.8, -10.2, -8, 5.8, -7}, {-5.8, 1.8, -5.2, -8, 1, -11}, {-6, 16.8, -1.5, -7.5, 11, 9}};
            case TREASURY -> new double[][]{{.5, 4, -1.4, .5, 3.2, -9}, {-6.6, 4, -2, 6, 2.6, -8}, {-6.3, 4, -8.2, 6, 2.8, -11}, {.5, 3.8, -8.5, 1, 2.8, -12}};
            case TAVERN -> new double[][]{{5.5, 1.8, -.3, -5, .8, -8}, {-1.5, 1.8, -5.5, -4, .9, -10}, {-3.2, 6.8, .4, -7, 5.4, -4}, {3.2, 11, .2, -3, 9.6, -7}, {7.6, 1.8, 6.6, -4, .8, 2}};
            case BATHS -> new double[][]{{.5, 1.8, -2.6, .5, .4, -11}, {-7.5, 1.8, -.6, 4.5, .9, -3}, {-6.8, 1.8, -4.8, -9, .9, -14}, {7.4, 1.8, -4.6, 8.8, .9, -14}, {4.5, 7.4, -4.6, -2, 0, -11}};
            default -> new double[][]{{.5, 1.8, 1.4, .5, 1.6, -12}, {10, 6.8, -5, -5, 0, -18}, {0.5, 1.8, -8, 0, 1.5, -24}, {-3.2, 1.7, -1.4, -9, .8, -2.5}, {-11.5, 6.8, -13, 3, 2, -12}};
        };
    }

    /** Miesta kamery v ostatných budovách (docs/civilization/37), kde samotný nábytok neukáže to hlavné. */
    private static double[][] corners(Blueprint.Kind kind) {
        return switch (kind) {
            case MARKET -> new double[][]{{9, 1.8, -5.5, -6, 1.2, -7}};
            case CHURCH -> new double[][]{{.5, 2.6, -4.6, .5, 3.6, -22}, {-5.5, 1.8, -17, 2, 6, -21}};
            case ACADEMY -> new double[][]{{.5, 2, -1.5, .5, 3.4, -11}, {-7, 6.8, -2, 3, 6, -12}};
            case INFIRMARY -> new double[][]{{.5, 1.8, -1.5, .5, 1.6, -9}};
            case BAKERY -> new double[][]{{3.5, 1.8, -7, -3, .8, -10}};
            case BREWERY -> new double[][]{{.5, 1.9, -1.2, .5, 1.6, -12}};
            case SMITHY -> new double[][]{{1.8, 1.9, -.6, -1.5, 1, -7}};
            case SAWMILL -> new double[][]{{4.5, 2.6, 1.5, -1, .8, -7}, {17, 4.5, 2, 8, 2.4, -6}};
            case WAREHOUSE -> new double[][]{{2.5, 1.8, -1.5, -5, 1, -12}, {5.5, 6.8, -1.5, -6, 5.6, -12}};
            case SHIPYARD -> new double[][]{{-6.5, 5.5, .5, 1, 3, -13}};
            case MINE -> new double[][]{{6.5, 2, 6, 6.5, 1.8, -9}};
            case PORT -> new double[][]{{-10, 5, 14, 2, 4.5, 0}, {8.5, 1.8, -.5, 8.5, 6, -7}};
            case CEMETERY -> new double[][]{{.5, 2.4, 10, .5, 1.8, -8}};
            case FARM -> new double[][]{{-6, 4, 11, 5, 3, -3}};
            default -> new double[0][];
        };
    }

    /** Miestnosti stavby z výšky očí, odkiaľ vidno najviac nábytku; každá snímka z iného poschodia. */
    private void interior(Blueprint plan, BlockPos origin, int shots) {
        lastRoom = -1000;
        for (int n = 0; n < shots; n++) {
            int turn = n;
            server(srv -> {
                var level = srv.overworld();
                List<Vec3> pieces = new ArrayList<>();
                java.util.Set<BlockPos> rooms = new java.util.HashSet<>();
                for (Blueprint.Part part : plan.layout(Direction.SOUTH)) {
                    Block b = part.state().getBlock();
                    if (!(b instanceof sk.realms.civilization.content.Furniture || b instanceof sk.realms.civilization.content.Furniture.Table)) continue;
                    BlockPos at = origin.offset(part.at());
                    pieces.add(Vec3.atCenterOf(at));
                    for (BlockPos q : BlockPos.betweenClosed(at.offset(-6, 0, -6), at.offset(6, 0, 6))) if (level.getBlockState(q).isAir() && level.getBlockState(q.above()).isAir() && !level.getBlockState(q.below()).isAir()) rooms.add(q.immutable());
                }
                double best = 0;
                Vec3 from = null, to = null;
                for (BlockPos q : rooms) {
                    Vec3 eye = Vec3.atBottomCenterOf(q).add(0, 1.6, 0);
                    for (int a = 0; a < 8; a++) {
                        Vec3 dir = new Vec3(Math.cos(a * Math.PI / 4), -.25, Math.sin(a * Math.PI / 4)).normalize();
                        double score = 0;
                        for (Vec3 v : pieces) {
                            Vec3 d = v.subtract(eye);
                            if (d.length() < 1.5 || d.length() > 9 || d.normalize().dot(dir) < .72) continue;
                            var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, v, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player(srv)));
                            if (hit.getLocation().distanceTo(v) < .9) score += 1;
                        }
                        if (turn == 1 && Math.abs(q.getY() - lastRoom) < 3) score = 0;
                        if (score > best) { best = score; from = eye; to = eye.add(dir.scale(4)); }
                    }
                }
                if (from == null) return;
                lastRoom = BlockPos.containing(from).getY();
                lookNow(srv, from, to);
            });
            waitTicks(20);
            shot("izby/" + plan.id() + "_" + n, plan.id(), "world", plan.id(), null);
        }
    }

    private static volatile int lastRoom;

    /** Kamera šikmo spredu tak, aby bola celá stavba v zábere. */
    private void aim(Blueprint plan, BlockPos origin, Direction facing, double sideways, double pitch) {
        BoundingBox b = plan.box(origin, facing);
        double h = b.maxY() - origin.getY() + 1, r = Math.max(Math.sqrt(plan.width() * plan.width() + plan.depth() * plan.depth()) * .43, h * .62);
        Vec3 mid = new Vec3((b.minX() + b.maxX() + 1) / 2.0, origin.getY() + h * .45, (b.minZ() + b.maxZ() + 1) / 2.0);
        Vec3 dir = facing.getUnitVec3().add(facing.getClockWise().getUnitVec3().scale(-sideways)).normalize();
        double d = plan.kind().home() ? .95 * r + 5 : (plan.kind() == Blueprint.Kind.PALACE ? 1.35 : 1.05) * r + 9, p = Math.toRadians(pitch);
        look(mid.add(dir.scale(d * Math.cos(p))).add(0, d * Math.sin(p), 0), mid);
    }

    private void look(Vec3 eye, Vec3 at) {
        Vec3 v = at.subtract(eye);
        command(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Math.atan2(-v.x, v.z)), -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
    }

    /** Pohľad na miesto, ktoré je známe až počas scenára. */
    private static void lookNow(MinecraftServer srv, Vec3 eye, Vec3 at) {
        Vec3 v = at.subtract(eye);
        player(srv).connection.teleport(eye.x, eye.y - 1.62, eye.z, (float) Math.toDegrees(Math.atan2(-v.x, v.z)), (float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
    }

    // ---------------------------------------------------------------- osada

    private static ServerPlayer player(MinecraftServer srv) { return srv.getPlayerList().getPlayers().getFirst(); }

    private static Settlement osada(MinecraftServer srv) { return CivilizationService.state(srv).ownedBy(player(srv).getUUID()).orElseThrow(); }

    private static Site stavba(MinecraftServer srv, String plan) {
        return CivilizationService.state(srv).sitesOf(osada(srv).id()).stream().filter(x -> x.plan().equals(plan)).findFirst().orElseThrow();
    }

    private static void sklad(Settlement s, net.minecraft.world.item.Item item, int count) {
        s.stock().add(new ItemStackTemplate(item), count, Stock.Reason.PLAYER, 1);
    }

    private void order(String plan, BlockPos front, Direction facing) {
        server(srv -> {
            Blueprint b = Blueprint.get(plan);
            String problem = BuildSite.order(player(srv), b, b.origin(front, facing), facing);
            if (!problem.isEmpty()) errors.add(plan + ": " + problem);
        });
    }

    private void rush(String plan, int steps) {
        server(srv -> {
            int left = BuildService.devRush(srv.overworld(), osada(srv), stavba(srv, plan), steps);
            if (steps == Integer.MAX_VALUE && left != 0) errors.add(plan + ": zostáva " + left + ": " + BuildService.devLeft(srv.overworld(), stavba(srv, plan)) + " chýba " + BuildService.missing(osada(srv), stavba(srv, plan)).stream().map(java.util.Arrays::toString).toList());
        });
    }

    /** Od založenia po hotové námestie: náhľad plánu, stavba s čatou, všetky obrazovky, noc. */
    private void settlementScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a");
        waitTicks(80);
        // Svah pod rodinným domom: stavba si pozemok zreže aj dosype.
        command("fill 20 -60 11 34 -60 32 minecraft:grass_block", "fill 24 -60 11 34 -59 32 minecraft:grass_block", "fill 28 -60 11 34 -58 32 minecraft:grass_block",
                "setblock 0 -60 0 " + HALL + "[facing=south]", "setblock 3 -60 0 " + WAREHOUSE + "[facing=south]");
        server(srv -> CivilizationService.found(player(srv), hall, 48));
        waitTicks(10);
        open(hall, Place.HALL);
        guiShot("prehlad_zaciatok", "Radnica: prehľad hneď po založení");
        tab(CivScreen.Tab.CATALOG);
        guiShot("katalog", "Katalóg stavieb: zameranie mesta sa volí pred prvou stavbou");
        show(Focus.HARBOR, Blueprint.Kind.WAREHOUSE, 0);
        guiShot("katalog_pristav", "Katalóg: sklad námorného mesta");
        show(null, Blueprint.Kind.TOWN_HALL, 0);
        guiShot("katalog_radnica", "Katalóg: radnica obchodného mesta");
        close();

        // Náhľad stavby v krajine.
        server(srv -> {
            Blueprint b = Blueprint.get("trade_house_a");
            BlockPos front = new BlockPos(14, -60, 2);
            ItemStack plan = new ItemStack(CivContent.BUILDING_PLAN.get());
            plan.set(CivContent.BUILD_ORDER.get(), new BuildOrder(b.id(), java.util.Optional.of(front), Direction.WEST, BuildSite.problem(player(srv), b, b.origin(front, Direction.WEST), Direction.WEST)));
            player(srv).getInventory().setItem(0, plan);
            player(srv).getInventory().setSelectedSlot(0);
        });
        client("lišta", mc -> mc.player.getInventory().setSelectedSlot(0));
        command("gamemode spectator @a");
        look(new Vec3(-3, -51, 13), new Vec3(20, -57, 2));
        waitTicks(40);
        shot("svet/nahlad", "Stavebný plán v ruke: náhľad domu, zelený pozemok a žltý predok s dverami", "world", null, null);
        server(srv -> {
            Blueprint b = Blueprint.get("trade_house_a");
            player(srv).getInventory().getItem(0).set(CivContent.BUILD_ORDER.get(), new BuildOrder(b.id(), java.util.Optional.of(new BlockPos(1, -60, 2)), Direction.WEST,
                    BuildSite.problem(player(srv), b, b.origin(new BlockPos(1, -60, 2), Direction.WEST), Direction.WEST)));
        });
        waitTicks(30);
        shot("svet/nahlad_zle", "Zlé miesto: červený pozemok a dôvod (stojí tam sklad)", "world", null, null);
        server(srv -> player(srv).getInventory().clearContent());

        // Prvý dom: chýba časť surovín, potom ho dostavia skutoční stavitelia.
        order("trade_house_a", new BlockPos(14, -60, 2), Direction.WEST);
        server(srv -> {
            Settlement s = osada(srv);
            sklad(s, Items.OAK_LOG, 90);
            sklad(s, Items.COBBLESTONE, 420);
            sklad(s, Items.BREAD, 84);
            sklad(s, Items.COOKED_BEEF, 32);
            sklad(s, Items.CLAY_BALL, 120);
        });
        rush("trade_house_a", Integer.MAX_VALUE - 1);
        waitTicks(5);
        command("gamemode creative @a");
        open(hall, Place.HALL);
        tab(CivScreen.Tab.SITES);
        guiShot("stavba_caka", "Stavby: domu chýbajú suroviny, červené treba doniesť");
        close();
        server(srv -> { for (Material m : Material.values()) sklad(osada(srv), m.item(), 1200); });
        waitTicks(20);
        server(srv -> {
            Settlement s = osada(srv);
            for (Citizen c : CivilizationService.state(srv).citizensOf(s)) if (srv.overworld().getEntity(c.body()) instanceof Entity e) e.teleportTo(11.5, -60, 1.5 + (c.female() ? 2 : 0));
        });
        command("gamemode spectator @a");
        look(new Vec3(3.5, -56.5, 9.5), new Vec3(16, -57.5, 1));
        waitTicks(160);
        shot("svet/stavba", "Stavitelia pracujú: každý blok sa odpíše zo skladu, tabuľa ukazuje postup", "world", null, null);
        command("gamemode creative @a");
        open(hall, Place.HALL);
        tab(CivScreen.Tab.SITES);
        guiShot("stavba_bezi", "Stavby: dom sa stavia");
        close();
        rush("trade_house_a", Integer.MAX_VALUE);

        // Ostatné stavby námestia.
        order("trade_builder_m", new BlockPos(-2, -60, 16), Direction.NORTH);
        rush("trade_builder_m", Integer.MAX_VALUE);
        order("trade_warehouse_m", new BlockPos(-14, -60, 6), Direction.EAST);
        rush("trade_warehouse_m", Integer.MAX_VALUE);
        order("trade_town_hall_m", new BlockPos(0, -60, -10), Direction.SOUTH);
        server(srv -> { for (Material m : Material.values()) sklad(osada(srv), m.item(), 1200); });
        rush("trade_town_hall_m", Integer.MAX_VALUE);
        order("trade_large_house_a", new BlockPos(14, -60, 20), Direction.WEST);
        rush("trade_large_house_a", 900);
        server(srv -> {
            Settlement s = osada(srv);
            for (int skin = 0; skin < 6; skin++) CivilizationService.devAddCitizen(srv, s, skin * 2 % 11, Role.SETTLER);
            sklad(s, Items.BREAD, 200);
            sklad(s, Items.CARROT, 90);
            sklad(s, Items.TORCH, 70);
            sklad(s, Items.OAK_PLANKS, 240);
            CivilizationService.rescan(srv.overworld(), s);
            CivilizationService.ensureBodies(srv.overworld(), s);
        });
        waitTicks(60);
        command("gamemode spectator @a");
        look(new Vec3(-22, -38, 38), new Vec3(2, -58, 0));
        waitTicks(80);
        shot("svet/mesto", "Obchodné mesto: radnica, sklad, stavebný úrad, dom a rozostavaný rodinný dom", "world", null, null);
        look(new Vec3(8, -57, 13), new Vec3(-1, -55, -12));
        waitTicks(40);
        shot("svet/namestie", "Námestie pred novou radnicou, úrad sa do nej presťahoval sám", "world", null, null);
        rush("trade_large_house_a", Integer.MAX_VALUE);
        look(new Vec3(3, -52, 34), new Vec3(21, -57, 21));
        waitTicks(60);
        shot("svet/svah", "Rodinný dom vo svahu: pozemok sa zrezal a dosypal", "world", null, null);
        inside("trade_warehouse_m", CivContent.STORAGE_SHELF.get(), "sklad", "Sklad zvnútra: regály ukazujú, čo v ňom naozaj je");
        inside("trade_builder_m", CivContent.DRAFTING_TABLE.get(), "urad", "Stavebný úrad: rysovacia doska");
        inside("trade_house_a", CivContent.HOME_BOOK.get(), "dom", "Dom zvnútra: kniha domácnosti");
        inside("trade_town_hall_m", CivContent.TOWN_HALL.get(), "radnica", "Radnica zvnútra");

        // Obrazovky v hotovom meste.
        command("gamemode creative @a");
        desk("trade_town_hall_m", CivContent.TOWN_HALL.get(), Place.HALL);
        guiShot("prehlad", "Radnica: prehľad mesta");
        tab(CivScreen.Tab.CITIZENS);
        guiShot("obyvatelia", "Obyvatelia: kto kde býva a čo robí");
        tab(CivScreen.Tab.STORE);
        guiShot("zasoby", "Radnica: zásoby a pohyby skladu");
        tab(CivScreen.Tab.OVERVIEW);
        close();
        desk("trade_builder_m", CivContent.DRAFTING_TABLE.get(), Place.BUILDER);
        guiShot("stavby", "Rysovacia doska: zoznam stavieb");
        close();
        desk("trade_warehouse_m", CivContent.WAREHOUSE.get(), Place.STORE);
        show(null, Blueprint.Kind.HOUSE, 0);
        guiShot("sklad", "Sklad: výber a vloženie, inventár hráča dole");
        tab(CivScreen.Tab.MOVES);
        guiShot("pohyby", "Sklad: záznam pohybov");
        close();
        desk("trade_house_a", CivContent.HOME_BOOK.get(), Place.HOME);
        guiShot("domacnost", "Kniha domácnosti: kto v dome býva");
        close();

        command("time set 13800", "gamemode spectator @a");
        look(new Vec3(9, -50, 26), new Vec3(-3, -56, -6));
        waitTicks(200);
        shot("svet/noc", "Noc v meste", "world", null, null);
        command("time set 6000");
    }

    // ---------------------------------------------------------------- Hlavné mesto a cesty

    private volatile BlockPos signAt;
    private volatile Fitting benchAt;

    /** Osada v štýle Hlavné mesto na nerovnom teréne: chodník, dlažba, cesta v práci a obrazovka ciest. */
    private void roadScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 5000");
        waitTicks(80);
        command("fill 8 -60 8 20 -60 18 minecraft:grass_block", "fill 11 -59 10 17 -59 16 minecraft:grass_block", "fill -14 -61 10 -5 -61 15 minecraft:water", "setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            for (int i = 0; i < 14; i++) CivilizationService.devAddCitizen(srv, s, i, Role.SETTLER);
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        String[] plans = {"capital_town_hall_b", "capital_warehouse_b", "capital_house_b", "capital_kitchen_b", "capital_tavern_b", "capital_large_house_b", "capital_brewery_b"};
        BlockPos[] pins = {new BlockPos(0, -60, -10), new BlockPos(-18, -60, 0), new BlockPos(20, -60, -2), new BlockPos(20, -60, -24), new BlockPos(-6, -60, 24), new BlockPos(20, -60, 26), new BlockPos(-32, -60, 24)};
        Direction[] sides = {Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.WEST, Direction.NORTH, Direction.NORTH, Direction.NORTH};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            String problem = RoadService.draw(srv.overworld(), s, 14, 20, 14, 6);
            if (!problem.isEmpty()) errors.add("cesta cez kopec: " + problem);
            RoadService.devRush(srv.overworld(), s);
            CivilizationService.rescan(srv.overworld(), s);
            CivilizationService.ensureBodies(srv.overworld(), s);
        });
        command("gamemode spectator @a");
        look(new Vec3(4, -4, 40), new Vec3(1, -60, 4));
        waitTicks(100);
        shot("svet/infra_chodnik", "Chodníky s drevenými lampášmi, stromami a námestím", "world", null, null);
        look(new Vec3(1, -53, 13), new Vec3(0, -58, -4));
        waitTicks(40);
        shot("svet/infra_chodnik_zblizka", "Námestie pri chodníkoch", "world", null, null);
        server(srv -> {
            RoadService.restyle(osada(srv), RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), osada(srv));
            Settlement s = osada(srv);
            StringBuilder b = new StringBuilder();
            for (Fitting f : s.fittings()) b.append(f.kind).append(' ').append(f.pos.toShortString()).append(f.pending() ? " ! " : "; ");
            System.out.println("INFRA " + b);
        });
        look(new Vec3(4, -4, 40), new Vec3(1, -60, 4));
        waitTicks(60);
        shot("svet/infra_dlazba", "Dlažba: železné lampy, hlavná ulica s obrubníkom a kanálmi", "world", null, null);
        look(new Vec3(1, -53, 13), new Vec3(0, -58, -4));
        waitTicks(40);
        shot("svet/infra_namestie", "Námestie s fontánou pred radnicou", "world", null, null);
        look(new Vec3(3.5, -57.5, 16), new Vec3(0, -59, 2));
        waitTicks(40);
        shot("svet/infra_ulica", "Hlavná ulica z výšky očí", "world", null, null);
        server(srv -> {
            for (Fitting f : osada(srv).fittings()) if (f.kind == Fitting.Kind.SIGN) signAt = f.pos;
            for (Fitting f : osada(srv).fittings()) if (f.kind == Fitting.Kind.BENCH) benchAt = f;
        });
        server(srv -> { if (signAt == null) errors.add("chýba smerovník"); else lookNow(srv, Vec3.atCenterOf(signAt).add(1.6, 2.4, 2.4), Vec3.atCenterOf(signAt).add(0, 2, 0)); });
        waitTicks(40);
        shot("svet/infra_smerovnik", "Smerovník na križovatke", "world", null, null);
        server(srv -> lookNow(srv, Vec3.atCenterOf(benchAt.pos).add(benchAt.dir.getStepX() * 3.5 + 1.5, 2.2, benchAt.dir.getStepZ() * 3.5 + 1.5), Vec3.atCenterOf(benchAt.pos)));
        waitTicks(40);
        shot("svet/infra_lavicka", "Lavička s kvetináčom", "world", null, null);
        look(new Vec3(4, -55, 20), new Vec3(-7, -61, 11));
        waitTicks(40);
        shot("svet/infra_lavka", "Lávka so zábradlím a lampášmi", "world", null, null);
        command("time set 18000");
        look(new Vec3(4, -4, 40), new Vec3(1, -60, 4));
        waitTicks(60);
        shot("svet/infra_noc", "Tá istá osada v noci", "world", null, null);
        look(new Vec3(1, -53, 13), new Vec3(0, -58, -4));
        waitTicks(40);
        shot("svet/infra_noc_namestie", "Námestie v noci", "world", null, null);
        command("time set 5000");

        // Nová cesta, ktorú hráč nakreslil a stavitelia ju práve kladú.
        server(srv -> {
            String problem = RoadService.draw(srv.overworld(), osada(srv), -4, 6, 14, 5);
            if (!problem.isEmpty()) errors.add("cesta: " + problem);
        });
        command("gamemode creative @a");
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.ROADS);
        guiShot("cesty", "Infraštruktúra: mapa s lampami, osvetlenie a zapínanie častí");
        client("vybrať cestu", mc -> ((CivScreen) mc.screen).showRoad(2));
        guiShot("cesty_vyber", "Cesty: vybraná cesta");
        client("zrušiť výber", mc -> ((CivScreen) mc.screen).showRoad(-1));
        tab(CivScreen.Tab.SITES);
        guiShot("cesty_stavby", "Stavby: tlačidlo Cesty");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.TOWN_HALL, 0);
        guiShot("katalog_hlavne", "Katalóg: Hlavné mesto");
        close();
    }

    /** Viditeľná práca: nikto nie je postavený, kamera len pozerá. Do logu píše, koľko miest kto za minútu vystriedal. */
    private void choreScript() {
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 1000", "gamerule doDaylightCycle false");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), new BlockPos(0, -60, 0), 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.TRADE);
            for (int i = 0; i < 18; i++) CivilizationService.devAddCitizen(srv, s, i, Role.SETTLER);
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        String[] plans = {"trade_warehouse_m", "trade_farm_m", "trade_kitchen_m", "trade_smithy_m", "trade_bakery_m", "trade_large_house_a"};
        BlockPos[] pins = {new BlockPos(-16, -60, 6), new BlockPos(30, -60, -12), new BlockPos(-34, -60, -8), new BlockPos(10, -60, -12), new BlockPos(-14, -60, 20), new BlockPos(-36, -60, 22)};
        Direction[] sides = {Direction.EAST, Direction.SOUTH, Direction.SOUTH, Direction.SOUTH, Direction.NORTH, Direction.NORTH};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), 19_600, Stock.Reason.PLAYER, 1);
            sklad(s, Items.WHEAT, 260);
            sklad(s, Items.BREAD, 300);
            pozemok(srv, "trade_farm_m", ZoneUse.WHEAT, 20, -8, 33, 6);
            pozemok(srv, "trade_farm_m", ZoneUse.PASTURE, 18, 9, 32, 20);
            CivilizationService.rescan(srv.overworld(), s);
        });
        command("fill 17 -60 8 33 -60 21 minecraft:oak_fence outline", "fill 18 -60 9 32 -60 20 minecraft:air", "setblock 25 -60 14 realms_civilization:feeder", "summon minecraft:cow 21 -60 12", "summon minecraft:cow 23 -60 17", "summon minecraft:sheep 29 -60 16");
        work(360, 3000);
        server(srv -> pozemok(srv, ZoneUse.WHEAT).growth = pozemok(srv, ZoneUse.WHEAT).full(100) / 2);
        command("time set 1000", "gamemode spectator @a");
        look(new Vec3(17, -55, 9), new Vec3(28, -60, -2));
        waitTicks(160);
        java.util.Map<UUID, java.util.Set<BlockPos>> been = new java.util.HashMap<>();
        for (int i = 0; i < 20; i++) {
            server(srv -> {
                for (Citizen c : CivilizationService.state(srv).citizensOf(osada(srv))) if (c.job().workplace() && telo(srv, c) != null) been.computeIfAbsent(c.id(), k -> new java.util.HashSet<>()).add(telo(srv, c).blockPosition());
            });
            waitTicks(20);
        }
        server(srv -> {
            var w = stavba(srv, "trade_farm_m").workplace();
            for (Citizen c : w.staff) if (telo(srv, c) instanceof sk.realms.civilization.world.CitizenEntity e) System.out.println("ROBOTA pole kto " + e.blockPosition().toShortString() + " drží " + e.getMainHandItem() + " " + e.doing());
            for (Zone z : w.zones) System.out.println("ROBOTA pole " + z.use + " stav " + w.status + " " + z.blocked + " políčok " + z.cells + " kurzor " + z.cursor + " sadí " + z.working + " rast " + z.growth + " pôda " + (z.soil == null ? null : z.soil.size() + " " + srv.overworld().getBlockState(z.soil.isEmpty() ? BlockPos.ZERO : z.soil.getFirst().above())));
        });
        server(srv -> been.forEach((id, all) -> System.out.println("ROBOTA " + CivilizationService.state(srv).citizen(id).job() + " miest za 20 sekúnd " + all.size())));
        look(new Vec3(18.5, -57.6, -1.5), new Vec3(28, -60.6, -5));
        waitTicks(20);
        film("pole", 60);
        shot("svet/robota_pole", "Roľníci pri práci na poli", "world", null, null);
        for (String plan : new String[] {"trade_smithy_m", "trade_bakery_m", "trade_kitchen_m"}) {
            server(srv -> {
                Site x = stavba(srv, plan);
                Citizen c = x.workplace().staff.isEmpty() ? null : x.workplace().staff.getFirst();
                var e = c == null ? null : telo(srv, c);
                if (e == null) {
                    errors.add(plan + ": nikto nepracuje");
                    return;
                }
                // Kamera stojí v miestnosti pri strope oproti pultu.
                BlockPos mid = x.desk() == null || plan.contains("smithy") ? e.blockPosition() : x.desk();
                Vec3 aim = Vec3.atCenterOf(mid).add(0, 1.1, 0);
                BlockPos best = mid;
                for (BlockPos p : BlockPos.betweenClosed(mid.offset(-5, 1, -5), mid.offset(5, 1, 5))) {
                    // Voľno musí byť aj okolo kamery, inak hľadí do trámu.
                    if (BlockPos.betweenClosedStream(p.offset(-1, 0, -1), p.offset(1, 0, 1)).anyMatch(q -> !srv.overworld().getBlockState(q).isAir())) continue;
                    var hit = srv.overworld().clip(new net.minecraft.world.level.ClipContext(Vec3.atCenterOf(p), aim, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, e));
                    if (srv.overworld().getBlockState(p).isAir() && hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS && p.distSqr(mid) > best.distSqr(mid)) best = p.immutable();
                }
                Vec3 eye = Vec3.atCenterOf(best).add(0, .4, 0), v = aim.add(0, -.6, 0).subtract(eye);
                player(srv).teleportTo(srv.overworld(), eye.x, eye.y - 1.62, eye.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(-v.x, v.z)), (float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())), true);
            });
            waitTicks(30);
            film(plan.replace("trade_", "").replace("_m", ""), 110);
            shot("svet/robota_" + plan.replace("trade_", "").replace("_m", ""), "Pri práci: " + plan, "world", null, null);
        }
    }

    /** Vlastné životy: každá snímka je skutočný stav z hry, len ľudia sú postavení pred kameru. */
    private void livesScript() {
        List<Citizen> people = street();
        server(srv -> {
            Settlement s = osada(srv);
            java.util.Random rng = new java.util.Random(21);
            for (int i = 0; i < 9; i++) {
                Citizen c = clovek(srv, i % 2 == 1, Look.random(rng, i % 2 == 1), 22 + rng.nextInt(38));
                sk.realms.civilization.core.Purses.gain(MoneyService.bank(srv), s, c, sk.realms.civilization.core.Purses.treasury(s), sk.realms.economy.core.TxType.TRANSFER, 700, "test");
                people.add(c);
            }
            for (int i = 0; i + 1 < people.size(); i += 2) {
                Citizen a = people.get(i), b = people.get(i + 1);
                sk.realms.economy.mind.Minds.edit(srv, a.id()).bond(b.id().toString(), b.fullName(), 40, 40, 0);
                sk.realms.economy.mind.Minds.edit(srv, b.id()).bond(a.id().toString(), a.fullName(), 40, 40, 0);
            }
            // Pätnásť dní života osady bez hráča.
            long day = CivilizationService.day(srv);
            for (int i = 14; i >= 0; i--) sk.realms.civilization.world.LivesService.devDay(srv.overworld(), s, day - i);
            for (Citizen c : people) c.away = false;
            for (Citizen c : people) sk.realms.civilization.world.LivesService.fate(srv, c.id()).back = 0;
        });
        // Obed naživo: nikto nie je postavený, dvojice si miesto nájdu samy.
        command("time set 6250");
        look(new Vec3(9, -52, 20), new Vec3(0, -59.5, 6));
        waitTicks(500);
        shot("svet/obed", "Obed: dvojice priateľov", "world", null, null);
        server(srv -> {
            int two = 0;
            StringBuilder where = new StringBuilder();
            for (Citizen c : people) {
                var e = telo(srv, c);
                var f = sk.realms.civilization.world.LivesService.fate(srv, c.id());
                Citizen o = f == null || f.friend.isEmpty() ? null : CivilizationService.state(srv).citizen(UUID.fromString(f.friend));
                var x = o == null ? null : telo(srv, o);
                if (e != null && x != null && e.distanceTo(x) < 3) two++;
                where.append(e == null ? "-" : e.blockPosition().toShortString()).append("; ");
            }
            System.out.println("ZIVOTY dvojíc pri sebe: " + two / 2 + " | " + where);
        });
        // Zblízka: priatelia sa rozprávajú a klebeta o hráčovi rastie.
        command("time set 11300");
        server(srv -> {
            String me = player(srv).getUUID().toString();
            long day = sk.realms.economy.mind.Minds.day(srv);
            java.util.Random r = new java.util.Random(4);
            sk.realms.economy.mind.Minds.edit(srv, people.get(0).id()).learn(sk.realms.economy.mind.Rumor.Topic.THEFT, me, "Šimon", day);
            sk.realms.economy.mind.Minds.edit(srv, people.get(5).id()).learn(sk.realms.economy.mind.Rumor.Topic.KIND, me, "Šimon", day);
            for (int i = 0; i < 90; i++) {
                Citizen a = people.get(r.nextInt(people.size())), b = people.get(r.nextInt(people.size()));
                if (a != b) sk.realms.economy.mind.Minds.gossip(srv, a.id(), b.id(), r);
            }
            for (Citizen c : people) stand(srv, c, -40 - people.indexOf(c), 70, 0, true);
            stand(srv, people.get(0), -.7, 11.4, 250, true);
            stand(srv, people.get(1), 1.3, 11.6, 110, true);
        });
        look(new Vec3(.4, -58.5, 7.6), new Vec3(.4, -58.4, 12));
        waitTicks(20);
        server(srv -> {
            ((sk.realms.civilization.world.CitizenEntity) telo(srv, people.get(0))).say("realms_economy.mind.rumor.theft.3|Šimon", 200);
            sk.realms.economy.content.Gesture.TALK.play((net.minecraft.world.entity.LivingEntity) telo(srv, people.get(0)));
        });
        waitTicks(14);
        shot("svet/klebeta", "Klebeta na ulici", "world", null, null);
        // Pád: žobrák, ktorý o všetko prišiel; o pár dní sa vráti ako boháč.
        for (int k = 0; k < 2; k++) {
            boolean rich = k == 1;
            server(srv -> {
                Citizen c = people.get(2);
                var f = sk.realms.civilization.world.LivesService.fate(srv, c.id());
                f.garb = rich ? "magnate" : "beggar";
                f.arc = null;
                for (Citizen o : people) stand(srv, o, -40 - people.indexOf(o), 70, 0, true);
                var e = (sk.realms.civilization.world.CitizenEntity) telo(srv, c);
                e.bind(c, osada(srv));
                stand(srv, c, .5, 11.2, 180, true);
                e.say(rich ? "realms_civilization.speak.meet.trader.0" : "realms_civilization.speak.fall.4|Šimon", 200);
            });
            waitTicks(18);
            shot(rich ? "svet/navrat" : "svet/pad", rich ? "Ten istý človek po návrate" : "Človek, ktorý o všetko prišiel", "world", null, null);
        }
        // Návrat bitkára: ide za hráčom sám aj s priateľmi.
        command("time set 4000");
        server(srv -> {
            Citizen c = people.get(3);
            String me = player(srv).getUUID().toString();
            sk.realms.economy.mind.Minds.happen(srv, c.id(), sk.realms.economy.mind.Happening.SACKED, me, "Šimon");
            sk.realms.economy.mind.Minds.happen(srv, c.id(), sk.realms.economy.mind.Happening.HUMILIATED, me, "Šimon");
            var f = sk.realms.civilization.world.LivesService.fate(srv, c.id());
            f.arc = new sk.realms.civilization.core.Fate.Arc();
            f.arc.foe = true;
            f.arc.path = sk.realms.civilization.core.Fate.Path.FIGHTER;
            f.arc.stage = 2;
            f.arc.about = me;
            f.arc.who = "Šimon";
            f.arc.cause = sk.realms.economy.mind.Happening.SACKED.key();
            f.arc.next = 1_000_000;
            f.garb = f.arc.path.garb();
            f.tell(sk.realms.economy.mind.Minds.day(srv) - 9, "fall", "Šimon");
            f.tell(sk.realms.economy.mind.Minds.day(srv) - 7, "left", "");
            f.tell(sk.realms.economy.mind.Minds.day(srv), "path.fighter", "Šimon");
            ((sk.realms.civilization.world.CitizenEntity) telo(srv, c)).bind(c, osada(srv));
            stand(srv, c, .5, 22, 180, false);
            stand(srv, people.get(5), 2, 23, 180, false);
            stand(srv, people.get(6), -1, 23, 180, false);
        });
        until("návštevu", mc -> {
            var f = sk.realms.civilization.world.LivesService.fate(mc.getSingleplayerServer(), people.get(3).id());
            return f != null && f.arc != null && f.arc.met;
        });
        waitTicks(12);
        guiShot("navrat_karta", "Karta toho, kto sa vrátil");
        close();
        waitTicks(4);
        shot("svet/navrat_bitkar", "Vrátil sa a priviedol priateľov", "world", null, null);
        // Tajomstvo v noci.
        command("time set 14500");
        server(srv -> {
            Citizen c = people.get(4);
            var f = sk.realms.civilization.world.LivesService.fate(srv, c.id());
            f.hidden = sk.realms.civilization.core.Fate.Hidden.SMUGGLER;
            f.exposed = false;
            f.known.add(player(srv).getUUID().toString());
            for (Citizen o : people) stand(srv, o, -40 - people.indexOf(o), 70, 0, true);
            stand(srv, c, .5, 11.2, 150, true);
            ((sk.realms.civilization.world.CitizenEntity) telo(srv, c)).say("realms_civilization.speak.caught.smuggler.0", 200);
            sk.realms.economy.content.Gesture.GASP.play((net.minecraft.world.entity.LivingEntity) telo(srv, c));
        });
        command("effect give @a night_vision 60 0 true");
        waitTicks(14);
        shot("svet/tajomstvo", "Prichytený v noci", "world", null, null);
        server(srv -> sk.realms.economy.menu.PersonMenu.open(player(srv), people.get(4).id()));
        waitTicks(15);
        guiShot("tajomstvo_karta", "Čo s tajomstvom");
        close();
        command("time set 4000");
        server(srv -> sk.realms.civilization.menu.FolkMenu.open(player(srv)));
        waitTicks(15);
        for (int t = 0; t < 3; t++) {
            int tab = t;
            client("záložka", mc -> { if (mc.screen instanceof sk.realms.civilization.client.FolkScreen f) f.selectTab(tab); });
            waitTicks(8);
            guiShot("ludia_a_ty_" + t, "Ľudia a ty, strana " + (t + 1));
        }
        close();
        server(srv -> {
            var f = sk.realms.civilization.world.LivesService.fate(srv, people.get(3).id());
            f.arc.stage = 3;
            stand(srv, people.get(3), .5, 11.2, 180, true);
            sk.realms.economy.menu.PersonMenu.open(player(srv), people.get(3).id());
        });
        waitTicks(15);
        client("príbeh", mc -> { if (mc.screen instanceof sk.realms.economy.client.PersonScreen f) f.selectTab(2); });
        waitTicks(8);
        guiShot("pribeh", "Príbeh na karte človeka");
        close();
    }

    /** Ulica obchodného mesta s deviatimi ľuďmi, poslední dvaja sú strážnici; spoločné javisko scén {@code svedkovia} a {@code zivoty}. */
    private List<Citizen> street() {
        List<Citizen> people = new ArrayList<>();
        BlockPos hall = new BlockPos(24, -60, 18);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 4000");
        waitTicks(80);
        command("setblock 24 -60 18 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.TRADE);
            s.setMigration(MigrationMode.CLOSED);
            for (Material m : Material.values()) sklad(s, m.item(), 40_000);
        });
        Object[][] lots = {{"trade_town_hall_m", 0, -2, Direction.SOUTH}, {"trade_house_a", -7, 16, Direction.EAST}, {"trade_large_house_c", -7, 30, Direction.EAST}, {"trade_guardhouse_m", 7, 22, Direction.WEST}, {"trade_house_c", 7, 40, Direction.WEST}};
        for (Object[] x : lots) {
            BlockPos front = new BlockPos((int) x[1], -60, (int) x[2]);
            command("tp @a " + front.getX() + " -30 " + front.getZ());
            waitTicks(20);
            order((String) x[0], front, (Direction) x[3]);
            rush((String) x[0], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            MoneyService.open(srv, s);
            var ledger = sk.realms.economy.world.EconomyService.state(srv).ledger();
            var kto = sk.realms.economy.world.EconomyService.account(player(srv)).id();
            for (String a : new String[] {sk.realms.civilization.core.Purses.treasury(s), kto})
                ledger.post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, a, 20_000)), "test", null, 0, 0);
            java.util.Random rng = new java.util.Random(9);
            for (int i = 0; i < 9; i++) {
                Citizen c = clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), 22 + rng.nextInt(30));
                sk.realms.civilization.core.Purses.gain(MoneyService.bank(srv), s, c, sk.realms.civilization.core.Purses.treasury(s), sk.realms.economy.core.TxType.TRANSFER, 900, "test");
                people.add(c);
            }
            for (int i = 7; i < 9; i++) if (!WorkService.choose(CivilizationService.state(srv), s, people.get(i), Job.GUARD)) errors.add("Stráž nemá miesto");
        });
        return people;
    }

    /** Mesto v štýle moderný stredovek a antika (docs/civilization/34): ulica s domami všetkých podôb, ľudia, vlajočky a večer. */
    private void lawScript() {
        List<Citizen> people = street();
        server(srv -> {
            String me = player(srv).getUUID().toString();
            long day = sk.realms.economy.mind.Minds.day(srv);
            sk.realms.economy.mind.Minds.edit(srv, people.get(0).id()).bond(me, "Hráč", 60, 40, day);
            sk.realms.economy.mind.Minds.happen(srv, people.get(1).id(), sk.realms.economy.mind.Happening.THREATENED, me, "Hráč");
            sk.realms.economy.mind.Minds.edit(srv, people.get(1).id()).setTrait(sk.realms.economy.mind.Trait.COURAGE, 20);
            sk.realms.economy.mind.Minds.edit(srv, people.get(2).id()).setTrait(sk.realms.economy.mind.Trait.COURAGE, 90);
            sk.realms.economy.mind.Minds.happen(srv, people.get(2).id(), sk.realms.economy.mind.Happening.ROBBED, me, "Hráč");
            for (int i = 3; i < 9; i++) sk.realms.economy.mind.Minds.edit(srv, people.get(i).id()).setTrait(sk.realms.economy.mind.Trait.HONESTY, i == 4 ? 85 : 30);
        });
        // Reakcie: každý stojí sám pred hráčom a zareaguje podľa toho, čo si o ňom myslí.
        String[] what = {"zakyva", "cuvne", "pohrozi"};
        for (int i = 0; i < 3; i++) {
            int n = i;
            look(new Vec3(.5, -58.38, 8.5), new Vec3(.5, -58.9, 12));
            waitTicks(20);
            server(srv -> {
                for (Citizen c : people) stand(srv, c, -30 - people.indexOf(c), 60, 0, true);
                stand(srv, people.get(n), .5, 11.6, 180, false);
            });
            waitTicks(n == 1 ? 12 : 18);
            shot("svet/reakcia_" + what[i], "Reakcia: " + what[i], "world", null, null);
            waitTicks(20);
        }
        // Krádež: okradnutý a svedok vidia tvár, vzdialený len kabát, ďalší je otočený a len počul.
        look(new Vec3(.5, -58.38, 8.5), new Vec3(.5, -58.7, 14));
        waitTicks(20);
        server(srv -> {
            for (Citizen c : people) stand(srv, c, -30 - people.indexOf(c), 60, 0, true);
            stand(srv, people.get(3), .2, 10.9, 180, true);
            stand(srv, people.get(4), 2.6, 13.4, 160, true);
            stand(srv, people.get(5), -1.9, 23.4, 180, true);
            stand(srv, people.get(6), -2.6, 12.2, 0, true);
        });
        waitTicks(8);
        server(srv -> sk.realms.civilization.world.LawService.pocket(player(srv), (sk.realms.civilization.world.CitizenEntity) telo(srv, people.get(3)), true));
        waitTicks(12);
        shot("svet/kradez_znacky", "Krádež a svedkovia so značkami", "world", null, null);
        server(srv -> sk.realms.economy.menu.PersonMenu.open(player(srv), people.get(4).id()));
        waitTicks(15);
        guiShot("svedok", "Rozhovor so svedkom");
        server(srv -> sk.realms.economy.menu.PersonMenu.choose(player(srv), people.get(4).id(), 1));
        waitTicks(12);
        guiShot("svedok_odmietol", "Poctivý svedok úplatok odmietol");
        close();
        // Svedkovia bežia za strážou.
        server(srv -> {
            for (int i = 3; i < 7; i++) if (telo(srv, people.get(i)) instanceof net.minecraft.world.entity.Mob m) m.setNoAi(false);
            stand(srv, people.get(7), 1.5, 50, 0, true);
            stand(srv, people.get(8), -1.5, 53, 0, true);
        });
        look(new Vec3(-2.8, -57.2, 12.5), new Vec3(.8, -59, 24));
        waitTicks(4);
        film("svedok_bezi", 60);
        shot("svet/svedok_bezi", "Svedok beží za strážou", "world", null, null);
        until("prípad", mc -> !sk.realms.civilization.world.LawService.cases(mc.getSingleplayerServer()).isEmpty());
        waitTicks(10);
        close();
        // Stráž hráča spozná a príde si po pokutu.
        look(new Vec3(.5, -58.38, 24), new Vec3(.5, -58.8, 34));
        client("ukázať HUD", mc -> mc.options.hideGui = false);
        waitTicks(5);
        server(srv -> {
            for (int i = 3; i < 7; i++) stand(srv, people.get(i), -30 - i, 60, 0, true);
            stand(srv, people.get(8), -40, 60, 0, true);
            stand(srv, people.get(7), .5, 36, 180, false);
        });
        waitTicks(14);
        shot("svet/straz_ide", "Stráž spoznala hráča", "world", null, null);
        until("stráž dobehla", mc -> mc.screen instanceof sk.realms.economy.client.PersonScreen);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        waitTicks(20);
        guiShot("straz", "Stráž pýta pokutu");
        close();
        poster("tvar");
        // Druhý zločin so zakrytou tvárou: na plagáte je len kabát.
        server(srv -> {
            for (var c : List.copyOf(sk.realms.civilization.world.LawService.cases(srv))) if (c.poster != null) srv.overworld().removeBlock(BlockPos.of(c.poster), false);
            sk.realms.civilization.world.LawService.cases(srv).clear();
            sk.realms.civilization.world.LawService.reset();
            ItemStack coat = new ItemStack(Items.LEATHER_CHESTPLATE);
            coat.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0x8E2430));
            player(srv).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, coat);
            player(srv).setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            stand(srv, people.get(7), -40, 60, 0, true);
            stand(srv, people.get(5), .5, 27, 180, true);
            player(srv).teleportTo(.5, -60, 24);
            sk.realms.civilization.world.LawService.struck(player(srv), (sk.realms.civilization.world.CitizenEntity) telo(srv, people.get(5)));
        });
        until("druhý prípad", mc -> !sk.realms.civilization.world.LawService.cases(mc.getSingleplayerServer()).isEmpty());
        poster("kabat");
    }

    /** Postaví telo na miesto; {@code still} = nehýbe sa. */
    private static void stand(MinecraftServer srv, Citizen c, double x, double z, float yaw, boolean still) {
        if (!(telo(srv, c) instanceof net.minecraft.world.entity.Mob m)) return;
        m.getNavigation().stop();
        m.snapTo(x, -60, z, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setNoAi(still);
    }

    private void poster(String name) {
        waitTicks(10);
        command("gamemode spectator @a");
        server(srv -> {
            var c = sk.realms.civilization.world.LawService.cases(srv).getFirst();
            if (c.poster == null) {
                errors.add("Plagát nevisí");
                return;
            }
            BlockPos at = BlockPos.of(c.poster);
            Direction d = srv.overworld().getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            Vec3 mid = Vec3.atCenterOf(at);
            lookNow(srv, mid.add(d.getStepX() * 1.1 + d.getStepZ() * .35, .05, d.getStepZ() * 1.1 - d.getStepX() * .35), mid);
        });
        waitTicks(40);
        shot("svet/plagat_" + name, "Plagát: " + name, "world", null, null);
        command("gamemode creative @a");
        waitTicks(5);
    }

    /** Prvé mesto tak, ako ho hráč nájde: príchod, ulica s podnikmi, konkurent, ceny a mesto zhora. */
    /** Kamera na miesto z príbehu: posun od neho a kam sa pozerať, v smere domu. */
    private void atTale(String from, double x, double y, double z, String to, double ty) {
        server(srv -> {
            Vec3 a = Vec3.atBottomCenterOf(sk.realms.civilization.world.TaleService.devSpot(srv, from)), b = Vec3.atBottomCenterOf(sk.realms.civilization.world.TaleService.devSpot(srv, to));
            // Os domu: od jej taniera k jeho je „vľavo“, od izby k podeste „dozadu“.
            Vec3 left = axis(srv, "hers", "plate"), back = axis(srv, "door", "landing");
            lookNow(srv, a.add(left.scale(x)).add(0, y, 0).add(back.scale(z)), b.add(0, ty, 0));
        });
        waitTicks(25);
    }

    private static Vec3 axis(MinecraftServer srv, String a, String b) {
        return Vec3.atLowerCornerOf(sk.realms.civilization.world.TaleService.devSpot(srv, b).subtract(sk.realms.civilization.world.TaleService.devSpot(srv, a))).normalize();
    }

    private void taleClick(String spot) { server(srv -> sk.realms.civilization.world.TaleService.use(player(srv), sk.realms.civilization.world.TaleService.devSpot(srv, spot))); }

    private void taleChoose(int choice) {
        server(srv -> {
            UUID who = UUID.fromString(sk.realms.civilization.world.TaleService.of(srv).person);
            sk.realms.economy.menu.PersonMenu.open(player(srv), who);
            sk.realms.economy.menu.PersonMenu.choose(player(srv), who, choice);
        });
    }

    private void taleStage(String name, sk.realms.civilization.core.Tale.Stage to) {
        boolean[] ok = {false};
        until(name, mc -> {
            MinecraftServer srv = mc.getSingleplayerServer();
            srv.execute(() -> ok[0] = sk.realms.civilization.world.TaleService.of(srv) != null && sk.realms.civilization.world.TaleService.of(srv).stage == to);
            return ok[0];
        });
    }

    /** Celý príbeh Etely (docs/civilization/41) tak, ako ho prejde hráč, od pozvania po rozhodnutie. */
    private void etelaScript(boolean give) {
        command("weather clear 100000", "difficulty peaceful", "time set 2500", "gamemode creative @a");
        client("s textami na obrazovke", mc -> mc.options.hideGui = false);
        command("clear @a");
        waitTicks(200);
        if (scene().contains("koniec")) {
            // prve_mesto_etela_koniec a _koniec_vziat = len rozhodnutie a čo je po ňom.
            server(srv -> sk.realms.civilization.world.TaleService.devStage(srv, player(srv), sk.realms.civilization.core.Tale.Stage.TRUTH));
            etelaEnd(give);
            return;
        }
        server(srv -> sk.realms.civilization.world.TaleService.devHero(player(srv).getUUID()));
        taleStage("vyberie sa za hráčom", sk.realms.civilization.core.Tale.Stage.COMING);
        server(srv -> {
            var e = sk.realms.civilization.world.TaleService.devBody(srv.overworld());
            Vec3 me = player(srv).getEyePosition();
            lookNow(srv, me, e == null ? me.add(1, 0, 0) : e.getEyePosition());
        });
        film("etela_1_pride", 130);
        taleStage("pozve ho", sk.realms.civilization.core.Tale.Stage.INVITED);
        until("karta pozvania", mc -> mc.screen != null);
        waitTicks(10);
        shot("etela/1_pozvanie", "Etela prišla sama a pozýva na večeru", "gui", null, null);
        taleChoose(1);
        client("zavrieť okno", mc -> { if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer(); });
        waitTicks(20);
        shot("etela/2_cesta", "Sprievodca ukazuje cestu k nej", "world", null, null);
        // prve_mesto_etela_uvod = len príchod a pozvanie.
        if (scene().endsWith("uvod")) return;
        atTale("grave", 3, 6, 9, "grave", 3);
        shot("etela/3_dom_a_hrob", "Dom zozadu, za ním hrob", "world", null, null);
        atTale("plate", 0.6, 1.1, -2.4, "hers", 0.2);
        waitTicks(500);
        shot("etela/4_prestrete", "Prestreté pre dvoch", "world", null, null);
        taleClick("plate");
        film("etela_2_vecera", 230);
        shot("etela/5_vecera", "Hráč sedí na nízkej stoličke", "world", null, null);
        server(srv -> player(srv).stopRiding());
        atTale("marks", -2, 1.2, 0, "marks", 0.7);
        taleClick("marks");
        waitTicks(10);
        shot("etela/6_znacky", "Značky výšky na stene", "world", null, null);
        atTale("grave", 0.6, 1.7, 3, "grave", 0.5);
        taleClick("grave");
        waitTicks(10);
        shot("etela/7_hrob", "Hrob s čerstvými kvetmi", "world", null, null);
        atTale("landing", 0, 1.7, 0.6, "door", 1);
        taleClick("door");
        waitTicks(10);
        shot("etela/8_zamknute", "Zamknutá izba", "world", null, null);
        atTale("plate", 0.6, 1.3, -2.4, "hers", 0.4);
        waitTicks(90);
        server(srv -> sk.realms.economy.menu.PersonMenu.open(player(srv), UUID.fromString(sk.realms.civilization.world.TaleService.of(srv).person)));
        waitTicks(20);
        shot("etela/9_otazka", "Karta: Pre koho prestieraš?", "gui", null, null);
        taleChoose(3);
        film("etela_3_vit", 420);
        atTale("door", 0.4, 1.7, -0.9, "bed", 0.6);
        waitTicks(20);
        shot("etela/10_izba", "Vítova izba", "world", null, null);
        atTale("drawing", 0.1, 0.7, -2, "drawing", 0.5);
        waitTicks(10);
        shot("etela/11_kresba", "Kresba", "world", null, null);
        taleClick("drawing");
        film("etela_4_pravda", 380);
        etelaEnd(give);
    }

    private void etelaEnd(boolean give) {
        atTale("landing", 1.7, 1.7, 0.9, "landing", 1.3);
        waitTicks(400);
        server(srv -> sk.realms.economy.menu.PersonMenu.open(player(srv), UUID.fromString(sk.realms.civilization.world.TaleService.of(srv).person)));
        waitTicks(20);
        shot("etela/12_rozhodnutie", "Rozhodnutie", "gui", null, null);
        taleChoose(give ? 5 : 4);
        waitTicks(4);
        film(give ? "etela_5_vratit" : "etela_5_vziat", 460);
        if (give) {
            atTale("mourn", 2.6, 1.8, 2.2, "grave", 0.8);
            waitTicks(400);
            shot("etela/13_pri_hrobe", "Etela v čiernom pri hrobe", "world", null, null);
            film("etela_6_hrob", 120);
        } else {
            atTale("door", 0.4, 1.7, -0.9, "bed", 0.6);
            shot("etela/14_prazdna_izba", "Tá istá izba potom", "world", null, null);
            atTale("plate", 0.6, 1.1, -2.4, "hers", 0.2);
            shot("etela/15_jeden_tanier", "Ten istý stôl potom", "world", null, null);
        }
    }

    private void firstTownScript() {
        String kind = scene().endsWith("flat") ? "flat" : "svet";
        command("weather clear 100000", "difficulty peaceful", "time set 2500");
        waitTicks(200);
        shot("mesto/" + kind + "_0_prichod", "Príchod do nového sveta", "world", null, null);
        if (scene().endsWith("zivot")) {
            townLife();
            return;
        }
        if (scene().endsWith("prikaz")) {
            townCommand(kind);
            return;
        }
        client("skryť HUD", mc -> mc.options.hideGui = true);
        command("gamemode spectator @a");
        double[][] views = {
                {0.5, 3.5, 33, 0.5, 5, 0}, {3.5, 2.2, 51, -8, 3, 38}, {-3.5, 2.2, 51, 8, 3, 38}, {-2.2, 1.7, 39, -7, 1.4, 43.6}, {2.6, 1.7, 39, 7, 1.4, 35.6},
                {12, 5, 27, -20, 4, 10}, {-12, 5, 27, 20, 4, 10}, {42.5, 3, 64, 42.5, 3, 20}, {-42.5, 3, 5, -42.5, 3, 60}, {0.5, 4, 58, -10, 9, 84},
                {34, 12, -52, -40, 0, -40}, {-88, 9, 28.5, -60, 4, 28.5}, {0.5, 9, 128, 0.5, 6, 60}, {74, 50, 132, 0, 0, 34}, {-70, 48, -76, 0, 0, 20}, {0.5, 118, 27.5, 0.5, 0, 27},
                {24, 12, 34, -6, 1, 12}, {-55, 3, 28.5, 0, 3, 28.5}, {0.5, 3, -26, 60, 4, -24}};
        String[] names = {"namestie", "konkurent", "volna_budova", "tabula_konkurenta", "volna_tabula", "krcma", "restauracia", "vychodna_ulica", "zapadna_ulica", "kostol", "zahrady", "zapadna_brana", "juzna_brana", "zhora_juh", "zhora_sever", "plan", "trh", "hlavna_ulica", "severna_ulica"};
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            // Pohľady zhora potrebujú vidieť celé mesto.
            if (i == 13 || i == 16) {
                int far = i == 13 ? 16 : 8;
                client("dohľad", mc -> mc.options.renderDistance().set(far));
            }
            server(srv -> {
                BlockPos at = sk.realms.civilization.world.FirstTown.street(srv);
                if (at == null) { errors.add("Prvé mesto nestojí"); return; }
                lookNow(srv, Vec3.atLowerCornerOf(at).add(v[0], v[1], v[2]), Vec3.atLowerCornerOf(at).add(v[3], v[4], v[5]));
            });
            waitTicks(i == 0 || i > 10 && i < 16 ? 160 : 60);
            shot("mesto/" + kind + "_" + (i + 1) + "_" + names[i], names[i], "world", null, null);
        }
        // Hráč si v prázdnej budove otvorí pekáreň, zatvorí ju a na tom istom pulte otvorí ďalší podnik.
        openShop(kind + "_20_vyber", sk.realms.economy.core.company.CompanyType.BAKERY, "Zlatá kôrka");
        shot("mesto/" + kind + "_21_podnik", "Okno podniku", "world", null, null);
        client("zatvorenie", mc -> ((sk.realms.economy.client.ShopScreen) mc.screen).open(sk.realms.economy.client.ShopScreen.Side.CLOSE));
        waitTicks(20);
        shot("mesto/" + kind + "_22_zatvorit", "Zatvorenie podniku", "world", null, null);
        client("zavrieť okno", mc -> mc.player.closeContainer());
        shopFront(kind + "_23_otvorene");
        client("ukázať čet", mc -> mc.options.hideGui = false);
        server(srv -> {
            sk.realms.economy.menu.CommerceMenu.open(player(srv), sk.realms.economy.menu.CommerceMenu.Kind.SHOP, srv.overworld(), counter(srv));
            var m = (sk.realms.economy.menu.CommerceMenu) player(srv).containerMenu;
            var out = sk.realms.economy.world.CommerceService.handle(player(srv), m, new sk.realms.economy.net.CommerceRequest(m.containerId, sk.realms.economy.net.CommerceRequest.CLOSE, "", 0, 0, 0));
            if (!out.ok() || sk.realms.economy.world.RivalService.shopOf(srv, player(srv).getUUID().toString()) != null) errors.add("Podnik sa nezatvoril: " + out.messageKey());
        });
        waitTicks(20);
        shot("mesto/" + kind + "_24_zatvorene", "Správa po zatvorení", "world", null, null);
        shopFront(kind + "_25_volne");
        openShop(kind + "_26_vyber", sk.realms.economy.core.company.CompanyType.BAKERY, "Druhá šanca");
        client("zavrieť okno", mc -> mc.player.closeContainer());
        // Hráč zlacní a konkurent odpovie.
        server(srv -> {
            BlockPos at = sk.realms.civilization.world.FirstTown.street(srv);
            String me = player(srv).getUUID().toString();
            var shop = sk.realms.economy.world.CommerceService.state(srv).shops.shops.get(sk.realms.economy.world.RivalService.shopOf(srv, me));
            for (var l : shop.lines) l.price = Math.max(1, l.price * 8 / 10);
            RealmsCivilization.LOGGER.info("[mesto] zlacnenie konkurenta: {}", sk.realms.economy.world.RivalService.react(srv));
            lookNow(srv, Vec3.atLowerCornerOf(at).add(-2.2, 1.7, 39), Vec3.atLowerCornerOf(at).add(-7, 1.4, 43.6));
        });
        client("ukázať čet", mc -> mc.options.hideGui = false);
        waitTicks(60);
        shot("mesto/" + kind + "_15_zlacnil", "Konkurent zlacnil", "world", null, null);
        if (!kind.equals("flat")) townCommand(kind);
    }

    /** Práca a obed v hotovom meste: pre každé pracovisko koľko má ľudí a koľko miest za pol minúty prešli. */
    private void townLife() {
        client("dohľad", mc -> {
            mc.options.renderDistance().set(12);
            mc.options.simulationDistance().set(12);
        });
        command("gamemode spectator @a", "time set 2500");
        fromTown(new Vec3(0.5, 9, 44), new Vec3(0.5, 2, 6));
        waitTicks(700);
        census("PRACA");
        double[][] views = {{-23, 4, -40, -36, 0, -48}, {12, 4, -40, 24, 0, -48}, {6, 4, 27, -8, 1, 8}, {-41, 3, 34, -42, 1, 4}};
        String[] names = {"psenica", "zemiaky", "trh", "remesla"};
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            fromTown(new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]));
            waitTicks(80);
            shot("mesto/zivot_" + names[i], names[i], "world", null, null);
        }
        command("time set 6250");
        fromTown(new Vec3(0.5, 12, 44), new Vec3(0.5, 0, 12));
        waitTicks(700);
        census("OBED");
        shot("mesto/zivot_obed", "Obed v meste", "world", null, null);
        // To isté mesto po dvoch týždňoch: ľudia už majú priateľov a trávia s nimi obed.
        server(srv -> {
            Settlement s = sk.realms.civilization.world.FirstTown.settlement(srv);
            long day = CivilizationService.day(srv);
            for (int i = 14; i >= 0; i--) sk.realms.civilization.world.LivesService.devDay(srv.overworld(), s, day - i);
            s.gatherings.clear();
        });
        command("time set 6250");
        waitTicks(500);
        census("OBED_PO_15_DNOCH");
        shot("mesto/zivot_obed_neskor", "Obed po dvoch týždňoch", "world", null, null);
    }

    private void fromTown(Vec3 eye, Vec3 aim) {
        server(srv -> {
            Vec3 at = Vec3.atLowerCornerOf(sk.realms.civilization.world.FirstTown.street(srv));
            lookNow(srv, at.add(eye), at.add(aim));
        });
    }

    private void census(String what) {
        java.util.Map<UUID, java.util.Set<BlockPos>> been = new java.util.HashMap<>();
        for (int i = 0; i < 30; i++) {
            server(srv -> {
                for (Citizen c : CivilizationService.state(srv).citizensOf(sk.realms.civilization.world.FirstTown.settlement(srv))) if (telo(srv, c) != null) been.computeIfAbsent(c.id(), k -> new java.util.HashSet<>()).add(telo(srv, c).blockPosition());
            });
            waitTicks(20);
        }
        server(srv -> {
            Settlement s = sk.realms.civilization.world.FirstTown.settlement(srv);
            System.out.println("MESTO " + what + " ľudí " + s.citizens().size() + ", s telom " + been.size() + ", hýbu sa (3+ miest za 30 s) " + been.values().stream().filter(x -> x.size() >= 3).count());
            // Kto stojí: kde je, čo má robiť a ako ďaleko to má do práce.
            for (Citizen c : CivilizationService.state(srv).citizensOf(s)) {
                if (!(telo(srv, c) instanceof sk.realms.civilization.world.CitizenEntity e) || been.getOrDefault(c.id(), java.util.Set.of()).size() >= 3) continue;
                Site x = c.work() == null ? null : CivilizationService.state(srv).site(c.work());
                System.out.println("MESTO " + what + " stoji " + c.job() + " vek " + e.age() + " na " + e.blockPosition().toShortString() + (e.sitting() ? " sedi" : "") + " ciel " + e.goal() + (x == null ? "" : " praca " + x.plan() + " vchod " + sk.realms.civilization.build.Blueprint.get(x.plan()).entrance(x.origin(), x.facing()).toShortString()));
            }
            for (Site x : CivilizationService.state(srv).sitesOf(s.id())) if (x.kind() != null && x.wanted() > 0) System.out.println("MESTO " + what + " " + x.plan() + " ludi " + x.workplace().staff.size() + " z " + x.wanted() + " " + x.workplace().staff.stream().map(c -> been.getOrDefault(c.id(), java.util.Set.of()).size()).toList());
            System.out.println("MESTO " + what + " bez prace dospeli " + CivilizationService.state(srv).citizensOf(s).stream().filter(c -> c.worker() && !c.job().workplace()).count() + ", deti " + CivilizationService.state(srv).citizensOf(s).stream().filter(Citizen::child).count());
            System.out.println("MESTO " + what + " tik ms " + srv.getAverageTickTimeNanos() / 1e6);
            int two = 0;
            for (Citizen c : CivilizationService.state(srv).citizensOf(s)) {
                var f = sk.realms.civilization.world.LivesService.fate(srv, c.id());
                Citizen o = f == null || f.friend.isEmpty() ? null : CivilizationService.state(srv).citizen(UUID.fromString(f.friend));
                if (telo(srv, c) != null && o != null && telo(srv, o) != null && telo(srv, c).distanceTo(telo(srv, o)) < 3) two++;
            }
            System.out.println("MESTO " + what + " osudov " + CivilizationService.state(srv).citizensOf(s).stream().filter(c -> sk.realms.civilization.world.LivesService.fate(srv, c.id()) != null).count() + ", dvojíc pri sebe " + two / 2);
        });
    }

    /** Starý svet bez mesta: príkaz ho postaví ďaleko od hráča a prenesie ho tam. */
    private void townCommand(String kind) {
        server(srv -> {
            sk.realms.civilization.world.FirstTown.devForget(srv);
            player(srv).getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            srv.getCommands().performPrefixedCommand(player(srv).createCommandSourceStack(), "mesto");
        });
        waitTicks(400);
        until("mesto z príkazu", mc -> mc.player != null && mc.getSingleplayerServer() != null && sk.realms.civilization.world.FirstTown.street(mc.getSingleplayerServer()) != null);
        waitTicks(200);
        shot("mesto/" + kind + "_16_prikaz", "Mesto postavené príkazom", "world", null, null);
    }

    private static BlockPos counter(net.minecraft.server.MinecraftServer srv) {
        BlockPos at = sk.realms.civilization.world.FirstTown.street(srv);
        var site = sk.realms.economy.world.VenueData.get(srv).all().stream().filter(x -> x.origin.closerThan(at.offset(12, 0, 40), 9)).findFirst().orElseThrow();
        return sk.realms.economy.world.VenueSite.counter(srv.overworld(), site);
    }

    /** Prejde k pultu, klikne naň a vo výbere otvorí podnik. */
    private void openShop(String name, sk.realms.economy.core.company.CompanyType type, String call) {
        client("ukázať okná", mc -> mc.options.hideGui = false);
        server(srv -> {
            player(srv).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            BlockPos c = counter(srv);
            lookNow(srv, Vec3.atCenterOf(c).add(-2, 0, 0), Vec3.atCenterOf(c));
            sk.realms.economy.menu.CommerceMenu.open(player(srv), sk.realms.economy.menu.CommerceMenu.Kind.SHOP, srv.overworld(), c);
        });
        until("výber podniku", mc -> mc.screen instanceof sk.realms.economy.client.OpenScreen);
        client("meno", mc -> {
            var o = (sk.realms.economy.client.OpenScreen) mc.screen;
            o.choose(type);
            o.call(call);
        });
        waitTicks(20);
        shot("mesto/" + name, "Klik na pult voľnej budovy", "world", null, null);
        client("otvoriť", mc -> ((sk.realms.economy.client.OpenScreen) mc.screen).found());
        until("okno podniku", mc -> mc.screen instanceof sk.realms.economy.client.ShopScreen);
        waitTicks(20);
    }

    private void shopFront(String name) {
        client("skryť HUD", mc -> mc.options.hideGui = true);
        command("gamemode spectator @a");
        server(srv -> {
            BlockPos at = sk.realms.civilization.world.FirstTown.street(srv);
            lookNow(srv, Vec3.atLowerCornerOf(at).add(-3.5, 2.2, 49), Vec3.atLowerCornerOf(at).add(8, 3, 39));
        });
        waitTicks(120);
        shot("mesto/" + name, "Budova z ulice", "world", null, null);
    }

    private void venueScript() {
        client("skryť HUD", mc -> mc.options.hideGui = true);
        command("gamemode spectator @a", "time set 5000", "gamerule advance_time false", "forceload add -64 -64 63 63");
        waitTicks(40);
        String only = System.getenv().getOrDefault("REVIEW_VENUES", "");
        BlockPos o = new BlockPos(0, -60, 0);
        for (var info : sk.realms.economy.world.VenuePlan.all()) {
            if (!only.isBlank() && !java.util.List.of(only.split(",")).contains(info.id())) continue;
            var site = new sk.realms.economy.world.VenueData.Site[1];
            server(srv -> site[0] = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), info.id(), "", "Zlatý dukát", player(srv).getUUID().toString(), o, Direction.SOUTH));
            double far = Math.max(info.width(), info.top() * 1.05) * .75 + 9;
            look(new Vec3(far * .62 + .5, -60 + info.top() * .55 + 2, info.z1() + far * .8), new Vec3(.5, -60 + info.top() * .42, info.z1() * .3));
            waitTicks(30);
            shot("budovy/" + info.id() + "/ext", info.id(), "world", null, null);
            boolean city = System.getenv("REVIEW_CITY") != null && sk.realms.economy.world.VenuePlan.class.getResource("/data/realms_economy/podniky/" + info.id() + "_finance.txt") != null;
            if (city) {
                server(srv -> sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]));
                server(srv -> site[0] = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), info.id() + "@finance", "", "Zlatý dukát", player(srv).getUUID().toString(), o, Direction.SOUTH));
                waitTicks(30);
                shot("budovy/" + info.id() + "_finance/ext", info.id(), "world", null, null);
            }
            if (System.getenv("REVIEW_PICTURES") == null) {
                look(new Vec3(-6, -58.3, info.z1() + 6), new Vec3(1.5, -55.5, Math.min(info.z1(), 2)));
                waitTicks(15);
                shot("budovy/" + info.id() + "/ulica", info.id(), "world", null, null);
                var c = sk.realms.economy.world.VenuePlan.get(info.id()).clerks.getFirst().at();
                look(new Vec3(c.x - 1.5, -60 + c.y + 1.7, c.z + 4), new Vec3(c.x, -60 + c.y + 1.2, c.z));
                waitTicks(15);
                shot("budovy/" + info.id() + "/dnu", info.id(), "world", null, null);
            }
            server(srv -> sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]));
        }
    }

    private void streetScript() {
        BlockPos hall = new BlockPos(24, -60, 18);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 4000");
        waitTicks(80);
        command("setblock 24 -60 18 " + HALL + "[facing=south]");
        Focus focus = Focus.TRADE;
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(focus);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            for (Material m : Material.values()) sklad(s, m.item(), 40_000);
        });
        String k = focus.key();
        Object[][] lots = {{"_town_hall_m", 0, -2, Direction.SOUTH}, {"_house_a", -5, 14, Direction.EAST}, {"_large_house_c", -5, 28, Direction.EAST}, {"_house_b", -5, 42, Direction.EAST}, {"_large_house_d", -5, 56, Direction.EAST},
                {"_large_house_b", 5, 16, Direction.WEST}, {"_house_c", 5, 30, Direction.WEST}, {"_large_house_a", 5, 44, Direction.WEST}, {"_house_d", 5, 58, Direction.WEST}};
        for (Object[] x : lots) {
            BlockPos front = new BlockPos((int) x[1], -60, (int) x[2]);
            command("tp @a " + front.getX() + " -30 " + front.getZ());
            waitTicks(20);
            order(k + x[0], front, (Direction) x[3]);
            rush(k + x[0], Integer.MAX_VALUE);
        }
        List<Citizen> people = new ArrayList<>();
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            java.util.Random rng = new java.util.Random(5);
            for (int i = 0; i < 26; i++) {
                Citizen c = clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), i % 9 == 8 ? 8 : 20 + rng.nextInt(45));
                people.add(c);
            }
        });
        command("gamemode spectator @a");
        Vec3[][] views = {{new Vec3(.5, -57.6, 60), new Vec3(0, -56, 34)}, {new Vec3(2.5, -58.2, 36), new Vec3(-8, -55.5, 22)}, {new Vec3(-2.5, -58.2, 24), new Vec3(8, -55, 38)}, {new Vec3(-1, -58.2, 12), new Vec3(1, -56, 40)},
                {new Vec3(26, -34, 74), new Vec3(0, -58, 34)}, {new Vec3(1.5, -57, 24), new Vec3(0, -53, -4)}};
        for (int night = 0; night < 2; night++) {
            if (night == 1) command("time set 13600");
            for (int i = 0; i < (night == 0 ? views.length : 2); i++) {
                look(views[i][0], views[i][1]);
                waitTicks(i == 0 ? 60 : 35);
                // Obyvatelia by sa rozišli za svojím dňom, na snímku ich treba rozostaviť tesne pred ňou.
                server(srv -> {
                    java.util.Random rng = new java.util.Random(5);
                    for (int n = 0; n < people.size(); n++) if (telo(srv, people.get(n)) instanceof net.minecraft.world.entity.Mob m) {
                        m.setNoAi(true);
                        float yaw = n % 3 == 0 ? 180 : n % 3 == 1 ? 0 : n % 2 == 0 ? 90 : -90;
                        m.snapTo(-1.6 + rng.nextInt(5) * .9, -60, 14 + n * 1.9, yaw, 0);
                        m.setYBodyRot(yaw);
                        m.setYHeadRot(yaw);
                    }
                });
                waitTicks(6);
                shot("svet/ulica_" + night + "_" + i, "Ulica v novom štýle", "world", null, null);
            }
        }
        command("time set 5000", "gamemode creative @a");
        desk(k + "_town_hall_m", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.CATALOG);
        show(focus, Blueprint.Kind.HOUSE, 0);
        guiShot("katalog_podoby", "Katalóg: podoby domu");
        close();
    }

    // ---------------------------------------------------------------- ľudia a rodiny (C4)

    /** Námestie s verejnými budovami, kúpele cez deň a večer hier v aréne (docs/civilization/35). */
    private void gamesScript() {
        BlockPos hall = new BlockPos(6, -60, 28);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 4000");
        waitTicks(80);
        command("setblock 6 -60 28 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 64);
            Settlement s = osada(srv);
            s.setFocus(Focus.TRADE);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            for (Material m : Material.values()) sklad(s, m.item(), 60_000);
            sklad(s, Items.BREAD, 4000);
        });
        Object[][] lots = {{"trade_town_hall_m", 0, -8, Direction.SOUTH}, {"trade_treasury_m", -13, 6, Direction.EAST}, {"trade_tavern_m", 14, 6, Direction.WEST}, {"trade_baths", -13, 34, Direction.EAST}, {"trade_arena", 14, 38, Direction.WEST},
                {"trade_large_house_a", -26, -10, Direction.SOUTH}, {"trade_house_c", 24, -10, Direction.SOUTH}, {"trade_warehouse_m", -8, 60, Direction.NORTH}};
        for (Object[] x : lots) {
            command("tp @a " + x[1] + " -30 " + x[2]);
            waitTicks(20);
            order((String) x[0], new BlockPos((int) x[1], -60, (int) x[2]), (Direction) x[3]);
            rush((String) x[0], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            java.util.Random rng = new java.util.Random(5);
            for (int i = 0; i < 40; i++) clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), i % 9 == 8 ? 9 : 20 + rng.nextInt(45));
            sk.realms.civilization.world.MoneyService.open(srv, s);
            CivilizationService.rescan(srv.overworld(), s);
            List<Citizen> people = CivilizationService.state(srv).citizensOf(s).stream().filter(c -> c.years >= 20 && c.years < 60).toList();
            Job[] jobs = {Job.GLADIATOR, Job.GLADIATOR, Job.GLADIATOR, Job.GLADIATOR, Job.BATHER, Job.BATHER, Job.INNKEEPER};
            for (int i = 0; i < jobs.length; i++) if (!WorkService.choose(CivilizationService.state(srv), s, people.get(i), jobs[i])) errors.add("Prácu nemá kto robiť: " + jobs[i]);
        });
        work(5, 4000);
        server(srv -> {
            int days = sk.realms.civilization.world.LeisureService.daysToGames(stavba(srv, "trade_arena"), CivilizationService.day(srv));
            sk.realms.economy.world.EconomyClock.get(srv).queue(days == 0 ? 7 : days);
        });
        waitTicks(260);
        command("time set 5000", "gamemode spectator @a");
        client("bez hlásení", mc -> mc.gui.getChat().clearMessages(false));
        Vec3[][] views = {{new Vec3(.5, -57.5, 30), new Vec3(0, -52, -10)}, {new Vec3(3, -58, -4), new Vec3(-16, -55, 12)}, {new Vec3(-4, -58, 14), new Vec3(16, -54, 2)}, {new Vec3(6, -57.5, 24), new Vec3(-16, -55, 38)}, {new Vec3(-6, -57, 22), new Vec3(18, -55, 40)}, {new Vec3(2, -22, 84), new Vec3(0, -58, 20)}};
        for (int i = 0; i < views.length; i++) {
            look(views[i][0], views[i][1]);
            waitTicks(i == 0 ? 120 : 40);
            shot("svet/namestie_" + i, "Námestie s verejnými budovami", "world", null, null);
        }
        command("gamemode creative @a");
        for (String p : new String[]{"trade_arena", "trade_baths"}) {
            desk(p, p.endsWith("arena") ? CivContent.GAMES_GONG.get() : CivContent.BATH_STOVE.get(), Place.WORK);
            guiShot(p, "Obrazovka: " + p);
            close();
        }
        desk("trade_town_hall_m", CivContent.TOWN_HALL.get(), Place.HALL);
        for (CivScreen.Tab x : new CivScreen.Tab[]{CivScreen.Tab.CATALOG, CivScreen.Tab.CITIZENS, CivScreen.Tab.WAGES}) {
            tab(x);
            guiShot("zoznam_" + x.name().toLowerCase(Locale.ROOT), "Zoznam: " + x);
        }
        close();
        command("time set 10700", "gamemode spectator @a");
        look(new Vec3(26, -52.5, 44), new Vec3(30, -59, 34));
        waitTicks(1900);
        for (int i = 0; i < 3; i++) {
            shot("svet/hry_" + i, "Večer hier v aréne", "world", null, null);
            if (i == 0) look(new Vec3(33, -57.5, 38), new Vec3(22, -58, 44));
            if (i == 1) look(new Vec3(24, -55, 31), new Vec3(28, -59, 41));
            waitTicks(40);
        }
        look(views[0][0], views[0][1]);
        waitTicks(40);
        shot("svet/namestie_vecer", "Námestie večer", "world", null, null);
        // Deň po hrách ostáva večer na kúpele.
        command("time set 5000");
        server(srv -> sk.realms.economy.world.EconomyClock.get(srv).queue(1));
        waitTicks(100);
        command("time set 10700");
        look(new Vec3(-17.2, -56.6, 30.8), new Vec3(-24, -60.5, 35.5));
        waitTicks(1100);
        shot("svet/kupele_vecer", "Večer v kúpeľoch", "world", null, null);
    }

    private static Citizen clovek(MinecraftServer srv, boolean female, int look, int age, Citizen... parents) {
        java.util.Random rng = new java.util.Random(look * 31L + age);
        Settlement s = osada(srv);
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), Names.first(rng, female), Names.surname(rng, female), female, look, age, srv.overworld().getGameTime(), Role.SETTLER);
        for (Citizen p : parents) {
            c.parents.add(p.id());
            c.setLastName(Names.family(p.lastName(), female));
        }
        c.mood = 74;
        c.health = 88;
        CivilizationService.state(srv).addCitizen(c);
        return c;
    }

    private static Entity telo(MinecraftServer srv, Citizen c) {
        for (int i = 0; i < 20 && (c.body() == null || srv.overworld().getEntity(c.body()) == null); i++) CivilizationService.ensureBodies(srv.overworld(), osada(srv));
        return srv.overworld().getEntity(c.body());
    }

    /** Postaví ľudí do radu čelom na juh a vypne im pohyb. */
    private static void rad(MinecraftServer srv, List<Citizen> people, double x, double z, double step) {
        for (Citizen c : people) {
            if (telo(srv, c) instanceof net.minecraft.world.entity.Mob m) {
                m.setNoAi(true);
                m.snapTo(x, -60, z, 0, 0);
                m.setYBodyRot(0);
                m.setYHeadRot(0);
            }
            x += step;
        }
    }

    /** Odevy ľudí mesta: povolania, ľudia bez práce, deti a starí; spredu, zboku, zozadu, v chôdzi a v sede. */
    private void outfitScript() {
        BlockPos hall = new BlockPos(0, -60, -20);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 -20 " + HALL + "[facing=south]", "fill -8 -61 4 8 -61 80 minecraft:smooth_stone", "fill -8 -61 81 8 -61 110 minecraft:smooth_stone");
        List<List<Citizen>> rows = new ArrayList<>();
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            java.util.Random rng = new java.util.Random(21);
            Job[] jobs = java.util.Arrays.stream(Job.values()).filter(j -> j != Job.NONE && j != Job.HOST).toArray(Job[]::new);
            // Pracoviská len ako záznam, aby si každý nechal svoju prácu.
            for (Job j : jobs) for (Blueprint b : Blueprint.all()) if (b.kind().job() == j) {
                Site x = new Site(UUID.randomUUID(), s.id(), b.id(), new BlockPos(3000 + j.ordinal() * 60, -60, 3000), Direction.SOUTH);
                x.setState(Site.State.DONE);
                CivilizationService.state(srv).sites().add(x);
                break;
            }
            for (int r = 0; r < 7; r++) {
                List<Citizen> row = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    int n = r * 8 + i;
                    boolean female = (i + r) % 2 == 0;
                    Citizen c = clovek(srv, female, Look.random(rng, female), r == 6 ? i < 4 ? 6 + i : 68 + i : 20 + rng.nextInt(28));
                    if (n < jobs.length && r < 3) c.setJob(jobs[n]);
                    row.add(c);
                }
                rows.add(row);
                rad(srv, row, -4.2, 10 + r * 9, 1.2);
            }
        });
        command("gamemode spectator @a");
        for (int r = 0; r < 7; r++) for (int half = 0; half < 2; half++) {
            double x = half == 0 ? -2.4 : 2.4, z = 10 + r * 9;
            look(new Vec3(x, -58.7, z + 3.5), new Vec3(x, -59.05, z));
            waitTicks(25);
            shot("svet/odev_" + r + "_" + half, "Ľudia mesta", "world", null, null);
        }
        look(new Vec3(-7.5, -58.3, 41), new Vec3(-2, -59.2, 37));
        waitTicks(25);
        shot("svet/odev_zboku", "Zboku", "world", null, null);
        look(new Vec3(-1.5, -58.4, 42.2), new Vec3(-1.5, -59.1, 46));
        waitTicks(25);
        shot("svet/odev_zozadu", "Zozadu", "world", null, null);
        server(srv -> {
            for (Citizen c : rows.get(4)) if (telo(srv, c) instanceof sk.realms.civilization.world.CitizenEntity m) m.sit(true);
        });
        look(new Vec3(-2.4, -58.5, 49.6), new Vec3(-2.4, -59.2, 46));
        waitTicks(25);
        shot("svet/odev_sediaci", "V sede", "world", null, null);
        server(srv -> {
            for (int r = 2; r < 6; r++) for (Citizen c : rows.get(r)) if (telo(srv, c) instanceof net.minecraft.world.entity.Mob m) {
                ((sk.realms.civilization.world.CitizenEntity) m).sit(false);
                m.setNoAi(false);
                m.snapTo(-6 + rows.get(r).indexOf(c) * 1.7, -60, 86 + r * 3 + (rows.get(r).indexOf(c) % 3), 180, 0);
            }
        });
        look(new Vec3(5, -57.2, 84), new Vec3(-1, -59.4, 96));
        for (int i = 0; i < 3; i++) {
            waitTicks(i == 0 ? 8 : 14);
            shot("svet/odev_dav_" + i, "V dave", "world", null, null);
        }
    }

    /** Holuby na dlažbe a husi: státie, zobanie, let a syčanie zblízka, potom kŕdeľ pri radnici. */
    private void birdScript() {
        command("tp @a 0.5 -57 8.5 180 20", "gamemode spectator @a", "time set 3000", "fill -8 -61 -8 8 -61 8 minecraft:polished_andesite");
        waitTicks(60);
        server(srv -> {
            for (var kind : sk.realms.civilization.world.BirdEntity.Kind.values()) for (int i = 0; i < 5; i++) {
                var b = CivContent.BIRD.get().create(srv.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
                BlockPos at = new BlockPos(-4 + i * 2, -60, kind.ordinal() * 3 - 1);
                b.settle(kind, i, at, at);
                srv.overworld().addFreshEntity(b);
            }
        });
        waitTicks(20);
        look(new Vec3(.5, -57.2, 3.5), new Vec3(.5, -57.6, -1));
        for (int i = 0; i < 3; i++) {
            waitTicks(8);
            shot("svet/vtaky_prilet_" + i, "Holuby prilietajú", "world", null, null);
        }
        waitTicks(80);
        for (int i = 0; i < 3; i++) {
            look(new Vec3(-2.5 + i * 3, -59.2, 1.6 + (i == 1 ? 3 : 0)), new Vec3(-2.5 + i * 3, -59.8, -1 + (i == 1 ? 3 : 0)));
            waitTicks(25);
            shot("svet/vtaky_" + i, "Vtáky na námestí", "world", null, null);
        }
        look(new Vec3(3, -58.9, 5.5), new Vec3(0, -59.6, .5));
        waitTicks(20);
        shot("svet/vtaky_spolu", "Holuby a husi", "world", null, null);
        command("gamemode creative @a", "tp @a 0.5 -60 5.5 180 20");
        for (int i = 0; i < 4; i++) {
            waitTicks(6);
            shot("svet/vtaky_hus_" + i, "Hus syčí na hráča", "world", null, null);
        }
    }

    /** Život človeka: tí istí ľudia v deviatich vekoch, zmiešaná osada a tí istí susedia o dvadsať rokov (docs/civilization/36). */
    private void ageScript() {
        BlockPos hall = new BlockPos(0, -60, -20);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 -20 " + HALL + "[facing=south]", "fill -9 -61 4 9 -61 110 minecraft:smooth_stone");
        int[] ages = {2, 7, 13, 19, 28, 42, 56, 68, 82};
        List<Citizen> town = new ArrayList<>();
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            java.util.Random rng = new java.util.Random(77);
            for (int r = 0; r < 6; r++) {
                boolean female = r % 2 == 0;
                int look = Look.random(rng, female);
                List<Citizen> row = new ArrayList<>();
                for (int age : ages) row.add(clovek(srv, female, look, age));
                rad(srv, row, -4.4, 10 + r * 10, 1.1);
            }
        });
        command("gamemode spectator @a");
        for (int r = 0; r < 6; r++) {
            double z = 10 + r * 10;
            look(new Vec3(0, -58.3, z + 5.2), new Vec3(0, -59, z));
            waitTicks(25);
            shot("svet/vek_" + r, "Jeden človek od detstva po starobu", "world", null, null);
            for (int half = 0; half < 2 && r < 2; half++) {
                look(new Vec3(half == 0 ? -2.6 : 2.6, -58.5, z + 2.6), new Vec3(half == 0 ? -2.6 : 2.6, -58.8, z));
                waitTicks(20);
                shot("svet/vek_" + r + "_" + half, "Tvár v rôznom veku", "world", null, null);
            }
        }
        look(new Vec3(0, -57.9, 14.6), new Vec3(0, -59.2, 9));
        waitTicks(60);
        server(srv -> {
            Settlement s = osada(srv);
            for (Citizen c : CivilizationService.state(srv).citizensOf(s)) if (c.role() != Role.FOUNDER) {
                if (c.body() != null && srv.overworld().getEntity(c.body()) instanceof Entity e) e.discard();
                CivilizationService.state(srv).removeCitizen(c.id());
            }
            java.util.Random rng = new java.util.Random(77);
            for (int r = 0; r < 2; r++) {
                List<Citizen> row = new ArrayList<>();
                for (int i = 0; i < 9; i++) row.add(clovek(srv, (i + r) % 2 == 0, Look.random(rng, (i + r) % 2 == 0), 1 + (i * 37 + r * 19) % 84));
                town.addAll(row);
                rad(srv, row, -4.4 + r * .5, 10 - r * 1.3, 1.1);
            }
        });
        look(new Vec3(0, -57.9, 14.6), new Vec3(0, -59.2, 9));
        waitTicks(25);
        shot("svet/vek_osada", "Ľudia osady v rôznom veku", "world", null, null);
        // Dvadsať dní = desať rokov; osada z ukážky nemá sklad ani domy, preto ju po dňoch kŕmim, nech zostarnú a neodídu.
        for (int d = 0; d < 20; d++) {
            server(srv -> {
                for (Citizen c : CivilizationService.state(srv).citizensOf(osada(srv))) {
                    c.setHungryDays(0);
                    c.mood = 80;
                    c.health = 95;
                }
                sk.realms.economy.world.EconomyClock.get(srv).queue(1);
            });
            waitTicks(25);
        }
        command("time set 3000");
        waitTicks(60);
        server(srv -> {
            for (Citizen c : town) System.out.println("[vek] " + c.fullName() + " " + c.age(CivilizationService.time(srv)) + (CivilizationService.state(srv).citizen(c.id()) == null ? " zomrel" : ""));
        });
        shot("svet/vek_osada_potom", "Tí istí ľudia o desať rokov", "world", null, null);
        for (int i : new int[]{2, 5}) {
            server(srv -> {
                Citizen c = town.get(i);
                player(srv).teleportTo(srv.overworld(), -4.4 + i * 1.1, -60, 12, java.util.Set.of(), 180, 0, true);
                sk.realms.economy.menu.PersonMenu.open(player(srv), c.id());
            });
            waitTicks(20);
            guiShot("vek_karta_" + i, "Karta človeka s vekom");
            client("zavri", mc -> mc.player.closeContainer());
        }
    }

    /** Tváre zblízka, rozmanitosť ľudí, rodiny párov rovnakého pohlavia a večerná prechádzka (docs/civilization/31). */
    private void populationScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 2000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        List<List<Citizen>> rows = new ArrayList<>();
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            java.util.Random rng = new java.util.Random(7);
            for (int r = 0; r < 4; r++) {
                List<Citizen> row = new ArrayList<>();
                for (int i = 0; i < 9; i++) row.add(clovek(srv, (i + r) % 2 == 0, Look.random(rng, (i + r) % 2 == 0), r == 3 && i > 5 ? 70 + i : 20 + rng.nextInt(35)));
                rows.add(row);
                rad(srv, row, -4.4, 10 + r * 12, 1.1);
            }
            List<Citizen> men = new ArrayList<>();
            for (List<Citizen> to : List.of(men)) {
                Citizen a = clovek(srv, false, Look.of(false, 2, 1, 0, 3, 1, 2, 1), 34), b = clovek(srv, false, Look.of(false, 6, 0, 7, 10, 0, 1, 2), 36);
                People.marry(a, b);
                to.addAll(List.of(a, b, clovek(srv, true, Look.random(rng, true), 9, a, b)));
                rad(srv, to, -2, 60, 1.2);
                rows.add(to);
            }
        });
        command("gamemode spectator @a");
        for (int r = 0; r < 4; r++) {
            for (int half = 0; half < 2; half++) {
                double x = half == 0 ? -2.2 : 2.2, z = 10 + r * 12;
                look(new Vec3(x, -58.35, z + 2.7), new Vec3(x, -58.6, z));
                waitTicks(30);
                shot("svet/tvare_" + r + "_" + half, "Rôzne tváre, vlasy a postavy", "world", null, null);
            }
        }
        look(new Vec3(-.6, -58.5, 63), new Vec3(-.4, -58.95, 60));
        waitTicks(30);
        shot("svet/rodina_muzov", "Rodina páru rovnakého pohlavia", "world", null, null);
        // Večer: páry idú k lampe alebo lavičke.
        server(srv -> {
            Settlement s = osada(srv);
            for (int i = 0; i < 6; i++) {
                var f = new sk.realms.civilization.core.Fitting(i % 2 == 0 ? sk.realms.civilization.core.Fitting.Kind.LAMP : sk.realms.civilization.core.Fitting.Kind.BENCH, new BlockPos(-15 + i * 6, -60, -8), Direction.SOUTH, false);
                f.done = true;
                s.fittings().add(f);
                srv.overworld().setBlockAndUpdate(f.pos, i % 2 == 0 ? net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState() : CivContent.STREET_BENCH.get().defaultBlockState());
            }
            for (int r = 0; r < 3; r++) for (int i = 0; i + 1 < 9; i += 2) People.marry(rows.get(r).get(i), rows.get(r).get(i + 1));
        });
        command("time set 10600");
        bodies();
        waitTicks(500);
        for (int i = 0; i < 2; i++) {
            look(new Vec3(-9 + i * 14, -57, -1), new Vec3(-9 + i * 14, -59.5, -8));
            waitTicks(20);
            shot("svet/prechadzka_" + i, "Páry na večernej prechádzke", "world", null, null);
        }
        command("gamemode creative @a", "time set 2000");
        open(hall, Place.HALL);
        client("rodina", mc -> ((CivScreen) mc.screen).showPerson(rows.get(4).getFirst().id()));
        tab(CivScreen.Tab.FAMILY);
        guiShot("rodina_karta", "Karta rodiny");
        close();
    }

    /** Zruší postavy, aby vznikli nanovo tam, kde majú ľudia podľa denného programu byť. */
    private void bodies() {
        server(srv -> {
            for (Citizen c : CivilizationService.state(srv).citizensOf(osada(srv))) if (c.body() != null && srv.overworld().getEntity(c.body()) instanceof Entity e) e.discard();
            for (int i = 0; i < 12; i++) CivilizationService.ensureBodies(srv.overworld(), osada(srv));
        });
    }

    private static boolean sight;

    /** Karta človeka: ako ju vidí bežný hráč, dôverník a zakladateľ Elity. */
    private void mindScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 2000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            srv.overworld().setBlockAndUpdate(new BlockPos(4, -60, 0), CivContent.WAREHOUSE.get().defaultBlockState());
            sk.realms.economy.mind.Minds.addSight(p -> sight);
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setMigration(MigrationMode.CLOSED);
            java.util.Random rng = new java.util.Random(5);
            for (int i = 0; i < 10; i++) clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), 22 + i * 3);
            sklad(s, Items.BREAD, 2000);
            for (int day = 1; day <= 12; day++) {
                for (Citizen c : CivilizationService.state(srv).citizensOf(s)) c.setHungryDays(0);
                CivilizationService.runDay(srv.overworld(), s, day);
            }
            Citizen c = hero(srv);
            var tie = player(srv).getUUID().toString();
            sk.realms.economy.mind.Minds.happen(srv, c.id(), sk.realms.economy.mind.Happening.LOST_JOB, tie, "Hráč");
            rad(srv, List.of(c), .5, 6.5, 1);
        });
        look(new Vec3(.5, -58.2, 2.8), new Vec3(.5, -58.8, 6.5));
        waitTicks(40);
        server(srv -> sk.realms.economy.menu.PersonMenu.open(player(srv), hero(srv).id()));
        waitTicks(20);
        guiShot("clovek_cudzi", "Karta človeka, ako ju vidí bežný hráč");
        server(srv -> sk.realms.economy.mind.PersonTalk.talk(player(srv), hero(srv).id()));
        waitTicks(20);
        guiShot("clovek_rozhovor", "Po rozhovore: čo povedal a ako sa zmenil vzťah");
        close();
        server(srv -> {
            sight = true;
            UUID id = hero(srv).id();
            String me = player(srv).getUUID().toString();
            sk.realms.economy.mind.Minds.impose(srv, id, sk.realms.economy.mind.Emotion.REVENGE, 85, "", "", 3);
            sk.realms.economy.mind.Minds.edit(srv, id).bond(me, "Hráč", 45, 20, sk.realms.economy.mind.Minds.day(srv));
            sk.realms.economy.menu.PersonMenu.open(player(srv), id);
        });
        waitTicks(20);
        guiShot("clovek_vnutro", "Tá istá karta očami zakladateľa: všetky emócie, príčina a túžba");
        client("život", mc -> ((sk.realms.economy.client.PersonScreen) mc.screen).showLife());
        guiShot("clovek_zivot", "Spomienky a vzťahy");
        close();
        server(srv -> sight = false);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> CivilizationService.openCitizen(player(srv), hero(srv)));
        waitTicks(20);
        guiShot("clovek_osada", "Zoznam obyvateľov s tlačidlom na kartu človeka");
        close();
    }

    private static Citizen hero(MinecraftServer srv) { return CivilizationService.state(srv).citizensOf(osada(srv)).stream().filter(c -> c.role() != Role.FOUNDER).findFirst().orElseThrow(); }

    private void familyScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 2000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            CivilizationState state = CivilizationService.state(srv);
            // Pracoviská len ako záznam, aby mal každý svoj odev.
            Job[] jobs = {Job.FARMER, Job.FORESTER, Job.COOK, Job.INNKEEPER, Job.BREWER, Job.TEACHER, Job.HEALER};
            List<Citizen> women = new ArrayList<>(), men = new ArrayList<>(), plain = new ArrayList<>(), family = new ArrayList<>();
            java.util.Random rng = new java.util.Random(12);
            for (int i = 0; i < jobs.length; i++) {
                Site x = new Site(UUID.randomUUID(), s.id(), Blueprint.of(Focus.CAPITAL, Blueprint.Kind.of(jobs[i])).id(), new BlockPos(3000 + i * 60, -60, 3000), Direction.SOUTH);
                x.setState(Site.State.DONE);
                state.sites().add(x);
                for (int k = 0; k < 2; k++) {
                    Citizen c = clovek(srv, k == 0, Look.of(k == 0, (i * 3 + k * 5) % 8, (i * 5 + k) % 8, (i + k * 2) % 8, (i * 7 + k * 3) % 16, i % 4, i % 4, i % 4), 24 + i * 3);
                    c.setJob(jobs[i]);
                    c.setWork(x.id());
                    c.setChosen(true);
                    (k == 0 ? women : men).add(c);
                }
            }
            for (int k = 0; k < 2; k++) {
                Citizen b = clovek(srv, k == 0, Look.random(rng, k == 0), 30);
                b.setJob(Job.BUILDER);
                b.setChosen(true);
                (k == 0 ? women : men).add(b);
            }
            for (int i = 0; i < 12; i++) plain.add(clovek(srv, i % 2 == 0, Look.of(i % 2 == 0, (i * 5 + 1) % 8, (i * 3) % 8, i / 2 % 8, (i * 5) % 16, i % 4, i % 4, i % 4), i >= 9 ? 62 + i : 20 + i * 2));
            Citizen a = clovek(srv, true, Look.of(true, 2, 5, 5, 1, 1, 0, 1), 34), b = clovek(srv, false, Look.of(false, 5, 0, 1, 3, 0, 2, 1), 36);
            People.marry(a, b);
            Citizen oldA = clovek(srv, true, Look.of(true, 2, 1, 4, 7, 1, 0, 0), 72), oldB = clovek(srv, false, Look.of(false, 1, 3, 3, 9, 2, 3, 2), 76);
            People.marry(oldA, oldB);
            a.parents.add(oldA.id());
            a.parents.add(oldB.id());
            family.addAll(List.of(oldB, oldA, b, a));
            int[] ages = {14, 9, 4};
            for (int i = 0; i < 3; i++) family.add(clovek(srv, i != 1, Look.child(rng, i != 1, a.skin(), b.skin()), ages[i], a, b));
            rad(srv, women, -4.9, 9, 1.4);
            rad(srv, men, -7, 13, 2);
            rad(srv, plain, -7.4, 20, 1.35);
            rad(srv, family, -5, 27, 1.5);
        });
        command("gamemode spectator @a");
        look(new Vec3(0, -58.3, 14.3), new Vec3(0, -58.9, 9));
        server(srv -> rad(srv, CivilizationService.state(srv).citizensOf(osada(srv)).stream().filter(c -> !c.female() && c.job() != Job.NONE).toList(), -7, -30, 2));
        waitTicks(40);
        shot("svet/ludia_zeny", "Odev podľa práce: ženy", "world", null, null);
        server(srv -> {
            rad(srv, CivilizationService.state(srv).citizensOf(osada(srv)).stream().filter(c -> c.female() && c.job() != Job.NONE).toList(), -7, -30, 2);
            rad(srv, CivilizationService.state(srv).citizensOf(osada(srv)).stream().filter(c -> !c.female() && c.job() != Job.NONE).toList(), -4.9, 9, 1.4);
        });
        waitTicks(40);
        shot("svet/ludia_muzi", "Odev podľa práce: muži", "world", null, null);
        look(new Vec3(0, -58.3, 26.4), new Vec3(0, -58.9, 20));
        server(srv -> rad(srv, CivilizationService.state(srv).citizensOf(osada(srv)).stream().filter(c -> c.partner != null || !c.parents.isEmpty()).filter(c -> c.role() != Role.FOUNDER).toList(), -4.5, -40, 1.5));
        waitTicks(40);
        shot("svet/ludia_bezni", "Rôzne odtiene pleti, vlasy, účesy a odev", "world", null, null);
        server(srv -> {
            Settlement s = osada(srv);
            rad(srv, CivilizationService.state(srv).citizensOf(s).stream().filter(c -> c.role() != Role.FOUNDER && (c.partner != null || !c.parents.isEmpty())).toList(), -4.5, 26, 1.5);
        });
        look(new Vec3(0, -58.3, 30.8), new Vec3(0, -58.9, 26));
        waitTicks(40);
        shot("svet/rodina", "Tri generácie jednej rodiny", "world", null, null);
        look(new Vec3(0, -58.2, 3.8), new Vec3(0, -58.9, 9));
        waitTicks(40);
        shot("svet/ludia_zozadu", "Ľudia zozadu", "world", null, null);

        // Mesto so školou, ošetrovňou a cintorínom.
        server(srv -> {
            Settlement s = osada(srv);
            CivilizationState state = CivilizationService.state(srv);
            state.sites().removeIf(x -> x.origin().getX() > 2000);
            for (Citizen c : List.copyOf(state.citizensOf(s))) if (c.job() != Job.NONE && c.role() != Role.FOUNDER) {
                if (c.body() != null && srv.overworld().getEntity(c.body()) instanceof Entity e) e.discard();
                state.removeCitizen(c.id());
            }
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        String[] plans = {"capital_town_hall_b", "capital_school_b", "capital_infirmary_b", "capital_cemetery_b", "capital_large_house_b", "capital_house_b", "capital_warehouse_b", "capital_large_house_b"};
        BlockPos[] pins = {new BlockPos(0, -60, -10), new BlockPos(20, -60, 2), new BlockPos(-20, -60, 2), new BlockPos(-22, -60, 28), new BlockPos(20, -60, 28), new BlockPos(0, -60, 30), new BlockPos(-22, -60, -22), new BlockPos(24, -60, -22)};
        Direction[] sides = {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.EAST, Direction.WEST, Direction.NORTH, Direction.EAST, Direction.WEST};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            for (int i = 0; i < 9; i++) clovek(srv, i % 2 == 0, Look.random(new java.util.Random(i), i % 2 == 0), 6 + i);
            for (int i = 0; i < 2; i++) clovek(srv, i == 0, Look.random(new java.util.Random(50 + i), i == 0), 68 + i * 5);
            s.setAutoJobs(true);
            sklad(s, Items.BREAD, 2000);
            CivilizationService.rescan(srv.overworld(), s);
            WorkService.second(srv.overworld(), s, 1000, srv.overworld().getGameTime());
            int ill = 0;
            for (Citizen c : CivilizationService.state(srv).citizensOf(s)) if (c.job() == Job.NONE && !c.child() && !c.elder() && c.partner == null && ill < 2) {
                c.sick = 4;
                ill++;
            }
            CivilizationService.rescan(srv.overworld(), s);
        });
        bodies();
        waitTicks(300);
        inside("capital_school_b", CivContent.TEACHER_DESK.get(), "skola", "Vyučovanie v škole");
        server(srv -> {
            Settlement s = osada(srv);
            Vec3 bed = Vec3.atCenterOf(s.careBeds.getFirst()), mid = Vec3.atCenterOf(Blueprint.get("capital_infirmary_b").box(stavba(srv, "capital_infirmary_b").origin(), Direction.EAST).getCenter());
            Vec3 to = new Vec3(mid.x - bed.x, 0, mid.z - bed.z).normalize().scale(4);
            lookNow(srv, bed.add(to).add(0, 1.8, 0), bed);
        });
        waitTicks(40);
        shot("vnutri/osetrovna", "Ošetrovňa", "world", null, null);
        server(srv -> {
            for (Citizen c : CivilizationService.state(srv).citizensOf(osada(srv))) if (c.body() != null && srv.overworld().getEntity(c.body()) instanceof sk.realms.civilization.world.CitizenEntity e) {
                if (e.sitting()) lookNow(srv, e.position().add(Vec3.directionFromRotation(0, e.getYRot()).scale(3.4)).add(1.4, 1.7, 1.2), e.position().add(0, 0.6, 0));
            }
        });
        waitTicks(40);
        shot("svet/lavicka", "Senior na lavičke", "world", null, null);
        server(srv -> {
            Settlement s = osada(srv);
            List<Citizen> pair = CivilizationService.state(srv).citizensOf(s).stream().filter(c -> c.partner == null && !c.child() && !c.elder() && c.sick == 0).limit(2).toList();
            People.marry(pair.get(0), pair.get(1));
            FamilyService.devGather(srv.overworld(), s, LifeEvent.Kind.WEDDING, pair);
        });
        bodies();
        waitTicks(200);
        server(srv -> {
            BlockPos at = osada(srv).gatherings.getFirst().at;
            lookNow(srv, Vec3.atCenterOf(at).add(3, 2.6, 6.5), Vec3.atCenterOf(at).add(0, .4, 0));
        });
        waitTicks(40);
        shot("svet/svadba", "Svadba na námestí", "world", null, null);
        server(srv -> {
            Settlement s = osada(srv);
            s.gatherings.clear();
            FamilyService.devGather(srv.overworld(), s, LifeEvent.Kind.DEATH, CivilizationService.state(srv).citizensOf(s).stream().filter(c -> c.partner != null).limit(4).toList());
        });
        bodies();
        waitTicks(200);
        server(srv -> {
            Vec3 at = Vec3.atCenterOf(osada(srv).gatherings.getFirst().at);
            lookNow(srv, at.add(6.5, 3, 2.5), at.add(-2, .6, 0));
        });
        waitTicks(40);
        shot("svet/pohreb", "Rozlúčka na cintoríne", "world", null, null);
        server(srv -> { Vec3 c = Vec3.atCenterOf(new BlockPos(-22, -60, 28)); lookNow(srv, c.add(5, 5, 7), c.add(-4, 0, -2)); });
        waitTicks(40);
        shot("svet/cintorin", "Cintorín", "world", null, null);
        look(new Vec3(4, -18, 58), new Vec3(1, -60, 10));
        waitTicks(60);
        shot("svet/rodiny_mesto", "Mesto so školou, ošetrovňou a cintorínom", "world", null, null);

        server(srv -> {
            Settlement s = osada(srv);
            s.gatherings.clear();
            for (int day = 1; day <= 14; day++) CivilizationService.runDay(srv.overworld(), s, day);
            s.record(new LifeEvent(9, LifeEvent.Kind.DEATH, "Štefan Hudák", "", 83));
            s.record(new LifeEvent(12, LifeEvent.Kind.DEATH, "Mária Hudáková", "", 79));
        });
        command("gamemode creative @a");
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        guiShot("c4_prehlad", "Radnica: spokojnosť a udalosti");
        tab(CivScreen.Tab.EVENTS);
        guiShot("c4_udalosti", "Udalosti osady");
        client("rodič", mc -> ((CivScreen) mc.screen).showParent());
        tab(CivScreen.Tab.CITIZENS);
        guiShot("c4_obyvatel", "Obyvateľ: spokojnosť a zdravie");
        tab(CivScreen.Tab.FAMILY);
        guiShot("c4_rodina", "Rodina a dôvody spokojnosti");
        client("dieťa", mc -> ((CivScreen) mc.screen).showChild());
        tab(CivScreen.Tab.CITIZENS);
        guiShot("c4_dieta", "Dieťa v zozname obyvateľov");
        tab(CivScreen.Tab.WORK);
        showWork(Blueprint.Kind.SCHOOL, -1);
        guiShot("c4_skola", "Pracovisko škola");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.INFIRMARY, 0);
        guiShot("c4_katalog", "Katalóg s novými budovami");
        close();
        desk("capital_cemetery_b", CivContent.MEMORIAL_STONE.get(), Place.MEMORIAL);
        guiShot("c4_pamatna_stena", "Pamätná stena");
        close();
    }

    // ---------------------------------------------------------------- remeslá a kuriéri (C5)

    private void craftScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            s.setAutoJobs(false);
            CivilizationState state = CivilizationService.state(srv);
            Job[] jobs = {Job.CARPENTER, Job.SMITH, Job.MASON, Job.BAKER, Job.MINER, Job.COURIER};
            List<Citizen> row = new ArrayList<>();
            for (int i = 0; i < jobs.length; i++) {
                Site x = new Site(UUID.randomUUID(), s.id(), Blueprint.of(Focus.CAPITAL, Blueprint.Kind.of(jobs[i])).id(), new BlockPos(3000 + i * 60, -60, 3000), Direction.SOUTH);
                x.setState(Site.State.DONE);
                state.sites().add(x);
                for (int k = 0; k < 2; k++) {
                    Citizen c = clovek(srv, k == 0, Look.of(k == 0, (i * 3 + k * 5) % 8, (i * 5 + k) % 8, (i + k * 2) % 8, (i * 7 + k * 3) % 16, i % 4, i % 4, i % 4), 24 + i * 3);
                    c.setJob(jobs[i]);
                    c.setWork(x.id());
                    c.setChosen(true);
                    row.add(c);
                }
            }
            rad(srv, row, -6.6, 9, 1.2);
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        command("gamemode spectator @a");
        look(new Vec3(0, -58.2, 15.2), new Vec3(0, -58.9, 9));
        waitTicks(40);
        shot("svet/remeselnici", "Tesári, kováči, kamenári, pekári, baníci a kuriéri", "world", null, null);
        server(srv -> {
            CivilizationState state = CivilizationService.state(srv);
            Settlement s = osada(srv);
            state.sites().removeIf(x -> x.origin().getX() > 2000);
            for (Citizen c : List.copyOf(state.citizensOf(s))) if (c.role() != Role.FOUNDER) {
                if (c.body() != null && srv.overworld().getEntity(c.body()) instanceof Entity e) e.discard();
                state.removeCitizen(c.id());
            }
        });
        String[] plans = {"capital_town_hall_b", "capital_smithy_b", "capital_sawmill_b", "capital_bakery_b", "capital_masonry_b", "capital_house_b", "capital_warehouse_b", "capital_mine_b"};
        BlockPos[] pins = {new BlockPos(0, -60, -10), new BlockPos(20, -60, 2), new BlockPos(-20, -60, 2), new BlockPos(-22, -60, 28), new BlockPos(20, -60, 28), new BlockPos(0, -60, 30), new BlockPos(-22, -60, -22), new BlockPos(24, -60, -22)};
        Direction[] sides = {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.EAST, Direction.WEST, Direction.NORTH, Direction.EAST, Direction.WEST};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), 1_000_000, Stock.Reason.PLAYER, 1);
            sklad(s, Items.OAK_LOG, 700);
            sklad(s, Items.COAL, 200);
            sklad(s, Items.WHEAT, 900);
            sklad(s, Items.WHITE_WOOL, 40);
            sklad(s, Items.IRON_INGOT, 40);
            sklad(s, Items.BREAD, 60);
            for (int i = 0; i < 24; i++) clovek(srv, i % 2 == 0, Look.random(new java.util.Random(i), i % 2 == 0), 20 + i);
            s.setAutoJobs(true);
            stavba(srv, "capital_warehouse_b").workplace().wanted = 3;
            stavba(srv, "capital_smithy_b").workplace().priority = Priority.HIGH;
            stavba(srv, "capital_mine_b").workplace().priority = Priority.CRITICAL;
            CivilizationService.rescan(srv.overworld(), s);
        });
        work(260, 3000);
        server(srv -> {
            Settlement s = osada(srv);
            for (Site x : CivilizationService.state(srv).sitesOf(s.id())) sk.realms.civilization.world.SupplyService.release(s, x, 1);
            for (var e : java.util.Map.of("capital_smithy_b", Items.IRON_INGOT, "capital_masonry_b", Items.STONE_BRICKS, "capital_sawmill_b", Items.OAK_PLANKS).entrySet())
                stavba(srv, e.getKey()).workplace().outbox.add(new sk.realms.civilization.core.Workplace.Parcel(new ItemStackTemplate(e.getValue()), 60, Stock.Reason.CRAFTED));
        });
        waitTicks(25);
        bodies();
        waitTicks(200);
        inside("capital_sawmill_b", CivContent.SAW_BENCH.get(), "pila", "Píla");
        inside("capital_smithy_b", CivContent.FORGE.get(), "kovacna", "Kováčňa");
        inside("capital_masonry_b", CivContent.MASON_BENCH.get(), "kamenarstvo", "Kamenárstvo");
        inside("capital_bakery_b", CivContent.BREAD_OVEN.get(), "pekaren", "Pekáreň s pecou na chlieb");
        inside("capital_mine_b", CivContent.ORE_BOARD.get(), "bana", "Kancelária bane");
        server(srv -> {
            Settlement s = osada(srv);
            var store = stavba(srv, "capital_warehouse_b").workplace();
            long now = srv.overworld().getGameTime();
            var from = stavba(srv, "capital_smithy_b");
            store.shipments.clear();
            Item[] load = {Items.IRON_INGOT, Items.BREAD, Items.OAK_PLANKS};
            for (int i = 0; i < store.staff.size(); i++) {
                Citizen c = store.staff.get(i);
                store.shipments.add(new sk.realms.civilization.core.Shipment(c.id(), from.id(), new ItemStackTemplate(load[i % 3]), 32, Stock.Reason.CRAFTED, now - 2000, now + 1200));
                if (telo(srv, c) instanceof Entity e) e.snapTo(1.5 + i * 1.8, -60, 5.5 + i * .8, 90, 0);
            }
            WorkService.second(srv.overworld(), s, 3000, now);
        });
        waitTicks(50);
        server(srv -> {
            Citizen c = stavba(srv, "capital_warehouse_b").workplace().staff.getFirst();
            Vec3 at = telo(srv, c).position(), way = Vec3.directionFromRotation(0, telo(srv, c).getYRot());
            Vec3 eye = at.add(way.scale(4.2)).add(0, 2, 0);
            // Prvý uhol, z ktorého kuriéra nezakrýva lampa ani strom.
            for (int k = 0; k < 12; k++) {
                Vec3 e = at.add(way.yRot((k % 2 == 0 ? 1 : -1) * (.35F + k / 2 * .3F)).scale(4)).add(0, 1.9, 0);
                boolean clear = true;
                for (double y : new double[]{.3, 1, 1.8}) for (double side : new double[]{-.4, .4}) clear &= srv.overworld().clip(new net.minecraft.world.level.ClipContext(e, at.add(side, y, -side),
                        net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, telo(srv, c))).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
                if (!clear) continue;
                eye = e;
                break;
            }
            if (telo(srv, c) instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
            lookNow(srv, eye, at.add(0, 1, 0));
        });
        waitTicks(12);
        shot("svet/kurieri", "Kuriér na ulici mesta", "world", null, null);
        look(new Vec3(4, -26, 24), new Vec3(30, -58, -22));
        waitTicks(60);
        shot("svet/bana", "Baňa", "world", null, null);
        look(new Vec3(4, -18, 58), new Vec3(1, -60, 10));
        waitTicks(60);
        shot("svet/remesla_mesto", "Mesto s dielňami a baňou", "world", null, null);

        command("gamemode creative @a");
        desk("capital_smithy_b", CivContent.FORGE.get(), Place.WORK);
        guiShot("c5_kovacna", "Kováčňa: ľudia, výroba a tovar na odvoz");
        tab(CivScreen.Tab.GOODS);
        client("sekera", mc -> ((CivScreen) mc.screen).showGood(3));
        waitTicks(5);
        guiShot("c5_vyroba", "Výroba kováčne: zásoba, cieľ a suroviny");
        close();
        desk("capital_mine_b", CivContent.ORE_BOARD.get(), Place.WORK);
        tab(CivScreen.Tab.GOODS);
        client("železo", mc -> ((CivScreen) mc.screen).showGood(2));
        waitTicks(5);
        guiShot("c5_bana", "Baňa: kvalita ložiska, denná hranica a ďalšia štôlňa");
        close();
        desk("capital_warehouse_b", CivContent.WAREHOUSE.get(), Place.STORE);
        tab(CivScreen.Tab.SUPPLY);
        guiShot("c5_zasobovanie", "Zásobovanie: dôležitosť pracovísk a zásielky na ceste");
        close();
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.WORK);
        showWork(Blueprint.Kind.SAWMILL, -1);
        guiShot("c5_praca", "Práca: všetky pracoviská");
        tab(CivScreen.Tab.CITIZENS);
        show(null, Blueprint.Kind.SAWMILL, 6);
        guiShot("c5_obyvatel", "Obyvateľ");
        client("výber práce", mc -> ((CivScreen) mc.screen).showJobs());
        waitTicks(5);
        guiShot("c5_povolania", "Výber práce");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.SMITHY, 0);
        guiShot("c5_katalog", "Katalóg s dielňami a baňou");
        close();

        String[] ids = {"saw_bench", "forge", "mason_bench", "bread_oven", "ore_board"}, names = {"Pílový stôl", "Kováčska vyhňa", "Kamenársky stôl", "Pec na chlieb", "Banská tabuľa"};
        command("tp @a 300 -58 6 180 20", "gamemode spectator @a");
        waitTicks(60);
        for (int i = 0; i < ids.length; i++) {
            int x = 300 + i * 8;
            command("setblock " + x + " -60 0 " + RealmsCivilization.MODID + ":" + ids[i] + "[facing=south]");
            look(new Vec3(x + 1.9, -58.2, 2.5), new Vec3(x + .5, -59.3, .5));
            waitTicks(25);
            shot("block/" + ids[i], names[i], "world", ids[i], null);
        }
    }

    // ---------------------------------------------------------------- mesto a správa (C7)

    private void town(String mode, sk.realms.civilization.core.Admin.Office pick, int... area) {
        client("mapa mesta", mc -> { if (mc.screen instanceof CivScreen s) s.showTown(mode, pick, area); });
        waitTicks(5);
    }

    private void townScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            for (Material m : Material.values()) sklad(s, m.item(), 60_000);
            for (int i = 0; i < 24; i++) clovek(srv, i % 2 == 0, Look.random(new java.util.Random(i), i % 2 == 0), 20 + i * 2);
            sklad(s, Items.BREAD, 4000);
        });
        String[] plans = {"capital_town_hall_b", "capital_guardhouse_b", "capital_builder_b", "capital_warehouse_b"};
        BlockPos[] pins = {new BlockPos(0, -60, -10), new BlockPos(20, -60, 2), new BlockPos(-20, -60, 2), new BlockPos(-20, -60, -24)};
        Direction[] sides = {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.EAST};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        guiShot("c7_prehlad", "Radnica s tlačidlom Mesto");
        tab(CivScreen.Tab.TOWN);
        town("BORDER", null);
        guiShot("c7_uzemie", "Rozšírenie územia");
        town("DISTRICT", null, -42, 16, 42, 44);
        guiShot("c7_stvrt_vyber", "Nová štvrť: ťahom sa vyznačí plocha");
        server(srv -> {
            String bad = sk.realms.civilization.build.DistrictService.propose(srv.overworld(), osada(srv), sk.realms.civilization.build.DistrictService.Purpose.MIXED, -42, 16, 42, 44);
            if (!bad.isEmpty()) errors.add("Štvrť: " + bad);
        });
        waitTicks(50);
        town("DISTRICT", null);
        guiShot("c7_stvrt", "Návrh štvrte: ulice a budovy, ktoré sa dajú vynechať");
        close();
        server(srv -> {
            Settlement s = osada(srv);
            sk.realms.civilization.build.DistrictService.approve(srv.overworld(), s);
            for (Site x : CivilizationService.state(srv).sitesOf(s.id())) if (!x.done()) {
                int left = BuildService.devRush(srv.overworld(), s, x);
                if (left != 0) errors.add(x.plan() + ": zostáva " + left);
            }
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
        });
        // Záhrada budovy CB zasahuje do obvodu hradieb.
        command("fill -26 -60 -43 26 -48 -37 air", "fill -26 -61 -43 26 -61 -37 grass_block", "difficulty normal");
        waitTicks(60);
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.TOWN);
        town("WALL", null, -46, -40, 46, 46);
        guiShot("c7_hradby_vyber", "Hradby: vyznačenie obvodu");
        close();
        server(srv -> {
            Settlement s = osada(srv);
            String bad = sk.realms.civilization.build.WallService.order(srv.overworld(), s, -46, -40, 46, 46);
            if (!bad.isEmpty()) errors.add("Hradby: " + bad);
            else sk.realms.civilization.build.WallService.devRush(srv.overworld(), s);
            // Vlastný dom hráča.
            var level = srv.overworld();
            BlockPos a = new BlockPos(28, -60, -24);
            for (int x = 0; x <= 8; x++) for (int z = 0; z <= 6; z++) for (int y = -1; y <= 4; y++) {
                boolean edge = x == 0 || z == 0 || x == 8 || z == 6, post = (x == 0 || x == 8) && (z == 0 || z == 6);
                Block b = y == -1 ? net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS : y == 4 ? net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS : post ? net.minecraft.world.level.block.Blocks.DARK_OAK_LOG
                        : edge ? y == 1 && x % 2 == 0 && z != 3 ? net.minecraft.world.level.block.Blocks.GLASS : net.minecraft.world.level.block.Blocks.WHITE_TERRACOTTA : net.minecraft.world.level.block.Blocks.AIR;
                level.setBlock(a.offset(x, y, z), b.defaultBlockState(), 18);
            }
            var door = net.minecraft.world.level.block.Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.NORTH);
            level.setBlock(a.offset(3, 0, 6), door, 18);
            level.setBlock(a.offset(3, 1, 6), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18);
            for (int i = 0; i < 2; i++) {
                var bed = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH);
                level.setBlock(a.offset(5 + i, 0, 2), bed, 18);
                level.setBlock(a.offset(5 + i, 0, 1), bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 18);
            }
        });
        waitTicks(60);
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.TOWN);
        town("OWN", null, 28, -24, 36, -18);
        guiShot("c7_vlastna_vyber", "Vlastná budova: vyznačenie domu, ktorý postavil hráč");
        server(srv -> {
            String bad = sk.realms.civilization.build.OwnBuild.register(srv.overworld(), osada(srv), 28, -24, 36, -18);
            if (!bad.isEmpty()) errors.add("Vlastný dom: " + bad);
            Settlement s = osada(srv);
            int i = 0;
            for (Site x : CivilizationService.state(srv).sitesOf(s.id())) x.condition = 10_000 - (i++ * 1370) % 7000;
            stavba(srv, "capital_guardhouse_b").condition = 9600;
            s.setAutoJobs(true);
            List<Citizen> people = CivilizationService.state(srv).citizensOf(s);
            var offices = sk.realms.civilization.core.Admin.Office.values();
            for (int k = 0; k < 2; k++) sk.realms.civilization.world.StewardService.appoint(CivilizationService.state(srv), s, offices[k], people.get(k).id());
            var state = CivilizationService.state(srv);
            for (int k = 2; k < 6; k++) WorkService.choose(state, s, people.get(k), Job.GUARD);
            for (int k = 6; k < 8; k++) WorkService.choose(state, s, people.get(k), Job.KEEPER);
        });
        waitTicks(50);
        town("WALL", null);
        guiShot("c7_mapa", "Mapa mesta s hradbami, štvrťou a vlastnou budovou");
        tab(CivScreen.Tab.STEWARDS);
        town("DISTRICT", sk.realms.civilization.core.Admin.Office.BUILD);
        guiShot("c7_spravca_vyber", "Výber správcu výstavby");
        server(srv -> {
            Settlement s = osada(srv);
            var state = CivilizationService.state(srv);
            sk.realms.civilization.world.StewardService.appoint(state, s, sk.realms.civilization.core.Admin.Office.BUILD, state.citizensOf(s).get(8).id());
            sk.realms.civilization.world.StewardService.devDay(srv.overworld(), s);
            s.admin().write(new sk.realms.civilization.core.Admin.Entry(1, sk.realms.civilization.core.Admin.Office.STORE, sk.realms.civilization.core.Admin.Act.BUY, "minecraft:bread", 64, 120, false));
        });
        waitTicks(50);
        town("DISTRICT", null);
        guiShot("c7_spravcovia", "Správcovia, ich návrhy a denník");
        tab(CivScreen.Tab.UPKEEP);
        guiShot("c7_udrzba", "Stav budov, údržbári a bezpečnosť");
        tab(CivScreen.Tab.SITES);
        guiShot("c7_stavby", "Stavby so stavom v percentách");
        tab(CivScreen.Tab.WORK);
        showWork(Blueprint.Kind.GUARDHOUSE, -1);
        guiShot("c7_straznica", "Strážnica v Práci");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.GUARDHOUSE, 0);
        guiShot("c7_katalog", "Katalóg so strážnicou");
        close();
        command("gamemode spectator @a");
        inside("capital_guardhouse_b", CivContent.GUARD_POST.get(), "straznica", "Strážnica zvnútra");
        look(new Vec3(4, -51, 18), new Vec3(26, -56, 1));
        waitTicks(60);
        shot("svet/straznica", "Strážnica v Hlavnom meste", "world", null, null);
        look(new Vec3(34, -26, 74), new Vec3(-2, -58, 12));
        waitTicks(200);
        shot("svet/mesto_hradby", "Mesto s hradbami a novou štvrťou", "world", null, null);
        look(new Vec3(-10, -55, 66), new Vec3(1, -56, 44));
        waitTicks(60);
        shot("svet/brana", "Brána v hradbách", "world", null, null);
        look(new Vec3(-30, -50, 44.5), new Vec3(-46, -53, 46));
        waitTicks(60);
        shot("svet/ochodza", "Ochodza a rohová veža", "world", null, null);
        look(new Vec3(0, -40, 12), new Vec3(0, -58, 34));
        waitTicks(60);
        shot("svet/stvrt", "Nová štvrť", "world", null, null);
        look(new Vec3(40, -54, -8), new Vec3(32, -58, -20));
        waitTicks(60);
        shot("svet/vlastna", "Dom, ktorý postavil hráč", "world", null, null);
        command("time set 13400");
        bodies();
        waitTicks(60);
        server(srv -> {
            List<Citizen> post = stavba(srv, "capital_guardhouse_b").workplace().staff;
            rad(srv, post, -2.4, 50.5, 1.6);
            for (int k = -4; k <= 4; k += 4) srv.overworld().setBlock(new BlockPos(k, -60, 52), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState(), 3);
            for (int k = 0; k < 2; k++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(srv.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
                z.setNoAi(true);
                z.snapTo(-1.5 + 2.6 * k, -60, 55.5, 180, 0);
                srv.overworld().addFreshEntity(z);
            }
        });
        look(new Vec3(5.2, -57.6, 57.5), new Vec3(-1, -58.4, 50));
        waitTicks(60);
        shot("svet/straze", "Nočná stráž pred bránou", "world", null, null);
        command("time set 6000", "kill @e[type=zombie]", "difficulty peaceful");
        look(new Vec3(321.9, -58, 2.9), new Vec3(320.5, -59.1, .5));
        waitTicks(60);
        command("setblock 320 -60 0 " + RealmsCivilization.MODID + ":guard_post[facing=south]");
        waitTicks(20);
        shot("block/guard_post", "Strážny pult", "world", "guard_post", null);
    }

    // ---------------------------------------------------------------- peniaze osady (C6)

    /** Snímka za každý tik hry; svet beží spomalene, aby ju stihol nakresliť. Video z nich zloží tools/review/video.sh. */
    private void film(String name, int frames) {
        command("tick rate 4");
        waitTicks(3);
        int[] n = {0};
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
        command("tick rate 20");
    }

    /** Kamera v sále: {@code ahead} a {@code side} od stredu pódia, {@code up} nad doskou. */
    private void atStage(double ahead, double side, double up, double lookAhead, double lookUp) {
        server(srv -> {
            Site x = stavba(srv, "capital_palace_b");
            Direction f = HouseService.stageFace(x);
            Vec3 c = Vec3.atBottomCenterOf(HouseService.stage(x));
            lookNow(srv, c.add(f.getUnitVec3().scale(ahead)).add(f.getClockWise().getUnitVec3().scale(side)).add(0, up, 0), c.add(f.getUnitVec3().scale(lookAhead)).add(0, lookUp, 0));
        });
        waitTicks(25);
    }

    /** Pohľad na blok v paláci zo strany; {@code x}, {@code z} a {@code up} sú posun kamery od neho. */
    private void inside(Block block, double x, double z, double up, String name, String title) {
        server(srv -> {
            Vec3 at = Vec3.atBottomCenterOf(find(srv, "capital_palace_b", block));
            Direction f = srv.overworld().getBlockState(find(srv, "capital_palace_b", block)).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            lookNow(srv, at.add(f.getUnitVec3().scale(x)).add(f.getClockWise().getUnitVec3().scale(z)).add(0, up, 0), at.add(0, 0.8, 0));
        });
        waitTicks(30);
        shot(name, title, "world", null, null);
    }

    private void den(int pick, boolean hire) {
        client("dom", mc -> { if (mc.screen instanceof CivScreen s) s.showDen(pick < 0 ? null : s.getMenu().snapshot().den().people().get(pick).id(), hire); });
        waitTicks(5);
    }

    private void denScript() {
        BlockPos hall = new BlockPos(0, -60, -30);
        command("tp @a 0.5 -60 -27.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 -30 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 64);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            for (Material m : Material.values()) sklad(s, m.item(), 60_000);
            java.util.Random rng = new java.util.Random(11);
            for (int i = 0; i < 26; i++) clovek(srv, i % 3 != 0, Look.random(rng, i % 3 != 0), 46 - i);
            sklad(s, Items.BREAD, 4000);
            for (var d : sk.realms.civilization.core.Drink.values()) sklad(s, d.item(), 900);
        });
        // Plochý svet má pod trávou len štyri bloky; pivnica paláca potrebuje pahorok.
        command("fill -17 -60 -4 17 -52 48 dirt", "fill -17 -51 -4 17 -51 48 grass_block");
        order("capital_palace_b", new BlockPos(0, -50, 30), Direction.SOUTH);
        rush("capital_palace_b", Integer.MAX_VALUE);
        waitTicks(60);
        server(srv -> {
            Settlement s = osada(srv);
            var ledger = sk.realms.economy.world.EconomyService.state(srv).ledger();
            sk.realms.civilization.world.MoneyService.open(srv, s);
            long day = CivilizationService.day(srv);
            for (var g : sk.realms.economy.world.NpcService.city(srv).groups()) if (!ledger.hasAccount(g.accountId())) ledger.openAccount(g.accountId(), sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), day);
            for (String a : List.of(sk.realms.civilization.core.Purses.treasury(s), sk.realms.economy.world.NpcService.city(srv).groups().getFirst().accountId())) {
                ledger.post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, a, 80_000)), "test", null, 0, 0);
            }
            House.Post[] posts = {House.Post.DANCER, House.Post.DANCER, House.Post.DANCER, House.Post.DANCER, House.Post.COMPANION, House.Post.COMPANION, House.Post.MUSICIAN, House.Post.MUSICIAN, House.Post.BARTENDER, House.Post.BARTENDER, House.Post.BOUNCER, House.Post.MANAGER};
            List<Citizen> people = CivilizationService.state(srv).citizensOf(s).stream().filter(House::mayEnter).toList();
            for (int i = 0; i < posts.length; i++) {
                String bad = HouseService.post(srv, s, people.get(people.size() - 1 - i).id(), posts[i].ordinal());
                if (!bad.isEmpty()) errors.add("Prijatie: " + bad);
            }
            House h = stavba(srv, "capital_palace_b").workplace().house();
            int k = 0;
            for (House.Worker w : h.workers.values()) {
                w.dance = 55 + k * 13 % 45;
                w.talk = 48 + k * 17 % 50;
                w.loyalty = 35 + k++ * 11 % 60;
            }
            h.fame = 72;
            h.hide = 15;
            String bad = HouseService.set(srv, s, "open", 0);
            if (!bad.isEmpty()) errors.add("Otvorenie: " + bad);
            for (long d = day - 6; d < day; d++) HouseService.evening(srv.overworld(), s, stavba(srv, "capital_palace_b"), d);
        });
        command("gamemode spectator @a", "time set 12600");
        look(new Vec3(17, -42, 52), new Vec3(-1, -42, 26));
        waitTicks(60);
        shot("svet/palac_vecer", "Palác za súmraku", "world", null, null);
        atStage(9, 0, 3.4, 0, 1.2);
        waitTicks(120);
        shot("svet/sala", "Sála: tanec, hudobníci a hostia", "world", null, null);
        film("sala", 320);
        atStage(3.3, 1.2, 1.9, 0, 1.2);
        film("podium", 320);
        shot("svet/tanec", "Tanec zblízka", "world", null, null);
        atStage(1, -4, 3.2, 9, 0.6);
        film("publikum", 160);
        shot("svet/publikum", "Publikum a bar", "world", null, null);
        inside(CivContent.DEN_TABLE.get(), 3.2, 2.2, 2.1, "vnutri/salon", "Tajný salón v pivnici");
        inside(CivContent.SECRET_CABINET.get(), 1.8, 1.2, 1.7, "vnutri/skrysa", "Skrýša so skriňou tajomstiev");
        server(srv -> {
            Settlement s = osada(srv);
            House h = stavba(srv, "capital_palace_b").workplace().house();
            List<UUID> ids = List.copyOf(h.workers.keySet());
            h.workers.get(ids.get(1)).bond = new House.Bond(2_400, 1, 1, House.Terms.WAGE);
            h.workers.get(ids.get(4)).bond = new House.Bond(4_100, 3, 0, House.Terms.GROW);
            h.workers.get(ids.get(4)).misery = 62;
            java.util.Random r = new java.util.Random(4);
            for (int i = 0; i < 3; i++) h.offers.add(new House.Offer(UUID.randomUUID(), Names.first(r, true), Names.surname(r, true), true, 22 + i * 6, Look.random(r, true), 1_900 + i * 700, i, CivilizationService.day(srv) + 3));
            long day = CivilizationService.day(srv);
            Secret.Kind[] kinds = {Secret.Kind.DEBT, Secret.Kind.BRIBE, Secret.Kind.RUIN, Secret.Kind.DEAL, Secret.Kind.TILL};
            String[] names = {"Bratia Hlinkovci", "Mestská banka", "Mlyn pri brode", "minecraft:wheat", "Obchodný dom Drozd"};
            Secret.Stage[] stages = {Secret.Stage.PROOF, Secret.Stage.RUMOUR, Secret.Stage.CHECKED, Secret.Stage.CHECKED, Secret.Stage.RUMOUR};
            String account = sk.realms.economy.world.NpcService.city(srv).groups().getFirst().accountId();
            h.secrets.clear();
            for (int i = 0; i < kinds.length; i++) h.secrets.add(new Secret(UUID.randomUUID(), new Secret.Fact("r" + i, kinds[i], account, kinds[i] == Secret.Kind.DEAL ? "Obilný spolok" : names[i], 2_000 + i * 1_700), stages[i], Names.first(r, false) + " " + Names.surname(r, false), day - i, 1 + i % 3, i % 2));
            h.meeting = new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.LEDGER, h.secrets.getFirst().fact, day);
            h.heat = 58;
            h.till = 640;
        });
        command("gamemode creative @a");
        desk("capital_palace_b", CivContent.GUEST_BOOK.get(), Place.DEN);
        tab(CivScreen.Tab.DEN);
        guiShot("p2_vecer", "Kniha paláca: večer, tržba, ceny a zákon");
        tab(CivScreen.Tab.PEOPLE);
        den(0, false);
        guiShot("p2_ludia", "Ľudia domu: miesto, schopnosti a nálada");
        den(4, false);
        guiShot("p2_dlh", "Dlžná zmluva: podmienky, oslobodenie a následky");
        den(-1, true);
        guiShot("p2_prijat", "Prijať do domu: len dospelí");
        tab(CivScreen.Tab.SECRETS);
        guiShot("p2_tajomstva", "Tajomstvá: overiť, predať, vydierať alebo spáliť");
        tab(CivScreen.Tab.CELLAR);
        guiShot("p2_pivnica", "Tajný salón: schôdzka a ponúkané zmluvy");
        server(srv -> osada(srv).admin().letter = new House.Letter(UUID.randomUUID(), Secret.Kind.TILL, 420, CivilizationService.day(srv) + 2, false, ""));
        waitTicks(30);
        tab(CivScreen.Tab.CELLAR);
        guiShot("p2_list", "Vydieračský list");
        close();
        open(hall, Place.HALL);
        tab(CivScreen.Tab.LAW);
        guiShot("p2_zakon", "Zákon mesta: povolené, zdanené, zakázané");
        close();
    }

    private void labScript() {
        BlockPos hall = new BlockPos(0, -60, -30);
        command("tp @a 0.5 -60 -27.5 180 20", "gamemode creative @a", "time set 291000");
        waitTicks(80);
        command("setblock 0 -60 -30 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 64);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            for (Material m : Material.values()) sklad(s, m.item(), 60_000);
            sklad(s, Items.BREAD, 4000);
        });
        command("fill -14 -60 -4 14 -52 28 dirt", "fill -14 -51 -4 14 -51 28 grass_block");
        order("capital_herbary_b", new BlockPos(0, -50, 18), Direction.SOUTH);
        rush("capital_herbary_b", Integer.MAX_VALUE);
        order("capital_infirmary_b", new BlockPos(-32, -60, 4), Direction.EAST);
        rush("capital_infirmary_b", Integer.MAX_VALUE);
        waitTicks(60);
        server(srv -> {
            Settlement s = osada(srv);
            CivilizationService.rescan(srv.overworld(), s);
            var state = CivilizationService.state(srv);
            var ledger = sk.realms.economy.world.EconomyService.state(srv).ledger();
            sk.realms.civilization.world.MoneyService.open(srv, s);
            long day = CivilizationService.day(srv);
            for (var g : sk.realms.economy.world.NpcService.city(srv).groups()) if (!ledger.hasAccount(g.accountId())) ledger.openAccount(g.accountId(), sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), day);
            for (String a : List.of(sk.realms.civilization.core.Purses.treasury(s), sk.realms.economy.world.NpcService.city(srv).groups().getFirst().accountId())) {
                ledger.post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, a, 300_000)), "test", null, 0, 0);
            }
            // Palác treba len ako záznam: jeho dlžníkov ukazuje kniha.
            Site palace = new Site(UUID.randomUUID(), s.id(), "capital_palace_b", new BlockPos(3000, -60, 3000), Direction.SOUTH);
            palace.setState(Site.State.DONE);
            state.sites().add(palace);
            Site herbs = stavba(srv, "capital_herbary_b"), care = stavba(srv, "capital_infirmary_b");
            var lab = herbs.workplace().lab();
            var g = s.admin().ring();
            lab.what = sk.realms.civilization.core.Substance.MIST;
            lab.level = 2;
            lab.vent = false;
            for (int i = 0; i < 4; i++) g.districts[i].dealers = 1 + i % 3;
            g.bulk = 20;
            g.protect = g.smuggle = true;
            for (int i = 1; i <= 10; i++) {
                for (int k = 0; k < 3; k++) lab.put(new sk.realms.civilization.core.Lab.Lot(sk.realms.civilization.core.Substance.values()[k], sk.realms.civilization.core.Substance.Grade.values()[(i + k) % 3], 0, 0, 9));
                lab.herbs = 24;
                lab.heat = 0;
                CivilizationService.runDay(srv.overworld(), s, day + i);
            }
            java.util.Random rng = new java.util.Random(12);
            for (int i = 0; i < 26; i++) clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), 58 - i);
            List<Citizen> people = state.citizensOf(s).stream().filter(House::mayEnter).toList();
            Job[] jobs = {Job.HERBALIST, Job.HERBALIST, Job.HERBALIST, Job.HEALER, Job.HEALER};
            for (int i = 0; i < jobs.length; i++) {
                Citizen c = people.get(people.size() - 1 - i);
                c.setJob(jobs[i]);
                c.setChosen(true);
                c.setSkill(jobs[i], 64 - i * 9);
                c.setWork(jobs[i] == Job.HEALER ? care.id() : herbs.id());
            }
            s.gatherings.clear();
            lab.heat = 45;
            lab.made = 130;
            for (var m : sk.realms.civilization.core.Substance.values()) sklad(s, m.raw(), 38);
            for (int i = 0; i < 6; i++) {
                people.get(i + 2).habit.level = 92 - i * 14;
                people.get(i + 2).habit.what = sk.realms.civilization.core.Substance.values()[i % 3];
                people.get(i + 2).habit.detox = 0;
                people.get(i + 2).sick = 0;
                palace.workplace().house().tabs.put(people.get(i + 9).id(), new House.Debt(60 + i * 145, day - i, i % 3 == 1));
            }
            people.get(2).habit.detox = 2;
            g.anger[1] = 52;
            g.log.clear();
            g.write(day + 4, "ring.cart_lost", 960, "");
            g.write(day + 6, "ring.cured", people.get(9).fullName(), "");
            g.write(day + 9, "ring.reported", "@0", "");
        });
        work(40, 3000);
        command("gamemode spectator @a", "time set 291000");
        look(new Vec3(15, -41, 34), new Vec3(0, -45, 8));
        waitTicks(60);
        shot("svet/bylinkaren", "Bylinkáreň", "world", null, null);
        facing("capital_herbary_b", CivContent.HERB_COUNTER.get(), "vnutri/pult", "Bylinkársky pult: krytie, z ktorého sa dá žiť aj poctivo");
        inside("capital_herbary_b", CivContent.COPPER_KETTLE.get(), "vnutri/dielna", "Dielňa v pivnici");
        inside("capital_herbary_b", CivContent.SPARK_MILL.get(), "vnutri/mlyncek", "Mlynček a stôl s pečaťami");
        inside("capital_herbary_b", CivContent.HIDDEN_BED.get(), "vnutri/zahon", "Skrytá záhrada");
        inside("capital_herbary_b", CivContent.NIGHT_HIVE.get(), "vnutri/ul", "Nočný úľ");
        command("gamemode creative @a");
        desk("capital_herbary_b", CivContent.HERB_COUNTER.get(), Place.LAB);
        tab(CivScreen.Tab.LAB);
        guiShot("p3_dielna", "Kniha dielne: várka, krytie, riedenie, pečať");
        tab(CivScreen.Tab.STREETS);
        guiShot("p3_stvrte", "Štvrte: priekupníci, vplyv a kam ide tovar");
        tab(CivScreen.Tab.RIVALS);
        client("súper", mc -> { if (mc.screen instanceof CivScreen s) s.showRival(1); });
        waitTicks(5);
        guiShot("p3_superi", "Súperi: vplyv, vzťah a čo sa stalo");
        server(srv -> osada(srv).admin().ring().war = new sk.realms.civilization.core.Ring.War(sk.realms.civilization.core.Ring.Rival.KOLAR, CivilizationService.day(srv) - 3, 1, 2, 2));
        waitTicks(30);
        guiShot("p3_vojna", "Vojna gangov");
        tab(CivScreen.Tab.HOLDINGS);
        guiShot("p3_podniky", "Moje podniky: výpalné, vozy, pranie a čierna kasa");
        server(srv -> sk.realms.civilization.world.RingService.devKnock(srv.overworld(), osada(srv), stavba(srv, "capital_herbary_b")));
        waitTicks(30);
        guiShot("p3_razia", "Razia: minúta na rozhodnutie");
        server(srv -> osada(srv).admin().ring().raid = null);
        close();
        desk("capital_infirmary_b", CivContent.MEDICINE_CABINET.get(), Place.REHAB);
        guiShot("p3_odvykacka", "Odvykačka: tri dni na lôžku, odvar aj pre hráča");
        close();
        desk("capital_herbary_b", CivContent.HERB_COUNTER.get(), Place.DEN);
        tab(CivScreen.Tab.DEBTORS);
        guiShot("p3_dlznici", "Dlžníci paláca");
        close();
        open(hall, Place.HALL);
        tab(CivScreen.Tab.LAW);
        guiShot("p3_zakon", "Zákony osady: nevestinec, alkohol, látky");
        close();
    }

    // ---------------------------------------------------------------- viac sídiel (C8)

    /** Stavba v ktoromkoľvek sídle hráča, hneď dokončená. */
    private void raise(int settlement, String plan, BlockPos front, Direction facing) {
        command("tp @a " + front.getX() + " -30 " + front.getZ());
        waitTicks(25);
        order(plan, front, facing);
        server(srv -> {
            var state = CivilizationService.state(srv);
            Settlement s = state.realm(player(srv).getUUID()).get(settlement);
            for (Site x : state.sitesOf(s.id())) if (!x.done()) BuildService.devRush(srv.overworld(), s, x, Integer.MAX_VALUE);
        });
    }

    private void streets(int settlement) {
        server(srv -> {
            Settlement s = CivilizationService.state(srv).realm(player(srv).getUUID()).get(settlement);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.devRush(srv.overworld(), s);
        });
    }

    private void realmScript() {
        BlockPos hall = new BlockPos(0, -60, 0), village = new BlockPos(230, -60, 0), post = new BlockPos(40, -60, 210);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 291000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]", "setblock 3 -60 0 " + WAREHOUSE + "[facing=south]",
                "fill -19 -60 14 -16 -56 14 obsidian", "fill -18 -59 14 -17 -57 14 nether_portal[axis=x]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setName("Kráľov Dvor");
            for (Material m : Material.values()) sklad(s, m.item(), 60_000);
            for (var item : List.of(Items.BREAD, Items.APPLE, Items.CARROT, Items.WHEAT, Items.LEATHER, Items.WHITE_WOOL)) sklad(s, item, 4000);
            java.util.Random rng = new java.util.Random(8);
            for (int i = 0; i < 34; i++) clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), 20 + i);
            sk.realms.civilization.world.MoneyService.open(srv, s);
            sk.realms.economy.world.EconomyService.state(srv).ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, sk.realms.civilization.core.Purses.treasury(s), 80_000)), "test", null, 0, 0);
        });
        open(hall, Place.HALL);
        tab(CivScreen.Tab.REALM);
        client("nové sídlo", mc -> { if (mc.screen instanceof CivScreen s) s.showRealm(true, -1, -1); });
        waitTicks(5);
        guiShot("c8_zalozenie", "Nové sídlo: druh, náklad a čo dokáže");
        server(srv -> {
            String problem = sk.realms.civilization.world.RealmService.outfit(srv, osada(srv), sk.realms.civilization.core.SettlementKind.VILLAGE);
            if (!problem.isEmpty()) errors.add("osadníci: " + problem);
        });
        client("zoznam", mc -> { if (mc.screen instanceof CivScreen s) s.showRealm(false, 0, -1); });
        waitTicks(30);
        guiShot("c8_osadnici", "Osadníci čakajú na novú radnicu");
        close();
        for (BlockPos at : List.of(village, post)) {
            command("tp @a " + at.getX() + " -58 " + (at.getZ() + 5));
            waitTicks(60);
            command("setblock " + at.getX() + " -60 " + at.getZ() + " " + HALL + "[facing=south]", "setblock " + (at.getX() + 3) + " -60 " + at.getZ() + " " + WAREHOUSE + "[facing=south]");
            server(srv -> {
                if (at == post) sk.realms.civilization.world.RealmService.outfit(srv, osada(srv), sk.realms.civilization.core.SettlementKind.TRADE_POST);
                CivilizationService.townHallPlaced(player(srv), at);
                var realm = CivilizationService.state(srv).realm(player(srv).getUUID());
                if (realm.size() != (at == post ? 3 : 2)) errors.add("sídlo nevzniklo, sídiel " + realm.size());
                Settlement s = realm.getLast();
                s.setName(at == post ? "Brod" : "Lipovec");
                for (Material m : Material.values()) sklad(s, m.item(), 9_000);
                sklad(s, Items.BREAD, 900);
            });
        }
        raise(1, "capital_farm_b", new BlockPos(208, -60, -6), Direction.SOUTH);
        raise(1, "capital_house_b", new BlockPos(255, -60, -6), Direction.SOUTH);
        raise(1, "capital_kitchen_b", new BlockPos(232, -60, -8), Direction.SOUTH);
        raise(2, "capital_house_b", new BlockPos(22, -60, 206), Direction.SOUTH);
        raise(2, "capital_market_b", new BlockPos(56, -60, 208), Direction.SOUTH);
        server(srv -> {
            var state = CivilizationService.state(srv);
            var realm = state.realm(player(srv).getUUID());
            long day = CivilizationService.day(srv);
            for (Settlement s : realm) CivilizationService.rescan(srv.overworld(), s);
            for (int i = 1; i <= 3; i++) {
                for (Settlement s : realm) WorkService.second(srv.overworld(), s);
                sk.realms.civilization.world.RealmService.day(srv.overworld(), state, realm, day + i);
            }
            var wheat = new ItemStackTemplate(Items.WHEAT);
            Settlement a = realm.get(0), b = realm.get(1), c = realm.get(2);
            sk.realms.civilization.world.RealmService.send(srv, a, b, new ItemStackTemplate(Items.LEATHER), 192);
            sk.realms.civilization.world.RealmService.send(srv, a, c, new ItemStackTemplate(Items.WHITE_WOOL), 576);
            sk.realms.civilization.world.RealmService.order(srv, a, c, wheat, 256);
            sk.realms.civilization.world.RealmService.order(srv, a, b, new ItemStackTemplate(Items.BREAD), 1024);
            sk.realms.civilization.world.RealmService.day(srv.overworld(), state, realm, day + 4);
            long now = srv.overworld().getGameTime();
            // Vozy sú už kus cesty za bránou.
            for (int i = 0; i < state.hauls().size(); i++) {
                var h = state.hauls().get(i);
                state.hauls().set(i, new sk.realms.civilization.core.Haul(h.id(), h.from(), h.to(), h.item(), h.count(), now - 2500L * (i + 1), now + 5000));
            }
        });
        command("gamemode spectator @a", "time set 291000");
        look(new Vec3(232, -44, 34), new Vec3(231, -57, -4));
        waitTicks(60);
        command("fill 206 -61 8 220 -61 18 farmland[moisture=7]", "fill 206 -60 8 220 -60 18 wheat[age=7]", "fill 242 -61 8 256 -61 18 farmland[moisture=7]", "fill 242 -60 8 256 -60 18 carrots[age=7]");
        streets(1);
        waitTicks(60);
        shot("svet/dedina", "Dedina Lipovec: druhé sídlo", "world", null, null);
        look(new Vec3(38, -45, 236), new Vec3(38, -55, 200));
        waitTicks(60);
        streets(2);
        waitTicks(60);
        shot("svet/zakladna", "Obchodná základňa Brod: tretie sídlo", "world", null, null);
        command("gamemode creative @a");
        open(hall, Place.HALL);
        guiShot("c8_prehlad", "Prehľad so stránkou Sídla");
        tab(CivScreen.Tab.REALM);
        client("dedina", mc -> { if (mc.screen instanceof CivScreen s) s.showRealm(false, 1, -1); });
        waitTicks(5);
        guiShot("c8_sidla", "Sídla: ľudia, voľné miesta, jedlo a pokladnica");
        tab(CivScreen.Tab.HAULS);
        client("tovar", mc -> { if (mc.screen instanceof CivScreen s) s.showRealm(false, 1, 2); });
        waitTicks(5);
        guiShot("c8_vozy", "Vozy medzi sídlami a stále zásobovanie");
        tab(CivScreen.Tab.NETHER);
        guiShot("c8_nether", "Výprava do Netheru: čo treba");
        server(srv -> {
            String problem = sk.realms.civilization.world.RealmService.expedition(srv.overworld(), osada(srv));
            if (!problem.isEmpty()) errors.add("výprava: " + problem);
        });
        waitTicks(30);
        guiShot("c8_vyprava", "Výprava je na ceste");
        server(srv -> sk.realms.civilization.world.RealmService.second(srv.overworld(), osada(srv), osada(srv).outlook().expedition.arrive()));
        waitTicks(30);
        guiShot("c8_nalez", "Nález z Netheru");
        tab(CivScreen.Tab.EVENTS);
        guiShot("c8_kronika", "Kronika: sťahovanie a návrat výpravy");
        close();
        command("tp @a -14.5 -58 24.5 165 5");
        waitTicks(40);
        shot("svet/portal", "Portál na území hlavného sídla", "world", null, null);
    }

    private void hookScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 291000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]", "setblock 3 -60 0 " + WAREHOUSE + "[facing=south]", "fill -46 -62 30 46 -61 62 water", "fill -46 -61 29 46 -61 29 sand");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setName("Kráľov Dvor");
            for (Material m : Material.values()) sklad(s, m.item(), 90_000);
            for (var item : List.of(Items.BREAD, Items.APPLE, Items.CARROT, Items.OAK_PLANKS, Items.CHEST)) sklad(s, item, 300);
            java.util.Random rng = new java.util.Random(9);
            for (int i = 0; i < 34; i++) clovek(srv, i % 2 == 0, Look.random(rng, i % 2 == 0), 20 + i);
            sk.realms.civilization.world.MoneyService.open(srv, s);
            sk.realms.economy.world.EconomyService.state(srv).ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, sk.realms.civilization.core.Purses.treasury(s), 80_000)), "test", null, 0, 0);
            if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) StateScene.found(srv, player(srv).getUUID(), hall, 18);
        });
        raise(0, "capital_church_b", new BlockPos(-26, -60, -16), Direction.SOUTH);
        raise(0, "capital_office_b", new BlockPos(0, -60, -16), Direction.SOUTH);
        raise(0, "capital_academy_b", new BlockPos(28, -60, -16), Direction.SOUTH);
        raise(0, "capital_port_b", new BlockPos(-15, -60, 26), Direction.SOUTH);
        raise(0, "capital_shipyard_b", new BlockPos(14, -60, 26), Direction.SOUTH);
        waitTicks(40);
        server(srv -> {
            Settlement s = osada(srv);
            var state = CivilizationService.state(srv);
            long day = CivilizationService.day(srv);
            // Po stavaní zostane bežná zásoba, inak je sklad plný a dielne stoja.
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), (int) Math.max(0, s.stock().count(new ItemStackTemplate(m.item())) - 64), Stock.Reason.PLAYER, day);
            CivilizationService.rescan(srv.overworld(), s);
            List<Citizen> people = state.citizensOf(s);
            people.get(5).grief = 4;
            int k = 6;
            for (sk.realms.civilization.core.Job j : List.of(sk.realms.civilization.core.Job.FISHER, sk.realms.civilization.core.Job.FISHER, sk.realms.civilization.core.Job.FISHER, sk.realms.civilization.core.Job.SHIPWRIGHT, sk.realms.civilization.core.Job.SHIPWRIGHT, sk.realms.civilization.core.Job.PRIEST,
                    sk.realms.civilization.core.Job.SCHOLAR, sk.realms.civilization.core.Job.CLERK, sk.realms.civilization.core.Job.CLERK))
                if (!WorkService.choose(state, s, people.get(k++), j)) errors.add("práca " + j);
            for (int i = 0; i < 300; i++) WorkService.second(srv.overworld(), s, 1_000, srv.overworld().getGameTime() / 1200 * 1200 + 20L * i);
            for (int i = 1; i <= 2; i++) {
                CivilizationService.runDay(srv.overworld(), s, day + i);
                for (int t = 0; t < 200; t++) WorkService.second(srv.overworld(), s, 1_000, srv.overworld().getGameTime() / 1200 * 1200 + 20L * t);
            }
        });
        command("gamemode spectator @a");
        look(new Vec3(-1, -47, 54), new Vec3(-1, -53, 14));
        waitTicks(40);
        streets(0);
        waitTicks(80);
        shot("svet/pristav", "Prístav a lodenica pri vode", "world", null, null);
        look(new Vec3(1, -44, 14), new Vec3(1, -51, -24));
        waitTicks(60);
        shot("svet/institucie", "Kostol, úrad a fakulta", "world", null, null);
        facing("capital_port_b", sk.realms.civilization.content.CivContent.HARBOR_DESK.get(), "vnutri/pristav", "Prístav: pult");
        facing("capital_shipyard_b", sk.realms.civilization.content.CivContent.SHIP_TABLE.get(), "vnutri/lodenica", "Lodenica: stôl lodiara", 5);
        facing("capital_church_b", sk.realms.civilization.content.CivContent.ALTAR.get(), "vnutri/kostol", "Kostol: oltár", 8);
        facing("capital_academy_b", sk.realms.civilization.content.CivContent.RUNE_LECTERN.get(), "vnutri/fakulta", "Fakulta: runový pult", 4);
        facing("capital_office_b", sk.realms.civilization.content.CivContent.OFFICE_DESK.get(), "vnutri/urad", "Úrad: stôl úradníka");
        command("gamemode creative @a");
        open(hall, Place.HALL);
        tab(CivScreen.Tab.WORK);
        for (Blueprint.Kind k : Blueprint.Kind.values()) if (k.institution()) {
            showWork(k, -1);
            guiShot("c9_" + k.key(), List.of("Prístav: úlovok podľa vody v okolí", "Lodenica", "Kostol: útecha a spokojnosť", "Fakulta: školenie dospelých", "Úrad: vybavovanie a dane").get(k.ordinal() - sk.realms.civilization.build.Blueprint.Kind.PORT.ordinal()));
        }
        tab(CivScreen.Tab.CITIZENS);
        client("práca", mc -> { if (mc.screen instanceof CivScreen s) s.showJobs(); });
        waitTicks(5);
        guiShot("c9_povolania", "Výber práce so všetkými povolaniami");
        tab(CivScreen.Tab.MONEY);
        guiShot("c9_dan", "Daň, ktorú osada odvádza štátu");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.CHURCH, 0);
        guiShot("c9_katalog", "Katalóg s novými stavbami");
        close();
    }

    /** Pohľad na pult spredu, z miesta zákazníka. */
    private void facing(String plan, Block block, String name, String title) { facing(plan, block, name, title, 2.4); }

    private void facing(String plan, Block block, String name, String title, double away) {
        server(srv -> {
            BlockPos at = find(srv, plan, block);
            Direction f = srv.overworld().getBlockState(at).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            Vec3 c = Vec3.atBottomCenterOf(at);
            lookNow(srv, c.add(f.getUnitVec3().scale(away)).add(f.getClockWise().getUnitVec3().scale(-0.7)).add(0, 1.7, 0), c.add(0, 0.8, 0));
        });
        waitTicks(30);
        shot(name, title, "world", null, null);
    }

    private void moneyScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.CAPITAL);
            s.setMigration(MigrationMode.CLOSED);
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        String[] plans = {"capital_town_hall_b", "capital_market_b", "capital_treasury_b", "capital_bakery_b", "capital_sawmill_b", "capital_house_b", "capital_warehouse_b", "capital_large_house_b"};
        BlockPos[] pins = {new BlockPos(0, -60, -10), new BlockPos(20, -60, 4), new BlockPos(-20, -60, 4), new BlockPos(-22, -60, 32), new BlockPos(20, -60, 32), new BlockPos(0, -60, 30), new BlockPos(-22, -60, -22), new BlockPos(24, -60, -22)};
        Direction[] sides = {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.EAST, Direction.WEST, Direction.NORTH, Direction.EAST, Direction.WEST};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            RoadService.connectAll(srv.overworld(), s);
            RoadService.restyle(s, RoadStyle.PAVED);
            RoadService.devRush(srv.overworld(), s);
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), 1_000_000, Stock.Reason.PLAYER, 1);
            sklad(s, Items.OAK_LOG, 700);
            sklad(s, Items.COAL, 200);
            sklad(s, Items.WHEAT, 900);
            sklad(s, Items.BREAD, 900);
            for (int i = 0; i < 22; i++) clovek(srv, i % 2 == 0, Look.random(new java.util.Random(i), i % 2 == 0), 20 + i * 2);
            s.setAutoJobs(true);
            CivilizationService.rescan(srv.overworld(), s);
        });
        work(20, 3000);
        client("bez hlásení", mc -> mc.gui.getChat().clearMessages(false));
        command("gamemode creative @a");
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        tab(CivScreen.Tab.MONEY);
        guiShot("c6_otvorenie", "Radnica, Peniaze: pred otvorením účtu osady");
        close();
        server(srv -> {
            Settlement s = osada(srv);
            var ledger = sk.realms.economy.world.EconomyService.state(srv).ledger();
            String mine = sk.realms.economy.world.EconomyService.account(player(srv)).id();
            ledger.post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, mine, 200_000)), "test", null, 0, 0);
            var firm = sk.realms.economy.world.CompanyService.found(player(srv), "Lipová píla", sk.realms.economy.core.company.CompanyType.WORKSHOP, sk.realms.economy.core.company.LegalForm.values()[0], 20_000, null);
            if (!firm.ok()) errors.add("Firma: " + firm);
            MoneyService.open(srv, s);
            String problem = MoneyService.move(player(srv), s, 30_000);
            if (!problem.isEmpty()) errors.add(problem);
            MoneyService.companies(srv, s).stream().findFirst().ifPresent(c -> stavba(srv, "capital_sawmill_b").workplace().company = c.id());
            var b = s.budget();
            b.deals.put("minecraft:wheat", new Budget.Deal(Budget.Trade.SELL, 300, 0, 0));
            b.deals.put("minecraft:bread", new Budget.Deal(Budget.Trade.BOTH, 500, 0, 0));
            b.deals.put("minecraft:iron_ingot", new Budget.Deal(Budget.Trade.BUY, 24, 0, 0));
            b.sellHomes = true;
            b.setPay(Job.TRADER, 130);
            b.setPay(Job.CARPENTER, 120);
            long day = CivilizationService.day(srv);
            for (int i = 1; i <= 9; i++) {
                for (int k = 0; k < 5; k++) WorkService.second(srv.overworld(), s, 3000, srv.overworld().getGameTime() + i * 24_000L + k * 20);
                CivilizationService.runDay(srv.overworld(), s, day + i);
            }
            s.gatherings.clear();
            int[][] plots = {{-47, 18, -38, 30, 0, 2400}, {-47, 33, -38, 45, 1, 60}, {37, 18, 47, 30, 0, 3000}, {37, 33, 47, 45, 1, 80}};
            for (int[] p : plots) {
                var parcel = new sk.realms.civilization.core.Parcel(UUID.randomUUID(), p[0], p[1], p[2], p[3], p[4] == 1, p[5]);
                String bad = MoneyService.parcelProblem(CivilizationService.state(srv), s, parcel);
                if (!bad.isEmpty()) errors.add("Parcela " + p[0] + ": " + bad);
                b.parcels.add(parcel);
            }
            b.parcels.get(3).holder = UUID.randomUUID();
            b.parcels.get(3).holderName = "Lukáš";
        });
        bodies();
        waitTicks(120);
        client("bez hlásení", mc -> mc.gui.getChat().clearMessages(false));
        desk("capital_treasury_b", CivContent.CITY_TREASURY.get(), Place.TREASURY);
        guiShot("c6_pokladnica", "Pokladnica: zostatok, príjmy a výdavky dňa");
        tab(CivScreen.Tab.WAGES);
        guiShot("c6_mzdy", "Mzdy, nájom, jedlo a podpora v percentách");
        tab(CivScreen.Tab.TRADE);
        client("chlieb", mc -> ((CivScreen) mc.screen).showDeal(menuDeal(mc, "minecraft:bread")));
        waitTicks(5);
        guiShot("c6_obchod", "Obchod s mestom: čo predať, čo dokúpiť a za koľko");
        tab(CivScreen.Tab.CADASTRE);
        guiShot("c6_kataster", "Kataster: voľné a obsadené parcely na mape");
        client("parcela", mc -> ((CivScreen) mc.screen).showParcel(1));
        waitTicks(5);
        guiShot("c6_parcela", "Parcela na prenájom");
        close();
        desk("capital_town_hall_b", CivContent.TOWN_HALL.get(), Place.HALL);
        guiShot("c6_prehlad", "Radnica so záložkou Peniaze");
        tab(CivScreen.Tab.MONEY);
        guiShot("c6_radnica_peniaze", "Peniaze v radnici");
        tab(CivScreen.Tab.CITIZENS);
        show(null, Blueprint.Kind.MARKET, 5);
        guiShot("c6_obyvatel", "Obyvateľ: mzda a úspory");
        tab(CivScreen.Tab.WORK);
        showWork(Blueprint.Kind.SAWMILL, -1);
        guiShot("c6_praca", "Práca: pracovisko patriace firme");
        tab(CivScreen.Tab.EMPLOYER);
        guiShot("c6_vlastnik", "Komu patrí pracovisko");
        tab(CivScreen.Tab.CATALOG);
        show(Focus.CAPITAL, Blueprint.Kind.MARKET, 0);
        guiShot("c6_katalog", "Katalóg s tržnicou a pokladnicou");
        close();
        desk("capital_market_b", CivContent.MARKET_STALL.get(), Place.WORK);
        guiShot("c6_trznica", "Tržnica: obchodníci");
        close();
        desk("capital_house_b", CivContent.HOME_BOOK.get(), Place.HOME);
        guiShot("c6_dom", "Dom a jeho vlastník");
        close();
        command("gamemode spectator @a");
        inside("capital_market_b", CivContent.MARKET_STALL.get(), "trznica", "Tržnica zvnútra");
        inside("capital_treasury_b", CivContent.CITY_TREASURY.get(), "pokladnica", "Pokladnica zvnútra");
        inside("capital_treasury_b", CivContent.CADASTRE_BOOK.get(), "kataster", "Kniha katastra");
        look(new Vec3(5, -53, 16), new Vec3(26, -57, 3));
        waitTicks(60);
        shot("svet/trznica", "Tržnica v Hlavnom meste", "world", null, null);
        look(new Vec3(-5, -52, 17), new Vec3(-26, -55, 3));
        waitTicks(60);
        shot("svet/pokladnica", "Pokladnica v Hlavnom meste", "world", null, null);
        look(new Vec3(2, -22, 60), new Vec3(0, -58, 4));
        waitTicks(80);
        shot("svet/trh_mesto", "Osada s tržnicou, pokladnicou a peniazmi", "world", null, null);
        command("setblock 3 -60 47 " + RealmsCivilization.MODID + ":market_stall[facing=south]");
        look(new Vec3(1.2, -58.3, 52.6), new Vec3(1.2, -59.1, 48));
        waitTicks(40);
        server(srv -> rad(srv, stavba(srv, "capital_market_b").workplace().staff, -1, 48.5, 1.3));
        waitTicks(60);
        shot("svet/obchodnici", "Obchodníci", "world", null, null);
        String[] ids = {"market_stall", "city_treasury", "cadastre_book"}, names = {"Trhový pult", "Mestská pokladňa", "Kniha katastra"};
        for (int i = 0; i < ids.length; i++) {
            int x = 320 + i * 8;
            command("setblock " + x + " -60 0 " + RealmsCivilization.MODID + ":" + ids[i] + "[facing=south]");
            look(new Vec3(x + 1.9, -58, 2.9), new Vec3(x + .5, -59.1, .5));
            waitTicks(25);
            shot("block/" + ids[i], names[i], "world", ids[i], null);
        }
    }

    private static int menuDeal(Minecraft mc, String good) {
        var deals = ((sk.realms.civilization.menu.CivMenu) mc.player.containerMenu).snapshot().money().deals();
        for (int i = 0; i < deals.size(); i++) if (deals.get(i).good().equals(good)) return i;
        return 0;
    }

    // ---------------------------------------------------------------- práca a jedlo (C3)

    private static Zone pozemok(MinecraftServer srv, String plan, ZoneUse use, int x0, int z0, int x1, int z1) {
        Zone z = new Zone(UUID.randomUUID(), use, x0, z0, x1, z1);
        if (use == ZoneUse.PASTURE) z.startGrowing();
        stavba(srv, plan).workplace().zones.add(z);
        return z;
    }

    private static Zone pozemok(MinecraftServer srv, ZoneUse use) {
        return CivilizationService.state(srv).sitesOf(osada(srv).id()).stream().filter(x -> x.kind().workplace()).flatMap(x -> x.workplace().zones.stream()).filter(z -> z.use == use).findFirst().orElseThrow();
    }

    /** Odpracuje naraz veľa sekúnd osady v danom čase dňa. */
    private void work(int seconds, int clock) {
        server(srv -> {
            long now = srv.overworld().getGameTime();
            for (int i = 0; i < seconds; i++) WorkService.second(srv.overworld(), osada(srv), clock, now + i * 20L);
        });
    }

    /** Osada s podnikmi: polia, pastvina, les, kuchyňa, pivovar a krčma, potom ich obrazovky. */
    private void workScript() {
        BlockPos hall = new BlockPos(0, -60, 0);
        command("tp @a 0.5 -60 3.5 180 20", "gamemode creative @a", "time set 3000");
        waitTicks(80);
        command("setblock 0 -60 0 " + HALL + "[facing=south]");
        server(srv -> {
            CivilizationService.found(player(srv), hall, 48);
            Settlement s = osada(srv);
            s.setFocus(Focus.TRADE);
            for (int i = 0; i < 22; i++) CivilizationService.devAddCitizen(srv, s, i, Role.SETTLER);
            for (Material m : Material.values()) sklad(s, m.item(), 20_000);
        });
        String[] plans = {"trade_warehouse_m", "trade_farm_m", "trade_kitchen_m", "trade_tavern_m", "trade_brewery_m", "trade_forester_m", "trade_large_house_a"};
        BlockPos[] pins = {new BlockPos(-16, -60, 6), new BlockPos(30, -60, -12), new BlockPos(-34, -60, -8), new BlockPos(10, -60, -12), new BlockPos(-14, -60, 20), new BlockPos(8, -60, 20), new BlockPos(-36, -60, 22)};
        Direction[] sides = {Direction.EAST, Direction.SOUTH, Direction.SOUTH, Direction.SOUTH, Direction.NORTH, Direction.NORTH, Direction.NORTH};
        for (int i = 0; i < plans.length; i++) {
            order(plans[i], pins[i], sides[i]);
            rush(plans[i], Integer.MAX_VALUE);
        }
        server(srv -> {
            Settlement s = osada(srv);
            // Stavebná zásoba preč, nech sklad vyzerá ako sklad osady.
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), 19_000, Stock.Reason.PLAYER, 1);
            for (Material m : Material.values()) s.stock().take(new ItemStackTemplate(m.item()), 700, Stock.Reason.PLAYER, 1);
            sklad(s, Items.WHEAT, 260);
            sklad(s, Items.POTATO, 90);
            sklad(s, Items.BEEF, 30);
            sklad(s, Items.BREAD, 160);
            sklad(s, CivContent.GRAPES.get(), 60);
            sklad(s, CivContent.BEER.get(), 40);
            pozemok(srv, "trade_farm_m", ZoneUse.WHEAT, 20, -8, 33, 6);
            pozemok(srv, "trade_farm_m", ZoneUse.POTATO, 35, -8, 46, 0);
            pozemok(srv, "trade_farm_m", ZoneUse.GRAPE, 35, 2, 46, 9);
            pozemok(srv, "trade_farm_m", ZoneUse.PASTURE, 18, 9, 32, 20);
            pozemok(srv, "trade_forester_m", ZoneUse.OAK, 18, 24, 32, 46);
            pozemok(srv, "trade_forester_m", ZoneUse.BIRCH, 34, 24, 46, 46);
            CivilizationService.rescan(srv.overworld(), s);
        });
        command("fill 17 -60 8 33 -60 21 minecraft:oak_fence outline", "fill 18 -60 9 32 -60 20 minecraft:air", "setblock 25 -60 14 realms_civilization:feeder",
                "setblock 27 -60 -1 realms_civilization:scarecrow",
                "summon minecraft:cow 21 -60 12", "summon minecraft:cow 23 -60 17", "summon minecraft:cow 28 -60 11", "summon minecraft:sheep 29 -60 16", "summon minecraft:sheep 20 -60 18", "summon minecraft:pig 27 -60 18", "summon minecraft:pig 22 -60 10");
        work(900, 3000);
        server(srv -> {
            for (ZoneUse u : new ZoneUse[]{ZoneUse.OAK, ZoneUse.BIRCH}) {
                Zone z = pozemok(srv, u);
                for (int i = 0; i < z.trees.size(); i++) if (z.trees.get(i).growth >= 0 && i % 5 != 0) z.trees.get(i).growth = z.full(100) - 20;
            }
            pozemok(srv, ZoneUse.POTATO).growth = 14_000;
            pozemok(srv, ZoneUse.GRAPE).growth = 71_000;
            pozemok(srv, ZoneUse.WHEAT).growth = pozemok(srv, ZoneUse.WHEAT).full(115) - 20 * 20;
            Settlement s = osada(srv);
            var rng = new java.util.Random(20261223);
            for (int i = 0; i < 4; i++) CivilizationService.addGuest(srv.overworld(), s, rng, 1);
            s.setMigration(MigrationMode.REGULATED);
        });
        work(60, 3000);
        waitTicks(40);
        command("gamemode spectator @a");
        look(new Vec3(50, -30, -46), new Vec3(4, -60, 6));
        waitTicks(160);
        shot("svet/mesto", "Osada s prácou: sklad, kuchyňa, krčma, statok s poľami, pastvina, les, pivovar a lesovňa", "world", null, null);
        look(new Vec3(17, -53, 9), new Vec3(29, -60, -4));
        waitTicks(200);
        shot("svet/pole", "Pole pšenice: roľníci žnú a hneď sejú, strašiak zrýchli rast o 15 %", "world", null, null);
        look(new Vec3(48, -54, 12), new Vec3(39, -60, 1));
        waitTicks(60);
        shot("svet/vinic", "Vinič a za ním zemiaky", "world", null, null);
        look(new Vec3(15, -55, 22), new Vec3(26, -60, 13));
        waitTicks(60);
        shot("svet/pastvina", "Pastvina: bez kŕmidla sa nehospodári, stádo žerie pšenicu zo skladu", "world", null, null);
        look(new Vec3(12, -45, 50), new Vec3(30, -58, 31));
        waitTicks(160);
        shot("svet/les", "Les: lesníci rúbu len vzrastené stromy a hneď sadia nové", "world", null, null);
        look(new Vec3(16, -53, 4), new Vec3(6, -57, -18));
        waitTicks(100);
        shot("svet/krcma", "Krčma pri hlavnej ceste", "world", null, null);
        inside("trade_kitchen_m", CivContent.STOVE.get(), "kuchyna", "Kuchyňa zvnútra: pec");
        inside("trade_brewery_m", CivContent.BREW_VAT.get(), "pivovar", "Pivovar zvnútra: kvasné sudy");
        look(new Vec3(17, -56, 14), new Vec3(8, -59, 25));
        waitTicks(60);
        shot("svet/lesovna", "Lesovňa s kozou na pílenie", "world", null, null);
        inside("trade_farm_m", CivContent.GRANARY.get(), "statok", "Statok zvnútra: sýpka");

        command("gamemode creative @a");
        desk("trade_farm_m", CivContent.GRANARY.get(), Place.WORK);
        showWork(Blueprint.Kind.FARM, 0);
        guiShot("praca_statok", "Statok: ľudia, polia a pastvina s postupom v %");
        tab(CivScreen.Tab.LAND);
        guiShot("uzemie", "Územie: nové pole sa vyznačí dvoma klikmi do mapy");
        close();
        desk("trade_kitchen_m", CivContent.STOVE.get(), Place.WORK);
        showWork(Blueprint.Kind.KITCHEN, -1);
        guiShot("praca_kuchyna", "Kuchyňa: palivo a hotové jedlo");
        close();
        desk("trade_brewery_m", CivContent.BREW_VAT.get(), Place.WORK);
        showWork(Blueprint.Kind.BREWERY, -1);
        guiShot("praca_pivovar", "Pivovar: výber nápoja a várky v sudoch");
        close();
        desk("trade_forester_m", CivContent.SAWHORSE.get(), Place.WORK);
        showWork(Blueprint.Kind.FORESTER, 0);
        guiShot("praca_les", "Lesovňa: dva lesy, koľko stromov je vzrastených");
        close();
        desk("trade_tavern_m", CivContent.TAP.get(), Place.TAVERN);
        guiShot("krcma", "Krčma: hostia, čo vedia a čo chcú za usadenie");
        close();
        open(hall, Place.HALL);
        guiShot("prehlad", "Radnica: prehľad osady");
        tab(CivScreen.Tab.WORK);
        guiShot("praca", "Radnica: všetky pracoviská a automatické rozdelenie práce");
        tab(CivScreen.Tab.CITIZENS);
        show(null, Blueprint.Kind.FARM, 5);
        guiShot("obyvatelia", "Obyvatelia: práca, zručnosť a hľadanie podľa mena");
        close();

        command("time set 11000", "gamemode spectator @a");
        waitTicks(100);
        inside("trade_tavern_m", CivContent.TAP.get(), "krcma", "Krčma zvnútra: výčap");
        command("time set 3000");
    }

    /** Bloky a predmety C3 zblízka. */
    private void workBlockScript() {
        String[] ids = {"sawhorse", "granary", "stove", "tap", "brew_vat", "feeder", "scarecrow", "grape_vine"};
        String[] names = {"Koza na pílenie", "Sýpka", "Pec", "Výčap", "Kvasný sud", "Kŕmidlo", "Strašiak", "Vinič"};
        command("tp @a 300 -58 6 180 20", "gamemode spectator @a");
        waitTicks(60);
        for (int i = 0; i < ids.length; i++) {
            int x = 300 + i * 8;
            boolean vine = ids[i].equals("grape_vine");
            if (vine) command("setblock " + x + " -61 0 minecraft:farmland[moisture=7]");
            command("setblock " + x + " -60 0 " + RealmsCivilization.MODID + ":" + ids[i] + (vine ? "[age=7]" : ""));
            look(new Vec3(x + 1.9, -58.2, 2.5), new Vec3(x + .5, -59.3, .5));
            waitTicks(25);
            shot("block/" + ids[i], names[i], "world", ids[i], null);
        }
        command("clear @a", "gamemode survival @a");
        for (String id : ids) command("give @a " + RealmsCivilization.MODID + ":" + (id.equals("grape_vine") ? "grapes 16" : id));
        for (String id : new String[]{"beer", "wine", "brandy"}) command("give @a " + RealmsCivilization.MODID + ":" + id + " 4");
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Nové bloky a nápoje v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Bloky a predmety C2 zblízka. */
    private void blockScript() {
        String[] ids = {"drafting_table", "home_book", "storage_shelf", "site_board"};
        String[] names = {"Rysovacia doska", "Kniha domácnosti", "Regál", "Tabuľa stavby"};
        command("tp @a 300 -58 6 180 20", "gamemode spectator @a");
        waitTicks(60);
        for (int i = 0; i < ids.length; i++) {
            int x = 300 + i * 8;
            command("setblock " + x + " -60 0 " + RealmsCivilization.MODID + ":" + ids[i] + (ids[i].equals("storage_shelf") ? "" : "[facing=south]"));
            look(new Vec3(x + 1.7, -58.4, 2.2), new Vec3(x + .5, -59.4, .5));
            waitTicks(25);
            shot("block/" + ids[i], names[i], "world", ids[i], null);
        }
        command("clear @a", "gamemode survival @a", "give @a " + HALL, "give @a " + WAREHOUSE, "give @a " + CivContent.CHRONICLE.getId(), "give @a " + CivContent.BUILDING_PLAN.getId(),
                "give @a realms_civilization:drafting_table", "give @a realms_civilization:storage_shelf 8", "give @a realms_civilization:home_book");
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Predmety modu v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private static BlockPos find(MinecraftServer srv, String plan, Block block) {
        Site x = stavba(srv, plan);
        for (Blueprint.Part p : Blueprint.get(plan).layout(x.facing())) if (p.state().is(block)) return x.origin().offset(p.at());
        throw new IllegalStateException(plan + " nemá " + block);
    }

    /** Pohľad na pult či regál z najvzdialenejšieho voľného miesta v miestnosti. */
    private void inside(String plan, Block block, String name, String title) {
        server(srv -> {
            BlockPos at = find(srv, plan, block);
            Vec3 best = Vec3.atCenterOf(at.above(2)), target = Vec3.atCenterOf(at);
            for (Direction d : Direction.Plane.HORIZONTAL) for (double side : new double[]{0, .25, -.25, .5, -.5, .8, -.8}) {
                Vec3 dir = d.getUnitVec3().add(d.getClockWise().getUnitVec3().scale(side)).normalize();
                Vec3 far = null;
                for (double r = 1; r < 6; r += .25) {
                    Vec3 p = target.add(dir.scale(r)).add(0, 1.35, 0);
                    BlockPos q = BlockPos.containing(p);
                    if (!srv.overworld().getBlockState(q).getCollisionShape(srv.overworld(), q).isEmpty()) {
                        // Hneď pri pulte býva nábytok, za ním je miestnosť; stena siaha až po strop.
                        if (r < 2 && srv.overworld().getBlockState(q.above()).getCollisionShape(srv.overworld(), q.above()).isEmpty()) continue;
                        break;
                    }
                    Vec3 eye = target.add(dir.scale(r - .3)).add(0, 1.35, 0);
                    // Pult musí byť z miesta kamery naozaj vidieť.
                    if (r >= 1.8 && srv.overworld().clip(new net.minecraft.world.level.ClipContext(eye, target.add(0, .3, 0), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player(srv))).getBlockPos().equals(at)) far = eye;
                }
                if (far != null && far.distanceTo(target) > best.distanceTo(target)) best = far;
            }
            Vec3 v = target.subtract(best);
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", best.x, best.y - 1.62, best.z,
                    Math.toDegrees(Math.atan2(-v.x, v.z)), -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
        });
        waitTicks(35);
        shot("vnutri/" + name, title, "world", plan, null);
    }

    private void desk(String plan, Block block, Place place) {
        server(srv -> {
            BlockPos at = find(srv, plan, block);
            player(srv).teleportTo(at.getX() + .5, at.getY() + 1, at.getZ() + .5);
            CivilizationService.openBlock(player(srv), at, place);
        });
        ready();
    }

    /** Otvorenie skutočným kliknutím na blok. */
    private void open(BlockPos pos, Place place) {
        command("tp @a " + (pos.getX() + .5) + " " + pos.getY() + " " + (pos.getZ() + 2.5) + " 180 30");
        waitTicks(10);
        client("otvoriť " + place, mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        ready();
    }

    private void ready() {
        until("obrazovka", mc -> mc.screen instanceof CivScreen s && s.getMenu().snapshot() != null);
        waitTicks(12);
    }

    private void close() { client("zavrieť", mc -> mc.player.closeContainer()); }

    private void tab(CivScreen.Tab tab) {
        client("záložka " + tab, mc -> { if (mc.screen instanceof CivScreen s) s.open(tab); });
        waitTicks(5);
    }

    private void showWork(Blueprint.Kind kind, int zoneRow) {
        client("pracovisko", mc -> { if (mc.screen instanceof CivScreen s) s.showWork(kind, zoneRow); });
        waitTicks(5);
    }

    private void show(Focus focus, Blueprint.Kind kind, int row) {
        client("výber", mc -> { if (mc.screen instanceof CivScreen s) s.show(focus, kind, row); });
        waitTicks(5);
    }


    // ---------------------------------------------------------------- skúšobné hranie

    private volatile BlockPos base = BlockPos.ZERO;
    private volatile BlockPos hallAt, storeAt, deskAt;
    private volatile long sprintStart;
    private volatile boolean planDone;
    private volatile int sitesBefore;
    private volatile String worldFolder = "";
    private volatile UUID farm;

    private static void note(String text) { RealmsCivilization.LOGGER.info("[hranie] {}", text); }

    private static int ground(net.minecraft.world.level.Level level, int x, int z) {
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Postaví hráča dva bloky pred miesto, tvárou k nemu. */
    private void stand(int dx, int dz) {
        server(srv -> {
            int x = base.getX() + dx, z = base.getZ() + dz + 2;
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "tp @a " + (x + .5) + " " + ground(srv.overworld(), x, z) + " " + (z + .5) + " 180 35");
        });
        waitTicks(15);
    }

    /** Hráč vezme predmet z rýchleho pásu a klikne ním na zem; bez predmetu klikne prázdnou rukou. */
    private void use(String item, int dx, int dz) {
        stand(dx, dz);
        client("použiť " + item, mc -> {
            if (planDone && item.endsWith("building_plan")) return;
            if (storeAt != null && item.endsWith(":warehouse")) return;
            if (deskAt != null && item.endsWith(":state_desk")) return;
            var inv = mc.player.getInventory();
            int slot = -1;
            for (int i = 0; i < 9 && slot < 0; i++) if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(inv.getItem(i).getItem()).toString().equals(item)) slot = i;
            if (slot < 0) {
                note("CHYBA: hráč nemá v páse " + item);
                return;
            }
            inv.setSelectedSlot(slot);
            int x = base.getX() + dx, z = base.getZ() + dz;
            BlockPos g = new BlockPos(x, ground(mc.level, x, z) - 1, z);
            var out = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(g).add(0, .5, 0), Direction.UP, g, false));
            note("klik s " + item + " na " + g.toShortString() + " (" + mc.level.getBlockState(g).getBlock().getName().getString() + "): " + out);
        });
        waitTicks(12);
    }

    /** Klik prázdnou rukou na blok. */
    private void click(java.util.function.Supplier<BlockPos> where, String what) {
        server(srv -> {
            BlockPos p = where.get();
            if (p != null) srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "tp @a " + (p.getX() + .5) + " " + ground(srv.overworld(), p.getX(), p.getZ() + 2) + " " + (p.getZ() + 2.5) + " 180 35");
        });
        waitTicks(15);
        client("klik " + what, mc -> {
            BlockPos p = where.get();
            if (p == null) {
                note("CHYBA: " + what + " nestojí, nedá sa otvoriť");
                return;
            }
            var inv = mc.player.getInventory();
            for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) inv.setSelectedSlot(i);
            var out = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.SOUTH, p, false));
            note("klik na " + what + ": " + out);
        });
        waitTicks(25);
    }


    /** Hráč skúša pripnúť plán z ruky na ponúknuté miesta a na prvom dobrom stavbu zadá. */
    private void place(int[][] spots) {
        server(srv -> {
            planDone = false;
            sitesBefore = CivilizationService.state(srv).sites().size();
        });
        for (int[] spot : spots) {
            use("realms_civilization:building_plan", spot[0], spot[1]);
            server(srv -> {
                if (planDone) return;
                ServerPlayer p = player(srv);
                for (int i = 0; i < 9; i++) {
                    BuildOrder o = sk.realms.civilization.content.BuildingPlanItem.order(p.getInventory().getItem(i));
                    if (o != null) note("plán " + o.plan() + " pripnutý na " + spot[0] + "," + spot[1] + ": " + (o.problem().isEmpty() ? "miesto je dobré" : "PROBLÉM " + o.problem()));
                }
            });
            use("realms_civilization:building_plan", spot[0], spot[1]);
            server(srv -> {
                if (planDone) return;
                planDone = CivilizationService.state(srv).sites().size() > sitesBefore;
                note("stavba zadaná: " + planDone);
            });
        }
    }


    private boolean stocked;

    /** Suroviny do batohu a do skladu, tak ako by ich hráč priniesol. */
    private void supply() {
        server(srv -> {
            String[] bag = {"oak_log", "oak_log", "oak_log", "oak_log", "oak_log", "oak_log", "oak_log", "oak_log", "oak_log", "cobblestone", "cobblestone", "cobblestone", "cobblestone", "cobblestone",
                    "cobblestone", "cobblestone", "cobblestone", "clay_ball", "clay_ball", "clay_ball", "clay_ball", "sand", "white_wool", "iron_ingot", "coal", "wheat", "bread"};
            for (int slot = 0; slot < bag.length; slot++)
                srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "item replace entity @a inventory." + slot + " with minecraft:" + bag[slot] + " 64");
        });
        click(() -> storeAt, "sklad");
        act(sk.realms.civilization.net.CivAction.Kind.PUT_ALL, 0, "");
        if (!stocked) guiShot("hranie_05_sklad", "Sklad po vložení celého batohu");
        stocked = true;
        close();
        waitTicks(15);
    }

    /** Vezme v radnici plán stavby. */
    private void takePlan(Blueprint.Kind kind) {
        click(() -> hallAt, "radnica");
        act(sk.realms.civilization.net.CivAction.Kind.TAKE_PLAN, 0, Blueprint.of(Focus.TRADE, kind).id());
        close();
        waitTicks(15);
    }

    private void act(sk.realms.civilization.net.CivAction.Kind kind, int amount, String text) {
        client("akcia " + kind, mc -> {
            if (mc.screen instanceof CivScreen s) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(sk.realms.civilization.net.CivAction.of(s.getMenu().containerId, kind, null, amount, text));
            else note("CHYBA: akcia " + kind + " bez otvorenej obrazovky osady");
        });
        waitTicks(8);
    }

    /** Zrýchli hru o daný počet tickov a počká na koniec; zapíše, koľko ms stál jeden tick servera. */
    private void sprint(int gameTicks, String what) {
        server(srv -> {
            sprintStart = System.nanoTime();
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "tick sprint " + gameTicks);
        });
        waitTicks(10);
        steps.add(mc -> {
            MinecraftServer srv = mc.getSingleplayerServer();
            if (srv.tickRateManager().isSprinting() && stepTicks < 20 * 600) return false;
            note(what + ": " + gameTicks + " tickov, " + String.format(Locale.ROOT, "%.2f", (System.nanoTime() - sprintStart) / 1e6 / gameTicks) + " ms na tick");
            return true;
        });
        waitTicks(20);
    }

    private void report(String when) {
        server(srv -> {
            ServerPlayer p = player(srv);
            CivilizationState state = CivilizationService.state(srv);
            var mine = state.ownedBy(p.getUUID());
            if (mine.isEmpty()) {
                note(when + " | osada: žiadna");
                return;
            }
            Settlement s = mine.get();
            List<Citizen> people = state.citizensOf(s);
            StringBuilder b = new StringBuilder(when).append(" | deň ").append(CivilizationService.day(srv)).append(", ľudia ").append(people.size())
                    .append(", hladní ").append(people.stream().filter(Citizen::hungry).count()).append(", bez domova ").append(people.stream().filter(c -> c.home() == null).count())
                    .append(", nálada ").append((int) people.stream().mapToInt(c -> c.mood).average().orElse(0)).append(", postele ").append(s.beds().size())
                    .append(", sklady ").append(s.warehouses().size()).append(", radnica ").append(s.townHall()).append(", miest v sklade ").append(s.stock().slotsUsed());
            for (Site x : state.sitesOf(s.id())) b.append(" | ").append(x.plan()).append(' ').append(x.state()).append(" krok ").append(x.step()).append(x.done() ? "" : " " + x.status + " čata " + x.crew + " na ceste " + x.walking + " chýba " + x.need);
            b.append(" | sklad:");
            for (Stock.Line l : s.stock().lines()) b.append(' ').append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(l.item().item().value()).getPath()).append('=').append(l.count());
            b.append(" | účet hráča ").append(sk.realms.economy.world.EconomyService.account(p).balance()).append(" €");
            if (s.budget().open) b.append(", pokladnica osady ").append(sk.realms.economy.world.EconomyService.state(srv).ledger().balance(sk.realms.civilization.core.Purses.treasury(s))).append(" €");
            note(b.toString());
            if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) {
                note(when + " | " + PlayState.report(srv, p));
                note(when + " | " + PlayState.diagnose(srv, p));
            }
        });
    }

    /** Krátka skúška: štát založený cez okno v čerstvom svete, daň z príjmu 20 % a štyri dni; čo zaplatí mesto z Economy. */
    private void taxScript() {
        command("gamemode survival @a", "effect give @a minecraft:resistance infinite 255 true", "time set 500");
        server(srv -> base = player(srv).blockPosition());
        command("give @a realms_governance:state_desk");
        waitTicks(15);
        use("realms_governance:state_desk", 2, 0);
        server(srv -> {
            ServerPlayer p = player(srv);
            deskAt = new BlockPos(base.getX() + 2, ground(srv.overworld(), base.getX() + 2, base.getZ()) - 1, base.getZ());
            sk.realms.economy.world.EconomyService.state(srv).ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, sk.realms.economy.world.EconomyService.account(p).id(), 20_000)), "test", null, 0, 0);
        });
        click(() -> deskAt, "štátny stôl");
        client("založiť", mc -> { if (PlayState.open(mc)) PlayState.found(mc, "Daňová ríša"); else note("CHYBA: okno štátu sa neotvorilo"); });
        waitTicks(20);
        client("daň", mc -> { if (PlayState.open(mc)) PlayState.incomeTax(mc, 20); });
        waitTicks(15);
        client("odpoveď", mc -> note("daň z príjmu 20 %: " + PlayState.message(mc)));
        close();
        for (int d = 1; d <= 9; d++) {
            sprint(24000, "deň " + d);
            server(srv -> note(PlayState.report(srv, player(srv)) + " | " + PlayState.diagnose(srv, player(srv))));
        }
        click(() -> deskAt, "štátny stôl");
        client("okno financie", mc -> { if (PlayState.open(mc)) PlayState.send(mc, sk.realms.governance.net.GovNetwork.Action.SWITCH, 2, ""); });
        waitTicks(30);
        shot("gui/dane_financie", "Financie štátu po deviatich dňoch s daňou 20 %", "gui", null, null);
        close();
    }

    /**
     * Prvé hodiny hráča v obyčajnom svete s oboma modmi: všetko cez tie isté kliky a správy ako v hre, nič sa nenastavuje
     * priamo v dátach (okrem predmetov a peňazí, ktoré by si hráč inak zarobil).
     */
    /** Rýchla skúška: na koľkých miestach okolo radnice v obyčajnom svete sa dá zadať dom a statok. */
    private void spotsScript() {
        command("effect give @a minecraft:resistance infinite 255 true", "time set 500", "weather clear 100000");
        waitTicks(100);
        server(srv -> base = player(srv).blockPosition());
        command("give @a realms_civilization:town_hall");
        waitTicks(10);
        use("realms_civilization:town_hall", 0, 0);
        server(srv -> hallAt = CivilizationService.state(srv).ownedBy(player(srv).getUUID()).map(Settlement::hall).orElse(null));
        click(() -> hallAt, "radnica");
        act(sk.realms.civilization.net.CivAction.Kind.FOCUS, Focus.TRADE.ordinal(), "");
        close();
        server(srv -> {
            ServerPlayer p = player(srv);
            for (Blueprint.Kind kind : new Blueprint.Kind[] {Blueprint.Kind.HOUSE, Blueprint.Kind.FARM}) {
                Blueprint plan = Blueprint.of(Focus.TRADE, kind);
                java.util.Map<String, Integer> out = new java.util.TreeMap<>();
                for (int dx = -40; dx <= 40; dx += 8) for (int dz = -40; dz <= 40; dz += 8) {
                    if (Math.abs(dx) < 8 && Math.abs(dz) < 8) continue;
                    int x = hallAt.getX() + dx, z = hallAt.getZ() + dz;
                    BlockPos pin = new BlockPos(x, ground(srv.overworld(), x, z), z);
                    String problem = sk.realms.civilization.build.BuildSite.problem(p, plan, plan.origin(pin, Direction.SOUTH), Direction.SOUTH);
                    out.merge(problem.isEmpty() ? "dobré" : problem, 1, Integer::sum);
                }
                note("miesta pre " + plan.id() + " (" + plan.box(BlockPos.ZERO, Direction.SOUTH) + "): " + out);
            }
        });
    }

    private BlockPos furnAt;

    private void playScript() {
        client("HUD", mc -> mc.options.hideGui = false);
        command("effect give @a minecraft:resistance infinite 255 true", "effect give @a minecraft:saturation infinite 0 true", "time set 500", "weather clear 100000");
        waitTicks(100);
        server(srv -> {
            // Najrovnejšie suché miesto pri mieste zrodu, ako by si ho vybral hráč.
            var level = srv.overworld();
            BlockPos start = player(srv).blockPosition();
            int best = Integer.MAX_VALUE;
            for (int dx = -64; dx <= 64; dx += 8) for (int dz = -64; dz <= 64; dz += 8) {
                int x = start.getX() + dx, z = start.getZ() + dz, y = ground(level, x, z), low = y, high = y;
                if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() || !level.getFluidState(new BlockPos(x, y, z)).isEmpty()) continue;
                // Hráč nestavia na pozemku Centrálnej banky ani tesne pri ňom.
                if (sk.realms.economy.world.CentralBankSite.near(level, new BlockPos(x, y, z), 28)) continue;
                boolean wet = false;
                for (int ox = -16; ox <= 16; ox += 8) for (int oz = -16; oz <= 16; oz += 8) {
                    int h = ground(level, x + ox, z + oz);
                    low = Math.min(low, h);
                    high = Math.max(high, h);
                    wet |= !level.getFluidState(new BlockPos(x + ox, h, z + oz)).isEmpty();
                }
                int score = (high - low) * 10 + (wet ? 40 : 0) + (Math.abs(dx) + Math.abs(dz)) / 16;
                if (score < best) {
                    best = score;
                    base = new BlockPos(x, y, z);
                }
            }
            note("miesto " + base.toShortString() + ", biom " + level.getBiome(base).unwrapKey().map(k -> k.identifier().getPath()).orElse("?") + ", nerovnosť skóre " + best);
        });
        stand(0, 4);
        waitTicks(80);
        shot("hranie/01_svet", "Obyčajný svet, kde hráč začína", "world", null, null);
        sprint(1200, "prázdny svet bez osady");

        // --- osada: radnica a sklad položené rukou
        command("give @a realms_civilization:town_hall", "give @a realms_civilization:warehouse");
        waitTicks(10);
        use("realms_civilization:town_hall", 0, 0);
        use("realms_civilization:warehouse", 3, 0);
        // Na vybranom mieste môže stáť osadník alebo kameň: hráč by klikol vedľa, skript skúsi ďalšie dve miesta.
        for (int[] spot : new int[][] {{-3, 0}, {0, 3}}) {
            server(srv -> storeAt = CivilizationService.state(srv).ownedBy(player(srv).getUUID()).filter(s -> !s.warehouses().isEmpty()).map(s -> s.warehouses().getFirst()).orElse(null));
            use("realms_civilization:warehouse", spot[0], spot[1]);
        }
        server(srv -> {
            var mine = CivilizationService.state(srv).ownedBy(player(srv).getUUID());
            hallAt = mine.map(Settlement::hall).orElse(null);
            storeAt = mine.filter(s -> !s.warehouses().isEmpty()).map(s -> s.warehouses().getFirst()).orElse(null);
            note("po položení: osada " + mine.isPresent() + ", radnica " + hallAt + ", sklad " + storeAt);
            if (hallAt != null) note("blok radnice " + srv.overworld().getBlockState(hallAt) + ", pod ním " + srv.overworld().getBlockState(hallAt.below()) + ", výška servera " + ground(srv.overworld(), hallAt.getX(), hallAt.getZ()));
        });
        stand(1, 5);
        waitTicks(40);
        shot("hranie/02_zalozenie", "Hráč položil radnicu a sklad, prišli zakladatelia", "world", null, null);
        report("založenie");

        // --- radnica: zameranie a plán domu
        click(() -> hallAt, "radnica");
        guiShot("hranie_03_radnica", "Radnica hneď po založení");
        act(sk.realms.civilization.net.CivAction.Kind.FOCUS, Focus.TRADE.ordinal(), "");
        act(sk.realms.civilization.net.CivAction.Kind.TAKE_PLAN, 0, Blueprint.of(Focus.TRADE, Blueprint.Kind.HOUSE).id());
        tab(CivScreen.Tab.CATALOG);
        guiShot("hranie_04_katalog", "Katalóg po výbere zamerania");
        close();
        waitTicks(10);

        supply();
        report("sklad naplnený");

        // --- dom: skúšam miesta, kým plán nepovie, že sa tam dá stavať
        place(new int[][] {{0, -12}, {14, -4}, {-14, -4}, {0, 16}, {20, 14}, {-20, 14}});
        stand(0, -4);
        waitTicks(30);
        shot("hranie/06_parcela", "Zadaná stavba domu v teréne", "world", null, null);
        report("stavba zadaná");
        sprint(3000, "stavba domu, prvé 2,5 minúty");
        stand(0, -4);
        waitTicks(40);
        shot("hranie/07_stavba", "Stavba po 2,5 minúte", "world", null, null);
        report("po 2,5 minúte stavby");
        sprint(9000, "zvyšok prvého dňa");
        stand(0, -4);
        waitTicks(40);
        shot("hranie/08_vecer", "Koniec prvého dňa", "world", null, null);
        report("koniec 1. dňa");
        sprint(12000, "prvá noc");
        sprint(3000, "ráno");
        stand(0, -4);
        waitTicks(40);
        shot("hranie/09_rano", "Ráno druhého dňa", "world", null, null);
        report("ráno 2. dňa");
        click(() -> hallAt, "radnica");
        guiShot("hranie_10_radnica_den2", "Radnica na druhý deň");
        tab(CivScreen.Tab.CITIZENS);
        guiShot("hranie_11_ludia", "Obyvatelia na druhý deň");
        close();

        // --- statok s poľom: druhá stavba a prvá práca
        supply();
        takePlan(Blueprint.Kind.FARM);
        place(new int[][] {{-18, -14}, {18, 12}, {-22, 12}, {24, -16}, {0, 26}, {-30, 0}});
        report("statok zadaný");
        sprint(12000, "stavba statku, pol dňa");
        report("po pol dni stavby statku");

        // --- štát: stôl položený rukou, založenie cez okno
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) {
            waitTicks(15);
            command("give @a realms_governance:state_desk");
            waitTicks(15);
            // Na vybranom mieste môže práve stáť osadník: hráč by klikol vedľa, skript skúsi ďalšie miesta.
            deskAt = null;
            for (int[] spot : new int[][] {{-3, 0}, {-3, 3}, {-3, -3}, {-5, 0}, {4, -6}, {7, -3}, {-3, -9}, {9, 4}}) {
                use("realms_governance:state_desk", spot[0], spot[1]);
                server(srv -> {
                    if (deskAt != null) return;
                    int x = base.getX() + spot[0], z = base.getZ() + spot[1];
                    for (int y = ground(srv.overworld(), x, z); y > ground(srv.overworld(), x, z) - 4; y--) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(srv.overworld().getBlockState(p).getBlock()).toString().equals("realms_governance:state_desk")) deskAt = p;
                    }
                    if (deskAt == null) note("štátny stôl sa na " + x + ", " + z + " nepoložil, stojí tam: " + srv.overworld().getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(new BlockPos(x, ground(srv.overworld(), x, z), z)).inflate(1), e -> true).stream().map(e -> e.getType().toShortString()).toList());
                    else note("štátny stôl na " + deskAt.toShortString());
                });
            }
            click(() -> deskAt, "štátny stôl");
            shot("gui/hranie_12_stat_zalozenie", "Štátny stôl: založenie štátu", "gui", null, null);
            client("založiť bez peňazí", mc -> PlayState.found(mc, "Skúšobná ríša"));
            waitTicks(15);
            client("odpoveď", mc -> note("založenie štátu s účtom nového hráča: " + PlayState.message(mc)));
            server(srv -> {
                ServerPlayer p = player(srv);
                long has = sk.realms.economy.world.EconomyService.account(p).balance();
                note("nový hráč má na účte " + has + " €, vklad štátu stojí " + sk.realms.governance.config.GovernanceConfig.foundingDeposit() + " €");
                if (sk.realms.governance.world.GovService.realm(srv).ofHead(p.getUUID()) == null)
                    sk.realms.economy.world.EconomyService.state(srv).ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, sk.realms.economy.world.EconomyService.account(p).id(), 20_000)), "test", null, 0, 0);
            });
            // Peniaze idú do pokladnice osady; hráčovi na účte vklad chýba a štát zaplatí osada.
            close();
            click(() -> hallAt, "radnica");
            act(sk.realms.civilization.net.CivAction.Kind.OPEN_MONEY, 0, "");
            act(sk.realms.civilization.net.CivAction.Kind.DEPOSIT, 20_000, "");
            close();
            click(() -> deskAt, "štátny stôl");
            shot("gui/hranie_12b_stat_z_osady", "Založenie štátu: vklad zaplatí pokladnica osady", "gui", null, null);
            client("založiť", mc -> {
                if (PlayState.open(mc)) PlayState.found(mc, "Skúšobná ríša");
                else note("CHYBA: okno štátu sa neotvorilo");
            });
            waitTicks(20);
            client("odpoveď", mc -> note("založenie štátu z pokladnice osady: " + PlayState.message(mc)));
            server(srv -> RealmsCivilization.LOGGER.info("[review] po založení: účet hráča {} €", sk.realms.economy.world.EconomyService.account(player(srv)).balance()));
            shot("gui/hranie_13_stat", "Štát hneď po založení", "gui", null, null);
            client("daň", mc -> { if (PlayState.open(mc)) PlayState.incomeTax(mc, 20); });
            waitTicks(15);
            client("odpoveď", mc -> note("daň z príjmu 20 %: " + PlayState.message(mc)));
            for (int w = 1; w <= 6; w++) {
                int window = w;
                client("okno " + w, mc -> { if (PlayState.open(mc)) PlayState.send(mc, sk.realms.governance.net.GovNetwork.Action.SWITCH, window, ""); });
                waitTicks(30);
                shot("gui/hranie_14_okno" + w, "Okno štátu " + w + " na druhý deň hry", "gui", null, null);
            }
            close();
            report("štát založený");
        }

        // --- peniaze osady a ďalšie dni bez zásahu
        click(() -> hallAt, "radnica");
        act(sk.realms.civilization.net.CivAction.Kind.OPEN_MONEY, 0, "");
        act(sk.realms.civilization.net.CivAction.Kind.DEPOSIT, 5000, "");
        tab(CivScreen.Tab.MONEY);
        guiShot("hranie_15_peniaze", "Peniaze osady po otvorení účtu");
        close();
        sprint(24000, "deň 3");
        report("ráno 3. dňa");
        server(srv -> {
            for (Site x : CivilizationService.state(srv).sites()) if (x.kind() == Blueprint.Kind.FARM) farm = x.id();
        });
        click(() -> hallAt, "radnica");
        client("pole", mc -> {
            if (mc.screen instanceof CivScreen sc && farm != null) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(sk.realms.civilization.net.CivAction.of(sc.getMenu().containerId,
                    sk.realms.civilization.net.CivAction.Kind.ZONE_ADD, farm, 0, "0 " + (base.getX() + 12) + " " + (base.getZ() + 8) + " " + (base.getX() + 23) + " " + (base.getZ() + 19)));
        });
        waitTicks(15);
        tab(CivScreen.Tab.WORK);
        guiShot("hranie_11b_praca", "Práca po zadaní statku a poľa");
        close();
        server(srv -> {
            for (Site x : CivilizationService.state(srv).sites()) if (x.kind() == Blueprint.Kind.FARM) note("statok " + x.state() + ", polia " + x.workplace().zones.size());
        });
        waitTicks(15);

        for (int d = 4; d <= 8; d++) {
            sprint(24000, "deň " + d);
            report("ráno " + d + ". dňa");
        }
        click(() -> hallAt, "radnica");
        tab(CivScreen.Tab.WORK);
        guiShot("hranie_16b_praca_den8", "Práca po týždni");
        close();
        waitTicks(10);
        stand(0, -4);
        waitTicks(60);
        shot("hranie/16_den8", "Osada po týždni bez zásahu hráča", "world", null, null);
        click(() -> hallAt, "radnica");
        guiShot("hranie_17_radnica_den8", "Radnica po týždni");
        tab(CivScreen.Tab.CITIZENS);
        guiShot("hranie_18_ludia_den8", "Obyvatelia po týždni");
        tab(CivScreen.Tab.MONEY);
        guiShot("hranie_19_peniaze_den8", "Peniaze osady po týždni, s daňou štátu");
        close();
        // Zariadenie hotovej stavby: hráč klikne na truhlicu alebo sud a čaká sklad osady.
        server(srv -> {
            furnAt = null;
            CivilizationState st = CivilizationService.state(srv);
            for (Site x : st.sites()) {
                if (!x.done() || x.kind() == null || x.box() == null || furnAt != null) continue;
                for (BlockPos p : BlockPos.betweenClosed(x.box().minX(), x.box().minY(), x.box().minZ(), x.box().maxX(), x.box().maxY(), x.box().maxZ())) {
                    if (sk.realms.civilization.world.Furnishings.of(srv.overworld().getBlockState(p), x.kind()) == sk.realms.civilization.world.Furnishings.Use.STORE) {
                        furnAt = p.immutable();
                        note("zariadenie: " + srv.overworld().getBlockState(p).getBlock().getName().getString() + " v stavbe " + x.plan() + " na " + furnAt.toShortString());
                        break;
                    }
                }
            }
            if (furnAt == null) note("zariadenie: v hotových stavbách nie je truhlica ani sud");
        });
        server(srv -> {
            if (furnAt != null) srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "tp @a " + (furnAt.getX() + .5) + " " + (furnAt.getY() + 1) + " " + (furnAt.getZ() + .5) + " 180 80");
        });
        waitTicks(15);
        client("klik na zariadenie", mc -> {
            if (furnAt == null) return;
            var inv = mc.player.getInventory();
            for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) inv.setSelectedSlot(i);
            var out = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(furnAt).add(0, .5, 0), Direction.UP, furnAt, false));
            note("klik na zariadenie: " + out);
        });
        waitTicks(20);
        server(srv -> {
            if (furnAt == null || srv.getPlayerList().getPlayers().isEmpty()) return;
            var sp = srv.getPlayerList().getPlayers().get(0);
            CivilizationState st = CivilizationService.state(srv);
            var at = st.at(furnAt);
            note("zariadenie na serveri: okno " + sp.containerMenu.getClass().getSimpleName() + ", ruka " + sp.getMainHandItem() + ", podrep " + sp.isShiftKeyDown() + ", sídlo " + at.isPresent()
                    + ", vlastník " + (at.isPresent() && at.get().owner().equals(sp.getUUID())) + ", vzdialenosť " + Math.round(Math.sqrt(sp.distanceToSqr(Vec3.atCenterOf(furnAt))) * 10) / 10.0);
        });
        client("čo sa otvorilo", mc -> note("po kliku na truhlicu je otvorené: " + (mc.screen == null ? "nič" : mc.screen.getClass().getSimpleName())));
        guiShot("hranie_20_truhlica", "Truhlica v hotovej stavbe otvorí sklad osady");
        close();
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) {
            click(() -> deskAt, "štátny stôl");
            shot("gui/hranie_20_stat_den8", "Štát po týždni", "gui", null, null);
            client("okno financie", mc -> { if (PlayState.open(mc)) PlayState.send(mc, sk.realms.governance.net.GovNetwork.Action.SWITCH, 2, ""); });
            waitTicks(30);
            shot("gui/hranie_21_financie_den8", "Financie štátu po týždni", "gui", null, null);
            close();
        }
        client("HUD", mc -> mc.options.hideGui = true);
        command("gamemode spectator @a");
        server(srv -> lookNow(srv, new Vec3(base.getX() + 0.5, base.getY() + 26, base.getZ() + 34), new Vec3(base.getX() + 0.5, base.getY(), base.getZ() - 4)));
        waitTicks(80);
        shot("hranie/22_zhora", "Osada po týždni zhora", "world", null, null);

        // --- hráč hru uloží, odíde do menu a svet otvorí znova: všetko musí ostať, ako bolo
        command("gamemode survival @a");
        report("pred odchodom zo sveta");
        client("odísť", mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
        steps.add(mc -> mc.level == null && mc.getSingleplayerServer() == null && mc.screen != null && stepTicks > 40 || stepTicks > 20 * 120);
        client("otvoriť znova", mc -> mc.createWorldOpenFlows().openWorld(worldFolder, () -> note("CHYBA: otvorenie sveta zrušené")));
        steps.add(mc -> {
            if (mc.player != null && mc.level != null && mc.screen == null) return true;
            if (stepTicks > 20 * 120) {
                note("CHYBA: svet sa po uložení neotvoril, obrazovka " + (mc.screen == null ? "žiadna" : mc.screen.getClass().getSimpleName() + " " + mc.screen.getTitle().getString()));
                return true;
            }
            return false;
        });
        waitTicks(100);
        report("po návrate do sveta");
        stand(0, -4);
        waitTicks(60);
        client("HUD", mc -> mc.options.hideGui = false);
        shot("hranie/23_po_nacitani", "Osada po uložení a novom otvorení sveta", "world", null, null);
        click(() -> hallAt, "radnica");
        guiShot("hranie_24_radnica_po_nacitani", "Radnica po novom otvorení sveta");
        close();
        if (net.neoforged.fml.ModList.get().isLoaded("realms_governance")) {
            waitTicks(15);
            click(() -> deskAt, "štátny stôl");
            shot("gui/hranie_25_stat_po_nacitani", "Štát po novom otvorení sveta", "gui", null, null);
            close();
        }
    }

    // ---------------------------------------------------------------- kroky

    private interface Step {
        boolean run(Minecraft mc);
    }

    private void until(String name, Predicate<Minecraft> condition) {
        steps.add(mc -> {
            if (condition.test(mc)) return true;
            if (stepTicks > TIMEOUT_TICKS) throw new IllegalStateException("Časový limit: " + name);
            return false;
        });
    }

    private void client(String name, Consumer<Minecraft> action) {
        steps.add(mc -> {
            action.accept(mc);
            return true;
        });
    }

    private void waitTicks(int n) {
        steps.add(mc -> stepTicks >= n);
    }

    private void server(Consumer<MinecraftServer> action) {
        client("server", mc -> {
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> action.accept(server));
        });
        waitTicks(5);
    }

    private void command(String... commands) {
        server(server -> {
            for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
        });
    }

    private void guiShot(String state, String title) {
        shot("gui/" + state, title, "gui", state, meta -> meta.addProperty("state", state));
    }

    private void finish() {
        steps.add(mc -> {
            if (pendingWrites > 0 && stepTicks < 200) return false;
            writeIndex(null);
            mc.stop();
            return true;
        });
    }

    private void shot(String name, String title, String kind, String subject, Consumer<JsonObject> extra) {
        waitTicks(3);
        client("snímka " + name, mc -> {
            String file = name.replace('/', '_') + ".png";
            JsonObject meta = new JsonObject();
            meta.addProperty("name", name);
            meta.addProperty("file", file);
            meta.addProperty("title", title);
            meta.addProperty("kind", kind);
            if (subject != null) meta.addProperty("subject", subject);
            meta.addProperty("gui_scale", mc.getWindow().getGuiScale());
            var cam = mc.gameRenderer.getMainCamera();
            RealmsCivilization.LOGGER.info("[review] {} kamera {} {} hráč {} {}", name, cam.position(), cam.entity(), mc.player.position(), mc.gameMode.getPlayerMode());
            Screen screen = mc.screen;
            if (screen instanceof AbstractContainerScreen<?> acs) {
                JsonObject box = new JsonObject();
                box.addProperty("x", acs.getGuiLeft());
                box.addProperty("y", acs.getGuiTop());
                box.addProperty("w", acs.getXSize());
                box.addProperty("h", acs.getYSize());
                meta.add("gui", box);
                JsonArray widgets = new JsonArray();
                for (var child : screen.children()) {
                    if (child instanceof AbstractWidget w && w.visible) {
                        JsonObject o = new JsonObject();
                        o.addProperty("text", w.getMessage().getString());
                        o.addProperty("active", w.active);
                        widgets.add(o);
                    }
                }
                meta.add("widgets", widgets);
            }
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
        waitTicks(5);
    }

    private void writeIndex(String failure) {
        JsonObject root = new JsonObject();
        root.addProperty("mod", RealmsCivilization.MODID);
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
            RealmsCivilization.LOGGER.error("[review] Nepodarilo sa zapísať captures.json", e);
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
            RealmsCivilization.LOGGER.error("[review] Snímanie zlyhalo", e);
            steps.clear();
            writeIndex(e.toString());
            mc.stop();
        }
    }
}

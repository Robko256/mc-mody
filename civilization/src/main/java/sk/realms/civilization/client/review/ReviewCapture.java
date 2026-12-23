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
import sk.realms.civilization.client.CivScreen;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CivilizationService;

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
                LevelSettings settings = new LevelSettings("review", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(20261221L, false, false), WorldPresets::createFlatWorldDimensions, mc.screen);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        until("hráč vo svete", mc -> mc.player != null && mc.level != null && mc.screen == null);
        command("time set 6000", "weather clear 100000", "difficulty peaceful", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule spawn_mobs false");
        waitTicks(60);

        client("skryť HUD", mc -> mc.options.hideGui = true);
        // REVIEW_SCENE=stavby len katalóg, REVIEW_SCENE=osada len osada a bloky, inak všetko.
        String scene = scene();
        if (!scene.equals("osada")) catalogScript();
        if (!scene.equals("stavby")) {
            settlementScript();
            blockScript();
        }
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

    /** Všetkých 30 stavieb zvonka; z týchto snímok sú aj obrázky v katalógu (tools/art/civ/katalog.py). */
    private void catalogScript() {
        command("gamemode spectator @a");
        int i = 0;
        for (Blueprint plan : Blueprint.all()) {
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
        }
    }

    /** Kamera šikmo spredu tak, aby bola celá stavba v zábere. */
    private void aim(Blueprint plan, BlockPos origin, Direction facing, double sideways, double pitch) {
        BoundingBox b = plan.box(origin, facing);
        double h = b.maxY() - origin.getY() + 1, r = Math.max(Math.sqrt(plan.width() * plan.width() + plan.depth() * plan.depth()) * .43, h * .62);
        Vec3 mid = new Vec3((b.minX() + b.maxX() + 1) / 2.0, origin.getY() + h * .45, (b.minZ() + b.maxZ() + 1) / 2.0);
        Vec3 dir = facing.getUnitVec3().add(facing.getClockWise().getUnitVec3().scale(-sideways)).normalize();
        double d = 1.05 * r + 9, p = Math.toRadians(pitch);
        look(mid.add(dir.scale(d * Math.cos(p))).add(0, d * Math.sin(p), 0), mid);
    }

    private void look(Vec3 eye, Vec3 at) {
        Vec3 v = at.subtract(eye);
        command(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Math.atan2(-v.x, v.z)), -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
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
            Blueprint b = Blueprint.get("trade_house");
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
            Blueprint b = Blueprint.get("trade_house");
            player(srv).getInventory().getItem(0).set(CivContent.BUILD_ORDER.get(), new BuildOrder(b.id(), java.util.Optional.of(new BlockPos(1, -60, 2)), Direction.WEST,
                    BuildSite.problem(player(srv), b, b.origin(new BlockPos(1, -60, 2), Direction.WEST), Direction.WEST)));
        });
        waitTicks(30);
        shot("svet/nahlad_zle", "Zlé miesto: červený pozemok a dôvod (stojí tam sklad)", "world", null, null);
        server(srv -> player(srv).getInventory().clearContent());

        // Prvý dom: chýba časť surovín, potom ho dostavia skutoční stavitelia.
        order("trade_house", new BlockPos(14, -60, 2), Direction.WEST);
        server(srv -> {
            Settlement s = osada(srv);
            sklad(s, Items.OAK_LOG, 90);
            sklad(s, Items.COBBLESTONE, 420);
            sklad(s, Items.BREAD, 84);
            sklad(s, Items.COOKED_BEEF, 32);
            sklad(s, Items.CLAY_BALL, 120);
        });
        rush("trade_house", Integer.MAX_VALUE - 1);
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
        rush("trade_house", Integer.MAX_VALUE);

        // Ostatné stavby námestia.
        order("trade_builder", new BlockPos(-2, -60, 16), Direction.NORTH);
        rush("trade_builder", Integer.MAX_VALUE);
        order("trade_warehouse", new BlockPos(-14, -60, 6), Direction.EAST);
        rush("trade_warehouse", Integer.MAX_VALUE);
        order("trade_town_hall", new BlockPos(0, -60, -10), Direction.SOUTH);
        server(srv -> { for (Material m : Material.values()) sklad(osada(srv), m.item(), 1200); });
        rush("trade_town_hall", Integer.MAX_VALUE);
        order("trade_large_house", new BlockPos(14, -60, 20), Direction.WEST);
        rush("trade_large_house", 900);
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
        rush("trade_large_house", Integer.MAX_VALUE);
        look(new Vec3(3, -52, 34), new Vec3(21, -57, 21));
        waitTicks(60);
        shot("svet/svah", "Rodinný dom vo svahu: pozemok sa zrezal a dosypal", "world", null, null);
        inside("trade_warehouse", CivContent.STORAGE_SHELF.get(), "sklad", "Sklad zvnútra: regály ukazujú, čo v ňom naozaj je");
        inside("trade_builder", CivContent.DRAFTING_TABLE.get(), "urad", "Stavebný úrad: rysovacia doska");
        inside("trade_house", CivContent.HOME_BOOK.get(), "dom", "Dom zvnútra: kniha domácnosti");
        inside("trade_town_hall", CivContent.TOWN_HALL.get(), "radnica", "Radnica zvnútra");

        // Obrazovky v hotovom meste.
        command("gamemode creative @a");
        desk("trade_town_hall", CivContent.TOWN_HALL.get(), Place.HALL);
        guiShot("prehlad", "Radnica: prehľad mesta");
        tab(CivScreen.Tab.CITIZENS);
        guiShot("obyvatelia", "Obyvatelia: kto kde býva a čo robí");
        tab(CivScreen.Tab.STORE);
        guiShot("zasoby", "Radnica: zásoby a pohyby skladu");
        tab(CivScreen.Tab.OVERVIEW);
        close();
        desk("trade_builder", CivContent.DRAFTING_TABLE.get(), Place.BUILDER);
        guiShot("stavby", "Rysovacia doska: zoznam stavieb");
        close();
        desk("trade_warehouse", CivContent.WAREHOUSE.get(), Place.STORE);
        show(null, Blueprint.Kind.HOUSE, 0);
        guiShot("sklad", "Sklad: výber a vloženie, inventár hráča dole");
        tab(CivScreen.Tab.MOVES);
        guiShot("pohyby", "Sklad: záznam pohybov");
        close();
        desk("trade_house", CivContent.HOME_BOOK.get(), Place.HOME);
        guiShot("domacnost", "Kniha domácnosti: kto v dome býva");
        close();

        command("time set 13800", "gamemode spectator @a");
        look(new Vec3(9, -50, 26), new Vec3(-3, -56, -6));
        waitTicks(200);
        shot("svet/noc", "Noc v meste", "world", null, null);
        command("time set 6000");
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
            for (Direction d : Direction.Plane.HORIZONTAL) for (double side : new double[]{0, .5, -.5}) {
                Vec3 dir = d.getUnitVec3().add(d.getClockWise().getUnitVec3().scale(side)).normalize();
                Vec3 far = null;
                for (double r = 1; r < 6; r += .25) {
                    Vec3 p = target.add(dir.scale(r)).add(0, .9, 0);
                    BlockPos q = BlockPos.containing(p);
                    if (!srv.overworld().getBlockState(q).getCollisionShape(srv.overworld(), q).isEmpty()) break;
                    far = target.add(dir.scale(r - .3)).add(0, .9, 0);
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

    private void show(Focus focus, Blueprint.Kind kind, int row) {
        client("výber", mc -> { if (mc.screen instanceof CivScreen s) s.show(focus, kind, row); });
        waitTicks(5);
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

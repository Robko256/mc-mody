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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.client.TownHallScreen;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.WarehouseBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;

/**
 * Automatické snímky z reálneho klienta pre vizuálny artefakt míľnika C1 (len vývoj, vlastnosť
 * {@code realms.review.capture}). Plochý svet: bloky z 5 strán, predmety, založená osada cez deň a v noci,
 * všetky vzhľady obyvateľov a obrazovka radnice v stavoch vyvolaných skutočnými tlačidlami.
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.capture";
    private static final int TIMEOUT_TICKS = 20 * 240;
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

        // Bloky: každý zo 4 strán a šikmo zhora (radnica má zástavu nad blokom → väčšia vzdialenosť).
        String[] blocks = {HALL, WAREHOUSE};
        command("tp @a 204 -58 6 180 20");
        waitTicks(60);
        for (int i = 0; i < blocks.length; i++) {
            String id = blocks[i];
            int x = 200 + i * 8;
            command("fill " + (x - 3) + " -60 -4 " + (x + 3) + " -55 4 minecraft:air", "setblock " + x + " -60 0 " + id + "[facing=south]");
            client("skryť HUD", mc -> mc.options.hideGui = true);
            double d = i == 0 ? 2.9 : 2.3;
            float pitch = i == 0 ? 18 : 25;
            String path = id.substring(id.indexOf(':') + 1);
            view(path, "south", "Pohľad spredu (juh)", x + 0.5, -60 + 0.6 * d, 0.5 + d, 180, pitch, id);
            view(path, "east", "Pohľad z východu", x + 0.5 + d, -60 + 0.6 * d, 0.5, 90, pitch, id);
            view(path, "north", "Pohľad zozadu (sever)", x + 0.5, -60 + 0.6 * d, 0.5 - d, 0, pitch, id);
            view(path, "west", "Pohľad zo západu", x + 0.5 - d, -60 + 0.6 * d, 0.5, -90, pitch, id);
            view(path, "top", "Šikmo zhora", x + 0.5 + d * 0.8, -60 + d * 1.1, 0.5 + d * 0.8, 135, 42, id);
        }
        client("zobraziť HUD", mc -> mc.options.hideGui = false);

        // Predmety v inventári.
        command("clear @a", "gamemode survival @a", "give @a " + HALL + " 1", "give @a " + WAREHOUSE + " 4", "give @a " + CivContent.CHRONICLE.getId() + " 1");
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Predmety modu v inventári (radnica, sklad, kronika)", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        command("clear @a");

        settlementScript();
        finish();
    }

    /** Osada: založenie, prvý deň, problémy v radnici, doplnenie postelí a jedla, noc, všetky vzhľady. */
    private void settlementScript() {
        // Pozemok: tráva, chodník, dva malé „domy“ len z postelí a lampy, aby bolo vidno bývanie.
        command("tp @a 0.5 -60 2.5 180 20");
        waitTicks(60);
        command("fill -14 -61 -14 14 -61 14 minecraft:grass_block", "fill -14 -60 -14 14 -50 14 minecraft:air",
                "fill -1 -61 -12 1 -61 12 minecraft:dirt_path", "fill -12 -61 -1 12 -61 1 minecraft:dirt_path",
                "setblock 0 -60 -2 " + HALL + "[facing=south]",
                "setblock 4 -60 -3 " + WAREHOUSE + "[facing=south]",
                "setblock -4 -60 -3 minecraft:lantern", "setblock 3 -60 3 minecraft:oak_fence", "setblock 3 -59 3 minecraft:lantern");
        command("tp @a 0.5 -60 2.5 180 20", "gamemode creative @a");
        waitTicks(20);
        server(srv -> CivilizationService.found(srv.getPlayerList().getPlayers().getFirst(), new BlockPos(0, -60, -2), 48));
        command("tick freeze");
        server(srv -> placeCitizens(srv, new double[][]{{-1.2, -60, 1.0, 20}, {1.6, -60, 0.8, -20}}));
        waitTicks(20);
        shot("world/founded", "Založenie osady: radnica, sklad a dvaja zakladatelia; správa v chate", "world", "realms_civilization:settlement", null);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        command("tp @a 0.5 -59.2 3.6 180 8");
        waitTicks(20);
        shot("world/founders", "Zakladajúci pár zblízka", "world", "realms_civilization:citizen", null);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);

        // Radnica: prvý stav – nikto nemá posteľ, sklad je prázdny.
        command("tp @a 0.5 -60 0.5 180 30");
        openHall();
        guiShot("overview_start", "Prehľad hneď po založení: bez postelí a jedla, riešenia v zozname problémov");
        tab(TownHallScreen.Tab.CITIZENS);
        guiShot("citizens_start", "Obyvatelia: zakladatelia bez postele");
        tab(TownHallScreen.Tab.STOCK);
        guiShot("stock_empty", "Sklad: prázdny");
        client("zavrieť", mc -> mc.setScreen(null));

        // Hráč položí postele a naplní sklad.
        command("setblock -6 -60 4 minecraft:red_bed[facing=north,part=foot]", "setblock -6 -60 3 minecraft:red_bed[facing=north,part=head]",
                "setblock -8 -60 4 minecraft:blue_bed[facing=north,part=foot]", "setblock -8 -60 3 minecraft:blue_bed[facing=north,part=head]",
                "setblock 6 -60 4 minecraft:green_bed[facing=north,part=foot]", "setblock 6 -60 3 minecraft:green_bed[facing=north,part=head]",
                "setblock 8 -60 4 minecraft:yellow_bed[facing=north,part=foot]", "setblock 8 -60 3 minecraft:yellow_bed[facing=north,part=head]");
        server(srv -> {
            ServerLevel level = srv.overworld();
            if (level.getBlockEntity(new BlockPos(4, -60, -3)) instanceof WarehouseBlockEntity wh) {
                wh.setItem(0, new ItemStack(Items.BREAD, 64));
                wh.setItem(1, new ItemStack(Items.BREAD, 20));
                wh.setItem(2, new ItemStack(Items.COOKED_BEEF, 32));
                wh.setItem(3, new ItemStack(Items.CARROT, 48));
                wh.setItem(4, new ItemStack(Items.OAK_LOG, 64));
                wh.setItem(5, new ItemStack(Items.OAK_PLANKS, 64));
                wh.setItem(6, new ItemStack(Items.OAK_PLANKS, 64));
                wh.setItem(7, new ItemStack(Items.COBBLESTONE, 64));
                wh.setItem(8, new ItemStack(Items.IRON_INGOT, 12));
                wh.setItem(9, new ItemStack(Items.WHITE_WOOL, 9));
                wh.setItem(10, new ItemStack(Items.TORCH, 40));
            }
            Settlement s = CivilizationService.state(srv).ownedBy(srv.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            CivilizationService.rescan(level, s);
        });
        openHall();
        guiShot("overview_ready", "Po položení 4 postelí a naplnení skladu: nový obyvateľ príde ďalší deň");
        tab(TownHallScreen.Tab.STOCK);
        guiShot("stock_full", "Sklad: súhrn zásob všetkých skladov");
        tab(TownHallScreen.Tab.OVERVIEW);
        button(0);
        guiShot("overview_closed", "Vlastník zatvoril príchod nových obyvateľov");
        button(0);
        client("napísať meno", mc -> {
            if (mc.screen instanceof TownHallScreen t) t.setTypedName("Lipová Dolina");
        });
        waitTicks(5);
        guiShot("rename_typing", "Premenovanie osady: hráč píše nové meno");
        client("premenovať", mc -> {
            if (mc.screen instanceof TownHallScreen t) t.rename();
        });
        waitTicks(20);
        guiShot("renamed", "Osada premenovaná");
        client("zavrieť", mc -> mc.setScreen(null));

        // Ďalšie dni: príchod prisťahovalcov (denná dávka) + všetky vzhľady obyvateľov do zoznamu.
        server(srv -> {
            ServerLevel level = srv.overworld();
            Settlement s = CivilizationService.state(srv).ownedBy(srv.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            long day = CivilizationService.day(srv);
            CivilizationService.runDay(level, s, day + 1);
            CivilizationService.runDay(level, s, day + 2);
        });
        waitTicks(10);
        openHall();
        tab(TownHallScreen.Tab.CITIZENS);
        guiShot("citizens_grown", "Obyvatelia po dvoch dňoch: prišli dvaja prisťahovalci");
        tab(TownHallScreen.Tab.OVERVIEW);
        guiShot("overview_grown", "Prehľad po dvoch dňoch (jedlo ubudlo, voľné lôžka)");
        client("zavrieť", mc -> mc.setScreen(null));

        // Noc: obyvatelia idú do svojich postelí.
        command("tick unfreeze", "time set 13500", "effect give @a minecraft:night_vision infinite 0 true");
        waitTicks(900);
        command("tick freeze");
        client("skryť HUD", mc -> mc.options.hideGui = true);
        command("tp @a 0.5 -56.5 11.5 180 22");
        waitTicks(30);
        shot("world/night", "Noc: obyvatelia spia vo svojich posteliach", "world", "realms_civilization:settlement", null);
        command("time set 6000", "effect clear @a", "tick unfreeze");

        // Všetky vzhľady obyvateľov v rade (dev: ďalší obyvatelia s konkrétnym vzhľadom).
        server(srv -> {
            ServerLevel level = srv.overworld();
            Settlement s = CivilizationService.state(srv).ownedBy(srv.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            for (int skin = 0; skin < CivilizationService.SKINS; skin++) CivilizationService.devAddCitizen(srv, s, skin, Role.SETTLER);
            CivilizationService.ensureBodies(level, s);
        });
        waitTicks(5);
        server(srv -> {
            Settlement s = CivilizationService.state(srv).ownedBy(srv.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
            List<Citizen> all = CivilizationService.state(srv).citizensOf(s);
            List<Citizen> last = all.subList(all.size() - CivilizationService.SKINS, all.size());
            for (int i = 0; i < last.size(); i++) {
                Entity e = srv.overworld().getEntity(last.get(i).body());
                if (e != null) face(e, -6.6 + i * 1.2, -60, 10.5, 0);
            }
            for (Citizen c : all.subList(0, all.size() - CivilizationService.SKINS)) {
                Entity e = srv.overworld().getEntity(c.body());
                if (e != null) face(e, c.id().hashCode() % 2 == 0 ? -11.5 : 11.5, -60, -10.5, 0);
            }
        });
        waitTicks(10);
        command("tick freeze", "tp @a 0.1 -58.4 16.8 180 6");
        waitTicks(30);
        shot("world/skins", "Všetkých 12 vzhľadov obyvateľov (párne muži, nepárne ženy)", "world", "realms_civilization:citizen", null);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);
        command("tick unfreeze");
    }

    private static void placeCitizens(MinecraftServer srv, double[][] spots) {
        Settlement s = CivilizationService.state(srv).ownedBy(srv.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow();
        List<Citizen> list = CivilizationService.state(srv).citizensOf(s);
        for (int i = 0; i < list.size() && i < spots.length; i++) {
            Entity e = srv.overworld().getEntity(list.get(i).body());
            if (e != null) face(e, spots[i][0], spots[i][1], spots[i][2], (float) spots[i][3]);
        }
    }

    /** Postaví obyvateľa na miesto a otočí telo aj hlavu rovnakým smerom. */
    private static void face(Entity e, double x, double y, double z, float yaw) {
        e.snapTo(x, y, z, yaw, 0);
        if (e instanceof net.minecraft.world.entity.LivingEntity le) {
            le.setYHeadRot(yaw);
            le.setYBodyRot(yaw);
        }
    }

    private void openHall() {
        BlockPos pos = new BlockPos(0, -60, -2);
        command("tp @a 0.5 -60 0.5 180 30");
        waitTicks(10);
        client("otvoriť radnicu", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        until("obrazovka radnice", mc -> mc.screen instanceof TownHallScreen s && s.getMenu().snapshot() != null);
        waitTicks(10);
    }

    private void tab(TownHallScreen.Tab tab) {
        client("záložka " + tab, mc -> {
            if (mc.screen instanceof TownHallScreen s) s.setTab(tab);
        });
        waitTicks(5);
    }

    private void button(int id) {
        client("tlačidlo " + id, mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, id));
        waitTicks(15);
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

    private void view(String block, String side, String title, double x, double y, double z, float yaw, float pitch, String subject) {
        command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        waitTicks(25);
        shot("block/" + block + "/" + side, title, "world", subject, null);
    }

    private void guiShot(String state, String title) {
        shot("gui/town_hall/" + state, title, "gui", "realms_civilization:town_hall", meta -> meta.addProperty("state", state));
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

package sk.realms.economy.client.review;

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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.InteractionHand;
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
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.CounterScreen;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.menu.CounterMenu;

/**
 * Automatické snímky z reálneho klienta pre REALMS Review Studio (len vývoj).
 *
 * <p>Zapne sa iba systémovou vlastnosťou {@code realms.review.capture=<výstupný priečinok>} (run konfigurácia
 * {@code reviewCapture}, spúšťa sa pod Xvfb so softvérovým OpenGL). Vytvorí plochý svet, odfotí každý blok modu
 * z viacerých strán, predmety v inventári a obrazovky v rôznych stavoch, zapíše {@code captures.json} a hru ukončí.
 * V bežnej hre sa nič z tohto nespúšťa.</p>
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.capture";
    private static final int TIMEOUT_TICKS = 20 * 240;

    private final Path out;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final JsonArray shots = new JsonArray();
    private final List<String> errors = new ArrayList<>();
    private int pendingWrites;
    private int ticks;
    private boolean started;
    private int stepTicks;
    private String lastGuiShot;

    private ReviewCapture(Path out) {
        this.out = out;
    }

    /** Volá sa z klientskej inicializácie; bez vlastnosti nerobí nič. */
    public static void initIfEnabled() {
        String dir = System.getProperty(PROPERTY);
        if (dir == null || dir.isBlank()) return;
        ReviewCapture capture = new ReviewCapture(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> capture.tick());
        RealmsEconomy.LOGGER.info("[review] Snímanie pre Review Studio zapnuté → {}", dir);
    }

    // ---------------------------------------------------------------- scenár

    private void script() {
        // Jazyk snímok: súbor review-lang.txt v priečinku hry (zapisuje tools/review/capture.sh), inak podľa options.txt.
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
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(20261220L, false, false), WorldPresets::createFlatWorldDimensions, mc.screen);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        until("hráč vo svete", mc -> mc.player != null && mc.level != null && mc.screen == null);
        command("time set 6000", "weather clear 100000", "difficulty peaceful", "gamerule advance_time false", "gamerule advance_weather false");
        waitTicks(60);

        // Bloky modu: každý zo 4 strán a zhora.
        List<Identifier> blocks = BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals(RealmsEconomy.MODID)).sorted().toList();
        for (int i = 0; i < blocks.size(); i++) {
            Identifier id = blocks.get(i);
            int x = i * 6;
            command("fill " + (x - 2) + " -60 -3 " + (x + 2) + " -56 3 minecraft:air",
                    "setblock " + x + " -60 0 " + id + "[facing=south]",
                    "setblock " + x + " -60 0 " + id);
            client("skryť HUD", mc -> mc.options.hideGui = true);
            view(id, "south", "Pohľad z juhu", x + 0.5, 2.7, 180, 25);
            view(id, "east", "Pohľad z východu", x + 3.2, 0.5, 90, 25);
            view(id, "north", "Pohľad zo severu", x + 0.5, -1.7, 0, 25);
            view(id, "west", "Pohľad zo západu", x - 2.2, 0.5, -90, 25);
            view(id, "top", "Šikmo zhora", x + 2.4, 2.4, 135, 40);
        }
        client("zobraziť HUD", mc -> mc.options.hideGui = false);

        // Predmety modu v inventári (skutočné vykreslenie ikon).
        command("clear @a", "gamemode survival @a");
        BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(RealmsEconomy.MODID)).sorted()
                .forEach(id -> command("give @a " + id + " 64"));
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Predmety modu v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        command("clear @a", "gamemode creative @a");

        counterScript();

        steps.add(mc -> {
            if (pendingWrites > 0 && stepTicks < 200) return false;
            writeIndex(null);
            mc.stop();
            return true;
        });
    }

    /** Obrazovka pokladne CB v stavoch, ktoré hráč reálne uvidí; prechody cez skutočné tlačidlá. */
    private void counterScript() {
        BlockPos pos = new BlockPos(0, -60, 0);
        command("fill -2 -60 -3 2 -56 3 minecraft:air", "setblock 0 -60 0 " + EconomyContent.CENTRAL_BANK_COUNTER.getId() + "[facing=south]", "tp @a 0.5 -60 2.2 180 35");
        waitTicks(20);
        client("otvoriť pokladňu", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        until("obrazovka pokladne", mc -> mc.screen instanceof CounterScreen s && s.getMenu().snapshot() != null);
        waitTicks(10);
        guiShot("empty", "Nový účet, prázdny slot", null, null);

        input(() -> new ItemStack(Items.DIAMOND, 40));
        guiShot("sell_preview", "Vložených 40 diamantov – náhľad výkupu", null, "Hráč vloží 40 diamantov do slotu");
        button(CounterMenu.BUTTON_INPUT);
        guiShot("sold", "Po stlačení „Predať CB“ (limit 32 ks)", CounterMenu.BUTTON_INPUT, null);
        input(() -> new ItemStack(Items.DIAMOND, 8));
        guiShot("limit", "Ďalšie diamanty po vyčerpaní limitu", null, "Hráč vloží ďalšie diamanty");
        input(() -> ItemStack.EMPTY);
        button(3);
        guiShot("withdrawn", "Výber 100 zl. v minciach", 3, null);
        input(() -> new ItemStack(EconomyContent.SILVER_COIN.get(), 5));
        guiShot("deposit_preview", "Vložených 5 strieborných mincí – náhľad vkladu", null, "Hráč vloží 5 strieborných mincí");
        button(CounterMenu.BUTTON_INPUT);
        guiShot("deposited", "Po stlačení „Vložiť na účet“", CounterMenu.BUTTON_INPUT, null);
        input(() -> new ItemStack(EconomyContent.GOLD_COIN.get(), 9));
        guiShot("counterfeit_preview", "9 zlatých mincí, ktoré CB nevydala (napr. /give)", null, "Hráč vloží mince získané mimo hry");
        button(CounterMenu.BUTTON_INPUT);
        guiShot("counterfeit", "Odmietnutý vklad nevydaných mincí", CounterMenu.BUTTON_INPUT, null);
        input(() -> ItemStack.EMPTY);
        client("zavrieť", mc -> mc.setScreen(null));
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

    /** Predmety sa tvoria až vo svete – komponenty predmetov sa viažu pri načítaní dát sveta. */
    private void input(java.util.function.Supplier<ItemStack> stack) {
        server(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            if (player.containerMenu instanceof CounterMenu menu) menu.getSlot(0).set(stack.get());
        });
        waitTicks(10);
    }

    private void button(int id) {
        client("tlačidlo " + id, mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, id));
        waitTicks(10);
    }

    private void view(Identifier block, String side, String title, double x, double z, float yaw, float pitch) {
        command("tp @a " + x + " -60 " + z + " " + yaw + " " + pitch);
        waitTicks(25);
        shot("block/" + block.getPath() + "/" + side, title, "world", block.toString(), null);
    }

    private void guiShot(String state, String title, Integer viaButton, String viaAction) {
        shot("gui/central_bank_counter/" + state, title, "gui", "realms_economy:central_bank_counter", meta -> {
            meta.addProperty("screen", "central_bank_counter");
            meta.addProperty("state", state);
            if (lastGuiShot != null) meta.addProperty("from", lastGuiShot);
            if (viaButton != null) meta.addProperty("via_widget", viaButton);
            if (viaAction != null) meta.addProperty("via_action", viaAction);
        });
        steps.add(mc -> {
            lastGuiShot = state;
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
            if (screen != null) {
                meta.addProperty("screen_class", screen.getClass().getName());
                if (screen instanceof AbstractContainerScreen<?> acs) {
                    JsonObject box = new JsonObject();
                    box.addProperty("x", acs.getGuiLeft());
                    box.addProperty("y", acs.getGuiTop());
                    box.addProperty("w", acs.getXSize());
                    box.addProperty("h", acs.getYSize());
                    meta.add("gui", box);
                }
                JsonArray widgets = new JsonArray();
                for (var child : screen.children()) {
                    if (child instanceof AbstractWidget w) {
                        JsonObject o = new JsonObject();
                        o.addProperty("x", w.getX());
                        o.addProperty("y", w.getY());
                        o.addProperty("w", w.getWidth());
                        o.addProperty("h", w.getHeight());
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
        root.addProperty("mod", RealmsEconomy.MODID);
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
            RealmsEconomy.LOGGER.error("[review] Nepodarilo sa zapísať captures.json", e);
        }
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        // Scenár sa skladá až po úplnom načítaní hry (registre, komponenty predmetov).
        if (!started) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            started = true;
            script();
        }
        ticks++;
        stepTicks++;
        try {
            // Jeden krok za tick, aby klient stihol vykresliť zmeny.
            Step step = steps.peekFirst();
            if (step != null && step.run(mc)) {
                steps.pollFirst();
                stepTicks = 0;
            }
        } catch (RuntimeException e) {
            RealmsEconomy.LOGGER.error("[review] Snímanie zlyhalo", e);
            steps.clear();
            writeIndex(e.toString());
            mc.stop();
        }
    }
}

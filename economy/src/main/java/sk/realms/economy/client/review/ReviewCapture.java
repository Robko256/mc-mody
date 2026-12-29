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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.CounterScreen;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.client.BankScreen;
import sk.realms.economy.client.TerminalScreen;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.TerminalMenu;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.client.BoardScreen;
import sk.realms.economy.client.MarketScreen;
import sk.realms.economy.content.TallBlock;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.net.MarketRequest;
import sk.realms.economy.world.MarketService;

/**
 * Automatické snímky z reálneho klienta pre vizuálny artefakt míľnika (len vývoj).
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
        // Banka sa v scénach nestavia sama, nech nestojí v zábere.
        sk.realms.economy.world.CentralBankSite.enabled = false;
        ReviewCapture capture = new ReviewCapture(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> capture.tick());
        RealmsEconomy.LOGGER.info("[review] Snímanie screenshotov zapnuté → {}", dir);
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

        // Samostatná scéna (súbor review-scene.txt), napr. „cb“ = len budova CB.
        String scene = readScene();
        if (scene.equals("cb")) {
            cbScript();
            return;
        }
        if (scene.equals("dvere")) {
            doorScript();
            return;
        }
        if (scene.equals("prehliadka")) {
            inspectScript();
            return;
        }
        if (scene.equals("sedenie")) {
            seatScript();
            return;
        }
        if (scene.equals("opravy")) {
            fixesScript();
            finish();
            return;
        }
        if (scene.equals("trezor")) {
            vaultScript();
            return;
        }
        if (scene.equals("vzorkovna") || scene.equals("podnikanie")) {
            showroomScript();
            return;
        }
        if (scene.equals("kusy")) {
            dropScript();
            return;
        }
        if (scene.equals("zive")) {
            livingScript();
            return;
        }
        if (scene.equals("cesta")) {
            pathScript();
            return;
        }
        if (scene.equals("zapisnik")) {
            hubScript();
            return;
        }
        if (scene.equals("stavby")) {
            siteScript();
            return;
        }
        if (scene.equals("podniky") || scene.equals("podnikyloop")) {
            venueScript(scene.equals("podnikyloop"));
            return;
        }
        if (scene.equals("m2")) {
            financeScript();
            finish();
            return;
        }
        if (scene.equals("podnik")) {
            businessScript();
            return;
        }
        if (scene.equals("m3")) {
            commerceScript();
            finish();
            return;
        }
        if (scene.equals("m4")) {
            powerScript();
            finish();
            return;
        }
        if (scene.equals("m5")) {
            capitalScript();
            finish();
            return;
        }
        if (scene.equals("npc")) {
            npcScript();
            finish();
            return;
        }
        if (scene.equals("pbank")) {
            playerBankScript();
            server(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
                var r = sk.realms.economy.world.BankService.rules(p);
                RealmsEconomy.LOGGER.info("[review] vlastna banka: karta {} €, banka {}", r.cardFee(), sk.realms.economy.world.BankService.home(p).id());
                if (r.cardFee() != 45) throw new IllegalStateException("Ceny služieb vlastnej banky sa nepoužili: " + r.cardFee());
            });
            finish();
            return;
        }
        if (scene.equals("moci")) {
            mightScript();
            finish();
            return;
        }
        if (scene.equals("imperium")) {
            empireScript();
            finish();
            return;
        }
        if (scene.equals("majetok")) {
            wealthScript();
            finish();
            return;
        }
        if (scene.equals("cb_app")) {
            centralScript();
            finish();
            return;
        }
        if (scene.equals("fondy")) {
            emissionScript(true);
            finish();
            return;
        }
        if (scene.equals("emisie")) {
            emissionScript(false);
            finish();
            return;
        }
        if (scene.equals("burza")) {
            exchangeScript();
            sleepCheck();
            finish();
            return;
        }
        if (scene.equals("pecat")) {
            sealScript();
            finish();
            return;
        }
        if (scene.equals("kontrola")) {
            checkScript();
            finish();
            return;
        }
        if (scene.startsWith("hrac")) {
            newPlayerScript(scene.equals("hrac"));
            finish();
            return;
        }
        if (scene.equals("mzdy")) {
            wagesScript();
            finish();
            return;
        }
        if (scene.equals("karta")) {
            command("gamemode creative @a");
            // Prvý deň ekonomiky: banky dostanú kapitál až pri prvej dennej dávke.
            server(srv -> srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "pretoc 2"));
            until("deň 2", mc -> EconomyService.day(mc.getSingleplayerServer()) >= 2);
            server(srv -> {
                var c = sk.realms.economy.world.FinanceService.ctx(srv);
                for (var b : c.npc().banks()) RealmsEconomy.LOGGER.info("[review] banka {} účet {} vklady {} voľné na úvery {} min. kapitál {}", b.id(),
                        c.ledger().balance(b.accountId()), c.npc().allDeposits(c.ledger(), b.id()), c.npc().loanRoom(c.ledger(), c.npcRules(), b), c.npcRules().bankMinCapital);
            });
            bankScript();
            finish();
            return;
        }
        if (scene.startsWith("kasino")) {
            casinoScript(scene);
            finish();
            return;
        }
        if (scene.equals("firmy")) {
            companyScript();
            finish();
            return;
        }

        // Bloky modu: každý zo 4 strán a zhora. Scéna „market“ = len bloky a obrazovky trhu (míľnik 3), „okna“ = len obrazovky.
        boolean marketOnly = scene.equals("market"), windows = scene.equals("okna");
        List<Identifier> blocks = BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals(RealmsEconomy.MODID))
                .filter(id -> !windows).filter(id -> !marketOnly || id.getPath().equals("market_stall") || id.getPath().equals("notice_board")).sorted().toList();
        for (int i = 0; i < blocks.size(); i++) {
            Identifier id = blocks.get(i);
            int x = i * 6;
            boolean tall = id.equals(EconomyContent.ATM.getId()) || id.equals(sk.realms.economy.content.CompanyContent.COMPANY_REGISTRY.getId())
                    || BuiltInRegistries.BLOCK.getValue(id) instanceof TallBlock;
            boolean facing = BuiltInRegistries.BLOCK.getValue(id).defaultBlockState().hasProperty(HorizontalDirectionalBlock.FACING);
            command("fill " + (x - 2) + " -60 -3 " + (x + 2) + " -56 3 minecraft:air",
                    "setblock " + x + " -60 0 " + id + (facing ? "[facing=south]" : ""));
            if (tall) command("setblock " + x + " -59 0 " + id + "[facing=south,half=upper]");
            boolean big = id.equals(EconomyContent.NOTICE_BOARD.getId());
            if (big) {
                BlockPos origin = new BlockPos(x, -60, 0);
                server(srv -> sk.realms.economy.content.NoticeBoardBlock.placeAt(srv.overworld(), EconomyContent.NOTICE_BOARD.get(), origin, Direction.SOUTH));
            }
            client("skryť HUD", mc -> mc.options.hideGui = true);
            // Dvojblok (bankomat) fotí z väčšej diaľky a menej zhora, aby bol celý v zábere.
            double d = big ? 5.2 : tall ? 3.4 : 2.2;
            float pitch = big ? 4 : tall ? 12 : 25;
            view(id, "south", "Pohľad z juhu", x + 0.5, 0.5 + d, 180, pitch);
            view(id, "east", "Pohľad z východu", x + 0.5 + d, 0.5, 90, pitch);
            view(id, "north", "Pohľad zo severu", x + 0.5, 0.5 - d, 0, pitch);
            view(id, "west", "Pohľad zo západu", x + 0.5 - d, 0.5, -90, pitch);
            view(id, "top", "Šikmo zhora", x + 0.5 + d * 0.85, 0.5 + d * 0.85, 135, big ? 20 : tall ? 30 : 40);
        }
        client("zobraziť HUD", mc -> mc.options.hideGui = false);

        // Predmety modu v inventári (skutočné vykreslenie ikon).
        command("clear @a", "gamemode survival @a");
        BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(RealmsEconomy.MODID)).sorted()
                .forEach(id -> command("give @a " + id + " " + (id.getPath().startsWith("payment_") ? 1 : 64)));
        for (sk.realms.economy.content.CardColor c : sk.realms.economy.content.CardColor.values()) {
            command("give @a " + EconomyContent.PAYMENT_CARD.getId() + "[minecraft:custom_model_data={strings:[\"" + c.id() + "\"]}] 1");
        }
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Predmety modu v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        command("clear @a", "gamemode creative @a");

        if (!marketOnly) {
            counterScript();
            bankScript();
        }
        marketScript();
        finish();
    }

    /** Míľnik 3: trhovisko (stánok) a mestská nástenka so skutočnými obchodmi a históriou cien. */
    private void marketScript() {
        BlockPos stall = new BlockPos(20, -60, 8);
        BlockPos board = new BlockPos(24, -60, 8);
        command("fill 17 -60 5 27 -56 11 minecraft:air");
        server(srv -> {
            TallBlock.placeAt(srv.overworld(), EconomyContent.MARKET_STALL.get(), stall, Direction.SOUTH);
            sk.realms.economy.content.NoticeBoardBlock.placeAt(srv.overworld(), EconomyContent.NOTICE_BOARD.get(), board, Direction.SOUTH);
            ServerPlayer player = srv.getPlayerList().getPlayers().getFirst();
            EconomyService.sell(player, new ItemStack(Items.DIAMOND, 16));
            EconomyState state = EconomyService.state(srv);
            MarketRules rules = MarketService.rules();
            // Kupec Matej (iný hráč) ponúka železo a kupuje obilie – aby bolo vidieť ponuky hráčov.
            java.util.UUID merchant = java.util.UUID.nameUUIDFromBytes("review-merchant".getBytes());
            String account = state.playerAccount(merchant, "Kupec Matej", EconomyService.day(srv)).id();
            state.ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, account, 500, "review", null, 0, 0);
            CityMarket market = state.market();
            // Pár dní histórie: mesto má nedostatok obilia a dreva, prebytok kameňa; každý deň obchody a spotreba.
            long day0 = state.lastProcessedDay();
            for (int d = 1; d <= 14; d++) {
                CityMarket.Ctx c = state.marketCtx(rules, day0 + d, 0);
                market.buyNow(c, merchant.toString(), account, "minecraft:wheat", 40 + d * 3, Long.MAX_VALUE);
                market.buyNow(c, merchant.toString(), account, "minecraft:oak_log", 20 + d, Long.MAX_VALUE);
                market.addToWarehouse(merchant.toString(), "minecraft:cobblestone", 150);
                market.sellNow(c, merchant.toString(), account, "minecraft:cobblestone", 150, 0);
                state.ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, account, 120, "review", null, 0, 0);
                state.advanceTo(day0 + d, sk.realms.economy.config.EconomyConfig.periodDays(), sk.realms.economy.config.EconomyConfig.bankRules(),
                        rules, sk.realms.economy.config.EconomyConfig.rateRules());
            }
            CityMarket.Ctx c = state.marketCtx(rules, state.lastProcessedDay(), 0);
            String iron = "minecraft:iron_ingot";
            long ironPrice = (market.bid(iron, rules) + market.ask(iron, rules)) / 2;
            market.addToWarehouse(merchant.toString(), iron, 24);
            market.placeOrder(c, merchant.toString(), account, iron, CityMarket.Side.SELL, 24, ironPrice);
            market.placeOrder(c, merchant.toString(), account, "minecraft:wheat", CityMarket.Side.BUY, 64, market.bid("minecraft:wheat", rules) + 100);
            player.getInventory().add(new ItemStack(Items.IRON_INGOT, 12));
            player.getInventory().add(new ItemStack(Items.WHEAT, 48));
        });

        open(stall, "trhovisko", MarketScreen.class);
        guiShot("market_stall", "start", "Trhovisko – pšenica: ceny mesta, zásoba, ponuky hráčov", null, "Hráč otvorí trhový stánok");
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:iron_ingot"));
        guiShot("market_stall", "iron", "Železný ingot: Kupec Matej predáva lacnejšie ako mesto", null, "Hráč klikne na železo");
        typeMarket("6", "");
        guiShot("market_stall", "typed", "Hráč napísal 6 kusov", null, "Hráč napíše 6");
        marketSend(MarketRequest.BUY);
        guiShot("market_stall", "bought", "Kúpené 6 ks od hráča (lacnejšia ponuka) – čaká v sklade", null, "Hráč stlačí „Kúpiť“");
        button(MarketMenu.BUTTON_COLLECT);
        guiShot("market_stall", "collected", "Vyzdvihnuté zo skladu do inventára", null, "Hráč stlačí „Vyzdvihnúť zo skladu“");
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:wheat"));
        typeMarket("32", "");
        marketSend(MarketRequest.SELL);
        guiShot("market_stall", "sold", "Predaných 32 ks pšenice z inventára (najvyššia ponuka: hráč alebo mesto)", null, "Hráč napíše 32 a stlačí „Predať“");
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:bread"));
        typeMarket("20", "5");
        guiShot("market_stall", "order_typing", "Objednávka kúpy: 20 chlebov po 5 €", null, "Hráč napíše 20 a cenu 5");
        marketSend(MarketRequest.ORDER_BUY);
        guiShot("market_stall", "order_placed", "Objednávka kúpy čaká na trhovisku (peniaze zablokované)", null, "Hráč stlačí „Ponúknuť kúpu“");
        typeMarket("16", "");
        marketSend(MarketRequest.ORDER_SELL);
        guiShot("market_stall", "no_goods", "Ponuka tovaru bez tovaru – odmietnutá", null, "Hráč ponúkne chlieb, ktorý nemá");
        client("objednávky", mc -> {
            if (mc.screen instanceof MarketScreen m) m.openOrders(true);
        });
        waitTicks(5);
        guiShot("market_stall", "orders", "Moje objednávky so zrušením", null, "Hráč klikne „Moje objednávky“");
        button(MarketMenu.BUTTON_CANCEL);
        guiShot("market_stall", "order_cancelled", "Zrušená objednávka – peniaze späť", null, "Hráč stlačí „Zrušiť“");
        client("zavrieť", mc -> mc.setScreen(null));

        open(board, "nástenka", BoardScreen.class);
        guiShot("notice_board", "prices", "Mestská nástenka – cenník (mesto predá/kúpi, zmena za 7 dní), graf pšenice", null, "Hráč otvorí nástenku");
        client("vybrať drevo", mc -> {
            if (mc.screen instanceof BoardScreen b) b.select(MarketService.rules().indexOf("minecraft:cobblestone"));
        });
        waitTicks(5);
        guiShot("notice_board", "graph", "Graf ceny kameňa (prebytok → cena klesá)", null, "Hráč klikne na riadok");
        client("druhá strana", mc -> {
            if (mc.screen instanceof BoardScreen b) b.select(MarketService.rules().indexOf("minecraft:emerald"));
        });
        waitTicks(5);
        guiShot("notice_board", "page2", "Smaragd (13. tovar) v cenníku a jeho graf", null, "Hráč klikne na smaragd");
        client("sadzba", mc -> {
            if (mc.screen instanceof BoardScreen b) b.showRate(true);
        });
        waitTicks(5);
        guiShot("notice_board", "rate", "Sadzba CB podľa inflácie košíka cien, s vysvetlením", null, "Hráč klikne „Sadzba CB“");
        client("zavrieť", mc -> mc.setScreen(null));
        stallRow();
    }

    /** Rad piatich stánkov rôznych majiteľov a farieb: meno na štíte a ponúkaný tovar na pulte. */
    private void stallRow() {
        command("fill 15 -60 12 27 -54 22 minecraft:air");
        String[][] owners = {
                {"Kupec Matej", "blue", "minecraft:iron_ingot", "minecraft:coal"},
                {"Pekárka Anna", "yellow", "minecraft:bread", "minecraft:wheat", "minecraft:carrot"},
                {"", "red"},
                {"Tkáč Juraj", "purple", "minecraft:white_wool", "minecraft:leather"},
                {"Kamenár Ondrej", "green", "minecraft:cobblestone", "minecraft:bricks", "minecraft:glass"}};
        server(srv -> {
            EconomyState state = EconomyService.state(srv);
            MarketRules rules = MarketService.rules();
            CityMarket market = state.market();
            for (int i = 0; i < owners.length; i++) {
                BlockPos pos = new BlockPos(18 + i, -60, 14);
                TallBlock.placeAt(srv.overworld(), EconomyContent.MARKET_STALL.get(), pos, Direction.SOUTH);
                sk.realms.economy.content.MarketStallBlock.recolor(srv.overworld(), pos,
                        sk.realms.economy.content.StallColor.valueOf(owners[i][1].toUpperCase(java.util.Locale.ROOT)));
                if (owners[i][0].isEmpty()) continue;
                java.util.UUID id = java.util.UUID.nameUUIDFromBytes(("review-" + owners[i][0]).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                String account = state.playerAccount(id, owners[i][0], EconomyService.day(srv)).id();
                CityMarket.Ctx c = state.marketCtx(rules, state.lastProcessedDay(), 0);
                for (int g = 2; g < owners[i].length; g++) {
                    String good = owners[i][g];
                    if (market.ordersOf(id.toString()).stream().anyMatch(o -> o.good().equals(good))) continue;
                    market.addToWarehouse(id.toString(), good, 16);
                    market.placeOrder(c, id.toString(), account, good, CityMarket.Side.SELL, 16, market.ask(good, rules));
                }
                if (srv.overworld().getBlockEntity(pos) instanceof sk.realms.economy.content.MarketStallBlockEntity be) {
                    be.setOwner(id, owners[i][0]);
                    be.refresh(srv.overworld());
                }
            }
        });
        waitTicks(10);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        Identifier stallId = EconomyContent.MARKET_STALL.getId();
        command("tp @a 20.5 -60 21.5 180 6");
        waitTicks(30);
        shot("block/market_stall/row", "Rad stánkov: meno majiteľa na štíte, farba podľa majiteľa, ponúkaný tovar na pulte", "world", stallId.toString(), null);
        command("tp @a 19.5 -60 17.5 180 -4");
        waitTicks(30);
        shot("block/market_stall/sign", "Detail: štít s menom a tovar na pulte", "world", stallId.toString(), null);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);
    }

    private void typeMarket(String units, String price) {
        client("napísať " + units + " " + price, mc -> {
            if (mc.screen instanceof MarketScreen m) m.setTyped(units, price);
        });
        waitTicks(5);
    }

    private void marketSend(int action) {
        client("obchod " + action, mc -> {
            if (mc.screen instanceof MarketScreen m) m.send(action);
        });
        waitTicks(10);
    }

    private static String readScene() {
        try {
            Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("review-scene.txt");
            return Files.isRegularFile(file) ? Files.readString(file).trim() : "";
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Návrhy stavieb pre podniky hráča (tools/art/podniky). Súbor run-review/podniky/queue = názvy stavieb po riadkoch; každá má priečinok
     * s building.txt a prototypovým resource packom. Scéna „podnikyloop“ potom čaká na ďalší súbor queue (obsah „stop“ hru ukončí).
     */
    private void venueScript(boolean loop) {
        cbWindow();
        command("gamemode spectator @a", "forceload add -48 -48 47 63");
        waitTicks(20);
        venueQueue(loop);
    }

    private void venueQueue(boolean loop) {
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("podniky");
        Path queue = dir.resolve("queue");
        steps.add(mc -> {
            if (!Files.isRegularFile(queue)) {
                stepTicks = 0;
                return false;
            }
            List<String> names;
            try {
                names = Files.readAllLines(queue);
                Files.delete(queue);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            if (names.contains("stop")) {
                finish();
                return true;
            }
            for (String name : names) if (!name.isBlank()) venue(dir.resolve(name), name);
            steps.add(c -> {
                if (pendingWrites > 0) return false;
                writeIndex(null);
                try {
                    Files.writeString(dir.resolve("done"), String.join("\n", names));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                return true;
            });
            if (loop) venueQueue(true);
            else finish();
            return true;
        });
    }

    private void venue(Path dir, String name) {
        client("resource pack " + name, mc -> {
            Path pack = mc.gameDirectory.toPath().resolve("resourcepacks/podnik");
            try {
                if (Files.exists(pack)) org.apache.commons.io.FileUtils.deleteDirectory(pack.toFile());
                org.apache.commons.io.FileUtils.copyDirectory(dir.resolve("pack").toFile(), pack.toFile());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            mc.getResourcePackRepository().reload();
            mc.getResourcePackRepository().addPack("file/podnik");
            mc.reloadResourcePacks();
        });
        waitTicks(5);
        until("resource pack", mc -> mc.getOverlay() == null);
        server(srv -> venuePlace(srv.overworld(), dir.resolve("building.txt")));
        waitTicks(50);
        // Prvá aktualizácia susedov po výmene stavby prepíše časť múrikov s modelmi, preto ich položí ešte raz.
        server(srv -> venueWalls(srv.overworld(), dir.resolve("building.txt")));
        waitTicks(20);
        try {
            for (String l : Files.readAllLines(dir.resolve("building.txt"))) {
                if (!l.startsWith("VIEW ")) continue;
                String[] v = l.substring(5).split("\\|");
                client("zorný uhol", c -> c.options.fov().set(Integer.parseInt(v[7])));
                command("time set " + v[8], "tp @a " + v[2] + " " + (Double.parseDouble(v[3]) - 60) + " " + v[4] + " " + v[5] + " " + v[6]);
                waitTicks(30);
                shot("podniky/" + name + "/" + v[0], v[1], "world", "realms_economy:venue_" + name, null);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void venueWalls(net.minecraft.server.level.ServerLevel level, Path file) {
        int fixed = 0;
        try {
            for (String line : Files.readAllLines(file)) {
                String[] p = line.split(" ", 4);
                if (p.length < 4 || !p[3].contains("_wall[")) continue;
                BlockPos pos = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 60, Integer.parseInt(p[2]));
                var want = net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, p[3], true).blockState();
                if (level.getBlockState(pos) == want) continue;
                level.setBlock(pos, want, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                fixed++;
            }
        } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        RealmsEconomy.LOGGER.info("[review] opravené múriky: {}", fixed);
    }

    /** Vyčistí stavenisko a položí bloky bez susedských aktualizácií; tvary schodov, plotov a tabúľ sa dopočítajú na konci. */
    private static void venuePlace(net.minecraft.server.level.ServerLevel level, Path file) {
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> plan = new java.util.LinkedHashMap<>();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int x = -48; x < 48; x++) for (int z = -48; z < 64; z++) for (int y = -4; y < 100; y++)
            plan.put(new BlockPos(x, y - 60, z), y >= 0 ? air : y == -1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        List<BlockPos> shaped = new ArrayList<>();
        List<String> summons = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(file)) {
                String[] p = line.split(" ", 4);
                if (p[0].equals("ENT")) {
                    String[] e = line.split(" ", 6);
                    summons.add("summon " + e[4] + " " + e[1] + " " + (Double.parseDouble(e[2]) - 60) + " " + e[3] + " " + e[5]);
                } else if (!p[0].equals("VIEW") && !line.isBlank()) {
                    BlockPos pos = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 60, Integer.parseInt(p[2]));
                    plan.put(pos, net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, p[3], true).blockState());
                    if (p[3].contains("_stairs") || p[3].contains("_fence") || p[3].contains("_pane") || p[3].contains("_bars") || p[3].contains("deepslate_tile_wall") || p[3].contains("quartz_wall")) shaped.add(pos);
                }
            }
        } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        MinecraftServer srv = level.getServer();
        srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "kill @e[type=!minecraft:player]");
        plan.forEach((pos, state) -> {
            if (level.getBlockState(pos) != state) level.setBlock(pos, state, flags);
        });
        for (BlockPos pos : shaped) level.setBlock(pos, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), flags);
        for (String s : summons) srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), s);
    }

    /**
     * Stavby podnikov tak, ako ich postaví hra: plány z modu, tabuľa s menom, zamestnanci. Pohľady berie z run-review/podniky/&lt;stavba&gt;/building.txt,
     * súbor queue obmedzí zoznam (riadok „*gui“ pridá otočenú stavbu, obrys pozemku a výber v registri firiem).
     */
    private void siteScript() {
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("podniky");
        BlockPos o = new BlockPos(0, -60, 0);
        cbWindow();
        command("gamemode spectator @a", "forceload add -48 -48 47 63");
        waitTicks(40);
        try {
            List<String> names = Files.readAllLines(dir.resolve("queue"));
            for (String name : names) {
                if (name.isBlank() || name.startsWith("*")) continue;
                siteBuild(name, o, Direction.SOUTH);
                // Názov s „@finance“ = ten istý dom vo vzhľade finančného mesta; stačia vonkajšie pohľady a prvý interiér.
                boolean city = name.contains("@");
                for (String l : Files.readAllLines(dir.resolve(name.split("@")[0]).resolve("building.txt"))) if (l.startsWith(city ? "VIEW ext" : "VIEW ") || l.startsWith("VIEW in1|")) siteView(name.replace('@', '_'), l.substring(5).split("\\|"), o, Direction.SOUTH, "");
            }
            if (names.contains("*gui")) {
                siteBuild("banka7", o, Direction.EAST);
                for (String l : Files.readAllLines(dir.resolve("banka7/building.txt"))) if (l.startsWith("VIEW ext|")) siteView("banka7", l.substring(5).split("\\|"), o, Direction.EAST, "_otocena");
                siteGui();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        finish();
    }

    private void siteBuild(String venue, BlockPos o, Direction facing) {
        server(srv -> {
            var d = sk.realms.economy.world.VenueData.get(srv);
            for (var s : List.copyOf(d.of(""))) sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), s);
            String name = venue.startsWith("banka") ? "Zlatý dukát" : venue.startsWith("poistovna") ? "Istota" : venue.startsWith("burza") ? "Mestská burza" : "Horizont";
            sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), venue, "", name, "", o, facing);
        });
        waitTicks(70);
    }

    private void siteView(String venue, String[] v, BlockPos o, Direction facing, String suffix) {
        client("zorný uhol", c -> c.options.fov().set(Integer.parseInt(v[7])));
        Vec3 at = sk.realms.economy.world.VenuePlan.point(o, facing, new Vec3(Double.parseDouble(v[2]), Double.parseDouble(v[3]), Double.parseDouble(v[4])));
        command("time set " + v[8], "tp @a " + at.x + " " + at.y + " " + at.z + " " + net.minecraft.util.Mth.wrapDegrees(Double.parseDouble(v[5]) + facing.toYRot()) + " " + v[6]);
        waitTicks(30);
        shot("podniky/" + venue + "/" + v[0] + suffix, v[1], "world", "realms_economy:venue_" + venue, null);
    }

    /** Výber stavby v registri firiem pre tri druhy podnikov a obrys na pozemku. */
    private void siteGui() {
        BlockPos desk = new BlockPos(-40, -60, 40);
        Identifier id = sk.realms.economy.content.CompanyContent.COMPANY_REGISTRY.getId();
        command("gamemode creative @a", "setblock -40 -60 40 " + id + "[facing=south]", "setblock -40 -59 40 " + id + "[facing=south,half=upper]");
        client("zorný uhol", c -> {
            c.options.fov().set(70);
            c.options.hideGui = false;
        });
        String[][] firms = {{"Zlatý dukát", "BANK", "3"}, {"Horizont", "INVESTMENT_COMPANY", "4"}};
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var state = EconomyService.state(srv);
            String account = EconomyService.account(p).id();
            for (int i = 0; i < firms.length; i++) {
                state.ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, account, 2_000_000, "", "", 0, 0);
                var r = state.companies().found(new sk.realms.economy.core.company.FoundingRequest(firms[i][0], sk.realms.economy.core.company.CompanyType.valueOf(firms[i][1]),
                        sk.realms.economy.core.company.LegalForm.JOINT_STOCK, sk.realms.economy.core.company.OwnerKind.PLAYER, p.getUUID().toString(), account, 1_800_000, "city", "city", "review-" + i), 0, 0);
                if (!r.ok()) throw new IllegalStateException("Firma " + firms[i][0] + ": " + r.refusal());
            }
        });
        for (int i = 0; i < firms.length; i++) {
            int row = i;
            open(desk, "register firiem", sk.realms.economy.client.CompanyScreen.class);
            companyClient(s -> s.select(row));
            companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.VENUE));
            companyClient(s -> s.chooseVenue(Integer.parseInt(firms[row][2])));
            companyClient(s -> s.chooseLook(true));
            guiShot("company_registry", "venue_" + firms[i][1].toLowerCase(java.util.Locale.ROOT), "Výber budovy – " + firms[i][0], null, "Hráč klikne na záložku „Budova“");
            client("zavrieť", mc -> mc.setScreen(null));
        }
        server(srv -> {
            for (var s : List.copyOf(sk.realms.economy.world.VenueData.get(srv).of(""))) sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), s);
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            ItemStack plan = sk.realms.economy.content.VenueContent.PLAN.get().getDefaultInstance();
            plan.set(sk.realms.economy.content.VenueContent.ORDER.get(), new sk.realms.economy.content.VenueOrder("", "Zlatý dukát", "banka7", java.util.Optional.of(new BlockPos(0, -60, 10)), Direction.SOUTH));
            p.getInventory().clearContent();
            p.getInventory().setSelectedSlot(0);
            p.getInventory().setItem(0, plan);
        });
        command("tp @a 16 -55 34 155 8");
        waitTicks(60);
        shot("podniky/obrys/ok", "Zelený obrys: tu sa dá stavať", "world", "realms_economy:venue_plan", null);
        command("setblock 3 -60 3 minecraft:crafting_table");
        waitTicks(50);
        shot("podniky/obrys/zle", "Červený obrys: na pozemku niečo stojí", "world", "realms_economy:venue_plan", null);
    }

    /**
     * Budova centrálnej banky postavená tým istým kódom ako v hre; pohľady berie z run-review/cb_views.txt (tools/art/cb/building.py),
     * potom vyskúša trezor, prepážky, knihu a schránku.
     */
    private void cbScript() {
        BlockPos o = new BlockPos(0, -60, 0);
        cbWindow();
        command("gamemode spectator @a", "tp @a 0 -50 50");
        waitTicks(60);
        server(srv -> sk.realms.economy.world.CentralBankSite.buildNow(srv.overworld(), o));
        waitTicks(80);
        try {
            for (String l : Files.readAllLines(Minecraft.getInstance().gameDirectory.toPath().resolve("cb_views.txt"))) {
                String[] v = l.substring(5).split("\\|");
                client("zorný uhol", c -> c.options.fov().set(Integer.parseInt(v[7])));
                command("time set " + v[8], "tp @a " + v[2] + " " + (Double.parseDouble(v[3]) - 60) + " " + v[4] + " " + v[5] + " " + v[6]);
                waitTicks(40);
                shot("cb/" + v[0], v[1], "world", "realms_economy:central_bank_building", null);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        client("zorný uhol", c -> c.options.fov().set(80));
        command("time set 6000", "gamemode creative @a", "tp @a 0.5 -57 -5.2 180 -8", "effect give @a minecraft:night_vision infinite 0 true");
        // Zábradlie otvoru je hneď za hráčom, preto stojí na jeho kraji.
        command("tp @a 1.6 -57 -7.5 160 -10");
        waitTicks(20);
        cbUse(o.offset(0, 7, -10), sk.realms.economy.content.CentralBlock.Role.DOOR);
        waitTicks(26);
        shot("cb/vault_rolling", "Kotúč trezora sa odvaľuje za stenu", "world", "realms_economy:central_bank_building", null);
        waitTicks(40);
        shot("cb/vault_open", "Otvorený trezor, vzadu schody", "world", "realms_economy:central_bank_building", null);
        command("tp @a 3.4 -57 -10.6 95 5");
        waitTicks(20);
        shot("cb/vault_behind", "Odvalený kotúč zozadu", "world", "realms_economy:central_bank_building", null);
        command("effect clear @a", "tp @a 4.5 -57 -5.5 -90 5");
        cbMoney();
        cbGui(o.offset(7, 4, -6), sk.realms.economy.content.CentralBlock.Role.BUYBACK, "central_bank_counter", "Okienko Výkup", 0);
        client("vložiť bankovky", mc -> mc.setScreen(null));
        cbGui(o.offset(7, 4, -1), sk.realms.economy.content.CentralBlock.Role.EXCHANGE, "central_bank_notes", "Okienko Bankovky: rozmeniť a zlúčiť", 0);
        cbGui(o.offset(7, 4, -1), sk.realms.economy.content.CentralBlock.Role.SHELF, "central_bank_book_rate", "Regál a tabuľa: sadzba a jej dôvod", 0);
        cbGui(o.offset(7, 4, -1), sk.realms.economy.content.CentralBlock.Role.DESK, "central_bank_book_money", "Stôl guvernéra: peniaze v ekonomike", 0);
        cbGui(o.offset(7, 4, -1), sk.realms.economy.content.CentralBlock.Role.WRITING, "central_bank_book_guide", "Písací pult: príručka", 0);
        cbGui(o.offset(7, 4, -1), sk.realms.economy.content.CentralBlock.Role.BOX, "central_bank_box_offer", "Schránka pred prenájmom", 0);
        client("prenajať", mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, 0));
        waitTicks(10);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var box = sk.realms.economy.world.CentralBankData.get(srv).box(p.getUUID());
            box.setItem(0, new ItemStack(Items.DIAMOND, 12));
            box.setItem(1, new ItemStack(EconomyContent.BANKNOTE_100.get(), 40));
            box.setItem(9, new ItemStack(Items.NETHERITE_PICKAXE));
        });
        waitTicks(10);
        guiShot("central_bank_box", "rented", "Prenajatá schránka", null, "Hráč klikne „Prenajať“");
        client("zavrieť", mc -> mc.setScreen(null));
        finish();
    }

    /** Podnikateľský zápisník ďaleko od všetkých blokov. */
    private void look(double x, double y, double z, float yaw, float pitch) {
        command("tp @a " + x + " " + (y - 60) + " " + z + " " + yaw + " " + pitch);
        waitTicks(30);
    }

    /** Budova, ktorá funguje: návštevníci cez deň, zhasnutá noc, správa, PIN, sejf a zámok na železných dverách. */
    /** Ďalší krok: lístok na obrazovke, oslava splnenia, značka vo svete a prvá strana zápisníka. */
    private void pathScript() {
        command("kill @e[type=!player]", "gamemode survival @a", "difficulty peaceful", "time set 3000", "tp @a 0.5 -60 0.5 0 5");
        client("s panelom", mc -> mc.options.hideGui = false);
        until("krok", mc -> sk.realms.economy.client.GuideHudLayer.now() != null);
        waitTicks(10);
        shot("cesta/01_zaciatok", "Nový hráč: jeden ďalší krok vľavo hore", "world", null, null);
        client("menu", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.HUB, ""));
        until("menu", mc -> mc.screen instanceof sk.realms.economy.client.HubScreen h && h.getMenu().view() != null);
        waitTicks(8);
        guiShot("cesta", "02_menu", "Kláves B: čo ďalej", null, null);
        client("zamknutá cesta", mc -> ((sk.realms.economy.client.HubScreen) mc.screen).open("guide"));
        client("pokročilá cesta", mc -> ((sk.realms.economy.client.HubScreen) mc.screen).pickPath("realms_economy.guide.big"));
        waitTicks(6);
        guiShot("cesta", "03_zamknute", "Pokročilé cesty sa odomknú neskôr", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        String[] firm = new String[1];
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var eco = sk.realms.economy.world.EconomyService.state(srv);
            String account = sk.realms.economy.world.EconomyService.account(p).id();
            eco.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 60_000)), "review", null, sk.realms.economy.world.EconomyService.day(srv), 0);
        });
        until("karta", mc -> sk.realms.economy.client.GuideHudLayer.now() != null && sk.realms.economy.client.GuideHudLayer.now().step().equals("card"));
        waitTicks(10);
        shot("cesta/04_hotovo", "Krok splnený: hra to povie a ukáže ďalší", "world", null, null);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var eco = sk.realms.economy.world.EconomyService.state(srv);
            var r = eco.companies().found(new sk.realms.economy.core.company.FoundingRequest("Pekáreň U Šimona", sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC,
                    sk.realms.economy.core.company.OwnerKind.PLAYER, p.getUUID().toString(), sk.realms.economy.world.EconomyService.account(p).id(), 30_000, "city", "city", "review-cesta"), sk.realms.economy.world.EconomyService.day(srv), 0);
            firm[0] = r.company().id();
            BlockPos pos = new BlockPos(2, -60, 3);
            sk.realms.economy.content.PanelBlock.placeAt(srv.overworld(), sk.realms.economy.content.CommerceContent.SHOP_COUNTER.get(), pos, Direction.NORTH);
            sk.realms.economy.menu.CommerceMenu.open(p, sk.realms.economy.menu.CommerceMenu.Kind.SHOP, srv.overworld(), pos);
            if (p.containerMenu instanceof sk.realms.economy.menu.CommerceMenu m) m.handle(p, new sk.realms.economy.net.CommerceRequest(m.containerId, sk.realms.economy.net.CommerceRequest.OPEN_SHOP, firm[0], 0, 0, 0));
            p.closeContainer();
            sk.realms.economy.world.GuideTrack.choose(p, "realms_economy.guide.firm");
        });
        client("zavrieť", mc -> mc.setScreen(null));
        until("tovar", mc -> sk.realms.economy.client.GuideHudLayer.now() != null && sk.realms.economy.client.GuideHudLayer.now().step().equals("goods"));
        command("tp @a -12.5 -60 -16.5 -22 4");
        waitTicks(140);
        shot("cesta/05_smer", "Hra ukáže, kam ísť: smer, vzdialenosť a značka na pulte", "world", null, null);
        client("menu", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.HUB, ""));
        until("menu", mc -> mc.screen instanceof sk.realms.economy.client.HubScreen h && h.getMenu().view() != null);
        waitTicks(8);
        guiShot("cesta", "06_firma", "Čo ďalej s firmou", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        finish();
    }

    /** Opravy z hrania (docs/economy/56): posuvné dvere a plagát predajne na tabuli. */
    private void fixesScript() {
        cbWindow();
        BlockPos door = new BlockPos(0, -60, 0), low = new BlockPos(10, -60, 0), board = new BlockPos(20, -60, 0);
        command("gamemode spectator @a", "time set 5000", "forceload add -48 -48 100 63");
        waitTicks(40);
        look(1.9, 0, 5.2, 162, 2);
        server(srv -> {
            var level = srv.overworld();
            for (BlockPos o : List.of(door, low)) {
                int h = o == door ? 3 : 2;
                for (BlockPos q : BlockPos.betweenClosed(o.offset(-4, 0, 0), o.offset(4, 4, 0))) if (Math.abs(q.getX() - o.getX()) > 1 || q.getY() - o.getY() >= h) level.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.QUARTZ_BRICKS.defaultBlockState());
                sk.realms.economy.content.PanelBlock.placeAt(level, (h == 3 ? sk.realms.economy.content.BuildingContent.SLIDING_DOOR : sk.realms.economy.content.BuildingContent.SLIDING_DOOR_LOW).get(), o, Direction.SOUTH);
            }
            for (BlockPos q : BlockPos.betweenClosed(door.offset(-6, -1, -6), door.offset(26, -1, 8))) level.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState());
            sk.realms.economy.content.PanelBlock.placeAt(level, sk.realms.economy.content.PowerContent.POSTER_BOARD.get(), board, Direction.SOUTH);
        });
        waitTicks(20);
        shot("opravy/01_zavrete", "Posuvné dvere", "world", null, null);
        server(srv -> ((sk.realms.economy.content.SlidingDoorEntity) srv.overworld().getBlockEntity(door)).move(true));
        waitTicks(1);
        shot("opravy/02_otvaraju", "Krídla sa rozostupujú", "world", null, null);
        look(11.9, 0, 5.2, 162, 2);
        waitTicks(10);
        shot("opravy/03_nizke", "Nízke posuvné dvere", "world", null, null);
        look(20.5, 0, 3.4, 180, 0);
        for (int i = 0; i < 6; i++) {                        // tabuľu medzitým prekresľuje aj server
            server(srv -> posters((sk.realms.economy.content.PowerBlockEntity) srv.overworld().getBlockEntity(board), new String[][] {{"Pekáreň U Rybára", "minecraft:bread"}, {"Vyhňa", "minecraft:iron_pickaxe"}}));
            waitTicks(3);
        }
        shot("opravy/04_plagat", "Plagáty predajní na tabuli", "world", null, null);
    }

    private static void posters(sk.realms.economy.content.PowerBlockEntity b, String[][] shops) {
        var sign = new sk.realms.economy.world.PowerService.Sign();
        for (String[] s : shops) sign.items.add("poster_shop|" + s[0] + "|" + s[1]);
        sign.items.add("poster_feast");
        b.setText(new com.google.gson.Gson().toJson(sign));
    }

    /** Trezor hráča a prepážky v budovách podnikov (docs/economy/54). */
    private void vaultScript() {
        cbWindow();
        BlockPos door = new BlockPos(0, -60, 0);
        command("gamemode creative @a", "time set 5000", "forceload add -48 -48 100 63");
        waitTicks(40);
        look(0.5, 0, 6.2, 180, 2);
        server(srv -> {
            var level = srv.overworld();
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (BlockPos q : BlockPos.betweenClosed(door.offset(-4, -1, -6), door.offset(4, 4, 0))) {
                boolean air = Math.abs(q.getX()) < 4 && q.getY() >= -60 && q.getY() < -56 && q.getZ() < 0 && q.getZ() > -6;
                level.setBlockAndUpdate(q, (air ? net.minecraft.world.level.block.Blocks.AIR : q.getY() < -60 ? net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE : net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).defaultBlockState());
            }
            for (BlockPos q : BlockPos.betweenClosed(door.offset(-5, -1, 1), door.offset(5, -1, 8))) level.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState());
            level.setBlockAndUpdate(door.offset(0, 3, -3), net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState());
            for (int x = -3; x <= 3; x += 2) level.setBlockAndUpdate(door.offset(x, 0, -5), net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState());
            sk.realms.economy.content.PanelBlock.placeAt(level, sk.realms.economy.content.BuildingContent.VAULT_DOOR.get(), door, Direction.SOUTH);
            sk.realms.economy.world.VaultService.placed(p, door);
            p.closeContainer();
        });
        waitTicks(20);
        look(1.9, 0, 5.2, 162, 2);
        shot("trezor/01_zatvoreny", "Trezorové dvere", "world", "realms_economy:vault_door", null);
        server(srv -> sk.realms.economy.world.VaultService.use(srv.getPlayerList().getPlayers().getFirst(), door));
        waitTicks(22);
        shot("trezor/02_otvara", "Krídlo sa odklápa", "world", "realms_economy:vault_door", null);
        waitTicks(30);
        shot("trezor/03_otvoreny", "Otvorený trezor", "world", "realms_economy:vault_door", null);
        look(-1.6, 0, -4.4, 340, 4);
        shot("trezor/04_zvnutra", "Zvnútra", "world", "realms_economy:vault_door", null);
        look(0.5, 0, 3.2, 180, 6);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.setShiftKeyDown(true);
            sk.realms.economy.world.VaultService.use(p, door);
            p.setShiftKeyDown(false);
        });
        until("okno trezora", mc -> mc.screen instanceof sk.realms.economy.client.BuildingScreen b && b.getMenu().view() != null);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var m = (sk.realms.economy.menu.BuildingMenu) p.containerMenu;
            for (String n : List.of("Kamos_Peto", "Zuzka2010")) m.handle(p, new sk.realms.economy.net.BuildingRequest(m.containerId, sk.realms.economy.net.BuildingRequest.ADD, n));
            m.handle(p, new sk.realms.economy.net.BuildingRequest(m.containerId, sk.realms.economy.net.BuildingRequest.PIN, "4271"));
        });
        waitTicks(10);
        guiShot("trezor", "05_pristup", "Trezor: prístup", null, null);
        tab(1);
        guiShot("trezor", "06_ochrana", "Trezor: ochrana", null, null);
        tab(2);
        guiShot("trezor", "07_zaznam", "Trezor: záznam", null, null);
        server(srv -> srv.getPlayerList().getPlayers().getFirst().closeContainer());
        waitTicks(5);
        client("obrys", mc -> mc.options.hideGui = false);
        look(0.5, 0, 4.4, 180, 0);
        shot("trezor/08_obrys", "Celé dvere majú jeden obrys", "world", "realms_economy:vault_door", null);
        client("bez panela", mc -> mc.options.hideGui = true);
        command("gamemode spectator @a");
        BlockPos bank = new BlockPos(60, -60, 0);
        server(srv -> sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), "banka4", "", "Zlatý dukát", srv.getPlayerList().getPlayers().getFirst().getUUID().toString(), bank, Direction.SOUTH));
        waitTicks(100);
        look(60.5, 3.4, 9.3, 180, 9);
        waitTicks(60);
        shot("trezor/09_banka", "Prepážky v banke podnikov", "world", null, null);
        look(63.5, 2.2, 5.5, 150, 4);
        waitTicks(20);
        shot("trezor/10_banka_zblizka", "Prepážka zblízka", "world", null, null);
        finish();
    }

    /** Bloky cudzích modov v radoch podľa scene.txt (tools/review/vzorkovna_scene.py): príkazy, pohľady a snímky. */
    private void showroomScript() {
        client("bez panela", mc -> mc.options.hideGui = true);
        try {
            for (String line : Files.readAllLines(Minecraft.getInstance().gameDirectory.toPath().resolve("scene.txt"))) {
                String[] t = line.split(" ", 2);
                switch (t[0]) {
                    case "CMD" -> command(t[1]);
                    case "SHOT" -> shot(t[1], t[1], "world", null, null);
                    case "LOOK" -> {
                        String[] v = t[1].split(" ");
                        look(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]), Float.parseFloat(v[3]), Float.parseFloat(v[4]));
                        waitTicks(40);
                    }
                    case "WAIT" -> waitTicks(Integer.parseInt(t[1]));
                    // BUILD stavba x z meno: hotová budova podniku; PULT x z: pult predajne
                    case "BUILD" -> {
                        String[] v = t[1].split(" ", 4);
                        server(srv -> sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), v[0], "", v[3], srv.getPlayerList().getPlayers().getFirst().getUUID().toString(),
                                new BlockPos(Integer.parseInt(v[1]), -60, Integer.parseInt(v[2])), Direction.SOUTH));
                    }
                    // PERSON x z otočenie povolanie [predmet v ruke]: nehybný človek; SIGN x z cena meno: tabuľa a tovar na pulte
                    case "PERSON" -> {
                        String[] v = t[1].split(" ");
                        server(srv -> {
                            var p = sk.realms.economy.content.BuildingContent.STAFF.get().create(srv.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                            float yaw = Float.parseFloat(v[2]);
                            p.setNoAi(true);
                            p.setSilent(true);
                            p.snapTo(Double.parseDouble(v[0]), -60, Double.parseDouble(v[1]), yaw, 0);
                            p.setYHeadRot(yaw);
                            p.setYBodyRot(yaw);
                            p.setVillagerData(p.getVillagerData().withProfession(srv.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION)
                                    .getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION, Identifier.withDefaultNamespace(v[3])))));
                            if (v.length > 4) p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(v[4]))));
                            srv.overworld().addFreshEntity(p);
                        });
                    }
                    case "SIGN" -> {
                        String[] v = t[1].split(" ", 4);
                        server(srv -> {
                            var sign = new sk.realms.economy.world.CommerceService.Sign();
                            sign.name = v[3];
                            sign.price = Long.parseLong(v[2]);
                            sign.items.addAll(List.of("minecraft:bread", "minecraft:pumpkin_pie", "minecraft:cookie", "minecraft:cake"));
                            ((sk.realms.economy.content.CommerceBlockEntity) srv.overworld().getBlockEntity(new BlockPos(Integer.parseInt(v[0]), -60, Integer.parseInt(v[1])))).setText(new com.google.gson.Gson().toJson(sign));
                        });
                        waitTicks(3);
                    }
                    case "PULT" -> {
                        String[] v = t[1].split(" ");
                        server(srv -> sk.realms.economy.content.PanelBlock.placeAt(srv.overworld(), sk.realms.economy.content.CommerceContent.SHOP_COUNTER.get(),
                                new BlockPos(Integer.parseInt(v[0]), -60, Integer.parseInt(v[1])), Direction.SOUTH));
                    }
                    default -> { }
                }
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        finish();
    }

    /** Rozbité väčšie bloky: z každého smie padnúť jeden kus. Menovka je skutočný počet kusov na zemi. */
    private void dropScript() {
        cbWindow();
        BlockPos o = new BlockPos(0, -60, 0);
        List<net.minecraft.world.level.block.Block> blocks = List.of(sk.realms.economy.content.CommerceContent.SHOP_COUNTER.get(),
                sk.realms.economy.content.PowerContent.PRINTING_PRESS.get(), sk.realms.economy.content.EconomyContent.NOTICE_BOARD.get(),
                sk.realms.economy.content.BuildingContent.VAULT_DOOR.get());
        command("gamemode creative @a", "time set 5000", "forceload add -48 -48 47 63");
        waitTicks(40);
        look(0.5, 0, 9.5, 180, 8);
        server(srv -> {
            var level = srv.overworld();
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-12, -1, -4), o.offset(12, -1, 8))) level.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState());
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos at = o.offset(-7 + i * 5, 0, 0);
                if (blocks.get(i) instanceof sk.realms.economy.content.PanelBlock panel) sk.realms.economy.content.PanelBlock.placeAt(level, panel, at, Direction.SOUTH);
                else {
                    var stack = new net.minecraft.world.item.ItemStack(blocks.get(i));
                    ((net.minecraft.world.item.BlockItem) stack.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, stack,
                            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
                }
            }
            p.closeContainer();
        });
        waitTicks(30);
        shot("kusy/1_pred", "Štyri veľké bloky", "world", null, null);
        server(srv -> {
            var level = srv.overworld();
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos at = o.offset(-7 + i * 5, 0, 0);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(i == 3 ? net.minecraft.world.item.Items.NETHERITE_PICKAXE : net.minecraft.world.item.Items.NETHERITE_AXE));
                p.gameMode.destroyBlock(at);
                var found = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(2.4, 4, 3));
                int n = found.stream().mapToInt(e -> e.getItem().getCount()).sum();
                for (int k = 0; k < found.size(); k++) {
                    var e = found.get(k);
                    e.setPos(at.getX() + 0.5 + k * 0.6, at.getY(), at.getZ() + 1.5);
                    e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    e.setPickUpDelay(32767);
                    e.setCustomName(net.minecraft.network.chat.Component.literal(e.getItem().getHoverName().getString() + ": " + n + " ks"));
                    e.setCustomNameVisible(true);
                }
            }
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        });
        waitTicks(20);
        look(0.5, 0, 9.5, 180, 8);
        waitTicks(10);
        shot("kusy/2_po", "Z každého padol jeden kus", "world", null, null);
        finish();
    }

    private void livingScript() {
        cbWindow();
        BlockPos o = new BlockPos(0, -60, 0);
        command("gamemode spectator @a", "time set 5000", "forceload add -48 -48 47 63");
        waitTicks(40);
        var site = new sk.realms.economy.world.VenueData.Site[1];
        server(srv -> site[0] = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), "banka4", "", "Zlatý dukát", srv.getPlayerList().getPlayers().getFirst().getUUID().toString(), o, Direction.SOUTH));
        look(0.5, 3.4, 9.3, 180, 9);
        until("návštevníci", mc -> sk.realms.economy.world.VenueLife.inside(site[0]) >= 5);
        client("mená", mc -> mc.options.hideGui = false);
        waitTicks(200);
        shot("zive/01_hala", "Banka cez deň: ľudia chodia k prepážkam", "world", null, null);
        server(srv -> {
            var level = srv.overworld();
            var v = level.getEntitiesOfClass(sk.realms.economy.content.VenueVisitor.class, new net.minecraft.world.phys.AABB(o).inflate(20), e -> e.getCustomName() != null).stream()
                    .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(0.5, -58, 5))).orElseThrow();
            Vec3 cam = v.position().add(Vec3.directionFromRotation(0, v.yBodyRot + 125).scale(2.6)).add(0, .5, 0);
            Vec3 d = v.position().subtract(cam);
            srv.getPlayerList().getPlayers().getFirst().teleportTo(level, cam.x, cam.y, cam.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 0, false);
        });
        waitTicks(12);
        shot("zive/02_prepazka", "Pri prepážke", "world", null, null);
        client("bez panela", mc -> mc.options.hideGui = true);
        look(0, 7, 38, 180, 2);
        shot("zive/03_den", "Vchod cez deň", "world", null, null);
        command("time set 14500");
        waitTicks(160);
        shot("zive/04_noc", "Večer sa zhasne a zamkne", "world", null, null);
        look(0.5, 3.4, 9.3, 180, 9);
        shot("zive/05_hala_noc", "Hala v noci", "world", null, null);
        command("time set 5000", "gamemode creative @a");
        client("panel", mc -> mc.options.hideGui = false);
        look(4.5, 2, 10, 180, 0);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (String n : List.of("Kamos_Peto", "Zuzka2010")) sk.realms.economy.world.VenueAccess.handle(p, site[0], new sk.realms.economy.net.BuildingRequest(0, sk.realms.economy.net.BuildingRequest.ADD, n));
            sk.realms.economy.world.VenueAccess.handle(p, site[0], new sk.realms.economy.net.BuildingRequest(0, sk.realms.economy.net.BuildingRequest.PIN, "4271"));
            sk.realms.economy.menu.BuildingMenu.open(p, site[0]);
        });
        until("správa budovy", mc -> mc.screen instanceof sk.realms.economy.client.BuildingScreen b && b.getMenu().view() != null);
        waitTicks(10);
        guiShot("zive", "06_prevadzka", "Správa budovy: prevádzka", null, null);
        tab(1);
        guiShot("zive", "07_pristup", "Správa budovy: prístup", null, null);
        tab(2);
        guiShot("zive", "08_zaznam", "Správa budovy: záznam", null, null);
        BlockPos lab = new BlockPos(60, -60, 0);
        server(srv -> {
            var level = srv.overworld();
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.closeContainer();
            for (int x = -3; x <= 3; x++) for (int y = 0; y < 4; y++) level.setBlockAndUpdate(lab.offset(x, y, 0), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
            var door = net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.NORTH);
            level.setBlock(lab, door, 2 | 16);
            level.setBlock(lab.above(), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
            level.setBlockAndUpdate(lab.offset(1, 1, 1), sk.realms.economy.content.BuildingContent.PIN_LOCK.get().defaultBlockState());
            sk.realms.economy.world.FittingService.lockPlaced(p, lab.offset(1, 1, 1));
        });
        look(61.6, 0, 3, 165, 8);
        shot("zive/09_zamok", "PIN zámok pri železných dverách", "world", null, null);
        server(srv -> sk.realms.economy.world.FittingService.lock(srv.getPlayerList().getPlayers().getFirst(), lab.offset(1, 1, 1)));
        until("klávesnica", mc -> mc.screen instanceof sk.realms.economy.client.PinScreen);
        client("číslice", mc -> {
            for (int d : new int[] {4, 2, 7}) ((sk.realms.economy.client.PinScreen) mc.screen).press(d);
        });
        guiShot("zive", "10_pin", "Klávesnica na PIN", null, null);
        client("posledná číslica", mc -> ((sk.realms.economy.client.PinScreen) mc.screen).press(1));
        until("zatvorené", mc -> mc.screen == null);
        server(srv -> sk.realms.economy.world.FittingService.lock(srv.getPlayerList().getPlayers().getFirst(), lab.offset(1, 1, 1)));
        until("klávesnica", mc -> mc.screen instanceof sk.realms.economy.client.PinScreen);
        client("číslice", mc -> {
            for (int d : new int[] {4, 2, 7, 1}) ((sk.realms.economy.client.PinScreen) mc.screen).press(d);
        });
        waitTicks(12);
        shot("zive/11_otvorene", "Správny kód otvoril dvere", "world", null, null);
        server(srv -> {
            var level = srv.overworld();
            BlockPos at = lab.offset(3, 0, 2);
            var shelf = sk.realms.economy.content.VenueContent.SET.get("biz_shelf").get();
            for (int part : shelf.part().getPossibleValues()) if (shelf.kind(shelf.defaultBlockState().setValue(shelf.part(), part)) != null) level.setBlockAndUpdate(at, shelf.defaultBlockState().setValue(shelf.part(), part));
            level.getBlockState(at).useWithoutItem(level, srv.getPlayerList().getPlayers().getFirst(), new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
            var menu = srv.getPlayerList().getPlayers().getFirst().containerMenu;
            var items = List.of(net.minecraft.world.item.Items.GOLD_INGOT, net.minecraft.world.item.Items.WRITABLE_BOOK, net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.MAP);
            for (int i = 0; i < items.size(); i++) menu.getSlot(i * 2).set(new ItemStack(items.get(i), i == 1 ? 1 : 12));
        });
        until("regál", mc -> mc.screen instanceof sk.realms.economy.client.StorageScreen);
        guiShot("zive", "12_regal", "Regál je skutočný sklad", null, null);
        finish();
    }

    private void hubScript() {
        cbWindow();
        server(ReviewCapture::commerceState);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            EconomyState state = EconomyService.state(srv);
            state.ledger().transfer(sk.realms.economy.core.TxType.NPC_SEED, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 2_000_000, "review", null, 0, 0);
            review(state, p, "Banka Tatra", sk.realms.economy.core.company.CompanyType.BANK, sk.realms.economy.core.company.LegalForm.JOINT_STOCK, 1_800_000);
            sk.realms.economy.world.PlayerBankService.wire(srv);
        });
        command("tp @a 400 -60 400 0 0", "gamemode creative @a");
        waitTicks(40);
        hubOpen();
        hub(s -> { s.open("firms"); s.pickFirm(0); });
        guiShot("hub", "bank", "Zápisník: moje firmy, vybraná banka", null, "Hráč stlačí B kdekoľvek vo svete");
        for (int i = 0; i < 4; i++) {
            int n = i;
            hub(s -> {
                var firms = s.getMenu().view().firms;
                if (n < firms.size() && firms.get(n).name().equals("U troch klasov")) s.pickFirm(n);
            });
        }
        guiShot("hub", "bakery", "Zápisník: pekáreň s predajňou", null, "Hráč klikne na pekáreň");
        hub(s -> s.open("money"));
        guiShot("hub", "money", "Zápisník: moje peniaze", null, "Hráč klikne na záložku Moje peniaze");
        hub(s -> s.pickTrend(0, 0));
        guiShot("hub", "market_city", "Trh: vývoj mesta (cenová hladina, sadzba, práca)", null, "Hráč klikne na záložku Trh");
        hub(s -> s.pickTrend(1, 0));
        guiShot("hub", "market_goods", "Trh: vývoj ceny tovaru", null, "Hráč klikne „Tovar“");
        hub(s -> s.pickTrend(2, 0));
        guiShot("hub", "market_stocks", "Trh: vývoj akcií", null, "Hráč klikne „Akcie“");
        client("otvoriť firmu", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.FIRM, ((sk.realms.economy.client.HubScreen) mc.screen).getMenu().view().firms.getFirst().id()));
        until("karta firmy", mc -> mc.screen instanceof sk.realms.economy.client.CompanyScreen s && s.getMenu().snapshot() != null && s.getMenu().snapshot().detail() != null);
        waitTicks(15);
        guiShot("hub", "firm", "Karta firmy otvorená zo zápisníka", null, "Hráč stlačí „Riadiť firmu“");
        hubOpen();
        client("otvoriť banku", mc -> {
            var firm = ((sk.realms.economy.client.HubScreen) mc.screen).getMenu().view().firms.stream().filter(f -> f.name().equals("Banka Tatra")).findFirst().orElseThrow();
            sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.BANK, firm.id());
        });
        until("vlastná banka", mc -> mc.screen instanceof sk.realms.economy.client.PlayerBankScreen s && s.getMenu().snapshot() != null);
        waitTicks(15);
        guiShot("hub", "own_bank", "Vlastná banka otvorená zo zápisníka", null, null);
        hubOpen();
        client("otvoriť predajňu", mc -> {
            var firm = ((sk.realms.economy.client.HubScreen) mc.screen).getMenu().view().firms.stream().filter(f -> f.name().equals("U troch klasov")).findFirst().orElseThrow();
            sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.SHOP, firm.id());
        });
        until("predajňa", mc -> mc.screen instanceof sk.realms.economy.client.CommerceScreen s && s.getMenu().view() != null);
        waitTicks(15);
        guiShot("hub", "shop", "Predajňa otvorená zo zápisníka", null, null);
        finish();
    }

    /** Skutočné dvere v centrálnej banke a v štyroch stavbách podnikov. */
    private void doorScript() {
        cbWindow();
        command("gamemode spectator @a", "time set 6000");
        BlockPos cb = new BlockPos(0, -60, 0), venue = new BlockPos(100, -60, 0);
        server(srv -> sk.realms.economy.world.CentralBankSite.buildNow(srv.overworld(), cb));
        doors("cb", "Centrálna banka", cb);
        for (String v : List.of("banka4", "investicna3", "investicna5", "poistovna4")) {
            command("tp @a 100 -50 30 180 10");
            siteBuild(v, venue, Direction.SOUTH);
            doors(v, v, venue);
        }
        finish();
    }

    private void hubOpen() {
        client("zavrieť", mc -> mc.player.closeContainer());
        client("zápisník", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.HUB, ""));
        until("zápisník", mc -> mc.screen instanceof sk.realms.economy.client.HubScreen s && s.getMenu().view() != null);
        waitTicks(10);
    }

    private void hub(Consumer<sk.realms.economy.client.HubScreen> action) {
        client("zápisník", mc -> action.accept((sk.realms.economy.client.HubScreen) mc.screen));
        waitTicks(5);
    }

    /** Vchod zavretý a otvorený, pohľad spredu. */
    private void doors(String name, String title, BlockPos o) {
        command("tp @a " + o.getX() + " " + (o.getY() + 6) + " " + (o.getZ() + 40) + " 180 5");
        waitTicks(80);
        for (boolean open : new boolean[]{false, true}) {
            server(srv -> {
                var level = srv.overworld();
                BlockPos front = null;
                for (BlockPos q : BlockPos.betweenClosed(o.offset(-20, 0, -40), o.offset(20, 8, 40))) {
                    var state = level.getBlockState(q);
                    if (!(state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock door) || state.getValue(net.minecraft.world.level.block.DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) continue;
                    if (front == null || q.getZ() > front.getZ() || q.getZ() == front.getZ() && Math.abs(q.getX() - o.getX()) < Math.abs(front.getX() - o.getX())) front = q.immutable();
                }
                if (front == null) throw new IllegalStateException(name + " nemá dvere");
                for (BlockPos q : BlockPos.betweenClosed(front.offset(-12, 0, 0), front.offset(12, 0, 0))) {
                    if (level.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.DoorBlock door) door.setOpen(null, level, level.getBlockState(q), q.immutable(), open);
                }
                srv.getPlayerList().getPlayers().getFirst().teleportTo(level, front.getX() + 2.5, front.getY() + 0.9, front.getZ() + 6.5, java.util.Set.of(), 165, 2, false);
            });
            waitTicks(30);
            shot("dvere/" + name + (open ? "_otvorene" : "_zatvorene"), title + (open ? ": dvere otvorené" : ": dvere zatvorené"), "world", "realms_economy:venue_" + name, null);
        }
    }

    /** Stoličky a kreslá zblízka v centrálnej banke a v bankách hráča; s nábytkovými modmi v run-review/mods aj bez nich. */
    private void seatScript() {
        cbWindow();
        command("gamemode spectator @a", "time set 6000", "forceload add -64 -64 63 63");
        waitTicks(40);
        BlockPos o = new BlockPos(0, -60, 0);
        server(srv -> sk.realms.economy.world.CentralBankSite.buildNow(srv.overworld(), o));
        waitTicks(40);
        var cb = sk.realms.economy.world.CentralBankPlan.get();
        seats("cb", cb.pos, cb.state, 6);
        look(-3.4, 12.2, -9.6, 230, 28);
        shot("sedenie/cb_office", "Pracovňa guvernéra", "world", null, null);
        server(srv -> srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), "kill @e[type=!player]"));
        for (int y = -66; y < 0; y += 10) command("fill -30 " + y + " -32 30 " + (y + 9) + " 32 air");
        for (String v : List.of("banka1", "banka4")) {
            var plan = sk.realms.economy.world.VenuePlan.get(v);
            var site = new sk.realms.economy.world.VenueData.Site[1];
            server(srv -> site[0] = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), v, "", "Zlatý dukát", srv.getPlayerList().getPlayers().getFirst().getUUID().toString(), o, Direction.SOUTH));
            waitTicks(30);
            seats(v, plan.pos, plan.state, 5);
            server(srv -> sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]));
        }
        finish();
    }

    private void seats(String name, BlockPos[] pos, net.minecraft.world.level.block.state.BlockState[] state, int most) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < pos.length; i++) {
            if (state[i].getBlock() instanceof sk.realms.economy.content.VenueBlock b && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath().equals("biz_seat") && b.kind(state[i]) != null) all.add(i);
        }
        for (int n = 0; n < Math.min(most, all.size()); n++) {
            int i = all.get(n * all.size() / Math.min(most, all.size()));
            Direction d = state[i].getValue(sk.realms.economy.content.VenueBlock.FACING), side = d.getClockWise();
            double x = pos[i].getX() + .5 + d.getStepX() * 2.4 + side.getStepX() * 1.1, z = pos[i].getZ() + .5 + d.getStepZ() * 2.4 + side.getStepZ() * 1.1;
            look(x, pos[i].getY() + 2.1, z, (float) Math.toDegrees(Math.atan2(-(pos[i].getX() + .5 - x), pos[i].getZ() + .5 - z)), 32);
            shot("sedenie/" + name + "_" + n, name + " " + pos[i].toShortString() + " " + state[i], "world", null, null);
        }
    }

    /** Prehliadka budov podnikov: kontrola po skutočných tvaroch blokov (run-review/prehliadka.txt) a snímky zvonka aj každého poschodia. REVIEW_VENUES = len niektoré, REVIEW_CHECK_ONLY=1 = bez snímok, REVIEW_PICTURES=1 = len obrázok do výberu budov (tools/art/podniky/obrazky.py). */
    private void inspectScript() {
        cbWindow();
        command("gamemode spectator @a", "time set 5000", "gamerule advance_time false", "forceload add -64 -64 63 63");
        waitTicks(40);
        String only = System.getenv().getOrDefault("REVIEW_VENUES", "");
        StringBuilder text = new StringBuilder();
        BlockPos o = new BlockPos(0, -60, 0);
        for (var info : sk.realms.economy.world.VenuePlan.all()) {
            if (!only.isBlank() && !List.of(only.split(",")).contains(info.id())) continue;
            var site = new sk.realms.economy.world.VenueData.Site[1];
            server(srv -> site[0] = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), info.id(), "", "Zlatý dukát", srv.getPlayerList().getPlayers().getFirst().getUUID().toString(), o, Direction.SOUTH));
            waitTicks(30);
            if (System.getenv("REVIEW_CHECK_ONLY") != null) {
                server(srv -> {
                    text.append(sk.realms.economy.dev.VenueAudit.run(srv.overworld(), site[0])).append('\n');
                    sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]);
                });
                continue;
            }
            double far = Math.max(info.width(), info.top() * 1.05) * .75 + 9;
            look(far * .62 + .5, info.top() * .55 + 2, info.z1() + far * .8, 143, 14);
            if (System.getenv("REVIEW_PICTURES") != null) {
                client("zorný uhol", mc -> mc.options.fov().set(48));
                waitTicks(20);
                shot("podniky/" + info.id() + "/ext", info.id(), "world", null, null);
                server(srv -> sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]));
                continue;
            }
            shot("prehliadka/" + info.id() + "_a", info.id(), "world", null, null);
            look(-far * .62 + .5, info.top() * .6 + 4, info.z0() - far * .8, -37, 18);
            shot("prehliadka/" + info.id() + "_b", info.id() + " zozadu", "world", null, null);
            boolean[] ready = {false};
            server(srv -> {
                var report = sk.realms.economy.dev.VenueAudit.run(srv.overworld(), site[0]);
                text.append(report).append('\n');
                srv.execute(() -> Minecraft.getInstance().execute(() -> {
                    List<Step> rest = new ArrayList<>(steps);
                    steps.clear();
                    int n = 0;
                    for (BlockPos v : report.views()) {
                        float yaw = sk.realms.economy.dev.VenueAudit.yaw(srv.overworld(), o.offset(v));
                        look(v.getX() + .5, v.getY() + .5, v.getZ() + .5, yaw, 12);
                        shot("prehliadka/" + info.id() + "_v" + n++, info.id() + " výška " + v.getY(), "world", null, null);
                    }
                    steps.addAll(rest);
                    ready[0] = true;
                }));
            });
            until("kontrola", mc -> ready[0]);
            server(srv -> {
                sk.realms.economy.world.VenueSite.razeNow(srv.overworld(), site[0]);
            });
        }
        server(srv -> {
            try {
                Files.writeString(Path.of("prehliadka.txt"), text);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        finish();
    }

    /** Chrám Fortúny (docs/economy/59): kasino = všetko, kasino_dom = len stavba a miestnosti, kasino_okna = len okná. */
    private void casinoScript(String scene) {
        cbWindow();
        boolean moves = scene.equals("kasino_pohyb"), house = !scene.equals("kasino_okna") && !moves, windows = !scene.equals("kasino_dom") && !moves;
        command("gamemode spectator @a", "time set 5000", "gamerule advance_time false", "forceload add -64 -64 63 63");
        waitTicks(40);
        BlockPos o = new BlockPos(0, -40, 0);
        // Rovina okolo chrámu o 20 vyššie, aby sa pod ňu zmestil suterén.
        server(srv -> {
            var level = srv.overworld();
            for (BlockPos q : BlockPos.betweenClosed(-60, -41, -50, 60, -41, 60)) level.setBlock(q, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(-24, -57, -28, 24, -42, 26)) level.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        });
        waitTicks(20);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.CasinoService.state(srv).founder = p.getUUID().toString();
            var site = sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), "kasino1", "casino:house", "Chrám Fortúny", p.getUUID().toString(), o, Direction.SOUTH);
            if (!sk.realms.economy.world.CasinoService.state(srv).founded) sk.realms.economy.world.CasinoHouse.finish(srv.overworld(), site);
        });
        waitTicks(60);
        if (house) {
            Object[][] views = {{"von_den", .5, 9., 46., 180f, -4f}, {"von_sikmo", 36., 16., 42., 139f, 10f}, {"zozadu", -36., 22., -46., -38f, 18f}};
            for (Object[] v : views) casinoLook(o, v);
            command("time set 14500");
            waitTicks(30);
            casinoLook(o, new Object[] {"von_noc", .5, 7., 40., 180f, -7f});
            Object[][] rooms = {{"recepcia", 3.5, 5., 9.2, 125f, 12f}, {"recepcia_schody", -5.5, 5., 9., -100f, 5f}, {"sala", .5, 6.5, 3.2, 180f, 12f}, {"sala_zhora", .5, 13., 3.8, 180f, 28f}, {"sala_spat", .5, 11.5, -14., 0f, 18f},
                    {"automaty", -9.2, 5., 2., 160f, 6f}, {"vip", -9.5, 12., 2.5, 150f, 14f}, {"bar", -2.5, 12., 5.5, 70f, 14f}, {"salon", 9.6, 12., 2.6, -150f, 14f}, {"brana", .5, 5., -10., 180f, 0f}};
            for (Object[] v : rooms) casinoLook(o, v);
            // Večer s hosťami: ľudia prídu, keď je hráč pri budove.
            server(srv -> sk.realms.economy.world.VenueLife.forget(sk.realms.economy.world.CasinoHouse.site(srv)));
            look(.5, o.getY() + 66, 3.2, 180f, 12f);
            waitTicks(200);
            for (Object[] v : new Object[][] {{"vecer_sala", .5, 6.5, 3.2, 180f, 12f}, {"vecer_stol", -.5, 5.2, 2.6, 125f, 22f}, {"vecer_vip", -9.5, 12., 2.5, 150f, 14f}}) casinoLook(o, v);
            server(srv -> {
                sk.realms.economy.api.CasinoApi.dare(srv, true);
                sk.realms.economy.world.VenueLife.forget(sk.realms.economy.world.CasinoHouse.site(srv));
            });
            look(.5, o.getY() + 60 - 5, -14.5, 0f, 12f);
            waitTicks(200);
            for (Object[] v : new Object[][] {{"brana_otvorena", .5, 5., -10., 180f, 0f}, {"allin", .5, -6., -11.5, 0f, 12f}, {"allin_schody", 12.5, -4.2, -17., 25f, 18f}, {"allin_bar", .5, -8.5, 2., 180f, 8f}, {"allin_tron", .5, -8.6, 2.5, 0f, 4f}, {"allin_kut", -12., -7., 9., -130f, 14f}}) casinoLook(o, v);
            server(srv -> sk.realms.economy.dev.VenueAudit.run(srv.overworld(), sk.realms.economy.world.CasinoHouse.site(srv)).toString().lines().forEach(l -> RealmsEconomy.LOGGER.info("[review] kontrola {}", l)));
        }
        if (scene.equals("kasino_pohyb")) casinoFilms(o);
        if (windows) casinoWindows(o);
    }

    private void casinoLook(BlockPos o, Object[] v) {
        look((double) v[1], o.getY() + 60 + (double) v[2], (double) v[3], (float) v[4], (float) v[5]);
        waitTicks(12);
        shot("kasino/" + v[0], (String) v[0], "world", null, null);
    }

    /** Pohyby do videa: Dare na tróne, automaty, ruleta a koleso s hosťami. */
    private void casinoFilms(BlockPos o) {
        command("time set 14500");
        server(srv -> {
            sk.realms.economy.api.CasinoApi.dare(srv, true);
            sk.realms.economy.world.VenueLife.forget(sk.realms.economy.world.CasinoHouse.site(srv));
        });
        look(.5, o.getY() + 60 - 6, -10.5, 0f, 12f);
        waitTicks(160);
        command("tick rate 8");
        if ("hrac".equals(System.getenv("REVIEW_FILM"))) {
            casinoStroll(o);
            return;
        }
        look(.5, o.getY() + 60 - 7.6, 4.2, 0f, 7f);
        waitTicks(15);
        for (var a : List.of(sk.realms.economy.content.DareEntity.Act.PIJE, sk.realms.economy.content.DareEntity.Act.SMIECH, sk.realms.economy.content.DareEntity.Act.MINCA, sk.realms.economy.content.DareEntity.Act.OSLAVA, sk.realms.economy.content.DareEntity.Act.OPITY)) {
            server(srv -> sk.realms.economy.world.DareService.perform(a));
            film("dare_" + a.name().toLowerCase(Locale.ROOT), a.ticks > 0 ? a.ticks + 6 : 90);
        }
        look(.5, o.getY() + 60 - 6, -11.5, 0f, 14f);
        waitTicks(15);
        film("allin", 240);
        casinoStroll(o);
        look(-9.2, o.getY() + 60 + 5, 2., 125f, 8f);
        waitTicks(60);
        film("automaty", 200);
        look(-1.2, o.getY() + 60 + 5.6, 2.4, 135f, 24f);
        waitTicks(15);
        film("ruleta", 200);
        command("tick rate 20");
    }

    /** Dare vstane a ide tancovať ku kolesu, hráč hrá na automate a pri rulete, potom Dare chodí za ním. */
    private void casinoStroll(BlockPos o) {
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 400_000, "review", null, 0, 0);
            sk.realms.economy.world.CasinoService.openOwner(p);
            var menu = (sk.realms.economy.menu.CasinoMenu) p.containerMenu;
            menu.handle(p, new sk.realms.economy.net.CasinoRequest(menu.containerId, sk.realms.economy.net.CasinoRequest.FILL, "", 0, 300_000));
            p.closeContainer();
        });
        look(-1.5, o.getY() + 60 - 7.4, -8.6, 0f, 14f);
        waitTicks(15);
        server(srv -> sk.realms.economy.world.DareService.stroll());
        film("dare_ide", 300);
        command("tick rate 20", "gamemode creative @a", "effect clear @a");
        casinoPlay(o, sk.realms.economy.content.CasinoBlock.Piece.SLOTS_GRAPE, sk.realms.economy.menu.CasinoMenu.Kind.SLOTS, "hrac_automat", 70);
        casinoPlay(o, sk.realms.economy.content.CasinoBlock.Piece.WHEEL, sk.realms.economy.menu.CasinoMenu.Kind.ROULETTE, "hrac_koleso", 170);
        // Dare sedí a vidí, ako hráč dohral: privíta ho a zareaguje na výsledok.
        server(srv -> sk.realms.economy.world.DareService.perform(sk.realms.economy.content.DareEntity.Act.SEDI));
        casinoPlay(o, sk.realms.economy.content.CasinoBlock.Piece.WHEEL, sk.realms.economy.menu.CasinoMenu.Kind.ROULETTE, "hrac_koleso_2", 20);
        client("oči", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        look(1.6, o.getY() + 60 - 7.6, 4.2, 14f, 4f);
        command("tick rate 8");
        film("dare_reaguje", 190);
        command("tick rate 20");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.stopRiding();
            p.teleportTo(o.getX() + .5, o.getY() + 3, o.getZ() - 12.5);
            sk.realms.economy.api.CasinoApi.dare(srv, false);
        });
        waitTicks(40);
        client("chôdza", mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.player.setYRot(0);
            mc.player.setXRot(8);
        });
        command("tick rate 8");
        client("vpred", mc -> mc.options.keyUp.setDown(true));
        film("dare_za_mnou", 90);
        client("stoj", mc -> mc.options.keyUp.setDown(false));
        film("dare_pri_mne", 60);
        client("kamera", mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server(srv -> {
            sk.realms.economy.api.CasinoApi.dare(srv, true);
            sk.realms.economy.world.VenueLife.forget(sk.realms.economy.world.CasinoHouse.site(srv));
        });
        command("gamemode spectator @a");
        waitTicks(30);
    }

    /** Hráč naozaj zahrá pri danom kuse; okno sa hneď zavrie, aby bolo vidieť postavu. */
    private void casinoPlay(BlockPos o, sk.realms.economy.content.CasinoBlock.Piece piece, sk.realms.economy.menu.CasinoMenu.Kind kind, String name, int frames) {
        BlockPos[] at = {null};
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-14, -13, -18), o.offset(14, 6, 10))) {
                var s = srv.overworld().getBlockState(q);
                if (at[0] == null && s.getBlock() instanceof sk.realms.economy.content.CasinoBlock b && b.piece == piece && b.part(s) == b.piece.core()) at[0] = q.immutable();
            }
            Direction f = srv.overworld().getBlockState(at[0]).getValue(sk.realms.economy.content.CasinoBlock.FACING);
            p.stopRiding();
            BlockPos to = at[0].relative(f, piece == sk.realms.economy.content.CasinoBlock.Piece.WHEEL ? 5 : 1);
            if (piece.slots()) sk.realms.economy.content.CentralSeat.sit(p, to);
            else p.teleportTo(to.getX() + .5, to.getY(), to.getZ() + .5);
        });
        waitTicks(10);
        client("pohľad", mc -> {
            Direction f = mc.level.getBlockState(at[0]).getValue(sk.realms.economy.content.CasinoBlock.FACING);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(f.getOpposite().toYRot() - 38);
            mc.player.setYBodyRot(f.getOpposite().toYRot());
            mc.player.setXRot(18);
        });
        command("tick rate 8");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var where = srv.overworld().getBlockState(at[0]).getValue(sk.realms.economy.content.CasinoBlock.HALL).section();
            sk.realms.economy.menu.CasinoMenu.open(p, kind, where, at[0]);
            var out = ((sk.realms.economy.menu.CasinoMenu) p.containerMenu);
            out.handle(p, new sk.realms.economy.net.CasinoRequest(out.containerId, piece.slots() ? sk.realms.economy.net.CasinoRequest.PULL : sk.realms.economy.net.CasinoRequest.SPIN, "", 39, 10));
            RealmsEconomy.LOGGER.info("[review] {} výsledok {}", name, sk.realms.economy.world.CasinoService.state(srv).played);
            p.closeContainer();
        });
        film(name, frames);
        command("tick rate 20");
    }

    private void casinoWindows(BlockPos o) {
        command("gamemode creative @a", "time set 6000", "effect clear @a");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.teleportTo(o.getX() + .5, o.getY() + 3, o.getZ() + 2.5);
            var ledger = EconomyService.state(srv).ledger();
            String me = EconomyService.account(p).id();
            ledger.transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, me, 150_000, "review", null, 0, 0);
        });
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.CasinoService.openOwner(p);
            ((sk.realms.economy.menu.CasinoMenu) p.containerMenu).handle(p, new sk.realms.economy.net.CasinoRequest(p.containerMenu.containerId, sk.realms.economy.net.CasinoRequest.FILL, "", 0, 84_000));
            srv.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "pretoc 6");
        });
        waitTicks(200);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.OWNER, 0, o);
        String[] tabs = {"prehlad", "vyhry", "sekcie", "podnikanie", "hostia", "dare"};
        for (int i = 0; i < tabs.length; i++) casinoTab(tabs[i], i);
        client("hlavná výhra", mc -> casinoClick(mc, 100, 53 + 4 * 27 + 8));
        casinoTab("vyhry_hlavna", 1, 100, 53 + 4 * 27 + 8);
        casinoTab("vyhry_automaty", 1, 100, 53 + 3 * 27 + 8);
        casinoTab("sekcie_vip", 2, 100, 53 + 27 + 8);
        casinoTab("podnikanie_majetok", 3, 100, 53 + 22 + 8);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.DESK, 0, o);
        casinoTab("recepcia_majetok", 0);
        casinoTab("recepcia_pozicka", 1);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.ROULETTE, 0, o);
        casinoTab("ruleta", 0);
        casinoSend(sk.realms.economy.net.CasinoRequest.SPIN, 39, 50);
        waitTicks(25);
        casinoTab("ruleta_toci", 0);
        waitTicks(90);
        casinoTab("ruleta_vysledok", 0);
        for (int i = 0; i < 5; i++) casinoSend(sk.realms.economy.net.CasinoRequest.SPIN, 7 * i, 5);
        waitTicks(95);
        casinoTab("ruleta_pravidla", 1);
        casinoTab("ruleta_moje", 2);
        command("effect give @a minecraft:luck 600 0 true");
        waitTicks(5);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.ROULETTE, 0, o);
        casinoTab("ruleta_stastie", 0);
        command("effect clear @a", "effect give @a minecraft:unluck 600 0 true");
        waitTicks(5);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.ROULETTE, 0, o);
        casinoTab("ruleta_smola", 0);
        command("effect clear @a");
        waitTicks(5);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.SLOTS, 0, o);
        casinoTab("automat", 0);
        casinoSend(sk.realms.economy.net.CasinoRequest.PULL, 0, 10);
        waitTicks(60);
        casinoTab("automat_vysledok", 0);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.BLACKJACK, 0, o);
        casinoTab("blackjack_stavka", 0);
        casinoSend(sk.realms.economy.net.CasinoRequest.DEAL, 0, 50);
        casinoTab("blackjack", 0);
        casinoSend(sk.realms.economy.net.CasinoRequest.STAND, 0, 0);
        casinoTab("blackjack_koniec", 0);
        casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind.POKER, 0, o);
        casinoTab("poker_stavka", 0);
        casinoSend(sk.realms.economy.net.CasinoRequest.SIT, 0, 10);
        casinoTab("poker", 0);
        for (int i = 0; i < 2; i++) casinoSend(sk.realms.economy.net.CasinoRequest.MOVE, 1, 0);
        casinoTab("poker_stol", 0);
        for (int i = 0; i < 8; i++) casinoSend(sk.realms.economy.net.CasinoRequest.MOVE, 1, 0);
        casinoTab("poker_koniec", 0);
        casinoTab("poker_pravidla", 1);
        client("zavrieť", mc -> mc.player.closeContainer());
    }

    private void casinoOpen(sk.realms.economy.menu.CasinoMenu.Kind kind, int section, BlockPos o) {
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.menu.CasinoMenu.open(p, kind, sk.realms.economy.casino.CasinoState.Section.values()[section], o.offset(-5, 3, -1));
        });
        until("okno " + kind, mc -> mc.screen instanceof sk.realms.economy.client.CasinoScreen s && s.getMenu().kind() == kind && s.getMenu().view() != null);
        waitTicks(6);
    }

    /** Pošle akciu tak, ako keby hráč klikol. */
    private void casinoSend(int action, int a, long amount) {
        client("akcia " + action, mc -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new sk.realms.economy.net.CasinoRequest(mc.player.containerMenu.containerId, action, "", a, amount)));
        waitTicks(6);
    }

    private static void casinoClick(Minecraft mc, int x, int y) {
        var s = (sk.realms.economy.client.CasinoScreen) mc.screen;
        s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(s.getGuiLeft() + x, s.getGuiTop() + y, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    private void casinoTab(String name, int tab, int... click) {
        client("záložka " + name, mc -> ((sk.realms.economy.client.CasinoScreen) mc.screen).selectTab(tab));
        waitTicks(5);
        if (click.length > 0) {
            client("klik", mc -> casinoClick(mc, click[0], click[1]));
            waitTicks(5);
        }
        guiShot("casino", name, name, null, null);
    }

    private void cbWindow() {
        client("veľkosť okna", mc -> {
            String[] size = System.getenv().getOrDefault("REVIEW_SIZE", "1280x720").split("x");
            mc.getWindow().setWindowed(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
            mc.options.hideGui = true;
            mc.options.renderDistance().set(10);
        });
        waitTicks(10);
    }

    private void cbUse(BlockPos pos, sk.realms.economy.content.CentralBlock.Role role) {
        server(srv -> sk.realms.economy.world.CentralBankService.use(srv.getPlayerList().getPlayers().getFirst(), pos, role));
    }

    private void cbGui(BlockPos pos, sk.realms.economy.content.CentralBlock.Role role, String name, String title, int tab) {
        cbUse(pos, role);
        until("okno " + name, mc -> mc.screen instanceof sk.realms.economy.client.ui.FramedScreen<?>);
        if (role == sk.realms.economy.content.CentralBlock.Role.EXCHANGE) client("vložiť 100 €", mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 28, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player));
        waitTicks(12);
        guiShot(name, "open", title, null, null);
        if (role != sk.realms.economy.content.CentralBlock.Role.BOX) client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
    }

    /** Peniaze na účte, bankovky v ruke a štyri rozhodnutia o sadzbe. */
    private void cbMoney() {
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var state = EconomyService.state(srv);
            state.ledger().transfer(sk.realms.economy.core.TxType.NPC_SEED, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 2_400, "review", null, 0, 0);
            p.getInventory().setItem(0, new ItemStack(EconomyContent.BANKNOTE_100.get(), 3));
            p.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 5));
            int[] change = {60, 95, 30, -20};
            for (int i = 0; i < change.length; i++) state.centralBank().reviewRate(state.events(), 7L * (i + 1), change[i], sk.realms.economy.config.EconomyConfig.rateRules());
        });
    }

    /** Ekonomika mesta: 40 dní NPC ekonomiky, potom tlačidlo v pokladni CB a tri záložky. */
    private void npcScript() {
        server(srv -> {
            var state = EconomyService.state(srv);
            var city = sk.realms.economy.world.NpcService.city(srv);
            city.setRegistry(state.companies());
            long start = city.lastProcessedDay();
            for (long d = start + 1; d <= start + 36; d++) city.onNewDay(state.ledger(), state.events(), state.centralBank(), sk.realms.economy.config.NpcConfig.rules(), d);
        });
        BlockPos pos = new BlockPos(0, -60, 0);
        command("fill -2 -60 -3 2 -56 3 minecraft:air", "setblock 0 -60 0 " + EconomyContent.CENTRAL_BANK_COUNTER.getId() + "[facing=south]", "tp @a 0.5 -60 2.2 180 35");
        waitTicks(20);
        client("otvoriť pokladňu", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        until("obrazovka pokladne", mc -> mc.screen instanceof CounterScreen s && s.getMenu().snapshot() != null);
        waitTicks(10);
        guiShot("central_bank_counter", "city_button", "Pokladňa CB s tlačidlom „Ekonomika mesta“", null, null);
        client("ekonomika mesta", mc -> sk.realms.economy.client.CityScreen.request());
        until("obrazovka mesta", mc -> mc.screen instanceof sk.realms.economy.client.CityScreen);
        waitTicks(10);
        guiShot("city", "households", "Domácnosti podľa vzdelania (4 stupne), trh práce mesta a graf za 30 dní", null, "Hráč klikne „Ekonomika mesta“");
        client("záložka banky", mc -> ((sk.realms.economy.client.CityScreen) mc.screen).setTab(1));
        guiShot("city", "banks", "Banky: Mestská a Kupecká banka, podiely vkladov, ako si ľudia vyberajú", null, "Hráč klikne „Banky“");
        client("záložka firmy", mc -> ((sk.realms.economy.client.CityScreen) mc.screen).setTab(2));
        guiShot("city", "firms", "Firmy: 8 firiem mesta, odvetvie a typ, ľudia, cena, zisk za 7 dní", null, "Hráč klikne „Firmy“");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Prerábka miezd: trh práce na obrazovke mesta a výber stupňa vzdelania pri prijímaní ľudí. */
    private void wagesScript() {
        npcScript();
        waitTicks(10);
        BlockPos pos = new BlockPos(0, -60, 0);
        Identifier id = sk.realms.economy.content.CompanyContent.COMPANY_REGISTRY.getId();
        command("fill -3 -60 -3 3 -56 3 minecraft:air", "setblock 0 -60 0 " + id + "[facing=south]",
                "setblock 0 -59 0 " + id + "[facing=south,half=upper]");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            EconomyState st = EconomyService.state(srv);
            st.ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE,
                    EconomyService.account(p).id(), 200_000, "", "", 0, 0);
            review(st, p, "Pekáreň U Šimona", sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC, 60_000);
            sk.realms.economy.core.company.Company c = sk.realms.economy.world.CompanyService.companiesOf(p).getFirst();
            var o = sk.realms.economy.world.CompanyService.setNpcWorkers(p, c.id(), 3, 1, st.companies().marketWage(1) * 115 / 100);
            if (!o.ok()) throw new IllegalStateException("workers: " + o.messageKey());
        });
        open(pos, "register firiem", sk.realms.economy.client.CompanyScreen.class);
        companyClient(s -> s.select(0));
        waitTicks(10);
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.STAFF));
        guiShot("company_registry", "staff", "Ľudia: stupeň vzdelania sa vyberá kliknutím, pod ním bežná mzda v meste a počet voľných ľudí", null, "Hráč klikne na záložku „Ľudia“");
        companyClient(s -> {
            s.setStaff("2", "");
            s.setStaffLevel(3);
        });
        guiShot("company_registry", "staff_expert", "Ľudia: po kliknutí na „Odborníci“ sa mzda predvyplní bežnou mzdou odborníka", null, "Hráč klikne „Odborníci“ a napíše 2");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Banka hráča: založená a.s. s licenciou, pobočka a bankomat, 5 týždňov NPC mesta, žiadosť o úver nad limit. */
    /** Spánok posúva ekonomiku (bod 7 z testovania): hráč si ľahne večer a ráno je ďalší ekonomický deň. */
    private void sleepCheck() {
        java.util.concurrent.atomic.AtomicLong before = new java.util.concurrent.atomic.AtomicLong(-1);
        client("zavrieť", mc -> mc.setScreen(null));
        command("gamerule advance_time true", "difficulty peaceful", "tp @a 300 -60 300 0 0", "time set 13000");
        waitTicks(40);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            BlockPos foot = new BlockPos(300, -60, 302);
            var bed = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH);
            srv.overworld().setBlockAndUpdate(foot, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
            srv.overworld().setBlockAndUpdate(foot.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            before.set(EconomyService.time(srv));
            var r = p.startSleepInBed(foot.south());
            RealmsEconomy.LOGGER.info("[review] spanok: ľahol si {}, čas ekonomiky {}", r.left().isEmpty(), before.get());
        });
        waitTicks(30);
        shot("gui/overenie/spanok_1", "Hráč spí", "gui", "realms_economy:overenie", null);
        // Ekonomika má vlastný čas: po prespatej noci musí poskočiť o noc, nielen o pár tickov.
        until("ráno po spánku", mc -> before.get() >= 0 && EconomyService.time(mc.getSingleplayerServer()) - before.get() > 8_000);
        waitTicks(40);
        client("deň", mc -> RealmsEconomy.LOGGER.info("[review] spanok: čas ekonomiky {} -> {}, deň {}", before.get(), EconomyService.time(mc.getSingleplayerServer()), EconomyService.day(mc.getSingleplayerServer())));
        shot("gui/overenie/spanok_2", "Ráno: ekonomika sa posunula o deň", "gui", "realms_economy:overenie", null);
        command("gamerule advance_time false", "time set 6000", "gamemode creative @a");
    }

    private void playerBankScript() {
        BlockPos branch = new BlockPos(0, -60, 0);
        BlockPos atm = new BlockPos(6, -60, 0);
        command("fill -3 -60 -3 9 -56 3 minecraft:air");
        server(srv -> {
            var state = EconomyService.state(srv);
            ServerPlayer player = srv.getPlayerList().getPlayers().getFirst();
            var acc = EconomyService.account(player);
            long day = EconomyService.day(srv);
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, acc.id(), 700_000)), "review", null, day, 0);
            var r = state.companies().found(new sk.realms.economy.core.company.FoundingRequest("Banka Tatra", sk.realms.economy.core.company.CompanyType.BANK,
                    sk.realms.economy.core.company.LegalForm.JOINT_STOCK, sk.realms.economy.core.company.OwnerKind.PLAYER,
                    player.getUUID().toString(), acc.id(), 600_000, "city", "city", "review-bank"), day, 0);
            if (!r.ok()) throw new IllegalStateException("Založenie banky: " + r.refusal());
            var city = sk.realms.economy.world.PlayerBankService.wire(srv);
            var bank = sk.realms.economy.world.PlayerBankService.ownedBy(player);
            sk.realms.economy.content.PlayerBankBranchBlock.placeAt(srv.overworld(), branch, Direction.SOUTH, bank.id(), bank.displayName());
            sk.realms.economy.content.PlayerBankAtmBlock.placeAt(srv.overworld(), atm, Direction.SOUTH, bank.id(), bank.displayName());
            var rules = sk.realms.economy.config.NpcConfig.rules();
            long start = city.lastProcessedDay();
            for (long d = start + 1; d <= start + 35; d++) {
                sk.realms.economy.world.PlayerBankService.wire(state, city, rules, d);
                city.onNewDay(state.ledger(), state.events(), state.centralBank(), rules, d);
            }
        });
        client("skryť HUD", mc -> mc.options.hideGui = true);
        Identifier branchId = sk.realms.economy.content.EconomyContent.PLAYER_BANK_BRANCH.getId();
        Identifier atmId = sk.realms.economy.content.EconomyContent.PLAYER_BANK_ATM.getId();
        view(branchId, "south", "Pobočka banky hráča (bordová prepážka so zlatom)", 0.5, 2.7, 180, 25);
        view(branchId, "top", "Pobočka šikmo zhora", 2.4, 2.4, 135, 40);
        view(atmId, "south", "Bankomat banky hráča (dvojblok)", 6.5, 3.9, 180, 12);
        view(atmId, "top", "Bankomat šikmo zhora", 9.4, 3.4, 135, 30);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);

        open(branch, "pobočky", sk.realms.economy.client.PlayerBankScreen.class);
        guiShot("player_bank", "okno", "Banka na jednom okne", null, null);
        client("úrok na sporení", mc -> ((sk.realms.economy.client.PlayerBankScreen) mc.screen).write(1, 40));
        waitTicks(12);
        guiShot("player_bank", "urok", "Vyšší úrok na sporení: čo to spraví", null, null);
        client("cena karty", mc -> ((sk.realms.economy.client.PlayerBankScreen) mc.screen).write(8, 45));
        waitTicks(5);
        client("úrok 25 %", mc -> ((sk.realms.economy.client.PlayerBankScreen) mc.screen).write(4, 2_500));
        waitTicks(30);
        guiShot("player_bank", "uroky_25", "Úrok z pôžičky 25 %: hra dovolí a povie, čo to spraví", null, null);
        server(srv -> {
            var b = sk.realms.economy.world.PlayerBankService.ownedBy(srv.getPlayerList().getPlayers().getFirst());
            if (b == null || b.products().loanRateBps() != 2_500 || b.products().service().cardFee() != 45) throw new IllegalStateException("Čísla banky sa neuložili");
        });
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> sk.realms.economy.world.PlayerBankService.moveAccount(srv.getPlayerList().getPlayers().getFirst(),
                sk.realms.economy.world.PlayerBankService.ownedBy(srv.getPlayerList().getPlayers().getFirst()).id()));
        BlockPos atmPos = atm;
        command("tp @a 6.5 -60 2.2 180 20");
        waitTicks(15);
        client("otvoriť bankomat", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(atmPos), Direction.SOUTH, atmPos, false)));
        until("obrazovka bankomatu", mc -> mc.screen instanceof BankScreen s && s.getMenu().snapshot() != null);
        waitTicks(10);
        guiShot("player_bank_atm", "home", "Bankomat banky hráča po presune účtu (názov banky v hlavičke)", null, "Hráč klikne na bankomat svojej banky");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Míľnik 2 (holding, register, obchod): scéna zo súboru run-review/scene.txt (tools/review/m2_scene.py) a skutočné obrazovky. */
    private void financeScript() {
        List<String> lines;
        try {
            lines = Files.readAllLines(Minecraft.getInstance().gameDirectory.toPath().resolve("scene.txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.Map<String, String[]> views = new java.util.LinkedHashMap<>();
        for (String l : lines) if (l.startsWith("VIEW ")) views.put(l.substring(5).split("\\|")[0], l.substring(5).split("\\|"));
        command("gamemode creative @a", "forceload add -16 -16 239 16");
        waitTicks(40);
        command(lines.stream().filter(l -> !l.matches("(VIEW|PANEL|OPEN) .*")).toArray(String[]::new));
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (String l : lines) {
                String[] t = l.split(" ");
                if (t[0].equals("OPEN")) sk.realms.economy.content.FinancePanel.Portrait.setOpen(srv.overworld(), new BlockPos(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3])), true);
                if (!t[0].equals("PANEL")) continue;
                var block = (sk.realms.economy.content.FinancePanel) net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("realms_economy", t[1]));
                BlockPos o = new BlockPos(Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4]));
                sk.realms.economy.content.PanelBlock.placeAt(srv.overworld(), block, o, Direction.SOUTH);
                for (int i = 0; i < block.parts(); i++) {
                    if (srv.overworld().getBlockEntity(block.pos(o, Direction.SOUTH, i)) instanceof sk.realms.economy.content.FinanceBlockEntity be) be.setOwner(p.getUUID().toString());
                }
            }
        });
        server(ReviewCapture::financeState);
        waitTicks(80);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        for (String n : List.of("holding/tree", "holding/safe", "register/cabinet", "register/letters", "trade/station_away")) scene(views, n);
        server(srv -> finance(srv).trade.shipments.forEach(x -> x.status = sk.realms.economy.finance.TradeBook.DELIVERED));
        waitTicks(70);
        scene(views, "trade/station");
        server(srv -> finance(srv).trade.shipments.forEach(x -> x.status = sk.realms.economy.finance.TradeBook.TRAVELLING));
        BlockPos tree = new BlockPos(77, -60, -4), portrait = new BlockPos(73, -59, -5), register = new BlockPos(124, -60, -5), board = new BlockPos(170, -60, 0);
        client("HUD", mc -> mc.options.hideGui = false);
        openFinance(tree);
        guiShot("holding", "group", "Skupina: dcéry, výsledky a kto ich vedie", null, "Hráč klikne na strom holdingu");
        fin(s -> s.selectTab(1));
        fin(s -> s.type("5000"));
        guiShot("holding", "money", "Peniaze v skupine bez poplatku", null, "Hráč klikne „Peniaze“");
        fin(s -> s.selectTab(2));
        guiShot("holding", "add", "Vloženie firmy do skupiny", null, "Hráč klikne „Pridať firmu“");
        openFinance(portrait);
        fin(s -> ((sk.realms.economy.client.HoldingScreen) s).selectDaughter(1));
        fin(s -> s.type("3500"));
        guiShot("holding", "siphon", "Trezor za portrétom: spôsob presunu, podozrenie a čo hrozí", null, "Hráč klikne na portrét");
        openFinance(register);
        guiShot("credit_register", "me", "Môj záznam: známka, úvery a kto si ma pozrel", null, "Hráč klikne na kartotéku");
        fin(s -> s.selectTab(1));
        guiShot("credit_register", "check", "Overenie firmy pred požičaním", null, "Hráč klikne „Overiť“");
        fin(s -> ((sk.realms.economy.client.RegisterScreen) s).selectPerson(4));
        guiShot("credit_register", "unknown", "Neoverený záznam: známka sa ukáže až po zaplatení", null, "Hráč vyberie iného");
        openLoans(register, "");
        fin(s -> s.type("1000"));
        guiShot("loans", "new", "Nový úver: kto, v ktorej banke, koľko a s akou zástavou", null, "Hráč klikne „Úvery a splátky“ pri prepážke");
        fin(s -> ((sk.realms.economy.client.LoanScreen) s).selectPledge(0));
        fin(s -> s.type("600"));
        guiShot("loans", "pledge", "Úver so zástavou tovaru zo skladu", null, "Hráč klikne na zástavu");
        fin(s -> s.selectTab(1));
        guiShot("loans", "mine", "Moje úvery: splátky a meškanie", null, "Hráč klikne „Moje úvery“");
        fin(s -> s.selectTab(2));
        guiShot("loans", "remind", "Upomienky vlastnej banky: kto mešká a čo nasleduje", null, "Majiteľ banky klikne „Upomienky“");
        openFinance(board);
        fin(s -> ((sk.realms.economy.client.TradeScreen) s).select(0, 1));
        guiShot("trade", "prices", "Ceny doma a v dvoch cudzích mestách", null, "Hráč klikne na tabuľu obchodnej stanice");
        fin(s -> s.selectTab(1));
        fin(s -> s.type("200"));
        guiShot("trade", "send", "Vývoz: koľko zarobím navyše oproti predaju doma", null, "Hráč klikne „Poslať tam voz“");
        fin(s -> ((sk.realms.economy.client.TradeScreen) s).select(9, 1));
        fin(s -> ((sk.realms.economy.client.TradeScreen) s).setExport(false));
        fin(s -> s.type("64"));
        guiShot("trade", "import", "Dovoz lacného tovaru z cudzieho mesta", null, "Hráč klikne „Nakúpiť tam“");
        fin(s -> s.selectTab(2));
        guiShot("trade", "road", "Mapa: kde sú moje vozy", null, "Hráč klikne „Na ceste“");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        command("clear @a", "gamemode survival @a");
        for (String i : List.of("holding_tree", "holding_portrait", "credit_register", "trade_board", "trade_cart", "trade_signpost", "reminder_1", "reminder_2", "reminder_3", "waybill")) command("give @a realms_economy:" + i + " 1");
        waitTicks(60);
        client("inventár", mc -> { mc.gui.getChat().clearMessages(true); mc.setScreen(new InventoryScreen(mc.player)); });
        waitTicks(20);
        shot("inventory", "Predmety míľnika 2", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    // ---------------------------------------------------------------- míľnik 3

    /** Míľnik 3 (predajňa, trhovisko, udalosti, dodávka vopred, zmluvný stôl, výnos fondov): scéna z tools/review/m3_scene.py. */
    private void commerceScript() {
        java.util.Map<String, String[]> views = sceneFile();
        server(ReviewCapture::commerceState);
        server(srv -> onlyEvent(srv, sk.realms.economy.commerce.MarketEvents.Kind.DROUGHT));
        waitTicks(130);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        for (String n : List.of("shop/inside", "shop/counter", "shop/goods", "shop/street", "place/gate", "place/side", "deal/table", "events/drought")) scene(views, n);
        server(srv -> onlyEvent(srv, sk.realms.economy.commerce.MarketEvents.Kind.RICH_HARVEST));
        waitTicks(110);
        scene(views, "events/harvest");
        server(srv -> onlyEvent(srv, sk.realms.economy.commerce.MarketEvents.Kind.CITY_FEAST));
        waitTicks(110);
        scene(views, "events/feast");
        client("HUD", mc -> mc.options.hideGui = false);

        BlockPos shop = new BlockPos(5, -60, -2), gate = new BlockPos(63, -60, 1), table = new BlockPos(105, -60, -2);
        openCommerce(shop, 0);
        com(s -> ((sk.realms.economy.client.ShopScreen) s).select("minecraft:bread"));
        guiShot("shop", "counter", "Podnik: čo je na pulte a čo spraví cena", null, "Majiteľ klikne na pult");
        for (var side : sk.realms.economy.client.ShopScreen.Side.values()) {
            if (side == sk.realms.economy.client.ShopScreen.Side.LIST) continue;
            com(s -> ((sk.realms.economy.client.ShopScreen) s).open(side));
            guiShot("shop", side.name().toLowerCase(java.util.Locale.ROOT), "Podnik: " + side, null, null);
        }
        openCommerce(new BlockPos(180, -60, 0), 0);
        guiShot("shop", "new", "Prázdny pult: ktorá firma tu otvorí predajňu", null, "Hráč klikne na nový pult");
        server(srv -> strangerShop(srv, true));
        openCommerce(shop, 0);
        com(s -> s.type("4"));
        guiShot("shop", "buyer", "Nákup v cudzej predajni", null, "Iný hráč klikne na pult");
        server(srv -> strangerShop(srv, false));
        openCommerce(gate, 0);
        guiShot("marketplace", "overview", "Trhovisko: kto tu predáva a koľko vlastník zarobil", null, "Majiteľ klikne na bránu");
        com(s -> s.selectTab(1));
        com(s -> s.type("90"));
        guiShot("marketplace", "fees", "Poplatok z predaja, nájom a skladné", null, "Majiteľ klikne „Poplatky“");
        com(s -> s.selectTab(2));
        guiShot("marketplace", "sellers", "Kto smie na trhovisku predávať", null, "Majiteľ klikne „Predajcovia“");
        openForward(gate);
        guiShot("forward", "demand", "Dopyty: mesto a hráči kupujú dopredu za dohodnutú cenu", null, "Hráč klikne „Vopred“ v stánku");
        com(s -> s.selectTab(1));
        guiShot("forward", "mine", "Moje zmluvy: čo mám dodať a dokedy", null, "Hráč klikne „Moje zmluvy“");
        com(s -> s.selectTab(2));
        com(s -> ((sk.realms.economy.client.ForwardScreen) s).fill("200", "14"));
        guiShot("forward", "post", "Vlastný dopyt so zálohou 10 %", null, "Hráč klikne „Vypísať dopyt“");
        openCommerce(table, 0);
        guiShot("deal", "table", "Zmluvný stôl: čo dáva každá strana a kto už zapečatil", null, "Hráč klikne na zmluvný stôl");
        com(s -> s.selectTab(1));
        com(s -> ((sk.realms.economy.client.DealScreen) s).choose(1));
        com(s -> s.type("50"));
        guiShot("deal", "add", "Čo dám na stôl: peniaze, tovar zo skladu, akcie alebo celú firmu", null, "Hráč klikne „Čo dám na stôl“");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(new BlockPos(65, -60, -4), "stánok", MarketScreen.class);
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:wheat"));
        guiShot("market_stall", "forward_tab", "Stánok trhoviska: spoločné ponuky a záložka Vopred", null, "Hráč klikne na stánok");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(new BlockPos(160, -60, 0), "nástenka", BoardScreen.class);
        client("správy", mc -> ((BoardScreen) mc.screen).showNews());
        guiShot("notice_board", "hint", "Nástenka: náznak deň pred udalosťou a správa, keď začne", null, "Hráč klikne na nástenku");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        // V ukážke deň sveta nebeží, preto sa čas výplaty nastaví tesne pred snímkou.
        server(srv -> {
            long soon = srv.overworld().getGameTime() + 2_400;
            sk.realms.economy.world.InvestService.market(srv).payouts.replaceAll(x -> new sk.realms.economy.invest.InvestMarket.Payout(x.account(), x.fund(), x.amount(), soon));
        });
        open(new BlockPos(210, -60, 0), "burza", sk.realms.economy.client.ExchangeScreen.class);
        exchange(s -> s.selectTab(sk.realms.economy.client.ExchangeScreen.TAB_PORTFOLIO));
        exchange(s -> s.selectHeld("city_bond"));
        guiShot("exchange", "payout", "Výnos z fondu: na účet do 3 hodín, alebo nechať rásť; strop vplyvu 20 %", null, "Hráč klikne na svoj fond v portfóliu");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        command("clear @a", "gamemode survival @a");
        for (String i : List.of("shop_counter", "market_gate", "contract_table", "market_stall")) command("give @a realms_economy:" + i + " 1");
        waitTicks(60);
        client("inventár", mc -> { mc.gui.getChat().clearMessages(true); mc.setScreen(new InventoryScreen(mc.player)); });
        waitTicks(20);
        shot("inventory", "Predmety míľnika 3", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private static java.util.UUID friend(String name) { return java.util.UUID.nameUUIDFromBytes(("review-" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8)); }

    private static sk.realms.economy.commerce.CommerceState commerce(MinecraftServer srv) { return sk.realms.economy.world.CommerceService.state(srv); }

    /** Postaví scénu zo súboru scene.txt a vráti jej pohľady. */
    private java.util.Map<String, String[]> sceneFile() {
        List<String> lines;
        try {
            lines = Files.readAllLines(Minecraft.getInstance().gameDirectory.toPath().resolve("scene.txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.Map<String, String[]> views = new java.util.LinkedHashMap<>();
        for (String l : lines) if (l.startsWith("VIEW ")) views.put(l.substring(5).split("\\|")[0], l.substring(5).split("\\|"));
        command("gamemode creative @a", "forceload add -16 -16 223 16");
        waitTicks(40);
        command(lines.stream().filter(l -> !l.matches("(VIEW|PANEL|STALL|BOARD|EXCHANGE) .*")).toArray(String[]::new));
        server(srv -> {
            var level = srv.overworld();
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            for (String l : lines) {
                String[] t = l.split(" ");
                switch (t[0]) {
                    case "PANEL" -> sk.realms.economy.content.PanelBlock.placeAt(level, (sk.realms.economy.content.PanelBlock) BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("realms_economy", t[1])),
                            new BlockPos(Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4])), Direction.SOUTH);
                    case "BOARD" -> sk.realms.economy.content.NoticeBoardBlock.placeAt(level, EconomyContent.NOTICE_BOARD.get(), new BlockPos(Integer.parseInt(t[1]), -60, Integer.parseInt(t[2])), Direction.SOUTH);
                    case "EXCHANGE" -> sk.realms.economy.content.ExchangeBlock.placeAt(level, sk.realms.economy.content.ExchangeContent.EXCHANGE.get(), new BlockPos(Integer.parseInt(t[1]), -60, Integer.parseInt(t[2])), Direction.SOUTH);
                    case "STALL" -> {
                        BlockPos pos = new BlockPos(Integer.parseInt(t[1]), -60, Integer.parseInt(t[2]));
                        TallBlock.placeAt(level, EconomyContent.MARKET_STALL.get(), pos, Direction.SOUTH);
                        for (var color : sk.realms.economy.content.StallColor.values()) {
                            if (!color.getSerializedName().equals(t[3])) continue;
                            for (BlockPos q : List.of(pos, pos.above())) level.setBlock(q, level.getBlockState(q).setValue(sk.realms.economy.content.MarketStallBlock.COLOR, color), 2);
                        }
                        if (level.getBlockEntity(pos) instanceof sk.realms.economy.content.MarketStallBlockEntity be) {
                            if (t[4].equals("me")) be.setOwner(p.getUUID(), p.getGameProfile().name());
                            else be.setOwner(friend(t[4]), t[4]);
                        }
                    }
                    default -> {
                    }
                }
            }
        });
        waitTicks(10);
        return views;
    }

    /** Podnik podľa docs/economy/60: otvorenie, okno, zákazníci naživo a večerná karta. */
    private void businessScript() {
        java.util.Map<String, String[]> views = sceneFile();
        command("time set 1000");
        days(3);
        waitTicks(60);
        BlockPos at = new BlockPos(5, -60, -2);
        server(srv -> sk.realms.economy.world.GuideTrack.hide(srv.getPlayerList().getPlayers().getFirst(), true));
        openCommerce(at, 0);
        for (var t : List.of(sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.CompanyType.HOTEL, sk.realms.economy.core.company.CompanyType.BANK)) {
            client("typ", mc -> { if (mc.screen instanceof sk.realms.economy.client.OpenScreen s) s.choose(t); });
            waitTicks(6);
            guiShot("podnik", "otvor_" + t.name().toLowerCase(java.util.Locale.ROOT), "Čo si otvoríš: " + t, null, null);
        }
        server(srv -> EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE,
                EconomyService.account(srv.getPlayerList().getPlayers().getFirst()).id(), 60_000, "", "", 0, 0));
        openCommerce(at, 0);
        foundHere(sk.realms.economy.core.company.CompanyType.BAKERY, "Zlatá kôrka");
        waitTicks(20);
        guiShot("podnik", "okno", "Okno podniku hneď po otvorení", null, null);
        com(s -> ((sk.realms.economy.client.ShopScreen) s).price("minecraft:bread", 14));
        waitTicks(4);
        guiShot("podnik", "cena", "Iná cena: čo spraví", null, null);
        for (var side : sk.realms.economy.client.ShopScreen.Side.values()) {
            if (side == sk.realms.economy.client.ShopScreen.Side.LIST) continue;
            com(s -> ((sk.realms.economy.client.ShopScreen) s).open(side));
            guiShot("podnik", "okno_" + side.name().toLowerCase(java.util.Locale.ROOT), "Podnik: " + side, null, null);
        }
        client("zavrieť", mc -> mc.player.closeContainer());
        String[] v = views.get("ludia");
        command("tp @a " + String.join(" ", v[2], v[3], v[4], v[5], v[6]));
        for (int i = 0; i < 4; i++) {
            waitTicks(45);
            shot("gui/podnik/ludia_" + i, "Zákazníci pri pulte", "gui", "realms_economy:podnik", null);
        }
        // Zvyšok dňa naraz: obchody zavrú a príde večerná karta.
        command("tp @a 5.5 -60 1.0 180 20", "gamemode survival @a");
        server(srv -> {
            long now = Math.floorMod(EconomyService.time(srv), EconomyService.TICKS_PER_DAY);
            sk.realms.economy.world.EconomyClock.get(srv).skip(sk.realms.economy.commerce.ShopLive.OPEN_TICKS - now + 20);
        });
        until("večerná karta", mc -> mc.screen instanceof sk.realms.economy.client.EveningScreen s && s.getMenu().view() != null);
        waitTicks(40);
        guiShot("podnik", "vecer", "Večerná karta", null, null);
        client("pokus", mc -> ((sk.realms.economy.client.EveningScreen) mc.screen).choose(0));
        waitTicks(20);
        guiShot("podnik", "vecer_vybrane", "Zvolený pokus", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        BlockPos hotel = new BlockPos(30, -60, -2), clinic = new BlockPos(50, -60, -2);
        openCommerce(hotel, 0);
        foundHere(sk.realms.economy.core.company.CompanyType.HOTEL, "Zlatý kľúč");
        waitTicks(20);
        guiShot("podnik", "hotel", "Hotel: izby a cena za noc", null, null);
        openCommerce(clinic, 0);
        foundHere(sk.realms.economy.core.company.CompanyType.CLINIC, "Biely plášť");
        waitTicks(20);
        guiShot("podnik", "klinika", "Klinika", null, null);
        client("zavrieť", mc -> mc.player.closeContainer());
        hubOpen();
        hub(x -> { x.open("firms"); x.pickFirm(0); });
        guiShot("podnik", "menu", "Menu: podniky", null, null);
        finish();
    }

    private static void onlyEvent(MinecraftServer srv, sk.realms.economy.commerce.MarketEvents.Kind kind) {
        var s = commerce(srv);
        s.events.events.clear();
        s.events.events.add(new sk.realms.economy.commerce.MarketEvents.Event(kind, s.lastDay, s.lastDay + 3, 100));
    }

    /** Dočasne prepíše majiteľa pekárne, aby bolo vidno pohľad cudzieho zákazníka. */
    private static void strangerShop(MinecraftServer srv, boolean on) {
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        var state = EconomyService.state(srv);
        String id = commerce(srv).shops.shops.keySet().iterator().next();
        state.companies().transfer(id, sk.realms.economy.core.company.OwnerKind.PLAYER, on ? friend("Lucka").toString() : p.getUUID().toString());
    }

    private void openCommerce(BlockPos pos, int tab) {
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        BlockPos hit = commercePart(pos);
        command("tp @a " + (hit.getX() + 0.5) + " -60 " + (hit.getZ() + 2.2) + " 180 35");
        waitTicks(15);
        client("otvoriť okno", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(hit), Direction.SOUTH, hit, false)));
        until("okno", mc -> mc.screen instanceof sk.realms.economy.client.CommerceScreen s && s.getMenu().view() != null);
        waitTicks(10);
        client("chat", mc -> mc.gui.getChat().clearMessages(true));
        if (tab > 0) com(s -> s.selectTab(tab));
    }

    /** Stred brány je prázdny, kliká sa na stĺp. */
    private static BlockPos commercePart(BlockPos pos) { return pos.getX() == 63 ? pos.east(3) : pos; }

    private void openForward(BlockPos pos) {
        server(srv -> sk.realms.economy.menu.CommerceMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.CommerceMenu.Kind.FORWARD, srv.overworld(), commercePart(pos)));
        until("vopred", mc -> mc.screen instanceof sk.realms.economy.client.ForwardScreen s && s.getMenu().view() != null);
        waitTicks(10);
    }

    private void com(Consumer<sk.realms.economy.client.CommerceScreen> action) {
        client("okno", mc -> action.accept((sk.realms.economy.client.CommerceScreen) mc.screen));
        waitTicks(5);
    }

    /** Ukážkový svet: tri firmy hráča, dvaja iní hráči a 30 dní hospodárstva skutočnou dennou dávkou. */
    private static void commerceState(MinecraftServer srv) {
        EconomyState state = EconomyService.state(srv);
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        String account = EconomyService.account(p).id(), owner = p.getUUID().toString(), name = p.getGameProfile().name();
        MarketRules market = MarketService.rules();
        state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 150_000)), "review", null, 0, 0);
        var llc = sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC;
        review(state, p, "U troch klasov", sk.realms.economy.core.company.CompanyType.BAKERY, llc, 30_000);
        review(state, p, "Tržnica pod lipou", sk.realms.economy.core.company.CompanyType.MARKETPLACE, llc, 15_000);
        review(state, p, "Dielňa pri moste", sk.realms.economy.core.company.CompanyType.WORKSHOP, llc, 15_000);
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        for (var c : sk.realms.economy.world.CompanyService.companiesOf(p)) ids.put(c.name(), c.id());
        String bakery = ids.get("U troch klasov"), place = ids.get("Tržnica pod lipou"), workshop = ids.get("Dielňa pri moste");
        sk.realms.economy.world.CompanyService.setNpcWorkers(p, bakery, 3, 1, 400);
        sk.realms.economy.world.CompanyService.setNpcWorkers(p, workshop, 1, 0, 240);
        java.util.Map<String, String> accounts = new java.util.HashMap<>();
        for (String f : List.of("Lucka", "Marek")) {
            String a = state.playerAccount(friend(f), f, 0).id();
            accounts.put(f, a);
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, a, 40_000)), "review", null, 0, 0);
        }
        var s = commerce(srv);
        s.seed = 20261222;
        var level = srv.overworld();
        var ctx = sk.realms.economy.world.FinanceService.ctx(srv);
        var rules = sk.realms.economy.config.CommerceConfig.rules();
        ok(s.shops.open(ctx, bakery, sk.realms.economy.world.CommerceService.key(level, new BlockPos(5, -60, -2))));
        ok(s.shops.open(ctx, bakery, sk.realms.economy.world.CommerceService.key(level, new BlockPos(30, -60, -1))));
        ok(s.places.open(ctx, place, sk.realms.economy.world.CommerceService.key(level, new BlockPos(63, -60, 1))));
        s.places.fee(s.places.places.get(place), 200);
        var shop = s.shops.shops.get(bakery);
        ok(s.shops.materials(rules, shop, 1));
        ok(s.shops.advert(rules, shop, 2));
        ok(s.shops.upgrade(ctx, rules, shop));
        long start = Math.max(state.lastProcessedDay(), s.lastDay);
        for (long d = start + 1; d <= start + 30; d++) {
            for (Object[] g : new Object[][]{{"minecraft:bread", 9L, 420}, {"minecraft:pumpkin_pie", 14L, 90}, {"minecraft:cookie", 4L, 160}, {"minecraft:cake", 31L, 30}}) {
                var line = shop.line((String) g[0]);
                int want = (Integer) g[2] - (line == null ? 0 : line.stock);
                if (want > 0) ok(s.shops.put(ctx, rules, shop, (String) g[0], want));
                ok(s.shops.price(shop, (String) g[0], (Long) g[1]));
            }
            if (d == start + 30) shop.line("minecraft:cake").stock = 0;
            if (d == start + 1) for (int[] at : new int[][]{{59, -4}, {61, -4}, {63, -4}, {65, -4}, {67, -4}}) {
                if (level.getBlockEntity(new BlockPos(at[0], -60, at[1])) instanceof sk.realms.economy.content.MarketStallBlockEntity be) be.refresh(level);
            }
            // Dvaja predajcovia na trhovisku hráča: poplatok ide jeho firme.
            var venue = s.places.venue(s.places.places.get(place));
            var mc = state.marketCtx(market, d, 0).at(venue);
            for (Object[] o : new Object[][]{{"Lucka", "minecraft:wheat", 120}, {"Marek", "minecraft:iron_ingot", 30}}) {
                String who = friend((String) o[0]).toString(), good = (String) o[1];
                if (!state.market().ordersOf(who).isEmpty()) continue;
                state.market().addToWarehouse(who, good, (Integer) o[2]);
                state.market().placeOrder(mc, who, accounts.get((String) o[0]), good, CityMarket.Side.SELL, (Integer) o[2], (state.market().bid(good, market) + state.market().ask(good, market)) / 2);
            }
            if (d == start + 12) {
                sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 2, "city_equity", "", 0, 8_000));
                sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 2, "city_bond", "", 0, 5_000));
            }
            if (d == start + 27) s.events.events.clear();
            EconomyService.advance(srv, d);
            if (d == start + 27) {
                s.events.events.clear();
                s.events.plan(state.events(), sk.realms.economy.commerce.MarketEvents.Kind.DROUGHT, d, 6, 110);
            }
            if (d == start + 29) s.events.plan(state.events(), sk.realms.economy.commerce.MarketEvents.Kind.MINE_COLLAPSE, d + 1, 4, 100);
        }
        var c = sk.realms.economy.world.FinanceService.ctx(srv);
        // Dodávky vopred: Lucka kupuje, hráč jednu zmluvu podpísal, jednu vypísal.
        ok(s.forwards.post(c, rules, friend("Lucka").toString(), "Lucka", accounts.get("Lucka"), "minecraft:wheat", 300, 5, 7));
        ok(s.forwards.post(c, rules, friend("Marek").toString(), "Marek", accounts.get("Marek"), "minecraft:oak_log", 200, 8, 14));
        ok(s.forwards.sign(c, s.forwards.nextId - 1, owner, name, account));
        ok(s.forwards.post(c, rules, owner, name, account, "minecraft:coal", 150, 8, 14));
        // Zmluvný stôl: hráč predáva dielňu s tovarom, Marek platí.
        for (Object[] g : new Object[][]{{"minecraft:oak_log", 240}, {"minecraft:wheat", 90}}) state.market().addToWarehouse(owner, (String) g[0], (Integer) g[1]);
        String table = sk.realms.economy.world.CommerceService.key(level, new BlockPos(105, -60, -2)), marek = friend("Marek").toString();
        var f = finance(srv);
        s.deals.sit(table, owner, name, account, c.day());
        s.deals.sit(table, marek, "Marek", accounts.get("Marek"), c.day());
        ok(s.deals.firm(c, f, table, owner, workshop, true));
        ok(s.deals.good(c, table, owner, "minecraft:oak_log", 200));
        ok(s.deals.money(c, table, marek, 16_500));
        ok(s.deals.seal(c, f, table, marek));
        // Výnos fondu je na ceste: čas udalosti počíta s dňom sveta, ktorý v ukážke ešte nebeží.
        var invest = sk.realms.economy.world.InvestService.market(srv);
        long now = srv.overworld().getGameTime();
        invest.payouts.replaceAll(x -> new sk.realms.economy.invest.InvestMarket.Payout(x.account(), x.fund(), x.amount(), now + 72_000));
        p.getInventory().add(new ItemStack(Items.BREAD, 64));
        p.getInventory().add(new ItemStack(Items.CAKE, 1));
        for (var be : List.of(new BlockPos(5, -60, -2), new BlockPos(30, -60, -1))) {
            if (level.getBlockEntity(be) instanceof sk.realms.economy.content.CommerceBlockEntity x) sk.realms.economy.world.CommerceService.refresh(level, x);
        }
        sk.realms.economy.world.FinanceService.dirty(srv);
    }

    private static void ok(sk.realms.economy.commerce.Commerce.Result r) {
        if (!r.ok()) throw new IllegalStateException("ukážkové dáta: " + r.refusal());
    }

    // ---------------------------------------------------------------- míľnik 4

    private static final BlockPos LIS = new BlockPos(5, -60, -3), KIOSK = new BlockPos(41, -60, 0), TABULA = new BlockPos(46, -60, 0), HOLUBNIK = new BlockPos(82, -60, 1),
            KOC = new BlockPos(122, -60, 2), SACH = new BlockPos(165, -60, -3), NOVY_LIS = new BlockPos(200, -60, 0), BURZA = new BlockPos(212, -60, 0), MESTSKY_KIOSK = new BlockPos(225, -60, 0);

    /** Postaví scénu zo súboru scene.txt (tools/review/<scéna>_scene.py) a vráti pohľady na snímky. */
    private java.util.Map<String, String[]> stage() {
        List<String> lines;
        try {
            lines = Files.readAllLines(Minecraft.getInstance().gameDirectory.toPath().resolve("scene.txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        java.util.Map<String, String[]> views = new java.util.LinkedHashMap<>();
        for (String l : lines) if (l.startsWith("VIEW ")) views.put(l.substring(5).split("\\|")[0], l.substring(5).split("\\|"));
        command("gamemode creative @a", "forceload add -16 -16 239 16");
        waitTicks(40);
        command(lines.stream().filter(l -> !l.matches("(VIEW|PANEL|EXCHANGE) .*")).toArray(String[]::new));
        server(srv -> {
            for (String l : lines) {
                String[] t = l.split(" ");
                if (t[0].equals("PANEL")) sk.realms.economy.content.PanelBlock.placeAt(srv.overworld(), (sk.realms.economy.content.PanelBlock) BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("realms_economy", t[1])),
                        new BlockPos(Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4])), Direction.SOUTH);
                if (t[0].equals("EXCHANGE")) sk.realms.economy.content.ExchangeBlock.placeAt(srv.overworld(), sk.realms.economy.content.ExchangeContent.EXCHANGE.get(), new BlockPos(Integer.parseInt(t[1]), -60, Integer.parseInt(t[2])), Direction.SOUTH);
            }
        });
        return views;
    }

    /** Míľnik 4 (noviny, magnáti, prevzatie, šachový stôl, pečať): scéna z tools/review/m4_scene.py. */
    private void powerScript() {
        java.util.Map<String, String[]> views = stage();
        waitTicks(10);
        server(ReviewCapture::powerState);
        waitTicks(60);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        for (String n : views.keySet()) {
            if (n.equals("magnate/coach")) {
                // Magnát čaká, len kým je majiteľ firmy nablízku.
                String[] v = views.get(n);
                command("tp @a " + v[2] + " " + v[3] + " " + v[4] + " " + v[5] + " " + v[6]);
                waitTicks(20);
                server(srv -> sk.realms.economy.world.MagnateVisits.spawn(srv.overworld(), KOC, 0, sk.realms.economy.world.PowerService.state(srv).magnates.offers.getFirst()));
                waitTicks(40);
            }
            scene(views, n);
        }
        client("HUD", mc -> mc.options.hideGui = false);

        openPower(LIS);
        guiShot("press", "issue", "Vydanie: čo dám na titulku, komentár a účet posledného čísla", null, "Majiteľ klikne na lis");
        pow(s -> s.selectTab(1));
        pow(s -> s.type("140"));
        guiShot("press", "ads", "Inzeráty a plagáty: cenu určuje vydavateľ, firmy platia podľa čitateľov", null, "Majiteľ klikne „Inzeráty“");
        pow(s -> s.selectTab(2));
        pow(s -> s.type("5"));
        guiShot("press", "sales", "Predaj: cena výtlačku, predplatné, stánky a vývoj čitateľov", null, "Majiteľ klikne „Predaj“");
        pow(s -> s.selectTab(3));
        guiShot("press", "staff", "Redakcia: kvalita, dôvera, sieť a spravodajská licencia", null, "Majiteľ klikne „Redakcia“");
        openPower(NOVY_LIS);
        guiShot("press", "new", "Nový lis: ktorá firma bude noviny vydávať a ako fungujú", null, "Hráč klikne na nový lis");
        openPower(KIOSK);
        guiShot("read", "stand", "Pri stánku vidno titulku, zvyšok až po kúpe", null, "Hráč klikne na stánok");
        server(srv -> readPaper(srv, false));
        until("noviny", mc -> mc.screen instanceof sk.realms.economy.client.PaperScreen s && s.getMenu().view() != null);
        waitTicks(10);
        guiShot("read", "front", "Titulka tvojich novín s inzerátom a označeným komentárom", null, "Hráč otvorí kúpené noviny");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> readPaper(srv, true));
        until("noviny", mc -> mc.screen instanceof sk.realms.economy.client.PaperScreen s && s.getMenu().view() != null);
        waitTicks(10);
        guiShot("read", "city", "Titulka mestských novín", null, "Hráč otvorí mestské noviny");
        pow(s -> s.selectTab(1));
        guiShot("read", "market", "Strana Trh: ceny a zmena za 7 dní", null, "Hráč klikne „Trh“");
        pow(s -> s.selectTab(2));
        guiShot("read", "exchange", "Strana Burza", null, "Hráč klikne „Burza“");
        pow(s -> s.selectTab(3));
        guiShot("read", "town", "Strana Mesto: práca, sadzba, pokladnica, úroky bánk", null, "Hráč klikne „Mesto“");
        pow(s -> s.selectTab(4));
        guiShot("read", "ranking", "Rebríček najbohatších: majetok, dlhy, posledný ťah a čo sa vie", null, "Hráč klikne „Rebríček“");
        pow(s -> ((sk.realms.economy.client.PaperScreen) s).ask(0));
        pow(s -> s.type("20"));
        guiShot("read", "propose", "Ponuka magnátovi: spoločný nákup, pôžička alebo dohoda o pomoci", null, "Hráč klikne „Poslať ponuku“");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> sk.realms.economy.menu.PowerMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.PowerMenu.Kind.OFFER, null, null, ""));
        until("ponuka", mc -> mc.screen instanceof sk.realms.economy.client.OfferScreen s && s.getMenu().view() != null);
        waitTicks(10);
        guiShot("offer", "visit", "Magnát chce kúpiť firmu mimo burzy", null, "Hráč klikne na magnáta pri koči");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(BURZA, "burza", sk.realms.economy.client.ExchangeScreen.class);
        exchange(s -> s.selectTab(sk.realms.economy.client.ExchangeScreen.TAB_FIRM));
        guiShot("exchange", "takeover", "Prevzatie firmy: kto koľko vlastní, ponuka a ako sa brániť", null, "Majiteľ klikne „Moja firma“");
        exchange(s -> s.selectDefence(sk.realms.economy.client.ExchangeScreen.DEFEND_ALLY));
        guiShot("exchange", "takeover_ally", "Prevzatie: spojenec a šanca, že pomôže", null, "Majiteľ klikne „Požiadať spojenca o pomoc“");
        exchange(s -> s.selectDefence(sk.realms.economy.client.ExchangeScreen.DEFEND_DIVIDEND));
        exchange(s -> s.type("3000"));
        guiShot("exchange", "takeover_dividend", "Prevzatie: dividenda ako obrana", null, "Majiteľ klikne „Vyplatiť dividendu“");
        openPower(SACH);
        guiShot("chess", "standing", "Postavenie: čo v meste držím, moje miesto a čo ma posunulo", null, "Hráč klikne na šachový stôl");
        pow(s -> s.selectTab(1));
        guiShot("chess", "rivals", "Porovnanie so súpermi", null, "Hráč klikne „Súperi“");
        pow(s -> s.selectTab(2));
        guiShot("chess", "history", "História podielov a z čoho je majetok", null, "Hráč klikne „História“");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        openMight();
        mightTour("seal");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        command("clear @a", "gamemode survival @a");
        for (String i : List.of("printing_press", "news_stand", "poster_board", "dovecote", "chess_table", "newspaper", "pigeon_message", "imperial_seal")) command("give @a realms_economy:" + i + " 1");
        waitTicks(60);
        client("inventár", mc -> { mc.gui.getChat().clearMessages(true); mc.setScreen(new InventoryScreen(mc.player)); });
        waitTicks(20);
        shot("inventory", "Predmety míľnika 4", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private void openPower(BlockPos pos) {
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(pos, "okno", sk.realms.economy.client.PowerScreen.class);
        client("chat", mc -> mc.gui.getChat().clearMessages(true));
    }

    private void pow(Consumer<sk.realms.economy.client.PowerScreen> action) {
        client("okno", mc -> action.accept((sk.realms.economy.client.PowerScreen) mc.screen));
        waitTicks(5);
    }

    private void might(Consumer<sk.realms.economy.client.MightScreen> action) { pow(s -> action.accept((sk.realms.economy.client.MightScreen) s)); }

    /** Otvorí moc na tom, na čo sa hráč práve pozerá, ako keby použil pečať. */
    private void openMight() {
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.menu.PowerMenu.open(p, sk.realms.economy.menu.PowerMenu.Kind.SEAL, null, null, sk.realms.economy.world.MightService.aimed(p));
        });
        until("moc", mc -> mc.screen instanceof sk.realms.economy.client.MightScreen x && x.getMenu().view() != null);
        waitTicks(15);
    }

    private static void readPaper(MinecraftServer srv, boolean city) {
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        var press = sk.realms.economy.world.PowerService.state(srv).press;
        var paper = city ? press.city() : press.papers.values().stream().filter(x -> !x.city()).findFirst().orElseThrow();
        sk.realms.economy.menu.PowerMenu.open(p, sk.realms.economy.menu.PowerMenu.Kind.READ, null, null, sk.realms.economy.content.PowerItems.json(paper.latest()));
    }

    /** Ukážkový svet: noviny, banka, tehelňa na burze a pekáreň hráča, 35 dní hospodárstva skutočnou dennou dávkou, zásahy pečate a ponuky magnátov. */
    private static void powerState(MinecraftServer srv) {
        EconomyState state = EconomyService.state(srv);
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        var level = srv.overworld();
        String account = EconomyService.account(p).id(), owner = p.getUUID().toString(), name = p.getGameProfile().name();
        state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 780_000)), "review", null, 0, 0);
        var llc = sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC;
        var joint = sk.realms.economy.core.company.LegalForm.JOINT_STOCK;
        review(state, p, "Banka Trojlístok", sk.realms.economy.core.company.CompanyType.BANK, joint, 500_000);
        review(state, p, "Kuriér", sk.realms.economy.core.company.CompanyType.PUBLISHER, llc, 40_000);
        review(state, p, "Tehelňa Hlinisko", sk.realms.economy.core.company.CompanyType.CONSTRUCTION, joint, 160_000);
        review(state, p, "U troch klasov", sk.realms.economy.core.company.CompanyType.BAKERY, llc, 20_000);
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        for (var c : sk.realms.economy.world.CompanyService.companiesOf(p)) ids.put(c.name(), c.id());
        String courier = ids.get("Kuriér"), brick = ids.get("Tehelňa Hlinisko"), bakery = ids.get("U troch klasov");
        sk.realms.economy.world.CompanyService.setNpcWorkers(p, courier, 3, 1, 400);
        sk.realms.economy.world.CompanyService.setNpcWorkers(p, brick, 2, 0, 240);
        state.companies().book(brick).profits.addAll(List.of(2_100L, 2_600L, 1_900L, 3_200L));
        var s = sk.realms.economy.world.PowerService.state(srv);
        var market = sk.realms.economy.world.InvestService.market(srv);
        market.seed = 20261222;
        ok(s.press.open(sk.realms.economy.world.FinanceService.ctx(srv), courier, sk.realms.economy.world.CommerceService.key(level, LIS)));
        for (BlockPos b : List.of(KIOSK, TABULA, HOLUBNIK, SACH)) if (level.getBlockEntity(b) instanceof sk.realms.economy.content.PowerBlockEntity be) sk.realms.economy.world.PowerService.placed(p, level, b, be);
        var paper = s.press.paper(courier);
        for (int i = 0; i < 4; i++) paper.stands.add("ukážka " + i);
        paper.price = 4;
        paper.subscription = 3;
        paper.adPrice = 120;
        paper.posterPrice = 25;
        // Banka má pobočku a bankomat, tehelňa a pekáreň tržby od zákazníkov.
        var bank = sk.realms.economy.world.PlayerBankService.ownedBy(p);
        sk.realms.economy.content.PlayerBankBranchBlock.placeAt(level, new BlockPos(232, -60, 0), Direction.SOUTH, bank.id(), bank.displayName());
        sk.realms.economy.content.PlayerBankAtmBlock.placeAt(level, new BlockPos(236, -60, 0), Direction.SOUTH, bank.id(), bank.displayName());
        var events = sk.realms.economy.power.SealBook.Event.values();
        long start = Math.max(state.lastProcessedDay(), s.lastDay);
        for (long d = start + 1; d <= start + 35; d++) {
            var shops = commerce(srv);
            state.companies().book(brick).days.computeIfAbsent(d - 1, k -> new sk.realms.economy.core.company.CompanyRegistry.DayTotals()).revenue += 260 + (d - start) * 9;
            state.companies().book(bakery).days.computeIfAbsent(d - 1, k -> new sk.realms.economy.core.company.CompanyRegistry.DayTotals()).revenue += 310 - (d - start) * 2;
            EconomyService.advance(srv, d);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            if (d == start + 2) sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, sk.realms.economy.net.ExchangeRequest.LIST, brick, "", 0, 560));
            if (d == start + 8) ok(s.seal.event(c, s, name, events[4], 3, "", true));
            if (d == start + 14) ok(s.seal.set(c, s, name, "trust|city", 9_000, sk.realms.economy.power.SealBook.RELEASE, 0));
            if (d == start + 20) ok(s.seal.set(c, s, name, "price|minecraft:iron_ingot", 12, sk.realms.economy.power.SealBook.HOLD, 5));
            if (d == start + 26) ok(s.seal.set(c, s, name, "cbrate|", 300, sk.realms.economy.power.SealBook.HOLD, 28));
            if (d == start + 31) {
                shops.events.events.clear();
                shops.events.plan(state.events(), sk.realms.economy.commerce.MarketEvents.Kind.DROUGHT, d, 6, 110);
            }
            if (d >= start + 32 && paper.nextDay == d + 1) {
                var news = s.press.available(c, paper);
                ok(s.press.print(c, paper, news.stream().filter(x -> x.type.equals("event.drought")).findFirst().orElse(news.getFirst()).id, sk.realms.economy.power.PressBook.PRAISE));
            }
            if (d == start + 33) {
                // Barón nazbieral podiel v tehelni a dal verejnú ponuku.
                var m = s.magnates.get("kral");
                state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, m.account(), 120_000)), "review", null, d, 0);
                // Ostatní predali späť na trh, aby bolo o čo bojovať.
                var holders = market.listings.get(brick).holders;
                for (String h : List.copyOf(holders.keySet())) {
                    if (h.equals(sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT) || h.equals(m.account()) || h.equals(account)) continue;
                    long n = market.shares(c.investCtx(), market.listings.get(brick), h);
                    if (n > 0 && !h.startsWith("fund:")) market.transfer(c.investCtx(), brick, h, sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT, n);
                }
                long have = market.shares(c.investCtx(), market.listings.get(brick), m.account());
                if (have < 310) market.transfer(c.investCtx(), brick, sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT, m.account(), 310 - have);
                var bid = new sk.realms.economy.power.MagnateBook.Bid();
                bid.listing = brick;
                bid.bidder = m.account();
                bid.price = Math.round(market.listings.get(brick).price * 1.18 / 100) * 100;
                bid.start = d;
                bid.end = d + 7;
                bid.tendered = 60;
                s.magnates.bids.clear();
                s.magnates.bids.put(brick, bid);
            }
        }
        var c = sk.realms.economy.world.FinanceService.ctx(srv);
        s.magnates.offers.clear();
        var o = new sk.realms.economy.power.MagnateBook.Offer();
        o.magnate = "kral";
        o.company = bakery;
        o.owner = owner;
        o.price = 26_500;
        o.until = c.day() + 3;
        o.visited = true;
        s.magnates.offers.add(o);
        s.seal.plan(c, s, name, "treasury|", state.ledger().balance(c.cityTreasury()) * 12 / 10, 14, sk.realms.economy.power.SealBook.WAVE, true, true);
        for (BlockPos b : List.of(KIOSK, TABULA, SACH, MESTSKY_KIOSK)) if (level.getBlockEntity(b) instanceof sk.realms.economy.content.PowerBlockEntity be) sk.realms.economy.world.PowerService.refresh(level, be);
        sk.realms.economy.world.FinanceService.dirty(srv);
    }

    private static void ok(sk.realms.economy.power.Power.Result r) {
        if (!r.ok()) throw new IllegalStateException("ukážkové dáta: " + r.refusal());
    }

    // ---------------------------------------------------------------- míľnik 5

    private static final BlockPos HODINY = new BlockPos(-5, -60, 1), VAHY = new BlockPos(45, -60, -3), ZAVORA = new BlockPos(80, -60, 1), PECAT = new BlockPos(130, -60, -1), STOL = new BlockPos(165, -60, -3),
            STOL_MESTA = new BlockPos(200, -60, 0), STOL_CUDZI = new BlockPos(222, -60, 0), STOL_EXEKUTOR = new BlockPos(230, -60, 0), STOL_AUDIT = new BlockPos(238, -60, 0);

    /** Míľnik 5 (veľké fondy, dlhopisy, nebankovka, exekútor, audítor): scéna z tools/review/m5_scene.py. */
    private void capitalScript() {
        java.util.Map<String, String[]> views = stage();
        waitTicks(10);
        server(ReviewCapture::capitalState);
        waitTicks(60);
        client("skryť HUD", mc -> mc.options.hideGui = true);
        for (String n : views.keySet()) scene(views, n);
        client("HUD", mc -> mc.options.hideGui = false);

        openCapital(HODINY);
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.pickStep(0));
        guiShot("equity", "firms", "Firmy vo fonde: čo o nich viem a jedno rozhodnutie medzi výkazmi", null, "Správca klikne na presýpacie hodiny");
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.showReports(true));
        guiShot("equity", "reports", "Výkazy firmy: tržby, výsledok a minuté peniaze", null, "Správca klikne „výkazy“");
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.showReports(false));
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.pickFirm(2));
        guiShot("equity", "ended", "Po predaji hra prezradí, v čom bol problém a čo rozhodnutie spôsobilo", null, "Správca klikne na predanú firmu");
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.selectTab(1));
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.pickOffer(0));
        guiShot("equity", "probe", "Preveriť: za stopy sa platí, výsledok kúpy hra dopredu nepovie", null, "Správca klikne „Preveriť“");
        cap(sk.realms.economy.client.EquityScreen.class, s -> s.selectTab(2));
        guiShot("equity", "investors", "Investori: kto vložil, poplatky a zamknuté peniaze", null, "Správca klikne „Investori“");
        openCapital(VAHY);
        guiShot("hedge", "offers", "Rozdiely cien miest podľa správ; zisk si hráč počíta sám", null, "Správca klikne na váhy");
        cap(sk.realms.economy.client.HedgeScreen.class, s -> s.selectTab(1));
        guiShot("hedge", "carts", "Vozy: čo je na ceste a ako dopadli predošlé obchody", null, "Správca klikne „Vozy“");
        cap(sk.realms.economy.client.HedgeScreen.class, s -> s.selectTab(2));
        guiShot("hedge", "investors", "Investori hedge fondu", null, "Správca klikne „Investori“");
        openCapital(ZAVORA);
        guiShot("infra", "projects", "Projekty: zbierka na most, hotová cesta a mýto", null, "Správca klikne na závoru");
        cap(sk.realms.economy.client.InfraScreen.class, s -> s.pickProject(1));
        guiShot("infra", "road", "Hotová cesta: mýto sa dá meniť", null, "Správca klikne na cestu");
        cap(sk.realms.economy.client.InfraScreen.class, s -> s.selectTab(1));
        guiShot("infra", "site", "Stavba: štyri kroky od zbierky po odovzdanie mestu", null, "Správca klikne „Stavba“");
        cap(sk.realms.economy.client.InfraScreen.class, s -> s.selectTab(2));
        guiShot("infra", "toll", "Mýto: koľko vozov prešlo a koľko išlo okolo", null, "Správca klikne „Mýto“");
        openCapital(STOL);
        guiShot("lender", "requests", "Žiadosti: koho banka odmietla a čo sa stane, keď nezaplatí", null, "Majiteľ nebankovky klikne na stôl");
        cap(sk.realms.economy.client.LenderScreen.class, s -> s.selectTab(1));
        cap(sk.realms.economy.client.LenderScreen.class, s -> s.pickLoan(lateAt(s)));
        guiShot("lender", "debtors", "Dlžníci: počkať, alebo dať vec exekútorovi", null, "Majiteľ klikne „Dlžníci“");
        cap(sk.realms.economy.client.LenderScreen.class, s -> s.selectTab(2));
        guiShot("lender", "cases", "Exekúcie z pohľadu veriteľa", null, "Majiteľ klikne „Exekúcie“");
        openCapital(STOL_EXEKUTOR);
        guiShot("bailiff", "cases", "Exekútor: zapečatiť zástavu, predať hneď alebo vydražiť", null, "Majiteľ exekútorskej firmy klikne na stôl");
        cap(sk.realms.economy.client.BailiffScreen.class, s -> s.pickCase(1));
        guiShot("bailiff", "sealed", "Zapečatená zástava: predaj hneď alebo dražba", null, "Exekútor klikne na ďalšiu vec");
        openCapital(STOL_AUDIT);
        guiShot("audit", "orders", "Audítor: čísla firmy, sklad podľa knihy a naozaj, známka A až E", null, "Majiteľ audítorskej firmy klikne na stôl");
        cap(sk.realms.economy.client.AuditScreen.class, s -> s.selectTab(1));
        guiShot("audit", "given", "Vydané známky a či sedeli", null, "Audítor klikne „Vydané“");
        openCapital(STOL_MESTA);
        guiShot("service", "audit", "Mestský úrad: audit vlastnej firmy", null, "Hráč klikne na úradný stôl bez majiteľa");
        cap(sk.realms.economy.client.ServiceScreen.class, s -> s.selectTab(1));
        cap(sk.realms.economy.client.ServiceScreen.class, s -> s.pickFirm(firmAt(s, "Pražiareň Zrnko")));
        guiShot("service", "traces", "Stopy po podvode: zakryť na čas, alebo sa priznať", null, "Hráč klikne „Stopy“");
        openCapital(STOL_CUDZI);
        cap(sk.realms.economy.client.ServiceScreen.class, s -> s.type("800"));
        cap(sk.realms.economy.client.ServiceScreen.class, s -> s.pickPledge(0));
        guiShot("service", "loan", "Rýchla pôžička v cudzej nebankovke: ručí sa tovarom zo skladu", null, "Hráč klikne na stôl cudzej nebankovky");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(BURZA, "burza", sk.realms.economy.client.ExchangeScreen.class);
        exchange(s -> s.selectTab(sk.realms.economy.client.ExchangeScreen.TAB_FIRM));
        exchange(s -> s.getMenu().view().firms.stream().filter(f -> f.name().equals("Tehelňa Hlinisko")).findFirst().ifPresent(f -> s.selectFirm(f.id())));
        exchange(s -> s.showBonds(true));
        exchange(s -> s.type("20000"));
        waitTicks(20);
        guiShot("exchange", "bond_issue", "Dlhopisy: koľko, za aký úrok a koľko by ľudia požičali", null, "Majiteľ klikne „Dlhopisy“");
        exchange(s -> s.selectTab(sk.realms.economy.client.ExchangeScreen.TAB_FUNDS));
        exchange(s -> s.type("1000"));
        guiShot("exchange", "bonds", "Dlhopisy v meste: komu požičať a akú má známku", null, "Hráč klikne „Fondy“ a „Dlhopisy“");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        server(srv -> sk.realms.economy.menu.FinanceMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.FinanceMenu.Kind.TRADE, null, null, null));
        until("obchod", mc -> mc.screen instanceof sk.realms.economy.client.TradeScreen s && s.getMenu().view() != null);
        waitTicks(10);
        client("mapa", mc -> ((sk.realms.economy.client.TradeScreen) mc.screen).selectTab(2));
        waitTicks(5);
        guiShot("trade", "road", "Mapa obchodu: postavená cesta je plná čiara so závorou a skracuje cestu o deň", null, "Hráč otvorí obchodnú stanicu");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        command("clear @a", "gamemode survival @a");
        for (String i : List.of("fund_hourglass", "fund_scales", "toll_gate", "office_desk")) command("give @a realms_economy:" + i + " 1");
        server(srv -> {
            var bonds = sk.realms.economy.world.CapitalService.state(srv).bonds.bonds;
            srv.getPlayerList().getPlayers().getFirst().getInventory().add(sk.realms.economy.world.CapitalService.bond(bonds.getFirst(), 1_000));
        });
        waitTicks(60);
        client("inventár", mc -> { mc.gui.getChat().clearMessages(true); mc.setScreen(new InventoryScreen(mc.player)); });
        waitTicks(20);
        shot("inventory", "Predmety míľnika 5", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private void openCapital(BlockPos pos) {
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(pos, "okno", sk.realms.economy.client.CapitalScreen.class);
        client("chat", mc -> mc.gui.getChat().clearMessages(true));
    }

    private <S extends sk.realms.economy.client.CapitalScreen> void cap(Class<S> type, Consumer<S> action) {
        client("okno", mc -> action.accept(type.cast(mc.screen)));
        waitTicks(5);
    }

    private static int firmAt(sk.realms.economy.client.CapitalScreen s, String name) {
        var all = s.getMenu().view().companies;
        for (int i = 0; i < all.size(); i++) if (all.get(i).name().equals(name)) return i;
        return 0;
    }

    private static void ok(sk.realms.economy.capital.Capital.Result r) {
        if (!r.ok()) throw new IllegalStateException("ukážkové dáta: " + r.refusal());
    }

    /** Ukážkový svet: tri fondy jednej spoločnosti, nebankovka, exekútor, audítor a tehelňa hráča, 36 dní skutočnou dennou dávkou. */
    private static void capitalState(MinecraftServer srv) {
        EconomyState state = EconomyService.state(srv);
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        var level = srv.overworld();
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 700_000)), "review", null, 0, 0);
        var llc = sk.realms.economy.core.company.LegalForm.LLC;
        review(state, p, "Fondy Kotva", sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY, llc, 60_000);
        review(state, p, "Pôžičky Vrana", sk.realms.economy.core.company.CompanyType.MONEYLENDER, llc, 25_000);
        review(state, p, "Pôžičky Straka", sk.realms.economy.core.company.CompanyType.MONEYLENDER, llc, 25_000);
        review(state, p, "Exekúcie Havran", sk.realms.economy.core.company.CompanyType.BAILIFF, llc, 20_000);
        review(state, p, "Audit Sova", sk.realms.economy.core.company.CompanyType.AUDITOR, llc, 20_000);
        review(state, p, "Tehelňa Hlinisko", sk.realms.economy.core.company.CompanyType.CONSTRUCTION, llc, 30_000);
        review(state, p, "Pražiareň Zrnko", sk.realms.economy.core.company.CompanyType.WORKSHOP, llc, 15_000);
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        for (var c : sk.realms.economy.world.CompanyService.companiesOf(p)) {
            ids.put(c.name(), c.id());
            // Ceny auditu a úradov rastú s mestom: ukážkové firmy musia mať na účte dosť na všetky kroky.
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, c.accountId(), 60_000)), "review", null, 0, 0);
        }
        String kotva = ids.get("Fondy Kotva"), vrana = ids.get("Pôžičky Vrana"), havran = ids.get("Exekúcie Havran"), sova = ids.get("Audit Sova"), brick = ids.get("Tehelňa Hlinisko"), roast = ids.get("Pražiareň Zrnko");
        sk.realms.economy.world.CompanyService.setNpcWorkers(p, brick, 2, 0, 240);
        var s = sk.realms.economy.world.CapitalService.state(srv);
        s.seed = 20261222;
        var r = sk.realms.economy.config.CapitalConfig.rules();
        var kinds = sk.realms.economy.capital.FundBook.Kind.values();
        long start = Math.max(state.lastProcessedDay(), s.lastDay);
        for (long d = start + 1; d <= start + 36; d++) {
            state.companies().book(brick).days.computeIfAbsent(d - 1, k -> new sk.realms.economy.core.company.CompanyRegistry.DayTotals()).revenue += 380 + (d - start) * 6;
            state.companies().book(roast).days.computeIfAbsent(d - 1, k -> new sk.realms.economy.core.company.CompanyRegistry.DayTotals()).revenue += 40;
            EconomyService.advance(srv, d);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            var trade = s.finance().trade;
            int n = (int) (d - start);
            if (n == 4) {
                for (var k : kinds) ok(s.funds.open(c, r, me, kotva, k, 200, 2_000));
                s.funds.trust.put(kotva, 7_200);
                ok(s.funds.invest(c, r, s, account, s.funds.of(kotva, kinds[0]).id, 90_000));
                ok(s.funds.invest(c, r, s, account, s.funds.of(kotva, kinds[1]).id, 40_000));
                ok(s.infra.start(c, s.funds.of(kotva, kinds[2]), 1));
                ok(s.funds.invest(c, r, s, account, s.funds.of(kotva, kinds[2]).id, 40_000));
            }
            var pe = s.funds.of(kotva, kinds[0]);
            var hedge = s.funds.of(kotva, kinds[1]);
            if (n == 5) {
                firm(s, 0, 24_000, sk.realms.economy.capital.EquityBook.Problem.LEADER, 38, 40, List.of(4_100L, 3_600L, 3_100L, 2_750L));
                firm(s, 1, 30_000, sk.realms.economy.capital.EquityBook.Problem.THEFT, 11, 6, List.of(4_000L, 4_050L, 4_100L, 4_150L));
                firm(s, 10, 21_000, sk.realms.economy.capital.EquityBook.Problem.NAME, 24, 4, List.of(3_000L, 2_980L, 2_950L, 2_930L));
                for (int i : new int[]{0, 1, 10}) {
                    ok(s.equity.probe(c, pe, 9_000 + i, i == 0 ? 0 : 1));
                    if (i != 0) ok(s.equity.buy(c, r, pe, 9_000 + i));
                }
                ok(s.equity.decide(c, pe, 9_010, 5));
            }
            if (n == 21) ok(s.equity.buy(c, r, pe, 9_000));
            if (n == 26) ok(s.equity.decide(c, pe, 9_010, 7));
            if (n == 34) ok(s.equity.decide(c, pe, 9_001, 3));
            if (n == 14 || n == 24 || n == 34) {
                s.hedge.offers(c, trade).stream().max(java.util.Comparator.comparingDouble(o -> (o.sell() - o.buy()) * (double) o.depth()))
                        .ifPresent(o -> s.hedge.send(c, s, trade, hedge, o.good(), 10));
            }
            if (n >= 5 && n <= 14) {
                var road = s.infra.site(sk.realms.economy.capital.InfraBook.Project.ROAD);
                long missing = road.project.cost - state.ledger().balance(s.funds.of(kotva, kinds[2]).account());
                if (road.state == sk.realms.economy.capital.InfraBook.RAISING && missing > 0) ok(s.funds.invest(c, r, s, account, s.funds.of(kotva, kinds[2]).id, missing));
            }
            if (n == 32) {
                ok(s.infra.start(c, s.funds.of(kotva, kinds[2]), 0));
                ok(s.funds.invest(c, r, s, account, s.funds.of(kotva, kinds[2]).id, 20_000));
            }
            if (n == 8 || n == 14 || n == 20 || n == 25 || n == 30 || n == 34) for (var a : List.copyOf(s.lender.offers(vrana)).subList(0, Math.min(2, s.lender.offers(vrana).size()))) ok(s.lender.lend(c, s, me, vrana, a.id));
            if (n == 20) ok(s.audits.order(c, r, s, me, roast, true));
            if (n == 33) {
                ok(s.audits.order(c, r, s, me, ids.get("Pôžičky Straka"), false));
                ok(s.bonds.issue(c, r, s, me, ids.get("Pôžičky Straka"), 30_000, 600, 56));
            }
            if (n == 28) ok(s.audits.order(c, r, s, me, brick, false));
            if (n == 12 || n == 30) for (var o : List.copyOf(s.audits.of(sova))) if (o.given < 0) {
                ok(s.audits.give(c, s, me, o.id, o.debt > o.cash ? 3 : 1, false));
                break;
            }
            // Dlžníci, ktorí prestali platiť: jedna zástava je predaná, druhá zapečatená, tretia vec nová a štvrtý čaká na rozhodnutie.
            if (n == 24 || n == 33) {
                ok(s.lender.handle(c, r, s, me, late(s, vrana, d), true));
                for (var x : s.bailiffs.of(havran)) if (x.status == sk.realms.economy.capital.BailiffBook.ORDERED) ok(s.bailiffs.accept(c, r, me, x.id));
            }
            if (n == 28) for (var x : s.bailiffs.of(havran)) if (x.status == sk.realms.economy.capital.BailiffBook.SEALED) ok(s.bailiffs.sell(c, r, s, me, x.id, false));
            if (n == 36) {
                ok(s.lender.handle(c, r, s, me, late(s, vrana, d), true));
                late(s, vrana, d);
            }
        }
        var trace = new sk.realms.economy.capital.TraceBook.Trace();
        trace.company = roast;
        trace.player = me;
        trace.weight = 20;
        trace.gain = 2_000;
        trace.day = start + 30;
        s.traces.traces.add(trace);
        for (String g : List.of("minecraft:iron_ingot", "minecraft:white_wool", "minecraft:coal")) state.market().addToWarehouse(me, g, 48);
        // Druhá nebankovka patrí niekomu inému, aby sa dalo ukázať, čo vidí zákazník.
        state.companies().transfer(ids.get("Pôžičky Straka"), sk.realms.economy.core.company.OwnerKind.PLAYER, friend("Lucka").toString());
        java.util.Map<BlockPos, String> owners = java.util.Map.of(HODINY, kotva, VAHY, kotva, ZAVORA, kotva, STOL, vrana, STOL_CUDZI, ids.get("Pôžičky Straka"), STOL_EXEKUTOR, havran, STOL_AUDIT, sova);
        owners.forEach((at, id) -> {
            if (level.getBlockEntity(at) instanceof sk.realms.economy.content.CapitalBlockEntity be) {
                be.setCompany(id);
                sk.realms.economy.world.CapitalService.refresh(level, be);
            }
        });
        if (level.getBlockEntity(STOL_MESTA) instanceof sk.realms.economy.content.CapitalBlockEntity be) sk.realms.economy.world.CapitalService.refresh(level, be);
        sk.realms.economy.world.FinanceService.dirty(srv);
    }

    private static long late(sk.realms.economy.capital.CapitalState s, String lender, long day) {
        var l = s.lender.loans.stream().filter(x -> x.lender.equals("company:" + lender) && x.who.pledgeValue > 0 && x.status <= sk.realms.economy.capital.LenderBook.LATE).findFirst().orElseThrow();
        l.status = sk.realms.economy.capital.LenderBook.LATE;
        l.until = day;
        return l.id;
    }

    private static int lateAt(sk.realms.economy.client.CapitalScreen s) {
        var all = s.getMenu().view().loans;
        for (int i = 0; i < all.size(); i++) if (all.get(i).status() == sk.realms.economy.capital.LenderBook.LATE) return i;
        return 0;
    }

    private static void firm(sk.realms.economy.capital.CapitalState s, int name, long price, sk.realms.economy.capital.EquityBook.Problem problem, int stock, int left, List<Long> revenue) {
        var f = new sk.realms.economy.capital.EquityBook.Firm();
        f.id = 9_000 + name;
        f.name = name;
        f.trade = sk.realms.economy.capital.EquityBook.Trade.values()[name % 6];
        f.problem = problem;
        f.price = price;
        f.base = price * 3 / 2;
        f.stockDays = stock;
        f.left = left;
        f.until = Long.MAX_VALUE;
        f.revenue.addAll(revenue);
        f.options.addAll(problem == sk.realms.economy.capital.EquityBook.Problem.NAME ? List.of(1, 3, 5, 6) : problem == sk.realms.economy.capital.EquityBook.Problem.THEFT ? List.of(0, 3, 4, 6) : List.of(0, 1, 2, 6));
        s.equity.firms.add(f);
    }

    private void scene(java.util.Map<String, String[]> views, String name) {
        String[] v = views.get(name);
        command("gamemode spectator @a", "tp @a " + String.join(" ", v[2], v[3], v[4], v[5], v[6]));
        waitTicks(40);
        client("chat", mc -> mc.gui.getChat().clearMessages(true));
        shot("scene/" + name, v[1], "block", name, null);
        command("gamemode creative @a");
    }

    private static sk.realms.economy.finance.FinanceState finance(MinecraftServer srv) { return sk.realms.economy.world.FinanceService.state(srv); }

    private static sk.realms.economy.net.FinanceSnapshot.View finView() { return ((sk.realms.economy.client.FinanceScreen) Minecraft.getInstance().screen).getMenu().view(); }

    private void openFinance(BlockPos pos) {
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        open(pos, "okno", sk.realms.economy.client.FinanceScreen.class);
        client("chat", mc -> mc.gui.getChat().clearMessages(true));
    }

    private void openLoans(BlockPos pos, String bank) {
        server(srv -> sk.realms.economy.menu.FinanceMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.FinanceMenu.Kind.LOANS, srv.overworld(), pos, null, bank));
        until("úvery", mc -> mc.screen instanceof sk.realms.economy.client.LoanScreen s && s.getMenu().view() != null);
        waitTicks(10);
    }

    private void fin(Consumer<sk.realms.economy.client.FinanceScreen> action) {
        client("okno", mc -> action.accept((sk.realms.economy.client.FinanceScreen) mc.screen));
        waitTicks(5);
    }

    private void financeRequest(int action, java.util.function.Supplier<String> id, String target, int a, int b, long amount) {
        client("žiadosť " + action, mc -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new sk.realms.economy.net.FinanceRequest(mc.player.containerMenu.containerId, action, id.get(), target, a, b, amount)));
        waitTicks(12);
    }

    /** Ukážkový svet: firmy hráča, 30 dní hospodárstva, úvery, zásielky a dva poistené domy. */
    private static void financeState(MinecraftServer srv) {
        EconomyState state = EconomyService.state(srv);
        ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
        String account = EconomyService.account(p).id(), owner = p.getUUID().toString(), name = p.getGameProfile().name();
        state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 1_300_000)), "review", null, 0, 0);
        var joint = sk.realms.economy.core.company.LegalForm.JOINT_STOCK;
        review(state, p, "Šimonova banka", sk.realms.economy.core.company.CompanyType.BANK, joint, 500_000);
        review(state, p, "Šimon Holding", sk.realms.economy.core.company.CompanyType.HOLDING, joint, 150_000);
        review(state, p, "Tehelňa Šimon", sk.realms.economy.core.company.CompanyType.CONSTRUCTION, joint, 40_000);
        review(state, p, "Pekáreň U Šimona", sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC, 15_000);
        review(state, p, "Rybári od mosta", sk.realms.economy.core.company.CompanyType.FISHERY, sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC, 6_000);
        review(state, p, "Drevorubači", sk.realms.economy.core.company.CompanyType.FORESTRY, sk.realms.economy.core.company.LegalForm.SOLE_TRADER, 2_000);
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        for (var c : sk.realms.economy.world.CompanyService.companiesOf(p)) ids.put(c.name(), c.id());
        for (Object[] g : new Object[][]{{"minecraft:bread", 320}, {"minecraft:oak_log", 500}, {"minecraft:wheat", 900}}) state.market().addToWarehouse(owner, (String) g[0], (Integer) g[1]);
        var city = sk.realms.economy.world.PlayerBankService.wire(srv);
        var market = sk.realms.economy.world.InvestService.market(srv);
        var f = finance(srv);
        f.seed = 20261222;
        var rules = sk.realms.economy.config.NpcConfig.rules();
        String h = ids.get("Šimon Holding"), brick = ids.get("Tehelňa Šimon"), bakery = ids.get("Pekáreň U Šimona"), fish = ids.get("Rybári od mosta");
        long start = city.lastProcessedDay();
        var ctx = sk.realms.economy.world.FinanceService.ctx(srv);
        for (String d : List.of(brick, bakery, fish, ids.get("Drevorubači"), ids.get("Šimonova banka"))) f.holding.attach(ctx, h, owner, d);
        f.holding.manage(ctx, h, owner, brick, 3, 1, 4);
        f.holding.manage(ctx, h, owner, bakery, 2, 2, 0);
        f.credit.take(ctx, sk.realms.economy.core.company.Company.accountId(brick), owner, "city", 100, 8, 0, "", 0);
        for (long d = start + 1; d <= start + 30; d++) {
            sk.realms.economy.world.PlayerBankService.wire(state, city, rules, d);
            city.onNewDay(state.ledger(), state.events(), state.centralBank(), rules, d);
            sk.realms.economy.world.InvestService.advance(market, state, city, d);
            sk.realms.economy.world.FinanceService.advance(f, state, city, market, d);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            if (d == start + 8) {
                ok(f.credit.take(c, account, owner, "city", Math.min(2_000, f.credit.freeLimit(c, account)), 13, 0, "", 0));
                ok(f.credit.take(c, account, owner, "merchant", Math.min(1_500, f.credit.collateralValue(c, 1, "minecraft:oak_log", 400)), 8, 1, "minecraft:oak_log", 400));
                ok(f.trade.send(c, owner, brick, sk.realms.economy.finance.TradeBook.City.PORT, "minecraft:bread", 64, true, false));
            }
            if (d == start + 24) f.credit.lookup(c, sk.realms.economy.core.company.Company.accountId(ids.get("Šimonova banka")), "Šimonova banka", account);
            if (d == start + 28) {
                ok(f.trade.send(c, owner, brick, sk.realms.economy.finance.TradeBook.City.PORT, "minecraft:bread", 120, true, false));
                ok(f.trade.send(c, owner, bakery, sk.realms.economy.finance.TradeBook.City.HIGH, "minecraft:wheat", 400, true, true));
            }
            if (d == start + 30) {
                ok(f.trade.send(c, owner, brick, sk.realms.economy.finance.TradeBook.City.HIGH, "minecraft:iron_ingot", 80, false, false));
                f.credit.lookup(c, account, name, city.activeFirms().get(0).id());
                f.credit.lookup(c, account, name, city.activeFirms().get(1).id());
            }
        }
        // Dlžníci vlastnej banky s meškaním.
        String bank = city.playerBanks().getFirst().id();
        for (Object[] x : new Object[][]{{bakery, 4_000L, 420L, 4, 1}, {fish, 9_000L, 1_860L, 9, 3}}) {
            var l = new sk.realms.economy.finance.Loan();
            l.id = f.credit.nextId++;
            l.borrower = sk.realms.economy.core.company.Company.accountId((String) x[0]);
            l.owner = owner;
            l.bank = bank;
            l.principal = 9_000;
            l.left = (Long) x[1];
            l.weeks = 13;
            l.rateBps = 60;
            l.day = 5;
            l.nextDue = start + 32;
            l.owedPrincipal = (Long) x[2];
            l.lateSince = start + 30 - (Integer) x[3];
            l.reminders = (Integer) x[4];
            f.credit.loans.add(l);
        }
        var c = sk.realms.economy.world.FinanceService.ctx(srv);
        sk.realms.economy.world.FinanceService.dirty(srv);
    }

    private static void ok(sk.realms.economy.finance.Finance.Result r) {
        if (!r.ok()) throw new IllegalStateException("ukážkové dáta: " + r.refusal()); // v logu servera
    }

    private void finish() {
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
        guiShot("central_bank_counter", "empty", "Nový účet, prázdny slot", null, null);

        input(() -> new ItemStack(Items.DIAMOND, 40));
        guiShot("central_bank_counter", "sell_preview", "Vložených 40 diamantov – náhľad výkupu", null, "Hráč vloží 40 diamantov do slotu");
        button(CounterMenu.BUTTON_INPUT);
        guiShot("central_bank_counter", "sold", "Po stlačení „Predať CB“ (limit 32 ks)", CounterMenu.BUTTON_INPUT, null);
        input(() -> new ItemStack(Items.DIAMOND, 8));
        guiShot("central_bank_counter", "limit", "Ďalšie diamanty po vyčerpaní limitu", null, "Hráč vloží ďalšie diamanty");
        input(() -> ItemStack.EMPTY);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Mestská banka: bankomat bez karty, prepážka (výber, vklad, karta, terminál, ohlásený výber), bankomat s kartou, terminál. */
    /** Míľnik Firmy: blok registra, založenie, karta výsledku (s dátami za 7 dní), ľudia a mzdy. */
    private void companyScript() {
        BlockPos pos = new BlockPos(0, -60, 0);
        Identifier id = sk.realms.economy.content.CompanyContent.COMPANY_REGISTRY.getId();
        command("fill -3 -60 -3 3 -56 3 minecraft:air", "setblock 0 -60 0 " + id + "[facing=south]",
                "setblock 0 -59 0 " + id + "[facing=south,half=upper]");
        client("skryť HUD", mc -> mc.options.hideGui = true);
        view(id, "south", "Register firiem – spredu", 0.5, 3.6, 180, 12);
        view(id, "top", "Register firiem – šikmo zhora", 0.5 + 2.9, 0.5 + 2.9, 135, 28);
        view(id, "east", "Register firiem – z boku", 0.5 + 3.4, 0.5, 90, 12);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE,
                    EconomyService.account(p).id(), 20_000, "", "", 0, 0);
        });

        open(pos, "register firiem", sk.realms.economy.client.CompanyScreen.class);
        guiShot("company_registry", "empty", "Moje firmy – hráč ešte nemá firmu", null, null);
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.REGISTER));
        guiShot("company_registry", "register", "Register mesta – všetky firmy v meste", null, "Hráč klikne na záložku „Register mesta“");
        openBusiness(sk.realms.economy.core.company.CompanyType.BAKERY, "Pekáreň U Šimona");
        open(pos, "register firiem", sk.realms.economy.client.CompanyScreen.class);
        companyClient(s -> s.select(0));
        waitTicks(10);
        guiShot("company_registry", "result_new", "Podnik – záložka Výsledok, nový podnik bez činnosti", null, "Hráč otvorí podnik za jednu cenu");

        // Týždeň prevádzky: 3 NPC pracovníci, tržby od zákazníkov cez terminál firmy, poplatky banky.
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            EconomyState st = EconomyService.state(srv);
            sk.realms.economy.core.company.Company c = sk.realms.economy.world.CompanyService.companiesOf(p).getFirst();
            sk.realms.economy.world.CompanyService.setNpcWorkers(p, c.id(), 3, 0, 240);
            String customer = st.playerAccount(java.util.UUID.nameUUIDFromBytes("review-customer".getBytes()), "Zákazník", 0).id();
            st.ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, customer, 50_000, "", "", 0, 0);
            long[] sales = {400, 750, 200, 900, 1_300, 600, 1_100};
            long start = st.lastProcessedDay();
            for (int i = 0; i < sales.length; i++) {
                long d = start + i;
                st.ledger().post(sk.realms.economy.core.TxType.CARD_PAYMENT, List.of(
                        new sk.realms.economy.core.Leg(customer, c.accountId(), sales[i]),
                        new sk.realms.economy.core.Leg(c.accountId(), st.cityBank().accountId(), Math.max(1, sales[i] / 100))), "terminal", "", d, 0);
                st.advanceTo(d + 1, 7);
            }
            if (p.containerMenu instanceof sk.realms.economy.menu.CompanyMenu m) m.sendSnapshot(p);
        });
        waitTicks(10);
        guiShot("company_registry", "result_current", "Výsledok – rozpracované obdobie", null, "Uplynulo 7 herných dní");
        companyClient(s -> s.togglePeriod(true));
        guiShot("company_registry", "result_last", "Výsledok za 7 dní: tržby, mzdy, náklady, zisk, graf a veta", null, "Hráč stlačí „Minulých 7 dní“");
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.STAFF));
        guiShot("company_registry", "staff", "Ľudia – 3 NPC pracovníci a mzdy", null, "Hráč klikne na záložku „Ľudia“");
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.INFO));
        guiShot("company_registry", "info", "Pohyby peňazí a zatvorenie", null, "Hráč klikne na záložku „Pohyby“");
        companyClient(s -> s.closeCompany(false));
        guiShot("company_registry", "info_close", "Pohyby – potvrdenie zatvorenia podniku", null, "Hráč stlačí „Zatvoriť firmu“");
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.HOME));
        guiShot("company_registry", "list", "Moje firmy – karta firmy so zostatkom a trendom", null, "Hráč stlačí „◂ Moje firmy“");
        companyClient(s -> s.show(sk.realms.economy.client.CompanyScreen.Page.REGISTER));
        guiShot("company_registry", "register_full", "Register mesta s firmou hráča", null, "Záložka „Register mesta“");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /**
     * Cesta nového hráča v survivale: každý recept vyrobí cez knihu receptov na ponku, blok položí a otvorí klikom,
     * potom zarobí prvé peniaze, vybaví kartu, založí živnosť, najme ľudí a otvorí predajňu. Čo nejde, zapíše sa do chýb.
     */
    /** Druhé hranie po opravách z testovania: sprievodca, založenie firmy s výbavou, sklad predajne, karta, pečať. */
    private void checkScript() {
        command("kill @e[type=!player]", "gamemode survival @a", "difficulty peaceful");
        waitTicks(20);
        shot("gui/kontrola/01_vitaj", "Prvé prihlásenie: kniha a stánok v batohu, správa v chate", "gui", "realms_economy:kontrola", null);
        command("execute as @a run sprievodca");
        until("sprievodca", mc -> mc.screen instanceof sk.realms.economy.client.GuideScreen g && g.getMenu().view() != null);
        waitTicks(10);
        guiShot("kontrola", "02_sprievodca", "Sprievodca: prvé peniaze", null, null);
        for (int i = 1; i < 6; i++) {
            int tab = i;
            client("kapitola", mc -> { if (mc.screen instanceof sk.realms.economy.client.GuideScreen g && tab < g.getMenu().view().chapters().size()) g.selectTab(tab); });
            waitTicks(8);
            guiShot("kontrola", "03_sprievodca_" + i, "Sprievodca: kapitola " + (i + 1), null, null);
        }
        client("zavrieť", mc -> mc.setScreen(null));
        java.util.Map<String, BlockPos> at = new java.util.HashMap<>();
        List<String> blocks = List.of("market_stall", "bank_counter", "company_registry", "shop_counter", "exchange");
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos pos = new BlockPos(i * 9, -60, 0);
            at.put(blocks.get(i), pos);
            craftAndOpen(blocks.get(i), pos);
        }
        command("clear @a", "give @a minecraft:oak_log 64", "give @a minecraft:iron_ingot 64", "give @a minecraft:bread 64");
        useBlock(at.get("market_stall"));
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:iron_ingot"));
        typeMarket("64", "");
        press("Predať");
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:oak_log"));
        typeMarket("64", "");
        press("Predať");
        guiShot("kontrola", "04_trh", "Prvé peniaze bez diamantov: drevo a železo mestu", null, null);
        useBlock(at.get("bank_counter"));
        press("Vydať kartu");
        guiShot("kontrola", "05_karta", "Karta: jedna platná, ďalšia nahradí starú", null, null);
        useBlock(at.get("shop_counter"));
        waitTicks(10);
        guiShot("kontrola", "06_otvorenie", "Prázdny pult: 26 podnikov", null, null);
        foundHere(sk.realms.economy.core.company.CompanyType.BAKERY, "Pekáreň U Šimona");
        guiShot("kontrola", "07_podnik", "Nový podnik s prvým tovarom", null, null);
        com(s -> ((sk.realms.economy.client.ShopScreen) s).open(sk.realms.economy.client.ShopScreen.Side.STAFF));
        guiShot("kontrola", "09_ludia", "Predavači: koľko a za akú mzdu", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        command("execute as @a run sprievodca");
        until("sprievodca", mc -> mc.screen instanceof sk.realms.economy.client.GuideScreen g && g.getMenu().view() != null);
        client("kapitola", mc -> ((sk.realms.economy.client.GuideScreen) mc.screen).selectTab(1));
        waitTicks(8);
        guiShot("kontrola", "13_sprievodca_postup", "Sprievodca si kroky odškrtol sám", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        // Opravy z PR 52: čas sa dá pretočiť príkazom a zápisník funguje ďaleko od blokov.
        java.util.concurrent.atomic.AtomicLong dayBefore = new java.util.concurrent.atomic.AtomicLong(-1), started = new java.util.concurrent.atomic.AtomicLong();
        server(srv -> {
            dayBefore.set(EconomyService.day(srv));
            started.set(System.nanoTime());
            srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "pretoc 7");
        });
        until("pretočenie 7 dní", mc -> dayBefore.get() >= 0 && EconomyService.day(mc.getSingleplayerServer()) >= dayBefore.get() + 7);
        client("čas", mc -> RealmsEconomy.LOGGER.info("[review] pretoc 7: deň {} -> {} za {} ms", dayBefore.get(), EconomyService.day(mc.getSingleplayerServer()), (System.nanoTime() - started.get()) / 1_000_000));
        command("tp @a 400 -60 400 0 0");
        waitTicks(40);
        shot("gui/kontrola/13b_po_tyzdni", "Po pretočení 7 dní: správy v chate", "gui", "realms_economy:kontrola", null);
        hubOpen();
        hub(x -> { x.open("firms"); x.pickFirm(0); });
        guiShot("kontrola", "13c_zapisnik", "Zápisník 400 blokov od predajne", null, null);
        client("otvoriť predajňu", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.SHOP, ((sk.realms.economy.client.HubScreen) mc.screen).getMenu().view().firms.getFirst().id()));
        until("predajňa", mc -> mc.screen instanceof sk.realms.economy.client.CommerceScreen x && x.getMenu().view() != null);
        waitTicks(15);
        guiShot("kontrola", "13d_podnik", "Podnik po týždni, otvorený z menu", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        command("tp @a 36 -60 3 180 20");
        waitTicks(40);
        useBlock(at.get("exchange"));
        guiShot("kontrola", "14_burza", "Kurzová tabuľa na začiatku: kedy budú akcie", null, null);
        exchange(s -> s.selectTab(sk.realms.economy.client.ExchangeScreen.TAB_FUNDS));
        guiShot("kontrola", "15_fondy", "Fondy", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        openMight();
        mightTour("kontrola");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Pekáreň, ktorá týždeň predáva, a potom pečať s radami (docs/economy/53). */
    private void sealScript() {
        command("kill @e[type=!player]", "clear @a", "gamemode survival @a", "difficulty peaceful");
        waitTicks(10);
        java.util.Map<String, BlockPos> at = new java.util.HashMap<>();
        List<String> blocks = List.of("market_stall", "company_registry", "shop_counter");
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos pos = new BlockPos(i * 9, -60, 0);
            at.put(blocks.get(i), pos);
            craftAndOpen(blocks.get(i), pos);
        }
        command("clear @a", "give @a minecraft:iron_ingot 192", "give @a minecraft:bread 64");
        useBlock(at.get("market_stall"));
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:iron_ingot"));
        for (int i = 0; i < 3; i++) {
            typeMarket("64", "");
            press("Predať");
        }
        useBlock(at.get("shop_counter"));
        waitTicks(10);
        foundHere(sk.realms.economy.core.company.CompanyType.BAKERY, "Pekáreň U Šimona");
        client("zavrieť", mc -> mc.setScreen(null));
        java.util.concurrent.atomic.AtomicLong before = new java.util.concurrent.atomic.AtomicLong(-1);
        for (int day = 0; day < 4; day++) {
            before.set(-1);
            // Posledný deň tovaru nestačí, aby bolo vidno radu o zásobe.
            int stock = day == 3 ? 14 : 200;
            server(srv -> {
                for (var shop : sk.realms.economy.world.CommerceService.state(srv).shops.shops.values()) for (var l : shop.lines) l.stock = stock;
                before.set(EconomyService.day(srv));
                srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "pretoc 1");
            });
            until("pretočenie dňa", mc -> before.get() >= 0 && EconomyService.day(mc.getSingleplayerServer()) > before.get());
            waitTicks(5);
        }
        client("chat", mc -> mc.gui.getChat().clearMessages(false));
        openMight();
        mightTour("pecat");
        client("zavrieť", mc -> mc.setScreen(null));
        hubOpen();
        hub(x -> x.page(sk.realms.economy.client.HubScreen.ADVICE));
        guiShot("pecat", "menu_rady", "Hlavné menu: rady pre môj podnik", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Moc: všetkých 64, každá skupina, výber cieľa, spustenie, denník a tajomstvá. */
    private void mightTour(String scene) {
        guiShot(scene, "moc_00_otvorenie", "Moc hneď po otvorení", null, "Operátor použije cisársku pečať");
        might(x -> x.show(sk.realms.economy.client.MightScreen.Page.ALL));
        waitTicks(20);
        guiShot(scene, "moc_01_vsetky", "Všetkých 64 mocí", null, "Operátor klikne „Všetkých 64“");
        for (int i = 0; i < sk.realms.economy.power.Might.GROUPS; i++) {
            int group = i;
            might(x -> x.choose(sk.realms.economy.power.Might.of(group, 2)));
            waitTicks(20);
            guiShot(scene, "moc_1" + i + "_" + sk.realms.economy.power.Might.group(i), "Skupina mocí " + (i + 1), null, "Operátor klikne na skupinu");
        }
        might(x -> x.choose(sk.realms.economy.power.Might.PRICE));
        might(x -> x.aim(0));
        might(x -> x.force(2, 2, true));
        waitTicks(20);
        guiShot(scene, "moc_20_cena", "Cena tovaru na 7 dní", null, "Operátor vyberie tovar a silu");
        might(x -> x.run());
        waitTicks(6);
        guiShot(scene, "moc_21_spustene", "Práve spustená moc", null, "Operátor klikne „Spustiť“");
        might(x -> x.choose(sk.realms.economy.power.Might.PANIC));
        might(x -> x.type("42"));
        waitTicks(20);
        guiShot(scene, "moc_22_presne", "Vlastné presné číslo", null, "Operátor napíše 42");
        might(x -> x.choose(sk.realms.economy.power.Might.SEE_ALL));
        might(x -> x.run());
        waitTicks(10);
        guiShot(scene, "moc_23_vidis", "Vidíš všetko beží", null, null);
        might(x -> x.show(sk.realms.economy.client.MightScreen.Page.SECRETS));
        guiShot(scene, "moc_24_tajomstva", "Čo nevie nikto iný", null, null);
        might(x -> x.show(sk.realms.economy.client.MightScreen.Page.LOG));
        guiShot(scene, "moc_25_dennik", "Denník: každá moc sa dá vrátiť", null, "Operátor klikne „Denník“");
        might(x -> x.open(2));
        waitTicks(20);
        guiShot(scene, "moc_26_plati", "Čo práve platí", null, null);
    }

    /** Mesto po dvoch týždňoch, budova banky a pred ňou operátor s pečaťou (docs/economy/60). */
    private void mightScript() {
        command("time set 1000", "clear @a", "kill @e[type=!player]");
        days(3);
        waitTicks(40);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.GuideTrack.hide(p, true);
            srv.getPlayerList().op(p.nameAndId());
            EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 400_000, "", "", 0, 0);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            var s = commerce(srv);
            var types = List.of(sk.realms.economy.core.company.CompanyType.BANK, sk.realms.economy.core.company.CompanyType.BAKERY);
            for (int i = 0; i < 2; i++) {
                var r = sk.realms.economy.world.CompanyService.open(p, List.of("Zlatý dukát", "Zlatá kôrka").get(i), types.get(i), true, "moc" + i);
                if (r == null || !r.ok()) throw new IllegalStateException("Podnik: " + (r == null ? "zákaz" : r.refusal()));
                String id = r.company().id();
                if (i == 1) {
                    s.shops.open(c, id, "minecraft:overworld|200|-60|0");
                    s.shops.stockUp(c, sk.realms.economy.config.CommerceConfig.rules(), s.shops.shops.get(id), s.live);
                    continue;
                }
                var info = sk.realms.economy.world.VenuePlan.all().stream().filter(x -> x.kind().contains("bank")).findFirst().orElseThrow();
                var facing = net.minecraft.core.Direction.SOUTH;
                sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), info.id(), id, "Zlatý dukát", p.getUUID().toString(), info.origin(new BlockPos(0, -60, 0), facing), facing);
            }
        });
        for (int k = 0; k < 2; k++) {
            days(7);
            waitTicks(60);
        }
        command("tp @a 0 -60 26 180 -14", "time set 6000", "weather clear");
        waitTicks(120);
        openMight();
        guiShot("moci", "banka", "Moc namierená na banku", null, "Operátor sa pozrie na banku a použije pečať");
        might(x -> x.choose(sk.realms.economy.power.Might.RUN));
        waitTicks(20);
        guiShot("moci", "napor", "Nápor na banku", null, "Operátor klikne „Nápor na banku“");
        mightTour("moci");
        client("zavrieť", mc -> mc.player.closeContainer());
        command("tp @a 60 -60 60 0 0");
        waitTicks(60);
        openMight();
        might(x -> x.choose(sk.realms.economy.power.Might.BUILD));
        might(x -> x.aim(0));
        might(x -> x.run());
        waitTicks(5);
        client("zavrieť", mc -> mc.player.closeContainer());
        command("tp @a 60 -60 48 0 0");
        waitTicks(100);
        shot("moci_budova", "Postavená budova", "world", null, null);
    }

    private void newPlayerScript(boolean all) {
        command("kill @e[type=!player]", "clear @a", "gamemode survival @a", "difficulty peaceful");
        waitTicks(10);
        List<String> craft = List.of("central_bank_counter", "bank_counter", "atm", "company_registry", "market_stall", "shop_counter", "notice_board",
                "broker_book", "credit_register", "dovecote", "exchange", "fund_hourglass", "fund_scales", "holding_portrait", "holding_tree",
                "market_gate", "news_stand", "office_desk", "poster_board", "printing_press", "toll_gate", "trade_board", "trade_cart", "trade_signpost");
        java.util.Map<String, BlockPos> at = new java.util.HashMap<>();
        for (int i = 0; i < (all ? craft.size() : 6); i++) {
            BlockPos pos = new BlockPos(i * 9, -60, 0);
            at.put(craft.get(i), pos);
            craftAndOpen(craft.get(i), pos);
        }

        String shopName = "Pekáreň U Šimona";
        command("clear @a", "give @a minecraft:diamond 32", "give @a minecraft:emerald 32", "give @a minecraft:bread 64", "give @a minecraft:iron_ingot 64");
        useBlock(at.get("central_bank_counter"));
        quickMove(Items.DIAMOND);
        guiShot("novy_hrac", "vykup", "Prvé peniaze: výkup diamantov v pokladni CB", null, null);
        press("Predať");
        quickMove(Items.EMERALD);
        press("Predať");
        guiShot("novy_hrac", "vykup_po", "Po predaji 32 diamantov a 32 smaragdov", null, null);
        useBlock(at.get("market_stall"));
        button(MarketMenu.BUTTON_SELECT + MarketService.rules().indexOf("minecraft:iron_ingot"));
        typeMarket("64", "");
        press("Predať");
        guiShot("novy_hrac", "trh", "Predaj železa mestu na trhovisku", null, null);
        useBlock(at.get("bank_counter"));
        press("Vydať kartu");
        guiShot("novy_hrac", "karta", "Platobná karta z prepážky", null, null);
        useBlock(at.get("atm"));
        press("100 €");
        press("Vybrať 100");
        guiShot("novy_hrac", "bankomat", "Výber hotovosti v bankomate", null, null);
        useBlock(at.get("shop_counter"));
        waitTicks(10);
        guiShot("novy_hrac", "otvorenie", "Prázdny pult: 26 podnikov", null, null);
        foundHere(sk.realms.economy.core.company.CompanyType.BAKERY, shopName);
        guiShot("novy_hrac", "podnik", "Otvorený podnik", null, null);
        com(s -> ((sk.realms.economy.client.ShopScreen) s).open(sk.realms.economy.client.ShopScreen.Side.ACCOUNTANT));
        press("Najať za");
        guiShot("novy_hrac", "uctovnik_najaty", "Účtovník najatý", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> {
            long d = EconomyService.day(srv);
            for (int i = 1; i <= 7; i++) EconomyService.advance(srv, d + i);
        });
        waitTicks(20);
        shot("gui/novy_hrac/uctovnik", "Upozornenia účtovníka po 7 dňoch", "gui", "realms_economy:novy_hrac", null);
        useBlock(at.get("shop_counter"));
        guiShot("novy_hrac", "predajna_tyzden", "Predajňa po 7 dňoch", null, null);
        useBlock(at.get("company_registry"));
        guiShot("novy_hrac", "firma_tyzden", "Moje firmy po 7 dňoch", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
        if (all) for (String b : List.of("exchange", "credit_register", "news_stand", "office_desk", "trade_board")) {
            useBlock(at.get(b));
            guiShot("novy_hrac", "blok_" + b, "Prvé otvorenie: " + b, null, null);
        }
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private void note(String text) {
        errors.add(text);
        RealmsEconomy.LOGGER.error("[review] {}", text);
    }

    /** Suroviny do inventára, recept z knihy receptov, výsledok zo slotu, položenie a otvorenie; všetko klientskymi akciami. */
    private void craftAndOpen(String recipe, BlockPos pos) {
        Identifier id = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, recipe);
        BlockPos table = pos.offset(3, 0, 2);
        command("clear @a", "tp @a " + (pos.getX() + 2.5) + " -60 4.5 180 40", "setblock " + table.getX() + " -60 " + table.getZ() + " minecraft:crafting_table");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id);
            for (var ing : srv.getRecipeManager().byKey(key).orElseThrow().value().placementInfo().ingredients()) {
                p.getInventory().add(new ItemStack(ing.items().findFirst().orElseThrow()));
            }
        });
        waitTicks(5);
        client("ponk", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(table), Direction.UP, table, false)));
        waitTicks(10);
        client("recept " + recipe, mc -> {
            if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen)) {
                note(recipe + ": ponk sa neotvoril");
                return;
            }
            var ctx = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(mc.level);
            mc.player.getRecipeBook().getCollections().stream().flatMap(c -> c.getRecipes().stream())
                    .filter(r -> r.resultItems(ctx).stream().anyMatch(i -> BuiltInRegistries.ITEM.getKey(i.getItem()).equals(id))).findFirst()
                    .ifPresentOrElse(r -> mc.gameMode.handlePlaceRecipe(mc.player.containerMenu.containerId, r.id(), false), () -> note(recipe + ": nie je v knihe receptov"));
        });
        waitTicks(8);
        client("vybrať výsledok", mc -> {
            if (mc.player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu)
                mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 0, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player);
        });
        waitTicks(5);
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(3);
        client("položiť " + recipe, mc -> {
            int slot = mc.player.getInventory().findSlotMatchingItem(new ItemStack(BuiltInRegistries.ITEM.getValue(id)));
            if (slot < 0) note(recipe + ": nevyrobilo sa");
            else if (slot > 8) note(recipe + ": výsledok je mimo lišty (" + slot + ")");
            else mc.player.getInventory().setSelectedSlot(slot);
        });
        waitTicks(4);
        BlockPos ground = pos.below();
        client("klik " + recipe, mc -> {
            if (BuiltInRegistries.BLOCK.containsKey(id)) {
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
            } else {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            }
        });
        waitTicks(10);
        if (BuiltInRegistries.BLOCK.containsKey(id)) {
            client("kontrola " + recipe, mc -> {
                if (!BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).equals(id)) note(recipe + ": blok sa nepoložil");
            });
            useBlock(pos);
        }
        client("obrazovka " + recipe, mc -> {
            RealmsEconomy.LOGGER.info("[review] {} otvára {}", recipe, mc.screen == null ? "nič" : mc.screen.getClass().getSimpleName());
            // Tieto namiesto obrazovky odpovedia správou nad lištou; holubník, tabuľa a zápisník obrazovku nemajú.
            if (mc.screen == null && !List.of("dovecote", "poster_board", "survey_notebook").contains(recipe)) note(recipe + ": neotvorila sa obrazovka");
        });
        client("zavrieť", mc -> {
            if (mc.screen != null) mc.player.closeContainer();
        });
        waitTicks(3);
    }

    private void useBlock(BlockPos pos) {
        client("zavrieť", mc -> {
            if (mc.screen != null) mc.player.closeContainer();
            mc.setScreen(null);
        });
        command("tp @a " + (pos.getX() + 0.5) + " -60 " + (pos.getZ() + 2.8) + " 180 35");
        waitTicks(12);
        client("otvoriť", mc -> {
            BlockPos hit = pos;
            for (int dx : new int[] {0, 1, -1, 2, -2, 3}) {
                if (!mc.level.getBlockState(pos.offset(dx, 0, 0)).isAir()) {
                    hit = pos.offset(dx, 0, 0);
                    break;
                }
            }
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(hit), Direction.SOUTH, hit, false));
        });
        waitTicks(15);
    }

    private void quickMove(net.minecraft.world.item.Item item) {
        client("shift-klik " + item, mc -> {
            var menu = mc.player.containerMenu;
            for (var slot : menu.slots) {
                if (slot.container == mc.player.getInventory() && slot.getItem().is(item)) {
                    mc.gameMode.handleContainerInput(menu.containerId, slot.index, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player);
                    return;
                }
            }
            note("shift-klik: predmet " + item + " nie je v inventári");
        });
        waitTicks(8);
    }

    /** Klikne myšou na prvé viditeľné aktívne tlačidlo, ktorého text obsahuje {@code text}. */
    private void press(String text) {
        client("tlačidlo " + text, mc -> {
            StringBuilder seen = new StringBuilder();
            if (mc.screen != null) {
                for (var child : mc.screen.children()) {
                    if (!(child instanceof net.minecraft.client.gui.components.Button w) || !w.visible) continue;
                    String label = w.getMessage().getString();
                    if (w.active && label.toLowerCase(java.util.Locale.ROOT).contains(text.toLowerCase(java.util.Locale.ROOT))) {
                        var e = new net.minecraft.client.input.MouseButtonEvent(w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0,
                                new net.minecraft.client.input.MouseButtonInfo(0, 0));
                        mc.screen.mouseClicked(e, false);
                        mc.screen.mouseReleased(e);
                        return;
                    }
                    seen.append(label).append(w.active ? "; " : " (neaktívne); ");
                }
            }
            note("tlačidlo „" + text + "“ chýba, obrazovka " + (mc.screen == null ? "žiadna" : mc.screen.getClass().getSimpleName()) + ": " + seen);
        });
        waitTicks(10);
    }

    /** Otvorí podnik odkiaľkoľvek; okno sa po otvorení zavrie. */
    private void openBusiness(sk.realms.economy.core.company.CompanyType type, String name) {
        client("výber podniku", mc -> sk.realms.economy.client.HubScreen.send(sk.realms.economy.world.HubService.Target.OPEN, ""));
        until("výber podniku", mc -> mc.screen instanceof sk.realms.economy.client.OpenScreen s && s.getMenu().view() != null);
        foundHere(type, name);
    }

    /** V otvorenom výbere zvolí podnik, napíše meno a otvorí ho. */
    private void foundHere(sk.realms.economy.core.company.CompanyType type, String name) {
        client("nový podnik", mc -> {
            if (!(mc.screen instanceof sk.realms.economy.client.OpenScreen s)) throw new IllegalStateException("Výber podniku nie je otvorený: " + mc.screen);
            s.choose(type);
            s.call(name);
            s.found();
        });
        waitTicks(20);
    }

    private void companyClient(Consumer<sk.realms.economy.client.CompanyScreen> action) {
        client("register firiem", mc -> {
            if (mc.screen instanceof sk.realms.economy.client.CompanyScreen s) action.accept(s);
        });
        waitTicks(8);
    }

    /** Emisie dlhopisov (docs/economy/41): dva herné roky mesta s investičnou spoločnosťou hráča. */
    private void emissionScript(boolean funds) {
        BlockPos pos = new BlockPos(0, -60, 0);
        command("fill -3 -60 -3 20 -56 3 minecraft:air");
        server(srv -> {
            sk.realms.economy.content.ExchangeBlock.placeAt(srv.overworld(), sk.realms.economy.content.ExchangeContent.EXCHANGE.get(), pos, Direction.SOUTH);
            EconomyState state = EconomyService.state(srv);
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 300_000)), "review", null, 0, 0);
            review(state, p, "Zvolen Invest", sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY, sk.realms.economy.core.company.LegalForm.LLC, 60_000);
            String invest = sk.realms.economy.world.CompanyService.companiesOf(p).getFirst().id();
            for (int t = 0; t < 5; t++) sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 7, invest, "", t, 0));
            sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 2, invest + "_bond", "", 0, 5_000));
            sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 22, invest, "", 0, 0));
            long start = Math.max(state.lastProcessedDay(), sk.realms.economy.world.CapitalService.state(srv).lastDay);
            long d = start + 120;
            for (long x = start + 1; x <= d; x++) {
                EconomyService.advance(srv, x);
                if (x == start + 60) sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 24, invest, "", 3, 0));
            }
            // Snímka „Dlhopisy v meste“ potrebuje deň, keď je časť emisie voľná (ponuka trvá 7 dní).
            var bonds = sk.realms.economy.world.CapitalService.state(srv).bonds.bonds;
            while (d < start + 200) {
                long day = d;
                if (bonds.stream().anyMatch(b -> b.free(day) >= sk.realms.economy.capital.BondBook.STEP)) break;
                EconomyService.advance(srv, ++d);
            }
        });
        if (funds) {
            fundsScript();
            return;
        }
        open(pos, "burzu", sk.realms.economy.client.ExchangeScreen.class);
        tab(4);
        exchange(s -> {
            s.selectManaged(sk.realms.economy.client.ExchangeScreen.MANAGE_DESK);
            s.type("2,5");
        });
        guiShot("exchange", "desk", "Emisie dlhopisov: provízia, prijaté známky, dobré meno a zariadené emisie", null, "Majiteľ investičnej spoločnosti klikne „Moje fondy“ a „Emisie dlhopisov“");
        client("známka", mc -> exchangeRequest(mc, 21, ((sk.realms.economy.client.ExchangeScreen) mc.screen).getMenu().view().desks.getFirst().company(), "", 0, 1));
        waitTicks(12);
        guiShot("exchange", "desk_saved", "Po zmene najhoršej známky: správa o výsledku", null, "Majiteľ klikne na známku B");
        exchange(s -> s.selectManaged(sk.realms.economy.client.ExchangeScreen.MANAGE_BRANCH));
        guiShot("exchange", "branches", "Pobočky v cudzích mestách a voľné peniaze spoločnosti", null, "Majiteľ klikne „Pobočky a peniaze“");
        tab(1);
        exchange(s -> s.selectFund("city_bond"));
        guiShot("exchange", "fund_lent", "Dlhopisový fond: koľko % má požičané firmám a mestu", null, "Hráč klikne „Fondy“ a dlhopisový fond");
        exchange(s -> s.showBonds(true));
        guiShot("exchange", "bonds_market", "Dlhopisy v meste: časť emisie si môže kúpiť hocikto", null, "Hráč klikne „Dlhopisy“");
        client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Fáza 2, míľnik 1: blok Burza, 36 dní mesta, akcie, fondy, portfólio, vstup firmy na burzu, vlastné fondy, zmena formy. */
    /** Appka centrálnej banky (docs/economy/60): predaj diamantov, bankovky a schránka bez budovy. */
    private void empireScript() {
        command("time set 1000");
        days(3);
        waitTicks(60);
        List<sk.realms.economy.core.company.CompanyType> types = List.of(sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.CompanyType.RESTAURANT,
                sk.realms.economy.core.company.CompanyType.HOTEL, sk.realms.economy.core.company.CompanyType.BANK, sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY,
                sk.realms.economy.core.company.CompanyType.CLINIC);
        List<String> names = List.of("Zlatá kôrka", "U Starej brány", "Zlatý kľúč", "Zlatý dukát", "Horizont", "Biely plášť");
        openEmpire();
        guiShot("imperium", "prazdne", "Impérium bez podniku", null, null);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.GuideTrack.hide(p, true);
            EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 400_000, "", "", 0, 0);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            var s = commerce(srv);
            for (int i = 0; i < types.size(); i++) {
                var r = sk.realms.economy.world.CompanyService.open(p, names.get(i), types.get(i), true, "imperium" + i);
                if (r == null || !r.ok()) throw new IllegalStateException("Podnik " + names.get(i) + ": " + (r == null ? "zákaz" : r.refusal()));
                String id = r.company().id();
                if (!sk.realms.economy.commerce.ShopBook.sectors(types.get(i)).isEmpty()) {
                    s.shops.open(c, id, "minecraft:overworld|" + (200 + i * 20) + "|-60|0");
                    s.shops.stockUp(c, sk.realms.economy.config.CommerceConfig.rules(), s.shops.shops.get(id), s.live);
                }
                if (i != 2) s.directors.hire(id, sk.realms.economy.people.Calendar.at(i % 2 == 0, i * 13 + 5), sk.realms.economy.commerce.DirectorBook.Goal.values()[i % 3], c.day());
            }
        });
        for (int k = 0; k < 3; k++) {
            days(7);
            waitTicks(80);
            server(srv -> {
                var s = commerce(srv);
                var c = sk.realms.economy.world.FinanceService.ctx(srv);
                for (var co : sk.realms.economy.world.CompanyService.companiesOf(srv.getPlayerList().getPlayers().getFirst())) {
                    var shop = s.shops.shops.get(co.id());
                    RealmsEconomy.LOGGER.info("[review] imperium deň {} {} týždeň {} € ľudia {} dni {}", c.day(), co.name(), sk.realms.economy.commerce.DirectorBook.week(c, s, co.id()),
                            sk.realms.economy.commerce.ShopBook.workers(c.companies(), co.id()), shop == null ? "" : shop.profits);
                }
            });
        }
        openEmpire();
        waitTicks(40);
        guiShot("imperium", "okno", "Impérium: šesť podnikov po troch týždňoch", null, "Hráč klikne v menu „Impérium“");
        for (int i = 0; i < 4; i++) {
            int n = i;
            client("výber", mc -> ((sk.realms.economy.client.EmpireScreen) mc.screen).choose(n));
            waitTicks(4);
            guiShot("imperium", "vyber" + i, "Zvolený podnik " + (i + 1), null, null);
        }
        client("cieľ", mc -> ((sk.realms.economy.client.EmpireScreen) mc.screen).direct(3));
        waitTicks(10);
        guiShot("imperium", "ciel", "Nový cieľ riaditeľa", null, "Hráč klikne „Zničiť súpera“");
        client("zavrieť", mc -> mc.player.closeContainer());
        hubOpen();
        hub(x -> x.open("firms"));
        guiShot("imperium", "menu", "Menu: impérium medzi podnikmi", null, null);
    }

    /** Majetok: prázdny, potom štyri podniky, akcie, fond, tovar a úver po štyroch týždňoch. */
    private void wealthScript() {
        command("time set 1000");
        days(3);
        waitTicks(60);
        openWealth();
        guiShot("majetok", "zaciatok", "Majetok na začiatku hry", null, null);
        List<sk.realms.economy.core.company.CompanyType> types = List.of(sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.CompanyType.RESTAURANT,
                sk.realms.economy.core.company.CompanyType.HOTEL, sk.realms.economy.core.company.CompanyType.BANK, sk.realms.economy.core.company.CompanyType.CLINIC);
        List<String> names = List.of("Zlatá kôrka", "U Starej brány", "Zlatý kľúč", "Zlatý dukát", "Biely plášť");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.GuideTrack.hide(p, true);
            String account = EconomyService.account(p).id();
            EconomyService.state(srv).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK, sk.realms.economy.core.Ledger.ISSUANCE, account, 500_000, "", "", 0, 0);
            var c = sk.realms.economy.world.FinanceService.ctx(srv);
            var s = commerce(srv);
            for (int i = 0; i < types.size(); i++) {
                var r = sk.realms.economy.world.CompanyService.open(p, names.get(i), types.get(i), true, "majetok" + i);
                if (r == null || !r.ok()) throw new IllegalStateException("Podnik " + names.get(i) + ": " + (r == null ? "zákaz" : r.refusal()));
                String id = r.company().id();
                if (sk.realms.economy.commerce.ShopBook.sectors(types.get(i)).isEmpty()) continue;
                s.shops.open(c, id, "minecraft:overworld|" + (200 + i * 20) + "|-60|0");
                s.shops.stockUp(c, sk.realms.economy.config.CommerceConfig.rules(), s.shops.shops.get(id), s.live);
                s.directors.hire(id, sk.realms.economy.people.Calendar.at(i % 2 == 0, i * 13 + 5), sk.realms.economy.commerce.DirectorBook.Goal.values()[i % 3], c.day());
            }
            c.economy().market().addToWarehouse(p.getStringUUID(), "minecraft:iron_ingot", 900);
            c.economy().market().addToWarehouse(p.getStringUUID(), "minecraft:bread", 400);
        });
        for (int k = 0; k < 4; k++) {
            days(7);
            waitTicks(80);
            int week = k;
            server(srv -> {
                var c = sk.realms.economy.world.FinanceService.ctx(srv);
                String account = EconomyService.account(srv.getPlayerList().getPlayers().getFirst()).id();
                if (week == 1) {
                    c.invest().listings.values().stream().limit(3).forEach(l -> RealmsEconomy.LOGGER.info("[review] akcie {} {}", l.name, c.invest().buy(c.investCtx(), account, l.id, 60).refusal()));
                    c.invest().funds.keySet().stream().limit(2).forEach(f -> RealmsEconomy.LOGGER.info("[review] fond {} {}", f, c.invest().invest(c.investCtx(), account, f, 15_000).refusal()));
                }
            });
        }
        command("give @a realms_economy:banknote_100 12");
        openWealth();
        waitTicks(40);
        guiShot("majetok", "okno", "Majetok po piatich týždňoch", null, "Hráč klikne na peniaze vpravo hore");
        for (int i = 0; i < 6; i++) {
            int n = i;
            client("zložka", mc -> ((sk.realms.economy.client.WealthScreen) mc.screen).part(n));
            waitTicks(4);
            guiShot("majetok", "zlozka" + i, "Zložka majetku " + (i + 1), null, null);
        }
        for (int i = 0; i < 5; i++) {
            int n = i;
            client("firma", mc -> ((sk.realms.economy.client.WealthScreen) mc.screen).choose(n));
            waitTicks(4);
            guiShot("majetok", "firma" + i, "Ako vznikla cena firmy " + (i + 1), null, "Hráč klikne na firmu");
        }
        client("zavrieť", mc -> mc.player.closeContainer());
        hubOpen();
        hub(x -> x.open("money"));
        guiShot("majetok", "menu", "Menu: majetok medzi peniazmi", null, null);
    }

    private void openWealth() {
        server(srv -> sk.realms.economy.menu.CommerceMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.CommerceMenu.Kind.WEALTH));
        until("majetok", mc -> mc.screen instanceof sk.realms.economy.client.WealthScreen s && s.getMenu().view() != null);
        waitTicks(25);
    }

    private void openEmpire() {
        server(srv -> sk.realms.economy.menu.CommerceMenu.open(srv.getPlayerList().getPlayers().getFirst(), sk.realms.economy.menu.CommerceMenu.Kind.EMPIRE));
        until("impérium", mc -> mc.screen instanceof sk.realms.economy.client.EmpireScreen s && s.getMenu().view() != null);
        waitTicks(15);
    }

    private void centralScript() {
        command("clear @a", "give @a minecraft:diamond 20", "give @a minecraft:emerald 5");
        long[] had = {0};
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            had[0] = EconomyService.account(p).balance();
            sk.realms.economy.world.CentralBankService.app(p, "");
        });
        until("appka CB", mc -> mc.screen instanceof sk.realms.economy.client.CentralScreen);
        waitTicks(25);
        guiShot("central", "app", "Appka centrálnej banky", null, "Hráč klikne v hlavnom menu „Centrálna banka“");
        client("predaj 1", mc -> sk.realms.economy.client.CentralScreen.send("sell|minecraft:diamond|3"));
        waitTicks(15);
        guiShot("central", "predane", "Po predaji troch diamantov", null, "Hráč klikne „1 ks“");
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            int left = p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND);
            if (left != 17 || EconomyService.account(p).balance() <= had[0]) throw new IllegalStateException("Predaj v appke: ostalo " + left + " diamantov");
            // Drahé peniaze: guvernér zdvihol sadzbu.
            EconomyService.state(srv).centralBank().setBaseRate(600);
            sk.realms.economy.world.CentralBankService.app(p, "");
        });
        waitTicks(25);
        guiShot("central", "drahe", "Drahé peniaze", null, "Guvernér zdvihol sadzbu");
        client("schránka", mc -> sk.realms.economy.client.CentralScreen.send("box"));
        until("schránka", mc -> mc.screen instanceof sk.realms.economy.client.DepositBoxScreen);
        waitTicks(10);
        guiShot("central", "trezor", "Schránka z appky", null, "Hráč klikne „Trezor“");
        client("zavrieť", mc -> mc.player.closeContainer());
    }

    /** Fondy na jednom okne (docs/economy/60): zloženie, poplatky, pridanie firmy, správa z burzy a veľké fondy. */
    private void fundsScript() {
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            String invest = sk.realms.economy.world.CompanyService.companiesOf(p).getFirst().id();
            var market = sk.realms.economy.world.InvestService.market(srv);
            var f = market.fund(invest + "_equity");
            f.parts.clear();
            int[] share = {35, 20, 15};
            var firms = market.listings.values().stream().filter(l -> !l.halted)
                    .sorted(java.util.Comparator.comparingLong(l -> -Math.abs(l.changeBps()))).limit(3).toList();
            for (int i = 0; i < firms.size(); i++) f.part(firms.get(i).id, share[i]);
            f.part(sk.realms.economy.invest.Fund.WORLD, 15);
            sk.realms.economy.menu.ExchangeMenu.openDesk(p, invest);
        });
        waitTicks(30);
        funds(s -> { });
        guiShot("funds", "akciovy", "Fondy na jednom okne: akciový fond", null, "Majiteľ klikne na stôl alebo „Fondy“");
        funds(s -> s.write(sk.realms.economy.invest.Fund.WORLD, 25));
        funds(s -> s.write("#1", 250));
        waitTicks(30);
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var f = sk.realms.economy.world.InvestService.market(srv).fund(sk.realms.economy.world.CompanyService.companiesOf(p).getFirst().id() + "_equity");
            if (f.part(sk.realms.economy.invest.Fund.WORLD) != 25 || f.manageBps != 250) throw new IllegalStateException("Fond sa nenastavil: " + f.parts + ", správa " + f.manageBps);
        });
        guiShot("funds", "zmena", "Po zmene podielu a poplatku", null, "Majiteľ prepíše číslo");
        funds(s -> s.add(true));
        guiShot("funds", "pridat", "Čo sa dá do fondu pridať", null, "Majiteľ klikne „Pridať“");
        funds(s -> s.choose(1));
        guiShot("funds", "dlhopisovy", "Dlhopisový fond", null, "Majiteľ klikne na dlhopisový fond");
        String[] big = {"kup_a_oprav", "obchod", "cesty"};
        for (int i = 0; i < 3; i++) {
            int at = 5 + i;
            funds(s -> s.choose(at));
            guiShot("funds", big[i], "Veľký fond: tri kroky", null, "Majiteľ klikne na veľký fond");
        }
        server(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            sk.realms.economy.world.HubService.open(p, sk.realms.economy.world.HubService.Target.EQUITY.ordinal(), sk.realms.economy.world.CompanyService.companiesOf(p).getFirst().id());
        });
        waitTicks(20);
        guiShot("funds", "kup_a_oprav_okno", "Fond na kúpu firiem: otvorenie", null, "Majiteľ klikne „Poď na to“");
    }

    private void funds(Consumer<sk.realms.economy.client.FundDeskScreen> action) {
        client("fondy", mc -> {
            if (!(mc.screen instanceof sk.realms.economy.client.FundDeskScreen s)) throw new IllegalStateException("Okno fondov nie je otvorené: " + mc.screen);
            action.accept(s);
        });
        waitTicks(12);
    }

    private void exchangeScript() {
        BlockPos pos = new BlockPos(0, -60, 0);
        BlockPos registry = new BlockPos(8, -60, 0);
        BlockPos board = new BlockPos(16, -60, 0);
        Identifier id = sk.realms.economy.content.ExchangeContent.EXCHANGE.getId();
        command("fill -3 -60 -3 20 -56 3 minecraft:air");
        server(srv -> {
            sk.realms.economy.content.ExchangeBlock.placeAt(srv.overworld(), sk.realms.economy.content.ExchangeContent.EXCHANGE.get(), pos, Direction.SOUTH);
            sk.realms.economy.content.CompanyRegistryBlock.placeAt(srv.overworld(), registry, Direction.SOUTH);
            sk.realms.economy.content.NoticeBoardBlock.placeAt(srv.overworld(), EconomyContent.NOTICE_BOARD.get(), board, Direction.SOUTH);
        });
        server(srv -> {
            EconomyState state = EconomyService.state(srv);
            ServerPlayer p = srv.getPlayerList().getPlayers().getFirst();
            var acc = EconomyService.account(p);
            long day = EconomyService.day(srv);
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, acc.id(), 900_000)), "review", null, day, 0);
            review(state, p, "Tehelňa Šimon", sk.realms.economy.core.company.CompanyType.CONSTRUCTION, sk.realms.economy.core.company.LegalForm.JOINT_STOCK, 200_000);
            review(state, p, "Zvolen Invest", sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY, sk.realms.economy.core.company.LegalForm.JOINT_STOCK, 50_000);
            review(state, p, "Pekáreň U Šimona", sk.realms.economy.core.company.CompanyType.BAKERY, sk.realms.economy.core.company.LegalForm.SOLE_TRADER, 2_000);
            for (var c : sk.realms.economy.world.CompanyService.companiesOf(p)) {
                if (c.type() == sk.realms.economy.core.company.CompanyType.CONSTRUCTION) state.companies().book(c.id()).profits.addAll(List.of(2_100L, 2_600L, -300L, 3_200L));
            }
            var city = sk.realms.economy.world.PlayerBankService.wire(srv);
            var market = sk.realms.economy.world.InvestService.market(srv);
            market.seed = 20261222;
            var rules = sk.realms.economy.config.NpcConfig.rules();
            long start = city.lastProcessedDay();
            String invest = sk.realms.economy.world.CompanyService.companiesOf(p).stream()
                    .filter(c -> c.type() == sk.realms.economy.core.company.CompanyType.INVESTMENT_COMPANY).findFirst().orElseThrow().id();
            for (var type : List.of(sk.realms.economy.invest.FundType.MONEY, sk.realms.economy.invest.FundType.MIXED, sk.realms.economy.invest.FundType.EQUITY)) {
                sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 7, invest, "", type.ordinal(), 0));
            }
            for (long d = start + 1; d <= start + 39; d++) {
                sk.realms.economy.world.PlayerBankService.wire(state, city, rules, d);
                city.onNewDay(state.ledger(), state.events(), state.centralBank(), rules, d);
                sk.realms.economy.world.InvestService.advance(market, state, city, d);
                if (d == start + 20) {
                    for (var r : List.of(new sk.realms.economy.net.ExchangeRequest(0, 0, "kovacsky_cech", "", 0, 60),
                            new sk.realms.economy.net.ExchangeRequest(0, 0, "modra_nit", "", 0, 40),
                            new sk.realms.economy.net.ExchangeRequest(0, 2, "city_bond", "", 0, 5_000),
                            new sk.realms.economy.net.ExchangeRequest(0, 2, "city_equity", "", 0, 3_000))) {
                        sk.realms.economy.world.InvestService.handle(p, r);
                    }
                    sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 10, invest, "", 0, 0), true);
                }
                if (d == start + 37) sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 0, "zlaty_klas", "", 0, 30), true);
                if (d == start + 38) sk.realms.economy.world.InvestService.handle(p, new sk.realms.economy.net.ExchangeRequest(0, 1, "kovacsky_cech", "", 0, 20), true);
            }
            refreshBoard(srv, pos);
        });
        client("skryť HUD", mc -> mc.options.hideGui = true);
        waitTicks(10);
        view(id, "south", "Kurzová tabuľa – bežný deň: ceny, denná zmena a vývoj celej burzy", 0.5, 4.6, 180, 0);
        view(id, "top", "Kurzová tabuľa – šikmo: polica makléra, lampáše, rám", 0.5 + 2.6, 0.5 + 3.4, 145, 8);
        view(id, "north", "Kurzová tabuľa – zozadu", 0.5, -3.6, 0, 0);
        server(srv -> {
            EconomyState state = EconomyService.state(srv);
            var city = sk.realms.economy.world.PlayerBankService.wire(srv);
            var market = sk.realms.economy.world.InvestService.market(srv);
            var rules = sk.realms.economy.config.NpcConfig.rules();
            long d = market.lastDay + 1;
            sk.realms.economy.world.PlayerBankService.wire(state, city, rules, d);
            city.onNewDay(state.ledger(), state.events(), state.centralBank(), rules, d);
            sk.realms.economy.world.InvestService.advance(market, state, city, d);
            refreshBoard(srv, pos);
        });
        view(id, "east", "Kurzová tabuľa – prvý deň krízy", 0.5, 4.6, 180, 0);
        client("zobraziť HUD", mc -> mc.options.hideGui = false);
        open(pos, "burzu", sk.realms.economy.client.ExchangeScreen.class);
        guiShot("exchange", "stocks", "Akcie: firmy na burze, cena, zmena za deň, graf a výkaz", null, "Hráč klikne na blok Burza");
        exchange(s -> {
            s.selectStock("modra_nit");
            s.type("50");
        });
        guiShot("exchange", "stock_order", "Vybraná firma a napísaný počet akcií: cena nákupu aj predaja je na tlačidlách", null, "Hráč klikne na firmu a na „50“");
        client("kúpiť", mc -> exchangeRequest(mc, 0, "modra_nit", "", 0, 50));
        waitTicks(15);
        guiShot("exchange", "stock_bought", "Po kúpe: správa o výsledku a nový počet akcií", null, "Hráč stlačí „Kúpiť …“");
        tab(1);
        exchange(s -> {
            s.selectFund("city_bond");
            s.type("1000");
        });
        guiShot("exchange", "funds", "Fondy: päť fondov, riziko 1–7, poplatky, vývoj hodnoty", null, "Hráč klikne „Fondy“ a napíše sumu");
        tab(2);
        guiShot("exchange", "portfolio", "Portfólio: hodnota, zisk alebo strata a kde sú peniaze", null, "Hráč klikne „Portfólio“");
        tab(3);
        exchange(s -> s.type("25"));
        guiShot("exchange", "firm_conditions", "Moja firma: podmienky vstupu na burzu a koľko hráč dostane za 25 % firmy", null, "Hráč klikne „Moja firma“ a napíše 25 %");
        exchange(sk.realms.economy.client.ExchangeScreen::goPublic);
        guiShot("exchange", "firm_confirm", "Potvrdenie vstupu na burzu s poplatkom", null, "Hráč stlačí „Vstúpiť na burzu“");
        exchange(sk.realms.economy.client.ExchangeScreen::goPublic);
        waitTicks(12);
        server(srv -> {
            String me = sk.realms.economy.core.Ledger.playerAccountId(srv.getPlayerList().getPlayers().getFirst().getUUID());
            var mine = sk.realms.economy.world.InvestService.market(srv).listings.values().stream().filter(l -> !l.npc).findFirst().orElseThrow(() -> new IllegalStateException("Firma hráča nie je na burze"));
            long kept = mine.holders.getOrDefault(me, 0L);
            RealmsEconomy.LOGGER.info("[review] burza: firma {}, hráčovi ostalo {} z {} akcií", mine.name, kept, sk.realms.economy.invest.Listing.SHARES);
            if (kept != 750) throw new IllegalStateException("Vstup 25 % firmy: hráčovi ostalo " + kept + " akcií, čakalo sa 750");
        });
        exchange(s -> s.type("1500"));
        guiShot("exchange", "firm_listed", "Firma na burze: cena celej firmy, môj podiel, dividenda", null, "Hráč potvrdí vstup");
        tab(4);
        exchange(s -> s.selectManaged(5));
        guiShot("exchange", "manage_broker", "Maklérske pokyny: poplatok a koľko klientov cez spoločnosť obchoduje", null, "Majiteľ klikne „Maklérske pokyny“");
        client("zavrieť", mc -> mc.setScreen(null));
        command("gamemode survival @a", "clear @a", "give @a " + sk.realms.economy.content.ExchangeContent.BROKER_BOOK.getId() + " 1");
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        waitTicks(10);
        client("otvoriť knihu", mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
        until("maklérska kniha", mc -> mc.screen instanceof sk.realms.economy.client.ExchangeScreen s && s.getMenu().view() != null);
        waitTicks(10);
        exchange(s -> {
            s.selectStock("modra_nit");
            s.type("20");
        });
        guiShot("broker_book", "order", "Maklérska kniha: pokyn na nákup, vykoná sa zajtra za novú cenu", null, "Hráč klikne s knihou v ruke");
        client("pokyn", mc -> exchangeRequest(mc, 0, "modra_nit", "", 0, 20));
        waitTicks(12);
        tab(3);
        guiShot("broker_book", "broker", "Výber makléra a moje pokyny: čakajúce aj vybavené", null, "Hráč klikne „Maklér“");
        client("zavrieť", mc -> mc.setScreen(null));

        open(board, "nástenku", BoardScreen.class);
        tab(2);
        guiShot("notice_board", "exchange", "Nástenka, záložka Burza: náznaky, krízy, vstupy a dividendy", null, "Hráč klikne „Burza“ na nástenke");
        client("zavrieť", mc -> mc.setScreen(null));
        server(srv -> srv.getPlayerList().getPlayers().forEach(ServerPlayer::closeContainer));
        command("clear @a", "gamemode survival @a", "give @a " + id + " 1", "give @a " + sk.realms.economy.content.ExchangeContent.BROKER_BOOK.getId() + " 1");
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Kurzová tabuľa a maklérska kniha v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private static void review(EconomyState state, ServerPlayer p, String name, sk.realms.economy.core.company.CompanyType type,
                               sk.realms.economy.core.company.LegalForm form, long capital) {
        var r = state.companies().found(new sk.realms.economy.core.company.FoundingRequest(name, type, form, sk.realms.economy.core.company.OwnerKind.PLAYER,
                p.getUUID().toString(), EconomyService.account(p).id(), capital, "city", "city", "review-" + name), 0, 0);
        // Ceny podnikov rastú s mestom: ukážkový svet si imanie zdvihne, kým pravidlá neprejdú.
        for (int i = 0; i < 6 && !r.ok() && r.refusal() == sk.realms.economy.core.company.CompanyRefusal.CAPITAL_TOO_LOW; i++) {
            capital *= 2;
            state.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), capital)), "review", null, 0, 0);
            r = state.companies().found(new sk.realms.economy.core.company.FoundingRequest(name, type, form, sk.realms.economy.core.company.OwnerKind.PLAYER,
                    p.getUUID().toString(), EconomyService.account(p).id(), capital, "city", "city", "review-" + name + i), 0, 0);
        }
        if (!r.ok()) throw new IllegalStateException(name + ": " + r.refusal());
    }

    private static void refreshBoard(net.minecraft.server.MinecraftServer srv, BlockPos pos) {
        BlockPos center = sk.realms.economy.content.ExchangeBlock.partPos(pos, Direction.SOUTH, sk.realms.economy.content.ExchangeBlock.CENTER);
        if (srv.overworld().getBlockEntity(center) instanceof sk.realms.economy.content.ExchangeBlockEntity board) board.refresh(srv.overworld());
    }

    private void exchange(Consumer<sk.realms.economy.client.ExchangeScreen> action) {
        client("burza", mc -> {
            if (mc.screen instanceof sk.realms.economy.client.ExchangeScreen s) action.accept(s);
        });
        waitTicks(8);
    }

    private static void exchangeRequest(Minecraft mc, int action, String id, String target, int a, long amount) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new sk.realms.economy.net.ExchangeRequest(mc.player.containerMenu.containerId, action, id, target, a, amount));
    }

    private void bankScript() {
        BlockPos counter = new BlockPos(0, -60, 0);
        BlockPos atm = new BlockPos(4, -60, 0);
        BlockPos terminal = new BlockPos(8, -60, 0);
        BlockPos shop = new BlockPos(12, -60, 0);
        command("fill -2 -60 -3 14 -56 3 minecraft:air",
                "setblock 0 -60 0 " + EconomyContent.BANK_COUNTER.getId() + "[facing=south]",
                "setblock 4 -60 0 " + EconomyContent.ATM.getId() + "[facing=south]",
                "setblock 4 -59 0 " + EconomyContent.ATM.getId() + "[facing=south,half=upper]");
        // Ďalší príjem z výkupu CB (smaragdy), aby sa dal ukázať ohlásený výber nad 1 000 €
        server(srv -> EconomyService.sell(srv.getPlayerList().getPlayers().getFirst(), new ItemStack(Items.EMERALD, 32)));

        open(atm, "bankomat", BankScreen.class);
        guiShot("atm", "no_card", "Bankomat bez karty – výber nie je možný", null, "Hráč otvorí bankomat bez karty");
        client("zavrieť", mc -> mc.setScreen(null));

        open(counter, "prepážka", BankScreen.class);
        guiShot("bank_counter", "start", "Prepážka – služby banky (karta, terminál, veľký výber), hotovosť je v bankomate", null, null);
        button(BankMenu.BUTTON_COLOR + 1);
        guiShot("bank_counter", "color_selected", "Výber farby karty (modrá)", 5, null);
        button(BankMenu.BUTTON_CARD);
        guiShot("bank_counter", "card_issued", "Vydaná modrá karta (poplatok)", 10, null);
        button(BankMenu.BUTTON_COLOR + 2);
        guiShot("bank_counter", "card_recolored", "Karta prefarbená na bordovú (zadarmo)", 8, null);
        button(BankMenu.BUTTON_COLOR + 4);
        guiShot("bank_counter", "credit_offer", "Zlatá karta je kreditná: rámec, úrok a poplatok", 8, null);
        button(BankMenu.BUTTON_CARD);
        typeAmount("400");
        client("čerpať", mc -> { if (mc.screen instanceof BankScreen b) b.credit(AmountRequest.CREDIT_DRAW); });
        waitTicks(8);
        guiShot("bank_counter", "credit_drawn", "Zlatá karta: čerpaných 400 € z rámca, dlh a splátka", null, null);
        button(BankMenu.BUTTON_COLOR + 5);
        guiShot("bank_counter", "credit_platinum", "Platinová karta: banka ju dá až so známkou A alebo B", 8, null);
        button(BankMenu.BUTTON_COLOR + 4);
        tab(BankScreen.TAB_TERMINAL);
        guiShot("bank_counter", "terminal_tab", "Záložka Terminál – čo terminál robí a koľko stojí", null, "Hráč klikne na záložku Terminál");
        button(BankMenu.BUTTON_TERMINAL);
        guiShot("bank_counter", "terminal_issued", "Vydaný platobný terminál (poplatok)", 4, null);
        tab(BankScreen.TAB_LARGE);
        typeAmount("1200");
        guiShot("bank_counter", "order_typing", "Veľký výber: hráč píše 1 200 €", null, "Hráč napíše 1200");
        submit(AmountRequest.ORDER);
        guiShot("bank_counter", "order_placed", "Ohlásený výber 1 200 € – suma zablokovaná, hotovosť zajtra", null, "Hráč stlačí „Ohlásiť“");
        button(BankMenu.BUTTON_COLLECT);
        guiShot("bank_counter", "order_not_ready", "Vyzdvihnutie v ten istý deň (tlačidlo neaktívne)", null, "Hráč skúsi vyzdvihnúť hneď");
        button(BankMenu.BUTTON_CANCEL);
        guiShot("bank_counter", "order_cancelled", "Zrušený ohlásený výber – peniaze späť na účte", null, "Hráč stlačí „Zrušiť“");
        tab(BankScreen.TAB_TERMS);
        guiShot("bank_counter", "terms", "Záložka Podmienky – limity a poplatky banky", null, "Hráč klikne na záložku Podmienky");
        client("zavrieť", mc -> mc.setScreen(null));

        open(atm, "bankomat", BankScreen.class);
        guiShot("atm", "card_ok", "Bankomat s platnou kartou – denný limit", null, "Hráč má kartu v inventári");
        button(4);
        guiShot("atm", "withdrawn", "Výber 100 €", null, "Hráč vyberie 100 €");
        typeAmount("37");
        guiShot("atm", "typed", "Napísaná suma 37 € v políčku", null, "Hráč napíše 37");
        submit(AmountRequest.WITHDRAW);
        guiShot("atm", "typed_withdrawn", "Výber napísanej sumy 37 €", null, "Hráč stlačí „Vybrať“");
        tab(BankScreen.TAB_DEPOSIT);
        typeAmount("25");
        submit(AmountRequest.DEPOSIT);
        guiShot("atm", "typed_deposited", "Vklad napísanej sumy 25 € z bankoviek v inventári (s vydaním drobných)", null, "Hráč napíše 25 a stlačí „Vložiť“");
        input(() -> new ItemStack(EconomyContent.BANKNOTE_10.get(), 5));
        guiShot("atm", "deposit_preview", "5 bankoviek po 10 € v slote – náhľad vkladu", null, "Hráč vloží 5 bankoviek po 10 €");
        button(BankMenu.BUTTON_DEPOSIT);
        guiShot("atm", "deposited", "Po stlačení „Vložiť hotovosť“", 5, null);
        input(() -> new ItemStack(EconomyContent.BANKNOTE_100.get(), 30));
        guiShot("atm", "counterfeit_preview", "30 bankoviek po 100 €, ktoré CB nevydala (napr. /give)", null, "Hráč vloží bankovky získané mimo hry");
        button(BankMenu.BUTTON_DEPOSIT);
        guiShot("atm", "counterfeit", "Odmietnutý vklad nevydaných bankoviek", 5, null);
        input(() -> ItemStack.EMPTY);
        // Viac pohybov, aby sa dal ukázať posúvaný celý výpis.
        for (int i = 1; i <= 5; i++) {
            sendAmount(AmountRequest.WITHDRAW, 5L * i);
            sendAmount(AmountRequest.DEPOSIT, 2L * i);
        }
        statement(true, 0);
        guiShot("atm", "statement_full", "Celý výpis: deň, pohyb, suma a zostatok po pohybe", null, "Hráč klikne „Celý výpis“");
        statement(true, 10);
        guiShot("atm", "statement_scrolled", "Celý výpis posunutý kolieskom na staršie pohyby", null, "Hráč posunie kolieskom");
        statement(false, 0);
        typeAmount("100");
        guiShot("atm", "typed_100", "Rýchla suma 100 zl. v políčku", null, "Hráč klikne na „100 zl.“");
        button(4);
        button(4);
        guiShot("atm", "limit", "Denný limit bankomatu vyčerpaný", null, "Hráč vyberie ešte 2× 100 zl.");
        client("zavrieť", mc -> mc.setScreen(null));

        // Vlastný terminál (hráč je majiteľ) – položený s údajmi z vydaného predmetu.
        server(srv -> {
            ServerPlayer player = srv.getPlayerList().getPlayers().getFirst();
            TerminalData data = null;
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (stack.has(EconomyContent.TERMINAL_DATA.get())) data = stack.get(EconomyContent.TERMINAL_DATA.get());
            }
            placeTerminal(srv, terminal, data, 0);
            // Terminál fiktívneho obchodníka (iný klient banky), aby bolo vidieť obrazovku zákazníka.
            EconomyState state = EconomyService.state(srv);
            java.util.UUID merchant = java.util.UUID.nameUUIDFromBytes("review-merchant".getBytes());
            String account = state.playerAccount(merchant, "Kupec Matej", EconomyService.day(srv)).id();
            BuybackRule rule = sk.realms.economy.config.EconomyConfig.buybackRules().get("minecraft:emerald");
            state.centralBank().buyback(state.ledger(), state.events(), rule, merchant.toString(), account, 4, EconomyService.day(srv), 0, 7, null);
            CommercialBank.Result issued = state.cityBank().issueTerminal(state.ledger(), state.events(),
                    sk.realms.economy.config.EconomyConfig.bankRules(), merchant.toString(), account, EconomyService.day(srv), 0, null);
            placeTerminal(srv, shop, new TerminalData(CommercialBank.CITY_BANK, issued.number(), merchant.toString(), "Kupec Matej"), 120);
        });
        open(terminal, "terminál – majiteľ", TerminalScreen.class);
        guiShot("payment_terminal", "owner_empty", "Vlastný terminál – majiteľ píše cenu", null, null);
        client("napísať cenu", mc -> {
            if (mc.screen instanceof TerminalScreen t) t.setTypedPrice("120");
        });
        waitTicks(5);
        guiShot("payment_terminal", "owner_typing", "Majiteľ napísal 120 €", null, "Hráč napíše 120");
        client("nastaviť cenu", mc -> {
            if (mc.screen instanceof TerminalScreen t) t.setTyped();
        });
        waitTicks(10);
        guiShot("payment_terminal", "owner_price", "Cena 120 € nastavená", null, "Hráč stlačí „Nastaviť“");
        client("zavrieť", mc -> mc.setScreen(null));

        open(shop, "terminál – zákazník", TerminalScreen.class);
        guiShot("payment_terminal", "customer", "Terminál obchodníka – zákazník s kartou", null, "Hráč otvorí terminál iného klienta");
        button(TerminalMenu.BUTTON_PAY);
        guiShot("payment_terminal", "paid", "Zaplatené kartou (poplatok banky platí obchodník)", 0, null);
        client("zavrieť", mc -> mc.setScreen(null));
        open(shop, "terminál – zmena ceny", TerminalScreen.class);
        server(srv -> {
            if (srv.overworld().getBlockEntity(shop) instanceof PaymentTerminalBlockEntity be) be.setPrice(150);
        });
        button(TerminalMenu.BUTTON_PAY);
        guiShot("payment_terminal", "price_changed", "Obchodník zmenil cenu, kým zákazník platil – platba odmietnutá", 0, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private static void placeTerminal(MinecraftServer srv, BlockPos pos, TerminalData data, long price) {
        srv.overworld().setBlockAndUpdate(pos, EconomyContent.PAYMENT_TERMINAL.get().defaultBlockState()
                .setValue(sk.realms.economy.content.PaymentTerminalBlock.FACING, Direction.SOUTH));
        if (srv.overworld().getBlockEntity(pos) instanceof PaymentTerminalBlockEntity be) {
            if (data != null) be.setData(data);
            be.setPrice(price);
        }
    }

    private void open(BlockPos pos, String name, Class<? extends Screen> type) {
        command("tp @a " + (pos.getX() + 0.5) + " -60 " + (pos.getZ() + 2.2) + " 180 35");
        waitTicks(15);
        client("otvoriť " + name, mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        until("obrazovka " + name, mc -> type.isInstance(mc.screen) && hasSnapshot(mc.screen));
        waitTicks(10);
    }

    private static boolean hasSnapshot(Screen screen) {
        if (screen instanceof BankScreen s) return s.getMenu().snapshot() != null;
        if (screen instanceof TerminalScreen s) return s.getMenu().snapshot() != null;
        if (screen instanceof MarketScreen s) return s.getMenu().snapshot() != null;
        if (screen instanceof sk.realms.economy.client.ExchangeScreen s) return s.getMenu().view() != null;
        if (screen instanceof sk.realms.economy.client.CommerceScreen s) return s.getMenu().view() != null;
        if (screen instanceof sk.realms.economy.client.CapitalScreen s) return s.getMenu().view() != null;
        if (screen instanceof sk.realms.economy.client.PowerScreen s) return s.getMenu().view() != null;
        if (screen instanceof BoardScreen s) return s.getMenu().snapshot() != null;
        if (screen instanceof sk.realms.economy.client.FinanceScreen s) return s.getMenu().view() != null;
        if (screen instanceof sk.realms.economy.client.CompanyScreen s) return s.getMenu().snapshot() != null;
        if (screen instanceof sk.realms.economy.client.PlayerBankScreen s) return s.getMenu().snapshot() != null;
        return true;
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

    /** Príkaz „pretoc“ smie len hráč, preto ide priamo od neho. */
    private void days(int n) {
        server(srv -> srv.getCommands().performPrefixedCommand(srv.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "pretoc " + n));
        waitTicks(n * 5);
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
            if (player.containerMenu instanceof BankMenu menu) menu.getSlot(0).set(stack.get());
        });
        waitTicks(10);
    }

    /** Prepne záložku jednotného rámca UI. */
    private void tab(int index) {
        client("záložka " + index, mc -> {
            if (mc.screen instanceof sk.realms.economy.client.ui.FramedScreen<?> f) f.selectTab(index);
        });
        waitTicks(5);
    }

    private void typeAmount(String value) {
        client("napísať " + value, mc -> {
            if (mc.screen instanceof BankScreen b) b.setTypedAmount(value);
        });
        waitTicks(5);
    }

    /** Stlačí tlačidlo pri políčku sumy (Vybrať / Vložiť / Ohlásiť). */
    private void submit(int action) {
        client("odoslať sumu", mc -> {
            if (mc.screen instanceof BankScreen b) b.typed(action);
        });
        waitTicks(10);
    }

    /** Rovnaký paket, aký pošle tlačidlo pri políčku sumy. */
    private void sendAmount(int action, long amount) {
        client("odoslať sumu " + amount, mc -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new AmountRequest(mc.player.containerMenu.containerId, action, amount)));
        waitTicks(10);
    }

    private void statement(boolean open, int scroll) {
        client("výpis " + open + " " + scroll, mc -> {
            if (mc.screen instanceof BankScreen b) {
                b.openStatement(open);
                for (int i = 0; i < scroll; i++) b.mouseScrolled(0, 0, 0, -1);
            }
        });
        waitTicks(5);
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

    private void guiShot(String screen, String state, String title, Integer viaButton, String viaAction) {
        shot("gui/" + screen + "/" + state, title, "gui", "realms_economy:" + screen, meta -> {
            meta.addProperty("screen", screen);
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

    /** Snímka za každý tik hry; svet beží spomalene, aby ju stihol nakresliť. Video z nich zloží tools/review/video.sh. */
    private void film(String name, int frames) {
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

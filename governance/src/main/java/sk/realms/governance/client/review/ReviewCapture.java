package sk.realms.governance.client.review;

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
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.EconomyService;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.client.AtlasScreen;
import sk.realms.governance.client.FinanceScreen;
import sk.realms.governance.client.GovScreen;
import sk.realms.governance.client.PoliticsScreen;
import sk.realms.governance.client.ShadowScreen;
import sk.realms.governance.client.StateScreen;
import sk.realms.governance.client.UnrestScreen;
import sk.realms.governance.client.WorldScreen;
import sk.realms.governance.core.Atlas;
import sk.realms.governance.core.Canvass;
import sk.realms.governance.core.Choice;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Crisis;
import sk.realms.governance.core.Deal;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.House;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.Sector;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Tax;
import sk.realms.governance.core.Terrain;
import sk.realms.governance.core.War;
import sk.realms.governance.world.Garrison;
import sk.realms.governance.world.GovService;
import sk.realms.governance.world.StateHouse;
import sk.realms.governance.world.SoldierEntity;

/**
 * Automatické snímky z reálneho klienta pre vizuálny náhľad míľnika (len vývoj, vlastnosť {@code realms.review.governance}).
 * Plochý svet: malá trónna sieň, založenie štátu, správa štátu s hlasovaním, súd a bloky zblízka.
 */
public final class ReviewCapture {
    public static final String PROPERTY = "realms.review.governance";
    private static final int TIMEOUT_TICKS = 20 * 30;
    /** Sieň stojí mimo budovy Centrálnej banky, ktorá sa v plochom svete postaví pri štarte. */
    private static final int X = 400, Y = -60, Z = 400;
    private static final BlockPos DESK = new BlockPos(X, Y + 1, Z), BENCH = new BlockPos(X - 5, Y + 1, Z + 3), STAND = new BlockPos(X + 5, Y + 1, Z + 3), BALLOT = new BlockPos(X + 3, Y + 1, Z + 5), TREASURY = new BlockPos(X - 3, Y + 1, Z + 5), ARCHIVE = new BlockPos(X - 6, Y + 1, Z + 6), GLOBE = new BlockPos(X + 6, Y + 1, Z + 6), BELL = new BlockPos(X - 8, Y + 1, Z + 8), MAP = new BlockPos(X + 8, Y + 1, Z + 8);

    private static final java.util.UUID DEBTOR = new java.util.UUID(7, 7);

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
        RealmsGovernance.LOGGER.info("[review] Snímanie screenshotov zapnuté → {}", dir);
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
        hall();
        founding();
        if (scene().equals("dom")) {
            house();
            finish();
            return;
        }
        if (scene().equals("vojaci")) {
            server(srv -> {
                Realm r = GovService.realm(srv);
                War w = new War();
                w.attackers.add(Diplomacy.key(r.states.getFirst()));
                w.defenders.add("port");
                r.wars.add(w);
            });
            soldiers();
            finish();
            return;
        }
        state();
        if (scene().equals("rady")) {
            finish();
            return;
        }
        politics();
        finance();
        shadow();
        abroad();
        unrest();
        atlas();
        soldiers();
        world();
        finish();
    }

    private static String at(int x, int y, int z) { return (X + x) + " " + (Y + y) + " " + (Z + z); }

    private static String gov(String id, String facing) { return " realms_governance:" + id + "[facing=" + facing + "]"; }

    /** Trónna sieň: kamenná podlaha, stĺpy, karmínový koberec a záves za stolom. Vchod je na juhu. */
    private void hall() {
        command("gamemode creative @a", "tp @a " + at(0, 1, 6) + " 180 10");
        waitTicks(40);
        List<String> c = new ArrayList<>(List.of("fill " + at(-9, 0, -4) + " " + at(9, 0, 12) + " polished_andesite", "fill " + at(-1, 1, 2) + " " + at(1, 1, 12) + " red_carpet",
                "fill " + at(-9, 1, -4) + " " + at(9, 7, -4) + " stone_bricks", "fill " + at(-9, 1, -4) + " " + at(-9, 7, 6) + " stone_bricks", "fill " + at(9, 1, -4) + " " + at(9, 7, 6) + " stone_bricks",
                "fill " + at(-3, 1, -3) + " " + at(3, 6, -3) + " red_wool", "fill " + at(-3, 7, -3) + " " + at(3, 7, -3) + " gold_block", "fill " + at(-9, 8, -4) + " " + at(9, 8, 2) + " dark_oak_planks",
                "fill " + at(-2, 0, -2) + " " + at(2, 0, 1) + " polished_blackstone"));
        for (int x : new int[]{-8, -4, 4, 8}) c.add("fill " + at(x, 1, -3) + " " + at(x, 7, -3) + " quartz_pillar");
        for (int x : new int[]{-6, 6}) {
            c.add("setblock " + at(x, 7, -1) + " chain");
            c.add("setblock " + at(x, 6, -1) + " lantern[hanging=true]");
        }
        command(c.toArray(new String[0]));
        command("setblock " + at(0, 1, 0) + gov("state_desk", "south"), "setblock " + at(-5, 1, 3) + gov("judge_bench", "south"), "setblock " + at(5, 1, 3) + gov("charter_stand", "south"), "setblock " + at(3, 1, 5) + gov("ballot_box", "south"), "setblock " + at(-3, 1, 5) + gov("treasury", "south"), "setblock " + at(-6, 1, 6) + gov("archive", "south"), "setblock " + at(6, 1, 6) + gov("globe", "south"), "setblock " + at(-8, 1, 8) + gov("alarm_bell", "south"), "setblock " + at(8, 1, 8) + gov("map_table", "south"),
                "setblock " + at(-3, 1, 0) + gov("state_flag", "south"), "setblock " + at(3, 1, 0) + gov("state_flag", "south"),
                "setblock " + at(-6, 1, 10) + gov("state_flag", "south"), "setblock " + at(6, 1, 10) + gov("state_flag", "south"));
        server(srv -> EconomyService.state(srv).ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, EconomyService.account(player(srv)).id(), 4_200, "review", null, 0, 0));
    }

    private void founding() {
        open(DESK);
        set(0, 0, Form.CONSTITUTIONAL_MONARCHY, null, null);
        guiShot("zalozenie_vlada", "Založenie, krok 1: forma vlády");
        tab(1);
        guiShot("zalozenie_system", "Založenie, krok 2: hospodárstvo a režim hry");
        tab(2);
        set(0, 0, null, Flag.of(Flag.Layout.CHEVRON, 2, 0, 1, Flag.Emblem.CROWN, 4), null);
        guiShot("zalozenie_vlajka", "Založenie, krok 3: vlajka");
        tab(3);
        set(0, 0, null, null, "Horné Kráľovstvo");
        guiShot("zalozenie_zhrnutie", "Založenie, krok 4: názov a vklad");
        client("založiť", mc -> screen(mc).pressMain());
        until("štát vznikol", mc -> mc.screen instanceof GovScreen s && s.getMenu().view() != null && s.getMenu().view().state != null);
        waitTicks(10);
    }

    /** Štátny dom zvonka, zvnútra a riadok v okne štátu. */
    private void house() {
        guiShot("dom_okno", "Okno štátu: riadok na stavbu Štátneho domu");
        close();
        BlockPos o = new BlockPos((int) X, (int) Y, (int) Z + 60);
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            sk.realms.economy.world.VenueSite.buildNow(srv.overworld(), StateHouse.PLAN, StateHouse.builder(s), s.name, player(srv).getUUID().toString(), o, net.minecraft.core.Direction.SOUTH);
        });
        waitTicks(60);
        open(DESK);
        client("zbúrať", mc -> screen(mc).razeSeat());
        guiShot("dom_zburat", "Okno štátu: zbúranie Štátneho domu sa pýta na potvrdenie");
        close();
        view("zvonka", o, 17, 9, 32, 0, 9, 3);
        view("vchod", o, 0, 3, 21, 0, 4, 8);
        view("hala", o, 0, 3.4, 6.5, 0, 1.5, -5);
        view("sud", o, -1.5, 2.8, -1, -4.3, 1.4, -5);
        view("volby", o, -1, 2.8, 6, -4.5, 1.2, 3.5);
        view("mapa", o, 1, 2.8, 6, 4.5, 1.2, 3.5);
        view("vlavo", o, -9.5, 2.7, 0, -9, 1.3, 6);
        view("vpravo", o, 9.5, 2.7, 0, 9, 1.3, -6);
        view("zhora", o, 5, 5.5, 6, -2, 1, -3);
    }

    private void view(String name, BlockPos o, double x, double y, double z, double tx, double ty, double tz) {
        look(new Vec3(o.getX() + .5 + x, o.getY() + y, o.getZ() + .5 + z), new Vec3(o.getX() + .5 + tx, o.getY() + ty, o.getZ() + .5 + tz));
        waitTicks(25);
        shot("dom/" + name, "Štátny dom: " + name, "world", null, null);
    }

    private void state() {
        server(srv -> GovService.courtPlaced(player(srv), BENCH));
        guiShot("stat", "Prehľad štátu: čo treba riešiť a kronika");
        if (scene().equals("rady")) return;
        tab(1);
        set(Power.TAXES.ordinal(), 0, null, null, null);
        client("dane občanom", mc -> screen(mc).hold(Power.TAXES, Holder.PEOPLE));
        guiShot("ustava", "Ústava: kto o čom rozhoduje");
        set(9, 0, null, null, null);
        guiShot("ustava_forma", "Ústava: zmena formy vlády");
        set(13, 0, null, null, null);
        guiShot("ustava_volby", "Ústava: kto volí, ako často a od akého veku");
        client("dane občanom", mc -> screen(mc).hold(Power.TAXES, Holder.PEOPLE));
        client("navrhnúť", mc -> screen(mc).pressMain());
        waitTicks(15);
        tab(3);
        guiShot("rada", "Rada: návrh čaká na hlasovanie, odhad súhlasu");
        server(srv -> GovService.advance(srv, GovService.day(srv) + 1));
        close();
        open(DESK);
        tab(3);
        guiShot("rada_vysledok", "Rada: výsledok hlasovania s dôvodmi");
        tab(2);
        guiShot("urady", "Úrady: kancelár a uchádzači");
        client("kancelár", mc -> screen(mc).pressMain());
        waitTicks(15);
        tab(4);
        guiShot("vlajka", "Vlajka štátu");
        close();
        open(BENCH);
        guiShot("sud", "Sudcovský stolec: súd štátu");
        close();
    }

    private static PoliticsScreen politics(Minecraft mc) {
        if (mc.screen instanceof PoliticsScreen s) return s;
        throw new IllegalStateException("Okno politiky nie je otvorené: " + mc.screen);
    }

    private void choose(int party, int vote, boolean head, int law, int option, String name) {
        client("výber", mc -> politics(mc).show(party, vote, head, law, option, name));
        waitTicks(5);
    }

    private void press() {
        client("hlavné tlačidlo", mc -> window(mc).pressMain());
        waitTicks(15);
    }

    /** Dni idú naozaj (čas sveta), aby sedeli dátumy aj denná dávka Economy. */
    private void days(int n) {
        for (int i = 0; i < n; i++) {
            server(srv -> srv.getWorldData().overworldData().setGameTime(srv.overworld().getGameTime() + 24_000));
            waitTicks(25);
        }
    }

    private void politics() {
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.constitution.choice = Choice.PEOPLE;
            s.constitution.regime = Regime.SANDBOX;
        });
        open(BALLOT);
        choose(-1, -1, false, 0, 0, "Kráľovská strana");
        guiShot("strana_nova", "Založenie vlastnej strany a výber programu na mape");
        press();
        guiShot("strany", "Strany: prieskum a program");
        tab(1);
        choose(6, 6, false, 0, 0, null);
        guiShot("kampan", "Hlas a cesta k ovplyvneniu volieb");
        tab(2);
        for (Canvass.Move m : Canvass.Move.values()) {
            client("zásah", mc -> politics(mc).canvass(6, m, false));
            waitTicks(5);
            if (m != Canvass.Move.PROMISE) client("suma", mc -> politics(mc).type("2000"));
            waitTicks(5);
            guiShot("volby_" + m.name().toLowerCase(java.util.Locale.ROOT), "Ovplyvniť voľby: " + m);
        }
        client("zásah", mc -> politics(mc).canvass(6, Canvass.Move.BUY, false));
        waitTicks(5);
        client("suma", mc -> politics(mc).type("1500"));
        press();
        guiShot("volby_zaplatene", "Ovplyvniť voľby: zaplatené zásahy");
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.party(6).campaign += 700;
            s.electionDay = GovService.day(srv) + 3;
        });
        close();
        days(4);
        open(BALLOT);
        tab(1);
        guiShot("vysledky", "Výsledky volieb do rady");
        choose(0, -1, true, 0, 0, null);
        guiShot("vysledky_hlava", "Voľba hlavy štátu");
        tab(3);
        choose(2, -1, false, 0, 0, null);
        guiShot("vlada", "Vláda: rada podľa strán a koalícia");
        tab(4);
        choose(6, -1, false, 1, 1, null);
        guiShot("zakony", "Zákony: znenia a ich účinok");
        press();
        days(1);
        close();
        open(BALLOT);
        tab(5);
        guiShot("obcania", "Občania: verejná mienka a jej príčiny");
        close();
        open(DESK);
        tab(3);
        guiShot("zakon_vysledok", "Rada: hlasovanie o zákone");
        close();
    }

    private static FinanceScreen finance(Minecraft mc) {
        if (mc.screen instanceof FinanceScreen s) return s;
        throw new IllegalStateException("Okno financií nie je otvorené: " + mc.screen);
    }

    private void money(int tax, int rate, int spend, int share, int suit) {
        client("výber", mc -> finance(mc).show(tax, rate, spend, share, suit));
        waitTicks(5);
    }

    private void finance() {
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.taxes.put(Tax.INCOME, 15);
            s.taxes.put(Tax.PROFIT, 20);
            s.taxes.put(Tax.SALES, 10);
            s.taxes.put(Tax.LAND, 20);
            Citizen c = new Citizen();
            c.name = "Kupec";
            c.since = 1;
            s.citizens.put(DEBTOR, c);
            var ledger = EconomyService.state(srv).ledger();
            ledger.openAccount("player:" + DEBTOR, AccountKind.PLAYER, DEBTOR.toString(), "Kupec", 1);
        });
        days(22);
        server(srv -> {
            var ledger = EconomyService.state(srv).ledger();
            String mine = EconomyService.account(player(srv)).id();
            long day = GovService.day(srv);
            ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, mine, 1_000, "review", null, day, 0);
            ledger.transfer(TxType.TRANSFER, mine, "player:" + DEBTOR, 600, "review", null, day, 0);
        });
        open(TREASURY);
        client("suma", mc -> finance(mc).type("200"));
        waitTicks(5);
        guiShot("pokladnica", "Pokladnica: odkiaľ peniaze prišli a kam odišli");
        tab(1);
        money(0, 30, 0, 20, 0);
        guiShot("dane", "Dane: sadzba klikom a čo spraví s náladou");
        money(4, 1, 0, 20, 0);
        guiShot("dane_pravidla", "Pravidlá daní: progresívna daň a jedlo bez dane");
        tab(2);
        money(0, 15, 3, 0, 0);
        money(0, 15, 2, 20, 0);
        money(0, 15, 1, 40, 0);
        guiShot("rozpocet", "Rozpočet: kam ide koľko % príjmu");
        press();
        guiShot("rozpocet_navrh", "Rozpočet po podaní návrhu");
        tab(3);
        guiShot("sud_spory", "Súd: spory, dôkazy a rozsudok");
        money(0, 15, 0, 20, -1);
        client("suma", mc -> finance(mc).type("600"));
        waitTicks(5);
        guiShot("sud_zaloba", "Žaloba na iného hráča");
        press();
        guiShot("sud_caka", "Podaná žaloba čaká na sudcu");
        tab(4);
        guiShot("imperator_vypnuty", "Political Imperator je oddelený a vypnutý");
        press();
        press();
        guiShot("imperator", "Political Imperator: vedomé cheaty zakladateľa");
        close();
        open(DESK);
        tab(3);
        guiShot("rada_rozpocet", "Rada: hlasovanie o rozpočte");
        close();
    }

    private void hide(int row, int heads, int markup, int law, String sum) {
        client("výber", mc -> {
            ShadowScreen s = (ShadowScreen) mc.screen;
            s.show(row, heads, markup, law);
            if (sum != null) s.type(sum);
        });
        waitTicks(5);
    }

    private void shadow() {
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.imperator.on = false;
            s.head = player(srv).getUUID();
            s.headName = player(srv).getGameProfile().name();
            s.headPerson = null;
            // Hlava štátu rozhoduje o výdavkoch, rada o zákonoch a daniach; o oboch sa práve hlasuje.
            s.constitution.powers.put(Power.BUDGET, Holder.HEAD);
            s.constitution.powers.put(Power.LAWS, Holder.COUNCIL);
            s.constitution.powers.put(Power.TAXES, Holder.COUNCIL);
            long day = GovService.day(srv);
            GovService.realm(srv).law(s, player(srv).getUUID(), Law.PRESS, s.law(Law.PRESS) == 2 ? 0 : 2, day);
            GovService.realm(srv).tax(s, player(srv).getUUID(), Tax.LAND, 50, day);
            var eco = EconomyService.state(srv);
            String mine = EconomyService.account(player(srv)).id();
            eco.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, mine, 400_000, "review", null, day, 0);
            for (String n : new String[]{"Kráľovské stavby", "Zlatá pekáreň"})
                eco.companies().found(new FoundingRequest(n, CompanyType.WORKSHOP, LegalForm.LLC, OwnerKind.PLAYER, player(srv).getUUID().toString(), mine, 20_000, "city", "city", null), day, 0);
        });
        open(ARCHIVE);
        hide(0, 0, 1, -1, "4000");
        guiShot("lobing", "Lobing: legálne peniaze za návrh alebo proti nemu");
        press();
        hide(0, 0, 1, 1, null);
        guiShot("lobing_zakon", "Zákon o lobingu: voľný, verejný register alebo zákaz");
        tab(1);
        hide(1, 4, 1, -1, null);
        guiShot("uplatky", "Úplatky: koľko ľudí kúpiť, za koľko a s akou stopou");
        press();
        guiShot("uplatky_kupene", "Úplatok zaplatený: odhad hlasovania sa zmenil");
        tab(2);
        hide(0, 0, 2, -1, "20000");
        guiShot("zakazky", "Štátna zákazka pre vlastnú firmu s prirážkou");
        press();
        hide(2, 0, 2, -1, null);
        guiShot("pokladnica_pre_seba", "Peniaze z pokladnice do vlastného vrecka");
        press();
        press();
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.deals.getFirst().evidence = 34;
            s.deals.getLast().evidence = 62;
            s.deals.getLast().status = Deal.Status.RUMOUR;
            Deal d = new Deal();
            d.id = 90;
            d.kind = Deal.Kind.SKIM;
            d.status = Deal.Status.CHARGED;
            d.by = "Kancelár Bohumil";
            d.gain = d.amount = 12_400;
            d.evidence = 100;
            d.day = 3;
            s.deals.add(d);
        });
        close();
        open(ARCHIVE);
        tab(3);
        hide(1, 0, 1, -1, null);
        guiShot("vysetrovanie", "Vyšetrovanie: dôkazy rastú, dá sa zahladiť alebo priznať");
        hide(0, 0, 1, -1, null);
        guiShot("vysetrovanie_cudzie", "Cudzí prípad, ktorý už rieši súd");
        hide(0, 0, 1, 0, null);
        guiShot("vysetrovanie_zakon", "Zákon o vyšetrovaní: nezávislé, pod vládou, žiadne");
        close();
        open(DESK);
        guiShot("stat_zakulisie", "Prehľad štátu so štyrmi oknami");
        close();
    }

    private void globe(int land, int pact, int row, int part, int duty, String sum) {
        client("výber", mc -> {
            WorldScreen s = (WorldScreen) mc.screen;
            s.show(land, pact, row, part, duty);
            if (sum != null) s.type(sum);
        });
        waitTicks(5);
    }

    /** Okno Svet: krajiny, zmluvy, spolok a majetok štátu; nakoniec clo v obchodnej stanici Economy. */
    private void abroad() {
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.constitution.powers.put(Power.TREATIES, Holder.HEAD);
            s.constitution.powers.put(Power.TAXES, Holder.HEAD);
            EconomyService.state(srv).ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), 600_000, "review", null, GovService.day(srv), 0);
            Diplomacy.relation(GovService.realm(srv), Diplomacy.key(s), "port").value = 74;
        });
        open(GLOBE);
        globe(1, 0, 0, 0, 20, null);
        guiShot("krajiny", "Susedné krajiny: vzťah, dôvody a clo");
        press();
        guiShot("krajiny_clo", "Nové clo platí hneď");
        tab(1);
        globe(0, 1, 0, 0, -1, null);
        guiShot("zmluva_ponuka", "Voľný obchod: odhad, či sused súhlasí a prečo");
        press();
        globe(0, 3, 0, 0, -1, "8000");
        guiShot("dar", "Dar z pokladnice zlepší vzťah");
        press();
        close();
        days(1);
        open(GLOBE);
        tab(1);
        globe(0, 1, 0, 0, -1, null);
        guiShot("zmluva_plati", "Platná zmluva sa dá vypovedať alebo porušiť");
        tab(2);
        guiShot("spolok_zalozenie", "Založenie medzinárodného spolku");
        server(srv -> GovService.realm(srv).league(GovService.realm(srv).states.getFirst(), player(srv).getUUID(), Motion.FOUND, "Spolok miest", GovService.day(srv)));
        close();
        open(GLOBE);
        tab(2);
        globe(0, 0, 1, 0, -1, null);
        guiShot("spolok_pozvanie", "Pozvánka do spolku s odhadom súhlasu");
        server(srv -> GovService.realm(srv).leagues.getFirst().members.add("port"));
        close();
        open(GLOBE);
        tab(2);
        globe(0, 0, 0, 0, -1, null);
        guiShot("spolok", "Spolok: stupeň, členovia a príspevok");
        tab(3);
        globe(0, 0, 0, 0, -1, "20");
        guiShot("majetok_akcie", "Štátne podiely vo firmách a znárodnenie");
        press();
        globe(0, 0, 0, 1, -1, "50000");
        guiShot("majetok_fond", "Štátny investičný fond");
        press();
        globe(0, 0, 0, 2, -1, "20000");
        press();
        guiShot("majetok_dlhopisy", "Štátne dlhopisy");
        tab(0);
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            GovService.realm(srv).embargo(s, player(srv).getUUID(), "high", true, GovService.day(srv));
        });
        close();
        open(GLOBE);
        globe(1, 0, 0, 0, -1, null);
        guiShot("embargo", "Embargo: hranica je zavretá, vzťah padá");
        close();
        open(DESK);
        guiShot("stat_svet", "Prehľad štátu s piatimi oknami");
        close();
        server(srv -> GovService.realm(srv).states.getFirst().embargo.clear());
        BlockPos trade = new BlockPos(X + 8, Y + 1, Z + 9);
        command("setblock " + at(8, 1, 9) + " realms_economy:trade_board[facing=south]", "tp @a " + (trade.getX() + .5) + " " + trade.getY() + " " + (trade.getZ() + 2.5) + " 180 30");
        waitTicks(20);
        client("obchod", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(trade), Direction.SOUTH, trade, false)));
        until("obchodná stanica", mc -> mc.screen instanceof sk.realms.economy.client.TradeScreen s && s.getMenu().view() != null);
        waitTicks(12);
        client("mesto", mc -> ((sk.realms.economy.client.TradeScreen) mc.screen).select(1, 1));
        waitTicks(5);
        guiShot("obchod_ceny", "Obchodná stanica Economy ukazuje clo");
        client("poslať", mc -> {
            var s = (sk.realms.economy.client.TradeScreen) mc.screen;
            s.selectTab(1);
            s.setExport(false);
            s.type("64");
        });
        waitTicks(5);
        guiShot("obchod_clo", "Clo je súčasťou výpočtu zásielky");
        close();
        command("setblock " + at(8, 1, 9) + " air");
    }

    private void bell(int row, int target, int funding, int law, String name, String sum) {
        client("výber", mc -> {
            UnrestScreen s = (UnrestScreen) mc.screen;
            s.show(row, target, funding, law, name);
            if (sum != null) s.type(sum);
        });
        waitTicks(5);
    }

    private void bellTab(int tab) {
        close();
        open(BELL);
        tab(tab);
    }

    /** Okno Stabilita: krízy, prevraty, tajná služba, podsvetie a rody. */
    private void unrest() {
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.unrest = 34;
        });
        open(BELL);
        guiShot("pokoj", "Napätie v štáte a čo ho ťahá hore alebo dole");
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.unrest = 63;
            s.taxes.put(sk.realms.governance.core.Tax.INCOME, 40);
            s.unrestWhy.putAll(java.util.Map.of("mood", 24, "gangs", 6, "nobles", 5, "power", 6));
            s.crises.add(crisis(1, Crisis.Kind.STRIKE, Crisis.Want.TAX, 62, "Bohumil Kováč", GovService.day(srv)));
        });
        bellTab(0);
        guiShot("strajk", "Štrajk: čo ľudia žiadajú a štyri možnosti odpovede");
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.crises.getLast().status = Crisis.Status.SETTLED;
            s.crises.add(crisis(2, Crisis.Kind.PROTEST, Crisis.Want.ELECTION, 55, "Zora Mlynárová", GovService.day(srv)));
            s.crises.getLast().status = Crisis.Status.FADED;
            s.crises.add(crisis(3, Crisis.Kind.COUP, Crisis.Want.POWER, 58, s.houses.getFirst().leader.name, GovService.day(srv)));
        });
        bellTab(0);
        guiShot("prevrat", "Prevrat: sila povstalcov proti obrane štátu");
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.crises.getLast().status = Crisis.Status.CRUSHED;
            s.unrest = 48;
            sk.realms.governance.core.Plot p = new sk.realms.governance.core.Plot();
            p.id = 50;
            p.leader = s.houses.get(1).leader.name;
            p.house = s.houses.get(1).id;
            p.support = 44;
            p.known = true;
            s.plots.add(p);
        });
        bellTab(0);
        guiShot("po_krize", "Po kríze: ako sa skončili");
        bell(1, 0, -1, -1, "", null);
        guiShot("sprisahanie", "Odhalené sprisahanie a jeho vodca");
        tab(1);
        bell(0, 0, 6, -1, "", null);
        guiShot("sluzba_zalozenie", "Založenie tajnej služby");
        press();
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            s.agency.level = 58;
            s.agency.reports.add(new State.Entry(5, "plots.clean", List.of()));
            s.agency.reports.add(new State.Entry(9, "gangs.free", List.of("Čierna ruka")));
        });
        bellTab(1);
        bell(0, 0, -1, -1, "", null);
        guiShot("sluzba", "Tajná služba: úlohy so šancou a ostatné správy");
        bell(2, 1, -1, -1, "", null);
        guiShot("sluzba_strana", "Poškodenie strany pred voľbami");
        bell(4, 1, -1, -1, "", null);
        press();
        guiShot("sluzba_krajina", "Zásah v cudzej krajine");
        server(srv -> GovService.realm(srv).states.getFirst().gangs.getFirst().strength = 46);
        bellTab(2);
        guiShot("podsvetie", "Podsvetie: razia alebo krytie za podiel");
        bellTab(3);
        guiShot("rody", "Rody: prestíž, vernosť a tituly");
        press();
        guiShot("rody_titul", "Udelený titul");
        bell(9, 0, -1, -1, "Horskí", null);
        guiShot("rod_novy", "Založenie vlastného rodu");
        press();
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            House h = s.houseOf(player(srv).getUUID());
            for (String n : new String[]{"Ela, Horskí", "Matej, Horskí"}) {
                House.Heir x = new House.Heir();
                x.name = n;
                x.age = h.heirs.isEmpty() ? 18 : 11;
                h.heirs.add(x);
            }
        });
        bellTab(3);
        bell(5, 0, -1, -1, "", "3000");
        guiShot("rod_vlastny", "Vlastný rod: hostina, dedičia a odovzdanie vlády");
        bell(2, 0, -1, -1, "", null);
        guiShot("rod_sobas", "Titul alebo sobáš s iným rodom");
        bell(0, 0, -1, 2, "", null);
        guiShot("slachta_zakon", "Zákon o šľachte");
        close();
        open(DESK);
        guiShot("stat_stabilita", "Prehľad štátu so šiestimi oknami");
        close();
    }

    private void map(int row, int dx, int dz, String layer, int law, String name) {
        client("výber", mc -> ((AtlasScreen) mc.screen).show(row, dx, dz, layer, law, name));
        waitTicks(5);
    }

    private void mapTab(int tab) {
        close();
        open(MAP);
        tab(tab);
    }

    private void atlas() {
        server(srv -> {
            Realm r = GovService.realm(srv);
            State s = r.states.getFirst();
            s.crises.clear();
            s.laws.put(Law.SERVICE, 1);
            // Snímky ukazujú mapu s rozmanitou krajinou; testovací svet je celý plochý.
            r.terrain = (x, z) -> {
                double d = Math.sin(x * .31 + z * .17) + Math.cos(z * .37 - x * .11);
                return x - z / 3 > 14 || Math.abs(x - 5 - Math.sin(z * .5) * 1.4) < .7 ? Terrain.WATER : z < -8 && d > .2 ? Terrain.SNOW : d > 1.05 ? Terrain.HILLS : d > .35 ? Terrain.FOREST : d < -1.3 ? Terrain.MARSH : Terrain.PLAINS;
            };
            EconomyService.state(srv).ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), 900_000, "review", null, 0, 0);
        });
        open(MAP);
        guiShot("mapa", "Politická mapa: naša krajina a susedia");
        map(0, -3, 0, "POLITICAL", -1, "");
        guiShot("mapa_zaber", "Voľnú zem možno pripojiť");
        press();
        guiShot("mapa_pripojene", "Pripojený sektor");
        client("celá mapa", mc -> ((AtlasScreen) mc.screen).zoom(true));
        waitTicks(5);
        guiShot("mapa_cela", "Celá mapa so susednými krajinami");
        map(0, 9, 1, "RELATIONS", -1, "");
        guiShot("mapa_vztahy", "Mapa vzťahov");
        mapTab(1);
        map(1, 1, 1, "", -1, "Južný kraj");
        guiShot("provincia_nova", "Založenie provincie");
        press();
        server(srv -> {
            State s = GovService.realm(srv).states.getFirst();
            for (int[] d : new int[][]{{0, 1}, {-1, 1}, {-2, 1}}) GovService.realm(srv).assign(s, player(srv).getUUID(), s.provinces.getFirst().id, Sector.of(s.x) + d[0], Sector.of(s.z) + d[1]);
            GovService.realm(srv).province(s, player(srv).getUUID(), "Severná marka", Sector.of(s.x) - 1, Sector.of(s.z) - 2, GovService.day(srv));
        });
        mapTab(1);
        map(1, 0, 1, "", -1, "");
        guiShot("provincia", "Provincia: vernosť, miestodržiteľ a samospráva");
        mapTab(2);
        map(0, 0, 0, "", -1, "");
        client("suma", mc -> window(mc).type("30"));
        waitTicks(3);
        guiShot("vojsko_nabor", "Nábor vojska");
        press();
        server(srv -> {
            Realm r = GovService.realm(srv);
            State s = r.states.getFirst();
            List<Corps> army = r.armies.computeIfAbsent(Diplomacy.key(s), k -> new ArrayList<>());
            army.add(corps(Corps.Kind.CAVALRY, 10, Sector.of(s.x) + 1, Sector.of(s.z) + 1));
            army.add(corps(Corps.Kind.SIEGE, 6, Sector.of(s.x), Sector.of(s.z) + 1));
            for (Corps c : army) c.training = 70;
        });
        mapTab(2);
        map(1, 1, 1, "", -1, "");
        guiShot("vojsko", "Oddiely na mape, sila a výcvik");
        mapTab(3);
        guiShot("vojna", "Susedia, dôvody a vyhlásenie vojny");
        map(0, 0, 0, "", 2, "");
        guiShot("vojsko_zakon", "Zákon o vojenskej službe");
        server(srv -> {
            Realm r = GovService.realm(srv);
            State s = r.states.getFirst();
            String me = Diplomacy.key(s);
            r.treaties.clear();
            r.war(s, player(srv).getUUID(), "port", War.Aim.LAND, GovService.day(srv));
            for (Motion m : s.motions) if (m.kind == Motion.Kind.WAR && m.status == Motion.Status.OPEN) m.status = Motion.Status.REJECTED;
            War w = r.wars.isEmpty() ? new War() : r.wars.getLast();
            if (r.wars.isEmpty()) {
                w.id = 1;
                w.attackers.add(me);
                w.defenders.add("port");
                r.wars.add(w);
            }
            w.day = GovService.day(srv) - 9;
            w.battles = 22;
            w.weary.put(me, 14);
            w.weary.put("port", 41);
            int[] c = Atlas.capital(r, "port");
            List<Sector> west = Atlas.of(r, "port").stream().filter(x -> !x.core).sorted(java.util.Comparator.comparingInt(x -> x.x)).limit(6).toList();
            for (Sector x : west) x.held = me;
            w.log.add(new War.Battle(w.day + 4, west.getFirst().x, west.getFirst().z, me, "port", 3, 11));
            w.log.add(new War.Battle(w.day + 7, west.getLast().x, west.getLast().z, me, "port", 2, 8));
            Corps k = r.armies.get(me).getFirst();
            k.x = k.toX = west.getLast().x;
            k.z = k.toZ = west.getLast().z;
        });
        mapTab(0);
        map(0, 8, 1, "MILITARY", -1, "");
        guiShot("mapa_vojna", "Obsadené územie počas vojny");
        mapTab(3);
        client("mier", mc -> ((AtlasScreen) mc.screen).peace(War.Peace.LAND));
        waitTicks(5);
        guiShot("mier", "Priebeh vojny a ponuka mieru");
        press();
        guiShot("mier_ponuka", "Ponuka mieru odoslaná");
        close();
        open(DESK);
        guiShot("stat_mapa", "Prehľad štátu so siedmimi oknami");
        close();
    }

    /** Samostatná scéna z tools/review/capture.sh; prázdna = všetky snímky. */
    private static String scene() {
        try {
            return java.nio.file.Files.readString(java.nio.file.Path.of("review-scene.txt")).strip();
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** Oddiel v rade na tráve pred sieňou; bez umelej inteligencie, aby snímka bola vždy rovnaká. */
    private void rank(String owner, Corps.Kind kind, int men, int x, int z, int cols, int gap, float facing, boolean still) {
        server(srv -> {
            Realm r = GovService.realm(srv);
            String who = owner.isEmpty() ? Diplomacy.key(r.states.getFirst()) : owner;
            Corps c = corps(kind, men, 0, 0);
            for (int i = 0; i < men; i++) {
                var s = Garrison.spawn(srv.overworld(), r, who, c, i, new BlockPos(X + x + i % cols * gap, Y + 1, Z + z + i / cols * gap * (facing == 0 ? -1 : 1)), facing);
                if (s != null) s.setNoAi(still);
            }
        });
    }

    private void soldiers() {
        command("gamemode spectator @a", "tp @a " + at(0, 4, 40) + " 0 0", "fill " + at(-16, 0, 26) + " " + at(16, 0, 56) + " grass_block");
        waitTicks(40);
        rank("", Corps.Kind.MILITIA, 1, -5, 30, 1, 1, 0, true);
        rank("", Corps.Kind.INFANTRY, 1, -2, 30, 1, 1, 0, true);
        rank("", Corps.Kind.CAVALRY, 1, 1, 30, 1, 1, 0, true);
        rank("", Corps.Kind.SIEGE, 2, 5, 30, 2, 3, 0, true);
        look(new Vec3(X + 1.5, Y + 2.6, Z + 36), new Vec3(X + 1.5, Y + 2, Z + 30));
        waitTicks(40);
        shot("svet/vojaci", "Domobrana, pechota, jazda a katapult s obsluhou", "world", null, null);
        look(new Vec3(X + 3, Y + 2.9, Z + 33.4), new Vec3(X + .5, Y + 2.2, Z + 30.4));
        waitTicks(25);
        shot("svet/jazdec", "Jazdec a pešiak zblízka vo farbe štátu", "world", null, null);
        command("kill @e[type=realms_governance:soldier]");
        waitTicks(30);
        rank("", Corps.Kind.INFANTRY, 12, -6, 34, 6, 2, 0, true);
        rank("", Corps.Kind.CAVALRY, 4, 8, 34, 2, 3, 0, true);
        rank("", Corps.Kind.SIEGE, 3, -13, 33, 3, 3, 0, true);
        rank("port", Corps.Kind.INFANTRY, 10, -5, 46, 5, 2, 180, true);
        rank("port", Corps.Kind.CAVALRY, 4, 7, 46, 2, 3, 180, true);
        look(new Vec3(X - 12, Y + 5, Z + 42), new Vec3(X + 2, Y + 1.4, Z + 39.5));
        waitTicks(40);
        shot("svet/armady", "Naše vojsko proti vojsku susednej krajiny", "world", null, null);
        server(srv -> srv.overworld().getEntitiesOfClass(SoldierEntity.class, new net.minecraft.world.phys.AABB(new BlockPos(X, Y, Z + 40)).inflate(40)).forEach(s -> s.setNoAi(false)));
        waitTicks(70);
        look(new Vec3(X - 7, Y + 4, Z + 44), new Vec3(X + 1, Y + 1.3, Z + 39.5));
        waitTicks(12);
        shot("svet/bitka", "Bitka na hranici", "world", null, null);
        command("kill @e[type=realms_governance:soldier]", "kill @e[type=item]");
        waitTicks(30);
    }

    private static Corps corps(Corps.Kind kind, int men, int x, int z) {
        Corps c = new Corps();
        c.id = 900 + kind.ordinal();
        c.kind = kind;
        c.men = men;
        c.x = c.toX = x;
        c.z = c.toZ = z;
        return c;
    }

    private static Crisis crisis(int id, Crisis.Kind kind, Crisis.Want want, int strength, String leader, long day) {
        Crisis c = new Crisis();
        c.id = id;
        c.kind = kind;
        c.want = want;
        c.tax = want == Crisis.Want.TAX ? sk.realms.governance.core.Tax.INCOME : null;
        c.option = 30;
        c.strength = strength;
        c.leader = leader;
        c.day = day;
        return c;
    }

    private void world() {
        command("gamemode spectator @a");
        look(new Vec3(X + 5.5, Y + 4.2, Z + 13), new Vec3(X - .5, Y + 2.6, Z));
        waitTicks(50);
        shot("svet/sien", "Trónna sieň: štátny stôl, súd, ústava a vlajky", "world", null, null);
        look(new Vec3(X - 1.5, Y + 3.2, Z + 13.4), new Vec3(X - 5.6, Y + 2.2, Z + 10));
        waitTicks(25);
        shot("svet/vlajka", "Vlajka na stožiari sa vlní", "world", null, null);
        String[] ids = {"state_desk", "judge_bench", "charter_stand", "state_flag", "ballot_box", "treasury", "archive", "globe", "alarm_bell", "map_table"};
        String[] names = {"Štátny stôl", "Sudcovský stolec", "Stojan s ústavou", "Štátna vlajka", "Volebná urna", "Štátna pokladnica", "Spisová skriňa", "Glóbus", "Poplašný zvon", "Mapový stôl"};
        BlockPos[] places = {DESK, BENCH, STAND, new BlockPos(X + 6, Y + 1, Z + 10), BALLOT, TREASURY, ARCHIVE, GLOBE, BELL, MAP};
        for (int i = 0; i < ids.length; i++) {
            Vec3 p = Vec3.atCenterOf(places[i]);
            double far = i == 3 ? 2 : 1;
            look(p.add(1.2 * far, 1.1, 1.9 * far), p.add(i == 3 ? .5 : 0, i == 3 ? .7 : .1, 0));
            waitTicks(25);
            shot("block/" + ids[i], names[i], "world", ids[i], null);
        }
        command("clear @a", "gamemode survival @a");
        for (String id : new String[]{"state_desk", "judge_bench", "charter_stand", "ballot_box", "treasury", "archive", "globe", "alarm_bell", "map_table", "state_flag 4", "state_seal"}) command("give @a realms_governance:" + id);
        waitTicks(10);
        client("inventár", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        waitTicks(20);
        shot("inventory", "Predmety modu v inventári", "inventory", null, null);
        client("zavrieť", mc -> mc.setScreen(null));
    }

    private void look(Vec3 eye, Vec3 at) {
        Vec3 v = at.subtract(eye);
        command(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Math.atan2(-v.x, v.z)), -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
    }

    private static ServerPlayer player(MinecraftServer srv) { return srv.getPlayerList().getPlayers().getFirst(); }

    private static StateScreen window(Minecraft mc) {
        if (mc.screen instanceof StateScreen s) return s;
        throw new IllegalStateException("Okno štátu nie je otvorené: " + mc.screen);
    }

    private static GovScreen screen(Minecraft mc) {
        if (mc.screen instanceof GovScreen s) return s;
        throw new IllegalStateException("Okno štátu nie je otvorené: " + mc.screen);
    }

    /** Otvorenie skutočným kliknutím na blok. */
    private void open(BlockPos pos) {
        command("tp @a " + (pos.getX() + .5) + " " + pos.getY() + " " + (pos.getZ() + 2.5) + " 180 30");
        waitTicks(10);
        client("otvoriť", mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        until("obrazovka", mc -> mc.screen instanceof StateScreen s && s.getMenu().view() != null);
        waitTicks(12);
    }

    private void close() {
        client("zavrieť", mc -> mc.player.closeContainer());
        waitTicks(5);
    }

    private void tab(int tab) {
        client("záložka " + tab, mc -> window(mc).selectTab(tab));
        waitTicks(5);
    }

    private void set(int article, int office, Form form, Flag flag, String name) {
        client("výber", mc -> screen(mc).show(article, office, form, flag, name));
        waitTicks(5);
    }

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
            RealmsGovernance.LOGGER.info("[review] {} kamera {} {} hráč {} {}", name, cam.position(), cam.entity(), mc.player.position(), mc.gameMode.getPlayerMode());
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
        root.addProperty("mod", RealmsGovernance.MODID);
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
            RealmsGovernance.LOGGER.error("[review] Nepodarilo sa zapísať captures.json", e);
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
            RealmsGovernance.LOGGER.error("[review] Snímanie zlyhalo", e);
            steps.clear();
            writeIndex(e.toString());
            mc.stop();
        }
    }
}

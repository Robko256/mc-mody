package sk.realms.religion.client.review;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.economy.client.HubScreen;
import sk.realms.economy.client.LedgerScreen;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.CompanyService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.VenueSite;
import sk.realms.elite.trial.Seat;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.world.GovService;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.world.CultService;

/**
 * Audit všetkých modov naraz (REVIEW_SCENE=audit): preklikne každú dlaždicu hlavného menu, každú záložku a každé tlačidlo v oknách za ňou.
 * Hlási mŕtve miesta, prekryté tlačidlá, chýbajúce preklady a výnimky; zápis {@code audit.txt} a snímky sú vo výstupe.
 * AUDIT_PART=menu len dlaždice a okná, bez skúšania tlačidiel; AUDIT_ONLY=firms,elite len tieto časti.
 */
final class AuditScene {
    private static final int BOX = 600;
    private final ReviewCapture c;
    private final Path out;
    private final List<String> report = new ArrayList<>();
    private final Set<String> pages = new HashSet<>();
    private final boolean press = !"menu".equals(System.getenv("AUDIT_PART"));
    private final List<String> only = System.getenv("AUDIT_ONLY") == null ? List.of() : List.of(System.getenv("AUDIT_ONLY").split(","));
    private final Set<String> told = new HashSet<>();
    private volatile String where = "";
    private Thread worker;
    private int shots, texts;

    AuditScene(ReviewCapture c, Path out) {
        this.c = c;
        this.out = out.resolve("audit");
    }

    // ---------------------------------------------------------------- svet

    void script() {
        c.client("preklady", mc -> watchLanguage());
        c.command("gamemode creative @a", "time set 5000", "setblock 300 -60 300 realms_civilization:town_hall[facing=south]", "setblock 303 -60 300 realms_civilization:warehouse[facing=south]", "tp @a 300.5 -60 306.5");
        c.waitTicks(40);
        // Čierna krabica: za oknami sa nič nehýbe, preto sa dá zistiť, či klik niečo zmenil.
        c.server(srv -> {
            for (BlockPos q : BlockPos.betweenClosed(BOX - 2, 100, BOX - 2, BOX + 2, 105, BOX + 2)) {
                boolean wall = Math.abs(q.getX() - BOX) == 2 || Math.abs(q.getZ() - BOX) == 2 || q.getY() == 100 || q.getY() == 105;
                srv.overworld().setBlock(q, (wall ? net.minecraft.world.level.block.Blocks.BLACK_CONCRETE : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
            }
        });
        c.server(srv -> srv.getCommands().performPrefixedCommand(ReviewCapture.player(srv).createCommandSourceStack(), "pretoc 3"));
        c.waitTicks(60);
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var eco = EconomyService.state(srv);
            eco.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, EconomyService.account(p).id(), 5_000_000, "review", null, EconomyService.day(srv), 0);
            int i = 0;
            for (CompanyType t : CompanyType.values()) {
                if (t.phase() != 1) continue;
                int at = i++;
                attempt("firma " + t, () -> firm(srv, p, t, at));
            }
            attempt("kasíno", () -> {
                sk.realms.economy.world.CasinoService.state(srv).founder = p.getUUID().toString();
                var site = VenueSite.buildNow(srv.overworld(), "kasino1", "casino:house", "Chrám Fortúny", p.getUUID().toString(), new BlockPos(1000, 20, 1600), Direction.SOUTH);
                if (!sk.realms.economy.world.CasinoService.state(srv).founded) sk.realms.economy.world.CasinoHouse.finish(srv.overworld(), site);
            });
            attempt("osada", () -> {
                Settlement s = CivilizationService.found(p, new BlockPos(300, -60, 300), 48);
                for (int k = 0; k < 12; k++) CivilizationService.devAddCitizen(srv, s, k * 2 % 11, Role.SETTLER);
            });
            attempt("štát", () -> {
                long day = EconomyService.day(srv);
                var state = GovService.realm(srv).found(p.getUUID(), p.getGameProfile().name(), "Horné Kráľovstvo", Constitution.of(Form.CONSTITUTIONAL_MONARCHY), Flag.of(Flag.Layout.CHEVRON, 2, 0, 1, Flag.Emblem.CROWN, 4), 300, -60, 300, 48, 60, day);
                eco.ledger().openAccount(state.account(), AccountKind.CITY, p.getUUID().toString(), state.name, day);
            });
            attempt("elita", () -> EliteService.appoint(p));
            attempt("kult", () -> ReviewCapture.check(CultService.found(p)));
        });
        c.waitTicks(60);
        c.server(srv -> srv.getCommands().performPrefixedCommand(ReviewCapture.player(srv).createCommandSourceStack(), "pretoc 7"));
        c.waitTicks(100);
        c.command("tick rate 80");
        c.forever(mc -> {
            if (worker == null) {
                worker = new Thread(this::crawl, "audit");
                worker.setDaemon(true);
                worker.start();
            }
            return !worker.isAlive();
        });
    }

    private void firm(MinecraftServer srv, ServerPlayer p, CompanyType t, int i) {
        var r = CompanyService.open(p, "Podnik " + (i + 1), t, true, "audit" + i);
        if (r == null || !r.ok()) throw new IllegalStateException(r == null ? "zákaz" : String.valueOf(r.refusal()));
        String id = r.company().id();
        var level = srv.overworld();
        BlockPos o = new BlockPos(1000 + i % 6 * 70, -60, 1000 + i / 6 * 70);
        var offers = VenueSite.offers(t);
        String counter = "minecraft:overworld|" + o.getX() + "|-60|" + o.getZ();
        if (!offers.isEmpty()) {
            var site = VenueSite.buildNow(level, offers.getFirst().id(), id, r.company().name(), p.getUUID().toString(), o, Direction.SOUTH);
            BlockPos at = VenueSite.counter(level, site);
            if (at != null) counter = "minecraft:overworld|" + at.getX() + "|" + at.getY() + "|" + at.getZ();
        }
        if (sk.realms.economy.commerce.ShopBook.sectors(t).isEmpty()) return;
        var s = CommerceService.state(srv);
        var ctx = FinanceService.ctx(srv);
        if (s.shops.shops.get(id) == null || s.shops.shops.get(id).places.isEmpty()) s.shops.open(ctx, id, counter);
        s.shops.stockUp(ctx, sk.realms.economy.config.CommerceConfig.rules(), s.shops.shops.get(id), s.live);
    }

    private void attempt(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            log("PRIPRAVA " + what + ": " + e);
            RealmsReligion.LOGGER.warn("[audit] príprava {}", what, e);
        }
    }

    // ---------------------------------------------------------------- prehliadka

    private void crawl() {
        try {
            for (Seat seat : Seat.values()) {
                if (seat.ordinal() > 0) {
                    CompletableFuture<Object> done = new CompletableFuture<>();
                    server(srv -> done.complete(Trial.play(ReviewCapture.player(srv), seat.ordinal())));
                    ticks(80);
                    if (!"NONE".equals(String.valueOf(done.join()))) log("CLEN " + seat + ": " + done.join());
                }
                hub("quests", -1);
                List<String> parts = on(mc -> {
                    List<String> ids = new ArrayList<>();
                    for (Object part : (List<?>) call(mc.screen, "parts")) ids.add((String) call(part, "id"));
                    return ids;
                });
                log("CASTI " + seat + " " + parts);
                if (!only.isEmpty()) parts = only.stream().filter(parts::contains).toList();
                for (String part : parts) {
                    if (seat.ordinal() > 0 && !part.equals("elite")) continue;
                    if (part.equals("firms")) hub("quests", -1);
                    int firms = part.equals("firms") ? on(mc -> ((HubScreen) mc.screen).getMenu().view().firms.size()) : 0;
                    if (firms == 0) tiles(seat, part, -1);
                    for (int f = 0; f < firms; f++) tiles(seat, part, f);
                }
            }
            for (int page : new int[] {HubScreen.ADVICE, HubScreen.MARKET}) if (only.isEmpty()) {
                Supplier<Boolean> open = () -> {
                    hub("quests", -1);
                    run(mc -> ((HubScreen) mc.screen).page(page));
                    ticks(4);
                    return true;
                };
                open.get();
                page("menu strana " + page, open, 0);
            }
        } catch (Throwable e) {
            log("PAD " + where + ": " + e);
            RealmsReligion.LOGGER.error("[audit] prehliadka spadla", e);
        }
        log("HOTOVO strán " + pages.size() + ", snímok " + shots + ", textov " + texts);
    }

    /** Všetky miesta na kliknutie v časti menu; čo otvorí okno, prejde sa celé. */
    private void tiles(Seat seat, String part, int firm) {
        String name = seat.ordinal() + "_" + part + (firm < 0 ? "" : "_" + firm);
        hub(part, firm);
        shot(name);
        geometry(name);
        List<double[]> spots = zones(true);
        if (spots.isEmpty()) log("PRAZDNE " + name);
        for (int i = 0; i < spots.size(); i++) {
            int at = i;
            where = name + "#" + i;
            // Horný riadok podnikov je pri každom podniku ten istý.
            if (firm > 0 && spots.get(i)[1] < spots.getLast()[1] && spots.get(i)[3] == spots.getFirst()[3] && spots.get(i)[1] == spots.getFirst()[1]) continue;
            int[][] before = {null};
            Supplier<Boolean> open = () -> {
                hub(part, firm);
                List<double[]> now = zones(true);
                if (at >= now.size()) return false;
                if (before[0] == null) before[0] = pixels();
                click(now.get(at));
                return settle();
            };
            if (!open.get() && same(before[0], pixels())) {
                log("MRTVA dlaždica " + where);
                continue;
            }
            if (on(mc -> mc.screen == null)) log("ZATVORILO " + where);
            else if (!on(mc -> mc.screen instanceof HubScreen)) window(where, open);
        }
    }

    private void window(String name, Supplier<Boolean> open) {
        if (!on(mc -> mc.screen instanceof FramedScreen<?>)) {
            log("INE " + name + " " + on(mc -> mc.screen.getClass().getSimpleName()));
            shot(name.replace('#', '_'));
            return;
        }
        int tabs = on(mc -> ((List<?>) call(mc.screen, "tabs")).size());
        int first = on(mc -> ((FramedScreen<?>) mc.screen).tab());
        page(name, open, first);
        for (int t = 0; t < tabs; t++) {
            int tab = t;
            if (t == first) continue;
            Supplier<Boolean> go = () -> {
                open.get();
                run(mc -> { if (mc.screen instanceof FramedScreen<?> s) s.selectTab(tab); });
                ticks(5);
                return true;
            };
            go.get();
            page(name, go, t);
        }
    }

    /** Jedna stránka okna: snímka, prekrytia a potom každé tlačidlo a miesto na kliknutie. */
    private void page(String name, Supplier<Boolean> open, int tab) {
        if (on(mc -> mc.screen == null)) return;
        String sign = sign();
        if (!pages.add(sign)) return;
        String id = name.replace('#', '_') + "_t" + tab;
        log("STRANA " + id + " " + sign);
        shot(id);
        geometry(id);
        if (!press) return;
        int n = Math.min(60, actions().size());
        java.util.Map<String, Integer> tried = new java.util.HashMap<>();
        for (int i = 0; i < n; i++) {
            // Okno sa otvára znova len vtedy, keď predošlý klik zmenil stránku.
            if (on(mc -> mc.screen == null) || !sign().equals(sign)) open.get();
            List<Action> all = actions();
            if (i >= all.size()) break;
            Action a = all.get(i);
            if (tried.merge(a.label, 1, Integer::sum) > 2) continue;
            where = id + " „" + a.label + "“";
            int[] before = pixels();
            Screen was = on(mc -> mc.screen);
            click(a.at);
            ticks(8);
            boolean open2 = on(mc -> mc.screen != null);
            if (open2 && on(mc -> mc.screen) == was && same(before, pixels())) log("MRTVE tlačidlo " + where);
            if (!open2) log("ZATVORILO " + where);
            else if (pages.add(sign())) {
                shot(id + "_a" + i);
                geometry(id + "_a" + i);
            }
        }
    }

    // ---------------------------------------------------------------- ovládanie

    private record Action(String label, double[] at) { }

    private List<Action> actions() {
        List<Action> out = on(mc -> {
            List<Action> all = new ArrayList<>();
            if (mc.screen == null) return all;
            for (var w : mc.screen.children()) {
                if (!(w instanceof AbstractWidget b) || w instanceof EditBox || !b.visible || !b.active) continue;
                if (w instanceof UiButton u && (u.kind() == UiButton.Kind.TAB || u.kind() == UiButton.Kind.DANGER || u.kind() == UiButton.Kind.CHOSEN)) continue;
                all.add(new Action(b.getMessage().getString(), new double[] {b.getX() + b.getWidth() / 2., b.getY() + b.getHeight() / 2.}));
            }
            return all;
        });
        int k = 0;
        // Dlhé mriežky (farby vlajky, cenník) stačí vyskúšať po začiatok.
        for (double[] z : zones(false)) if (k < 15) out.add(new Action("miesto " + k++, z));
        return out;
    }

    private void hub(String part, int firm) {
        for (int go = 0; go < 4; go++) {
            server(srv -> {
                ServerPlayer p = ReviewCapture.player(srv);
                if (p.isDeadOrDying()) return;
                if (p.level() != srv.overworld() || p.distanceToSqr(BOX + .5, 101, BOX + .5) > 9) p.teleportTo(srv.overworld(), BOX + .5, 101, BOX + .5, Set.of(), 0, 0, true);
                p.closeContainer();
                HubMenu.open(p);
            });
            boolean ok = await(60, mc -> mc.screen instanceof HubScreen s && s.getMenu().view() != null);
            if (!ok) continue;
            ticks(2);
            run(mc -> {
                if (!(mc.screen instanceof HubScreen s)) return;
                s.open(part);
                s.page(HubScreen.TILES);
                if (firm >= 0) s.pickFirm(firm);
            });
            ticks(3);
            if (on(mc -> mc.screen instanceof HubScreen)) return;
        }
        throw new IllegalStateException("Menu sa neotvorilo: " + part + ", obrazovka " + on(mc -> String.valueOf(mc.screen)));
    }

    /** Čaká, kým klik niečo otvorí; vráti, či sa zmenila obrazovka. */
    private boolean settle() {
        boolean moved = await(25, mc -> !(mc.screen instanceof HubScreen));
        ticks(moved ? 12 : 1);
        return moved;
    }

    private List<double[]> zones(boolean menu) {
        return on(mc -> {
            List<double[]> all = new ArrayList<>();
            if (!(mc.screen instanceof LedgerScreen<?> s)) return all;
            int left = (int) get(s, "leftPos"), top = (int) get(s, "topPos"), min = menu ? (int) get(s, "x0") : -10_000;
            for (Object z : (List<?>) get(s, "zones")) {
                int x = (int) call(z, "x"), y = (int) call(z, "y"), w = (int) call(z, "w"), h = (int) call(z, "h");
                if (x < min) continue;
                all.add(new double[] {left + x + w / 2., top + y + h / 2., w, h});
            }
            return all;
        });
    }

    private void click(double[] at) {
        run(mc -> {
            if (mc.screen == null) return;
            var e = new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(0, 0));
            mc.screen.mouseClicked(e, false);
            if (mc.screen != null) mc.screen.mouseReleased(e);
        });
    }

    /** Podpis stránky: trieda, záložka a nápisy na tlačidlách bez čísel. */
    private String sign() {
        return on(mc -> {
            StringBuilder b = new StringBuilder(mc.screen.getClass().getSimpleName());
            if (mc.screen instanceof FramedScreen<?> s) b.append('|').append(((Component) call(s, "heading")).getString());
            for (var w : mc.screen.children()) if (w instanceof AbstractWidget x && x.visible) b.append('|').append(x.getMessage().getString());
            return b.toString().replaceAll("[0-9]+", "0");
        });
    }

    private void geometry(String name) {
        List<String> bad = on(mc -> {
            List<String> all = new ArrayList<>();
            if (mc.screen == null) return all;
            List<AbstractWidget> w = new ArrayList<>();
            for (var x : mc.screen.children()) if (x instanceof AbstractWidget a && a.visible) w.add(a);
            for (int i = 0; i < w.size(); i++) {
                AbstractWidget a = w.get(i);
                if (a.getX() < 0 || a.getY() < 0 || a.getRight() > mc.screen.width || a.getBottom() > mc.screen.height) all.add("MIMO „" + a.getMessage().getString() + "“");
                for (int j = i + 1; j < w.size(); j++) {
                    AbstractWidget b = w.get(j);
                    int x = Math.min(a.getRight(), b.getRight()) - Math.max(a.getX(), b.getX()), y = Math.min(a.getBottom(), b.getBottom()) - Math.max(a.getY(), b.getY());
                    if (x > 1 && y > 1) all.add("PREKRYTIE „" + a.getMessage().getString() + "“ a „" + b.getMessage().getString() + "“ " + x + "×" + y);
                }
            }
            // Texty cez seba a texty, ktoré zasahujú do cudzieho tlačidla; okno sa kvôli tomu nakreslí ešte raz bokom.
            var render = new net.minecraft.client.renderer.state.gui.GuiRenderState();
            net.neoforged.neoforge.client.ClientHooks.drawScreen(mc.screen, new net.minecraft.client.gui.GuiGraphicsExtractor(mc, render, -100, -100), -100, -100, 0);
            List<ScreenRectangle> at = new ArrayList<>();
            List<String> text = new ArrayList<>();
            render.forEachText(t -> {
                StringBuilder b = new StringBuilder();
                t.text.accept((i, style, code) -> {
                    b.appendCodePoint(code);
                    return true;
                });
                ScreenRectangle r = t.bounds();
                if (r == null || b.toString().isBlank()) return;
                at.add(r);
                text.add(b.toString());
            });
            texts += text.size();
            for (int i = 0; i < at.size(); i++) {
                ScreenRectangle a = at.get(i);
                if (a.left() < -1 || a.top() < -1 || a.right() > mc.screen.width + 1 || a.bottom() > mc.screen.height + 1) all.add("TEXT MIMO „" + text.get(i) + "“");
                for (int j = i + 1; j < at.size(); j++) {
                    ScreenRectangle o = a.intersection(at.get(j));
                    if (o != null && o.width() > 2 && o.height() * 5 > 2 * Math.min(a.height(), at.get(j).height())) all.add("TEXT CEZ TEXT „" + text.get(i) + "“ a „" + text.get(j) + "“ " + o.width() + "×" + o.height());
                }
                for (AbstractWidget x : w) {
                    ScreenRectangle o = a.intersection(x.getRectangle());
                    if (o != null && o.width() > 2 && o.height() > 1 && o.height() < a.height()) all.add("TEXT CEZ TLAČIDLO „" + text.get(i) + "“ a „" + x.getMessage().getString() + "“ " + o.width() + "×" + o.height());
                }
            }
            return all;
        });
        for (String s : bad) if (told.add(s)) log(s + " v " + name);
    }

    // ---------------------------------------------------------------- vlákna a obraz

    private <T> T on(Function<Minecraft, T> f) {
        Minecraft mc = Minecraft.getInstance();
        return mc.submit(() -> f.apply(mc)).join();
    }

    private void run(java.util.function.Consumer<Minecraft> f) {
        on(mc -> {
            f.accept(mc);
            return true;
        });
    }

    private void server(java.util.function.Consumer<MinecraftServer> f) {
        MinecraftServer s = Minecraft.getInstance().getSingleplayerServer();
        s.submit(() -> f.accept(s)).join();
    }

    private void ticks(int n) {
        long from = c.now();
        while (c.now() - from < n) sleep();
    }

    private boolean await(int max, Function<Minecraft, Boolean> f) {
        long from = c.now();
        while (!on(f)) {
            if (c.now() - from > max) return false;
            sleep();
        }
        return true;
    }

    private static void sleep() {
        try {
            Thread.sleep(8);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private NativeImage image() {
        CompletableFuture<NativeImage> f = new CompletableFuture<>();
        ticks(2);
        run(mc -> Screenshot.takeScreenshot(mc.getMainRenderTarget(), f::complete));
        return f.join();
    }

    private int[] pixels() {
        try (NativeImage i = image()) {
            int[] all = new int[i.getWidth() / 2 * (i.getHeight() / 2)];
            for (int y = 0, n = 0; y < i.getHeight() / 2; y++) for (int x = 0; x < i.getWidth() / 2; x++) all[n++] = i.getPixel(x * 2, y * 2);
            return all;
        }
    }

    private static boolean same(int[] a, int[] b) {
        if (a.length != b.length) return false;
        int n = 0;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i] && ++n > 6) return false;
        return true;
    }

    private void shot(String name) {
        try (NativeImage i = image()) {
            Files.createDirectories(out);
            i.writeToFile(out.resolve(name + ".png"));
            shots++;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private synchronized void log(String line) {
        report.add(line);
        RealmsReligion.LOGGER.info("[audit] {}", line);
        try {
            Files.createDirectories(out);
            Files.write(out.resolve("audit.txt"), report);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- odraz (len vývojová scéna)

    private static Object get(Object o, String name) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                // vyššia trieda
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException(o.getClass() + "." + name);
    }

    private static Object call(Object o, String name) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name);
                m.setAccessible(true);
                return m.invoke(o);
            } catch (NoSuchMethodException e) {
                // vyššia trieda
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException(o.getClass() + "." + name + "()");
    }

    /** Každý pýtaný kľúč REALMS bez prekladu sa raz zapíše. */
    private void watchLanguage() {
        Language real = Language.getInstance();
        Set<String> seen = ConcurrentHashMap.newKeySet();
        Language spy = new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                if (key.contains("realms_") && !real.has(key) && seen.add(key)) log("PREKLAD chýba " + key + " pri " + where);
                return real.getOrDefault(key, fallback);
            }

            @Override public boolean has(String key) { return real.has(key); }
            @Override public boolean isDefaultRightToLeft() { return real.isDefaultRightToLeft(); }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return real.getVisualOrder(text); }
            @Override public Map<String, String> getLanguageData() { return real.getLanguageData(); }
            @Override public @org.jspecify.annotations.Nullable Component getComponent(String key) { return real.getComponent(key); }
        };
        Language.inject(spy);
        try {
            Method m = I18n.class.getDeclaredMethod("setLanguage", Language.class);
            m.setAccessible(true);
            m.invoke(null, spy);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}

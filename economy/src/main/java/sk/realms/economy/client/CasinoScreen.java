package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.casino.Plain.Say;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.View;

/**
 * Okná kasína (docs/economy/59): štyri hry, recepcia a kancelária zakladateľa. Pri každom percente stojí veta, čo číslo znamená v eurách
 * alebo v počte hier, a prirovnanie ({@link Plain}).
 */
public abstract class CasinoScreen extends LedgerScreen<CasinoMenu> {
    protected static final int GOLD = 0xFFE8B84A, CARD_RED = 0xFFC8202A, CARD_BLACK = 0xFF17131A, POCKET_RED = 0xFFC22836, POCKET_BLACK = 0xFF1A161E, POCKET_ZERO = 0xFFC4922A;
    protected static final Identifier SUITS = art("suits"), SIGNS = art("signs"), WHEEL = art("wheel");
    private static final String[] RANKS = {"2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A"};

    protected CasinoScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "casino"); }

    public static CasinoScreen create(CasinoMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case ROULETTE -> new RouletteScreen(menu, inventory, title);
            case SLOTS -> new SlotsScreen(menu, inventory, title);
            case BLACKJACK -> new BlackjackScreen(menu, inventory, title);
            case POKER -> new PokerScreen(menu, inventory, title);
            case DESK -> new CasinoDeskScreen(menu, inventory, title);
            case OWNER -> new CasinoOwnerScreen(menu, inventory, title);
        };
    }

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/casino/" + name + ".png"); }

    protected abstract void draw(GuiGraphicsExtractor g, int tab, View v);

    protected abstract void widgets(int tab, View v);

    protected View view() { return menu.view(); }

    @Override protected Skin skin() { return Skin.CASINO; }
    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected void widgets(int tab) { widgets(tab, view()); }
    @Override protected void drawLoaded(GuiGraphicsExtractor g, int tab) { draw(g, tab, view()); }
    @Override protected Component subtitle() { return tr("name"); }

    @Override
    protected Status message() {
        View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    protected void send(int action, String id, int a, long amount) {
        ClientPacketDistributor.sendToServer(new CasinoRequest(menu.containerId, action, id, a, amount));
    }

    /** Meno zo servera; {@code #kľúč} je magnát. */
    protected static String who(String name) { return name.startsWith("#") ? I18n.get(name.substring(1)) : name; }

    // ---------------------------------------------------------------- číslo ľudskou rečou

    /** Karta s vetou, čo číslo znamená, a prirovnaním pod ňou; vráti spodok. */
    /** Tisíce s medzerou ako všade v hre. */
    private static Object[] nice(List<Object> args) { return args.stream().map(a -> a instanceof Long n ? money(n).replace(" €", "").replace("\u00a0€", "") : a).toArray(); }

    protected int say(GuiGraphicsExtractor g, Say s, int x, int y, int w) {
        int color = s.warn() ? Ui.RED : GOLD, h = Ui.wrap(g, font, Ui.in(Ui.BOLD, tr("plain." + s.key(), nice(s.args()))), x + 7, y, w - 7, Ui.INK, 2);
        h += Ui.wrap(g, font, tr("plain." + s.like(), nice(s.likeArgs())), x + 7, y + h, w - 7, Ui.INK_SOFT, 4);
        g.fill(x, y - 1, x + 2, y + h - 1, color);
        return y + h;
    }

    /** V kasíne je aj dobrá správa zlatá, nie zelená. */
    @Override protected int okColor() { return GOLD; }

    // ---------------------------------------------------------------- karty

    protected void playingCard(GuiGraphicsExtractor g, int card, int x, int y) {
        g.fill(x - 1, y + 1, x + 33, y + 47, 0x60000000);
        g.fill(x, y, x + 32, y + 46, 0xFFF7F0DF);
        if (card < 0) {
            g.fill(x + 2, y + 2, x + 30, y + 44, 0xFF6E1626);
            for (int r = 0; r < 10; r++) for (int c = r % 2; c < 7; c += 2) g.fill(x + 2 + c * 4, y + 3 + r * 4, x + 6 + c * 4, y + 7 + r * 4, 0xFFC4922A);
            return;
        }
        int suit = card % 4;
        g.text(font, Ui.in(Ui.TITLE, RANKS[card / 4]), x + 3, y + 3, suit % 2 == 0 ? CARD_RED : CARD_BLACK, false);
        g.blit(SUITS, x + 7, y + 21, x + 25, y + 39, suit / 4F, (suit + 1) / 4F, 0, 1);
    }

    /** Rad kariet; keď ich je veľa, prekrývajú sa. */
    protected void hand(GuiGraphicsExtractor g, List<Integer> cards, int slots, int x, int y) {
        int n = Math.max(cards.size(), slots), step = n < 2 ? 0 : Math.min(36, (PW - 32) / (n - 1));
        for (int i = 0; i < n; i++) playingCard(g, i < cards.size() ? cards.get(i) : -1, x + i * step, y);
    }

    protected static String rank(int card) { return RANKS[card / 4]; }

    private static final int SIGN_COUNT = sk.realms.economy.casino.Odds.SYMBOLS.size();

    protected static void sign(GuiGraphicsExtractor g, int i, int x, int y, int size) { g.blit(SIGNS, x, y, x + size, y + size, i / (float) SIGN_COUNT, (i + 1) / (float) SIGN_COUNT, 0, 1); }

    // ================================================================ hry pri stole

    /** Spoločné veci hry: stávka, história a pravidlá. */
    protected abstract static class Table extends CasinoScreen {
        private long stake = -1;

        Table(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

        /** Prvá záložka je hra, ďalšie pravidlá a posledné hry. */
        abstract void game(GuiGraphicsExtractor g, View v);

        abstract void gameWidgets(View v);

        abstract String played(CasinoState.Played p);

        @Override
        protected List<Component> tabs() { return List.of(tr("game." + menu.kind().key()), tr("tab.rules"), tr("tab.mine")); }

        @Override
        protected Component subtitle() {
            return loaded() ? Component.empty().append(tr("name")).append(" · ").append(Component.translatable(Section.values()[view().section].key())) : super.subtitle();
        }

        @Override protected Component tr(String key, Object... args) { return super.tr(key, args); }

        @Override
        protected List<Chip> chips() {
            if (!loaded()) return List.of();
            List<Chip> out = new ArrayList<>(List.of(new Chip(tr("chips", money(chipsShown())), Ui.HEADER_TEXT)));
            int luck = view().luck;
            if (luck != 0) out.add(new Chip(tr(luck > 0 ? "lucky" : "unlucky", Math.abs(luck)), luck > 0 ? GOLD : Ui.RED));
            return out;
        }

        /** Žetóny hore; kým sa točí, neprezradia výsledok. */
        long chipsShown() { return view().chips; }

        boolean shut() { return !view().shut.isEmpty(); }

        long stake() {
            long typed = amount();
            return typed > 0 ? typed : stake;
        }

        /** Tri rýchle stávky a pole na vlastnú; {@code y} je riadok tlačidiel. */
        void stakes(View v, int y) {
            long[] some = LongStream.of(Math.max(v.min, v.max / 10), Math.max(v.min, v.max / 2), v.max).distinct().toArray();
            if (stake < v.min || stake > v.max) stake = some[0];
            int w = (PW - 52) / some.length;
            for (int i = 0; i < some.length; i++) {
                long s = some[i];
                button(RX0 + i * w, y, w - 3, 15, Component.literal(money(s)), s == stake && typed.isEmpty() ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> pick(() -> stake = s)).skin(skin());
            }
            amountBox(RX1 - 50, y, 50, 9);
            box.setHint(Ui.hint(tr("other")));
        }

        @Override
        protected void widgets(int tab, View v) { if (tab == 0) gameWidgets(v); }

        @Override
        protected void draw(GuiGraphicsExtractor g, int tab, View v) {
            if (tab == 0) {
                game(g, v);
                return;
            }
            if (tab == 1) {
                String k = "rules." + menu.kind().key();
                Ui.wrap(g, font, tr(k), LX0, Ui.TOP, PW, Ui.INK, 13);
                rules(g, v);
                return;
            }
            if (v.played.isEmpty()) {
                empty(g, tr("mine.empty"));
                return;
            }
            long sum = 0;
            for (int i = 0; i < v.played.size(); i++) {
                CasinoState.Played p = v.played.get(i);
                long got = p.won() - p.stake();
                sum += got;
                kv(g, Component.literal(played(p)), signed(got), LX0, LX1, Ui.TOP + i * 12, got > 0 ? GOLD : got < 0 ? Ui.RED : Ui.INK_SOFT);
            }
            label(g, tr("mine.sum", v.played.size()), RX0, Ui.RTOP);
            Ui.big(g, font, signed(sum), RX0, 34, PW, sum > 0 ? GOLD : sum < 0 ? Ui.RED : Ui.INK);
            Ui.wrap(g, font, tr(sum > 0 ? "mine.up" : sum < 0 ? "mine.down" : "mine.same"), RX0, 60, PW, Ui.INK_SOFT, 4);
        }

        /** Pravá strana pravidiel: koľko tu hosť nechá. */
        void rules(GuiGraphicsExtractor g, View v) {
            label(g, tr("rules.cost"), RX0, Ui.RTOP);
            if (menu.kind() == CasinoMenu.Kind.POKER) {
                Ui.big(g, font, percent(v.back), RX0, 34, PW, Ui.INK);
                say(g, new Say("rake_guest", List.of(Plain.num(v.back / 100.0)), "rake_like", List.of(), false), RX0, 62, PW);
                return;
            }
            Ui.big(g, font, percent(v.back), RX0, 34, PW, Ui.INK);
            Ui.text(g, font, tr("rules.back"), RX0, 54, PW, Ui.INK_SOFT);
            say(g, Plain.cost(v.back, v.plain), RX0, 72, PW);
        }

        /** Zatvorený stôl: prečo tu hráč nemôže hrať. */
        void closed(GuiGraphicsExtractor g, View v, int y) {
            Ui.wrap(g, font, Component.translatable(v.shut, money(v.shutAmount)), RX0, y, PW, Ui.RED, 5);
        }

        void result(GuiGraphicsExtractor g, Component head, long won, long stake, int y) {
            long got = won - stake;
            label(g, head, RX0, y);
            Ui.big(g, font, signed(got), RX0, y + 10, PW, got > 0 ? GOLD : got < 0 ? Ui.RED : Ui.INK);
        }
    }
}

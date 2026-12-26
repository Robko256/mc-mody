package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;

/**
 * Dlaždice hlavného menu pre okná ďalších modov (docs/economy/58). Mod pri štarte klienta pridá časť menu ({@link #section}) a ku každému
 * oknu, ktoré na serveri prihlásil cez {@link sk.realms.economy.world.HubService#add}, jeho stránky ({@link #window}); každá stránka je dlaždica na jeden klik.
 */
public final class HubPages {
    /** Časť menu v ľavom stĺpci; {@code order} určuje poradie, Economy má 0 až 3. */
    public record Section(String id, String name, Identifier icon, Skin skin, int order) { }

    /** Stránka okna: {@code name} = kľúč prekladu, {@code go} ju v otvorenom okne vyberie. */
    public record Page(String name, Identifier icon, Consumer<FramedScreen<?>> go) { }

    /** Okno a jeho stránky. */
    public static final class Window {
        final String entry, section;
        final Identifier icon;
        final List<Page> pages = new ArrayList<>();
        boolean portrait, card, named;

        private Window(String entry, String section, Identifier icon) {
            this.entry = entry;
            this.section = section;
            this.icon = icon;
        }

        /** Stránka je záložka okna v poradí, v akom ju pridáš. */
        public Window tab(String name, Identifier icon) {
            int at = pages.size();
            return page(name, icon, s -> s.selectTab(at));
        }

        public Window page(String name, Identifier icon, Consumer<FramedScreen<?>> go) {
            pages.add(new Page(name, icon, go));
            return this;
        }

        /** Prvá stránka je veľká dlaždica so skutočnou postavou hráča. */
        public Window portrait() {
            portrait = true;
            return this;
        }

        /** Dlaždice nesú pod názvom meno okna (keď je v časti viac okien s rovnakými stránkami). */
        public Window named() {
            named = true;
            return this;
        }

        /** Okno je jedna karta so zoznamom stránok (keď ich má časť menu veľa). */
        public Window card() {
            card = true;
            return this;
        }
    }

    private static final List<Section> SECTIONS = new CopyOnWriteArrayList<>();
    private static final List<Window> WINDOWS = new CopyOnWriteArrayList<>();

    private HubPages() {
    }

    public static void section(String id, String name, Identifier icon, Skin skin, int order) { SECTIONS.add(new Section(id, name, icon, skin, order)); }

    public static Window window(String entry, String section, Identifier icon) {
        Window w = new Window(entry, section, icon);
        WINDOWS.add(w);
        return w;
    }

    /** Spoločná ikona menu z {@code tools/art/menu/ikony.py}. */
    public static Identifier icon(String name) { return Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/menu/" + name + ".png"); }

    /** Textúra predmetu ako ikona. */
    public static Identifier item(String mod, String name) { return Identifier.fromNamespaceAndPath(mod, "textures/item/" + name + ".png"); }

    private static volatile String home = "";

    /** Kto túto časť vidí, tomu sa hlavné menu otvára na nej (zakladateľovi Elity na Elite). */
    public static void home(String section) { home = section; }

    static String home() { return home; }

    static List<Section> sections() { return SECTIONS.stream().sorted(Comparator.comparingInt(Section::order)).toList(); }

    static List<Window> windows(String section) { return WINDOWS.stream().filter(w -> w.section.equals(section)).toList(); }

    static @Nullable Window window(String entry) {
        for (Window w : WINDOWS) if (w.entry.equals(entry)) return w;
        return null;
    }
}

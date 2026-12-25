package sk.realms.elite.architect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Refusal;
import sk.realms.elite.architect.Architect.Trace;
import sk.realms.elite.architect.ArchitectNetwork.Action;

/** Okno Architekta bez slotov: mysle, ktoré pozná, spomienky a skladanie snov. Údaje dostane len on. */
public class ArchitectMenu extends AbstractContainerMenu {
    public static final int HEAD = 0, MEMORIES = 1, DREAMS = 2;

    public static final class Row {
        public String id = "", name = "";
        /** Najsilnejšia emócia (−1 = žiadna), jej sila a odpor v %. */
        public int emotion = -1, level, resistance;
        public boolean dreams, touched;
    }

    public static final class Feel {
        public int emotion, level;
        /** Vnútila ju iná moc; koho sa týka a čo ju spôsobilo. */
        public boolean held;
        public String who = "", cause = "";
    }

    public static final class Memo {
        public int id, weight;
        public long ago;
        public String key = "", who = "";
        /** Vložil ju Architekt alebo iná moc; je zamknutá. */
        public boolean altered, locked;
        public int left;
    }

    /** Vybraná myseľ do hĺbky. */
    public static final class Inside {
        public int age;
        public boolean female, owned, tuned, lock, plant;
        public String role = "", place = "", master = "";
        public int[] traits = new int[Trait.values().length];
        public List<Feel> feelings = new ArrayList<>();
        public List<Memo> memories = new ArrayList<>();
        public List<String> tieNames = new ArrayList<>();
        public List<Integer> tieTrust = new ArrayList<>();
        /** Čo sa mu bude snívať samo od seba a čo mu Architekt vložil (−1 = nič). */
        public int dream, laid = -1;
        /** Ako silno by naňho rozostavaný sen pôsobil a či je mu jeho motív blízky. */
        public int force;
        public boolean close;
        public int neighbours;
    }

    public static final class View {
        public boolean mine, ok;
        public int tab, selected, command, draft, cityWait;
        public long visited, built;
        public String chosen = "", message = "";
        public String[] args = {};
        public List<Row> minds = new ArrayList<>();
        public @Nullable Inside inside;
    }

    private int tab;
    private @Nullable View view;

    public ArchitectMenu(int containerId) { super(ArchitectContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) { open(sp, HEAD); }

    static void open(ServerPlayer sp, int tab) {
        if (!ArchitectService.is(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ArchitectMenu(id), Component.translatable("container.realms_elite.architect")));
        if (!(sp.containerMenu instanceof ArchitectMenu m)) return;
        m.tab = tab;
        m.send(sp, Refusal.NONE, "");
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    void handle(ServerPlayer sp, Action action, int number, String text) {
        if (!ArchitectService.is(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Architect a = ArchitectService.architect(server);
        String done = "", who = a.chosen;
        Refusal r;
        switch (action) {
            case SELECT -> r = Psyche.select(sp, number);
            case COMMAND -> {
                a.command = Command.of(number);
                r = Refusal.NONE;
            }
            case CHOOSE -> {
                r = a.minds.contains(text) ? Refusal.NONE : Refusal.UNKNOWN;
                if (r == Refusal.NONE) a.chosen = text;
            }
            case FORGET -> {
                r = a.minds.remove(who) ? Refusal.NONE : Refusal.EMPTY;
                a.chosen = a.minds.isEmpty() ? "" : a.minds.getFirst();
            }
            case DREAM -> {
                a.draft = Dream.of(number).number();
                r = Refusal.NONE;
            }
            case LAY -> {
                r = who.isEmpty() ? Refusal.EMPTY : ArchitectService.lay(sp, UUID.fromString(who), Dream.of(a.draft));
                done = "done.lay";
            }
            case CITY -> {
                int n = who.isEmpty() ? 0 : ArchitectService.layCity(sp, UUID.fromString(who), Dream.of(a.draft));
                r = n > 0 ? Refusal.NONE : who.isEmpty() ? Refusal.EMPTY : Refusal.COOLDOWN;
                done = "done.city";
            }
            case TUNE_UP, TUNE_DOWN, LOCK, UNLOCK, PLANT -> {
                r = change(sp, a, who, action, number, text);
                done = "done." + action.name().toLowerCase(java.util.Locale.ROOT);
            }
            default -> {
                return;
            }
        }
        ArchitectService.dirty(server);
        ArchitectService.hud(sp);
        send(sp, r, done);
    }

    /** Zásah do vybranej mysle. Meniť sa dá len to, čo človek naozaj cíti a pamätá si. */
    private static Refusal change(ServerPlayer sp, Architect a, String who, Action action, int number, String text) {
        MinecraftServer server = sp.level().getServer();
        if (who.isEmpty()) return Refusal.EMPTY;
        UUID id = UUID.fromString(who);
        if (Folk.find(server, id) == null) return Refusal.NO_MIND;
        if (ArchitectService.owned(server, id)) return Refusal.OWNED;
        long day = Minds.day(server);
        boolean free = sp.getAbilities().instabuild;
        Refusal r = switch (action) {
            case TUNE_UP, TUNE_DOWN -> {
                if (number < 0 || number >= Emotion.values().length) yield Refusal.UNKNOWN;
                Emotion e = Emotion.values()[number];
                if (Minds.of(server, id).feelings.stream().noneMatch(f -> f.emotion == e && !f.held(day))) yield Refusal.UNKNOWN;
                if (!a.once("tune", who, day) && !free) yield Refusal.TODAY;
                yield Architect.tune(Minds.edit(server, id), e, action == Action.TUNE_UP, day) ? Refusal.NONE : Refusal.UNKNOWN;
            }
            case LOCK -> a.lock(who, Minds.edit(server, id), number, day);
            case UNLOCK -> {
                Trace t = a.traces.stream().filter(x -> x.who.equals(who) && (x.locked == null ? x.memory : x.locked.id) == number).findFirst().orElse(null);
                if (t == null) yield Refusal.UNKNOWN;
                a.undo(t, Minds.edit(server, id), day);
                yield Refusal.NONE;
            }
            default -> {
                if (number < 0 || number >= Architect.FALSE.length) yield Refusal.UNKNOWN;
                Minds.Guise me = Minds.guise(sp);
                String about = text.isEmpty() ? me.id() : text;
                Folk.Person p = text.isEmpty() ? null : a.minds.contains(text) ? Folk.find(server, UUID.fromString(text)) : null;
                if (!text.isEmpty() && p == null) yield Refusal.UNKNOWN;
                if (!free && a.today.getOrDefault("plant/", -1L) >= day) yield Refusal.TODAY;
                Refusal x = a.plant(who, Minds.edit(server, id), Architect.FALSE[number], about, p == null ? me.name() : p.name(), day);
                if (x == Refusal.NONE) a.once("plant", "", day);
                yield x;
            }
        };
        if (r == Refusal.NONE) a.changed = true;
        return r;
    }

    private void send(ServerPlayer sp, Refusal r, String done) {
        View v = view(sp);
        v.tab = tab;
        v.ok = r == Refusal.NONE;
        v.message = v.ok ? done.isEmpty() ? "" : "realms_elite.architect." + done : "realms_elite.architect." + ArchitectService.key(r);
        ArchitectNetwork.send(sp, new ArchitectNetwork.Snapshot(containerId, ArchitectNetwork.GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        Architect a = ArchitectService.architect(server);
        v.mine = a.is(sp.getUUID());
        if (!v.mine) return v;
        long day = Minds.day(server);
        v.selected = a.selected.ordinal();
        v.command = a.command.ordinal();
        v.draft = a.draft;
        v.visited = a.visited;
        v.built = a.built;
        v.cityWait = a.city < 0 || sp.getAbilities().instabuild ? 0 : (int) Math.max(0, Architect.CITY_DAYS - (day - a.city));
        for (String who : new ArrayList<>(a.minds)) {
            UUID id = UUID.fromString(who);
            Folk.Person p = Folk.find(server, id);
            if (p == null) {
                a.gone(who);
                continue;
            }
            Mind m = Minds.of(server, id);
            Mind.Feeling f = m.strongest(day);
            Row r = new Row();
            r.id = who;
            r.name = p.name();
            r.emotion = f == null ? -1 : f.emotion.ordinal();
            r.level = f == null ? 0 : (int) Math.round(f.at(day));
            Folk.Where w = Folk.where(server, id);
            r.resistance = w != null && w.body() instanceof LivingEntity b ? ArchitectService.resistance(b) : Architect.resistance(id, m, day, sp.level().isDarkOutside(), false);
            r.dreams = a.dreams.containsKey(who);
            r.touched = ArchitectService.touched(server, id);
            v.minds.add(r);
        }
        if (!a.minds.contains(a.chosen)) a.chosen = a.minds.isEmpty() ? "" : a.minds.getFirst();
        v.chosen = a.chosen;
        if (!a.chosen.isEmpty()) v.inside = inside(sp, a, UUID.fromString(a.chosen), day);
        return v;
    }

    private static Inside inside(ServerPlayer sp, Architect a, UUID id, long day) {
        MinecraftServer server = sp.level().getServer();
        String who = id.toString();
        Folk.Person p = Folk.find(server, id);
        Mind m = Minds.of(server, id);
        Inside in = new Inside();
        in.age = p.age();
        in.female = p.female();
        if (!p.roles().isEmpty()) {
            in.role = p.roles().getFirst().key();
            in.place = p.roles().getFirst().place();
        }
        in.owned = m.grip != null;
        in.tuned = a.today.getOrDefault("tune/" + who, -1L) >= day && !sp.getAbilities().instabuild;
        in.lock = a.trace(who, true) != null;
        in.plant = a.trace(who, false) != null;
        for (Trait t : Trait.values()) in.traits[t.ordinal()] = m.trait(id, t);
        for (Mind.Feeling f : m.felt(day)) {
            if (in.feelings.stream().anyMatch(x -> x.emotion == f.emotion.ordinal())) continue;
            Feel x = new Feel();
            x.emotion = f.emotion.ordinal();
            x.level = (int) Math.round(f.at(day));
            x.held = f.held(day);
            x.who = f.who;
            x.cause = f.cause;
            in.feelings.add(x);
        }
        for (Mind.Memory x : m.memories) in.memories.add(memo(x, day, false, a, who));
        Trace locked = a.trace(who, true);
        if (locked != null) in.memories.add(memo(locked.locked, day, true, a, who));
        in.memories.sort(Comparator.comparing((Memo x) -> !x.locked).thenComparing(x -> !x.altered).thenComparingLong(x -> x.ago));
        m.ties.values().stream().filter(t -> !t.who.isEmpty()).sorted(Comparator.comparingInt(t -> -Math.abs(t.trust))).limit(4).forEach(t -> {
            in.tieNames.add(t.who);
            in.tieTrust.add(t.trust);
        });
        in.dream = Dream.natural(id, m, day).number();
        in.laid = a.dreams.getOrDefault(who, -1);
        Dream d = Dream.of(a.draft);
        in.force = d.force(m, day);
        in.close = d.close(m, day);
        in.neighbours = Math.min(Architect.CITY, sk.realms.elite.world.Influence.neighbours(server, id).size());
        return in;
    }

    private static Memo memo(Mind.Memory x, long day, boolean locked, Architect a, String who) {
        Memo o = new Memo();
        o.id = x.id;
        o.key = x.key;
        o.who = x.who;
        o.weight = x.weight;
        o.ago = Math.max(0, day - x.day);
        o.altered = x.altered;
        o.locked = locked;
        Trace t = a.trace(who, locked);
        if (t != null && (locked || t.memory == x.id)) o.left = (int) Math.max(0, t.until - day);
        return o;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

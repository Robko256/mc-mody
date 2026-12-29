package sk.realms.elite.reign;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Offer;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.supreme.SupremeService;
import sk.realms.elite.world.EliteService;

/** Okno moci zakladateľa: ľudia sveta, ponuka moci, služobníci a stvorenie bytosti. Bez slotov, o všetkom rozhoduje server. */
public class ReignMenu extends AbstractContainerMenu {
    private static final int FOUND = 60;

    public enum Action { SEARCH, PICK, ENTER, TRAVEL, PROJECT, SEEN, HOME, BACK, SWAY, OFFER, SELECT, ORDER, DRIVE, COME, DEPUTY, END, PURPOSE, WAKE, RESTORE, INSIDE, FREE, ERASE, COLLECT, PLAY, RIVAL }

    /** Človek v moci amoka alebo firma, ktorú môže Butler ničiť. */
    public static final class Held {
        public String id = "", name = "";
        public int n;
        public boolean held, player;
    }

    /** Riadok v zozname ľudí; {@code servant} &gt; 0 = už patrí zakladateľovi. */
    public static final class Row {
        public String id = "", name = "", role = "", place = "";
        public int emotion = -1, level, servant;
        public boolean player;
    }

    public static final class Detail {
        public Row row = new Row();
        public int age, wealth, standing;
        /** Vie sa, kde práve je. */
        public boolean placed, adult;
        public List<Integer> traits = new ArrayList<>();
        /** Emócia, sila a voči komu. */
        public List<Integer> emotions = new ArrayList<>(), levels = new ArrayList<>();
        public List<String> about = new ArrayList<>();
        /** Ako veľmi sa ktorá podoba hodí k jeho krivde (%), ako by na ňu odpovedal a prečo. */
        public List<Integer> fits = new ArrayList<>(), verdicts = new ArrayList<>();
        public List<List<String>> reasons = new ArrayList<>();
    }

    public static final class Slot {
        /** Kto je v moci amoka, u Butlera cudzie firmy; koho alebo čo si práve vybral. */
        public List<Held> people = new ArrayList<>();
        public String told = "";
        public int id, form, look, stage, age, size, nature, akuma, order, health, down, left, freedom, until, anchor, blocks, senti, progress, count, holds;
        public boolean being, magic, driven, female, once, held, purpose, halted, ultra;
        public String name = "", target = "", deputy = "";
        public int[] rest = {};
        public List<Integer> memories = new ArrayList<>();
        public List<String> keys = new ArrayList<>(), whos = new ArrayList<>();
    }

    public static final class View {
        public List<Row> rows = new ArrayList<>();
        public @Nullable Detail detail;
        public List<Slot> slots = new ArrayList<>();
        /** Cieľ rozkazov: vybraný človek, alebo tvor, na ktorého sa zakladateľ pozeral pri otvorení. */
        public String aim = "", message = "", who = "";
        public boolean ok, magic, away, projecting;
        public int seen, moths, living, select, tab = -1;
        /** 1 + akuma, ktorý vznikne z tvora, na ktorého Argos ukázal, a akumovia, ktorých už má. */
        public int beast;
        public List<Integer> taken = new ArrayList<>();
        /** Bloky, ktoré sa dajú vrátiť, a tie, ktoré sa už vracajú. */
        public int ruins, mending;
    }

    private static final Gson GSON = new Gson();
    private @Nullable View view;
    private String text = "", person = "", aim = "", aimName = "";
    private int emotion = -1, select, tab = -1;

    public ReignMenu(int containerId) { super(ReignContent.MENU.get(), containerId); }

    /** Otvorí okno; na koho sa zakladateľ práve pozerá, toho má rovno vybraného. */
    public static void open(ServerPlayer sp) { open(sp, null); }

    static void open(ServerPlayer sp, @Nullable Servant at) {
        if (!EliteService.acting(sp)) return;
        LivingEntity seen = at == null ? Possession.target(sp, 48) : null;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ReignMenu(id), Component.translatable("container.realms_elite.reign")));
        if (!(sp.containerMenu instanceof ReignMenu m)) return;
        Servant s = at != null ? at : seen == null ? null : ReignService.of(seen);
        if (s != null) {
            m.select = s.id;
            m.tab = 2;
        } else if (seen != null) {
            UUID who = seen instanceof ServerPlayer ? seen.getUUID() : Folk.of(seen);
            if (who != null) m.person = who.toString();
            m.aim = who != null ? who.toString() : seen.getUUID().toString();
            m.aimName = seen instanceof ServerPlayer p ? p.getGameProfile().name() : who != null ? name(sp, who) : "#" + seen.getType().getDescriptionId();
            if (who == null && ReignService.beast(seen) != null) m.tab = 1;
        }
        m.send(sp, Refusal.NONE, "");
    }

    /** Z Intrusion: výber podoby pre človeka, v ktorého mysli Argos práve je. */
    public static void offer(ServerPlayer sp, UUID who) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ReignMenu(id), Component.translatable("container.realms_elite.reign")));
        if (!(sp.containerMenu instanceof ReignMenu m)) return;
        m.person = m.aim = who.toString();
        m.aimName = name(sp, who);
        m.tab = 1;
        m.send(sp, Refusal.NONE, "");
        m.tab = -1;
    }

    /** Tvor, na ktorého Argos ukázal a z ktorého vie vzniknúť akuma. */
    private @Nullable LivingEntity beast(ServerPlayer sp) {
        UUID id = uuid(aim);
        return id != null && sp.level().getEntity(id) instanceof LivingEntity e && e.isAlive() && ReignService.beast(e) != null ? e : null;
    }

    private static String name(ServerPlayer sp, UUID who) {
        ServerPlayer p = sp.level().getServer().getPlayerList().getPlayer(who);
        if (p != null) return p.getGameProfile().name();
        Folk.Person f = Folk.find(sp.level().getServer(), who);
        return f == null ? "" : f.name();
    }

    public @Nullable View view() { return view; }

    private static @Nullable UUID uuid(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ želania

    public void handle(ServerPlayer sp, Action action, int number, String data) {
        if (!EliteService.acting(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Reign r = ReignService.reign(server);
        UUID who = uuid(person);
        Refusal out = Refusal.NONE;
        String done = "";
        // Čo Supreme uspal, tomu sa z okna nedá veliť ani to použiť; čítať a ukončiť sa dá vždy.
        boolean sleeps = switch (action) {
            case OFFER, SWAY -> SupremeService.blocked(sp, Supreme.AUTHORITY);
            case TRAVEL, PROJECT, HOME -> SupremeService.blocked(sp, Supreme.CHANGE);
            case ORDER, DRIVE, COME, PURPOSE, WAKE, COLLECT, PLAY -> r.servant(select) != null && SupremeService.blocked(sp, r.servant(select));
            default -> false;
        };
        if (sleeps) {
            sendText(sp, "realms_elite.reign.refusal.asleep", false);
            return;
        }
        switch (action) {
            case SEARCH -> {
                text = data.length() > 40 ? data.substring(0, 40) : data;
                emotion = number >= 0 && number < Emotion.values().length ? number : -1;
            }
            case PICK -> {
                UUID id = uuid(data);
                person = id == null ? "" : data;
                aim = person;
                aimName = id == null ? "" : name(sp, id);
            }
            case ENTER -> {
                if (who == null) return;
                Meeting.Refusal m = Meeting.begin(sp, who);
                if (m == Meeting.Refusal.NONE) return;
                sendText(sp, "realms_elite.meeting." + m.name().toLowerCase(Locale.ROOT), false);
                return;
            }
            case TRAVEL, PROJECT -> {
                if (who == null && action == Action.PROJECT) {
                    if ((out = Possession.project(sp, sp.level(), sp.position(), number)) == Refusal.NONE) return;
                } else {
                    Spot to = who == null ? null : spot(server, who, sp);
                    if (action == Action.TRAVEL && !EliteService.magic(sp)) out = Refusal.MAGIC;
                    else if (Possession.away(sp)) out = Refusal.BUSY;
                    else if (to == null) out = Refusal.NO_PLACE;
                    else if (action == Action.PROJECT) out = Possession.project(sp, to.level, to.at, number);
                    else {
                        sp.closeContainer();
                        Possession.travel(sp, to.level, to.at);
                    }
                    if (out == Refusal.NONE) return;
                }
            }
            case SEEN -> Possession.seen(sp, number);
            case HOME -> {
                if (!EliteService.magic(sp)) out = Refusal.MAGIC;
                else if (Possession.away(sp)) out = Refusal.BUSY;
                else {
                    sp.closeContainer();
                    TeleportTransition t = sp.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
                    Possession.travel(sp, t.newLevel(), t.position());
                    return;
                }
            }
            case BACK -> {
                sp.closeContainer();
                Possession.back(server);
                return;
            }
            case SWAY -> {
                out = who == null ? Refusal.NO_PERSON : ReignService.sway(sp, who);
                done = "swayed";
            }
            case OFFER -> {
                if (number < 0 || number >= Akuma.values().length) return;
                Akuma k = Akuma.of(number);
                boolean ultra = data.equals("1");
                if (Meeting.host(sp)) {
                    if ((out = Meeting.offer(sp, k, ultra)) == Refusal.NONE) return;
                    done = "";
                    break;
                }
                LivingEntity beast = who == null ? beast(sp) : null;
                if (who == null && beast == null) return;
                out = beast != null ? ReignService.offer(sp, beast, ultra) : ReignService.offer(sp, who, k, ultra, false);
                if (out == Refusal.NONE) {
                    select = r.of(k).id;
                    tab = 2;
                    done = "taken";
                }
            }
            case SELECT -> select = number;
            case RESTORE -> {
                if (Ruins.restore(server) == 0) return;
                done = "restoring";
            }
            default -> {
                Servant s = r.servant(select);
                if (s == null) return;
                switch (action) {
                    case ORDER -> {
                        Reign.Order o = Reign.Order.of(number);
                        // Amok svoje pravidlo použije aj bez cieľa, ak ho nepotrebuje.
                        out = s.ruled() && o == Reign.Order.USE && !s.kind().aims() ? Sentis.command(server, s, null, null) : ReignService.order(server, s, o, aim, aimName);
                        done = "ordered";
                    }
                    case DRIVE -> {
                        sp.closeContainer();
                        out = Possession.drive(sp, s);
                        if (out != Refusal.NONE) sp.sendOverlayMessage(Component.translatable("realms_elite.reign.refusal." + out.name().toLowerCase(Locale.ROOT)));
                        return;
                    }
                    case COME -> {
                        ServerLevel level = ReignService.level(server, s.level);
                        if (!EliteService.magic(sp)) out = Refusal.MAGIC;
                        else if (Possession.away(sp) || s.driven) out = Refusal.BUSY;
                        else if (level == null) out = Refusal.NO_PLACE;
                        else {
                            Spot to = s.magic ? new Spot(level, new Vec3(s.x + 1.5, s.y, s.z)) : spot(server, s.uuid(), sp);
                            if (to == null) out = Refusal.NO_PLACE;
                            else {
                                sp.closeContainer();
                                Possession.travel(sp, to.level, to.at);
                                return;
                            }
                        }
                    }
                    case DEPUTY -> {
                        ServerPlayer p = who == null ? null : server.getPlayerList().getPlayer(who);
                        boolean give = s.deputy.isEmpty() && p != null && p != sp;
                        s.deputy = give ? p.getUUID().toString() : "";
                        s.deputyName = give ? p.getGameProfile().name() : "";
                        ReignService.dirty(server);
                    }
                    case END -> {
                        Map<Integer, Integer> choice = new HashMap<>();
                        for (String pair : data.split(",")) {
                            String[] kv = pair.split(":");
                            int[] a = kv.length == 2 ? numbers(kv[0] + "," + kv[1], 2) : null;
                            if (a != null) choice.put(a[0], a[1]);
                        }
                        ReignService.end(server, s, choice);
                        done = "ended";
                    }
                    case PURPOSE -> {
                        out = Sentis.purpose(server, s);
                        done = s.purpose ? "purpose" : "rest";
                    }
                    case WAKE -> {
                        out = Sentis.wake(server, s);
                        done = "awake";
                    }
                    case INSIDE -> {
                        Amok.Here c = Amok.Here.of(server, s);
                        sp.closeContainer();
                        if (c != null && s.senti > 0 && !s.halted && !Possession.away(sp)) Abyss.enter(c, sp, true);
                        return;
                    }
                    case FREE, ERASE -> {
                        Amok.Here c = Amok.Here.of(server, s);
                        if (c == null || s.senti == 0) return;
                        if (action == Action.ERASE) {
                            if (!s.is(sk.realms.elite.core.Senti.RED_MOON)) return;
                            AmoksAbyss.RedMoon.erase(c, data.isEmpty() ? null : s.note(data));
                            done = "erased";
                        } else {
                            for (Reign.Note n : List.copyOf(s.notes)) if (n.held && (data.isEmpty() || n.id.equals(data))) {
                                c.free(n);
                                if (s.told.equals(n.id)) s.told = s.toldName = "";
                            }
                            done = "freed";
                        }
                    }
                    case COLLECT -> {
                        Amok.Here c = Amok.Here.of(server, s);
                        if (c == null || !s.is(sk.realms.elite.core.Senti.SAINT) || s.halted || number < 0 || number >= Emotion.values().length) return;
                        out = AmoksMind.Saint.collect(c, Emotion.values()[number]);
                        done = "collected";
                    }
                    case PLAY -> {
                        Amok.Here c = Amok.Here.of(server, s);
                        if (c == null || !s.is(sk.realms.elite.core.Senti.THEATRE) || number < 0 || number >= AmoksMind.Theatre.PLAYS) return;
                        out = AmoksMind.Theatre.play(c, number);
                        done = "playing";
                    }
                    case RIVAL -> {
                        if (!s.is(sk.realms.elite.core.Senti.BUTLER) || sk.realms.economy.api.CityMoney.rival(server, data) == null) return;
                        if (!s.told.equals(data)) s.count = 0;
                        s.told = data;
                        ReignService.dirty(server);
                        done = "marked";
                    }
                    default -> { }
                }
            }
        }
        send(sp, out, done);
        tab = -1;
    }

    private record Spot(ServerLevel level, Vec3 at) {
    }

    /** Miesto dva bloky od človeka, kde sa dá stáť. */
    private static @Nullable Spot spot(MinecraftServer server, UUID who, ServerPlayer sp) {
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        Servant s = ReignService.reign(server).of(who);
        Folk.Where w = p != null || s != null && s.magic ? null : Folk.where(server, who);
        ServerLevel level = p != null ? p.level() : s != null && s.magic ? ReignService.level(server, s.level) : w == null ? null : server.getLevel(w.level());
        if (level == null) return null;
        Vec3 at = p != null ? p.position() : s != null && s.magic ? new Vec3(s.x, s.y, s.z) : w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos());
        for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {1, 1}, {-1, -1}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}}) for (int dy = 1; dy >= -1; dy--) {
            Vec3 to = at.add(d[0], dy, d[1]);
            if (level.noCollision(sp, sp.getDimensions(sp.getPose()).makeBoundingBox(to)) && level.getBlockState(net.minecraft.core.BlockPos.containing(to).below()).blocksMotion()) return new Spot(level, to);
        }
        return new Spot(level, at);
    }

    private static int @Nullable [] numbers(String data, int n) {
        String[] p = data.split(",");
        if (p.length != n) return null;
        int[] out = new int[n];
        try {
            for (int i = 0; i < n; i++) out[i] = Integer.parseInt(p[i].strip());
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    // ------------------------------------------------------------------ pohľad

    private void send(ServerPlayer sp, Refusal r, String done) { sendText(sp, r != Refusal.NONE ? "realms_elite.reign.refusal." + r.name().toLowerCase(Locale.ROOT) : done.isEmpty() ? "" : "realms_elite.reign.done." + done, r == Refusal.NONE); }

    private void sendText(ServerPlayer sp, String message, boolean ok) {
        View v = view(sp);
        v.message = message;
        v.ok = ok;
        if (sp.connection != null && sp.connection.hasChannel(Snapshot.TYPE)) PacketDistributor.sendToPlayer(sp, new Snapshot(containerId, GSON.toJson(v)));
    }

    public View view(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Reign r = ReignService.reign(server);
        View v = new View();
        v.magic = EliteService.magic(sp);
        v.away = Possession.away(sp);
        v.projecting = Possession.projecting(sp);
        v.seen = v.away ? r.away.seen : 0;
        v.aim = aimName;
        v.who = person;
        v.tab = tab;
        v.moths = EliteService.member(sp).cane.size();
        v.living = r.living();
        v.ruins = Ruins.waiting(server);
        v.mending = Ruins.mending(server);
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        if (emotion < 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p != sp && p.getGameProfile().name().toLowerCase(Locale.ROOT).contains(wanted)) v.rows.add(player(p));
        for (Folk.Found f : Folk.search(server, new Folk.Query(emotion < 0 ? text : "", "", emotion < 0 ? null : Emotion.values()[emotion], emotion < 0 ? 0 : 1, 0, 0), FOUND)) v.rows.add(row(r, f.person(), f.emotion() == null ? -1 : f.emotion().ordinal(), f.level()));
        UUID who = uuid(person);
        if (who != null) v.detail = detail(server, r, sp, who);
        for (Servant s : r.servants) v.slots.add(slot(server, s, sp));
        if (r.servant(select) == null) select = r.servants.isEmpty() ? 0 : r.servants.getFirst().id;
        v.select = select;
        LivingEntity beast = who == null ? beast(sp) : null;
        v.beast = beast == null ? 0 : 1 + ReignService.beast(beast).ordinal();
        for (Akuma k : Akuma.values()) if (r.of(k) != null) v.taken.add(k.ordinal());
        return v;
    }

    private static Row player(ServerPlayer p) {
        Row row = new Row();
        row.id = p.getUUID().toString();
        row.name = p.getGameProfile().name();
        row.role = "realms_elite.reign.player";
        row.player = true;
        return row;
    }

    private static Row row(Reign r, Folk.Person p, int emotion, int level) {
        Row row = new Row();
        row.id = p.id().toString();
        row.name = p.name();
        if (!p.roles().isEmpty()) {
            row.role = p.roles().getFirst().key();
            row.place = p.roles().getFirst().place();
        }
        row.emotion = emotion;
        row.level = level;
        Servant s = r.of(p.id());
        row.servant = s == null ? 0 : s.id;
        return row;
    }

    private static @Nullable Detail detail(MinecraftServer server, Reign r, ServerPlayer sp, UUID who) {
        Detail d = new Detail();
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        if (p != null) {
            d.row = player(p);
            d.placed = true;
            return d;
        }
        Folk.Person f = Folk.find(server, who);
        if (f == null) return null;
        long day = Minds.day(server);
        Mind m = Minds.of(server, who);
        d.row = row(r, f, -1, 0);
        d.age = f.age();
        d.adult = f.adult();
        d.wealth = f.wealth();
        d.standing = f.standing();
        d.placed = Folk.where(server, who) != null;
        for (Trait t : Trait.values()) d.traits.add(m.trait(who, t));
        for (Mind.Feeling x : m.felt(day)) if (d.emotions.size() < 4) {
            d.emotions.add(x.emotion.ordinal());
            d.levels.add((int) Math.round(x.at(day)));
            d.about.add(x.who.length() > 30 ? "" : x.who);
        }
        for (Akuma q : Akuma.values()) {
            Offer.Answer a = ReignService.consider(sp, who, q);
            d.fits.add(q.human() ? Plumes.fit(server, who, q) : 0);
            d.verdicts.add(a.verdict().ordinal());
            List<String> why = new ArrayList<>();
            for (var x : a.reasons()) if (why.size() < 3) why.add(x.key());
            d.reasons.add(why);
        }
        return d;
    }

    private static Slot slot(MinecraftServer server, Servant s, ServerPlayer sp) {
        Slot o = new Slot();
        o.id = s.id;
        o.form = s.form;
        o.look = s.look;
        o.stage = s.stage;
        o.age = s.age;
        o.size = s.size;
        o.nature = s.nature;
        o.akuma = s.akuma;
        o.ultra = s.ultra;
        o.order = s.order;
        o.health = s.health;
        o.down = s.down;
        o.left = s.left;
        o.freedom = s.freedom;
        o.until = s.until < 0 ? -1 : (int) (s.until - Minds.day(server));
        o.anchor = s.anchor;
        o.being = s.being;
        o.senti = s.senti;
        o.progress = s.progress;
        o.holds = s.holds();
        o.told = s.told;
        if (s.is(sk.realms.elite.core.Senti.BUTLER)) for (var x : sk.realms.economy.api.CityMoney.rivals(server)) {
            if (o.people.size() >= 24) break;
            Held h = new Held();
            h.id = x.id();
            h.name = x.name().getString();
            h.n = (int) Math.min(Integer.MAX_VALUE, x.money());
            o.people.add(h);
        }
        else for (Reign.Note n : s.notes) {
            Held h = new Held();
            h.id = n.id;
            h.name = n.name;
            h.n = n.n;
            h.held = n.held;
            h.player = n.player;
            o.people.add(h);
        }
        o.purpose = s.purpose;
        o.halted = s.halted;
        o.magic = s.magic;
        o.driven = s.driven;
        o.female = s.female;
        o.once = s.once;
        o.name = s.name;
        o.target = s.targetName;
        o.deputy = s.deputyName;
        o.rest = s.rest;
        o.held = s.being && sp.getInventory().contains(x -> ReignService.matches(x, s));
        o.blocks = !s.level.equals(ReignService.id(sp.level())) ? -1 : (int) Math.sqrt(sp.distanceToSqr(s.x, s.y, s.z));
        if (!s.being) for (Mind.Memory m : ReignService.memories(server, s)) {
            o.memories.add(m.id);
            o.keys.add(m.key);
            o.whos.add(m.who);
        }
        return o;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer sp) || EliteService.acting(sp); }

    // ------------------------------------------------------------------ sieť

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("reign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of((b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, 1 << 17), b -> new Snapshot(b.readVarInt(), b.readUtf(1 << 17)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie z okna; {@code containerId} −1 = z klávesu ({@link #KEY_OPEN}, {@link #KEY_STEP}). */
    public record Request(int containerId, int action, int number, String data) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("reign_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.number).writeUtf(r.data, 256), b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readUtf(256)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static final int KEY_OPEN = 0, KEY_STEP = 1;

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof ReignMenu menu && menu.containerId == payload.containerId()) menu.view = GSON.fromJson(payload.json(), View.class);
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (payload.containerId() < 0) {
                if (!EliteService.acting(sp) || !sp.isAlive()) return;
                if (payload.action() == KEY_OPEN) open(sp);
                else {
                    Refusal r = Possession.away(sp) ? Refusal.BUSY : Possession.step(sp);
                    if (r != Refusal.NONE) sp.sendOverlayMessage(Component.translatable("realms_elite.reign.refusal." + r.name().toLowerCase(Locale.ROOT)));
                }
                return;
            }
            Action[] all = Action.values();
            if (payload.action() >= 0 && payload.action() < all.length && sp.containerMenu instanceof ReignMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, all[payload.action()], payload.number(), payload.data());
        });
    }
}

package sk.realms.economy.world;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.VaultDoorBlock;
import sk.realms.economy.content.VaultEntity;
import sk.realms.economy.menu.BuildingMenu;
import sk.realms.economy.menu.PinMenu;
import sk.realms.economy.net.BuildingRequest;
import sk.realms.economy.net.BuildingSnapshot;

/**
 * Trezor hráča (docs/economy/54): koho dvere pustia, časový zámok, alarm, senzor pohybu, záznam a ochrana stien miestnosti za nimi.
 * Majiteľ a pustení ľudia kód nezadávajú, zvnútra sa dá vždy vyjsť. To isté nastavenie bez miestnosti má aj sejf.
 */
public final class VaultService {
    /** Druh okna: dvere trezora a sejf (0 je budova podniku). */
    public static final int DOOR = 1, SAFE = 2;
    /** Najväčšia miestnosť, ktorú dvere strážia. */
    private static final int MAX_CELLS = 2_000, MAX_SPAN = 24;
    private static final int PASS_TICKS = 20 * 60, ALARM_TICKS = 20 * 30;
    public static final int[] CLOSE = {5, 10, 30};
    /** Kto prešiel na kód: {@code hráč|trezor} → dokedy ho senzor nechá na pokoji; vnútri sa čas predlžuje. */
    private static final Map<String, Long> PASSES = new HashMap<>();
    private static final Map<String, Long> RANG = new HashMap<>();

    private VaultService() {
    }

    static void reset() {
        PASSES.clear();
        RANG.clear();
    }

    static void register(IEventBus bus) {
        bus.addListener(ExplosionEvent.Detonate.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) e.getAffectedBlocks().removeIf(q -> room(level, q) != null);
        });
        // Piest zvonka nesmie stenu trezora odsunúť.
        bus.addListener(PistonEvent.Pre.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level) || room(level, e.getPos()) != null) return;
            var push = e.getStructureHelper();
            if (push == null || !push.resolve()) return;
            for (BlockPos q : push.getToPush()) if (room(level, q) != null) e.setCanceled(true);
            for (BlockPos q : push.getToDestroy()) if (room(level, q) != null) e.setCanceled(true);
        });
    }

    private static Component text(String key, Object... args) { return FittingService.text("vault_door." + key, args); }

    private static void say(ServerPlayer p, String key, Object... args) { p.sendOverlayMessage(text(key, args)); }

    private static FittingData.Lock lock(ServerLevel level, BlockPos origin) { return FittingData.get(level.getServer()).lock(FittingService.key(level, origin)); }

    private static @Nullable VaultEntity door(ServerLevel level, BlockPos origin) { return level.getBlockEntity(origin) instanceof VaultEntity v ? v : null; }

    static boolean mine(ServerPlayer p, FittingData.Lock l) { return l.owner.equals(p.getUUID().toString()); }

    static boolean known(ServerPlayer p, FittingData.Lock l) { return mine(p, l) || l.rule.guests.stream().anyMatch(p.getGameProfile().name()::equalsIgnoreCase); }

    /** Pustí časový zámok teraz na kód? */
    static boolean hours(ServerLevel level, FittingData.Lock l) {
        int m = VenueAccess.minute(level);
        return l.rule.hours == VenueData.Access.ALWAYS || l.rule.hours == VenueData.Access.DAY && m >= 7 * 60 && m < 19 * 60;
    }

    static void log(ServerLevel level, FittingData.Lock l, String key, String who) {
        l.rule.log.addFirst(new BuildingSnapshot.Entry(EconomyService.day(level.getServer()), VenueAccess.minute(level), key, who));
        while (l.rule.log.size() > VenueData.Access.LOG) l.rule.log.removeLast();
        FittingData.get(level.getServer()).setDirty();
    }

    // ---------------------------------------------------------------- dvere

    public static void placed(ServerPlayer p, BlockPos origin) {
        ServerLevel level = p.level();
        FittingData.Lock l = lock(level, origin);
        l.owner = p.getUUID().toString();
        l.rule.hours = VenueData.Access.ALWAYS;
        measure(level, origin, l);
        FittingData.get(level.getServer()).setDirty();
        settings(p, origin);
    }

    /** Má hráč niekde vlastné trezorové dvere? (sprievodca) */
    static boolean owns(ServerPlayer p) { return FittingData.get(p.level().getServer()).locks().values().stream().anyMatch(l -> l.door && mine(p, l)); }

    private static void settings(ServerPlayer p, BlockPos origin) {
        ServerLevel level = p.level();
        BlockPos at = origin.immutable();
        open(p, DOOR, at, lock(level, at), () -> door(level, at) != null);
    }

    public static void use(ServerPlayer p, BlockPos origin) {
        ServerLevel level = p.level();
        VaultEntity door = door(level, origin);
        if (p.isSpectator() || door == null || door.moving()) return;
        FittingData.Lock l = lock(level, origin);
        if (l.owner.isEmpty()) l.owner = p.getUUID().toString();   // dvere postavené príkazom patria prvému, kto na ne klikne
        l.door = true;
        String who = p.getGameProfile().name();
        BlockPos at = origin.immutable();
        if (mine(p, l) && p.isShiftKeyDown()) {
            settings(p, at);
            return;
        }
        if (door.open()) {
            door.move(false);
            return;
        }
        if (known(p, l) || behind(level, p, at)) {
            if (!door.move(true)) return;
            log(level, l, known(p, l) ? "enter" : "leave", who);
            if (mine(p, l)) say(p, "sneak");
            return;
        }
        if (l.pin.isEmpty() || !hours(level, l)) {
            level.playSound(null, at, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1F, .7F);
            say(p, l.pin.isEmpty() || l.rule.hours == VenueData.Access.NEVER ? "closed" : "time");
            log(level, l, "refused", who);
            return;
        }
        PinMenu.open(p, text("title"), false, at, () -> l.wait(level), code -> {
            if (!code.equals(l.pin)) {
                FittingService.wrong(p, at, l, null);
                return false;
            }
            l.tries = 0;
            PASSES.put(pass(p, level, at), level.getGameTime() + PASS_TICKS);
            log(level, l, "pin", who);
            VaultEntity now = door(level, at);
            if (now != null) now.move(true);
            return true;
        });
    }

    private static String pass(ServerPlayer p, ServerLevel level, BlockPos origin) { return p.getUUID() + "|" + FittingService.key(level, origin); }

    /** Stojí hráč za dverami, teda vnútri? */
    private static boolean behind(ServerLevel level, ServerPlayer p, BlockPos origin) {
        BlockState s = level.getBlockState(origin);
        return s.hasProperty(VaultDoorBlock.FACING) && p.position().subtract(Vec3.atBottomCenterOf(origin)).dot(Vec3.atLowerCornerOf(s.getValue(VaultDoorBlock.FACING).getUnitVec3i())) < 0;
    }

    public static int closeAfter(ServerLevel level, BlockPos origin) { return lock(level, origin).close; }

    /** Dvere sa dovreli: miestnosť sa premeria, odvtedy ju mohol majiteľ prestavať. */
    public static void closed(ServerLevel level, BlockPos origin) { measure(level, origin, lock(level, origin)); }

    public static void removed(ServerLevel level, BlockPos origin) { FittingData.get(level.getServer()).unlock(FittingService.key(level, origin)); }

    /** Senzor: kto je v miestnosti bez práva alebo platného kódu, spustí alarm. */
    public static void watch(ServerLevel level, BlockPos origin) {
        FittingData.Lock l = lock(level, origin);
        if (l.sensor && l.room != null && !l.owner.isEmpty()) for (ServerPlayer p : level.players()) sense(p, origin);
    }

    /** {@code true} = hráč práve spustil alarm. */
    public static boolean sense(ServerPlayer p, BlockPos origin) {
        ServerLevel level = p.level();
        FittingData.Lock l = lock(level, origin);
        if (l.room == null || p.isSpectator() || p.hasInfiniteMaterials() || known(p, l) || !l.room.isInside(p.blockPosition()) || !behind(level, p, origin)) return false;
        long now = level.getGameTime();
        String pass = pass(p, level, origin);
        if (PASSES.getOrDefault(pass, 0L) > now) {
            PASSES.put(pass, now + PASS_TICKS);
            return false;
        }
        if (RANG.getOrDefault(pass, 0L) > now) return false;
        RANG.put(pass, now + ALARM_TICKS);
        log(level, l, "intruder", p.getGameProfile().name());
        ring(level, origin, l, "intruder", p.getGameProfile().name());
        return true;
    }

    /** Zvon a správa majiteľovi, ak je alarm zapnutý. */
    static void ring(ServerLevel level, BlockPos pos, FittingData.Lock l, String key, String who) {
        if (!l.rule.alarm) return;
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, .7F);
        if (!l.owner.isEmpty()) VenueAccess.tell(level.getServer(), l.owner, key.equals("intruder") ? text("intruder", who, pos.getX(), pos.getY(), pos.getZ()) : FittingService.text("lock.alarm", who, pos.getX(), pos.getY(), pos.getZ()));
    }

    // ---------------------------------------------------------------- miestnosť

    /** Premeria uzavretý priestor za dverami. Otvorená, príliš veľká alebo len obyčajnými dverami zavretá miestnosť sa nechráni. */
    private static void measure(ServerLevel level, BlockPos origin, FittingData.Lock l) {
        l.door = true;
        l.room = null;
        l.cells = 0;
        FittingData.get(level.getServer()).setDirty();
        BlockState door = level.getBlockState(origin);
        if (!(door.getBlock() instanceof VaultDoorBlock)) return;
        Direction in = door.getValue(VaultDoorBlock.FACING).getOpposite();
        BlockPos from = origin.relative(in).above();
        if (wall(level, from)) return;
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(seen);
        BoundingBox box = new BoundingBox(from);
        while (!todo.isEmpty()) {
            BlockPos q = todo.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = q.relative(d);
                if (seen.contains(n) || !level.isLoaded(n) || wall(level, n)) continue;
                seen.add(n);
                todo.add(n);
                box = BoundingBox.encapsulating(box, new BoundingBox(n));
                if (seen.size() > MAX_CELLS || box.getXSpan() > MAX_SPAN || box.getYSpan() > MAX_SPAN || box.getZSpan() > MAX_SPAN) return;
            }
        }
        l.cells = seen.size();
        l.room = box.inflatedBy(1);
    }

    private static boolean wall(ServerLevel level, BlockPos q) {
        BlockState s = level.getBlockState(q);
        return s.getBlock() instanceof VaultDoorBlock || s.isCollisionShapeFullBlock(level, q);
    }

    /** Trezor, ktorého miestnosti alebo stenám miesto patrí. */
    private static FittingData.@Nullable Lock room(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().identifier() + "|";
        for (var e : FittingData.get(level.getServer()).locks().entrySet()) {
            if (e.getValue().room != null && e.getValue().room.isInside(pos) && e.getKey().startsWith(dim)) return e.getValue();
        }
        return null;
    }

    /** Trezorová miestnosť, ktorú neprerazí ani cudzí mod. */
    public static boolean shielded(ServerLevel level, BlockPos pos) { return room(level, pos) != null; }

    /** Cudzí hráč v trezore ani v jeho stenách nič nerozbije ani nepostaví. */
    static boolean guarded(ServerPlayer p, BlockPos pos) {
        if (p.hasInfiniteMaterials()) return false;
        FittingData.Lock l = room(p.level(), pos);
        return l != null && !known(p, l);
    }

    // ---------------------------------------------------------------- okno majiteľa

    static void open(ServerPlayer p, int kind, BlockPos pos, FittingData.Lock l, java.util.function.BooleanSupplier there) {
        ServerLevel level = p.level();
        BuildingMenu.open(p, text(kind == DOOR ? "title" : "safe"), new BuildingMenu.Target() {
            @Override public boolean valid(ServerPlayer x) { return x.level() == level && mine(x, l) && there.getAsBoolean() && x.isWithinBlockInteractionRange(pos, 4.0); }
            @Override public BuildingSnapshot.View view(MinecraftServer server) { return VaultService.view(kind, l); }
            @Override public void handle(ServerPlayer x, BuildingRequest r) { VaultService.handle(level, pos, kind, l, r); }
        });
    }

    private static BuildingSnapshot.View view(int kind, FittingData.Lock l) {
        BuildingSnapshot.View v = new BuildingSnapshot.View();
        v.kind = kind;
        v.pin = l.pin;
        v.hours = l.rule.hours;
        v.alarm = l.rule.alarm;
        v.sensor = l.sensor;
        v.close = l.close;
        v.room = l.cells;
        v.guests.addAll(l.rule.guests);
        v.log.addAll(l.rule.log);
        return v;
    }

    private static void handle(ServerLevel level, BlockPos pos, int kind, FittingData.Lock l, BuildingRequest r) {
        switch (r.action()) {
            case BuildingRequest.SENSOR -> l.sensor = !l.sensor;
            case BuildingRequest.CLOSE -> {
                for (int c : CLOSE) if (r.text().equals(Integer.toString(c))) l.close = c;
            }
            case BuildingRequest.MEASURE -> {
                if (kind == DOOR) measure(level, pos, l);
            }
            case BuildingRequest.PIN -> {
                // Sejf bez kódu by bol otvorený každému, dvere bez kódu pustia len známych.
                if (r.text().matches("[0-9]{4}") || kind == DOOR && r.text().isEmpty()) l.pin = r.text();
            }
            default -> VenueAccess.change(l.rule, r);
        }
        FittingData.get(level.getServer()).setDirty();
    }
}

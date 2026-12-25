package sk.realms.elite.beast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.beast.BeastNetwork.Action;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Friend;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.beast.Beastlord.State;

/** Okno Vládcu bez slotov: svorka, aspekty, moci a čo žije v divočine. Údaje dostane len on. */
public class BeastMenu extends AbstractContainerMenu {
    public static final int PACK = 0, ASPECTS = 1, POWERS = 2, WILDS = 3, HOW = 4;

    public static final class Row {
        public int id, points, health, wins, distance;
        public String name = "", type = "", side = "";
        /** Je doma; je vo svete, ale jeho kus sveta nie je načítaný. */
        public boolean home, far;
        public long days;
    }

    public static final class View {
        public boolean mine, ok;
        public int tab, selected, command, aspect, points, chosen, joined, lost;
        public String message = "";
        public String[] args = {};
        public List<Row> pack = new ArrayList<>();
        /** Ktoré aspekty má od koho vziať (bity) a ktorý práve nesie (−1 = žiadny). */
        public int able, worn = -1;
    }

    private int tab, chosen;
    private @Nullable View view;

    public BeastMenu(int containerId) { super(BeastContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) { open(sp, PACK); }

    static void open(ServerPlayer sp, int tab) {
        if (!BeastService.is(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BeastMenu(id), Component.translatable("container.realms_elite.beastlord")));
        if (!(sp.containerMenu instanceof BeastMenu m)) return;
        m.tab = tab;
        m.send(sp, Refusal.NONE, "");
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    void handle(ServerPlayer sp, Action action, int number) {
        if (!BeastService.is(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Beastlord b = BeastService.record(server);
        Friend f = b.friend(number);
        Refusal r = Refusal.NONE;
        String done = "done." + action.name().toLowerCase(Locale.ROOT);
        switch (action) {
            case SELECT -> {
                r = Wild.select(sp, number);
                done = "";
            }
            case COMMAND -> {
                Wild.command(sp, Command.of(number));
                done = "";
            }
            case ASPECT -> {
                Aspect a = Aspect.of(number);
                r = BeastService.has(server, a) ? Refusal.NONE : Refusal.NO_BEAST;
                if (r == Refusal.NONE) b.aspect = a;
                done = "";
            }
            case CHOOSE -> {
                chosen = number;
                done = "";
            }
            case CALL -> r = f == null ? Refusal.UNKNOWN : Pack.call(sp, f, null);
            case SEND -> r = f == null ? Refusal.UNKNOWN : Pack.send(server, f);
            case RELEASE -> r = f == null ? Refusal.UNKNOWN : Pack.release(sp, f);
            default -> {
                return;
            }
        }
        BeastService.dirty(server);
        BeastService.hud(sp);
        send(sp, r, done);
    }

    private void send(ServerPlayer sp, Refusal r, String done) {
        View v = view(sp);
        v.tab = tab;
        if (v.pack.stream().noneMatch(x -> x.id == chosen)) chosen = v.pack.isEmpty() ? 0 : v.pack.getFirst().id;
        v.chosen = chosen;
        v.ok = r == Refusal.NONE;
        v.message = v.ok ? done.isEmpty() ? "" : "realms_elite.beast." + done : "realms_elite.beast." + BeastService.key(r);
        BeastNetwork.send(sp, new BeastNetwork.Snapshot(containerId, BeastNetwork.GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        Beastlord b = BeastService.record(server);
        v.mine = b.is(sp.getUUID());
        if (!v.mine) return v;
        v.selected = b.selected.ordinal();
        v.command = b.command.ordinal();
        v.aspect = b.aspect.ordinal();
        v.points = b.points();
        v.joined = b.joined;
        v.lost = b.lost;
        v.worn = Wild.worn() == null ? -1 : Wild.worn().ordinal();
        for (Aspect a : Aspect.values()) if (BeastService.has(server, a)) v.able |= 1 << a.ordinal();
        long day = EconomyService.day(server);
        for (Friend f : b.pack) {
            Row r = new Row();
            r.id = f.id;
            r.points = f.points;
            r.name = f.name;
            r.type = f.type;
            r.wins = f.wins;
            r.days = Math.max(0, day - f.since);
            r.home = f.state == State.HOME;
            Mob m = Pack.body(f.id);
            r.far = !r.home && m == null;
            r.health = m == null ? f.health : Math.max(1, Math.round(m.getHealth() * 100 / m.getMaxHealth()));
            if (!r.home) {
                boolean here = f.world.equals(sp.level().dimension().identifier().toString());
                double x = m == null ? f.x : m.getX(), z = m == null ? f.z : m.getZ(), dx = x - sp.getX(), dz = z - sp.getZ();
                r.distance = here ? (int) Math.sqrt(dx * dx + dz * dz) : -1;
                r.side = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north";
            }
            v.pack.add(r);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer sp) || BeastService.is(sp); }
}

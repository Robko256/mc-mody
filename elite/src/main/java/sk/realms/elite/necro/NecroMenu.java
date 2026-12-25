package sk.realms.elite.necro;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.EconomyService;

/** Súkromné okno Nekromanta bez slotov: Kosa a duše, armáda, ovládanie. */
public class NecroMenu extends AbstractContainerMenu {
    /** Čo okno ukazuje; posiela sa len Nekromantovi. Polia podľa druhu vojaka majú poradie {@link Necro.Kind}. */
    public static final class View {
        public boolean mine, scythe;
        public int color, souls, taken, points, personal, server, command;
        public List<String> cage = new ArrayList<>();
        public int[] active = new int[Necro.Kind.values().length], reserve = new int[active.length], resting = new int[active.length];
        public String message = "";
        public boolean ok;
    }

    private @Nullable View view;

    public NecroMenu(int containerId) { super(NecroContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!NecroService.is(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new NecroMenu(id), Component.translatable("container.realms_elite.necromancer")));
        if (sp.containerMenu instanceof NecroMenu m) m.send(sp, "", true);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    public void handle(ServerPlayer sp, NecroNetwork.Action action, int number) {
        if (!NecroService.is(sp)) return;
        Necro.Kind kind = Necro.Kind.of(number);
        Necro.Refusal r = switch (action) {
            case COLOR -> NecroService.color(sp, number);
            case SCYTHE -> NecroService.call(sp);
            case DISSOLVE -> NecroService.dissolve(sp, number);
            case SEND -> NecroArmy.send(sp, kind);
            case BACK -> NecroArmy.back(sp, kind);
            case WAKE -> NecroArmy.wake(sp, kind);
            case RECALL -> NecroArmy.recallAll(sp.level().getServer());
            case COMMAND -> NecroService.command(sp, number);
            default -> null;
        };
        if (r != null) send(sp, r == Necro.Refusal.NONE ? "" : "realms_elite.necro.refusal." + r.name().toLowerCase(java.util.Locale.ROOT), r == Necro.Refusal.NONE);
    }

    private void send(ServerPlayer sp, String message, boolean ok) {
        View v = view(sp);
        v.message = message;
        v.ok = ok;
        NecroNetwork.send(sp, new NecroNetwork.Snapshot(containerId, NecroNetwork.GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        Necro n = NecroService.necro(sp.level().getServer());
        View v = new View();
        v.mine = n.is(sp.getUUID());
        if (!v.mine) return v;
        n.rest(EconomyService.time(sp.level().getServer()));
        v.scythe = sp.getInventory().contains(s -> ScytheItem.valid(s, n));
        v.color = n.color;
        v.souls = n.souls;
        v.taken = n.taken;
        v.points = n.activePoints();
        v.personal = NecroConfig.personal();
        v.server = NecroConfig.server();
        v.command = n.command.ordinal();
        for (Necro.Rare r : n.cage) v.cage.add(r.name);
        for (Necro.Kind k : Necro.Kind.values()) {
            v.active[k.ordinal()] = n.count(k, Necro.State.ACTIVE);
            v.reserve[k.ordinal()] = n.count(k, Necro.State.RESERVE);
            v.resting[k.ordinal()] = n.count(k, Necro.State.RESTING);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

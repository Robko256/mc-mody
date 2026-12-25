package sk.realms.elite.dimen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.dimen.Dimen.Refusal;

/** Okno Dimenzionistu bez slotov: sieť brán a vlastné moci. Údaje dostane len on. */
public class DimenMenu extends AbstractContainerMenu {
    public static final class Row {
        public int id, access, cost, sceneA, sceneB = -1;
        public String name = "", worldA = "", worldB = "", spotA = "", spotB = "";
        public boolean open, sealed;
        public long toll, uses, earned;

        public Dimen.Access access() { return Dimen.Access.of(access); }
    }

    public static final class View {
        public boolean mine, astrolabe;
        public int load, strength, selected;
        public long passed, earned;
        public List<Row> gates = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    private @Nullable View view;

    public DimenMenu(int containerId) { super(DimenContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!DimenService.is(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new DimenMenu(id), Component.translatable("container.realms_elite.dimensionist")));
        if (sp.containerMenu instanceof DimenMenu m) m.send(sp, Refusal.NONE);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    void handle(ServerPlayer sp, DimenNetwork.Action action, int gate, long number, String text) {
        if (!DimenService.is(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Dimen d = DimenService.dimen(server);
        Dimen.Gate g = d.gate(gate);
        Refusal r = switch (action) {
            case ACCESS -> d.access(gate, Dimen.Access.of((int) number));
            case TOLL -> d.toll(gate, number);
            case RENAME -> d.rename(gate, text);
            case TOGGLE -> {
                if (g == null) yield Refusal.EMPTY;
                g.open = !g.open;
                yield Refusal.NONE;
            }
            case REMOVE -> Gates.remove(server, gate);
            case ASTROLABE -> DimenService.astrolabe(sp);
            case SELECT -> Powers.select(sp, (int) number);
            default -> null;
        };
        if (r == null) return;
        DimenService.dirty(server);
        if (g != null && action != DimenNetwork.Action.REMOVE) Gates.refresh(server, g);
        DimenService.hud(sp);
        send(sp, r);
    }

    private void send(ServerPlayer sp, Refusal r) {
        View v = view(sp);
        v.ok = r == Refusal.NONE;
        v.message = v.ok ? "" : "realms_elite.dimen." + DimenService.key(r);
        DimenNetwork.send(sp, new DimenNetwork.Snapshot(containerId, DimenNetwork.GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        Dimen d = DimenService.dimen(sp.level().getServer());
        v.mine = d.is(sp.getUUID());
        if (!v.mine) return v;
        v.astrolabe = sp.getInventory().contains(s -> s.is(DimenContent.ASTROLABE.get()));
        v.load = d.load();
        v.strength = Dimen.STRENGTH;
        v.selected = d.selected.ordinal();
        v.passed = d.passed;
        for (Dimen.Gate g : d.gates) {
            Row r = new Row();
            r.id = g.id;
            r.name = g.name;
            r.access = g.access.ordinal();
            r.cost = g.cost();
            r.sceneA = g.a.scene;
            r.worldA = g.a.world;
            r.spotA = g.a.x + ", " + g.a.y + ", " + g.a.z;
            if (g.b != null) {
                r.sceneB = g.b.scene;
                r.worldB = g.b.world;
                r.spotB = g.b.x + ", " + g.b.y + ", " + g.b.z;
            }
            r.open = g.open;
            r.sealed = g.sealed;
            r.toll = g.toll;
            r.uses = g.uses;
            r.earned = g.earned;
            v.earned += g.earned;
            v.gates.add(r);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

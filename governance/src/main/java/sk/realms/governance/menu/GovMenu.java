package sk.realms.governance.menu;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.content.GovBlock;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovView;
import sk.realms.governance.world.GovService;

/** Okno štátu bez slotov. {@code state} je {@code null} pri zakladaní; akcie vykoná {@link GovService}. */
public class GovMenu extends AbstractContainerMenu {
    private final Window window;
    private Place place = Place.DESK;
    private @Nullable UUID state;
    private @Nullable BlockPos pos;
    private @Nullable GovView view;
    private String message = "";
    private boolean ok;
    private long sentDay = -1;

    public GovMenu(int containerId, Window window) {
        super(switch (window) {
            case STATE -> GovContent.MENU.get();
            case POLITICS -> GovContent.POLITICS.get();
            case FINANCE -> GovContent.FINANCE.get();
            case SHADOW -> GovContent.SHADOW.get();
            case WORLD -> GovContent.WORLD.get();
            case UNREST -> GovContent.UNREST.get();
            case MAP -> GovContent.MAP.get();
        }, containerId);
        this.window = window;
    }

    public static GovMenu of(int containerId, Place place, @Nullable UUID state, @Nullable BlockPos pos) { return of(containerId, place, state, pos, Window.STATE); }

    public static GovMenu of(int containerId, Place place, @Nullable UUID state, @Nullable BlockPos pos, Window window) {
        GovMenu m = new GovMenu(containerId, window);
        m.place = place;
        m.state = state;
        m.pos = pos;
        return m;
    }

    public static void open(ServerPlayer sp, Place place, @Nullable UUID state, @Nullable BlockPos pos, Window window) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> of(id, place, state, pos, window),
                Component.translatable("container.realms_governance." + switch (window) {
                    case STATE -> place.name().toLowerCase(java.util.Locale.ROOT);
                    case POLITICS -> "ballot";
                    case FINANCE -> "treasury";
                    case SHADOW -> "archive";
                    case WORLD -> "globe";
                    case UNREST -> "bell";
                    case MAP -> "map";
                })));
        if (sp.containerMenu instanceof GovMenu m) m.send(sp);
    }

    public Window window() { return window; }
    public Place place() { return place; }
    public @Nullable UUID state() { return state; }
    public @Nullable BlockPos pos() { return pos; }
    public void founded(UUID id) { state = id; }

    public @Nullable GovView view() { return view; }
    public void setView(GovView view) { this.view = view; }

    /** Výsledok poslednej akcie pre riadok so správou. */
    public void say(String key, boolean ok) {
        message = key;
        this.ok = ok;
    }

    public void handle(ServerPlayer sp, GovNetwork.Request r) {
        GovNetwork.Action[] actions = GovNetwork.Action.values();
        if (!stillValid(sp) || r.action() < 0 || r.action() >= actions.length) return;
        if (actions[r.action()] == GovNetwork.Action.SWITCH) {
            if (state != null) open(sp, place, state, pos, Window.values()[Math.floorMod(r.number(), Window.values().length)]);
            return;
        }
        GovService.handle(sp, this, actions[r.action()], r);
        send(sp);
    }

    public void send(ServerPlayer sp) {
        sentDay = GovService.day(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(GovNetwork.Snapshot.TYPE)) return;
        GovView v = GovService.view(sp, this);
        v.message = message;
        v.ok = ok;
        PacketDistributor.sendToPlayer(sp, new GovNetwork.Snapshot(containerId, GovNetwork.GSON.toJson(v)));
    }

    /** Nový deň mohol rozhodnúť návrh. */
    public void refresh(ServerPlayer sp) {
        if (sentDay == GovService.day(sp.level().getServer())) return;
        message = "";
        send(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        return pos == null || player.level().getBlockState(pos).getBlock() instanceof GovBlock && player.isWithinBlockInteractionRange(pos, 4.0);
    }
}

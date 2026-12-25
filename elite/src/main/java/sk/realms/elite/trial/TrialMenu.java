package sk.realms.elite.trial;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteService;

/** Výber člena Elity, ktorého si zakladateľ skúša. Bez slotov; údaje dostane len zakladateľ. */
public class TrialMenu extends AbstractContainerMenu {
    public static final class View {
        public int playing;
        public boolean form;
        /** Meno držiteľa podľa pozície; prázdne = voľná, „?“ = hráč nie je v hre. */
        public List<String> holders = new ArrayList<>();
        public List<Integer> stages = new ArrayList<>(), colors = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    private @Nullable View view;

    public TrialMenu(int containerId) { super(Trial.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!EliteService.founder(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TrialMenu(id), Component.translatable("container.realms_elite.members")));
        if (sp.containerMenu instanceof TrialMenu m) m.send(sp, Order.Refusal.NONE);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    public void handle(ServerPlayer sp, TrialNetwork.Action action, int number) {
        if (!EliteService.founder(sp)) return;
        switch (action) {
            case PLAY -> {
                Order.Refusal r = Trial.play(sp, number);
                // Premenu je vidno vo svete, nie v okne.
                if (r == Order.Refusal.NONE) sp.closeContainer();
                else send(sp, r);
            }
            case COLOR -> send(sp, Trial.color(sp, number >> 4, number & 15));
            case WINDOW -> Trial.window(sp);
            case OPEN -> { }
        }
    }

    private void send(ServerPlayer sp, Order.Refusal r) {
        View v = view(sp);
        if (r != Order.Refusal.NONE) v.message = "realms_elite.trial.refusal." + r.name().toLowerCase(java.util.Locale.ROOT);
        TrialNetwork.send(sp, containerId, v);
    }

    public static View view(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        View v = new View();
        if (!EliteService.founder(sp)) return v;
        Order o = EliteService.order(server);
        v.playing = o.role(sp.getUUID());
        v.form = v.playing == 0 ? EliteService.magic(sp) : o.trialForm;
        for (int i = 0; i < Order.SEATS; i++) {
            UUID who = Trial.holder(server, i);
            ServerPlayer p = who == null ? null : server.getPlayerList().getPlayer(who);
            v.holders.add(who == null ? "" : p == null ? "?" : p.getGameProfile().name());
            v.stages.add(Trial.stage(i).ordinal());
            v.colors.add(i == 0 ? EliteService.member(sp).look : Trial.color(server, i));
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

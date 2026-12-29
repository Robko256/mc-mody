package sk.realms.elite.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.net.EliteView;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/** Súkromné okno zakladateľa bez slotov: podoba, palica a sedem pozícií Elity. */
public class EliteMenu extends AbstractContainerMenu {
    private @Nullable EliteView view;
    private String message = "";
    private boolean ok;

    public EliteMenu(int containerId) { super(EliteContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!EliteService.founder(sp)) return;
        // Kým zakladateľ skúša iného člena, jeho vlastné okno je zavreté; cesta späť vedie cez výber členov.
        if (!EliteService.acting(sp)) {
            sk.realms.elite.trial.TrialMenu.open(sp);
            return;
        }
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new EliteMenu(id), Component.translatable("container.realms_elite.founder")));
        if (sp.containerMenu instanceof EliteMenu m) m.send(sp);
    }

    public @Nullable EliteView view() { return view; }

    public void setView(EliteView view) { this.view = view; }

    public void handle(ServerPlayer sp, EliteNetwork.Action action, int number) {
        if (!EliteService.acting(sp)) return;
        message = "";
        ok = false;
        switch (action) {
            case CHANGE -> {
                // Premenu je vidno vo svete, nie v okne.
                if (EliteService.change(sp) == Order.Refusal.NONE) {
                    sp.closeContainer();
                    return;
                }
            }
            case ASTRAL -> {
                sp.closeContainer();
                sk.realms.elite.astral.AstralService.cross(sp);
                return;
            }
            case LOOK -> {
                if (number >= Order.SPIRIT) EliteService.spirit(sp, number - Order.SPIRIT);
                else EliteService.look(sp, number);
            }
            case MANOR -> {
                // Najprv ukážka vo svete, stavia sa až po potvrdení.
                if (EliteService.order(sp.level().getServer()).manor == null) {
                    sp.closeContainer();
                    sk.realms.elite.astral.ManorService.preview(sp);
                    return;
                }
                sk.realms.elite.astral.ManorService.Refusal r = sk.realms.elite.astral.ManorService.toggle(sp);
                ok = r == sk.realms.elite.astral.ManorService.Refusal.NONE;
                // Stavbu je vidno vo svete, nie v okne.
                if (ok) {
                    sp.closeContainer();
                    return;
                }
                message = "realms_elite.manor." + r.name().toLowerCase(java.util.Locale.ROOT);
            }
            case CANE -> {
                message = EliteService.cane(sp);
                ok = message.endsWith("called");
            }
            case RELEASE -> {
                if (EliteService.release(sp) == null) message = "realms_elite.cane.empty";
            }
            case CALM, FEAR -> told(Influence.sway(sp, number, action == EliteNetwork.Action.CALM ? Order.BUTTERFLY : Order.MOTH), action == EliteNetwork.Action.CALM ? "calm" : "fear");
            case INK -> {
                ok = sk.realms.elite.world.Press.ink(sp, number - 1);
                message = "realms_elite.press." + (ok ? number == 0 ? "msg.plain" : "msg.ink" : "none");
            }
            case HEADLINE -> {
                ok = sk.realms.elite.world.Press.headline(sp, number);
                message = "realms_elite.press." + (ok ? "msg.headline" : "msg.gone");
            }
            case VOTE_YES, VOTE_NO -> told(Influence.vote(sp, number >>> 10, number & 1023, action == EliteNetwork.Action.VOTE_YES), "vote");
        }
        send(sp);
    }

    private void told(Influence.Refusal r, String done) {
        ok = r == Influence.Refusal.NONE;
        message = "realms_elite.sway." + (ok ? done : r.name().toLowerCase(java.util.Locale.ROOT));
    }

    public void send(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(EliteNetwork.Snapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new EliteNetwork.Snapshot(containerId, EliteNetwork.GSON.toJson(view(sp, message, ok))));
    }

    public static EliteView view(ServerPlayer sp, String message) { return view(sp, message, false); }

    public static EliteView view(ServerPlayer sp, String message, boolean ok) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        EliteView v = new EliteView();
        v.founder = o.isFounder(sp.getUUID());
        v.capacity = Order.CANE;
        v.message = message;
        v.ok = ok;
        if (!v.founder) return v;
        Order.Member m = o.member(sp.getUUID());
        v.magic = m.magic;
        v.look = m.look;
        v.spirit = m.spirit;
        v.changed = m.changed;
        v.manor = o.manor == null ? 0 : o.manor.layer >= 0 ? 1 : 2;
        v.astral = sk.realms.elite.astral.AstralService.inside(sp);
        v.changing = EliteService.changing(sp);
        v.cane.addAll(m.cane);
        v.seen = m.seen;
        for (String seat : o.seats) {
            ServerPlayer who = seat.isEmpty() ? null : server.getPlayerList().getPlayer(java.util.UUID.fromString(seat));
            v.seats.add(seat.isEmpty() ? "" : who == null ? "?" : who.getGameProfile().name());
        }
        for (Influence.Place p : Influence.places(sp)) {
            EliteView.Place x = new EliteView.Place();
            x.id = Influence.hash(p.key());
            x.type = p.type();
            x.name = p.name();
            x.people = p.people();
            x.content = p.content();
            x.fear = p.fear();
            x.kind = p.kind();
            x.days = p.daysLeft();
            for (Influence.Motion mo : p.motions()) {
                EliteView.Vote t = new EliteView.Vote();
                t.id = mo.id();
                t.kind = mo.kind();
                t.yes = mo.yes();
                t.needed = mo.needed();
                t.sway = mo.sway();
                x.votes.add(t);
            }
            v.places.add(x);
        }
        sk.realms.elite.world.Press.view(server, sp, v.paper);
        String me = sp.getUUID().toString();
        for (sk.realms.economy.core.company.Company co : sk.realms.economy.world.EconomySavedData.get(server).state().companies().ownedBy(sk.realms.economy.core.company.OwnerKind.PLAYER, me)) {
            if (!co.active()) continue;
            EliteView.Firm f = new EliteView.Firm();
            f.name = co.name();
            f.type = co.type().name().toLowerCase(java.util.Locale.ROOT);
            f.finance = EliteService.FINANCE.contains(co.type()) && sk.realms.economy.api.Prestige.finance(me);
            v.firms.add(f);
        }
        // Meno pracuje najmä pre banku a investície, tie patria navrch.
        v.firms.sort(java.util.Comparator.comparing(f -> !f.finance));
        while (v.firms.size() > 8) v.firms.removeLast();
        return v;
    }


    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

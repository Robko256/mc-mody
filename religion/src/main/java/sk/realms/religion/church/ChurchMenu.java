package sk.realms.religion.church;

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
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.world.EconomyService;
import sk.realms.religion.compat.StateLink;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.world.CultService;

/** Okno cirkvi bez slotov, otvorí ho každý. Čo smie vedieť len kult, dostane len jeho boh. */
public class ChurchMenu extends AbstractContainerMenu {
    public static final int MAX_SINS = 8;

    public static final class Town {
        public String id = "", name = "";
    }

    public static final class Motion {
        public int id, yes, needed;
        public String kind = "", law = "";
        public boolean done;
    }

    public static final class Sin {
        public String name = "", emotion = "", deed = "", who = "";
        public int wealth;
    }

    public static final class View {
        public List<Town> towns = new ArrayList<>();
        public int town;
        public String priest = "", bishop = "", cardinal = "", pope = "", stance = "", state = "";
        public long favour, balance, sermon, vote, recognition, take, conclave;
        public long[] gifts = new long[3];
        /** Kult: boh zakladateľa na 5. úrovni, a či má biskupa tohto mesta. */
        public boolean cult, held, founder;
        public boolean head, recognised;
        public int sermonWait, conclaveWait, known, pope_left;
        public List<Motion> motions = new ArrayList<>();
        public List<Sin> sins = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    public enum Action { TOWN, DONATE, PRAISE, PEACE, YES, NO, RECOGNISE, TAKE, CONCLAVE }

    private @Nullable View view;
    private @Nullable UUID town;

    public ChurchMenu(int containerId) { super(CultContent.CHURCH_MENU.get(), containerId); }

    /** {@code at} = mesto kostola; {@code null} = prvé. */
    public static boolean open(ServerPlayer sp, @Nullable UUID at) {
        if (ChurchService.parishes(sp.level().getServer()).isEmpty()) return false;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChurchMenu(id), Component.translatable("realms_religion.church.window")));
        if (!(sp.containerMenu instanceof ChurchMenu m)) return false;
        m.town = at;
        m.send(sp, null, Church.Answer.NONE);
        return true;
    }

    /** Ukáže dané mesto (aj pre testy). */
    public ChurchMenu at(UUID town) {
        this.town = town;
        return this;
    }

    public @Nullable View view() { return view; }

    public void setView(View v) { this.view = v; }

    public void handle(ServerPlayer sp, Action a, int number) {
        MinecraftServer server = sp.level().getServer();
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        if (all.isEmpty()) return;
        ChurchService.Parish p = here(all);
        Church.Answer r = switch (a) {
            case TOWN -> {
                town = all.get(Math.floorMod(number, all.size())).town();
                yield Church.Answer.NONE;
            }
            case DONATE -> ChurchService.donate(sp, p.town(), number);
            case PRAISE -> ChurchService.preach(sp, p.town(), false);
            case PEACE -> ChurchService.preach(sp, p.town(), true);
            case YES -> ChurchService.sway(sp, p.town(), number, true);
            case NO -> ChurchService.sway(sp, p.town(), number, false);
            case RECOGNISE -> ChurchService.recognise(sp, p.town());
            case TAKE -> ChurchService.take(sp, p.town());
            case CONCLAVE -> ChurchService.conclave(sp, number);
        };
        send(sp, a, r);
    }

    private ChurchService.Parish here(List<ChurchService.Parish> all) { return all.stream().filter(x -> x.town().equals(town)).findFirst().orElse(all.getFirst()); }

    private void send(ServerPlayer sp, @Nullable Action a, Church.Answer r) {
        View v = view(sp);
        v.ok = r == Church.Answer.NONE;
        v.message = !v.ok ? "realms_religion.church.no." + r.name().toLowerCase(java.util.Locale.ROOT)
                : a == null || a == Action.TOWN ? "" : "realms_religion.church.ok." + a.name().toLowerCase(java.util.Locale.ROOT);
        CultNetwork.send(sp, new CultNetwork.ChurchSnapshot(containerId, CultNetwork.GSON.toJson(v)));
    }

    public View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        if (all.isEmpty()) return v;
        ChurchService.Parish p = here(all);
        town = p.town();
        for (ChurchService.Parish x : all) {
            Town t = new Town();
            t.id = x.town().toString();
            t.name = x.name();
            v.towns.add(t);
        }
        v.town = all.indexOf(p);
        Church church = ChurchData.get(server).church;
        Church.Diocese d = church.diocese(p.town().toString());
        long day = EconomyService.day(server);
        String who = sp.getUUID().toString();
        v.priest = p.priest() == null ? name("priest:" + p.town()) : p.priestName();
        v.bishop = name("bishop:" + p.town());
        v.cardinal = name("cardinal");
        v.pope = name("pope:" + church.papacy);
        v.stance = church.stance.key();
        v.pope_left = (int) Math.max(0, church.popeSince + Church.REIGN - day);
        v.favour = church.favour(d, who, day);
        v.balance = CultService.balance(sp);
        for (int i = 0; i < 3; i++) v.gifts[i] = PriceLevel.live(Church.GIFTS[i]);
        v.sermon = PriceLevel.live(Church.SERMON);
        v.vote = church.voteCost(PriceLevel.live(Church.VOTE));
        v.recognition = PriceLevel.live(Church.RECOGNITION);
        v.take = PriceLevel.live(Church.TAKE);
        v.conclave = PriceLevel.live(Church.CONCLAVE);
        v.founder = CultService.commands(sp, sk.realms.religion.core.God.FOUNDER);
        v.cult = ChurchService.cult(sp) != null;
        v.held = v.founder && d.held;
        v.sermonWait = (int) Math.max(0, d.preached + Church.WEEK - day);
        v.conclaveWait = (int) Math.max(0, church.popeSince + Church.WEEK - day);
        v.known = d.sins.size();
        StateLink.State s = ChurchService.state(server, p);
        if (s != null) {
            v.state = s.name();
            v.head = s.head().equals(sp.getUUID());
            v.recognised = church.recognised.contains(who);
            for (StateLink.Motion m : s.motions()) {
                if (v.motions.size() >= 6) break;
                Motion out = new Motion();
                out.id = m.id();
                out.kind = m.kind();
                out.law = m.law();
                out.yes = m.yes();
                out.needed = m.needed();
                out.done = d.swayed.contains(s.id() + ":" + m.id());
                v.motions.add(out);
            }
        }
        // Spovedné tajomstvá sa pošlú len bohu kultu, ktorému biskup patrí.
        if (v.cult && d.held) for (String id : d.sins.reversed()) {
            Folk.Person f = v.sins.size() < MAX_SINS ? Folk.find(server, UUID.fromString(id)) : null;
            if (f == null) continue;
            List<String> told = CultService.secret(server, f);
            Sin sin = new Sin();
            sin.name = f.name();
            sin.emotion = told.get(1).substring(1);
            sin.wealth = f.wealth();
            sin.deed = told.get(3).substring(1);
            sin.who = told.get(4);
            v.sins.add(sin);
        }
        return v;
    }

    /** Meno duchovného je dané jeho úradom, nikde sa neukladá. */
    private static String name(String office) {
        java.util.UUID id = Church.clergy(office);
        int n = (int) Math.floorMod(id.getLeastSignificantBits(), 100_000L);
        String first = sk.realms.economy.people.Calendar.at(false, n);
        return office.startsWith("pope") ? first : first + " " + sk.realms.economy.people.Surnames.at(false, n);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

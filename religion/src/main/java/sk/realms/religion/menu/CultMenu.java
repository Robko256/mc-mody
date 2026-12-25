package sk.realms.religion.menu;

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
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.world.CultService;
import sk.realms.religion.world.People;

/** Okno kultu bez slotov. Údaje dostane len zakladateľ Elity. */
public class CultMenu extends AbstractContainerMenu {
    /** Pocity, ktorými vie pápež dať napísať EliNews (EliteApi.ink); poradie = tlačidlá a atramenty v Order Elity. */
    public static final List<Emotion> INKS = List.of(Emotion.FEAR, Emotion.ANGER, Emotion.CONTENT, Emotion.AMBITION);

    /** Človek v ktoromkoľvek zozname; {@code percent} a {@code days} znamenajú podľa zoznamu bystrosť, pripravenosť, vplyv alebo dni. */
    public static final class Row {
        public String id = "", name = "", role = "", place = "", emotion = "", cause = "", who = "";
        public int rank, percent, days, power;
        public boolean silent, reader, ripe;
    }

    public static final class Line {
        public long day;
        public String key = "";
        public List<String> args = new ArrayList<>();
    }

    public static final class View {
        /** Pocit, ktorým práve píšu EliNews (poradie v {@link #INKS}), −1 = žiadny. */
        public int wish = -1;
        public int level, influence, crypt, people, slots, hands, freedom, rite, task, reach, taken, sent, done;
        /** {@code crypt}: −1 nemá miesto, inak hotová úroveň. {@code quiet} = dni do tíchnutia. */
        public long quiet, price, upkeep, order, balance, given;
        public String up = "", ink = "", vacancy = "";
        public boolean here, dark;
        public List<Row> popes = new ArrayList<>(), members = new ArrayList<>(), subjects = new ArrayList<>(), found = new ArrayList<>(), chosen = new ArrayList<>(), targets = new ArrayList<>(), orders = new ArrayList<>();
        public List<Line> reports = new ArrayList<>();
        public String message = "";
        public boolean ok;
    }

    private @Nullable View view;

    public CultMenu(int containerId) { super(CultContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!CultService.god(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CultMenu(id), Component.translatable("container.realms_religion.cult")));
        if (sp.containerMenu instanceof CultMenu m) m.send(sp, null, Refusal.NONE);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    public void handle(ServerPlayer sp, CultNetwork.Action a, int number, String person) {
        if (!CultService.god(sp)) return;
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(server);
        UUID id = null;
        try {
            if (!person.isEmpty()) id = UUID.fromString(person);
        } catch (IllegalArgumentException bad) {
            return;
        }
        boolean needs = switch (a) {
            case SEAL, GRANT, LEVEL, FREEDOM, RITE, INK -> false;
            default -> true;
        };
        if (needs && id == null) return;
        Refusal r = switch (a) {
            case FOUND -> CultService.found(sp, id);
            case SEAL -> {
                if (c.pope() == null) yield Refusal.NO_POPE;
                if (c.site != null) yield Refusal.ALREADY;
                CultService.seal(sp);
                yield Refusal.NONE;
            }
            case GRANT -> CultService.grant(sp, false);
            case LEVEL -> CultService.grant(sp, true);
            case FREEDOM -> {
                c.freedom = Cult.Freedom.values()[Math.floorMod(number, 3)];
                yield Refusal.NONE;
            }
            case RITE -> CultService.rite(sp);
            case PROMOTE -> c.promote(person);
            case EXPEL -> CultService.expel(sp, id);
            case TAKE -> CultService.take(sp, id);
            case DROP -> c.drop(person, EconomyService.day(server));
            case CLAIM -> CultService.claim(sp, id);
            case SEND -> CultService.send(sp, id, true);
            case FREE -> CultService.send(sp, id, false);
            case ORDER -> CultService.order(sp, Cult.Task.of(number), id);
            case INK -> CultService.ink(sp, number >= 0 && number < INKS.size() ? INKS.get(number) : null);
        };
        CultData.get(server).setDirty();
        send(sp, a, r);
    }

    private void send(ServerPlayer sp, CultNetwork.@Nullable Action a, Refusal r) {
        View v = view(sp);
        v.ok = r == Refusal.NONE;
        v.message = !v.ok ? "realms_religion." + CultService.key(r) : a == null || a == CultNetwork.Action.FREEDOM ? "" : "realms_religion.ok." + a.name().toLowerCase(java.util.Locale.ROOT);
        CultNetwork.send(sp, new CultNetwork.Snapshot(containerId, CultNetwork.GSON.toJson(v)));
    }

    private static Row row(MinecraftServer server, String id, String name) {
        Row r = new Row();
        r.id = id;
        r.name = name;
        Folk.Person p = Folk.find(server, UUID.fromString(id));
        if (p != null && !p.roles().isEmpty()) {
            r.role = p.roles().getFirst().key();
            r.place = p.roles().getFirst().place();
        }
        return r;
    }

    private static Row row(MinecraftServer server, Folk.Person p) { return row(server, p.id().toString(), p.name()); }

    public static View view(ServerPlayer sp) {
        View v = new View();
        if (!CultService.god(sp)) return v;
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(server);
        long day = EconomyService.day(server);
        v.level = c.level;
        v.balance = CultService.balance(sp);
        if (c.pope() == null) for (Folk.Person p : People.popes(server, c, 4)) {
            Row r = row(server, p);
            r.percent = Minds.of(server, p.id()).trait(p.id(), Trait.WIT);
            r.power = Minds.of(server, p.id()).trait(p.id(), Trait.HONESTY);
            v.popes.add(r);
        }
        if (c.level == 0) return v;
        v.influence = c.influence;
        v.crypt = c.site == null ? -1 : c.site.built;
        v.people = Cult.people(c.level);
        v.slots = c.slots();
        v.hands = c.hands();
        v.freedom = c.freedom.ordinal();
        v.rite = (int) Math.max(0, c.rite + Cult.WEEK - day);
        v.quiet = c.quiet(day);
        v.price = CultService.price(sp);
        v.upkeep = c.upkeep(PriceLevel::live);
        v.order = Cult.orderPrice(PriceLevel::live);
        v.given = c.given;
        v.taken = c.taken;
        v.sent = c.sent;
        v.done = c.done;
        v.up = c.ready() == Refusal.NONE ? "" : CultService.key(c.ready());
        v.wish = EliteService.order(server).ink;
        v.vacancy = c.vacancy() == null ? "" : c.vacancy().name().toLowerCase(java.util.Locale.ROOT);
        v.here = CultService.present(sp);
        v.dark = sp.level().isDarkOutside();
        if (c.ink != null && day < c.inkUntil) {
            v.ink = c.ink.key();
            v.reach = c.inkReach;
        }
        for (Cult.Member m : c.members) {
            Row r = row(server, m.id, m.name);
            r.rank = m.rank.ordinal();
            r.days = (int) (day - m.since);
            r.silent = m.silent;
            v.members.add(r);
        }
        for (Cult.Subject s : c.subjects) {
            Row r = row(server, s.id, s.name);
            r.emotion = s.emotion.key();
            r.cause = s.cause;
            r.percent = (int) s.ready;
            r.ripe = s.ripe();
            r.power = s.power;
            r.days = (int) Math.ceil((100 - s.ready) / (100.0 / s.days * (1 + c.press(s.emotion, day) / 100.0)));
            v.subjects.add(r);
        }
        for (People.Pick p : People.subjects(server, c, 6)) {
            Row r = row(server, p.person());
            r.emotion = p.emotion().key();
            r.cause = p.cause();
            r.who = p.who();
            r.percent = p.level();
            r.days = c.prepare(p.level(), p.stubborn());
            r.reader = p.reader();
            v.found.add(r);
        }
        for (Cult.Chosen h : c.chosen) {
            Row r = row(server, h.id, h.name);
            r.emotion = h.emotion.key();
            r.power = h.power;
            v.chosen.add(r);
        }
        for (Folk.Person p : People.targets(server, c, 24)) {
            Row r = row(server, p);
            r.percent = p.standing();
            v.targets.add(r);
        }
        for (Cult.Order o : c.orders) {
            Row r = row(server, o.target, o.name);
            r.rank = o.task.ordinal();
            r.days = (int) Math.ceil(o.left);
            v.orders.add(r);
        }
        for (Cult.Report p : c.reports) {
            Line l = new Line();
            l.day = day - p.day;
            l.key = p.key;
            l.args = p.args;
            v.reports.add(l);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

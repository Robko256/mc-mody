package sk.realms.elite.judge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Party;
import sk.realms.elite.judge.Judge.Penalty;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.Rule;

/**
 * Okno prísah bez slotov. Sudca v ňom píše prísahy a vyberá moci, obyčajný účastník vidí len svoje prísahy a ponuku, na ktorú
 * má odpovedať. Rozpísaná prísaha žije len v okne na serveri.
 */
public class JudgeMenu extends AbstractContainerMenu {
    /** Prísaha tak, ako ju má hráč vidieť. */
    public static final class Row {
        public int id, kind, state, penalty, days, rate, x, z;
        public long left, bail, goal, done;
        public String a = "", b = "", item = "", place = "", breaker = "";
        /** Hráč ju môže splniť, rozviazať. */
        public boolean fulfil, release;
    }

    public static final class Person {
        public String id = "", name = "";
        public boolean player, you, office;
    }

    public static final class View {
        public boolean judge, ok;
        public int selected, rules, active;
        public long kept, broken;
        public List<Row> oaths = new ArrayList<>();
        public @Nullable Row offer;
        public @Nullable Row draft;
        public int first = -1, second = -1;
        public List<Person> people = new ArrayList<>();
        /** Okno sa otvorilo mocou Prísaha: ukáž hneď písanie. */
        public boolean write;
        public String message = "", why = "";
    }

    private static final int PEOPLE = 6;

    private @Nullable View view;
    final Oath draft = new Oath();
    List<Party> people = List.of();
    private boolean write;
    private @Nullable UUID aimed;

    public JudgeMenu(int containerId) { super(JudgeContent.MENU.get(), containerId); }

    /** Smie si hráč okno otvoriť: je Sudca, čaká naňho ponuka alebo má prísahu. */
    public static boolean allowed(ServerPlayer sp) {
        String me = sp.getUUID().toString();
        return JudgeService.is(sp) || JudgeService.offer(me) != null || JudgeService.judge(sp.level().getServer()).oaths.stream().anyMatch(o -> o.has(me));
    }

    public static void open(ServerPlayer sp) { open(sp, false, null); }

    /** Nová prísaha; {@code at} = na koho sa Sudca pozeral. */
    static void write(ServerPlayer sp, @Nullable LivingEntity at) { open(sp, true, at == null ? null : at.getUUID()); }

    private static void open(ServerPlayer sp, boolean write, @Nullable UUID aimed) {
        if (!allowed(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new JudgeMenu(id), Component.translatable("container.realms_elite.judge")));
        if (!(sp.containerMenu instanceof JudgeMenu m)) return;
        m.write = write;
        m.aimed = aimed;
        m.gather(sp);
        m.send(sp, Refusal.NONE);
    }

    public @Nullable View view() { return view; }

    public void setView(View view) { this.view = view; }

    /** Kto stojí dosť blízko, aby mohol prisahať; prvý je ten, na koho sa Sudca pozeral, posledný on sám. */
    private void gather(ServerPlayer sp) {
        if (!JudgeService.is(sp)) return;
        List<Party> out = new ArrayList<>();
        for (Entity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(JudgeService.NEAR), e -> e != sp && e.isAlive() && !e.isSpectator()).stream()
                .sorted(Comparator.comparing((LivingEntity e) -> !e.getUUID().equals(aimed)).thenComparingDouble(e -> e.distanceToSqr(sp))).toList()) {
            if (out.size() >= PEOPLE - 1) break;
            Party p = JudgeService.party(e);
            if (p != null) out.add(p);
        }
        out.add(JudgeService.party(sp));
        people = out;
        draft.a = out.size() > 1 ? out.getFirst() : new Party();
        draft.b = out.getLast();
        draft.goal = 1;
        ItemStack held = sp.getMainHandItem();
        draft.item = held.isEmpty() ? "minecraft:bread" : EconomyService.itemId(held);
        // Človeku z osady sa ponúka to, čo naozaj môže prisahať.
        if (!draft.a.player && !JudgeService.office(sp.level().getServer(), draft.a).isEmpty()) draft.kind = Kind.TAX;
    }

    void handle(ServerPlayer sp, JudgeNetwork.Action action, long number, String text) {
        MinecraftServer server = sp.level().getServer();
        Judge j = JudgeService.judge(server);
        int n = (int) Math.clamp(number, Integer.MIN_VALUE, Integer.MAX_VALUE);
        JudgeService.reason = "";
        Refusal r = switch (action) {
            case KIND -> {
                if (n < 0 || n >= Kind.WRITTEN) yield Refusal.UNKNOWN;
                draft.kind = Kind.of(n);
                yield Refusal.NONE;
            }
            case FIRST, SECOND -> {
                if (n < 0 || n >= people.size()) yield Refusal.UNKNOWN;
                Party p = people.get(n);
                boolean first = action == JudgeNetwork.Action.FIRST;
                // Kto už stojí na druhej strane, vymení si s ňou miesto.
                if ((first ? draft.b : draft.a).id.equals(p.id)) swap();
                else if (first) draft.a = p;
                else draft.b = p;
                yield Refusal.NONE;
            }
            case SWAP -> {
                swap();
                yield Refusal.NONE;
            }
            case DAYS -> {
                draft.days = n;
                yield n < 1 || n > Judge.LONGEST ? Refusal.AMOUNT : Refusal.NONE;
            }
            case GOAL -> {
                draft.goal = Math.max(0, number);
                yield Refusal.NONE;
            }
            case BAIL -> {
                draft.bail = Math.max(0, number);
                yield Refusal.NONE;
            }
            case ITEM -> {
                ItemStack held = sp.getMainHandItem();
                if (held.isEmpty()) yield Refusal.NO_ITEM;
                draft.item = EconomyService.itemId(held);
                yield Refusal.NONE;
            }
            case PENALTY -> {
                draft.penalty = Penalty.of(n);
                yield Refusal.NONE;
            }
            case PROPOSE -> propose(sp);
            case RULE -> {
                if (n < 0 || n >= Rule.values().length) yield Refusal.UNKNOWN;
                Refusal t = j.toggle(Rule.values()[n]);
                JudgeService.dirty(server);
                yield t == Refusal.FULL ? Refusal.BUSY : t;
            }
            case SELECT -> Edict.select(sp, n);
            case YES -> JudgeService.answer(sp, true);
            case NO -> JudgeService.answer(sp, false);
            case FULFIL -> JudgeService.fulfil(sp, n);
            case RELEASE -> JudgeService.release(sp, n);
            default -> null;
        };
        if (r == null) return;
        send(sp, r, action);
    }

    private void swap() {
        Party a = draft.a;
        draft.a = draft.b;
        draft.b = a;
    }

    /** Predloží kópiu rozpísanej prísahy, aby sa odoslaný text už nedal zmeniť. */
    private Refusal propose(ServerPlayer sp) {
        Oath o = new Oath();
        o.kind = draft.kind;
        o.a = draft.a;
        o.b = draft.b;
        o.days = draft.days;
        o.bail = draft.bail;
        o.penalty = !draft.a.player ? Penalty.MARK : draft.penalty;
        if (o.kind.due()) o.goal = draft.goal;
        if (o.kind == Kind.DELIVERY) o.item = draft.item;
        if (o.kind == Kind.BORDER) {
            o.level = sp.level().dimension().identifier().toString();
            o.x = sp.getBlockX();
            o.y = sp.getBlockY();
            o.z = sp.getBlockZ();
        }
        return JudgeService.propose(sp, o);
    }

    void refresh(ServerPlayer sp) { send(sp, Refusal.NONE); }

    private void send(ServerPlayer sp, Refusal r) { send(sp, r, null); }

    private void send(ServerPlayer sp, Refusal r, JudgeNetwork.@Nullable Action after) {
        View v = view(sp);
        v.ok = r == Refusal.NONE || r == Refusal.WAITING;
        if (r != Refusal.NONE) v.message = "realms_elite.judge." + (r == Refusal.WAITING ? "waiting" : after == JudgeNetwork.Action.RULE && r == Refusal.BUSY ? "refusal.rules" : JudgeService.key(r));
        else if (after == JudgeNetwork.Action.PROPOSE) v.message = "realms_elite.judge.sworn";
        if (r == Refusal.REFUSED) v.why = JudgeService.reason;
        if (v.judge) {
            v.draft = row(draft, sp, 0);
            if (draft.kind == Kind.TAX && !draft.a.player && !draft.a.id.isEmpty()) {
                v.draft.place = JudgeService.office(sp.level().getServer(), draft.a);
                if (sk.realms.elite.world.Influence.chamber != null && !v.draft.place.isEmpty()) v.draft.rate = sk.realms.elite.world.Influence.chamber.tax(sp.level().getServer(), v.draft.place);
            }
            if (draft.kind == Kind.BORDER) {
                v.draft.x = sp.getBlockX();
                v.draft.z = sp.getBlockZ();
            }
            for (int i = 0; i < people.size(); i++) {
                Party p = people.get(i);
                Person x = new Person();
                x.id = p.id;
                x.name = p.name;
                x.player = p.player;
                x.you = p.id.equals(sp.getUUID().toString());
                x.office = !p.player && !JudgeService.office(sp.level().getServer(), p).isEmpty();
                v.people.add(x);
                if (p.id.equals(draft.a.id)) v.first = i;
                if (p.id.equals(draft.b.id)) v.second = i;
            }
            v.write = write;
            write = false;
        }
        JudgeNetwork.send(sp, new JudgeNetwork.Snapshot(containerId, JudgeNetwork.GSON.toJson(v)));
    }

    private static Row row(Oath o, ServerPlayer sp, long today) {
        Row r = new Row();
        String me = sp.getUUID().toString();
        r.id = o.id;
        r.kind = o.kind.ordinal();
        r.state = o.state.ordinal();
        r.penalty = o.penalty.ordinal();
        r.days = o.days;
        r.left = o.left(today);
        r.bail = o.bail;
        r.goal = o.goal;
        r.done = o.done;
        r.a = o.a.name;
        r.b = o.b.name;
        r.item = o.item;
        r.place = o.place;
        r.rate = o.rate;
        r.x = o.x;
        r.z = o.z;
        r.breaker = o.breaker.isEmpty() ? "" : o.party(o.breaker) == null ? "" : o.party(o.breaker).name;
        r.fulfil = o.active() && o.kind.due() && o.a.id.equals(me) && o.id > 0;
        r.release = o.active() && o.id > 0 && (JudgeService.is(sp) || !o.kind.mutual() && o.b.id.equals(me));
        return r;
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        MinecraftServer server = sp.level().getServer();
        Judge j = JudgeService.judge(server);
        String me = sp.getUUID().toString();
        long day = JudgeService.day(server);
        v.judge = j.is(sp.getUUID());
        for (Oath o : j.oaths) if (v.judge || o.has(me)) v.oaths.add(row(o, sp, day));
        // Živé podľa termínu, potom skončené od najnovšej.
        v.oaths.sort(Comparator.comparing((Row r) -> r.state != Judge.State.ACTIVE.ordinal()).thenComparingLong(r -> r.state == Judge.State.ACTIVE.ordinal() ? r.left : 0).thenComparingInt(r -> -r.id));
        JudgeService.Pending p = JudgeService.offer(me);
        if (p != null) v.offer = row(p.oath, sp, day);
        if (!v.judge) return v;
        v.selected = j.selected.ordinal();
        v.rules = j.rules;
        v.active = j.active().size();
        v.kept = j.kept;
        v.broken = j.broken;
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}

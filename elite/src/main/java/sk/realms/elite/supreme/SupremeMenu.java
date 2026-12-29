package sk.realms.elite.supreme;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.world.EliteService;

/** Okno Supreme: čo chce a ako na tom zakladateľ je. Čítať sa dá všade, odpovedá sa len na hviezde na Dvore. */
public class SupremeMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<SupremeMenu>> TYPE = MENUS.register("supreme", () -> new MenuType<>((id, inv) -> new SupremeMenu(id), FeatureFlags.VANILLA_SET));
    private static final Gson GSON = new Gson();

    /** Prijať ponuku, odmietnuť, pýtať si radu, otázku na jeho túžby, pokojný polrok, vzdať sa cieľa. */
    public enum Action { TAKE, REFUSE, ADVICE, ASK, REST, LEAVE }

    /** Jeden cieľ, ako ho vidí hráč. */
    public static final class Aim {
        public String deed = "", name = "", kind = "", twist = "";
        public int unit, left, days, held, hold, percent;
        public long from, now, to;
        public boolean loose, down;
        public List<String> terms = new ArrayList<>();
        public List<Boolean> broken = new ArrayList<>();
    }

    public static final class View {
        public boolean awake, here, mayRefuse, mayRest, mayAsk, debt;
        public long worth, wealth;
        public int steady, rich, asleep, mood, half;
        public List<String> said = new ArrayList<>();
        public @Nullable Aim goal;
        public List<Aim> offers = new ArrayList<>();
        /** Posledné ciele: čin, meno, ako dopadli; najnovší prvý. */
        public List<String[]> past = new ArrayList<>();
    }

    private @Nullable View view;

    public SupremeMenu(int containerId) { super(TYPE.get(), containerId); }

    public static void register(IEventBus bus) { MENUS.register(bus); }

    public static boolean known(ServerPlayer sp) { return EliteService.founder(sp) && SupremeService.supreme(sp.level().getServer()).met; }

    public static void open(ServerPlayer sp) {
        if (!known(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SupremeMenu(id), Component.translatable("container.realms_elite.supreme")));
        if (sp.containerMenu instanceof SupremeMenu m) m.send(sp);
    }

    public @Nullable View view() { return view; }

    public void send(ServerPlayer sp) { SupremeNetwork.send(sp, new Snapshot(containerId, GSON.toJson(view(sp)))); }

    private static Aim aim(Supreme.Goal g) {
        Aim a = new Aim();
        a.deed = g.deed().key();
        a.name = g.name;
        a.kind = g.kind().key();
        a.twist = g.twist == 0 ? "" : g.turned().key();
        a.unit = g.deed().unit.ordinal();
        a.left = g.left;
        a.days = g.days;
        a.held = g.held;
        a.hold = g.hold;
        a.percent = Math.max(0, g.percent());
        a.from = g.from;
        a.now = g.now;
        a.to = g.to;
        a.loose = g.loose;
        a.down = g.deed().down();
        for (Supreme.Oath o : g.oaths) {
            a.terms.add(o.term().key());
            a.broken.add(o.broken);
        }
        return a;
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        Supreme s = SupremeService.supreme(sp.level().getServer());
        Supreme.Rules rules = SupremeConfig.rules();
        v.awake = s.awake;
        v.here = SupremeService.near(sp);
        v.worth = Worth.of(sp.level().getServer(), sp.getUUID());
        v.wealth = rules.wealth();
        v.steady = rules.steady();
        v.rich = s.rich;
        if (!s.awake) return v;
        v.asleep = s.asleep;
        v.mood = s.mood();
        v.debt = s.debt;
        v.mayRefuse = v.here && s.mayRefuse();
        v.mayRest = v.here && s.mayRest();
        v.mayAsk = v.here && s.mayAsk();
        v.half = rules.half() - Math.floorMod(s.age, rules.half());
        v.said.addAll(s.last);
        if (s.goal != null) v.goal = aim(s.goal);
        s.offers.forEach(g -> v.offers.add(aim(g)));
        for (int i = s.past.size() - 1; i >= Math.max(0, s.past.size() - 6); i--) {
            Supreme.Past p = s.past.get(i);
            v.past.add(new String[] {sk.realms.elite.core.Deed.of(p.deed).key(), p.name, Supreme.End.values()[p.end].name().toLowerCase(java.util.Locale.ROOT)});
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer sp) || known(sp); }

    // ------------------------------------------------------------------ sieť

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("supreme"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of((b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, 1 << 14), b -> new Snapshot(b.readVarInt(), b.readUtf(1 << 14)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("supreme_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof SupremeMenu menu && menu.containerId == p.containerId()) menu.view = GSON.fromJson(p.json(), View.class);
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] all = Action.values();
            if (c.player() instanceof ServerPlayer sp && p.action() >= 0 && p.action() < all.length && sp.containerMenu instanceof SupremeMenu menu && menu.containerId == p.containerId() && known(sp)) {
                SupremeService.answer(sp, all[p.action()], p.number());
                menu.send(sp);
            }
        });
    }
}

package sk.realms.elite.astral;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;

/** Okno spojenia: čo človek cíti a akú emóciu mu zakladateľ vnúti. Bez slotov, o všetkom rozhoduje server. */
public class MeetingMenu extends AbstractContainerMenu {
    /** Sila vnútenej emócie v % a na koľko dní. */
    public static final int LEVEL = 90, DAYS = 7;

    public enum Action { IMPOSE, RELEASE, END }

    public static final class View {
        public String name = "", role = "", place = "", message = "";
        /** Sila každej emócie v % v poradí {@link Emotion}; {@code held} = vnútené zakladateľom. */
        public List<Integer> levels = new ArrayList<>();
        public List<Boolean> held = new ArrayList<>();
        public int left;
    }

    private static final Gson GSON = new Gson();
    private @Nullable View view;

    public MeetingMenu(int containerId) { super(EliteContent.MEETING.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (Meeting.person(sp) == null) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new MeetingMenu(id), Component.translatable("container.realms_elite.meeting")));
        if (sp.containerMenu instanceof MeetingMenu m) m.send(sp, "");
    }

    public @Nullable View view() { return view; }

    public void handle(ServerPlayer sp, Action action, int number) {
        UUID who = Meeting.person(sp);
        if (who == null) return;
        MinecraftServer server = sp.level().getServer();
        switch (action) {
            case END -> {
                Meeting.end(server);
                return;
            }
            case IMPOSE -> {
                if (number < 0 || number >= Emotion.values().length) return;
                impose(server, sp.getUUID(), who, Emotion.values()[number]);
                send(sp, "realms_elite.meeting.imposed");
            }
            case RELEASE -> {
                Minds.release(server, who, null);
                send(sp, "realms_elite.meeting.released");
            }
        }
    }

    /** Človek cíti len jednu vnútenú emóciu; nová nahradí starú a jej opak potlačí. */
    public static void impose(MinecraftServer server, UUID founder, UUID who, Emotion e) {
        Minds.release(server, who, null);
        Minds.impose(server, who, e, LEVEL, "", founder.toString(), DAYS);
        if (e == Emotion.CONTENT) Minds.impose(server, who, Emotion.FEAR, 0, "", founder.toString(), DAYS);
        if (e == Emotion.FEAR) Minds.impose(server, who, Emotion.CONTENT, 0, "", founder.toString(), DAYS);
    }

    private void send(ServerPlayer sp, String message) {
        View v = view(sp);
        v.message = message;
        if (sp.connection != null && sp.connection.hasChannel(Snapshot.TYPE)) PacketDistributor.sendToPlayer(sp, new Snapshot(containerId, GSON.toJson(v)));
    }

    public static View view(ServerPlayer sp) {
        View v = new View();
        UUID who = Meeting.person(sp);
        if (who == null) return v;
        MinecraftServer server = sp.level().getServer();
        v.name = Meeting.name();
        v.left = Meeting.left(server);
        Folk.Person p = Folk.find(server, who);
        if (p != null && !p.roles().isEmpty()) {
            v.role = p.roles().getFirst().key();
            v.place = p.roles().getFirst().place();
        }
        long day = Minds.day(server);
        Mind m = Minds.of(server, who);
        for (Emotion e : Emotion.values()) {
            v.levels.add(m.level(e, day));
            v.held.add(m.imposed(e, null, day) > 0);
        }
        return v;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer sp) || Meeting.person(sp) != null; }

    // ------------------------------------------------------------------ sieť

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("meeting"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of((b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, 1 << 12), b -> new Snapshot(b.readVarInt(), b.readUtf(1 << 12)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("meeting_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof MeetingMenu menu && menu.containerId == payload.containerId()) menu.view = GSON.fromJson(payload.json(), View.class);
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            Action[] all = Action.values();
            if (context.player() instanceof ServerPlayer sp && payload.action() >= 0 && payload.action() < all.length && sp.containerMenu instanceof MeetingMenu menu && menu.containerId == payload.containerId())
                menu.handle(sp, all[payload.action()], payload.number());
        });
    }
}

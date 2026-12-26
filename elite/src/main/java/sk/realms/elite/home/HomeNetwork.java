package sk.realms.elite.home;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.ManorService;

/** Správy domu: tlačidlo výťahu, obrys domu pred stavbou a odpoveď naň. */
public final class HomeNetwork {
    /** Obrys kreslí client/HomeGhost. */
    public static Consumer<Ghost> onGhost = g -> { };

    private HomeNetwork() { }

    static void register(PayloadRegistrar r) {
        r.playToServer(LiftMenu.Go.TYPE, LiftMenu.Go.CODEC, (g, c) -> {
            if (c.player() instanceof ServerPlayer sp && sp.containerMenu instanceof LiftMenu m && m.containerId == g.menu()) m.go(sp, g.up());
        });
        r.playToServer(Answer.TYPE, Answer.CODEC, (a, c) -> {
            if (c.player() instanceof ServerPlayer sp) ManorService.answer(sp, a.yes());
        });
        r.playToClient(Ghost.TYPE, Ghost.CODEC, (g, c) -> onGhost.accept(g));
    }

    public static void show(ServerPlayer sp, @Nullable Ghost g) {
        if (sp.connection != null && sp.connection.hasChannel(Ghost.TYPE)) PacketDistributor.sendToPlayer(sp, g == null ? new Ghost(false, 0, 0, 0, 0, false) : g);
    }

    /** Kde by dom stál; {@code fits} = môže sa stavať. */
    public record Ghost(boolean on, int x, int y, int z, int turn, boolean fits) implements CustomPacketPayload {
        public static final Type<Ghost> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "home_ghost"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ghost> CODEC = StreamCodec.of((b, g) -> {
            b.writeBoolean(g.on);
            b.writeInt(g.x);
            b.writeInt(g.y);
            b.writeInt(g.z);
            b.writeByte(g.turn);
            b.writeBoolean(g.fits);
        }, b -> new Ghost(b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readByte(), b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Answer(boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "home_answer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.of((b, a) -> b.writeBoolean(a.yes), b -> new Answer(b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}

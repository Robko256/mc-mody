package sk.realms.economy.motion;

import java.util.function.BiConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Avatar;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.economy.RealmsEconomy;

/**
 * Gestá ľudských postáv pre všetky moduly. Server povie len ktoré gesto a kto; pohyb prehrá klient (client/motion/Motions) knižnicou
 * Player Animation Library. Gesto je iba na pohľad: účinok moci nikdy nečaká na animáciu. Súbory: assets/(mod)/player_animations.
 */
public final class Motion {
    private static final double SEEN = 64;
    /** Naplní klient; na serveri ostáva prázdne. */
    public static BiConsumer<Integer, Identifier> onPlay = (entity, gesture) -> { };

    private Motion() {
    }

    public record Play(int entity, Identifier gesture) implements CustomPacketPayload {
        public static final Type<Play> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "gesture"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Play> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.entity);
            b.writeIdentifier(p.gesture);
        }, b -> new Play(b.readVarInt(), b.readIdentifier()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) { registrar.playToClient(Play.TYPE, Play.CODEC, (payload, context) -> onPlay.accept(payload.entity(), payload.gesture())); }

    /** Spoločné gesto zo súpravy REALMS. */
    public static void play(Avatar who, Gesture gesture) { play(who, gesture.id); }

    /** Vlastné gesto modulu. */
    public static void play(Avatar who, Identifier gesture) {
        if (!(who.level() instanceof ServerLevel level)) return;
        Play payload = new Play(who.getId(), gesture);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(who) < SEEN * SEEN && p.connection != null && p.connection.hasChannel(Play.TYPE)) PacketDistributor.sendToPlayer(p, payload);
    }
}

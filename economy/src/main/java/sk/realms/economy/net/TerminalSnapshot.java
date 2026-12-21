package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: stav platobného terminálu pre majiteľa alebo zákazníka. */
public record TerminalSnapshot(int containerId, boolean owner, boolean registered, boolean paid, String ownerName, long terminalId,
                               long price, long fee, int feeBps, boolean cardOk, long balance,
                               String messageKey, long messageAmount, boolean messageOk) implements CustomPacketPayload {

    public static final Type<TerminalSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "terminal_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalSnapshot> STREAM_CODEC = StreamCodec.of(TerminalSnapshot::write, TerminalSnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, TerminalSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeBoolean(s.owner);
        buf.writeBoolean(s.registered);
        buf.writeBoolean(s.paid);
        buf.writeUtf(s.ownerName, 64);
        buf.writeVarLong(s.terminalId);
        buf.writeVarLong(s.price);
        buf.writeVarLong(s.fee);
        buf.writeVarInt(s.feeBps);
        buf.writeBoolean(s.cardOk);
        buf.writeLong(s.balance);
        buf.writeUtf(s.messageKey, 128);
        buf.writeVarLong(s.messageAmount);
        buf.writeBoolean(s.messageOk);
    }

    private static TerminalSnapshot read(RegistryFriendlyByteBuf buf) {
        return new TerminalSnapshot(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(64),
                buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), buf.readLong(),
                buf.readUtf(128), buf.readVarLong(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

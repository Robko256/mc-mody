package sk.realms.economy.net;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: otvoriť kartu človeka alebo sa s ním porozprávať. Či hráč smie, rozhoduje server. */
public record PersonRequest(UUID person, boolean talk) implements CustomPacketPayload {
    public static final Type<PersonRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "person_request"));

    public static final StreamCodec<ByteBuf, PersonRequest> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, PersonRequest::person, ByteBufCodecs.BOOL, PersonRequest::talk, PersonRequest::new);

    @Override
    public Type<PersonRequest> type() { return TYPE; }
}

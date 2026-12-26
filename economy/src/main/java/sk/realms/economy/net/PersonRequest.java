package sk.realms.economy.net;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: otvoriť kartu človeka, porozprávať sa s ním alebo otvoriť jeho prácu a bývanie. Či hráč smie, rozhoduje server. */
public record PersonRequest(UUID person, int action) implements CustomPacketPayload {
    public static final int CARD = 0, TALK = 1, BOOK = 2, /** Možnosť z {@link PersonSnapshot.Plea}: {@code CHOICE + id}. */ CHOICE = 10;

    public static final Type<PersonRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "person_request"));

    public static final StreamCodec<ByteBuf, PersonRequest> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, PersonRequest::person, ByteBufCodecs.VAR_INT, PersonRequest::action, PersonRequest::new);

    @Override
    public Type<PersonRequest> type() { return TYPE; }
}

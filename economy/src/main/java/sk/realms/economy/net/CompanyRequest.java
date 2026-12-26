package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: požiadavka v registri firiem (založenie, výber firmy, vklad, výber, ľudia, terminál, zatvorenie).
 * Je to len žiadosť – server overí okno, vlastníka firmy, pravidlá registra a zostatky.
 *
 * @param text   ID firmy, meno hráča alebo ID zamestnanca (podľa akcie)
 * @param a      počet ľudí
 * @param b      stupeň vzdelania
 * @param amount mzda
 */
public record CompanyRequest(int containerId, int action, String text, int a, int b, long amount) implements CustomPacketPayload {
    public static final int SELECT = 1;
    public static final int NPC_WORKERS = 4;
    public static final int HIRE_PLAYER = 5;
    public static final int DISMISS = 6;
    public static final int CLOSE = 7;
    /** Najme alebo prepustí plateného účtovníka vybranej firmy. */
    public static final int ACCOUNTANT = 11;
    /** Vydá stavebný plán stavby {@code text} vybranej firme. */
    public static final int VENUE_PLAN = 12;
    /** Zbúra naposledy postavenú stavbu vybranej firmy. */
    public static final int VENUE_RAZE = 13;
    public static final int MAX_TEXT = 64;

    public static final Type<CompanyRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "company_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CompanyRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.text, MAX_TEXT);
                buf.writeVarInt(r.a);
                buf.writeVarInt(r.b);
                buf.writeVarLong(r.amount);
            },
            buf -> new CompanyRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(MAX_TEXT), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() {
        return action >= SELECT && action <= VENUE_RAZE && amount >= 0 && amount <= AmountRequest.MAX && a >= 0 && b >= 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

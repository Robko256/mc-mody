package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: firmy hráča a okná, ktoré si môže otvoriť odkiaľkoľvek (JSON). */
public record HubSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 18;

    /** Odkaz na okno: {@code target} = {@link sk.realms.economy.world.HubService.Target}. */
    public record Link(int target, String id) { }

    public record Firm(String id, String name, String type, long balance, List<Link> links) { }

    /** {@code note} = meno banky a podobne; {@code open} = či sa dá otvoriť hneď. */
    public record Service(int target, String id, String note, boolean open) { }

    public static final class View {
        public long balance;
        public List<Firm> firms = new ArrayList<>();
        public List<Service> services = new ArrayList<>();
    }

    public static final Type<HubSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "hub_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HubSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new HubSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<HubSnapshot> type() { return TYPE; }
}

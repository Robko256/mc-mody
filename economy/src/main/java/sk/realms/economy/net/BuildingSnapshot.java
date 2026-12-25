package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: stav budovy pre jej správcu (JSON). */
public record BuildingSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 16;

    /** {@code key} = čo sa stalo, {@code minute} = minúta herného dňa od polnoci. */
    public record Entry(long day, int minute, String key, String who) { }

    public static final class View {
        public String name = "", venue = "", pin = "";
        public int hours, inside, served, clerks;
        public boolean open, lights, alarm;
        public long balance;
        /** 0 = budova, inak trezorové dvere alebo sejf ({@code VaultService}); {@code room} = počet voľných blokov uzavretej miestnosti, 0 = nie je uzavretá. */
        public int kind, close, room;
        public boolean sensor;
        public List<String> guests = new ArrayList<>();
        public List<Entry> log = new ArrayList<>();
    }

    public static final Type<BuildingSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "building_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BuildingSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new BuildingSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<BuildingSnapshot> type() { return TYPE; }
}

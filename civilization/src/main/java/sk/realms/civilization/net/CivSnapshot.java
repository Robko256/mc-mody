package sk.realms.civilization.net;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.StreamDecoder;
import net.minecraft.network.codec.StreamEncoder;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.RealmsCivilization;

/** Server → klient: čo zobrazí správa osady. Klient nič nepočíta, plány stavieb pozná z modu. */
public record CivSnapshot(int containerId, int place, String name, String ownerName, boolean owner, long day, int radius, Numbers numbers,
                          boolean migrationOpen, int migration, int focus, boolean focusLocked, List<Integer> materials, UUID here,
                          List<ProblemLine> problems, List<CitizenLine> citizens, List<StockLine> stock, List<MoveLine> moves, List<SiteLine> sites) implements CustomPacketPayload {
    public static final int MAX_CITIZENS = 200, MAX_STOCK = 160;
    public static final UUID NONE = new UUID(0, 0);

    public record Numbers(boolean townHall, int population, int beds, int homeless, int warehouses, int shelves, int slotsUsed, int slotsTotal, long food, long foodDaysTenths) {
    }

    public record ProblemLine(int problem, int value) {
    }

    /** {@code home}: kľúč druhu budovy, „own“ mimo stavieb osady, prázdne bez postele. */
    public record CitizenLine(UUID id, String name, int age, boolean female, int role, int job, String home, UUID homeSite, boolean hungry, boolean sleeping, UUID site) {
    }

    public record StockLine(ItemStackTemplate item, long count) {
    }

    public record MoveLine(long day, int reason, ItemStackTemplate item, long count) {
    }

    /** {@code need}: suroviny podľa poradia {@code Material} (kusy, ktoré stavba ešte spotrebuje), {@code missing}: z nich chýba v sklade. */
    public record SiteLine(UUID id, String plan, int state, int status, int percent, int crew, List<Integer> need, List<Integer> missing, BlockPos at) {
    }

    public static final Type<CivSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CivSnapshot> STREAM_CODEC = StreamCodec.of(CivSnapshot::write, CivSnapshot::read);

    private static <T> void list(RegistryFriendlyByteBuf buf, List<T> list, StreamEncoder<RegistryFriendlyByteBuf, T> w) {
        buf.writeCollection(list, (b, v) -> w.encode(buf, v));
    }

    private static <T> List<T> list(RegistryFriendlyByteBuf buf, StreamDecoder<RegistryFriendlyByteBuf, T> r) {
        return buf.readList(b -> r.decode(buf));
    }

    private static void ints(RegistryFriendlyByteBuf buf, List<Integer> v) { buf.writeCollection(v, (b, i) -> b.writeVarInt(i)); }
    private static List<Integer> ints(RegistryFriendlyByteBuf buf) { return buf.readList(b -> b.readVarInt()); }

    private static void write(RegistryFriendlyByteBuf buf, CivSnapshot s) {
        buf.writeVarInt(s.containerId).writeVarInt(s.place).writeUtf(s.name, 64).writeUtf(s.ownerName, 64);
        buf.writeBoolean(s.owner);
        buf.writeVarLong(s.day).writeVarInt(s.radius);
        Numbers n = s.numbers;
        buf.writeBoolean(n.townHall);
        buf.writeVarInt(n.population).writeVarInt(n.beds).writeVarInt(n.homeless).writeVarInt(n.warehouses).writeVarInt(n.shelves)
                .writeVarInt(n.slotsUsed).writeVarInt(n.slotsTotal).writeVarLong(n.food);
        buf.writeLong(n.foodDaysTenths);
        buf.writeBoolean(s.migrationOpen);
        buf.writeVarInt(s.migration).writeVarInt(s.focus);
        buf.writeBoolean(s.focusLocked);
        ints(buf, s.materials);
        buf.writeUUID(s.here);
        list(buf, s.problems, (b, p) -> b.writeVarInt(p.problem).writeVarInt(p.value));
        list(buf, s.citizens, (b, c) -> {
            b.writeUUID(c.id);
            b.writeUtf(c.name, 64).writeVarInt(c.age);
            b.writeBoolean(c.female);
            b.writeVarInt(c.role).writeVarInt(c.job).writeUtf(c.home, 32).writeUUID(c.homeSite);
            b.writeBoolean(c.hungry);
            b.writeBoolean(c.sleeping);
            b.writeUUID(c.site);
        });
        list(buf, s.stock, (b, l) -> {
            ItemStackTemplate.STREAM_CODEC.encode(b, l.item);
            b.writeVarLong(l.count);
        });
        list(buf, s.moves, (b, m) -> {
            b.writeVarLong(m.day).writeVarInt(m.reason);
            ItemStackTemplate.STREAM_CODEC.encode(b, m.item);
            b.writeLong(m.count);
        });
        list(buf, s.sites, (b, x) -> {
            b.writeUUID(x.id);
            b.writeUtf(x.plan, 64).writeVarInt(x.state).writeVarInt(x.status).writeVarInt(x.percent).writeVarInt(x.crew);
            ints(b, x.need);
            ints(b, x.missing);
            b.writeBlockPos(x.at);
        });
    }

    private static CivSnapshot read(RegistryFriendlyByteBuf buf) {
        return new CivSnapshot(buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readUtf(64), buf.readBoolean(), buf.readVarLong(), buf.readVarInt(),
                new Numbers(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readLong()),
                buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), ints(buf), buf.readUUID(),
                list(buf, b -> new ProblemLine(b.readVarInt(), b.readVarInt())),
                list(buf, b -> new CitizenLine(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readUtf(32), b.readUUID(), b.readBoolean(), b.readBoolean(), b.readUUID())),
                list(buf, b -> new StockLine(ItemStackTemplate.STREAM_CODEC.decode(b), b.readVarLong())),
                list(buf, b -> new MoveLine(b.readVarLong(), b.readVarInt(), ItemStackTemplate.STREAM_CODEC.decode(b), b.readLong())),
                list(buf, b -> new SiteLine(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), ints(b), ints(b), b.readBlockPos())));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package sk.realms.civilization.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.RealmsCivilization;

/** Server → klient: čo zobrazí prehľad osady (radnica, kronika). Klient nič nepočíta. */
public record TownHallSnapshot(int containerId, String name, String ownerName, boolean owner, long day, int radius,
                               boolean townHall, int population, int beds, int homeless, int warehouses,
                               int slotsUsed, int slotsTotal, long food, long foodDaysTenths, boolean migrationOpen,
                               int migration, boolean stale, List<ProblemLine> problems, List<CitizenLine> citizens,
                               List<StockLine> stock) implements CustomPacketPayload {
    public static final int MAX_CITIZENS = 200;
    public static final int MAX_STOCK = 64;

    public record ProblemLine(int problem, int value) {
    }

    public record CitizenLine(String name, int age, boolean female, int role, boolean home, boolean hungry, boolean sleeping) {
    }

    public record StockLine(String item, long count) {
    }

    public static final Type<TownHallSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "town_hall_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownHallSnapshot> STREAM_CODEC = StreamCodec.of(TownHallSnapshot::write, TownHallSnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, TownHallSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeUtf(s.name, 64);
        buf.writeUtf(s.ownerName, 64);
        buf.writeBoolean(s.owner);
        buf.writeVarLong(s.day);
        buf.writeVarInt(s.radius);
        buf.writeBoolean(s.townHall);
        buf.writeVarInt(s.population);
        buf.writeVarInt(s.beds);
        buf.writeVarInt(s.homeless);
        buf.writeVarInt(s.warehouses);
        buf.writeVarInt(s.slotsUsed);
        buf.writeVarInt(s.slotsTotal);
        buf.writeVarLong(s.food);
        buf.writeLong(s.foodDaysTenths);
        buf.writeBoolean(s.migrationOpen);
        buf.writeVarInt(s.migration);
        buf.writeBoolean(s.stale);
        buf.writeVarInt(s.problems.size());
        for (ProblemLine p : s.problems) {
            buf.writeVarInt(p.problem);
            buf.writeVarInt(p.value);
        }
        buf.writeVarInt(s.citizens.size());
        for (CitizenLine c : s.citizens) {
            buf.writeUtf(c.name, 64);
            buf.writeVarInt(c.age);
            buf.writeBoolean(c.female);
            buf.writeVarInt(c.role);
            buf.writeBoolean(c.home);
            buf.writeBoolean(c.hungry);
            buf.writeBoolean(c.sleeping);
        }
        buf.writeVarInt(s.stock.size());
        for (StockLine l : s.stock) {
            buf.writeUtf(l.item, 128);
            buf.writeVarLong(l.count);
        }
    }

    private static TownHallSnapshot read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        String name = buf.readUtf(64);
        String ownerName = buf.readUtf(64);
        boolean owner = buf.readBoolean();
        long day = buf.readVarLong();
        int radius = buf.readVarInt();
        boolean hall = buf.readBoolean();
        int pop = buf.readVarInt();
        int beds = buf.readVarInt();
        int homeless = buf.readVarInt();
        int wh = buf.readVarInt();
        int used = buf.readVarInt();
        int total = buf.readVarInt();
        long food = buf.readVarLong();
        long days = buf.readLong();
        boolean open = buf.readBoolean();
        int migration = buf.readVarInt();
        boolean stale = buf.readBoolean();
        int n = Math.min(buf.readVarInt(), 16);
        List<ProblemLine> problems = new ArrayList<>(n);
        for (int i = 0; i < n; i++) problems.add(new ProblemLine(buf.readVarInt(), buf.readVarInt()));
        n = Math.min(buf.readVarInt(), MAX_CITIZENS);
        List<CitizenLine> citizens = new ArrayList<>(n);
        for (int i = 0; i < n; i++) citizens.add(new CitizenLine(buf.readUtf(64), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));
        n = Math.min(buf.readVarInt(), MAX_STOCK);
        List<StockLine> stock = new ArrayList<>(n);
        for (int i = 0; i < n; i++) stock.add(new StockLine(buf.readUtf(128), buf.readVarLong()));
        return new TownHallSnapshot(id, name, ownerName, owner, day, radius, hall, pop, beds, homeless, wh, used, total,
                food, days, open, migration, stale, problems, citizens, stock);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

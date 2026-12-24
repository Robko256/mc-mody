package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStackTemplate;

/** Vzťah sídla k ostatným sídlam toho istého hráča: druh, vystrojená výprava osadníkov, stále zásobovanie a Nether. */
public final class Outlook {
    /** Kusy jedného tovaru. */
    public record Load(ItemStackTemplate item, int count) {
        public static final Codec<Load> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Load::item),
                Codec.INT.fieldOf("count").forGetter(Load::count)).apply(i, Load::new));
    }

    /** Osadníci pripravení na cestu; náklad už odišiel zo skladu a stane sa prvou zásobou nového sídla. */
    public record Charter(SettlementKind kind, List<Load> load) {
        static final Codec<Charter> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(SettlementKind::of, SettlementKind::key).fieldOf("kind").forGetter(Charter::kind),
                Load.CODEC.listOf().fieldOf("load").forGetter(Charter::load)).apply(i, Charter::new));
    }

    /** Toto sídlo má mať vždy aspoň {@code keep} kusov; chýbajúce posiela sídlo {@code from}. */
    public record Order(ItemStackTemplate item, int keep, UUID from) {
        static final Codec<Order> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Order::item),
                Codec.INT.fieldOf("keep").forGetter(Order::keep),
                UUIDUtil.CODEC.fieldOf("from").forGetter(Order::from)).apply(i, Order::new));
    }

    /** Výprava do Netheru: kto šiel a kedy sa vráti (herný čas). */
    public record Expedition(List<UUID> members, long depart, long arrive) {
        static final Codec<Expedition> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.listOf().fieldOf("members").forGetter(Expedition::members),
                Codec.LONG.fieldOf("depart").forGetter(Expedition::depart),
                Codec.LONG.fieldOf("arrive").forGetter(Expedition::arrive)).apply(i, Expedition::new));

        public int percent(long time) { return (int) Math.max(0, Math.min(100, (time - depart) * 100 / Math.max(1, arrive - depart))); }
    }

    public static final int MAX_ORDERS = 8;

    static final Codec<Outlook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.xmap(SettlementKind::of, SettlementKind::key).optionalFieldOf("kind", SettlementKind.TOWN).forGetter(o -> o.kind),
            Charter.CODEC.optionalFieldOf("charter").forGetter(o -> Optional.ofNullable(o.charter)),
            Order.CODEC.listOf().optionalFieldOf("orders", List.of()).forGetter(o -> o.orders),
            BlockPos.CODEC.optionalFieldOf("portal").forGetter(o -> Optional.ofNullable(o.portal)),
            Expedition.CODEC.optionalFieldOf("expedition").forGetter(o -> Optional.ofNullable(o.expedition)),
            Codec.BOOL.optionalFieldOf("standing", false).forGetter(o -> o.standing),
            Codec.INT.optionalFieldOf("trips", 0).forGetter(o -> o.trips),
            Load.CODEC.listOf().optionalFieldOf("found", List.of()).forGetter(o -> o.found),
            Codec.INT.optionalFieldOf("hurt", 0).forGetter(o -> o.hurt),
            Codec.BOOL.optionalFieldOf("subsidy", true).forGetter(o -> o.subsidy)
    ).apply(i, (kind, charter, orders, portal, expedition, standing, trips, found, hurt, subsidy) -> {
        Outlook o = new Outlook();
        o.kind = kind;
        o.charter = charter.orElse(null);
        o.orders.addAll(orders);
        o.portal = portal.orElse(null);
        o.expedition = expedition.orElse(null);
        o.standing = standing;
        o.trips = trips;
        o.found.addAll(found);
        o.hurt = hurt;
        o.subsidy = subsidy;
        return o;
    }));

    public SettlementKind kind = SettlementKind.TOWN;
    public Charter charter;
    public final List<Order> orders = new ArrayList<>();
    /** Portál do Netheru na území osady. */
    public BlockPos portal;
    public Expedition expedition;
    /** Po návrate sa hneď chystá ďalšia výprava. */
    public boolean standing;
    public int trips;
    /** Čo priniesla posledná výprava a koľkí sa vrátili zranení. */
    public final List<Load> found = new ArrayList<>();
    public int hurt;
    /** Hlavné sídlo dopláca mzdy, keď pokladnica nestačí. */
    public boolean subsidy = true;
}

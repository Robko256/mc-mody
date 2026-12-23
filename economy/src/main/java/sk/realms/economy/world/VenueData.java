package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;

/** Stavby podnikov hráčov: kde stoja, komu patria a koľko z nich je hotové. Po reštarte sa v stavbe pokračuje. */
public final class VenueData extends SavedData {
    /** Jedna stavba. {@code progress} = hotové kroky; po dokončení je {@code done}. {@code razing} = práve sa búra. */
    public static final class Site {
        public static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("venue").forGetter(s -> s.venue),
                Codec.STRING.fieldOf("company").forGetter(s -> s.company),
                Codec.STRING.fieldOf("name").forGetter(s -> s.name),
                Codec.STRING.fieldOf("owner").forGetter(s -> s.owner),
                BlockPos.CODEC.fieldOf("origin").forGetter(s -> s.origin),
                Direction.CODEC.fieldOf("facing").forGetter(s -> s.facing),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(s -> s.progress),
                Codec.BOOL.optionalFieldOf("done", false).forGetter(s -> s.done),
                Codec.BOOL.optionalFieldOf("razing", false).forGetter(s -> s.razing),
                Codec.INT.optionalFieldOf("color", VenueSite.GOLD).forGetter(s -> s.color)
        ).apply(i, Site::new));

        public final String venue, company, name, owner;
        public final BlockPos origin;
        public final Direction facing;
        int progress;
        boolean done, razing;
        int color;

        Site(String venue, String company, String name, String owner, BlockPos origin, Direction facing, int progress, boolean done, boolean razing, int color) {
            this.venue = venue;
            this.company = company;
            this.name = name;
            this.owner = owner;
            this.origin = origin.immutable();
            this.facing = facing;
            this.progress = progress;
            this.done = done;
            this.razing = razing;
            this.color = color;
        }

        public boolean done() { return done; }
        public int color() { return color; }
        public BoundingBox lot() { return VenuePlan.info(venue).lot(origin, facing); }
    }

    public static final Codec<VenueData> CODEC = Site.CODEC.listOf().fieldOf("sites").codec().xmap(VenueData::new, d -> d.sites);
    public static final SavedDataType<VenueData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "venues"), VenueData::new, CODEC);

    final List<Site> sites = new ArrayList<>();

    public VenueData() {
    }

    private VenueData(List<Site> saved) {
        for (Site s : saved) {
            if (VenuePlan.info(s.venue) != null) sites.add(s);
            else RealmsEconomy.LOGGER.warn("Stavba podniku {} na {} už v mode nie je, bloky ostávajú", s.venue, s.origin.toShortString());
        }
    }

    public static VenueData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    public List<Site> of(String company) { return sites.stream().filter(s -> s.company.equals(company) && !s.razing).toList(); }
}

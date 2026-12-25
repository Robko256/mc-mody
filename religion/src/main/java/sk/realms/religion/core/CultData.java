package sk.realms.religion.core;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.religion.RealmsReligion;

/** Uložené kulty ako JSON text: zakladateľov v pôvodnom poli, aby staré svety fungovali, kulty ostatných bohov v zozname. */
public final class CultData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<CultData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Cult.class), GSON::toJson).fieldOf("founder").forGetter(d -> d.cult(0)),
            LongText.CODEC.xmap(s -> List.of(GSON.fromJson(s, Cult[].class)), GSON::toJson).optionalFieldOf("others", List.of()).forGetter(d -> d.cults.subList(1, d.cults.size()))
    ).apply(i, CultData::new));
    public static final SavedDataType<CultData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsReligion.MODID, "cult"), CultData::new, CODEC);

    /** Jeden kult pre každého boha z {@link God}, v tom istom poradí; nezaložený má úroveň 0. */
    private final List<Cult> cults = new ArrayList<>();

    public CultData() { this(new Cult(), List.of()); }

    private CultData(Cult founder, List<Cult> others) {
        for (God g : God.values()) {
            Cult c = g == God.FOUNDER ? founder : others.stream().filter(x -> x != null && x.seat == g.seat).findFirst().orElse(null);
            cults.add(c == null ? Cult.of(g) : c.sane());
        }
    }

    public List<Cult> cults() { return cults; }

    /** Kult boha na tejto pozícii; pozícia bez kultu patrí zakladateľovi. */
    public Cult cult(int seat) { return cults.get(God.of(seat).ordinal()); }

    /** Patrí tento človek už niektorému kultu? */
    public boolean taken(String person) { return cults.stream().anyMatch(c -> c.has(person)); }

    /** Začne odznova (testy). */
    public void reset() {
        cults.replaceAll(c -> Cult.of(c.kind()));
        setDirty();
    }

    public static CultData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}

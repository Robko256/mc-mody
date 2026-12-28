package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;

/** Miesto bývalej budovy centrálnej banky (kým ju svet nezbúra) a obsah bezpečnostných schránok hráčov. */
public final class CentralBankData extends SavedData {
    public static final int BOX_SIZE = 27;

    public static final Codec<CentralBankData> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.optionalFieldOf("origin").forGetter(d -> java.util.Optional.ofNullable(d.origin)),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(d -> d.progress),
            Codec.STRING.optionalFieldOf("version", "").forGetter(d -> d.version),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.OPTIONAL_CODEC.listOf()).optionalFieldOf("boxes", Map.of()).forGetter(CentralBankData::saveBoxes)
    ).apply(i, CentralBankData::new));
    public static final SavedDataType<CentralBankData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "central_bank"), CentralBankData::new, CODEC);

    /** Bod (0, 0, 0) plánu: prvý blok nad trávou v osi budovy; {@code null} = budova nestojí. */
    @Nullable BlockPos origin;

    /** Kde banka stojí, alebo {@code null}. */
    public @Nullable BlockPos at() { return origin; }
    /** Koľko krokov stavby alebo búrania je hotových. */
    int progress;
    /** Verzia plánu, podľa ktorej budova stojí; prázdna = nie je dostavaná, {@link CentralBankSite#GONE} = zbúraná. */
    String version = "";
    private final Map<UUID, SimpleContainer> boxes = new HashMap<>();

    public CentralBankData() {
    }

    private CentralBankData(java.util.Optional<BlockPos> origin, int progress, String version, Map<UUID, List<ItemStack>> saved) {
        this.origin = origin.orElse(null);
        this.progress = progress;
        this.version = version;
        saved.forEach((id, items) -> {
            SimpleContainer c = box(id);
            for (int k = 0; k < items.size() && k < BOX_SIZE; k++) c.getItems().set(k, items.get(k));
        });
    }

    public static CentralBankData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    public @Nullable BlockPos origin() { return origin; }

    public boolean finished() { return origin != null && !version.isEmpty(); }

    public boolean rented(UUID player) { return boxes.containsKey(player); }

    /** Schránka hráča; volať až po zaplatení, volaním vznikne. */
    public SimpleContainer box(UUID player) {
        return boxes.computeIfAbsent(player, id -> new SimpleContainer(BOX_SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                setDirty();
            }
        });
    }

    /** Trezor zmizol s budovou: kto je v hre, dostane veci zo svojej schránky do inventára, čo sa nezmestí, k nohám. */
    public void giveBack(MinecraftServer server) {
        if (boxes.isEmpty()) return;
        for (var p : server.getPlayerList().getPlayers()) {
            SimpleContainer c = boxes.get(p.getUUID());
            if (c == null || !p.isAlive() || p.isSpectator()) continue;
            boolean any = !c.isEmpty();
            for (ItemStack stack : c.removeAllItems()) if (!p.getInventory().add(stack)) p.drop(stack, false);
            boxes.remove(p.getUUID());
            setDirty();
            if (any) p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_economy.central.box.back").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }

    private Map<UUID, List<ItemStack>> saveBoxes() {
        Map<UUID, List<ItemStack>> out = new HashMap<>();
        boxes.forEach((id, c) -> out.put(id, new ArrayList<>(c.getItems())));
        return out;
    }
}

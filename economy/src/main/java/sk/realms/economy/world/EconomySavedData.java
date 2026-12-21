package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.api.EconomicEventPosted;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.core.EconomyState;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Uložené ekonomické dáta celého servera ({@code data/realms_economy_economy.dat}).
 * Jeden zdroj pravdy: účty, história transakcií, centrálna banka, denník udalostí.
 * Každá transakcia a udalosť označí dáta na uloženie.
 */
public final class EconomySavedData extends SavedData {
    public static final Codec<EconomySavedData> CODEC = EconomyCodecs.STATE.xmap(EconomySavedData::new, EconomySavedData::state);
    public static final SavedDataType<EconomySavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "economy"), EconomySavedData::new, CODEC);

    private final EconomyState state;

    public EconomySavedData() {
        this(EconomyState.fresh(EconomyConfig.baseRateBps(), EconomyConfig.bankRules(), EconomyConfig.marketRules()));
    }

    public EconomySavedData(EconomyState state) {
        this.state = state;
        long checksum = state.ledger().checksum();
        if (checksum != 0) {
            RealmsEconomy.LOGGER.error("REALMS Economy: účtovná kniha nesedí po načítaní (súčet zostatkov {}). Skontroluj zálohu sveta.", checksum);
        }
        state.ledger().setJournalLimit(EconomyConfig.journalLimit());
        state.events().setLimit(EconomyConfig.eventLimit());
        state.ledger().addListener(tx -> setDirty());
        state.events().addListener(event -> {
            setDirty();
            NeoForge.EVENT_BUS.post(new EconomicEventPosted(event));
        });
    }

    public EconomyState state() {
        return state;
    }

    public static EconomySavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}

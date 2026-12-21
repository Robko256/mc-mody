package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcSavedData;
import sk.realms.economy.world.NpcService;

/** GameTest NPC ekonomiky na skutočnom serveri: denná dávka v knihe sveta, uloženie a načítanie z disku. */
public final class NpcGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CITY =
            TESTS.register("npc_city_economy", () -> NpcGameTests::cityEconomy);

    private NpcGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    static void cityEconomy(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        EconomyState state = EconomyService.state(server);
        NpcEconomy city = NpcService.city(server);
        city.setRegistry(state.companies());
        long start = city.lastProcessedDay();
        long supply = -1;
        for (long day = start + 1; day <= start + 15; day++) {
            city.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcConfig.rules(), day);
            if (supply < 0) supply = state.ledger().balance(sk.realms.economy.core.Ledger.ISSUANCE);
        }
        helper.assertTrue(city.seeded(), "Mesto nedostalo počiatočný majetok");
        helper.assertTrue(state.ledger().checksum() == 0, "Účtovná kniha nesedí (súčet ≠ 0)");
        // Nové peniaze vznikajú len úvermi bánk (úverový účet), emisný účet CB sa bez núdzového úveru nehýbe.
        helper.assertTrue(state.ledger().balance(sk.realms.economy.core.Ledger.ISSUANCE) == supply, "NPC toky menili emisiu CB");
        for (NpcFirm f : city.firms()) {
            if (!f.founding()) continue;
            var company = state.companies().company(f.companyId());
            helper.assertTrue(company.isPresent(), "NPC firma " + f.id() + " nie je v registri mesta");
            helper.assertTrue(company.get().ownerKind() == sk.realms.economy.core.company.OwnerKind.NPC, "NPC firma má zlý typ vlastníka");
            helper.assertTrue(company.get().accountId().equals(f.accountId()), "NPC firma platí z iného účtu než v registri");
        }
        for (HouseholdGroup g : city.groups()) helper.assertTrue(state.ledger().hasAccount(g.accountId()), "Chýba účet " + g.accountId());
        for (NpcFirm f : city.activeFirms()) helper.assertTrue(state.ledger().hasAccount(f.accountId()), "Chýba účet " + f.accountId());
        helper.assertTrue(!state.events().recent(50, e -> e.type().equals("npc_firm_week")).isEmpty(), "Firmy nezverejnili týždenný výsledok");

        NpcSavedData.get(server).setDirty();
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            NpcSavedData loaded = fresh.get(NpcSavedData.TYPE);
            helper.assertTrue(loaded != null, "NPC dáta sa neuložili na disk");
            NpcEconomy reloaded = loaded.state().city();
            helper.assertTrue(reloaded.lastProcessedDay() == city.lastProcessedDay(), "Deň NPC ekonomiky po načítaní nesedí");
            helper.assertTrue(reloaded.firms().size() == city.firms().size(), "Firmy po načítaní nesedia");
            helper.assertTrue(reloaded.history().equals(city.history()), "História mesta po načítaní nesedí");
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        helper.succeed();
    }
}

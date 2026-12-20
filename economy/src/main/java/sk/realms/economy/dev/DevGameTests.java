package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;

/**
 * GameTest funkcie. Inštancie testov sú dátovo v data/realms_economy/test_instance/.
 * Spúšťa ich ./gradlew :economy:runGameTestServer (aj v CI).
 */
public final class DevGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRONGBOX_PLACES =
            TEST_FUNCTIONS.register("dev_strongbox_places", () -> DevGameTests::strongboxPlaces);

    private DevGameTests() {
    }

    public static void register(IEventBus modBus) {
        TEST_FUNCTIONS.register(modBus);
    }

    /** Overí, že skúšobný blok sa dá v serverovom svete položiť a zostane na mieste. */
    static void strongboxPlaces(GameTestHelper helper) {
        helper.setBlock(0, 0, 0, DevContent.DEV_STRONGBOX.get());
        helper.assertBlockPresent(DevContent.DEV_STRONGBOX.get(), 0, 0, 0);
        helper.succeed();
    }
}

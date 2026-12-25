package sk.realms.elite.judge;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Okno prísah. Sudca nepotrebuje predmet ani bytosti; kruhy a reťaze kreslí klient. */
public final class JudgeContent {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<JudgeMenu>> MENU = MENUS.register("judge", () -> new MenuType<>((id, inv) -> new JudgeMenu(id), FeatureFlags.VANILLA_SET));

    private JudgeContent() {
    }

    public static void register(IEventBus modBus) { MENUS.register(modBus); }
}

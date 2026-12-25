package sk.realms.elite.architect;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Okno Architekta. Nepotrebuje predmet ani vlastné bytosti; všetko ostatné kreslí klient. */
public final class ArchitectContent {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<ArchitectMenu>> MENU = MENUS.register("architect", () -> new MenuType<>((id, inv) -> new ArchitectMenu(id), FeatureFlags.VANILLA_SET));

    private ArchitectContent() {
    }

    public static void register(IEventBus modBus) { MENUS.register(modBus); }
}

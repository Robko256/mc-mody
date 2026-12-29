package sk.realms.economy.world;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import sk.realms.economy.RealmsEconomy;

/** Príchod a odchod hráča: recepty do knihy receptov a uloženie peňazí. */
public final class PlayerEvents {
    private PlayerEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                unlockRecipes(p);
                sk.realms.economy.net.PriceLevelPayload.send(p, sk.realms.economy.core.PriceLevel.bps());
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            WealthService.count(p);
            p.level().getServer().getDataStorage().scheduleSave();
        });
    }

    /** Bez toho by hráč recepty blokov Economy v knihe receptov nikdy nevidel. Už známe recepty sa preskočia. */
    public static int unlockRecipes(ServerPlayer p) {
        List<RecipeHolder<?>> ours = p.level().getServer().getRecipeManager().getRecipes().stream()
                .filter(r -> r.id().identifier().getNamespace().equals(RealmsEconomy.MODID)).toList();
        return p.awardRecipes(List.copyOf(ours));
    }
}

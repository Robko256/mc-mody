package sk.realms.elite.necro;

import java.util.UUID;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import sk.realms.elite.RealmsElite;

/** Kosa smrti, okno Nekromanta, puto vojakov a obrázky duší. */
public final class NecroContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, RealmsElite.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RealmsElite.MODID);

    public static final DeferredItem<ScytheItem> SCYTHE = ITEMS.registerItem("scythe", ScytheItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredHolder<MenuType<?>, MenuType<NecroMenu>> MENU = MENUS.register("necromancer", () -> new MenuType<>((id, inv) -> new NecroMenu(id), FeatureFlags.VANILLA_SET));
    /** Obrázky duše (plameň, tvár, iskra); pohyb riadi klient. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUL = PARTICLES.register("soul", () -> new SimpleParticleType(true));
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Bond>> BOND = ATTACHMENTS.register("bond",
            () -> AttachmentType.builder(() -> new Bond(new UUID(0, 0), 0, 0, 0, 0)).serialize(Bond.CODEC).sync(Bond.STREAM).build());

    private NecroContent() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        MENUS.register(modBus);
        PARTICLES.register(modBus);
        ATTACHMENTS.register(modBus);
    }
}

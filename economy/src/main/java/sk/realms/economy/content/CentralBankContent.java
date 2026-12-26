package sk.realms.economy.content;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.CentralBookMenu;
import sk.realms.economy.menu.DepositBoxMenu;
import sk.realms.economy.menu.NotesMenu;
import sk.realms.economy.net.CentralSnapshot;

/**
 * Obsah budovy centrálnej banky. Bloky {@code cb_*} nemajú predmety ani recepty: budovu stavia svet sám a v survivale sa nedá rozobrať.
 */
public final class CentralBankContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsEconomy.MODID);

    public static final Map<String, DeferredBlock<CentralBlock>> PARTS = new LinkedHashMap<>();

    static {
        for (String id : CentralParts.all().keySet()) {
            CentralBlock.Role role = role(id);
            boolean wood = role == CentralBlock.Role.DESK || role == CentralBlock.Role.SHELF || role == CentralBlock.Role.SEAT || role == CentralBlock.Role.WRITING;
            boolean metal = role == CentralBlock.Role.BOX || role == CentralBlock.Role.DOOR || role == CentralBlock.Role.VAULT || role == CentralBlock.Role.GOLD;
            PARTS.put(id, BLOCKS.registerBlock(id, p -> CentralBlock.create(id, role, p),
                    p -> p.mapColor(wood ? MapColor.WOOD : metal ? MapColor.METAL : MapColor.QUARTZ).strength(-1F, 3_600_000F).noLootTable().noOcclusion()
                            .sound(wood ? SoundType.WOOD : metal ? SoundType.METAL : SoundType.STONE).pushReaction(PushReaction.BLOCK)
                            .isValidSpawn((s, l, q, e) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CentralBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register("central_bank",
            () -> new BlockEntityType<>(CentralBlockEntity::new, PARTS.entrySet().stream()
                    .filter(e -> CentralParts.of(e.getKey()).stream().anyMatch(p -> p.anchor() != null)).map(e -> e.getValue().get()).collect(Collectors.toSet())));
    public static final DeferredHolder<EntityType<?>, EntityType<CentralSeat>> SEAT = ENTITIES.registerEntityType("central_bank_seat", CentralSeat::new,
            MobCategory.MISC, b -> b.sized(.2F, .2F).noSummon());

    public static final DeferredHolder<MenuType<?>, MenuType<CentralBookMenu>> BOOK_MENU = MENUS.register("central_bank_book",
            () -> new MenuType<>(CentralBookMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<NotesMenu>> NOTES_MENU = MENUS.register("central_bank_notes",
            () -> new MenuType<>(NotesMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<DepositBoxMenu>> BOX_MENU = MENUS.register("central_bank_box",
            () -> new MenuType<>(DepositBoxMenu::new, FeatureFlags.VANILLA_SET));

    private CentralBankContent() {
    }

    public static CentralBlock.Role role(String id) {
        return switch (id) {
            case "cb_teller_buyback" -> CentralBlock.Role.BUYBACK;
            case "cb_teller_exchange" -> CentralBlock.Role.EXCHANGE;
            case "cb_teller_register" -> CentralBlock.Role.REGISTER;
            case "cb_teller_city" -> CentralBlock.Role.CITY;
            case "cb_governor_desk" -> CentralBlock.Role.DESK;
            case "cb_writing_desk" -> CentralBlock.Role.WRITING;
            case "cb_ledger_shelf" -> CentralBlock.Role.SHELF;
            case "cb_bench" -> CentralBlock.Role.SEAT;
            case "cb_deposit_boxes" -> CentralBlock.Role.BOX;
            case "cb_treasure" -> CentralBlock.Role.GOLD;
            case "cb_rate_board" -> CentralBlock.Role.RATE;
            case "cb_clock" -> CentralBlock.Role.CLOCK;
            case "cb_vault_frame" -> CentralBlock.Role.VAULT;
            case "cb_vault_door" -> CentralBlock.Role.DOOR;
            default -> {
                if (!id.startsWith("cb_part_")) throw new IllegalArgumentException(id);
                yield CentralBlock.Role.DECOR;
            }
        };
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1").playToClient(CentralSnapshot.TYPE, CentralSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CentralBookMenu menu && menu.containerId == payload.containerId()) menu.setView(payload.view());
        }));
    }
}

package sk.realms.economy.content;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot;

/** Obsah kasína: kusy zariadenia (bez predmetov, kladie ich stavba) a okná. */
public final class CasinoContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);

    public static final Map<CasinoBlock.Piece, DeferredBlock<CasinoBlock>> PIECE = new EnumMap<>(CasinoBlock.Piece.class);
    public static final Map<CasinoMenu.Kind, DeferredHolder<MenuType<?>, MenuType<CasinoMenu>>> MENU = new EnumMap<>(CasinoMenu.Kind.class);

    static {
        for (CasinoBlock.Piece k : CasinoBlock.Piece.values()) {
            PIECE.put(k, BLOCKS.registerBlock(k.id(), p -> CasinoBlock.create(k, p), p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6F).sound(SoundType.WOOD).noLootTable().noOcclusion()
                    .lightLevel(s -> k == CasinoBlock.Piece.GATE && s.getValue(CasinoBlock.OPEN) ? 12 : k.light()).pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, l, q, t) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false)));
        }
        for (CasinoMenu.Kind k : CasinoMenu.Kind.values()) MENU.put(k, MENUS.register("casino_" + k.key(), () -> new MenuType<>((id, inv) -> new CasinoMenu(id, k), FeatureFlags.VANILLA_SET)));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CasinoEntity>> MOVING = BLOCK_ENTITIES.register("casino", () -> new BlockEntityType<>(CasinoEntity::new,
            PIECE.entrySet().stream().filter(e -> e.getKey().moves()).map(e -> (Block) e.getValue().get()).collect(Collectors.toSet())));

    /** Dare, pán ALL IN. */
    public static final DeferredHolder<EntityType<?>, EntityType<DareEntity>> DARE = ENTITIES.registerEntityType("dare", DareEntity::new,
            MobCategory.MISC, b -> b.sized(.7F, 2.3F).eyeHeight(1.9F).clientTrackingRange(8).updateInterval(2).noSummon());

    private CasinoContent() {
    }

    public static void register(IEventBus modBus) {
        CasinoDecor.register(BLOCKS);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(DARE.get(), DareEntity.attributes().build()));
        MENUS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            var registrar = event.registrar("1");
            registrar.playToClient(CasinoSnapshot.TYPE, CasinoSnapshot.STREAM_CODEC, (payload, context) -> {
                if (context.player().containerMenu instanceof CasinoMenu menu && menu.containerId == payload.containerId()) {
                    menu.setView(payload.view());
                    sk.realms.economy.client.EconomyClientHooks.casinoUpdated();
                }
            });
            registrar.playToServer(CasinoRequest.TYPE, CasinoRequest.STREAM_CODEC, (payload, context) -> {
                if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
                if (sp.containerMenu instanceof CasinoMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
            });
        });
    }
}

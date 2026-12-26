package sk.realms.elite.astral;

import java.util.List;
import java.util.Set;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Bloky Astrálu: okná, vitráž mory, lampy, rastliny, brána, zariadenie siene a trezor zakladateľa. */
public final class AstralContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsElite.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsElite.MODID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, RealmsElite.MODID);

    /** Dielik obrázka v okne; poradie po riadkoch zhora. */
    public static final IntegerProperty STAR_TILE = IntegerProperty.create("tile", 0, 31), MOTH_TILE = IntegerProperty.create("tile", 0, 220);

    public static final DeferredBlock<Block> STAR_WINDOW = BLOCKS.registerBlock("star_window", p -> new AstralBlocks.Star(p), p -> glass(p).lightLevel(s -> 9));
    public static final DeferredBlock<Block> MOTH_WINDOW = BLOCKS.registerBlock("moth_window", p -> new AstralBlocks.Moth(p), p -> glass(p).lightLevel(s -> 11).noLootTable());
    public static final DeferredBlock<Block> LANTERN = BLOCKS.registerBlock("astral_lantern", AstralBlocks.Lantern::new, p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1).sound(SoundType.LANTERN).lightLevel(s -> 15).noOcclusion());
    public static final DeferredBlock<Block> STRIP_LIGHT = BLOCKS.registerBlock("strip_light", AstralBlocks.Strip::new, p -> p.mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.GLASS).lightLevel(s -> 13).noOcclusion().noCollision());
    public static final DeferredBlock<Block> LAVENDER = BLOCKS.registerBlock("lavender", AstralBlocks.Lavender::new, p -> p.mapColor(MapColor.COLOR_PURPLE).noCollision().instabreak().sound(SoundType.GRASS).offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<Block> WISTERIA = BLOCKS.registerBlock("wisteria", Block::new, p -> p.mapColor(MapColor.COLOR_PURPLE).strength(0.2F).sound(SoundType.CHERRY_LEAVES).noOcclusion().isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false));
    public static final DeferredBlock<Block> GATE = BLOCKS.registerBlock("astral_gate", AstralBlocks.Gate::new, p -> p.mapColor(MapColor.COLOR_PURPLE).noCollision().strength(-1).sound(SoundType.GLASS).lightLevel(s -> 12).noLootTable().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> THRONE = BLOCKS.registerBlock("throne", AstralBlocks.Furniture::new, AstralContent::furniture);
    public static final DeferredBlock<Block> CHAIR = BLOCKS.registerBlock("hall_chair", AstralBlocks.Chair::new, AstralContent::furniture);
    public static final DeferredBlock<Block> TABLE = BLOCKS.registerBlock("hall_table", AstralBlocks.Furniture::new, p -> furniture(p).noCollision());
    public static final DeferredBlock<Block> VAULT = BLOCKS.registerBlock("astral_vault", AstralBlocks.Vault::new, p -> p.mapColor(MapColor.COLOR_BLACK).strength(50, 1200).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 7));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AstralBlocks.FurnitureEntity>> FURNITURE =
            ENTITIES.register("hall_furniture", () -> new BlockEntityType<>(AstralBlocks.FurnitureEntity::new, Set.of(THRONE.get(), CHAIR.get(), TABLE.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AstralBlocks.VaultEntity>> VAULT_ENTITY =
            ENTITIES.register("astral_vault", () -> new BlockEntityType<>(AstralBlocks.VaultEntity::new, Set.of(VAULT.get())));

    /** Čo si zakladateľ môže vziať na prestavbu. */
    public static final List<DeferredBlock<Block>> ITEMIZED = List.of(STAR_WINDOW, LANTERN, STRIP_LIGHT, LAVENDER, WISTERIA, THRONE, CHAIR, TABLE, VAULT);

    static {
        for (DeferredBlock<Block> b : ITEMIZED) ITEMS.registerSimpleBlockItem(b);
        GENERATORS.register("astral", () -> AstralGenerator.CODEC);
        GENERATORS.register("abyss", () -> sk.realms.elite.reign.AbyssGenerator.CODEC);
    }

    private static final DeferredRegister<net.neoforged.neoforge.attachment.AttachmentType<?>> DATA = DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.ATTACHMENT_TYPES, RealmsElite.MODID);
    /** Z ktorej verzie ostrova je tento kus sveta (astral/IslandUpgrade); chýba = prvá. */
    public static final DeferredHolder<net.neoforged.neoforge.attachment.AttachmentType<?>, net.neoforged.neoforge.attachment.AttachmentType<Integer>> ISLAND_VERSION =
            DATA.register("island_version", () -> net.neoforged.neoforge.attachment.AttachmentType.builder(() -> 1).serialize(com.mojang.serialization.Codec.INT.fieldOf("v")).build());

    private AstralContent() { }

    private static Properties glass(Properties p) { return p.mapColor(MapColor.COLOR_PURPLE).strength(0.6F).sound(SoundType.GLASS); }

    private static Properties furniture(Properties p) { return p.mapColor(MapColor.QUARTZ).strength(2, 1200).sound(SoundType.STONE).noOcclusion().lightLevel(s -> 8).pushReaction(PushReaction.BLOCK); }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        GENERATORS.register(modBus);
        DATA.register(modBus);
    }
}

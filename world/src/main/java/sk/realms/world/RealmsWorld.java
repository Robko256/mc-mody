package sk.realms.world;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import sk.realms.world.content.Blocks;
import sk.realms.world.folk.Folks;
import sk.realms.world.gen.Lands;
import sk.realms.world.gen.Shape;
import sk.realms.world.gen.Site;
import sk.realms.world.gen.Tiles;

/** Vstupný bod modu REALMS World: národy, ich kraje, bloky, mestá a dungeony (docs/world). Funguje aj bez ostatných modov. */
@Mod(RealmsWorld.MODID)
public final class RealmsWorld {
    public static final String MODID = "realms_world";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealmsWorld(IEventBus modBus, ModContainer container) {
        Blocks.register(modBus);
        Shape.register(modBus);
        Folks.register(modBus);
        Lands.register(modBus);
        Tiles.register(modBus);
        Site.register(modBus);
        NeoForge.EVENT_BUS.addListener(WorldCommand::register);
        if (FMLEnvironment.getDist() == Dist.CLIENT) sk.realms.world.client.WorldClient.init(modBus);
    }

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MODID, path); }

    /** Riadky zoznamu, ktorý vygenerovali nástroje v tools/art/world. */
    public static java.util.List<String> list(String name) {
        try (var in = RealmsWorld.class.getResourceAsStream("/data/" + MODID + "/" + name)) {
            return new String(java.util.Objects.requireNonNull(in, name).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().filter(s -> !s.isBlank()).toList();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}

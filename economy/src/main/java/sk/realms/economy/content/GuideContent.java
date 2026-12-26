package sk.realms.economy.content;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.menu.GuideMenu;
import sk.realms.economy.net.GuideSnapshot;
import sk.realms.economy.world.EconomyService;

/**
 * Sprievodca REALMS: kniha, ktorú dostane každý nový hráč, a príkaz {@code /sprievodca}. Vedie krok za krokom všetkými modmi
 * a sám odškrtáva, čo je hotové.
 */
public final class GuideContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    /** Značka v údajoch hráča, ktoré prežijú smrť: úvodnú výbavu dostane len raz. */
    private static final String GIVEN = "realms_guide_given";

    public static final DeferredItem<Book> GUIDE = ITEMS.registerItem("guide", Book::new, p -> p.stacksTo(1));
    public static final DeferredHolder<MenuType<?>, MenuType<GuideMenu>> MENU = MENUS.register("guide", () -> new MenuType<>(GuideMenu::new, FeatureFlags.VANILLA_SET));

    private GuideContent() {
    }

    public static class Book extends Item {
        public Book(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) open(sp);
            return InteractionResult.SUCCESS;
        }
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == EconomyContent.TAB.getKey()) e.accept(GUIDE.get());
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").playToClient(GuideSnapshot.TYPE, GuideSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof GuideMenu menu && menu.containerId == payload.containerId()) menu.setView(payload);
        }));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> {
            for (String name : new String[] {"sprievodca", "guide"}) {
                e.getDispatcher().register(Commands.literal(name).executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException());
                    return 1;
                }));
            }
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").playToClient(sk.realms.economy.net.GuideHud.TYPE, sk.realms.economy.net.GuideHud.STREAM_CODEC,
                (payload, context) -> sk.realms.economy.client.GuideHudLayer.accept(payload)));
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").playToClient(sk.realms.economy.net.PurseHud.TYPE, sk.realms.economy.net.PurseHud.STREAM_CODEC,
                (payload, context) -> sk.realms.economy.client.GuideHudLayer.purse(payload)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % sk.realms.economy.world.PurseService.EVERY == 3) sk.realms.economy.world.PurseService.tick(p);
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % sk.realms.economy.world.GuideTrack.EVERY == 7) sk.realms.economy.world.GuideTrack.tick(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            sk.realms.economy.world.GuideTrack.forget(e.getEntity().getUUID());
            sk.realms.economy.world.PurseService.forget(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) welcome(p);
        });
    }

    public static void open(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> new GuideMenu(id, inv), Component.translatable("container.realms_economy.guide")));
        if (!(p.containerMenu instanceof GuideMenu m)) return;
        m.setView(snapshot(p, m.containerId));
        if (p.connection != null && p.connection.hasChannel(GuideSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, m.view());
    }

    public static GuideSnapshot snapshot(ServerPlayer p, int containerId) {
        List<GuideSnapshot.Chapter> out = new ArrayList<>();
        for (Guide.Chapter c : Guide.chapters(p)) {
            List<GuideSnapshot.Step> steps = new ArrayList<>();
            for (Guide.Step s : c.steps()) steps.add(new GuideSnapshot.Step(s.key(), Guide.state(c, s, p)));
            out.add(new GuideSnapshot.Chapter(c.key(), steps));
        }
        return new GuideSnapshot(containerId, EconomyService.account(p).balance(), out);
    }

    /** Nový hráč dostane knihu a trhový stánok, aby mal hneď kde zarobiť prvé eurá. Ďalší krok mu stále ukazuje pás na obrazovke ({@link sk.realms.economy.world.GuideTrack}). */
    private static void welcome(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (!kept.getBooleanOr(GIVEN, false)) {
            kept.putBoolean(GIVEN, true);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            p.getInventory().placeItemBackInInventory(new ItemStack(GUIDE.get()));
            p.getInventory().placeItemBackInInventory(new ItemStack(EconomyContent.MARKET_STALL_ITEM.get()));
            p.sendSystemMessage(Component.translatable("realms_economy.guide.welcome").withStyle(ChatFormatting.GOLD));
        }
    }
}

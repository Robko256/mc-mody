package sk.realms.religion.world;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import sk.realms.economy.mind.MindEvent;
import sk.realms.elite.api.EliteApi;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.Shop;
import sk.realms.religion.menu.CultMenu;

/** Udalosti sveta pre kult, príkaz {@code /kult} (len boh, ktorý má kult) a prepojenie s novinami EliNews. */
public final class CultEvents {
    private CultEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> {
            boolean second = e.getServer().getTickCount() % 20 == 0;
            if (second) CultService.daily(e.getServer());
            for (Cult c : CultData.get(e.getServer()).cults()) {
                Crypt.tick(e.getServer(), c);
                Shop.tick(e.getServer(), c);
                CryptLife.walk(e.getServer(), c);
                if (!second) continue;
                CryptLife.tick(e.getServer(), c);
                ShopLife.tick(e.getServer(), c);
                TownLife.tick(e.getServer(), c);
                DoorMarks.tick(e.getServer(), c);
            }
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            Crypt.reset();
            CryptLife.reset();
            Shop.reset();
            ShopLife.reset();
            TownLife.reset();
            DoorMarks.reset();
            People.reset();
        });
        bus.addListener(MindEvent.class, e -> {
            if (e.kind() == MindEvent.Kind.GONE) CultService.lost(e.server(), e.person());
        });
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("kult")
                .requires(s -> s.getPlayer() instanceof ServerPlayer p && CultService.god(p))
                .executes(c -> {
                    CultMenu.open(c.getSource().getPlayerOrException());
                    return Command.SINGLE_SUCCESS;
                })));
        EliteApi.addPage(server -> CultPage.lines(CultData.get(server).cults()));
        EliteApi.addPrinted(CultService::printed);
        EliteApi.addCocoon(InnerService::hatch);
        EliteApi.addMarked(Oaths::marked);
        EliteApi.addCrossed(Roads::crossed);
        EliteApi.addTorn(Stage::torn);
    }

    /** Text z riadku správy; „#“ na začiatku znamená kľúč prekladu. */
    public static Component word(String s) { return s.startsWith("#") ? Component.translatable(s.substring(1)) : Component.literal(s); }
}

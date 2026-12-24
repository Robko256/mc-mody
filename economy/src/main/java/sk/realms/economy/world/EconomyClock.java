package sk.realms.economy.world;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import sk.realms.economy.RealmsEconomy;

/**
 * Spoločné hodiny modov REALMS: odohraný čas sveta a k nemu čas, ktorý hráči prespali alebo operátor pretočil
 * (docs/economy/43). Pretočené dni idú po jednom, aby každý prebehol celý.
 */
public final class EconomyClock extends SavedData {
    public static final Codec<EconomyClock> CODEC = Codec.LONG.fieldOf("skipped").codec().xmap(EconomyClock::new, c -> c.skipped);
    public static final SavedDataType<EconomyClock> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "clock"), EconomyClock::new, CODEC);
    /** Najviac jeden herný rok na jeden príkaz. */
    private static final int MAX_DAYS = 56;
    /** Jeden pretočený deň za sekundu: denné dávky osád a štátov bežia raz za sekundu. */
    private static final int TICKS_PER_SKIP = 20;

    private long skipped;
    /** Len za behu: čas dňa tesne pred prebudením (−1 = nikto sa neprebúdza) a dni, ktoré sa ešte majú pretočiť. */
    private long asleep = -1;
    private int queued;

    public EconomyClock() {
    }

    private EconomyClock(long skipped) { this.skipped = skipped; }

    public static EconomyClock get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    /** Odohraný, prespaný a pretočený čas v tikoch. */
    public static long time(MinecraftServer server) { return server.overworld().getGameTime() + get(server).skipped; }

    public void skip(long ticks) {
        skipped += ticks;
        setDirty();
    }

    public int queued() { return queued; }

    public void queue(int days) { queued = Math.min(MAX_DAYS, queued + days); }

    public static void register(IEventBus bus) {
        // Hodiny sveta sa posunú hneď po udalosti, preto sa rozdiel ráta až v ďalšom tiku.
        bus.addListener(EventPriority.LOWEST, SleepFinishedTimeEvent.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && level == level.getServer().overworld()) get(level.getServer()).asleep = level.getOverworldClockTime();
        });
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("pretoc")
                .requires(s -> s.getPlayer() != null && PowerService.operator(s.getPlayer()))
                .then(Commands.argument("dni", IntegerArgumentType.integer(1, MAX_DAYS)).executes(c -> {
                    EconomyClock clock = get(c.getSource().getServer());
                    clock.queue(IntegerArgumentType.getInteger(c, "dni"));
                    c.getSource().sendSuccess(() -> Component.translatable("realms_economy.time.queued", clock.queued()), false);
                    return clock.queued();
                }))));
    }

    public static void tick(MinecraftServer server) {
        EconomyClock clock = get(server);
        if (clock.asleep >= 0) {
            long slept = server.overworld().getOverworldClockTime() - clock.asleep;
            clock.asleep = -1;
            if (slept > 1) clock.skip(Math.min(slept, EconomyService.TICKS_PER_DAY));
        }
        if (clock.queued > 0 && server.getTickCount() % TICKS_PER_SKIP == 0) {
            clock.queued--;
            clock.skip(EconomyService.TICKS_PER_DAY);
            if (clock.queued == 0) {
                Component done = Component.translatable("realms_economy.time.done", EconomyService.day(server));
                server.getPlayerList().getPlayers().stream().filter(PowerService::operator).forEach(p -> p.sendSystemMessage(done));
            }
        }
    }
}

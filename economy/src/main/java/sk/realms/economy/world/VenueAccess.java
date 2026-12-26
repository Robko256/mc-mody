package sk.realms.economy.world;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.PinMenu;
import sk.realms.economy.net.BuildingRequest;
import sk.realms.economy.net.BuildingSnapshot;

/** Kto smie do budovy podniku a čo v nej: majiteľ, pustení ľudia, PIN dverí, alarm a záznam. */
public final class VenueAccess {
    public static final int MAX_GUESTS = 12;
    /** Ako dlho po správnom PIN-e pustia dvere cudzieho hráča. */
    private static final int PASS_TICKS = 20 * 60;
    /** Prejdení cez PIN: {@code hráč|miesto} → herný tik, dokedy platí. Len v pamäti. */
    private static final Map<String, Long> PASSES = new HashMap<>();

    private VenueAccess() {
    }

    static void reset() { PASSES.clear(); }

    /** Budova firmy, ktorú spravuje (posledná postavená). */
    public static VenueData.@Nullable Site building(MinecraftServer server, String company) {
        if (company.isEmpty()) return null;
        var all = VenueData.get(server).of(company).stream().filter(VenueData.Site::done).toList();
        return all.isEmpty() ? null : all.getLast();
    }

    /** Majiteľ; stavbu bez majiteľa (príkaz operátora) spravuje operátor. */
    public static boolean manages(ServerPlayer p, VenueData.Site s) {
        VenueSponsor by = VenueSponsor.of(s.company);
        if (by != null) return by.may(p, VenueSponsor.id(s.company));
        return s.owner.isEmpty() ? PowerService.operator(p) : s.owner.equals(p.getUUID().toString());
    }

    /** Smie do zázemia: majiteľ, pustený človek, a v budove bez majiteľa každý. */
    public static boolean may(ServerPlayer p, VenueData.Site s) {
        return s.owner.isEmpty() || manages(p, s) || s.access.guests.stream().anyMatch(g -> g.equalsIgnoreCase(p.getGameProfile().name()));
    }

    static void log(MinecraftServer server, VenueData.Site s, String key, String who) {
        var log = s.access.log;
        log.addFirst(new BuildingSnapshot.Entry(EconomyService.day(server), minute(server.overworld()), key, who));
        while (log.size() > VenueData.Access.LOG) log.removeLast();
        VenueData.get(server).setDirty();
    }

    /** Minúta dňa od polnoci podľa slnka. */
    public static int minute(ServerLevel level) { return (int) (Math.floorMod(level.getOverworldClockTime() + 6_000, 24_000L) * 60 / 1_000); }

    // ---------------------------------------------------------------- dvere

    /** Klik na dvere budovy; {@code true} = dvere ostanú zavreté. */
    static boolean door(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        BlockState state = level.getBlockState(pos);
        boolean sliding = state.getBlock() instanceof sk.realms.economy.content.SlidingDoorBlock;
        if (!sliding && !(state.getBlock() instanceof DoorBlock) || level != level.getServer().overworld()) return false;
        VenueData.Site s = VenueSite.at(VenueData.get(level.getServer()), pos);
        if (s == null || !s.done || VenueLife.open(level, s) || may(p, s) || state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) return false;
        String pass = p.getUUID() + "|" + s.origin.asLong();
        if (PASSES.getOrDefault(pass, 0L) > level.getGameTime()) return false;
        if (s.access.pin.isEmpty()) {
            p.sendOverlayMessage(Component.translatable("realms_economy.building.closed"));
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1F, 1F);
            return true;
        }
        FittingData.Lock lock = FittingData.get(level.getServer()).lock("door|" + s.origin.asLong());
        PinMenu.open(p, Component.translatable("realms_economy.pin.door", s.name), false, pos, () -> lock.wait(level), code -> {
            if (!code.equals(s.access.pin)) {
                FittingService.wrong(p, pos, lock, s);
                return false;
            }
            lock.tries = 0;
            PASSES.put(pass, level.getGameTime() + PASS_TICKS);
            log(level.getServer(), s, "pin", p.getGameProfile().name());
            BlockState now = level.getBlockState(pos);
            if (now.getBlock() instanceof DoorBlock d) d.setOpen(p, level, now, pos, true);
            return true;
        });
        return true;
    }

    /** Otvoria sa pred ním posuvné dvere? Zatvorená budova pustí len svojich a toho, kto zadal PIN. */
    public static boolean opensFor(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        if (level != level.getServer().overworld()) return true;
        VenueData.Site s = VenueSite.at(VenueData.get(level.getServer()), pos);
        return s == null || !s.done || VenueLife.open(level, s) || may(p, s) || s.whole().isInside(p.blockPosition()) || PASSES.getOrDefault(p.getUUID() + "|" + s.origin.asLong(), 0L) > level.getGameTime();
    }

    /** Cudzí hráč v budove nič nerozbije ani nepostaví; kreatívny smie všetko. */
    static boolean guarded(ServerPlayer p, BlockPos pos) {
        if (p.hasInfiniteMaterials() || p.level() != p.level().getServer().overworld()) return false;
        for (VenueData.Site s : VenueData.get(p.level().getServer()).sites) if (s.done && s.whole().isInside(pos)) return !may(p, s);
        return false;
    }

    /** Alarm: zvon, správa majiteľovi a zápis v zázname. */
    static void alarm(ServerLevel level, VenueData.Site s, BlockPos pos, String who) {
        log(level.getServer(), s, "alarm", who);
        if (!s.access.alarm) return;
        VenueLife.ring(s, pos);
        tell(level.getServer(), s.owner, Component.translatable("realms_economy.building.alarm.rang", s.name, who));
    }

    static void tell(MinecraftServer server, String owner, Component text) {
        ServerPlayer p = owner.isEmpty() ? null : server.getPlayerList().getPlayer(java.util.UUID.fromString(owner));
        if (p != null) p.sendSystemMessage(text.copy().withStyle(ChatFormatting.RED));
    }

    // ---------------------------------------------------------------- správa budovy

    public static BuildingSnapshot.View view(MinecraftServer server, VenueData.Site s) {
        BuildingSnapshot.View v = new BuildingSnapshot.View();
        v.name = s.name;
        v.venue = VenuePlan.info(s.venue).nameKey();
        v.pin = s.access.pin;
        v.hours = s.access.hours;
        v.alarm = s.access.alarm;
        v.open = VenueLife.open(server.overworld(), s);
        v.lights = !s.access.dark;
        v.inside = VenueLife.inside(s);
        v.served = s.access.servedDay == EconomyService.day(server) ? s.access.served : 0;
        v.clerks = s.access.empty ? 0 : VenuePlan.get(s.venue).clerks.size();
        v.guests.addAll(s.access.guests);
        v.log.addAll(s.access.log);
        return v;
    }

    public static void handle(ServerPlayer p, VenueData.Site s, BuildingRequest r) {
        if (!manages(p, s)) return;
        MinecraftServer server = p.level().getServer();
        if (r.action() == BuildingRequest.LIGHTS) VenueLife.lights(s, s.access.dark);
        else change(s.access, r);
        VenueData.get(server).setDirty();
    }

    /** Spoločné nastavenie budovy, trezora aj sejfu: hodiny, kód, pustení ľudia, alarm a záznam. */
    static void change(VenueData.Access a, BuildingRequest r) {
        String text = r.text().strip();
        switch (r.action()) {
            case BuildingRequest.HOURS -> {
                if (text.length() == 1 && text.charAt(0) >= '0' && text.charAt(0) <= '2') a.hours = text.charAt(0) - '0';
            }
            case BuildingRequest.PIN -> {
                if (text.isEmpty() || text.matches("[0-9]{4}")) a.pin = text;
            }
            case BuildingRequest.ADD -> {
                if (text.matches("[A-Za-z0-9_]{2,16}") && a.guests.size() < MAX_GUESTS && a.guests.stream().noneMatch(text::equalsIgnoreCase)) a.guests.add(text);
            }
            case BuildingRequest.REMOVE -> a.guests.removeIf(text::equalsIgnoreCase);
            case BuildingRequest.ALARM -> a.alarm = !a.alarm;
            case BuildingRequest.CLEAR_LOG -> a.log.clear();
            default -> { }
        }
    }
}

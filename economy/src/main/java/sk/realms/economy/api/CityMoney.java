package sk.realms.economy.api;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.world.NpcSavedData;
import sk.realms.economy.world.NpcService;

/** Peniaze mesta pre moci iných modov: brať z úspor ľudí a ničiť cudzie firmy. Všetko sú prevody v spoločnej účtovnej knihe, nové peniaze nevznikajú. Volá sa na vlákne servera. */
public final class CityMoney {
    private static final int BPS = 10_000;

    private CityMoney() {
    }

    /** Firma mesta: číslo, meno, peniaze a počet ľudí. */
    public record Rival(String id, Component name, long money, int workers) {
    }

    /** Prevedie {@code bps} (desatiny promile) úspor všetkých domácností na účet hráča; vráti sumu. */
    public static long drain(MinecraftServer server, UUID to, int bps, String memo) {
        List<Leg> legs = new ArrayList<>();
        Ledger ledger = EconomyService.state(server).ledger();
        String mine = Ledger.playerAccountId(to);
        long sum = 0;
        for (HouseholdGroup g : NpcService.city(server).groups()) {
            long part = ledger.balance(g.accountId()) * Math.clamp(bps, 0, BPS) / BPS;
            if (part <= 0) continue;
            legs.add(new Leg(g.accountId(), mine, part));
            sum += part;
        }
        return post(server, ledger, legs, memo) ? sum : 0;
    }

    /** Domácnosti zaplatia spolu presnú sumu (najviac desatinu úspor); vráti, koľko naozaj zaplatili. */
    public static long bill(MinecraftServer server, UUID to, long amount, String memo) {
        Ledger ledger = EconomyService.state(server).ledger();
        long all = 0;
        for (HouseholdGroup g : NpcService.city(server).groups()) all += Math.max(0, ledger.balance(g.accountId()));
        return all <= 0 || amount <= 0 ? 0 : drain(server, to, (int) Math.min(BPS / 10, Math.max(1, amount * BPS / all)), memo);
    }

    /** Hráč zaplatí inému hráčovi; {@code false} = nemá dosť. */
    public static boolean pay(MinecraftServer server, UUID from, UUID to, long amount, String memo) {
        Ledger ledger = EconomyService.state(server).ledger();
        String mine = Ledger.playerAccountId(from);
        return !from.equals(to) && amount > 0 && ledger.balance(mine) >= amount && post(server, ledger, List.of(new Leg(mine, Ledger.playerAccountId(to), amount)), memo);
    }

    /** Fungujúce firmy mesta od najbohatšej. */
    public static List<Rival> rivals(MinecraftServer server) {
        Ledger ledger = EconomyService.state(server).ledger();
        List<Rival> out = new ArrayList<>();
        for (NpcFirm f : NpcService.city(server).activeFirms()) out.add(rival(ledger, f));
        out.sort(Comparator.comparingLong(Rival::money).reversed());
        return out;
    }

    public static @Nullable Rival rival(MinecraftServer server, String id) {
        NpcFirm f = NpcService.city(server).firm(id);
        return f == null || !f.active() ? null : rival(EconomyService.state(server).ledger(), f);
    }

    private static Rival rival(Ledger ledger, NpcFirm f) { return new Rival(f.id(), Component.translatable(f.nameKey(), f.nameArg()), Math.max(0, ledger.balance(f.accountId())), f.workers()); }

    /** Z účtu firmy odíde {@code bps} peňazí hráčovi; vráti sumu. */
    public static long rob(MinecraftServer server, String firm, UUID to, int bps, String memo) {
        NpcFirm f = NpcService.city(server).firm(firm);
        if (f == null || !f.active()) return 0;
        Ledger ledger = EconomyService.state(server).ledger();
        long part = ledger.balance(f.accountId()) * Math.clamp(bps, 0, BPS) / BPS;
        if (part <= 0 || !post(server, ledger, List.of(new Leg(f.accountId(), Ledger.playerAccountId(to), part)), memo)) return 0;
        f.charge(part);
        return part;
    }

    /** Firma skrachuje podľa bežných pravidiel krachu: ľudia prídu o prácu, banka o úver. */
    public static boolean ruin(MinecraftServer server, String firm) {
        NpcEconomy city = NpcService.city(server);
        NpcFirm f = city.firm(firm);
        if (f == null || !f.active()) return false;
        EconomyState state = EconomyService.state(server);
        city.crash(state.ledger(), state.events(), state.centralBank(), NpcConfig.rules(), f, EconomyService.day(server));
        NpcSavedData.get(server).setDirty();
        EconomySavedData.get(server).setDirty();
        return true;
    }

    private static boolean post(MinecraftServer server, Ledger ledger, List<Leg> legs, String memo) {
        if (legs.isEmpty() || !ledger.post(TxType.TRANSFER, legs, memo, "", EconomyService.day(server), EconomyService.time(server)).ok()) return false;
        EconomySavedData.get(server).setDirty();
        return true;
    }
}

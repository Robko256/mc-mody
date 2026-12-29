package sk.realms.economy.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.config.CommerceConfig;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.net.CommerceSnapshot;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.power.Valuation;

/** Majetok hráča vo svete (docs/economy/62): budovy, kasíno a bankovky pri sebe pre {@link Valuation} a prehľad pre okno. */
public final class WealthService {
    private WealthService() {
    }

    record World(MinecraftServer server) implements Valuation.Outside {
        @Override
        public long buildings(String company) {
            long sum = 0;
            for (VenueData.Site s : VenueData.get(server).of(company)) {
                VenuePlan.Info i = s.done() && !s.vacant ? VenuePlan.info(s.venue) : null;
                if (i != null) sum += i.price();
            }
            return sum;
        }

        @Override public @Nullable CasinoState casino() { return CasinoService.state(server); }

        @Override public CommerceRules rules() { return CommerceConfig.rules(); }
    }

    /** Spočíta bankovky v batohu a v truhle Endu, aby sa rátali aj po odchode z hry. */
    static void count(ServerPlayer p) {
        long sum = cash(p.getInventory()) + cash(p.getEnderChestInventory());
        PowerState s = PowerService.state(p.level().getServer());
        String account = Ledger.playerAccountId(p.getUUID());
        Long was = sum == 0 ? s.standing.pocket.remove(account) : s.standing.pocket.put(account, sum);
        if ((was == null ? 0 : was) != sum) PowerSavedData.get(p.level().getServer()).setDirty();
    }

    private static long cash(Container c) {
        long sum = 0;
        for (int i = 0; i < c.getContainerSize(); i++) sum += EconomyService.cashValue(c.getItem(i));
        return sum;
    }

    static void view(CommerceSnapshot.View v, ServerPlayer p) {
        count(p);
        MinecraftServer server = p.level().getServer();
        PowerState s = PowerService.state(server);
        String account = Ledger.playerAccountId(p.getUUID());
        CommerceSnapshot.Wealth w = new CommerceSnapshot.Wealth();
        var c = FinanceService.ctx(server);
        w.sheet = Valuation.of(c, s, account);
        w.weeks = c.investCtx().rules().playerFirmWeeks();
        for (StandingBook.Parts x : s.standing.wealth.getOrDefault(account, java.util.List.of())) w.history.add(x.total());
        w.history.add(w.sheet.parts.total());
        w.place = s.standing.place(account);
        v.wealth = w;
    }
}

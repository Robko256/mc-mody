package sk.realms.civilization.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.economy.world.EconomyService;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Kamenný palác pre obrazovku. Cudzí hráč dostane len to, čo je verejné: či je otvorené a koho drží dlh, aby ho mohol
 * vykúpiť. Pozornosť stráže sa posiela len ako stupeň {@code signs} 0 až 3, presné číslo hráč nevidí.
 */
public record DenSnapshot(boolean built, UUID site, String closed, boolean open, int price, int hide, int fame, int mood, int crowd, int signs, long balance, long wage, long stock, long till, int law,
                          List<House.Night> nights, List<PersonLine> people, List<OfferLine> offers, List<SecretLine> secrets, Optional<MeetingLine> meeting, Optional<LetterLine> letter) {
    public static final DenSnapshot NONE = new DenSnapshot(false, CivSnapshot.NONE, "", false, 100, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), Optional.empty(), Optional.empty());

    /** {@code skills}: tanec, reč, mlčanlivosť, oddanosť, trápenie; {@code terms} −1 = bez dlhu. */
    public record PersonLine(UUID id, String name, boolean female, int age, int post, List<Integer> skills, long debt, int story, long since, int terms) {
    }

    public record OfferLine(UUID id, String name, boolean female, int age, long debt, int story, int days) {
    }

    /** {@code price} je dnešná ponuka kupca, {@code full} suma, na ktorú sa pri nátlaku myslí ako na 100 %. */
    public record SecretLine(UUID id, int kind, int stage, String about, String source, long day, int knowers, int demands, long price, long full, long amount) {
    }

    public record MeetingLine(UUID id, int kind, String about, long amount) {
    }

    public record LetterLine(int about, long demand, int days, boolean traced) {
    }

    public static DenSnapshot of(MinecraftServer server, CivilizationState state, Settlement s, boolean owner) {
        House.Letter l = owner ? s.admin().letter : null;
        long day = CivilizationService.day(server);
        Optional<LetterLine> letter = l == null ? Optional.empty() : Optional.of(new LetterLine(l.about().ordinal(), l.demand(), (int) Math.max(0, l.until() - day), l.traced()));
        Site x = HouseService.palace(state, s);
        int law = s.admin().houses.ordinal();
        if (x == null || !CivilizationConfig.underworld()) {
            return new DenSnapshot(x != null, x == null ? CivSnapshot.NONE : x.id(), x == null ? "" : "realms_civilization.den.off", false, 100, 0, 0, 0, 0, 0, 0, 0, 0, 0, law, List.of(), List.of(), List.of(), List.of(), Optional.empty(), letter);
        }
        House h = x.workplace().house();
        long wage = MoneyService.cityWage(server);
        List<PersonLine> people = new ArrayList<>();
        h.workers.forEach((id, w) -> {
            Citizen c = state.citizen(id);
            if (c == null || !owner && w.bond == null) return;
            people.add(new PersonLine(id, c.fullName(), c.female(), c.years, w.post.ordinal(), owner ? List.of(w.dance, w.talk, w.silence, w.loyalty, w.misery) : List.of(0, 0, 0, 0, 0),
                    w.bond == null ? 0 : w.bond.debt(), w.bond == null ? 0 : w.bond.story(), w.bond == null ? 0 : w.bond.since(), w.bond == null ? -1 : w.bond.terms().ordinal()));
        });
        String closed = HouseService.closedWhy(server, s, x);
        if (!owner) return new DenSnapshot(true, x.id(), closed, closed.isEmpty(), 100, 0, 0, 0, 0, 0, 0, wage, 0, 0, law, List.of(), people, List.of(), List.of(), Optional.empty(), Optional.empty());
        long stock = 0;
        for (Drink d : Drink.values()) stock += s.stock().count(new ItemStackTemplate(d.item()));
        List<SecretLine> secrets = new ArrayList<>();
        for (Secret k : h.secrets) secrets.add(new SecretLine(k.id, k.fact.kind().ordinal(), k.stage.ordinal(), k.fact.name(), k.source, k.day, k.knowers, k.demands, k.price(wage, day), Secret.full(k.fact, wage), k.fact.amount()));
        String account = HouseService.account(server, s, x);
        var ledger = EconomyService.state(server).ledger();
        return new DenSnapshot(true, x.id(), closed, h.open, h.price, h.hide, h.fame, h.mood(), h.crowd(), h.heat >= 80 ? 3 : h.heat >= 60 ? 2 : h.heat >= 35 ? 1 : 0,
                ledger.hasAccount(account) ? ledger.balance(account) : 0, wage, stock, h.till, law, List.copyOf(h.nights), people,
                h.offers.stream().map(o -> new OfferLine(o.id(), o.first() + " " + o.last(), o.female(), o.age(), o.debt(), o.story(), (int) Math.max(0, o.until() - day))).toList(), secrets,
                Optional.ofNullable(h.meeting).map(m -> new MeetingLine(m.id(), m.kind().ordinal(), m.fact().name(), m.fact().amount())), letter);
    }

    static void write(RegistryFriendlyByteBuf buf, DenSnapshot d) {
        buf.writeBoolean(d.built);
        buf.writeUUID(d.site).writeUtf(d.closed, 128);
        buf.writeBoolean(d.open);
        buf.writeVarInt(d.price).writeVarInt(d.hide).writeVarInt(d.fame).writeVarInt(d.mood).writeVarInt(d.crowd).writeVarInt(d.signs);
        buf.writeVarLong(d.balance).writeVarLong(d.wage).writeVarLong(d.stock).writeVarLong(d.till).writeVarInt(d.law);
        buf.writeCollection(d.nights, (b, n) -> {
            b.writeLong(n.day());
            b.writeVarInt(n.guests()).writeVarInt(n.drinks()).writeVarInt(n.mood()).writeVarLong(n.entry()).writeVarLong(n.bar()).writeVarLong(n.lodges()).writeVarLong(n.tips()).writeVarLong(n.hidden()).writeVarInt(n.heard());
        });
        buf.writeCollection(d.people, (b, p) -> {
            b.writeUUID(p.id).writeUtf(p.name, 64);
            b.writeBoolean(p.female);
            b.writeVarInt(p.age).writeVarInt(p.post);
            b.writeCollection(p.skills, (x, v) -> x.writeVarInt(v));
            b.writeVarLong(p.debt).writeVarInt(p.story).writeVarLong(p.since).writeVarInt(p.terms);
        });
        buf.writeCollection(d.offers, (b, o) -> {
            b.writeUUID(o.id).writeUtf(o.name, 64);
            b.writeBoolean(o.female);
            b.writeVarInt(o.age).writeVarLong(o.debt).writeVarInt(o.story).writeVarInt(o.days);
        });
        buf.writeCollection(d.secrets, (b, k) -> b.writeUUID(k.id).writeVarInt(k.kind).writeVarInt(k.stage).writeUtf(k.about, 128).writeUtf(k.source, 128).writeVarLong(k.day).writeVarInt(k.knowers).writeVarInt(k.demands)
                .writeVarLong(k.price).writeVarLong(k.full).writeVarLong(k.amount));
        buf.writeOptional(d.meeting, (b, m) -> b.writeUUID(m.id).writeVarInt(m.kind).writeUtf(m.about, 128).writeVarLong(m.amount));
        buf.writeOptional(d.letter, (b, l) -> b.writeVarInt(l.about).writeVarLong(l.demand).writeVarInt(l.days).writeBoolean(l.traced));
    }

    static DenSnapshot read(RegistryFriendlyByteBuf buf) {
        return new DenSnapshot(buf.readBoolean(), buf.readUUID(), buf.readUtf(128), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                buf.readList(b -> new House.Night(b.readLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readVarInt())),
                buf.readList(b -> new PersonLine(b.readUUID(), b.readUtf(64), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readList(x -> x.readVarInt()), b.readVarLong(), b.readVarInt(), b.readVarLong(), b.readVarInt())),
                buf.readList(b -> new OfferLine(b.readUUID(), b.readUtf(64), b.readBoolean(), b.readVarInt(), b.readVarLong(), b.readVarInt(), b.readVarInt())),
                buf.readList(b -> new SecretLine(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readUtf(128), b.readUtf(128), b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarLong())),
                buf.readOptional(b -> new MeetingLine(b.readUUID(), b.readVarInt(), b.readUtf(128), b.readVarLong())),
                buf.readOptional(b -> new LetterLine(b.readVarInt(), b.readVarLong(), b.readVarInt(), b.readBoolean())));
    }
}

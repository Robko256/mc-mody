package sk.realms.religion.church;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;

/** Obrady (docs/religion/06): nedeľná omša, sobáš s hostinou, krst s krstnými rodičmi, pohreb s farárom a spoveď. */
public final class Rites implements CivilizationApi.Chapel {
    /** Sekundy svetla; o koľko percent omša a spoveď uľavia; najviac ľudí na omši; milodar na osobu. */
    public static final int MASS_SECONDS = 150, MASS_RELIEF = 20, CONFESS_RELIEF = 40, PEWS = 24, ALMS = 2;

    @Override
    public @Nullable BlockPos altar(MinecraftServer server, UUID settlement) {
        ChurchService.Parish p = ChurchService.parish(server, settlement);
        return p == null ? null : p.desk();
    }

    @Override
    public void held(MinecraftServer server, UUID settlement, String rite, List<UUID> main, List<UUID> people) {
        ChurchService.Parish p = ChurchService.parish(server, settlement);
        if (p == null || main.isEmpty()) return;
        Church church = ChurchService.church(server);
        long day = ChurchService.day(server);
        switch (rite) {
            case "birth" -> christen(server, p, main.getFirst(), people);
            // Pohreb s farárom: smútok prejde rýchlejšie.
            case "death" -> {
                people.forEach(x -> CivilizationApi.comfort(server, x));
                Treasury.will(server);
            }
            default -> { }
        }
        if (p.priest() != null && !people.contains(p.priest())) people.add(0, p.priest());
        church.record(rite, p.name(), names(server, main), day);
        ring(server, p, rite.equals("birth"));
        ChurchData.get(server).setDirty();
    }

    /** Dvaja krstní rodičia: muž a žena, ktorých majú rodičia najradšej. */
    private static void christen(MinecraftServer server, ChurchService.Parish p, UUID child, List<UUID> people) {
        List<UUID> parents = people.stream().filter(x -> !x.equals(child)).toList();
        List<UUID> chosen = new ArrayList<>();
        for (boolean female : new boolean[]{false, true}) CivilizationApi.people(server, p.town()).stream()
                .filter(x -> x.adult() && x.female() == female && !people.contains(x.id()) && x.years() < 60)
                .max(Comparator.<CivilizationApi.Person>comparingInt(x -> parents.stream().mapToInt(a -> Minds.of(server, a).tie(x.id().toString()).affection).sum())
                        .thenComparing(x -> x.id().toString()))
                .ifPresent(x -> chosen.add(x.id()));
        CivilizationApi.setGodparents(server, child, chosen);
        long day = ChurchService.day(server);
        for (UUID godparent : chosen) for (UUID parent : parents) Minds.edit(server, parent).bond(godparent.toString(), names(server, List.of(godparent)), 8, 10, day);
        people.addAll(chosen);
    }

    private static String names(MinecraftServer server, List<UUID> who) {
        return who.stream().map(x -> CivilizationApi.person(server, x).map(CivilizationApi.Person::name).orElse("")).filter(x -> !x.isEmpty()).collect(Collectors.joining(", "));
    }

    private static void ring(MinecraftServer server, ChurchService.Parish p, boolean water) {
        var level = server.overworld();
        if (p.desk() == null || !level.isLoaded(p.desk())) return;
        level.playSound(null, p.desk(), water ? SoundEvents.BUCKET_EMPTY : SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, water ? 0.8F : 3, 1);
    }

    /** Raz za sekundu: v nedeľu dopoludnia zvonia na omšu. */
    public static void second(MinecraftServer server) {
        long hour = server.overworld().getOverworldClockTime() % 24_000;
        if (hour < 1_000 || hour >= 6_000) return;
        Church church = ChurchService.church(server);
        long day = ChurchService.day(server);
        for (ChurchService.Parish p : ChurchService.parishes(server)) if (p.desk() != null && church.massDue(p.town().toString(), day)) mass(server, p);
    }

    /** Odslúži omšu hneď. */
    public static void mass(MinecraftServer server, ChurchService.Parish p) {
        Church church = ChurchService.church(server);
        long day = ChurchService.day(server);
        church.massed.put(p.town().toString(), day);
        // Kto bol minule, príde skôr; chorí ostanú doma.
        List<UUID> flock = CivilizationApi.people(server, p.town()).stream()
                .filter(x -> x.health() >= 40 && x.species().isEmpty() && !x.job().equals("guard"))
                .sorted(Comparator.<CivilizationApi.Person>comparingInt(x -> church.attended.containsKey(x.id().toString()) ? 0 : 1).thenComparing(x -> x.id().toString()))
                .limit(Math.max(3, PEWS * church.reputation / 100)).map(CivilizationApi.Person::id).collect(Collectors.toCollection(ArrayList::new));
        int front = 0;
        if (p.priest() != null) {
            flock.remove(p.priest());
            flock.add(0, p.priest());
            front = 1;
        }
        if (flock.isEmpty()) return;
        CivilizationApi.assemble(server, p.town(), "mass", flock, p.desk(), front, MASS_SECONDS);
        for (UUID x : flock) {
            church.attended.put(x.toString(), day);
            CivilizationApi.cheer(server, x, 4);
            Minds.edit(server, x).soothe(MASS_RELIEF, day);
        }
        String account = ChurchService.account(p.town());
        EconomyService.state(server).ledger().openAccount(account, AccountKind.CITY, p.town().toString(), "realms_religion.church.account", day);
        CivilizationApi.alms(server, p.town(), flock, PriceLevel.live(ALMS), account, "realms_religion.memo.collection");
        church.record("mass", p.name(), String.valueOf(flock.size()), day);
        ring(server, p, false);
        ChurchData.get(server).setDirty();
    }

    /** Po spovedi sa človeku uľaví. */
    static void confessed(MinecraftServer server, ChurchService.Parish p, String who) {
        UUID id = UUID.fromString(who);
        Minds.edit(server, id).soothe(CONFESS_RELIEF, ChurchService.day(server));
        if (p.desk() == null || CivilizationApi.person(server, id).isEmpty()) return;
        List<UUID> two = new ArrayList<>(List.of(id));
        if (p.priest() != null) two.add(p.priest());
        CivilizationApi.assemble(server, p.town(), "confession", two, p.desk(), two.size(), 40);
    }
}

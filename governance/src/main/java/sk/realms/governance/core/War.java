package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vojna dvoch strán. Prvý na zozname stranu vedie, ostatní sú spojenci; o mieri rozhodujú vedúci. */
public final class War {
    public enum Aim {
        /** O územie: porazený ho odovzdá ľahšie. */
        LAND,
        /** O náhradu v peniazoch: porazený ju zaplatí ľahšie. */
        TRIBUTE,
        /** Pomsta za krivdy: vlastní ľudia ju znášajú lepšie. */
        HONOUR
    }

    public enum Peace {
        /** Každý si odnesie, čo mal pred vojnou. */
        WHITE,
        /** Navrhovateľ si nechá územie, ktoré obsadil. */
        LAND,
        /** Druhá strana zaplatí náhradu. */
        TRIBUTE,
        /** Navrhovateľ sa vzdá a zaplatí on. */
        YIELD
    }

    /** Bitka alebo obsadenie sektora; {@code lost} a {@code foe} sú straty víťaza a porazeného. */
    public record Battle(long day, int x, int z, String winner, String loser, int lost, int foe) {
    }

    /** Ponuka mieru; rozhodne o nej druhá strana. */
    public record Offer(String by, Peace peace, long day) {
    }

    public int id;
    public Aim aim = Aim.LAND;
    public List<String> attackers = new ArrayList<>(), defenders = new ArrayList<>();
    public long day, ended = -1;
    /** Body z bitiek z pohľadu útočníka, −40 až 40. */
    public int battles;
    /** Únava z vojny v % podľa krajiny. */
    public Map<String, Integer> weary = new HashMap<>();
    public List<Battle> log = new ArrayList<>();
    public Map<String, Offer> offers = new HashMap<>();
    public Peace result = Peace.WHITE;
    public String winner = "";

    public boolean open() { return ended < 0; }

    public List<String> side(String who) { return attackers.contains(who) ? attackers : defenders; }

    public List<String> enemies(String who) { return attackers.contains(who) ? defenders : defenders.contains(who) ? attackers : List.of(); }

    public boolean of(String who) { return attackers.contains(who) || defenders.contains(who); }

    public boolean leads(String who) { return attackers.getFirst().equals(who) || defenders.getFirst().equals(who); }
}

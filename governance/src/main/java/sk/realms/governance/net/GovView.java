package sk.realms.governance.net;

import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.Place;

/** Čo vidí okno štátu. Bez štátu je to sprievodca založením. */
public final class GovView {
    public Place place = Place.DESK;
    public @Nullable State state;
    /** Hráč je hlava štátu a smie meniť; inak len číta. */
    public boolean head;
    /** Hráč je zakladateľ v suverénnom režime a smie presadiť návrh. */
    public boolean sovereign;
    public long day, treasury, funds;
    public int cost, radius, population;
    /** Odhad súhlasu v % pre čakajúce návrhy. */
    public Map<Integer, Integer> estimates = new HashMap<>();
    public String message = "";
    public boolean ok;

    /** Návrh od hráča: pri založení celý, pri zmene ústavy alebo vlajky len jeho časť. */
    public static final class Draft {
        public String name = "";
        public @Nullable Constitution constitution;
        public @Nullable Flag flag;
    }
}

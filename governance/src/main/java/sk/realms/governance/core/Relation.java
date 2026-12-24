package sk.realms.governance.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Vzťah dvoch krajín v % a čo ho ťahá hore alebo dole. */
public final class Relation {
    public int value = 50;
    /** Krivda a vďačnosť v bodoch; denne slabnú. */
    public int grudge, favour;
    /** Do ktorého dňa má štát o krajine tajné správy. */
    public long intel;
    public Map<String, Integer> why = new LinkedHashMap<>();
}

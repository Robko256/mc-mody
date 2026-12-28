package sk.realms.economy.client.people;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Stav vykreslenia človeka: vzhľad ({@link sk.realms.economy.people.Look}), vek tela v rokoch ({@link sk.realms.economy.people.Life}) a odev. */
public class PersonState extends HumanoidRenderState {
    public int look, age = 28;
    public boolean asleep;
    /** Ako hlboko kľačí, 0–1. */
    public float kneel;
    public sk.realms.economy.content.@org.jspecify.annotations.Nullable Gesture gesture;
    /** Koľko z gesta už prešlo, 0–1. */
    public float gestureTime;
    /** Značka nad hlavou ({@link sk.realms.economy.people.Person#mark}). */
    public int mark;
    /** Riadky vety nad hlavou, prázdne = mlčí ({@link Speech}). */
    public java.util.List<net.minecraft.util.FormattedCharSequence> speech = java.util.List.of();
    public Outfit outfit = Outfit.PLAIN;
}

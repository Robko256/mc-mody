package sk.realms.economy.client.people;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Stav vykreslenia človeka: vzhľad ({@link sk.realms.economy.people.Look}), vekový stupeň (0 dieťa až 3 starec) a odev. */
public class PersonState extends HumanoidRenderState {
    public int look, stage = 1;
    public boolean asleep;
    public Outfit outfit = Outfit.PLAIN;
}

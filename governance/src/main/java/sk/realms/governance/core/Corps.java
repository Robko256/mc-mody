package sk.realms.governance.core;

/** Oddiel vojska na mape. */
public final class Corps {
    public enum Kind {
        /** Domobrana: lacná, slabá, viac než základy sa nenaučí. */
        MILITIA(1, 2, 100, 40, 40),
        /** Pechota. */
        INFANTRY(2, 2, 400, 120, 100),
        /** Jazda: rýchla a silná v poli. */
        CAVALRY(3, 4, 900, 200, 100),
        /** Obliehacie stroje: v poli slabé, proti opevneniu rozhodujú. */
        SIEGE(1, 1, 1_500, 240, 100);

        /** Sila muža, sektorov za deň, výzbroj a denný plat muža v € pri základnej mzde 240 €, strop výcviku. */
        public final int force, speed, cost, upkeep, drill;

        Kind(int force, int speed, int cost, int upkeep, int drill) {
            this.force = force;
            this.speed = speed;
            this.cost = cost;
            this.upkeep = upkeep;
            this.drill = drill;
        }
    }

    public int id;
    public Kind kind = Kind.MILITIA;
    public int men, morale = 75, training = 10;
    /** Kde stojí a kam ide (sektory). */
    public int x, z, toX, toZ;

    public boolean moving() { return x != toX || z != toZ; }

    /** Bojová sila podľa počtu, výcviku a morálky. */
    public int power() { return (int) Math.ceil(men * kind.force * (60 + training) / 100.0 * (40 + morale) / 100.0); }
}

package sk.realms.economy.core;

/** Jeden pohyb v transakcii: z účtu {@code from} na účet {@code to}, kladná suma. */
public record Leg(String from, String to, long amount) {
}

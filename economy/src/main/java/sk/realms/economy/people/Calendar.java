package sk.realms.economy.people;

import java.util.List;

/**
 * Krstné mená ľudí vo všetkých moduloch: zriedkavé mená zo slovenského kalendára (zakladateľ 26. 12.: „totálne tie, čo sa najmenej
 * používajú“). Bežné mená ako Peter, Martin či Katarína sem nepatria. Rovnaké pre SK aj EN, mená sa neprekladajú.
 */
public final class Calendar {
    public static final List<String> MEN = List.of("Abdon", "Absolón", "Achác", "Aladár", "Alfonz", "Amand", "Ambróz", "Anastáz", "Anatol", "Andronik",
            "Anzelm", "Apolinár", "Aristid", "Arkád", "Arpád", "Atanáz", "Attila", "Aurel", "Barnabáš", "Bartolomej", "Bazil", "Beňadik", "Belo", "Blahoslav",
            "Bohumil", "Boleslav", "Bonifác", "Bystrík", "Celestín", "Cézar", "Ctibor", "Ctirad", "Cyprián", "Čestmír", "Demeter", "Dezider", "Dionýz",
            "Domoľub", "Donát", "Drahotín", "Elemír", "Emerich", "Erazim", "Ervín", "Eugen", "Eusébius", "Evarist", "Ezechiel", "Fedor", "Ferdinand",
            "Fidél", "Filemon", "Florián", "Fortunát", "Fridolín", "Gašpar", "Gedeon", "Gejza", "Gerazim", "Gorazd", "Gothard", "Hieronym", "Hilár",
            "Honorát", "Hortenz", "Hostimil", "Hostisvit", "Hugolín", "Hyacint", "Hypolit", "Chranibor", "Ignác", "Ilarion", "Inocent", "Irenej", "Izidor",
            "Jarolím", "Jerguš", "Joachim", "Kajetán", "Kandid", "Kastor", "Klement", "Koloman", "Konštantín", "Kornel", "Krasoslav", "Krišpín", "Kvetoň",
            "Kvído", "Lazár", "Leopold", "Levoslav", "Libor", "Ľudomil", "Ľudovít", "Makar", "Medard", "Melichar", "Metod", "Mladoň", "Modest", "Mojmír",
            "Mojžiš", "Móric", "Narcis", "Nestor", "Nikodém", "Oldrich", "Orest", "Osvald", "Otakar", "Pankrác", "Pantaleon", "Placid", "Polykarp",
            "Pravoslav", "Pribina", "Prokop", "Radúz", "Rainold", "Rochus", "Romuald", "Saturnín", "Serafín", "Sergej", "Servác", "Severín", "Silvester",
            "Spiridon", "Svätobor", "Svätopluk", "Svetozár", "Svorad", "Šalamún", "Tadeáš", "Teodoz", "Teofil", "Tichomír", "Timon", "Trifon", "Tulius",
            "Valér", "Vendelín", "Vincent", "Vít", "Víťazoslav", "Vojmír", "Vratislav", "Vratko", "Xavér", "Xenofón", "Záboj", "Záviš", "Zenon",
            "Zvonimír", "Žigmund", "Žitoslav");
    public static final List<String> WOMEN = List.of("Adelgunda", "Afrodita", "Agapa", "Aglája", "Agnesa", "Albína", "Alojzia", "Amália", "Ambrózia",
            "Anastázia", "Anunciáta", "Apolónia", "Aranka", "Ariadna", "Aurélia", "Balbína", "Benilda", "Berenika", "Bernardína", "Berta", "Bibiána",
            "Blažena", "Boleslava", "Božidara", "Brigita", "Brunhilda", "Celestína", "Dagmara", "Desdemona", "Dionýzia", "Dobroslava",
            "Drahotína", "Dulcinela", "Edita", "Elektra", "Eleonóra", "Elvíra", "Ermelinda", "Etela", "Eufrozina", "Eugénia", "Eulália", "Eunika",
            "Eusébia", "Faustína", "Febrónia", "Felícia", "Fidélia", "Filipína", "Filoména", "Flávia", "Florentína", "Fortunáta", "Fridolína", "Genovéva",
            "Gertrúda", "Gizela", "Hedviga", "Hermína", "Hilda", "Hildegarda", "Honoráta", "Hortenzia", "Hyacinta", "Chranislava", "Ifigénia", "Ignácia",
            "Ilona", "Imelda", "Inocencia", "Irma", "Izidora", "Izolda", "Jadviga", "Jela", "Jolana", "Judita", "Kandida", "Klementína", "Kleopatra",
            "Klotilda", "Konkordia", "Kordula", "Kornélia", "Krasava", "Krescencia", "Kunigunda", "Kvetoslava", "Leokádia", "Leopoldína", "Libuša", "Lukrécia",
            "Ľudmila", "Ľudomila", "Mahuliena", "Malvína", "Matilda", "Melánia", "Meluzína", "Milota", "Mladena", "Nadežda", "Oktávia", "Olympia", "Otília",
            "Pamfília", "Paskália", "Pelagia", "Penelopa", "Perla", "Perzida", "Petronela", "Polyxénia", "Pravoslava", "Prudencia", "Rozália", "Rozvita",
            "Rozína", "Ružena", "Saloména", "Scholastika", "Serafína", "Sibyla", "Sidónia", "Sulamita", "Svatava", "Šarlota", "Tekla", "Teodózia", "Teofila",
            "Uršuľa", "Valéria", "Vendelína", "Vieroslava", "Vojteška", "Xénia", "Zdislava", "Zenóbia", "Zita", "Zlatica", "Želislava", "Želmíra", "Žitoslava");

    private Calendar() {
    }

    public static List<String> of(boolean female) { return female ? WOMEN : MEN; }

    /** Meno podľa poradia; susedné čísla dostanú mená z celého zoznamu, nie od rovnakého písmena. */
    public static String at(boolean female, int n) {
        List<String> list = of(female);
        return list.get(Math.floorMod(n * 37L, list.size()));
    }
}

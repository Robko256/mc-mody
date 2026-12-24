package sk.realms.civilization.net;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.RealmsCivilization;

/** Klient → server: jedna akcia v správe osady. Právo a platnosť vždy overuje server. */
public record CivAction(int containerId, int kind, UUID target, int amount, String text, Optional<ItemStackTemplate> item) implements CustomPacketPayload {
    public enum Kind {
        /** Pravidlo príchodu nových obyvateľov ({@code amount} = poradie v {@code MigrationMode}). */ MIGRATION,
        /** {@code text} = nové meno osady. */ RENAME,
        /** {@code amount} = poradie zamerania. */ FOCUS,
        /** Obyvateľ {@code target} dostane prácu {@code amount}. */ JOB,
        /** Stavba {@code target} sa posunie v poradí o {@code amount}. */ MOVE_SITE,
        /** Zbúra stavbu {@code target}. */ RAZE,
        /** Dá hráčovi stavebný plán {@code text}. */ TAKE_PLAN,
        /** Vydá {@code amount} kusov {@code item} zo skladu. */ TAKE,
        /** Vloží do skladu tovar z kurzora. */ PUT_HELD,
        /** Vloží do skladu celý batoh (rýchly pás nie). */ PUT_ALL,
        /** Pracovisko {@code target} má mať {@code amount} ľudí. */ STAFF,
        /** Pivovar {@code target} bude variť nápoj {@code amount}. */ PRODUCT,
        /** Pracovisko {@code target} dostane pozemok; {@code text} = „využitie x0 z0 x1 z1“. */ ZONE_ADD,
        /** Zruší pozemok {@code target}. */ ZONE_DEL,
        /** Prácu obyvateľa {@code target} opäť určuje radnica; bez {@code target} zapne či vypne rozdeľovanie v osade. */ AUTO,
        /** Usadí hosťa krčmy {@code target}. */ ACCEPT,
        /** Povrch ciest ({@code amount} = poradie v {@code RoadStyle}). */ ROAD_STYLE,
        /** Prepojí budovy bez cesty s radnicou. */ ROAD_ALL,
        /** Nová cesta; {@code text} = „0 x0 z0 x1 z1“. */ ROAD_ADD,
        /** Zruší cestu {@code target}. */ ROAD_DEL,
        /** Zapne alebo vypne časť infraštruktúry {@code amount} (poradie v {@code Infra}). */ INFRA,
        /** Pracovisko {@code target} dostane dôležitosť {@code amount} (poradie v {@code Priority}). */ PRIORITY,
        /** Dielňa {@code target} má držať {@code amount} kusov výrobku {@code text}; −1 = predvolený cieľ. */ GOAL,
        /** Baňa {@code target} začne raziť ďalšiu štôlňu. */ DEEPEN,
        /** Založí účet osady. */ OPEN_MONEY,
        /** Vloží {@code amount} € z účtu hráča do pokladnice. */ DEPOSIT,
        /** Vyberie {@code amount} € z pokladnice na účet hráča. */ WITHDRAW,
        /** Sadzba {@code text} ({@code Budget.Rate}) bude {@code amount} %. */ RATE,
        /** Povolanie {@code amount} dostane {@code text} % mzdy osady. */ JOB_PAY,
        /** Obchod s tovarom; {@code text} = „tovar spôsob“, {@code amount} = koľko má ostať v sklade. */ DEAL,
        /** Povolí alebo zakáže predaj domov obyvateľom. */ HOMES,
        /** Vytýči parcelu za {@code amount} €; {@code text} = „prenájom(0/1) x0 z0 x1 z1“. */ PARCEL_ADD,
        /** Zruší voľnú parcelu {@code target}. */ PARCEL_DEL,
        /** Kúpi alebo prenajme parcelu {@code target}; smie každý hráč. */ PARCEL_TAKE,
        /** Držiteľ sa vzdá parcely {@code target}. */ PARCEL_LEAVE,
        /** Pracovisko {@code target} bude patriť firme {@code text} (prázdne = osade). */ COMPANY,
        /** Posunie hranice osady. */ EXPAND,
        /** Navrhne štvrť; {@code text} = „účel x0 z0 x1 z1“. */ DISTRICT,
        /** Schváli návrh štvrte {@code target}. */ DISTRICT_OK,
        /** Zahodí návrh štvrte {@code target}. */ DISTRICT_NO,
        /** Vyhodí z návrhu stavbu {@code target}. */ DISTRICT_DROP,
        /** Zadá hradby; {@code text} = „0 x0 z0 x1 z1“. */ WALL_ADD,
        /** Rozoberie hradby. */ WALL_DEL,
        /** Zapíše budovu, ktorú postavil hráč; {@code text} = „0 x0 z0 x1 z1“. */ OWN_ADD,
        /** Úrad {@code amount} povedie obyvateľ {@code target} (bez neho ostane voľný). */ STEWARD,
        /** Voľnosť správcu úradu {@code amount} ({@code text} = {@code Admin.Freedom}). */ FREEDOM,
        /** Denný limit správcu úradu {@code amount} ({@code text} = eurá). */ STEWARD_LIMIT,
        /** Prijme návrh správcu {@code target}. */ PROPOSAL_OK,
        /** Odmietne návrh správcu {@code target}. */ PROPOSAL_NO,
        /** Palác: {@code text} = open, price alebo hide, {@code amount} = hodnota v %. */ DEN,
        /** Obyvateľ {@code target} dostane v paláci miesto {@code amount} ({@code House.Post}); −1 = odchod. */ DEN_POST,
        /** Dlh človeka {@code target}: {@code amount} = {@code House.Terms}, posledné = spáliť zmluvu. */ DEN_TERMS,
        /** Ponuka zmluvy {@code target}: 1 odkúpiť, 0 odmietnuť. */ DEN_OFFER,
        /** Tajomstvo {@code target}: {@code text} = check, sell, press, hand, burn; {@code amount} = % plnej ceny. */ DEN_SECRET,
        /** Rozhodnutie {@code amount} na schôdzke {@code target}. */ DEN_MEETING,
        /** Odpoveď {@code amount} na vydieračský list. */ DEN_LETTER,
        /** Zákon o nevestincoch {@code amount} ({@code Admin.Law}). */ DEN_LAW,
        /** Vykúpi človeka {@code target} z dlhu; smie každý hráč. */ DEN_BUYOUT,
        /** Dielňa látok: {@code text} = čo sa mení, {@code amount} = hodnota. */ LAB,
        /** Sieť podsvetia: {@code text} = čo sa mení, {@code amount} = hodnota. */ RING,
        /** Súper {@code amount}: {@code text} = peace alebo report. */ RIVAL,
        /** Odpoveď {@code amount} pri razii ({@code Ring.Answer}). */ RAID,
        /** Dlžník paláca {@code target}: 0 odpustiť, 1 vymáhať, 2 odrobiť. */ DEBTOR,
        /** Obyvateľ {@code target} nastúpi na odvykačku. */ REHAB,
        /** Hráč si vypýta odvar; smie každý. */ BREW,
        /** Vystrojí osadníkov pre druh sídla {@code amount}; −1 = ostanú doma. */ CHARTER,
        /** Povýši sídlo na mesto. */ PROMOTE,
        /** Zapne alebo vypne dotáciu sídla {@code target} z hlavného sídla. */ SUBSIDY,
        /** Jedna rodina sa presťahuje do sídla {@code target}. */ SEND_FAMILY,
        /** Voz s {@code amount} kusmi {@code item} do sídla {@code target}. */ HAUL,
        /** Sídlo {@code target} má mať stále {@code amount} kusov {@code item}; 0 = zrušiť. */ SUPPLY_ORDER,
        /** Vyšle výpravu do Netheru. */ EXPEDITION,
        /** Zapne alebo vypne stále výpravy. */ STANDING,
        /** Otvorí knihu iného vlastného sídla {@code target}. */ OPEN_REALM;

        /** Smie akciu urobiť aj hráč, ktorý osadu nevlastní? */
        public boolean open() { return this == PARCEL_TAKE || this == PARCEL_LEAVE || this == DEN_BUYOUT || this == BREW; }
    }

    public static final Type<CivAction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CivAction> STREAM_CODEC = StreamCodec.of((buf, a) -> {
        buf.writeVarInt(a.containerId).writeVarInt(a.kind).writeUUID(a.target);
        buf.writeVarInt(a.amount).writeUtf(a.text, 64);
        ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).encode(buf, a.item);
    }, buf -> new CivAction(buf.readVarInt(), buf.readVarInt(), buf.readUUID(), buf.readVarInt(), buf.readUtf(64), ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).decode(buf)));

    public static CivAction of(int containerId, Kind kind, UUID target, int amount, String text) {
        return new CivAction(containerId, kind.ordinal(), target == null ? CivSnapshot.NONE : target, amount, text, Optional.empty());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

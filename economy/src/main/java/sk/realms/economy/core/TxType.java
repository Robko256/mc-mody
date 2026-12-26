package sk.realms.economy.core;

/** Typ transakcie. Kľúč prekladu: {@code realms_economy.tx.<name lowercase>}. */
public enum TxType {
    /** Výber hotovosti: účet → hotovosť v obehu, hráč dostane mince. */
    CASH_WITHDRAWAL,
    /** Vklad hotovosti: mince zaniknú, hotovosť v obehu → účet. */
    CASH_DEPOSIT,
    /** Výkup vzácnej suroviny centrálnou bankou: nové peniaze. */
    BUYBACK,
    /** Úver centrálnej banky banke: nové peniaze. */
    CB_LOAN,
    /** Splátka istiny úveru centrálnej banke: peniaze zanikajú. */
    CB_LOAN_REPAYMENT,
    /** Úrok centrálnej banke: ide do pokladnice sveta. */
    CB_INTEREST,
    /** Prevod medzi účtami (platby, terminály, mzdy – ďalšie míľniky). */
    TRANSFER,
    /** Poplatok (terminál, cudzí bankomat – ďalšie míľniky). */
    FEE,
    /** Platba kartou cez terminál: zákazník → obchodník (poplatok banke ide v tej istej transakcii). */
    CARD_PAYMENT,
    /** Ohlásený veľký výber: suma sa zablokuje na účte objednávok banky, mince sú pripravené na druhý deň. */
    CASH_ORDER,
    /** Zrušenie ohláseného výberu: zablokovaná suma sa vráti na účet. */
    CASH_ORDER_CANCEL,
    /** Obchod na mestskom trhu alebo trhovisku (s mestom alebo iným účastníkom; poplatok trhoviska v tej istej transakcii). */
    MARKET_TRADE,
    /** Zábezpeka kúpnej objednávky na trhovisku (zablokovanie alebo vrátenie). */
    MARKET_ESCROW,
    /** Vklad vlastníka do firmy (imanie pri založení, neskoršie vklady). */
    COMPANY_CAPITAL,
    /** Výber zisku vlastníkom z firmy (pri a.s. neskôr dividenda). */
    COMPANY_WITHDRAWAL,
    /** Denná mzda: firma → zamestnanec. */
    WAGE,
    /** Poplatok mestu za zápis do registra alebo licenciu. */
    REGISTRY_FEE,
    /** Úver komerčnej banky (aj banky hráča) klientovi alebo firme. Nie je zisk. */
    LOAN,
    /** Splátka istiny úveru komerčnej banke. Nie je náklad. */
    LOAN_REPAYMENT,
    /** Úrok z úveru alebo vkladu (u platiteľa náklad, u príjemcu tržba). */
    INTEREST,
    /** Dividenda / výplata zisku vlastníkom (aj NPC firmy). Nie je náklad. */
    DIVIDEND,
    /** Počiatočný majetok NPC mesta (úspory domácností, kapitál firiem a bánk): raz pri prvom dni sveta. */
    NPC_SEED,
    /** Nákupy domácností u NPC firiem (jedlo, remeslá a služby, bývanie). */
    NPC_SALES,
    /** Nákup surovín medzi NPC firmami. */
    NPC_INPUTS,
    /** Krach NPC firmy alebo banky: zvyšok peňazí veriteľom a vlastníkom, odpis úveru, prevzatie vkladov. */
    NPC_BANKRUPTCY,
    /** Zúčtovanie medzi bankami (presun rezerv za presunuté vklady, prevzatie úveru pri prechode firmy). Nie je zisk ani náklad. */
    INTERBANK,
    /** Kúpa alebo predaj akcií na burze (aj primárna ponuka hráčskej firmy). */
    SHARE_TRADE,
    /** Vklad klienta do fondu. */
    FUND_INVEST,
    /** Výber z fondu. */
    FUND_REDEEM,
    /** Denné vyrovnanie hodnoty fondu s trhom (zisk alebo strata klientov). */
    FUND_SETTLEMENT,
    /** Poplatok fondu (vstupný, správa, z výnosu, výstupný): tržba investičnej spoločnosti. */
    FUND_FEE,
    /** Poplatok za vstup firmy na burzu (mestu). */
    LISTING_FEE,
    /** Poplatok maklérovi za vykonaný pokyn: tržba investičnej spoločnosti. */
    BROKER_FEE,
    /** Poistné: klient → poisťovňa (aj zaistné poisťovne zaisťovni). */
    INSURANCE_PREMIUM,
    /** Poistné plnenie: poisťovňa → klient alebo stavbári; podiel zaisťovne a náhrada od vinníka. */
    INSURANCE_CLAIM,
    /** Presun z dcéry do holdingu za služby, majetok alebo pôžičku (tunelovanie). */
    GROUP_TRANSFER,
    /** Obchod s cudzím mestom: platba za vývoz alebo dovoz. */
    FOREIGN_TRADE,
    /** Doprava medzi mestami. */
    FREIGHT,
    /** Pokuta a vrátenie peňazí po kontrole centrálnej banky. */
    FINE,
    /** Plat najatého manažéra. */
    MANAGER_PAY,
    /** Nákup hráča pri pulte predajne. */
    SHOP_SALE,
    /** Náklady predajne: nájom, reklama, lepšie suroviny, vybavenie. */
    SHOP_COST,
    /** Nájom stánku, poplatok a skladné súkromného trhoviska, jeho údržba. */
    MARKET_RENT,
    /** Dodávka vopred: záloha, vrátenie, prepadnutie a platba za tovar. */
    FORWARD,
    /** Výmena na zmluvnom stole medzi dvoma hráčmi. */
    CONTRACT,
    /** Predaj a predplatné novín. */
    PRESS_SALE,
    /** Inzerát alebo plagát: firma → vydavateľ. */
    ADVERT,
    /** Papier, atrament a mestský náklad novín. */
    PRESS_COST,
    /** Zásah operátora cisárskou pečaťou: peniaze vydá alebo stiahne centrálna banka. */
    OPERATOR,
    /** Kúpa alebo predaj firmy private equity fondom. */
    FUND_DEAL,
    /** Náklady veľkého fondu: preverenie, rozhodnutia vo firmách, stavba a údržba. */
    FUND_COST,
    /** Výsledok firiem vo fonde za týždeň. */
    FUND_INCOME,
    /** Mýto za voz na novej ceste alebo moste. */
    TOLL,
    /** Predaj dlhopisov: investor → ten, kto si požičal. Nie je zisk. */
    BOND_ISSUE,
    /** Splatenie dlhopisov. Nie je náklad. */
    BOND_REPAY,
    /** Provízia za zariadenie emisie: ten, kto si požičal → investičná spoločnosť. */
    BOND_FEE,
    /** Predaj zástavy exekútorom. */
    PLEDGE_SALE,
    /** Odmena exekútora. */
    BAILIFF_FEE,
    /** Audit účtov firmy. */
    AUDIT_FEE,
    /** Úplatok; v knihe ostane navždy. */
    BRIBE,
    /** Stavba budovy podniku: firma → mesto (stavbári a materiál). Je to majetok, nie náklad dňa. */
    CONSTRUCTION,
    /** Vlastné peniaze investičnej spoločnosti v jej fonde (vklad aj výber). Nie je tržba ani náklad. */
    OWN_FUND,
    /** Otvorenie a prevádzka pobočky v cudzom meste. */
    BRANCH_COST,
    /** Daň: hráč, domácnosti alebo firma → štátna pokladnica (Governance). */
    TAX,
    /** Výdavok štátu: pokladnica → domácnosti alebo firmy (Governance). */
    STATE_SPENDING,
    /** Clo za tovar cez hranicu: obchodník → štát alebo cudzie mesto (Governance). */
    CUSTOMS,
    /** Platby medzi štátmi: dary, príspevky do spoločnej pokladnice, náhrady (Governance). */
    STATE_TRANSFER,
    /** Výpalné a korisť podsvetia (Governance). */
    RACKET,
    /** Kasíno: nákup a vrátenie žetónov (peniaze hráča ↔ jeho žetóny v tej istej knihe). */
    CASINO_CHIPS,
    /** Stávka hosťa a jej vrátenie. */
    CASINO_BET,
    /** Výhra hosťa aj hlavná výhra. */
    CASINO_WIN,
    /** Bar, izby, členstvo VIP, mzdy a daň z hier. */
    CASINO_FEE,
    /** Pôžička hosťovi a jej splátka s úrokom. */
    CASINO_LOAN,
    /** Majetok zamenený za žetóny, jeho vykúpenie, nájom a predaj. */
    CASINO_PLEDGE,
    /** Zakladateľ dopĺňa kasu alebo si z nej berie zisk. */
    CASINO_OWNER;

    public String translationKey() {
        return "realms_economy.tx." + name().toLowerCase(java.util.Locale.ROOT);
    }
}

#!/usr/bin/env bash
# Skutočné snímky z Minecraft klienta (bez displeja: Xvfb + Mesa llvmpipe).
# Použitie: tools/review/capture.sh [modul] [jazyky]   napr. tools/review/capture.sh economy "sk_sk en_us"
# Samostatná scéna: REVIEW_SCENE=cb tools/review/capture.sh economy sk_sk (budova CB) alebo cbworld (jej samostavba v obyčajnom svete), podniky (návrhy stavieb podnikov, tools/art/podniky), stavby (tie isté stavby tak, ako ich postaví mod, obrys a výber).
# Podnik (otvorenie, okno, zákazníci, večer): REVIEW_SCENE=podnik. Podnikateľský zápisník: REVIEW_SCENE=zapisnik, dvere stavieb: dvere, živé budovy: zive, ďalší krok a hlavné menu: cesta, kontrola budov podnikov po poschodiach: prehliadka, pečať a rady: pecat, jeden kus z veľkého bloku: kusy, posuvné dvere a plagáty na tabuli: opravy. Moc: moci, impérium: imperium, majetok a ocenenie firiem: majetok. Kasíno: kasino (všetko), kasino_dom (chrám a miestnosti), kasino_okna (okná). Obrázky do výberu budov: REVIEW_SCENE=prehliadka REVIEW_PICTURES=1, potom tools/art/podniky/obrazky.py.
# Elite: REVIEW_SCENE=pohyb alebo pohyb_<1-6> (premeny a gestá členov s videami), kolesa (kolesá mocí), tvory (tvory svorky s videami), okna_clenov (okná a lístky členov na obrazovke 16 : 10).
# Governance: REVIEW_SCENE=vojaci (len vojaci vo svete).
# Civilization s Governance: REVIEW_SCENE=hranie (týždeň hry ako hráč v obyčajnom svete), dane (9 dní daní), miesta (kontrola pozemkov v obyčajnom svete).
# Civilization: REVIEW_SCENE=robota (ľudia pri práci, videá), zivoty (vlastné životy: reči, pád a návrat, tajomstvo, okno Ľudia a ty), svedkovia (reakcie, krádež, stráž a plagáty), vtaky (holuby a husi), zariadenie (izby s nábytkom), stavby (70 stavieb zvonka), podniky (30 budov s prácou), osada (stavanie, C2), praca (práca a jedlo, C3) c3 (podniky aj praca), cesty (Hlavné mesto s cestami), mesto (jeho katalóg aj cesty), ludia (postavy, rodiny a obrazovky C4) rodiny (ludia aj 21 budov C4), dielne (remeslá a kuriéri, C5) alebo remesla (dielne aj 35 budov C5), trznice (14 budov C6) a peniaze (účet, obchod, parcely, C6), straznice (7 budov C7) a sprava (štvrť, hradby, stráže, správcovia, C7).
# Elite: REVIEW_SCENE=autorita (schopnosti zakladateľa) alebo len moci, clenovia (skúšanie členov), polnoc (noviny Elity), nekromant, dimenzionista, prizrak, sudca, architekt, hmyz, podoba, premena, okno, pav (páv, mora a sentimonštrá), skaza (zborený dom a jeho obnova).
# Elite, Supreme na Dvore a jeho okno: REVIEW_SCENE=supreme, úvodná scéna ako video: uvod.
# Hlavné menu so všetkými modmi naraz: REVIEW_SCENE=menu tools/review/capture.sh religion sk_sk
# Audit všetkých okien všetkých modov (preklikne každú dlaždicu, záložku a tlačidlo, hľadá mŕtve tlačidlá, chýbajúce preklady, texty cez seba): REVIEW_SCENE=audit REVIEW_TIMEOUT=5400 tools/review/capture.sh religion sk_sk; len časť: AUDIT_ONLY=money,cult, bez stláčania tlačidiel: AUDIT_PART=menu. Výsledok audit/audit.txt.
# Elite, nové činy členov proti obyčajným tvorom s videami: REVIEW_SCENE=prerabka alebo prerabka_<1-6>.
# Religion: REVIEW_SCENE=kukly (vnútorný poriadok kultu: kukly, vysviacka, súd, nové stránky okna), sudca, nekromant, dimenzionista, prizrak (celá krypta), postavy alebo postavy_<0-4> (všetky hodnosti jedného boha s videami pohybov).
# Karta človeka (Civilization): REVIEW_SCENE=clovek.
#   palac (palác do katalógu) a vecer (večer v paláci, videá tanca a obrazovky podsvetia, P2; video zloží tools/review/video.sh).
# Okná účtu, bankomatu, banky a trhu bez blokov: REVIEW_SCENE=okna. Úzka obrazovka 16 : 10: REVIEW_SIZE=1152x720 (orezané texty: grep „skrátený text“ v logu).
# Výstup: <modul>/build/review-captures/<jazyk>/ (captures.json + PNG)
set -euo pipefail
cd "$(dirname "$0")/../.."
MOD="${1:-economy}"
LANGS="${2:-sk_sk en_us}"
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
if [ -d /opt/jdk-25 ]; then export JAVA_HOME=/opt/jdk-25 PATH=/opt/jdk-25/bin:$PATH; fi
OUT="$MOD/build/review-captures"
rm -rf "$OUT.tmp" && mkdir -p "$OUT.tmp"
for L in $LANGS; do
  mkdir -p "$MOD/run-review" && echo "$L" > "$MOD/run-review/review-lang.txt"
  echo "${REVIEW_SCENE:-}" > "$MOD/run-review/review-scene.txt"
  if [ -f "tools/review/${REVIEW_SCENE:-}_scene.py" ]; then python3 "tools/review/${REVIEW_SCENE}_scene.py" "$MOD/run-review/scene.txt"; fi
  case "${REVIEW_SCENE:-}" in cb) python3 tools/art/cb/building.py "$MOD/run-review/cb_views.txt" ;;
    podniky|stavby) [ "$MOD" = civilization ] || { python3 tools/art/podniky/main.py "$MOD/run-review/podniky"; (cd "$MOD/run-review/podniky" && ls -d */ | tr -d / > queue)
      if [ "$REVIEW_SCENE" = stavby ]; then echo "*gui" >> "$MOD/run-review/podniky/queue"; rm -rf "$MOD/run-review/resourcepacks/podnik"; fi; } ;; esac
  timeout "${REVIEW_TIMEOUT:-2400}" xvfb-run -a -s "-screen 0 ${REVIEW_SCREEN:-1280x720}x24" \
    ./gradlew ":$MOD:runReviewCapture" --no-parallel --max-workers=2 --console=plain
  test -s "$OUT/captures.json"
  python3 -I -c "import json,sys;d=json.load(open(sys.argv[1]));print(sys.argv[2],len(d['shots']),'snímok, chyby:',d['errors']);sys.exit(1 if d['errors'] else 0)" "$OUT/captures.json" "$L"
  mv "$OUT" "$OUT.tmp/$L"
done
mv "$OUT.tmp" "$OUT"

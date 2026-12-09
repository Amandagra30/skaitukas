# Skaitukas

Lietuviškas skaitymo žaidimas vaikams (7 m.) Android telefonams.

- 9 lygiai: raidės, pirmasis garsas, Š/Ž/Č/Ė, skiemenys, žodžiai iš skiemenų, žodis ir paveikslėlis, raidžių dėlionė, sakiniai, trūkstamas žodis.
- Kryžiažodis su paveikslėliais, taškai, žvaigždutės, lipdukai, dienų serija.
- Balsas: mamos įrašai (įrašomi pačioje programėlėje) arba Liepa „Vladas“.

## Kaip sudėta

| Vieta | Kas ten |
|---|---|
| `web/` | Žaidimo puslapis (ta pati versija, kuri veikia claude.ai nuorodoje) ir Vlado balso įrašai. |
| `app/src/main/assets/www/` | Programėlės puslapis, padarytas iš `web/` su `tools/make_www.py`. |
| `app/src/main/java/lt/skaitukas/Main.java` | Android programėlė: WebView, mikrofonas, failų išsaugojimas, atnaujinimai. |
| `.github/workflows/build.yml` | GitHub pats surenka `Skaitukas.apk` ir įdeda jį į „Releases → latest“. |

## Atnaujinimai per Wi-Fi

Programėlė, prisijungusi prie Wi-Fi, patikrina
`app/src/main/assets/www/version.txt` šioje saugykloje. Jei numeris didesnis, parsisiunčia
naujus failus (sąrašas `files.txt`), o nauja versija įsijungia kitą kartą atidarius programėlę.
Tam saugykla turi būti **vieša** (Settings → General → Danger Zone → Change visibility),
nes privačios saugyklos failų telefonas parsisiųsti negali.

Pakeitus žaidimą:

```bash
python3 tools/make_www.py   # atnaujina www/ ir padidina version.txt
git add -A && git commit -m "..." && git push
```

## Android Studio

Atidarykite šį aplanką Android Studio (File → Open). Projektas neturi papildomų bibliotekų.
Programėlė pasirašoma `app/skaitukas.keystore` raktu (slaptažodis `skaitukas`), todėl kiekviena
nauja APK versija įsidiegia ant senos, o pažanga ir įrašai neprarandami.

## Balsas

Vlado balsas sugeneruotas LIEPA sintezatoriumi
([laba-diena-tts](https://github.com/aleksas/laba-diena-tts), LIEPA licencija).

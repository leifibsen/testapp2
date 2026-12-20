# AGENTS.md – regler for udvikling, byg, test og udgivelse

> **Sådan bruges skabelonen:** Kopier filen til et nyt projekts repo, udfyld felterne i kantede parenteser, og tilpas reglerne til projektet. Slet denne vejledning, når projektet er tilpasset.

Gælder for hele repoet `[owner/repo]`. Alle ændringer – af mennesker og af AI-agenten (Vibe Code) – følger reglerne her. Reglerne opdateres, når der læres noget nyt; denne fil er projektets fælles hukommelse.

## 1. Projektet

- `[Kort beskrivelse af, hvad appen gør – formål og hovedfunktioner.]`
- `[Teknologistak: fx statisk web + native app; backend: ingen/planlagt.]`
- `[Vigtige arkitektoniske valg, fx to synkroniserede implementeringer af samme logik.]`

## 2. Struktur

| Sti | Indhold | Rolle |
|---|---|---|
| `[sti]` | `[indhold]` | `[ browser/app/CI ]` |
| `AGENTS.md` | Dette regelsæt | Projektets hukommelse |

`[Eventuelle låste værdier, fx applicationId/package-navn – ændres de, kan appen ikke installeres som opdatering.]`

Kilde og byg-output holdes adskilt – byg-artefakter committes aldrig.

## 3. Konventioner

- Brugertekster og fejlbeskeder: `[sprog, fx dansk]`. Kodekommentarer og interne navne: `[sprog]`.
- Design-tokens (farver, typografi, afstande) defineres ét sted (fx CSS `:root`-variabler) og genbruges overalt – ingen hardkodede værdier. Kontrast skal være høj nok til dårligt lys: mørk tekst på lys baggrund, tydelige kantfarver på aktive elementer.
- Layout: `[layout-princip, fx telefonformat som reference-layout]`.
- En afvist forretningsregel vises som **besked**, ikke som fejl. Fejl vises altid med forståelig brugertekst – aldrig rå tekniske stakke.

## 4. Datalag – invariant

- UI'et kender **kun funktionerne i datalaget** og de objekter, de returnerer. Ingen side kalder backend direkte, kender tabel-/kolonnenavne eller bygger REST-URLs.
- Alle fejl kastes som en samlet fejltype med brugertekst på projectsproget.
- Skiftes backend (fx til en anden udbyder), skrives kun datalaget om – UI'erne er urørte.

## 5. Versionsregel

- Format: **`v<yymmdd><x>`** (kan tilpasses) – `x` = løbende bogstav (a, b, c, …) inden for samme dag.
- **Én fælles version i alle dele samtidig** (web, mobil, datalag) – inkl. cache-busterne (`?v=`) i `<script>`-tags, som ellers let slæber efter med gamle numre.
- Bump-PR merges **før** tagget. Tag `v<version>` push → CI bygger artefakt + release.
- Build-nummer afledes deterministisk af tagget og går **aldrig** baglæns.

## 6. Secrets

- Nøgler står **aldrig** i koden: koden bruger placeholders; værdierne bor udelukkende i repo-secrets.
- CI injicerer dem ved build og **fejler med det samme**, hvis et secret mangler eller er tomt.
- Ingen service-/private-nøgler i repoet – nogensinde. Sikkerheden ligger i backend'ens adgangsregler (fx RLS).

## 7. Afhængigheder

- Tilføj kun nye afhængigheder, når det er nødvendigt – preferér eksisterende packages i projektet.
- En ny afhængighed begrundes altid i PR-beskrivelsen: hvad den løser, og hvorfor de eksisterende ikke rækker.
- Ingen hemmeligheder eller nøgler i afhængigheds- eller build-konfiguration.

## 8. Byg, deploy og udgivelse

- Deploy **kun** via det definerede CI-workflow ved merge til `main`.
- **Base-stien i builds skal matche hosting-stien** (fx `--base-href /<repo>/app/`). En forkert base-sti får klienten til at hente kode fra et helt andet site – svært at finde; værdien nævnes eksplicit her og ændres kun bevidst.
- Artefakter (fx APK) bygges **kun** af CI – automatisk ved merge til `main` og ved tag `v<version>`, hvor artefaktet lægges på **release**. Ingen nøgler eller artefakter i git.
- Udgivelse af en ny version: opret tag `v<version>` **fra brugerens egen konto** – agent-tokens kan ikke nødvendigvis dispatche workflows eller oprette releases.
- Efter hver deploy verificeres det **deployede output** live (version, stier, indhold) – outputtet er det eneste bevis.

## 9. Test og verificering

- Inden merge: de snævreste relevante tjek først (smoke-test af ændret side, lint, build), derefter bredere.
- Efter deploy: live-tjek af den deployede version og de ændrede funktioner.

## 10. Git-arbejdsgang

- **Aldrig direkte push til `main`** – alt via task-branch (`vibe/<opgave>-<suffix>`) → PR → godkendelse → merge → automatisk deploy.
- Kun de filer, opgaven ændrer, committes – ingen `git add -A`, ingen unrelated ændringer.
- Force-push kun på egne PR-branches med `--force-with-lease`.

## 11. Commit-beskedstil

- Én logisk ændring pr. commit – små, fokuserede commits.
- Imperativ stil på projectsproget, fx `Profil: tilføj avatar-upload`.
- Versionsbump nævnes i commit-beskeden, når det hører til opgaven.

## 12. PR-tjekliste

En PR er klar til gennemgang, når:

- Beskrivelsen har **Summary** (hvad og hvorfor) og **Verification** (de præcise kommandoer/tests, der er kørt).
- Tilknyttede issues lukkes med `Closes #<nummer>`.
- Kun opgavens filer er med – unrelated ændringer er fjernet.
- PR'en står som **draft**, indtil den er klar til gennemgang.

## 13. Lærdom / faldgruber

- `[Nye faldgruber skrives her med rodårsag og den regel, der forhindrer gentagelse.]`

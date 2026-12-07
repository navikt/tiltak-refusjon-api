# Vedlegg til refusjon

Opprettet: 2026-12-04. Sist oppdatert: 2026-12-07.

Status: revidert plan (fase 2). Tidligere plan for delleveranse 1–8 er gjennomgått og godkjent med kontrollpunkter. Revisjonen fjerner egen opplastingstoggle og foreslår en størrelsesmargin i backend; disse endringene avventer gjennomgang. Delleveranse 9–11 er skissert og må detaljeres og gjennomgås før produksjonssetting. Ingen applikasjonskode er implementert eller runtime-kontroller utført som del av planarbeidet.

## Formål og avgrensning

Arbeidsgiver skal kunne knytte PDF-vedlegg til en refusjon før innsending. Vedleggene er ment for kvitteringer for innkjøp, men vi må behandle både innhold og filnavn som potensielt sensitive personopplysninger.

Denne leveransen omfatter backend med opplasting, listing og sletting, samt opprettelse av en varig arkiveringsoppgave ved innsending. Filinnhold lagres i eksisterende PostgreSQL-database etter godkjent virusskann. Ingen nedlasting eller forhåndsvisning tilbys nå, verken før eller etter innsending. Eksisterende generering av refusjons-PDF skal gjenbrukes i den senere arkiveringsflyten.

Førsteversjonen oppretter oppgaver med referanser til refusjon og vedlegg, men behandler dem ikke. Ingen PDF eller kopi av PDF-grunnlaget lagres ved refusjonsinnsending. En senere scheduled jobb skal generere refusjons-PDF når oppgaven behandles og sende PDF-en og vedleggene samlet til Dokarkiv. Jobben skal være på plass før full produksjonssetting. Frontend og støtte for bilder er ikke med i førsteversjonen.

### Etterkontroll og separate oppgaver

Saksbehandlers kontroll av dokumentasjonen er etterkontroll, ikke et vilkår for innsending eller utbetaling. Krav om vedlegg, PDF-signatur og virusskann kontrollerer at dokumentasjon er levert og kan lagres, ikke at kvitteringene er ekte eller utgiftene berettigede. Arbeidsgiver kan derfor i teorien sende uriktig dokumentasjon og få utbetalt penger før kontrollen utføres.

To forskjellige oppgaver må holdes adskilt:

- `arkiveringsoppgave` i denne applikasjonens database er en teknisk oppgave for bakgrunnsjobben som sender dokumentene til Dokarkiv.
- Den senere Dokarkiv-integrasjonen gjør det også mulig å opprette en sak/oppgave i et eksternt system som fungerer som saksbehandlernes oppgaveliste. Saksbehandler behandler denne i eget tempo. Kontrakten og tilpasningen for opprettelse av denne oppgaven avklares i Dokarkiv-leveransen, ikke i førsteversjonen.

Beløpsgrenser for inkluderingstilskudd, inkludert øvre maksgrense og forhåndsgodkjente grenser for utgifter, er en separat oppgave som skal begrense den økonomiske eksponeringen. Den er uavhengig av arbeidet med filopplasting og inngår ikke som en ny delleveranse her. Denne planen endrer ingen beløpsgrenser, og implementerer heller ikke selve etterkontrollen eller håndteringen av feilutbetalinger.

## Avklarte krav

| Tema | Krav |
| --- | --- |
| Opplasting og sletting | Bare arbeidsgiver, før innsending |
| Synkron opplasting | Kallet venter på filvalidering, virusskann og lagring før det svarer |
| Lesing | Arbeidsgiver og saksbehandler kan se vedleggslisten før og etter innsending, med eksisterende refusjonstilgang |
| Låsing | Innsending låser vedleggene permanent, uavhengig av senere status |
| Filtype | Bare PDF, kontrollert med «magic number»-sjekk |
| Filstørrelse i frontend | Planlagt brukergrense på 10 MB per fil (10 000 000 byte) |
| Filstørrelse i backend | Høyere teknisk grense med liten margin; foreslått 10 MiB (10 485 760 byte) |
| Antall | Ingen grense på antall vedlegg per refusjon nå |
| Krav ved innsending | Vedleggstiltakstyper må ha minst ett godkjent og lagret vedlegg |
| Tiltakstyper | Felles predikat på `Tiltakstype`; først `INKLUDERINGSTILSKUDD` |
| Arkiveringsoppgave | Én varig oppgave per innsendt refusjon av en vedleggstiltakstype |
| Saksbehandleroppgave | Senere Dokarkiv-integrasjon oppretter sak/oppgave i ekstern oppgaveliste for etterkontroll; detaljer avklares i den leveransen |
| Arkiv-PDF | Genereres én gang når arkiveringsoppgaven behandles, fra refusjonens innsendte grunnlag og uten utbetalingstidspunkt |
| Senere utbetaling | Utbetalingstidspunkt skal ikke oppdatere arkiv-PDF-en eller Dokarkiv |
| Skanning | Virus, skannefeil og timeout avviser filen uten lagring |
| Nytt forsøk | Brukeren må laste opp filen på nytt ved feil |
| Målinger | Feilede opplastinger og samlet lagret filvolum |
| Fremtidig lagring | Dokarkiv; senere kan lokal kopi fjernes og metadata beholdes |

Saksbehandler kan se refusjonen på alle tidspunkt og får vedleggslisten før og etter innsending. Dette innebærer ikke et krav om forhåndskontroll. Eventuelle personvernhensyn som bør begrense innsyn i vedlegg før innsending noteres som en senere avklaring på tvers av refusjonsløsningen, ikke bare for vedlegg eller inkluderingstilskudd. Ingen slik ny begrensning implementeres i denne planen. Filinnhold kan fortsatt ikke lastes ned.

Frontend viser og håndhever en grense på 10 MB (10 000 000 byte). Backend tillater en liten margin over denne grensen, foreslått 10 MiB (10 485 760 byte), for å tåle små avvik ved grensehåndtering. De eksakte bytegrensene dokumenteres og testes hver for seg. Frontend er ikke en sikkerhetsgrense: direkte API-kall kan bruke hele backendgrensen, og backend må tåle dette.

Margin for selve filen er ikke det samme som multipart-overhead. HTTP-kroppen inneholder også felthoder og skilletegn; forespørselsgrensen må derfor være høyere enn backendens filgrense. Samme rå fil har samme byteantall i begge ender. Marginen er en valgt toleranse, ikke en nødvendig følge av multipart-formatet.

## Delleveranser i små batcher

Hver delleveranse skal ha avgrenset kodeendring og tester som beviser resultatet. Tester og relevante metrikker følger hver batch, ikke en egen avsluttende testleveranse. Nummereringen viser foreslått rekkefølge, ikke separate produksjonsreleaser.

| # | Delleveranse | Ferdig når | Avhengighet |
| --- | --- | --- | --- |
| 1 | Synkron opplasting uten lagring: tilgang, tiltakstypepredikat, eksplisitte størrelsesgrenser, filnavn, PDF-signatur og antivirus, deretter dummy-id | Rene filer godtas; ugyldige, infiserte og feilskannede filer avvises. Tiltakstyper uten vedleggsstøtte avvises før skanning. Begrenset skannekapasitet og metrikker for svartid og filstørrelse er på plass. Ingen varig lagring eller endring av `sistEndret` | Eksisterende antivirusklient |
| 2 | Vedleggstabeller og databasemapping | Migrasjon og PostgreSQL round-trip beviser bytes, metadata og fremmednøkler | Ingen avhengighet til opplastingskallet; kan gjøres parallelt med 1 |
| 3 | Koble opplastingen til faktisk lagring | Dummy-id erstattes med virkelig id. Bare godkjente filer lagres, atomisk med metadata og oppdatering av `sistEndret` før respons | 1 og 2 |
| 4 | Liste vedlegg for arbeidsgiver og saksbehandler | Paginert metadatarespons med riktig refusjonstilgang og manuell auditlogging fra controllerne, også ved tom liste, uten filinnhold | 2 og 3 |
| 5 | Slette vedlegg som arbeidsgiver | Metadata og innhold slettes atomisk før innsending; oppslag avgrenses til riktig refusjon | 2 og 3 |
| 6 | Permanent lås og håndtering av samtidige endringer | Ingen opplasting eller sletting kan lagres etter innsending, også ved samtidige kall | 3 og 5, samt eksisterende innsendingsveier |
| 7 | Krav om minst ett vedlegg for vedleggstiltakstyper | Inkluderingstilskudd uten godkjent og lagret vedlegg avvises, også ved null-/minusbeløp. Øvrige tiltakstyper er uendret | 3 og 6 |
| 8 | Arkiveringsoppgavetabeller og atomisk opprettelse ved innsending | Én komplett `KLAR`-oppgave med refusjons- og vedleggsreferanser. Oppgavefeil ruller tilbake innsending. Ingen behandling eller PDF-generering | 6 og 7 |
| 9 | Generere og bevare arkiv-PDF ved oppgavebehandling | Eksisterende PDF-funksjonalitet gir riktig innhold uten utbetalingsdato. PDF lagres varig og gjenbrukes ved nye forsøk. Byggesteinen testes uten aktiv scheduled jobb | 8 og verifisert PDF-støtte; utregning for inkluderingstilskudd håndteres i en egen oppgave |
| 10 | Dokarkiv-integrasjon, samlet dokumentpakke og opprettelse av ekstern sak/oppgave | Arkiv-PDF og vedlegg kan overføres samlet med korrekt metadata og kvittering. Tilpasningen for ekstern etterkontrolloppgave er avklart og testet. Integrasjonen testes isolert uten aktiv scheduled jobb | 8 og 9, samt avklart Dokarkiv-kontrakt, auth og oppgaveopprettelse |
| 11 | Scheduled behandlingsjobb | Oppgaver behandles med varig status, kontrollerte nye forsøk og duplikatbeskyttelse. Metrikker viser fremdrift og feil. Tidligere opprettede oppgaver kan behandles | 8–10 |

Delleveranse 1 er en utviklings- og testversjon, ikke en ferdig lagringskontrakt. Den svarer først etter fullført validering og skann, med 200, dummy-id og en tydelig markering av at filen ikke er lagret (foreslått `lagret: false`). Ingen `Location` til en opprettet ressurs returneres. Dummy-id skal ikke telle som vedlegg ved innsending. Delleveranse 3 erstatter denne midlertidige responsen med den ordinære 201-responsen nedenfor. Dummyflyten skal ikke være tilgjengelig i ordinær produksjonsbruk.

Ingen egen feature toggle for filopplasting innføres. Etter oppslag og tilgangskontroll kontrollerer backend `refusjon.tiltakstype().harVedlegg()` på den lagrede refusjonen. Først `INKLUDERINGSTILSKUDD` støttes. Andre tiltakstyper avvises før filbytes sendes til antivirus, uten lagring eller endring av `sistEndret`. Tiltakstypen skal ikke tas fra klientens opplastingsdata. Dette erstatter ikke tilgangskontroll eller permanente låseregler.

Teamet opplyser at eksisterende toggler tidligere i verdikjeden hindrer opprettelse av inkluderingstilskuddsrefusjoner i prod. Sammen med backendens tiltakstypekontroll er dette sperren under utvikling: uten en eksisterende refusjon av støttet type kan opplastingskallet ikke skanne eller lagre vedlegg. Aktivering koordineres med eierne av upstream-togglene før ordinær bruk. Predikatet er ikke en uavhengig av/på-bryter hvis refusjoner av støttet type senere finnes. Nye vedleggstiltakstyper krever tilsvarende vurdering av aktivering.

Opplasting og sletting kontrollerer endringsadgang fra starten. Delleveranse 6 kompletterer dette med atomisk håndtering mot innsending; tidligere batcher skal ikke fremstilles som sikre mot samtidige innsendingskall. Delleveransene 1–8 kan testes i dev, men vanlig bruk av vedleggsflyten må vente til nødvendig låsing, vedleggskrav og oppgaveopprettelse er på plass. Full produksjonssetting krever også 9–11 og en fungerende frontend.

Senere, valgfri leveranse er å fjerne lokale vedleggsbytes og arkiv-PDF etter bekreftet arkivering, og beholde nødvendige metadata og journalpostreferanser. Ingen egen leveranse for snapshot av PDF-grunnlag ved innsending inngår.

## Eksisterende kode som gjenbrukes

Stiene nedenfor er relative til `src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/`, med mindre annet er angitt.

- `antivirus/AntivirusClient.kt` tilbyr `skann(ByteArray)`. Bare resultatet `OK` tillater lagring. Klienten har 3 sekunders connect timeout og 30 sekunders read timeout, og teller resultater i `refusjon.antivirus`.
- `autorisering/InnloggetArbeidsgiver.kt` og `autorisering/InnloggetSaksbehandler.kt` kontrollerer tilgang gjennom `finnRefusjon`. Arbeidsgivers kontroll omfatter også diskresjonskode 6/7.
- `refusjon/Refusjon.kt` har `godkjentAvArbeidsgiver`, `sistEndret` og statusregler. Både vanlig godkjenning og godkjenning av nullbeløp setter godkjenningstidspunktet.
- `refusjon/Tiltakstype.kt` har `INKLUDERINGSTILSKUDD` og eksisterende predikater for tiltaksegenskaper. Inkluderingstilskudd sendes ikke automatisk i dagens kode.
- `refusjon/RefusjonService.kt` har separate veier for vanlig godkjenning, nullbeløp og automatisk innsending. Transaksjonsgrensen ligger på controlleren for manuell innsending og på service-metoden for automatisk innsending.
- `dokgen/RefusjonTilPDFMapper.kt` mapper gjeldende refusjon til `RefusjonTilPDF`, inkludert godkjenningsdato og eventuell utbetalingsdato. `dokgen/PdfgenService.kt` kaller PDF-generatoren med disse dataene, men lagrer ikke PDF-en.
- `refusjon/StatusJobb.kt` og `ShedLockConfiguration.kt` viser eksisterende mønster for scheduled jobber med databaselås. Repoet har ingen arkiveringsoppgavetabell eller Dokarkiv-klient nå.
- `refusjon/ArbeidsgiverRefusjonController.kt` bruker TokenX, `If-Unmodified-Since` og transaksjoner for endringer.
- `ExceptionHåndtering.kt` bruker HTTP-status og `feilkode`-header. Vi beholder denne kontrakten i stedet for å innføre en parallell feilmodell.
- `audit/AuditLoggingAspect.kt` utleder auditinformasjon fra returverdier som er `AuditerbarEntitet`. En vanlig liste med vedleggs-DTO-er blir ikke automatisk auditlogget riktig.
- `src/main/resources/application.yml` har HikariCP-pool på 4 forbindelser og `open-in-view: false`.
- `.nais/nais.yml` har PostgreSQL 16, tilgang fra begge frontender og utgående tilgang til ClamAV.

## API og tilgang

Vi bruker separate kontrollere under de eksisterende rolleprefiksene. Alle operasjoner kontrollerer tilgang til refusjonen før vedleggsdata hentes eller endres. Saksbehandler får ingen skriveoperasjoner.

| Metode | Endpoint | Resultat |
| --- | --- | --- |
| POST | `/api/arbeidsgiver/refusjon/{refusjonId}/vedlegg` | Multipart med én del kalt `fil`; 201 med metadata og `Location` til vedleggslisten |
| GET | `/api/arbeidsgiver/refusjon/{refusjonId}/vedlegg` | 200 med paginert liste over metadata |
| DELETE | `/api/arbeidsgiver/refusjon/{refusjonId}/vedlegg/{vedleggId}` | 204 etter sletting |
| GET | `/api/saksbehandler/refusjon/{refusjonId}/vedlegg` | 200 med paginert liste over metadata |

Metadata består av `id`, `filnavn`, `innholdstype`, `storrelseBytes` og `opprettetTidspunkt`. Filbytes og journalpost-id inngår ikke i den første API-kontrakten. Journalpost-id finnes først når arkivering er implementert.

Listene bruker `page` og `size`, med foreslått standard på 20 og maksimum 100. Sortering på opprettelsestidspunkt og id gir stabil rekkefølge. Paginering begrenser svarstørrelsen, ikke antall vedlegg som kan lagres.

Opplasting og sletting følger eksisterende `If-Unmodified-Since`-kontrakt. Refusjonens `sistEndret` oppdateres i samme transaksjon med eksisterende mekanisme. Klienten må hente oppdatert refusjon før neste endring eller innsending. Ingen vedleggsfelter legges til eksisterende refusjonsrespons eller Kafka-meldinger.

Ved sletting må oppslaget avgrenses på både vedleggs-id og refusjons-id. Et vedlegg som tilhører en annen refusjon skal gi 404 etter at tilgangen til angitt refusjon er kontrollert.

### Feilsvar

- Manglende eller ugyldig token gir 401. Manglende refusjonstilgang gir 403 etter eksisterende regler.
- Ugyldig fil, feil PDF-signatur og virus gir 400 med en egen, stabil `feilkode`.
- Låste vedlegg bruker 400 med `feilkode`, i tråd med eksisterende statusfeil.
- Opplasting til en tiltakstype uten vedleggsstøtte gir 400 med en egen `feilkode`, uten antiviruskall eller lagring.
- Innsending av en vedleggstiltakstype uten godkjent og lagret vedlegg gir 400 med en egen `feilkode` for manglende vedlegg. Innsendingen skal ikke gjennomføres.
- For stor fil eller forespørsel gir 413. Multipart-feilen må oversettes uten at filnavn eller innhold eksponeres.
- Skanner utilgjengelig, timeout eller ugyldig skannerespons gir 503 med en stabil `feilkode`. Brukeren må laste opp igjen; backend forsøker ikke automatisk på nytt.
- Konflikt med `sistEndret` følger dagens feilkontrakt. Uventet lagringsfeil gir 500 uten interne detaljer.

Navn på nye feilkoder fastsettes ved implementering. Feilmeldingene skal ikke inneholde skannerens rå svar, filnavn eller filinnhold.

## Opplastingsflyt

Opplastingsendepunktet er synkront. Det returnerer ikke en foreløpig kvittering mens skanning eller lagring fortsetter i bakgrunnen. Ved vellykket opplasting er filen lagret og `sistEndret` oppdatert før responsen sendes. Ved avvisning er ingen vedlegg lagret og `sistEndret` ikke oppdatert av opplastingen.

1. Multipart-mottaket håndhever størrelsesgrensen. Controlleren henter innlogget arbeidsgiver og kontrollerer refusjonstilgang, at tiltakstypen støtter vedlegg og foreløpig endringsadgang.
2. Backend krever nøyaktig én ikke-tom fil. Den kontrollerer faktisk byteantall, filnavn og PDF-signatur. Filendelse og klientens MIME-type er ikke tilstrekkelig bevis for filtypen.
3. De samme filbytes som senere skal lagres sendes til `AntivirusClient.skann`. Ingen metadata eller filinnhold lagres i databasen før resultatet er `OK`.
4. Etter skanning åpnes en kort skrivetransaksjon. Backend låser refusjonsraden og leser gjeldende tilstand på nytt. Tilgang, permanent lås og `sistEndret` kontrolleres før lagring.
5. Metadata og filinnhold lagres atomisk. Refusjonens `sistEndret` oppdateres i samme transaksjon.
6. Etter commit returneres metadata. Midlertidige multipart-filer ryddes av rammeverket også ved avvisning og feil.

ClamAV skal ikke kalles mens en skrivetransaksjon eller radlås holdes. Det reduserer tiden databasen er låst, men krever en ny kontroll etter skanning fordi refusjonen kan være sendt inn mens skanningen pågår.

### PDF- og filnavnkontroll

Første versjon krever PDF-signaturen `%PDF-` i starten av filen. Dette er formatgjenkjenning, ikke en full validering av PDF-strukturen eller garanti mot aktivt innhold. Virusskann er et separat kontrolltrinn. Ingen ny PDF-parseravhengighet innføres i denne leveransen.

Filnavnet brukes bare som metadata, aldri som lagringssti. Valider lengde og avvis kontrolltegn og stiseparatorer. Foreslått maksimum er 255 tegn. Tomt navn avvises. Lagret innholdstype settes av serveren til `application/pdf`.

## Permanent lås og samtidige operasjoner

Planlagt endringsregel er `godkjentAvArbeidsgiver == null` og en oppdatert status i `FOR_TIDLIG` eller `KLAR_FOR_INNSENDING`. Testene skal dekke begge før-innsendingsstatusene. En refusjon som er utgått eller annullert er ikke redigerbar selv om godkjenningstidspunktet mangler.

Godkjenningstidspunktet gir en historisk sperre. Bare å teste `status != SENDT_KRAV` er feil: nullbeløp, minusbeløp, utbetaling og korreksjon kan ha andre statuser etter innsending. Testene må bevise at godkjenningstidspunktet aldri nullstilles i støttede flyter. Hvis det ikke holder, må planen tilbake til fase 2 og få en egen varig låsmarkør.

Synkrone kall hindrer ikke at en annen fane eller bruker sender inn refusjonen mens opplastingskallet venter på virusskann. Opplasting, sletting og alle relevante innsendingsveier må derfor ordnes atomisk på samme refusjonsrad. Planen foreslår en kort pessimistisk skrivelås, med fersk tilstand lest etter at låsen er tatt. En lås bare i vedleggsoperasjonene er ikke tilstrekkelig dersom innsending fortsetter med et tidligere innlest JPA-objekt. Dette handler om rekkefølgen på samtidige databaseendringer, ikke JSON-serialisering eller asynkron opplasting.

Vanlig godkjenning, godkjenning av nullbeløp og automatiske innsendingsveier er kartlagt som separate flyter. Den nye vedleggskontrollen og oppgaveopprettelsen må dekke alle relevante innsendingsveier, også null- og minusbeløp. Tiltakstyper uten vedleggsstøtte skal beholde dagens oppførsel. Ikke endre beregning eller utbetalingsregler utover det nye kravet om vedlegg. Eksisterende `sistEndret`-kontroll beholdes, men erstatter ikke atomisk håndtering av samtidige endringer.

Invarianten er at enten blir vedleggsendringen committed før innsending, eller så avvises den. En opplasting som skannes når innsending skjer, kan derfor bli avvist selv om skanningen er vellykket.

## Innsending og arkiveringsoppgave

### Felles regel for vedleggstiltakstyper

Legg et predikat, foreslått `Tiltakstype.harVedlegg()`, på tiltakstypeklassen. Det returnerer først `true` for `INKLUDERINGSTILSKUDD` og `false` for øvrige typer. Predikatet styrer støtte for opplasting, kravet om vedlegg og opprettelse av arkiveringsoppgave. Det skal ikke utledes fra om refusjonen tilfeldigvis har vedleggsrader.

For disse tiltakstypene er minst ett godkjent og lagret vedlegg et krav fra førsteversjonen. En fil som skannes, er avvist eller mangler innhold teller ikke. Regelen gjelder også null- og minusbeløpsinnsending. Hvis flere tiltakstyper senere får vedleggsstøtte, skal de omfattes av samme regel, også ved eventuell automatisk innsending.

### Atomisk opprettelse

Innsendingen skal gjøre følgende i samme databasetransaksjon:

1. Låse og lese gjeldende refusjon, og kontrollere eksisterende tilgang, `sistEndret` og innsendingsvilkår.
2. For vedleggstiltakstyper kontrollere at minst ett godkjent vedlegg med innhold finnes. Kontrollen må bruke lagrede data, ikke en vedleggsliste fra klienten.
3. Gjennomføre eksisterende godkjenning, slik at innsendingstidspunkt og endelig godkjenningsstatus er satt.
4. For vedleggstiltakstyper knytte refusjonen og alle gjeldende vedlegg til én arkiveringsoppgave i status `KLAR`.
5. Lagre refusjon, oppgave og vedleggsreferanser atomisk. Ikke generer PDF eller lagre en kopi av PDF-grunnlaget i denne transaksjonen.

Hvis oppgaven eller vedleggsreferansene ikke kan lagres, skal også innsendingen rulles tilbake. Oppgaven må ikke opprettes i en lytter som først kjører etter commit. Eksisterende betalingshendelser og Kafka-kontrakter endres ikke av denne planen.

Oppgaven har en unik kobling til refusjonen. Nye forsøk på samme innsending skal ikke opprette flere oppgaver eller endre dokumentreferansene. Det kreves ikke et nytt API eller en adminfunksjon for oppgavene i førsteversjonen.

### Arkiv-PDF ved behandling av oppgaven

Arkiv-PDF-en genereres fra refusjonen når arkiveringsoppgaven behandles. Den ene vellykkede genereringen blir dokumentet som skal arkiveres. Vi lagrer ikke et separat snapshot av PDF-data ved refusjonsinnsending, og trenger ingen egen delleveranse for dette.

Forutsetningen er at det relevante refusjonsgrunnlaget ikke endres etter innsending. Utbetalingsdatoen skal utelates fra arkiv-PDF-en, også om utbetaling allerede har skjedd når oppgaven behandles. Ikke nullstill eller endre selve refusjonen for å oppnå dette; tilpass dataene som sendes til PDF-generatoren for arkivering. Senere utbetaling utløser ingen oppdatering av Dokarkiv.

Gjenbruk `RefusjonTilPDFMapper` og PDF-klienten. Tester må bevise at senere statusendringer ikke endrer relevant dokumentinnhold eller hindrer generering. Mapperen bruker status i nullbeløpsgrenen og krever kontonummer med `!!`, mens eget nullbeløpsendepunkt har færre vilkår. Disse tilfellene må støttes uten utilsiktede nye innsendingskrav. Verifiser også at PDF-malen viser inkluderingstilskudd riktig.

Utregning for inkluderingstilskudd er en egen oppgave, ikke en ny delleveranse i denne vedleggsplanen. Dagens `Utregning.from` returnerer `null` for tiltakstypen. Avklar resultatet av den separate oppgaven og samspillet med PDF-malen før arkiv-PDF-en godkjennes; funnet betyr ikke at opplasting eller oppgaveopprettelse må vente på utregningen.

Før Dokarkiv-kallet skal den vellykket genererte PDF-en lagres varig, knyttet til oppgaven, slik at nye arkiveringsforsøk bruker samme bytes og ikke genererer et endret dokument. Denne lagringen kommer med PDF-delleveransen, ikke med første oppgavetabell. PDF-feil før et dokument er lagret kan føre til nytt genereringsforsøk; en lagret PDF skal ikke erstattes ved senere forsøk.

Dette unngår en ekstra kopi av PDF-grunnlaget ved innsending og holder PDF-generatoren utenfor innsendingskallet. Avveiningen er at vi er avhengige av stabilt refusjonsgrunnlag frem til første PDF-generering. Testene skal dokumentere denne forutsetningen.

## Filopplasting og lagring i PostgreSQL

### Hvorfor vi beholder mellomlagring

Teamet opplyser at Dokarkiv støtter umiddelbar opplasting av vedlegg. Direkte opplasting kunne fjernet behovet for lokal mellomlagring, men det er foreløpig ikke avklart om vi kan bestille sletting av slike vedlegg.

Arbeidsgiver skal kunne slette vedlegg før innsending, og en refusjon blir ikke nødvendigvis sendt inn. Direkte opplasting gir derfor risiko for at vedlegg blir liggende i Dokarkiv uten noen gang å bli tilknyttet et dokument. Vi har foreløpig ingen avklart mulighet for å slette dem der.

Vi beholder derfor mellomlagring i PostgreSQL. Før innsending kan vedlegg slettes lokalt. Overføring til Dokarkiv skjer først når arkiveringsoppgaven behandles etter innsending, sammen med refusjons-PDF-en. Dette gir oss kontroll over vedlegg i utkast, men vi beholder kostnaden ved lokal lagring. Dokarkivs slettemuligheter er ikke verifisert som del av planarbeidet.

### Mottak og binærlagring

En multipart-forespørsel sender filbytes og filnavn som separate deler av HTTP-kroppen. Spring gjør filen tilgjengelig som `MultipartFile`. Dette er mottaksformatet; det sier ikke hvordan filen lagres i databasen.

Vi lagrer rå bytes i PostgreSQL-typen `bytea`. Filen skal ikke base64-kodes: base64 øker datamengden og trengs ikke i databasen. En Kotlin `ByteArray` kan mappes til `bytea` med Hibernate. Unngå `@Lob` her, siden PostgreSQL-mappingen i stedet kan bruke large objects (OID). Mappingen må verifiseres mot PostgreSQL, ikke bare H2.

### Foreslått datamodell

| Tabell | Felter og begrensninger |
| --- | --- |
| `vedlegg` | `id` som ULID/primærnøkkel, `refusjon_id` som obligatorisk fremmednøkkel, `filnavn`, `innholdstype`, `storrelse_bytes`, `opprettet_tidspunkt` |
| `vedlegg_innhold` | `vedlegg_id` som primærnøkkel og fremmednøkkel til `vedlegg`, `innhold` som obligatorisk `bytea` |
| `arkiveringsoppgave` | `id` som ULID/primærnøkkel, obligatorisk og unik `refusjon_id`, status `KLAR`, `opprettet_tidspunkt`, `innsendt_tidspunkt` |
| `arkiveringsoppgave_vedlegg` | Fremmednøkler til oppgave og vedlegg, med paret som primærnøkkel og lagret dokumentrekkefølge |

Separate tabeller hindrer at metadataoppslag utilsiktet leser megabyte med filinnhold. De gjør det også mulig å fjerne innholdsraden senere uten å miste metadata. Ulempen er en ekstra tabell og en transaksjon som må skrive begge radene.

- Bruk egne metadataoppslag og DTO-er. Ikke knytt vedleggsentiteter til `Refusjon` på en måte som påvirker automatisk JSON-serialisering.
- Metadataindeks på `(refusjon_id, opprettet_tidspunkt, id)` støtter listing. Innholdstabellens primærnøkkel støtter direkte oppslag.
- Størrelsen beregnes fra faktiske bytes. Begrens størrelse fra 1 byte til backendens filgrense (foreslått 10 485 760 byte) i metadata, og test samsvar med innholdet. Databasen skal ikke håndheve frontendens lavere grense.
- Sletting før innsending fjerner både metadata og innhold atomisk. Fremmednøkkelen til refusjon hindrer foreldreløse vedlegg; ikke legg til automatisk sletting av refusjoner.
- Arkiveringsoppgaven inneholder referanser til alle vedleggene ved innsending, ikke nye kopier av filbytes. Fremmednøkler hindrer sletting av vedleggsmetadata som inngår i en oppgave. Senere fjerning av filinnhold krever bekreftet arkivering.
- Førsteversjonens oppgaver forblir `KLAR`. De har refusjons- og vedleggsreferanser, men ingen jobb henter eller behandler dem ennå. Lagret arkiv-PDF kommer i en senere migrasjon. Retry-felter, journalpost-id og behandlingsstatuser kommer med den senere jobben.
- `ByteArray` og sensitive metadata skal ikke inngå i genererte `toString`-meldinger eller i loggede entiteter.

Opprett nye Flyway-migrasjoner, foreslått `V64__vedlegg.sql` og `V65__arkiveringsoppgave.sql`, hvis numrene fortsatt er ledige ved implementering. Ingen eksisterende migrasjoner endres. SQL må fungere i PostgreSQL 16 og H2 i PostgreSQL-modus. Ingen JSON-kolonne for PDF-grunnlag er nødvendig.

### Ressursbruk

PostgreSQL gir oss transaksjoner og eksisterende backup uten ny lagringsinfrastruktur. Kostnaden er vekst i database, WAL og backup, i tillegg til minnebruk ved skanning. Antivirusklienten krever hele filen som `ByteArray`, så løsningen er ikke strømmende fra HTTP til database.

Backendens filgrense begrenser ikke total lagring eller samtidige opplastinger. Ingen antallsgrense innføres. Fra delleveranse 1 begrenses samtidige skanninger med en konfigurert kapasitet per pod, uten en ubegrenset kø. Ved full kapasitet avvises forespørselen med 503. Startgrensen velges konservativt og verifiseres før testing i delt miljø. Metrikker for svartid og filstørrelse gir grunnlag for senere justeringer; de erstatter ikke ressursgrenser. Kapasitet og behov for ytterligere trafikkbegrensning verifiseres gjennom lasttest før produksjon.

Sett eksplisitt multipart-filgrense til backendens filgrense, foreslått 10 485 760 byte. Foreslått forespørselsgrense er 11 000 000 byte for filen og multipart-overhead. Test at en fil på frontendgrensen godtas som en komplett multipart-forespørsel, at filer i backendmarginen kan godtas, og at filer én byte over backendgrensen avvises. Test forespørselsgrensen separat og avvis ekstra fildeler. Antivirus og lagring må støtte hele backendgrensen. Avklar ingressgrense og timeout mot faktisk maksimal skannetid.

Multipart kan skrive til midlertidig disk før controlleren kjører. Verifiser midlertidig plassering, tilgang og opprydding med syntetiske filer. «Skann før lagring» betyr her før varig databaselagring, ikke at rammeverket aldri bruker en midlertidig fil.

## Prosjektstruktur og endringspunkter

Foreslåtte nye filer under hovedpakken:

- `refusjon/vedlegg/Vedlegg.kt` og `VedleggInnhold.kt` for JPA-mapping.
- `refusjon/vedlegg/VedleggRepository.kt` og `VedleggInnholdRepository.kt` for separate oppslag.
- `refusjon/vedlegg/VedleggService.kt` for skanning og avgrenset lagringsflyt.
- `refusjon/vedlegg/VedleggDto.kt` for metadatarespons.
- `refusjon/vedlegg/VedleggFilvalidering.kt` for fil- og filnavnkontroll.
- `refusjon/vedlegg/ArbeidsgiverVedleggController.kt` og `SaksbehandlerVedleggController.kt` for rolleavgrenset API.
- `refusjon/arkivering/Arkiveringsoppgave.kt` og `ArkiveringsoppgaveVedlegg.kt` for oppgave og dokumentreferanser.
- `refusjon/arkivering/ArkiveringsoppgaveRepository.kt` og `ArkiveringsoppgaveService.kt` for atomisk oppgaveopprettelse og dokumentreferanser.

Eksisterende endringspunkter er `Tiltakstype`, tilgangsklassene, refusjonsoppslag og innsendingsveier for felles låsing, vedleggskrav og oppgaveopprettelse, feilmodellen, auditstøtte og `application.yml` for grenser. Mapperens støtte for innsendingsutfall må også verifiseres. Hold endringene avgrenset til vedleggs- og arkiveringsflyten. Ikke innfør nye avhengigheter uten særskilt godkjenning. Ingen scheduled behandlingsjobb eller Dokarkiv-klient opprettes i førsteversjonen.

Tester legges under tilsvarende testpakke. Gjenbruk `TestData.kt`, `RefusjonApiTest` og `AntivirusClientTest` som mønstre.

## Sikkerhet og audit

- Gjenbruk issuer `tokenx` for arbeidsgiver og `aad` for saksbehandler. Ingen endring av eksisterende tokenvalidering eller caller-liste er nødvendig.
- Kontroller refusjonstilgang på alle operasjoner. Vedleggs-id alene gir aldri tilgang. Diskresjonskodekontroll skal være den samme som for refusjonen.
- Filinnhold og filnavn skal ikke finnes i applikasjonslogger, traces, feilsvar eller metrikklabler. Unngå logging av multipart-kroppen.
- PDF-data og den senere lagrede arkiv-PDF-en inneholder blant annet navn, telefonnummer og kontonummer. Behandle disse som sensitive data på linje med vedleggene. Ikke logg PDF-generatorens forespørsel eller svar, og ikke eksponer oppgaver gjennom vedleggs-API-et.
- Vedleggscontrollerne implementerer auditlogging manuelt med eksisterende `AuditLogger`, basert på refusjonen som allerede er tilgangskontrollert. Følg eksisterende auditformat og identitetsregler. Leseoperasjoner skal gi audit-hendelse også ved tom eller paginert liste. Ikke legg fødselsnummer i offentlig DTO eller bruk `@AuditLogging` på en respons aspektet ikke støtter. Tester skal observere at audit-hendelsen faktisk sendes. Dette er kontrollert tilgangsregistrering, ikke logging av dokumenter eller filnavn i driftslogger.
- Bruk parameteriserte databaseoperasjoner. Ikke bruk filnavnet i SQL eller shell-kommandoer.
- Verifiser beskyttelse av database, backup og midlertidige filer i eksisterende plattformoppsett.

Databaseaudit og applikasjonsbrukerens unntak verifiseres gjennom eksisterende kontrollrammeverk for økonomisystemer. Teamet opplyser at denne databasen inngår i kontrollarbeidet. Vedleggsleveransen gjenbruker kontrollen og oppretter ikke en separat verifikasjonsprosedyre eller markørtest for databaseaudit. `.nais/nais.yml` har `pgaudit.log_parameter: "on"`, men dette er ikke i seg selv bevis på at den unntatte applikasjonsbrukerens filinnsettinger logges. Ingen endring av auditflagg eller Nais-konfigurasjon inngår i vedleggsplanen. Kontrollrammeverkets verifikasjon ble ikke utført eller etterprøvd i denne plangjennomgangen.

## Nais og CI/CD

Gjenbruk eksisterende manifest og workflows. Denne planen oppretter ikke en ny tjeneste eller et erstatningsmanifest.

- Behold eksplisitt inbound-policy for `tiltak-refusjon-arbeidsgiver` og `tiltak-refusjon-saksbehandler`.
- Behold eksisterende outbound-regel for `clamav` i `nais-system`. Dokarkiv-tilgang og auth planlegges i den senere integrasjonen.
- Gjenbruk `/internal/actuator/health` og `/internal/actuator/prometheus`.
- Poolstørrelsen er allerede 4. Sjekk maksimal replikaantall inkludert rollout-surge mot databasens `max_connections`. Ved eventuell pooljustering brukes `idleTimeout=300_000` og `maxLifetime=1_800_000`.
- Mål minnebruk og midlertidig disk under lasttest før ressursendringer foreslås. Ikke legg til CPU-limits. Eksisterende CPU-limit i manifestet er utenfor oppgaven og endres ikke automatisk.
- Behold CI-kommandoen `mvn package -B -Dsurefire.useFile=false`. Ingen workflow-endringer eller nye avhengigheter inngår uten særskilt godkjenning.
- Dagens workflow deployer fra `master` til prod uten å vente på dev-deploy. Under delleveransene bygger sperren på at upstream-togglene hindrer opprettelse av refusjoner av støttet tiltakstype, og at backend avviser alle andre typer. Bekreft denne forutsetningen før uferdige batcher deployes. Aktivering av støttede refusjoner krever at nødvendige delleveranser er klare.

## Tester og akseptansekriterier

| Nivå | Hva som skal bevises |
| --- | --- |
| Enhet | PDF-signatur, tom fil, filnavn, eksakt størrelsesgrense, tiltakstypepredikat, krav om vedlegg og permanent endringsregel |
| Service | Bare `OK` gir lagring; virus, timeout og skannefeil gir ingen rader; transaksjonsfeil etter metadata gir ingen delvis lagring; ingen oppgavefeil kan etterlate en innsendt refusjon av en vedleggstiltakstype uten oppgave |
| MockMvc | Upload/list/delete, status og feilkode, begge issuere, feil rolle, manglende tilgang og diskresjonskode 6/7 |
| Lesetilgang | Saksbehandler kan liste metadata både før og etter innsending med refusjonstilgang, uten krav om forhåndskontroll og uten nedlasting |
| Database | Byte-for-byte round-trip, fremmednøkler, sletting, paginering og metadataoppslag uten filinnhold; én oppgave per refusjon og riktige dokumentreferanser |
| Samtidighet | Innsending mot pågående skann, sletting mot innsending, samtidige endringer og utdatert `sistEndret` |
| Synkront svar | Ingen suksessrespons før skann og lagringscommit er ferdige; avvisning endrer ikke `sistEndret`; dummyflyten lagrer ingenting og oppdaterer ikke refusjonen |
| Tiltakstypekontroll | Opplasting til andre tiltakstyper avvises før antivirus, lagring og endring av `sistEndret`. Ukjent refusjons-id kan ikke brukes til å omgå kravet om en eksisterende refusjon. Tiltakstype i klientdata gir ikke støtte |
| Størrelsesmargin | Fil på frontendgrensen godtas med multipart-overhead; backendmarginen fungerer; én byte over backendens filgrense avvises; databasen og skanneren bruker backendgrensen |
| Regresjon | Vanlig, null- og minusbeløpsinnsending låser; senere statuser åpner ikke; eksisterende refusjons-JSON og Kafka-payload er uendret |
| Innsending | Inkluderingstilskudd uten vedlegg avvises, også null-/minusbeløp; med vedlegg får det én `KLAR`-oppgave med alle vedleggsreferanser; andre tiltakstyper beholder dagens oppførsel |
| Arkiv-PDF | Relevant dokumentinnhold er stabilt før og etter senere status eller utbetaling, uten utbetalingsdato; lagret PDF gjenbrukes ved nye arkiveringsforsøk; førsteversjonen gjør ingen PDF- eller Dokarkiv-kall |
| Audit og drift | Reell audit for metadataoppslag, også tom liste; ingen filnavn eller bytes i driftslogger; korrekte feilmetrikker og volum etter commit og sletting |
| Ytelsesmetrikker | Svartid og faktisk opplastingsstørrelse registreres med korrekte enheter og uten identifikatorer som metrikklabler |

Bruk bare syntetiske PDF-er, navn og personopplysninger. Testfiler for virus skal være sikre testartefakter, ikke skadevare. Gjenbruk mockede skanneresultater for de fleste API-testene.

H2-testene er ikke bevis for PostgreSQLs `bytea`-mapping eller radlåser. Bruk eksisterende dockercompose-oppsett med PostgreSQL for disse kontrollene. Ikke legg til Testcontainers som ny avhengighet uten godkjenning. Databaseaudit håndteres gjennom kontrollrammeverket beskrevet i sikkerhetsavsnittet.

Lasttesten skal dekke flere samtidige filer på backendens maksimalstørrelse, langsom skanner, full skannekapasitet og listing av mange vedlegg. Mål minnetopp, svartid, databasebelastning og opprydding av midlertidige filer. Backend-testene dokumenterer ikke brukervennlighet; frontend-flyten må prøves når den kommer.

## Observerbarhet

Foreslå en counter `refusjon.vedlegg.opplasting` med avgrensede resultatverdier som `OK`, `UGYLDIG_FIL`, `FOR_STOR`, `VIRUS`, `SKANNEFEIL`, `LAAST`, `KAPASITET` og `LAGRINGSFEIL`. Tell én gang per ferdig behandlet opplastingsforsøk. Skannerens eksisterende metrikk beholdes separat. Avvisninger i ingress må følges i ingressmetrikker.

I dummyversjonen betyr vellykket validering ikke lagret vedlegg. Ikke tell dummy-id-er som lagrede filer eller inkluder dem i lagringsvolum.

Fra delleveranse 1 måles samlet svartid for opplastingskallet med en timer, foreslått `refusjon.vedlegg.opplasting.varighet`, og faktisk filstørrelse i byte med en distribusjonsmåling, foreslått `refusjon.vedlegg.opplasting.storrelse`. Bruk histogrammer som støtter vurdering av percentiler og størrelsesfordeling. Resultatetiketter skal ha et lite, fast sett verdier; ikke bruk filnavn, refusjons-id eller brukeridentitet.

Svartiden skal inkludere validering, venting på skanner og, fra delleveranse 3, lagringscommit. Filstørrelsen måles når den er kjent; avvisning før filen er lest skal ikke registreres som en null byte stor fil. Avvisninger i ingress kan ikke observeres av applikasjonen. Bruk målingene sammen med minne- og skannekapasitet til å vurdere senere grensejusteringer. Endringer i frontendgrense, backendgrense eller margin må koordineres med API, database, antivirus og ingress.

Samlet filvolum måles med en periodisk databasesum av størrelse for metadata som fortsatt har en innholdsrad. Ikke beregn volum ved å hente filbytes eller summere lokalt per pod. Summen gjenspeiler filbytes, ikke PostgreSQLs fysiske diskbruk. Vis samme databaseverdi med eksempelvis `max` over podserier, ikke `sum`.

Følg også fysisk databasevolum, gjenværende diskkapasitet og skannerfeil. Manifestet har `diskAutoresizeLimit: 60`; automatisk vekst er ikke ubegrenset. Alarmgrenser avtales med driftsansvarlig før produksjon. Ingen filnavn, refusjons-id eller brukeridentifikatorer brukes som metrikklabler.

Mål antall `KLAR`-oppgaver og alderen til den eldste oppgaven med databasespørringer. I førsteversjonen er det forventet at køen vokser og ingen oppgaver fullføres; dette er ikke en behandlingsfeil. Når jobben innføres, trengs målinger for PDF-generering, arkiveringsforsøk og manglende fremdrift. Oppgaver og senere lagrede arkiv-PDF-er kommer i tillegg til volumet for opplastede filbytes.

## Senere Dokarkiv-integrasjon

Denne planen implementerer første ledd av arkiveringsflyten: varige oppgaver som er klare til behandling. Generering av PDF og overføring til Dokarkiv kommer senere, men må være på plass før produksjon. Den senere jobben skal:

1. Hente en avgrenset mengde klare oppgaver og sikre at flere pods ikke behandler samme oppgave samtidig. Gjenbruk Spring `@Scheduled` og ShedLock, supplert med varig oppgavestatus og håndtering av avbrutt behandling.
2. Hente allerede lagret arkiv-PDF, eller generere den fra refusjonen uten utbetalingsdato hvis oppgaven ikke har en PDF ennå. Lagre dokumentet varig før Dokarkiv-kallet. Gjenbruk den lagrede PDF-en ved nye arkiveringsforsøk.
3. Sende refusjons-PDF-en og alle tilknyttede vedlegg samlet til Dokarkiv som én dokumentpakke. PDF-en gir kontekst for vedleggene.
4. Lagre bekreftet arkiveringsresultat og journalpost-id, og først da markere oppgaven som ferdig.

Dokarkiv-leveransen skal også avklare og implementere hvordan integrasjonen oppretter sak/oppgave i saksbehandlernes eksterne oppgaveliste. Dette er ikke den tekniske `arkiveringsoppgave`-raden. Mottakersystem, nødvendige metadata, auth, tidspunkt for opprettelse og kvittering avklares som del av integrasjonskontrakten. Avklar også når den tekniske oppgaven kan regnes som ferdig dersom arkivering og ekstern oppgaveopprettelse har ulike resultater. Tester skal dekke nye forsøk uten at den eksterne oppgaven opprettes flere ganger.

Etterkontrollen utføres senere i det eksterne systemet. Planen innfører ingen saksbehandlergodkjenning som sperrer innsending eller utbetaling. Vi legger heller ikke til en separat integrasjon til oppgavesystemet nå. Hvordan Dokarkiv-integrasjonen skal opprette oppgaven, avklares i delleveranse 10.

Eksterne kall skal ikke holde innsendingens transaksjon eller radlås åpen. Retry må håndtere både PDF-feil, Dokarkiv-feil og krasj etter at Dokarkiv har mottatt dokumentene, men før lokal kvittering er lagret. ShedLock alene sikrer ikke at dokumentene bare arkiveres én gang. Auth, journalføringsmetadata, idempotens og behandlingsstatuser avklares når integrasjonen planlegges. Førsteversjonen har ingen automatisk behandling eller kunstig ferdigmarkering.

Et senere skjema kan legge journalpost-id til oppgaven og metadata og registrere arkiveringsresultat. Etter bekreftet arkivering kan innholdsraden fjernes, mens filnavn, type, størrelse og journalpost-id beholdes. En journalpost-id alene er ikke bevis på at refusjons-PDF-en og hvert vedlegg er arkivert; arkivkvitteringen må dekke hele dokumentpakken. Avklar også når vi kan fjerne den lokale arkiv-PDF-en som ikke lenger trengs for behandling. Metadataene er fortsatt potensielt personopplysninger.

Ingen automatisert sletting av innhold etter arkivering implementeres nå. Integrasjon med Dokarkiv er en forutsetning for full produksjonssetting etter teamets beslutning. Vi fastsetter ingen midlertidig oppbevaringsfrist i denne planen.

## Innføring, rollback og kontroll etter deploy

1. Gjennomgå revisjonen før implementering. Verifiser tiltakstypekontroll og grensene for fil, multipart og skannekapasitet før relevante batcher testes i delt miljø. Bekreft upstream-sperren før deploy av uferdig funksjonalitet til prod. Gjenbruk eksisterende kontrollrammeverk for databaseaudit.
2. Legg til karakteriseringstester for innsendingsflytene før de berøres. Implementer nye migrasjoner, vedleggskrav og atomisk oppgaveopprettelse i avgrensede endringer.
3. Bygg og test med CI-kommandoen. Verifiser i tillegg mot PostgreSQL og faktisk ClamAV med syntetiske data.
4. Verifiser i dev at oppgavene blir liggende i `KLAR` med refusjons- og vedleggsreferanser, uten lagret PDF eller separat PDF-grunnlag. Labs bruker H2 og testkonfigurasjon, så det erstatter ikke PostgreSQL-kontrollen.
5. Implementer og verifiser den senere jobben for PDF-generering og Dokarkiv-overføring. Test at oppgaver som allerede er opprettet kan behandles.
6. Full produksjonssetting skjer først når hele arkiveringsflyten er på plass. Frontend må håndtere metadata og låsing, forklare vedleggskravet og at brukeren må laste opp på nytt ved feil.

Rollback av vedleggsfunksjonen skal stoppe nye skriveoperasjoner og beholde lagrede data og oppgaver. Ikke dropp tabellene eller rediger migrasjonene. Unngå blind rollback til en appversjon som mangler vedleggskrav, låsing og oppgaveopprettelse, mens vedleggstiltakstyper fortsatt kan sendes inn. En korrigerende release eller kontrollert stans av berørt innsending må vurderes først. Når behandlingsjobben finnes, kan den stanses uten å slette køen.

Kontroll etter deploy:

- Last opp en syntetisk PDF og kontroller metadata og bytes i databasen.
- Bekreft at avviste og feilskannede filer ikke gir lagrede rader.
- Slett før innsending og kontroller at begge rader forsvinner og volumet oppdateres.
- Bekreft at inkluderingstilskudd uten vedlegg ikke kan sendes inn og ikke gir oppgave.
- Send inn med godkjent vedlegg og bekreft permanent sperre for opplasting og sletting, samt nøyaktig én `KLAR`-oppgave med refusjonsreferanse og alle vedleggsreferanser.
- Bekreft at førsteversjonen ikke genererer PDF eller behandler oppgavene. Når PDF-delleveransen finnes, verifiser at utbetalingsdato utelates og lagret PDF gjenbrukes ved nye arkiveringsforsøk.
- Bekreft metadataoppslag for begge roller før og etter innsending, og 403 ved manglende tilgang.
- Kontroller at ingen nye endpoints kan returnere filinnhold.
- Verifiser manuell tilgangsaudit og metrikker med syntetiske testdata. Kontroller at filnavn og bytes ikke eksponeres i applikasjonslogger eller traces. Dette er ikke en separat test av databaseaudit.
- Bekreft at refusjoner av vedleggstiltakstype ikke opprettes i prod under delleveransene, og at andre tiltakstyper avvises uten antiviruskall eller lagring.
- Kontroller målinger for svartid og filstørrelse med syntetiske filer av kjent størrelse.

## Rød-sone-deklarasjon

🔴 Rød sone: fil- og filnavnvalidering, refusjonstilgang, tiltakstypebasert vedleggskrav, permanent lås og samtidige endringer mot innsending, atomisk arkiveringsoppgave med korrekte dokumentreferanser, samt sikker auditintegrasjon. Utvikleren implementerer disse delene selv. Standardleveransen er spesifikasjon, TODO-stubs og testskjeletter. Ingen funksjonsimplementasjon genereres uten at utvikleren uttrykkelig ber om å implementere rød sone. Den senere arkiv-PDF-ens korrekte innhold, Dokarkiv-jobbens auth og håndtering av duplikatarkivering er også rød sone, men implementeres ikke i førsteversjonen.

PostgreSQL-binærmapping og multipart-mottak er nye konsepter for utvikleren. Gå gjennom avsnittet om filopplasting og bevis mappingen med en PostgreSQL round-trip før disse delene behandles som rutinearbeid.

Grønn sone er kjent scaffolding, metadata-DTO-er, avgrenset konfigurasjon og syntetiske testdata. Tidligere skjema, API og sikkerhetsvalg for delleveranse 1–8 er godkjent som plan, ikke verifisert implementasjon. Den reviderte aktiveringssperren og størrelsesmarginen må gjennomgås før implementering. Etter at utvikleren har skrevet rød-sone-koden, skal de forklare hva den gjør og hvorfor invarianten holder.

## Gjennomgang og godkjenning

Den tidligere planen er gjennomgått fra fem perspektiver. Sikkerhet er vurdert separat av `security-champion`; de øvrige perspektivene er vurdert i planarbeidet. Tabellen dokumenterer gjennomgangen før revisjonen som fjernet egen opplastingstoggle og la til størrelsesmargin. Den er ikke en godkjenning av disse endringene. Vurderingen gjelder planens innhold, ikke implementert funksjonalitet eller produksjonsklarhet.

| Perspektiv | Vurdering for 1–8 | Grunnlag og kontrollpunkter |
| --- | --- | --- |
| Sikkerhet | Godkjent med kontrollpunkter | Eksisterende refusjonstilgang og issuer-regler gjenbrukes. Manuell audit er valgt fordi `AuditLoggingAspect` ikke støtter den planlagte DTO-responsen. Toggle, filgrenser og skannekapasitet skal testes. Databaseaudit gjenbruker kontrollrammeverket. |
| Plattform | Godkjent med kontrollpunkter | Eksisterende PostgreSQL 16, ClamAV, Hikari-pool og actuator-endpoints gjenbrukes. Eksplisitte multipart-grenser og avgrenset skannekapasitet følger første batch. Metrikker og lasttest skal underbygge senere grensejusteringer. |
| Arkitektur | Godkjent | Synkron opplasting og atomisk oppgaveopprettelse er avgrenset fra eksterne kall. Separate metadata- og innholdstabeller hindrer utilsiktet lesing av store filer. Teknisk arkiveringsoppgave og ekstern etterkontrolloppgave er adskilt. |
| Endringssikkerhet | Godkjent med kontrollpunkter | Batcher har avhengigheter og ferdigkriterier. PostgreSQL-tester kreves for mapping og samtidighet. Backend-toggle holder uferdig opplasting deaktivert i prod, der dagens workflow deployer fra `master`. |
| Brukeropplevelse | Godkjent plan med manglende frontend-bevis | Den foreslåtte flyten dekker opplasting, kvittering, liste, sletting og permanent lås. Lesetilgang før og etter innsending er avklart. Ingen frontend er inspisert eller testet. Opplastingskvittering skal ikke fremstilles som godkjenning av utgiftene. |

Tidligere konklusjon: Planen for delleveranse 1–8 ble godkjent med kontrollpunkter. Godkjenningen omfattet ikke produksjonsaktivering eller finansiell risikotoleranse ved etterkontroll. Den reviderte aktiveringssperren og størrelsesmarginen avventer ny gjennomgang. Tester og miljøkontroller gjennomføres som del av de enkelte delleveransene.

Før delleveranse 9–11 og produksjonssetting gjenstår følgende:

- Verifisere korrekt arkiv-PDF og stabilt relevant grunnlag etter innsending, uten utbetalingsdato. Utregning for inkluderingstilskudd håndteres i en egen oppgave.
- Avklare dokumentert Dokarkiv-kontrakt, auth, nødvendige metadata og ekstern sak-/oppgaveopprettelse.
- Sikre nye forsøk uten duplikatarkivering eller duplikatopprettelse av ekstern oppgave, også ved delvis suksess og avbrudd.
- Dokumentere når lokale dokumentkopier ikke lenger trengs, og hvordan oppbevaring og opprydding håndteres.
- Verifisere kapasitet og den samlede brukerflyten før aktivering.

## Neste steg

Gjennomgå endringene i aktiveringssperre og størrelsesmargin før implementering av den reviderte planen for 1–8. Ingen implementering er startet som del av dokumentarbeidet. Delleveranse 9–11 må detaljeres og gjennomgås separat før de implementeres og produksjonsaktivering vurderes.

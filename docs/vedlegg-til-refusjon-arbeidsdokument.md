# Vedlegg til refusjon

Opprettet: 2026-12-04. Sist oppdatert: 2026-12-09.

Status: Arbeidsdokument. Arkitekturvalgene er dokumentert i [ADR-001](adr/ADR-001-mellomlagring-av-refusjonsvedlegg.md) og [ADR-002](adr/ADR-002-asynkron-journalforing-med-databaseko.md). Tiltakstypebasert aktiveringssperre, eksakte filgrenser og revidert oppryddingsflyt avventer gjennomgang. Delleveransene 9–12 må detaljeres før produksjonssetting.

## Formål og avgrensning

Arbeidsgiver skal kunne knytte PDF-vedlegg til en refusjon før innsending. Vedleggene er ment for kvitteringer for innkjøp, men vi må behandle både innhold og filnavn som potensielt sensitive personopplysninger.

`tiltak-refusjon-api` skal støtte opplasting, listing og sletting, samt opprette en journalføringsjobb i databasekøen ved innsending. Vedlegg lagres i PostgreSQL etter godkjent virusskann. Nedlasting og forhåndsvisning er ikke del av leveransen.

Førsteversjonen oppretter journalføringsjobber med referanser til refusjon og vedlegg, uten behandling eller PDF-generering. Senere henter en planlagt bakgrunnsjobb elementer fra køen, genererer refusjons-PDF og sender PDF og vedlegg samlet til Dokarkiv. Hele arkiveringsflyten må være på plass før produksjonsaktivering. Frontend og bildestøtte kommer separat.

### Journalføring og etterkontroll

Saksbehandler utfører etterkontroll, ikke godkjenning før utbetaling. Krav om vedlegg og virusskann beviser ikke at kvitteringene er ekte eller utgiftene berettigede. Uriktig dokumentasjon kan derfor føre til utbetaling før kontrollen utføres.

Begrepene brukes slik:

- En journalføringsjobb er et køelement i tabellen `journalforingsjobb`, med referanser til refusjon og vedlegg som skal journalføres.
- En planlagt bakgrunnsjobb med `@Scheduled` henter og behandler journalføringsjobbene.
- En etterkontrolloppgave er saksbehandlers oppgave i en ekstern oppgaveliste. Den opprettes senere via Dokarkiv-integrasjonen; kontrakten avklares i denne leveransen.

Beløpsgrenser, utregning for inkluderingstilskudd og håndtering av feilutbetalinger er separate oppgaver. Øvre maksgrense og forhåndsgodkjente utgiftsgrenser skal begrense den økonomiske eksponeringen, men endres ikke i vedleggsleveransen.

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
| Journalføringsjobb | Ett køelement per innsendt refusjon av en vedleggstiltakstype |
| Etterkontrolloppgave | Senere Dokarkiv-integrasjon oppretter oppgave i ekstern oppgaveliste; detaljer avklares i den leveransen |
| Arkiv-PDF | Genereres én gang når journalføringsjobben behandles, fra refusjonens innsendte grunnlag og uten utbetalingstidspunkt |
| Senere utbetaling | Utbetalingstidspunkt skal ikke oppdatere arkiv-PDF-en eller Dokarkiv |
| Skanning | Virus, skannefeil og timeout avviser filen uten lagring |
| Nytt forsøk | Brukeren må laste opp filen på nytt ved feil |
| Målinger | Feilede opplastinger og samlet lagret filvolum |
| Journalføring | Refusjons-PDF og alle vedlegg sendes i ett samlet Dokarkiv-kall |
| Opprydding etter journalføring | Slett mellomlagret filinnhold og arkiv-PDF etter bekreftet journalføring; behold metadata og journalpostreferanser |
| Opprydding ved utgått refusjon | Prosessen som setter refusjonen til `UTGÅTT`, rydder mellomlagret filinnhold og beholder metadata |

Eventuelle personvernhensyn som bør begrense saksbehandlers innsyn før innsending avklares senere på tvers av refusjonsløsningen. Inntil videre følger vedleggslisten eksisterende refusjonstilgang.

Frontendgrensen er lavere enn backendgrensen for å gi en liten toleranse ved grensehåndtering. Direkte API-kall kan bruke hele backendgrensen. Multipart-overhead kommer i tillegg til selve filen og krever en høyere forespørselsgrense.

## Delleveranser i små batcher

Tester og relevante metrikker følger hver batch. Nummereringen viser foreslått rekkefølge, ikke separate produksjonsreleaser.

| # | Delleveranse | Ferdig når | Avhengighet |
| --- | --- | --- | --- |
| 1 | Synkron opplasting uten lagring: tilgang, tiltakstypepredikat, eksplisitte størrelsesgrenser, filnavn, PDF-signatur og antivirus, deretter dummy-id | Rene filer godtas; ugyldige, infiserte og feilskannede filer avvises. Tiltakstyper uten vedleggsstøtte avvises før skanning. Begrenset skannekapasitet og metrikker for svartid og filstørrelse er på plass. Ingen varig lagring eller endring av `sistEndret` | Eksisterende antivirusklient |
| 2 | Vedleggstabeller og databasemapping | Migrasjon og PostgreSQL round-trip beviser bytes, metadata og fremmednøkler | Ingen avhengighet til opplastingskallet; kan gjøres parallelt med 1 |
| 3 | Koble opplastingen til faktisk lagring | Dummy-id erstattes med virkelig id. Bare godkjente filer lagres, atomisk med metadata og oppdatering av `sistEndret` før respons | 1 og 2 |
| 4 | Liste vedlegg for arbeidsgiver og saksbehandler | Paginert metadatarespons med riktig refusjonstilgang og manuell auditlogging fra controllerne, også ved tom liste, uten filinnhold | 2 og 3 |
| 5 | Slette vedlegg som arbeidsgiver | Metadata og innhold slettes atomisk før innsending; oppslag avgrenses til riktig refusjon | 2 og 3 |
| 6 | Permanent lås og håndtering av samtidige endringer | Ingen opplasting eller sletting kan lagres etter innsending, også ved samtidige kall | 3 og 5, samt eksisterende innsendingsveier |
| 7 | Krav om minst ett vedlegg for vedleggstiltakstyper | Inkluderingstilskudd uten godkjent og lagret vedlegg avvises, også ved null-/minusbeløp. Øvrige tiltakstyper er uendret | 3 og 6 |
| 8 | Databasekø og atomisk opprettelse av journalføringsjobb ved innsending | Én komplett journalføringsjobb i status `KLAR` med refusjons- og vedleggsreferanser. Feil ved opprettelse ruller tilbake innsending. Ingen behandling eller PDF-generering | 6 og 7 |
| 9 | Generere og bevare arkiv-PDF ved behandling av journalføringsjobb | Eksisterende PDF-funksjonalitet gir riktig innhold uten utbetalingsdato. PDF lagres varig og gjenbrukes ved nye forsøk. Byggesteinen testes uten aktiv bakgrunnsjobb | 8 og verifisert PDF-støtte; utregning for inkluderingstilskudd håndteres i en egen oppgave |
| 10 | Dokarkiv-integrasjon, samlet journalføringskall og ekstern etterkontrolloppgave | Ett journalføringskall sender PDF og alle vedlegg. Kvittering og håndtering av ukjent utfall er testet. Opprettelse av ekstern etterkontrolloppgave er avklart og testet, uten aktiv bakgrunnsjobb | 8 og 9, samt verifisert Dokarkiv-kontrakt, auth og ekstern oppgaveopprettelse |
| 11 | Planlagt bakgrunnsjobb | Journalføringsjobber behandles med varig status, kontrollerte nye forsøk og duplikatbeskyttelse. Metrikker viser fremdrift og feil. Eksisterende køelementer kan behandles | 8–10 |
| 12 | Opprydding av mellomlagret filinnhold | Innhold og arkiv-PDF slettes etter bekreftet journalføring. Prosessen som setter refusjonen til `UTGÅTT`, rydder mellomlagret filinnhold. Metadata beholdes; opprydding tåler nye forsøk | 2 og prosessen som setter `UTGÅTT` for utgåtte refusjoner; 10–11 for journalførte dokumenter |

Delleveranse 1 svarer etter validering og skann med 200, dummy-id og foreslått `lagret: false`, uten `Location`. Dummy-id teller ikke som vedlegg ved innsending. Delleveranse 3 erstatter dette med ordinær 201-respons. Dummyflyten er bare for utvikling og testing.

Backend kontrollerer `refusjon.tiltakstype().harVedlegg()` på den lagrede refusjonen etter tilgangskontroll. Andre typer avvises før antivirus, lagring og endring av `sistEndret`. Tiltakstype fra klientdata gir ikke tilgang. Ingen egen opplastingstoggle innføres.

Upstream-togglene hindrer opprettelse av inkluderingstilskuddsrefusjoner i prod under utvikling. Sammen med tiltakstypekontrollen er dette aktiveringssperren. Forutsetningen må bekreftes før uferdige batcher deployes, og aktivering koordineres med upstream-systemene. Predikatet er ikke en av/på-bryter når støttede refusjoner først finnes. Nye vedleggstiltakstyper krever tilsvarende vurdering.

Opplasting og sletting kontrollerer endringsadgang fra starten. Delleveranse 6 legger til atomisk håndtering mot innsending. Delleveransene 1–8 kan testes i dev; produksjonsaktivering krever låsing, vedleggskrav, databasekø, behandling og fungerende frontend.

Opprydding er en egen, nødvendig delleveranse og beholder metadata. Dette skiller seg fra arbeidsgivers sletting av et utkastvedlegg, som fjerner både metadata og innhold. Den permanente låsen ved innsending sperrer arbeidsgivers endringer, ikke systemets opprydding etter bekreftet journalføring.

## Eksisterende kode som gjenbrukes

Følgende eksisterende løsninger styrer implementeringen:

- `AntivirusClient.skann(ByteArray)` har 3 sekunders connect timeout og 30 sekunders read timeout. Bare `OK` tillater lagring.
- `InnloggetArbeidsgiver.finnRefusjon` og `InnloggetSaksbehandler.finnRefusjon` håndhever refusjonstilgang, inkludert diskresjonskodekontroll.
- `RefusjonService` har separate innsendingsveier for vanlig godkjenning, nullbeløp og automatisk innsending. Transaksjonen ligger på controlleren for manuell innsending og på service-metoden for automatisk innsending.
- `RefusjonTilPDFMapper` og `PdfgenService` gjenbrukes til PDF-generering. `StatusJobb` og `ShedLockConfiguration` viser jobbmønsteret.
- `ExceptionHåndtering.kt` bruker HTTP-status og `feilkode`-header. Vedleggs-API-et følger denne kontrakten.
- `AuditLoggingAspect` støtter ikke en vanlig vedleggs-DTO-liste. Controllerne må derfor auditlogge manuelt.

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

Endepunktet svarer først etter skann og lagringscommit. En avvist opplasting skal verken lagre vedlegg eller oppdatere `sistEndret`.

1. Multipart-mottaket håndhever størrelsesgrensen. Controlleren henter innlogget arbeidsgiver og kontrollerer refusjonstilgang, at tiltakstypen støtter vedlegg og foreløpig endringsadgang.
2. Backend krever nøyaktig én ikke-tom fil. Den kontrollerer faktisk byteantall, filnavn og PDF-signatur. Filendelse og klientens MIME-type er ikke tilstrekkelig bevis for filtypen.
3. De samme filbytes som senere skal lagres sendes til `AntivirusClient.skann`. Ingen metadata eller filinnhold lagres i databasen før resultatet er `OK`.
4. Etter skanning åpnes en kort skrivetransaksjon. Backend låser refusjonsraden og leser gjeldende tilstand på nytt. Tilgang, permanent lås og `sistEndret` kontrolleres før lagring.
5. Metadata og filinnhold lagres atomisk. Refusjonens `sistEndret` oppdateres i samme transaksjon.
6. Etter commit returneres metadata. Midlertidige multipart-filer ryddes av rammeverket også ved avvisning og feil.

Ingen skrivetransaksjon eller radlås holdes under virusskann. Tilstanden må derfor kontrolleres på nytt etter skann.

### PDF- og filnavnkontroll

Krev `%PDF-` i starten av filen. Signaturen gjenkjenner filtypen, men validerer ikke hele PDF-strukturen eller aktivt innhold. Virusskann er et separat kontrolltrinn.

Filnavnet brukes bare som metadata, aldri som lagringssti. Valider lengde og avvis kontrolltegn og stiseparatorer. Foreslått maksimum er 255 tegn. Tomt navn avvises. Lagret innholdstype settes av serveren til `application/pdf`.

## Permanent lås og samtidige operasjoner

Planlagt endringsregel er `godkjentAvArbeidsgiver == null` og en oppdatert status i `FOR_TIDLIG` eller `KLAR_FOR_INNSENDING`. Testene skal dekke begge før-innsendingsstatusene. En refusjon som er utgått eller annullert er ikke redigerbar selv om godkjenningstidspunktet mangler.

Bare `status != SENDT_KRAV` er ikke tilstrekkelig: nullbeløp, minusbeløp, utbetaling og korreksjon kan ha andre statuser etter innsending. Test at godkjenningstidspunktet aldri nullstilles i støttede flyter. Hvis det ikke holder, må en egen varig låsmarkør vurderes.

En annen fane eller bruker kan sende inn refusjonen mens skanningen pågår. Opplasting, sletting og relevante innsendingsveier må derfor bruke samme atomiske kontroll på refusjonsraden. Foreslått løsning er en kort pessimistisk skrivelås og fersk tilstand lest etter at låsen er tatt. Innsending må ikke fortsette med et tidligere innlest JPA-objekt.

Kontrollen må dekke vanlig godkjenning, nullbeløp og relevante automatiske innsendingsveier. Tiltakstyper uten vedleggsstøtte beholder dagens oppførsel. `sistEndret`-kontroll beholdes, men erstatter ikke atomisk håndtering.

Vedleggsendringen må enten fullføres før innsending eller avvises. En vellykket skann gir derfor ikke garanti for lagring hvis refusjonen er sendt inn i mellomtiden.

## Innsending og journalføringsjobb

### Felles regel for vedleggstiltakstyper

Legg et predikat, foreslått `Tiltakstype.harVedlegg()`, på tiltakstypeklassen. Det returnerer først `true` for `INKLUDERINGSTILSKUDD` og `false` for øvrige typer. Predikatet styrer støtte for opplasting, kravet om vedlegg og opprettelse av journalføringsjobb. Det skal ikke utledes fra om refusjonen tilfeldigvis har vedleggsrader.

For disse tiltakstypene er minst ett godkjent og lagret vedlegg et krav fra førsteversjonen. En fil som skannes, er avvist eller mangler innhold teller ikke. Regelen gjelder også null- og minusbeløpsinnsending. Hvis flere tiltakstyper senere får vedleggsstøtte, skal de omfattes av samme regel, også ved eventuell automatisk innsending.

### Atomisk opprettelse

Innsendingen skal gjøre følgende i samme databasetransaksjon:

1. Låse og lese gjeldende refusjon, og kontrollere eksisterende tilgang, `sistEndret` og innsendingsvilkår.
2. For vedleggstiltakstyper kontrollere at minst ett godkjent vedlegg med innhold finnes. Kontrollen må bruke lagrede data, ikke en vedleggsliste fra klienten.
3. Gjennomføre eksisterende godkjenning, slik at innsendingstidspunkt og endelig godkjenningsstatus er satt.
4. For vedleggstiltakstyper knytte refusjonen og alle gjeldende vedlegg til én journalføringsjobb i status `KLAR`.
5. Lagre refusjon, journalføringsjobb og vedleggsreferanser atomisk. Ikke generer PDF eller lagre en kopi av PDF-grunnlaget i denne transaksjonen.

Hvis journalføringsjobben eller vedleggsreferansene ikke kan lagres, skal også innsendingen rulles tilbake. Køelementet må ikke opprettes i en lytter som først kjører etter commit. Eksisterende betalingshendelser og Kafka-kontrakter endres ikke av denne planen.

Journalføringsjobben har en unik kobling til refusjonen. Nye forsøk på samme innsending skal ikke opprette flere køelementer eller endre dokumentreferansene. Det kreves ikke et nytt API eller en adminfunksjon for køen i førsteversjonen.

### Arkiv-PDF ved behandling av journalføringsjobben

Arkiv-PDF-en genereres når journalføringsjobben behandles, uten separat PDF-datasnapshot ved innsending.

Relevant grunnlag må være stabilt etter innsending. Utbetalingsdato utelates fra PDF-dataene uten å endre selve refusjonen. Senere utbetaling utløser ingen oppdatering av Dokarkiv.

Gjenbruk `RefusjonTilPDFMapper` og PDF-klienten. Tester må bevise at senere statusendringer ikke endrer relevant dokumentinnhold eller hindrer generering. Mapperen bruker status i nullbeløpsgrenen og krever kontonummer med `!!`, mens eget nullbeløpsendepunkt har færre vilkår. Disse tilfellene må støttes uten utilsiktede nye innsendingskrav. Verifiser også at PDF-malen viser inkluderingstilskudd riktig.

`Utregning.from` returnerer i dag `null` for inkluderingstilskudd. Utregning håndteres separat, men samspillet med PDF-malen må avklares før arkivering.

Mellomlagre en vellykket generert PDF i databasen før Dokarkiv-kallet. Nye arkiveringsforsøk skal bruke samme bytes frem til bekreftet journalføring. Generering kan forsøkes igjen hvis ingen PDF er lagret, men en lagret PDF skal ikke erstattes under behandlingen. Dette kommer i delleveranse 9.

## Filopplasting og lagring i PostgreSQL

### Hvorfor vi beholder mellomlagring

Ifølge teamet bak Dokarkiv er det separate filopplastings-API-et under utvikling. De planlegger automatisk sletting etter 30 dager av dokumentfiler som ikke er knyttet til et dokument. Refusjonsfrister kan utsettes til tre måneder. Direkte opplasting kan derfor kreve ny opplasting fra arbeidsgiver før innsending. Dette er planlagt API-oppførsel, ikke en verifisert garanti.

Vi beholder mellomlagring og bruker i stedet et samlet journalføringskall etter innsending. Se [ADR-001](adr/ADR-001-mellomlagring-av-refusjonsvedlegg.md) for alternativer og begrunnelse.

### Mottak og binærlagring

En multipart-forespørsel sender filbytes og filnavn som separate deler av HTTP-kroppen. Spring gjør filen tilgjengelig som `MultipartFile`. Dette er mottaksformatet; det sier ikke hvordan filen lagres i databasen.

Vi lagrer rå bytes i PostgreSQL-typen `bytea`. Filen skal ikke base64-kodes: base64 øker datamengden og trengs ikke i databasen. En Kotlin `ByteArray` kan mappes til `bytea` med Hibernate. Unngå `@Lob`, siden PostgreSQL-mappingen da kan bruke large objects (OID). Mappingen må verifiseres mot PostgreSQL, ikke bare H2.

### Foreslått datamodell

| Tabell | Felter og begrensninger |
| --- | --- |
| `vedlegg` | `id` som ULID/primærnøkkel, `refusjon_id` som obligatorisk fremmednøkkel, `filnavn`, `innholdstype`, `storrelse_bytes`, `opprettet_tidspunkt` |
| `vedlegg_innhold` | `vedlegg_id` som primærnøkkel og fremmednøkkel til `vedlegg`, `innhold` som obligatorisk `bytea` |
| `journalforingsjobb` | `id` som ULID/primærnøkkel, obligatorisk og unik `refusjon_id`, status `KLAR`, `opprettet_tidspunkt`, `innsendt_tidspunkt` |
| `journalforingsjobb_vedlegg` | Fremmednøkler til journalføringsjobb og vedlegg, med paret som primærnøkkel og lagret dokumentrekkefølge |

Separate tabeller hindrer at metadataoppslag utilsiktet leser megabyte med filinnhold. De gjør det også mulig å fjerne innholdsraden senere uten å miste metadata. Ulempen er en ekstra tabell og en transaksjon som må skrive begge radene.

- Bruk egne metadataoppslag og DTO-er. Ikke knytt vedleggsentiteter til `Refusjon` på en måte som påvirker automatisk JSON-serialisering.
- Metadataindeks på `(refusjon_id, opprettet_tidspunkt, id)` støtter listing. Innholdstabellens primærnøkkel støtter direkte oppslag.
- Størrelsen beregnes fra faktiske bytes. Begrens størrelse fra 1 byte til backendens filgrense (foreslått 10 485 760 byte) i metadata, og test samsvar med innholdet. Databasen skal ikke håndheve frontendens lavere grense.
- Sletting før innsending fjerner både metadata og innhold atomisk. Fremmednøkkelen til refusjon hindrer foreldreløse vedlegg; ikke legg til automatisk sletting av refusjoner.
- Journalføringsjobben inneholder referanser til alle vedleggene ved innsending, ikke nye kopier av filbytes. Fremmednøkler hindrer sletting av vedleggsmetadata som inngår i køen. Innholdsraden fjernes etter bekreftet journalføring eller ved utgått refusjon etter kontrollene i oppryddingsflyten.
- Førsteversjonens journalføringsjobber forblir `KLAR`. De har refusjons- og vedleggsreferanser, men ingen bakgrunnsjobb henter eller behandler dem ennå. Lagret arkiv-PDF kommer i en senere migrasjon. Retry-felter, journalpost-id og behandlingsstatuser kommer med bakgrunnsjobben.
- `ByteArray` og sensitive metadata skal ikke inngå i genererte `toString`-meldinger eller i loggede entiteter.

Opprett nye Flyway-migrasjoner, foreslått `V64__vedlegg.sql` og `V65__journalforingsjobb.sql`, hvis numrene fortsatt er ledige ved implementering. Ingen eksisterende migrasjoner endres. SQL må fungere i PostgreSQL 16 og H2 i PostgreSQL-modus. Ingen JSON-kolonne for PDF-grunnlag er nødvendig.

### Ressursbruk

PostgreSQL gir oss transaksjoner og eksisterende backup uten ny lagringsinfrastruktur. Kostnaden er vekst i database, WAL og backup, i tillegg til minnebruk ved skanning. Antivirusklienten krever hele filen som `ByteArray`, så løsningen er ikke strømmende fra HTTP til database.

Backendens filgrense begrenser ikke total lagring eller samtidige opplastinger. Ingen antallsgrense innføres. Fra delleveranse 1 begrenses samtidige skanninger med en konfigurert kapasitet per pod, uten en ubegrenset kø. Ved full kapasitet avvises forespørselen med 503. Startgrensen velges konservativt og verifiseres før testing i delt miljø. Metrikker for svartid og filstørrelse gir grunnlag for senere justeringer; de erstatter ikke ressursgrenser. Kapasitet og behov for ytterligere trafikkbegrensning verifiseres gjennom lasttest før produksjon.

Sett eksplisitt multipart-filgrense til backendens filgrense, foreslått 10 485 760 byte. Foreslått forespørselsgrense er 11 000 000 byte for filen og multipart-overhead. Test at en fil på frontendgrensen godtas som en komplett multipart-forespørsel, at filer i backendmarginen kan godtas, og at filer én byte over backendgrensen avvises. Test forespørselsgrensen separat og avvis ekstra fildeler. Antivirus og lagring må støtte hele backendgrensen. Avklar ingressgrense og timeout mot faktisk maksimal skannetid.

Multipart kan skrive til midlertidig disk før controlleren kjører. Verifiser midlertidig plassering, tilgang og opprydding med syntetiske filer. «Skann før lagring» betyr her før varig databaselagring, ikke at rammeverket aldri bruker en midlertidig fil.

## Sikkerhet og audit

- Gjenbruk issuer `tokenx` for arbeidsgiver og `aad` for saksbehandler. Ingen endring av eksisterende tokenvalidering eller caller-liste er nødvendig.
- Kontroller refusjonstilgang på alle operasjoner. Vedleggs-id alene gir aldri tilgang. Diskresjonskodekontroll skal være den samme som for refusjonen.
- Filinnhold og filnavn skal ikke finnes i applikasjonslogger, traces, feilsvar eller metrikklabler. Unngå logging av multipart-kroppen.
- PDF-data og den senere lagrede arkiv-PDF-en inneholder blant annet navn, telefonnummer og kontonummer. Behandle disse som sensitive data på linje med vedleggene. Ikke logg PDF-generatorens forespørsel eller svar, og ikke eksponer journalføringsjobber gjennom vedleggs-API-et.
- Controllerne auditlogger manuelt med eksisterende `AuditLogger` og identitetsregler, basert på den tilgangskontrollerte refusjonen. Test at hendelsen sendes én gang per oppslag, også ved tom eller paginert liste. Ikke legg fødselsnummer i offentlig DTO eller kombiner dette med `@AuditLogging`.
- Bruk parameteriserte databaseoperasjoner. Ikke bruk filnavnet i SQL eller shell-kommandoer.
- Verifiser beskyttelse av database, backup og midlertidige filer i eksisterende plattformoppsett.

Databaseaudit og applikasjonsbrukerens unntak verifiseres gjennom eksisterende kontrollrammeverk for økonomisystemer. Vedleggsleveransen gjenbruker denne kontrollen uten egen markørtest eller endring av auditflagg.

## Nais og CI/CD

Gjenbruk eksisterende Nais-manifest og workflows.

- Behold eksplisitt inbound-policy for `tiltak-refusjon-arbeidsgiver` og `tiltak-refusjon-saksbehandler`.
- Behold eksisterende outbound-regel for `clamav` i `nais-system`. Dokarkiv-tilgang og auth planlegges i den senere integrasjonen.
- Gjenbruk `/internal/actuator/health` og `/internal/actuator/prometheus`.
- Poolstørrelsen er 4. Verifiser kapasitet mot maksimalt replikaantall, rollout-surge og databasens `max_connections`.
- Mål minnebruk og midlertidig disk før ressursendringer foreslås.
- Behold CI-kommandoen `mvn package -B -Dsurefire.useFile=false`. Ingen workflow-endringer eller nye avhengigheter inngår uten særskilt godkjenning.
- Workflowen deployer fra `master` til prod uten å vente på dev-deploy. Følg aktiveringsforutsetningene beskrevet under delleveransene.

## Tester og akseptansekriterier

| Nivå | Hva som skal bevises |
| --- | --- |
| Enhet | PDF-signatur, tom fil, filnavn, eksakt størrelsesgrense, tiltakstypepredikat, krav om vedlegg og permanent endringsregel |
| Service | Bare `OK` gir lagring; virus, timeout og skannefeil gir ingen rader; transaksjonsfeil etter metadata gir ingen delvis lagring; feil ved kølagring kan ikke etterlate en innsendt refusjon av en vedleggstiltakstype uten journalføringsjobb |
| MockMvc | Upload/list/delete, status og feilkode, begge issuere, feil rolle, manglende tilgang og diskresjonskode 6/7 |
| Lesetilgang | Saksbehandler kan liste metadata både før og etter innsending med refusjonstilgang, uten krav om forhåndskontroll og uten nedlasting |
| Database | Byte-for-byte round-trip, fremmednøkler, sletting, paginering og metadataoppslag uten filinnhold; én journalføringsjobb per refusjon og riktige dokumentreferanser |
| Samtidighet | Innsending mot pågående skann, sletting mot innsending, samtidige endringer og utdatert `sistEndret` |
| Synkront svar | Ingen suksessrespons før skann og lagringscommit er ferdige; avvisning endrer ikke `sistEndret`; dummyflyten lagrer ingenting og oppdaterer ikke refusjonen |
| Tiltakstypekontroll | Opplasting til andre tiltakstyper avvises før antivirus, lagring og endring av `sistEndret`. Ukjent refusjons-id kan ikke brukes til å omgå kravet om en eksisterende refusjon. Tiltakstype i klientdata gir ikke støtte |
| Størrelsesmargin | Fil på frontendgrensen godtas med multipart-overhead; backendmarginen fungerer; én byte over backendens filgrense avvises; databasen og skanneren bruker backendgrensen |
| Regresjon | Vanlig, null- og minusbeløpsinnsending låser; senere statuser åpner ikke; eksisterende refusjons-JSON og Kafka-payload er uendret |
| Innsending | Inkluderingstilskudd uten vedlegg avvises, også null-/minusbeløp; med vedlegg får det én journalføringsjobb i status `KLAR` med alle vedleggsreferanser; andre tiltakstyper beholder dagens oppførsel |
| Arkiv-PDF | Relevant dokumentinnhold er stabilt før og etter senere status eller utbetaling, uten utbetalingsdato; lagret PDF gjenbrukes ved nye arkiveringsforsøk; førsteversjonen gjør ingen PDF- eller Dokarkiv-kall |
| Samlet journalføring | PDF og alle vedlegg inngår i samme kall; feil og timeout med ukjent utfall bevarer filinnhold; bekreftet journalføring registreres uten duplikater ved nye forsøk |
| Opprydding | Bekreftet journalføring og prosessen som setter `UTGÅTT` gir sletting av filinnhold, ikke metadata; gjentatt opprydding er trygg; krasj etter journalføring før lokal lagring og etter lokal kvittering før sletting håndteres; uavklart journalføring beskyttes mot utilsiktet sletting |
| Audit og drift | Reell audit for metadataoppslag, også tom liste; ingen filnavn eller bytes i driftslogger; korrekte feilmetrikker og volum etter commit og sletting |
| Ytelsesmetrikker | Svartid og faktisk opplastingsstørrelse registreres med korrekte enheter og uten identifikatorer som metrikklabler |

Bruk syntetiske PDF-er og personopplysninger, og mockede skanneresultater. Gjenbruk `TestData.kt`, `RefusjonApiTest` og `AntivirusClientTest`. Virustester bruker sikre testartefakter, ikke skadevare.

Verifiser `bytea`-mapping og radlåser med PostgreSQL i eksisterende dockercompose-oppsett; H2 er ikke tilstrekkelig. Nye testavhengigheter krever særskilt godkjenning.

Lasttest samtidige filer på backendens maksimalstørrelse, langsom skanner, full kapasitet og mange vedlegg. Mål minnetopp, svartid, databasebelastning og opprydding. Frontend-flyten må prøves separat før aktivering.

## Observerbarhet

| Måling | Krav |
| --- | --- |
| Opplastingsresultat | Counter med faste verdier for vellykket opplasting, ugyldig fil, størrelsesavvisning, virus, skannefeil, lås, full kapasitet og lagringsfeil. Tell ett resultat per forsøk. Behold skannerens eksisterende metrikk separat. |
| Svartid og filstørrelse | Histogrammer fra delleveranse 1. Svartid inkluderer validering, skann og lagringscommit. Filstørrelse måles i byte når den er kjent, ikke som null ved tidlig avvisning. |
| Lagret filvolum | Periodisk databasesum for metadata som har en innholdsrad. Ikke hent filbytes eller summer samme databaseverdi over flere pods. Dummy-id-er teller ikke. |
| Databasekapasitet | Fysisk diskbruk og ledig kapasitet, som også omfatter journalføringsjobber og arkiv-PDF-er. `diskAutoresizeLimit: 60` setter en grense for automatisk vekst. |
| Journalføringskø | Antall journalføringsjobber i status `KLAR` og alder på eldste køelement. Etter at bakgrunnsjobben innføres: PDF-feil, arkiveringsfeil og manglende fremdrift. Ubehandlet kø er forventet i førsteversjonen. |
| Opprydding | Antall slettede innholdsrader og frigjorte filbytes, fordelt på bekreftet journalføring og utgått refusjon, samt feil og ventende opprydding. Slettede filbytes er ikke det samme som umiddelbart redusert fysisk databasevolum. |

Metrikklabler skal ikke inneholde filnavn, refusjons-id eller brukeridentitet. Ingressavvisninger må følges i ingressmetrikker. Avtal alarmgrenser før produksjon, og bruk målingene til å vurdere kapasitet og filgrenser sammen med frontend, database, antivirus og ingress.

## Senere Dokarkiv-integrasjon

Den planlagte bakgrunnsjobben følger [ADR-002](adr/ADR-002-asynkron-journalforing-med-databaseko.md):

1. Hente en avgrenset mengde klare journalføringsjobber og sikre at flere pods ikke behandler samme køelement samtidig. Gjenbruk Spring `@Scheduled` og ShedLock, supplert med varig behandlingsstatus og håndtering av avbrudd.
2. Hente allerede lagret arkiv-PDF, eller generere den fra refusjonen uten utbetalingsdato hvis journalføringsjobben ikke har en PDF ennå. Lagre dokumentet varig før Dokarkiv-kallet. Gjenbruk den lagrede PDF-en ved nye arkiveringsforsøk.
3. Sende refusjons-PDF-en og alle tilknyttede vedlegg i ett samlet journalføringskall. Vi bruker ikke det separate filopplastings-API-et. Målet er én transaksjon i Dokarkiv; konkrete garantier og kvittering for hele dokumentpakken må verifiseres mot kontrakten.
4. Lagre bekreftet journalføring og journalpost-id før opprydding. Ukjent utfall, for eksempel timeout etter at Dokarkiv kan ha mottatt dokumentene, må avklares eller håndteres uten duplikater. Innhold beholdes inntil journalføringen er bekreftet. Ferdigstatus avklares sammen med ekstern oppgaveopprettelse.

Dokarkiv-integrasjonen skal også opprette en ekstern etterkontrolloppgave. Mottaker, metadata, auth, tidspunkt, kvittering og ferdigstatus ved delvis suksess avklares i delleveranse 10. Tester må dekke avbrudd og nye forsøk uten duplikatarkivering eller duplikatoppgaver, også etter ekstern suksess før lokal kvittering er lagret.

### Opprydding av mellomlagret filinnhold

Opprydding inngår i delleveranse 12 og skal være på plass før produksjonsaktivering:

- Etter bekreftet journalføring slettes mellomlagret vedleggsinnhold og arkiv-PDF. Kvitteringen må dekke PDF og alle vedlegg; journalpost-id alene er ikke tilstrekkelig. Filnavn, type, størrelse og journalpostreferanser beholdes.
- Opprydding knyttes til prosessen som setter refusjonen til `UTGÅTT`. Denne prosessen rydder mellomlagret filinnhold og beholder metadata, fremfor at en separat oppryddingsjobb vurderer refusjonsfristen.
- Dersom en utgått refusjon har en uavklart journalføringsjobb, skal opprydding ikke slette grunnlaget for journalføring før tilfellet er avklart. Samordne også med en opplasting som venter på skanneresultat.

Ved opprydding etter journalføring må bekreftelsen og nødvendig lokal kvittering være lagret før filinnhold slettes. Opprydding må tåle omstart og gjentatte forsøk. Feil ved sletting skal kunne håndteres uten å journalføre på nytt. Ekstern etterkontrolloppgave kan ha separat fremdrift. Avklar hvilke metadata og referanser den krever, slik at opprettelsen ikke avhenger av filinnhold som allerede er slettet.

Sletting av innhold endrer ikke lagret originalstørrelse i metadata. Volummetrikken teller bare vedlegg som fortsatt har innholdsrader. Bevarte metadata kan inneholde personopplysninger. Oppbevaring av metadata avklares separat.

## Innføring, rollback og kontroll etter deploy

1. Verifiser tiltakstypekontroll, filgrenser og skannekapasitet før testing i delt miljø, og upstream-sperren før deploy av uferdig funksjonalitet til prod.
2. Legg til karakteriseringstester for innsendingsflytene før de berøres. Implementer nye migrasjoner, vedleggskrav og atomisk opprettelse av journalføringsjobb i avgrensede endringer.
3. Bygg og test med CI-kommandoen. Verifiser i tillegg mot PostgreSQL og faktisk ClamAV med syntetiske data.
4. Verifiser i dev at journalføringsjobbene blir liggende i `KLAR` med refusjons- og vedleggsreferanser, uten PDF. Labs bruker H2 og erstatter ikke PostgreSQL-kontrollen.
5. Implementer og verifiser bakgrunnsjobben for PDF-generering og samlet journalføring, samt opprydding etter bekreftelse og ved utgått refusjon. Test at eksisterende journalføringsjobber kan behandles.
6. Full produksjonssetting skjer først når journalføring og opprydding er på plass. Frontend må håndtere metadata og låsing, forklare vedleggskravet og at brukeren må laste opp på nytt ved feil.

Ved rollback beholdes vedlegg og journalføringsjobber. Ikke dropp tabeller eller rediger migrasjoner. Stans berørte skriveoperasjoner før en versjon uten vedleggskrav, låsing eller kølagring tas i bruk. Bakgrunnsjobben kan stanses uten å slette køen.

Kontroll etter deploy:

- Last opp en syntetisk PDF og kontroller metadata og bytes i databasen.
- Bekreft at avviste og feilskannede filer ikke gir lagrede rader.
- Slett før innsending og kontroller at begge rader forsvinner og volumet oppdateres.
- Bekreft at inkluderingstilskudd uten vedlegg ikke kan sendes inn og ikke gir journalføringsjobb.
- Send inn med godkjent vedlegg og bekreft permanent sperre for opplasting og sletting, samt nøyaktig én journalføringsjobb i status `KLAR` med refusjonsreferanse og alle vedleggsreferanser.
- Bekreft at førsteversjonen ikke genererer PDF eller behandler køen. Når PDF-delleveransen finnes, verifiser at utbetalingsdato utelates og lagret PDF gjenbrukes ved nye arkiveringsforsøk.
- Bekreft metadataoppslag for begge roller før og etter innsending, og 403 ved manglende tilgang.
- Kontroller at ingen nye endpoints kan returnere filinnhold.
- Verifiser manuell tilgangsaudit og metrikker, og fravær av filnavn og bytes i applikasjonslogger og traces.
- Bekreft at refusjoner av vedleggstiltakstype ikke opprettes i prod under delleveransene, og at andre tiltakstyper avvises uten antiviruskall eller lagring.
- Kontroller målinger for svartid og filstørrelse med syntetiske filer av kjent størrelse.
- Etter at opprydding er implementert, bekreft at journalført dokumentpakke ikke lenger har mellomlagret filinnhold, men beholder metadata og journalpostreferanser.
- Verifiser at prosessen som setter refusjonen til `UTGÅTT`, rydder mellomlagret filinnhold og beholder metadata.

## Åpne avklaringer før arkivering og produksjon

- Verifisere korrekt arkiv-PDF og stabilt relevant grunnlag etter innsending, uten utbetalingsdato. Utregning for inkluderingstilskudd håndteres i en egen oppgave.
- Verifisere Dokarkiv-kontrakten for samlet journalføringskall, auth, kvittering for hele dokumentpakken og ekstern etterkontrolloppgave.
- Sikre nye forsøk uten duplikatarkivering eller duplikatopprettelse av ekstern oppgave, også ved delvis suksess og avbrudd.
- Detaljere opprydding etter bekreftet journalføring og i prosessen som setter `UTGÅTT`, inkludert håndtering av ukjent journalføringsutfall og ekstern etterkontrolloppgave. Avklare oppbevaring av bevarte metadata.
- Verifisere kapasitet og den samlede brukerflyten før aktivering.

# ADR-002: Asynkron arkivering gjennom en varig databaseoppgave

Dato: 2026-12-07.

Status: Godkjent som avgrenset arkitekturbeslutning i planarbeidet. Ikke en godkjenning av Dokarkiv-kontrakten eller produksjonsaktivering.

Beslutningstakere: team Tiltak.

## Kontekst

Innsendte refusjoner av tiltakstyper med vedleggsstøtte skal arkiveres med en generert refusjons-PDF og alle vedleggene. Først gjelder dette inkluderingstilskudd. Filene mellomlagres som beskrevet i [ADR-001](ADR-001-mellomlagring-av-refusjonsvedlegg.md).

PDF-generering og Dokarkiv-overføring er eksterne operasjoner som kan feile eller ta tid. Refusjonsinnsending skal ikke være avhengig av at disse tjenestene svarer, men en vellykket innsending må etterlate et varig grunnlag for senere arkivering.

Tjenesten bruker allerede databasetransaksjoner og Spring `@Scheduled` med ShedLock. Manuell godkjenning, nullbeløpsgodkjenning og automatisk innsending er separate kodeveier. Repoet har foreløpig ingen arkiveringsoppgavetabell.

## Beslutning

Vi oppretter én varig, teknisk arkiveringsoppgave i PostgreSQL i samme transaksjon som innsendingen av en refusjon med vedleggsstøtte.

Oppgaven refererer til refusjonen og alle godkjente, lagrede vedlegg ved innsending. Vedleggene låses permanent. Hvis oppgaven eller dokumentreferansene ikke kan lagres, rulles også innsendingen tilbake. Kravet gjelder relevante innsendingsveier, inkludert null- og minusbeløp. Øvrige tiltakstyper beholder dagens oppførsel.

En senere scheduled jobb behandler oppgavene. Førsteversjonen kan opprette komplette oppgaver i status `KLAR` uten å kjøre noen behandlingsjobb. Vi gjør ingen PDF- eller Dokarkiv-kall under refusjonsinnsendingen. Full produksjonssetting krever at behandlingen er implementert og verifisert. Denne ADR-en godkjenner heller ikke produksjonsaktivering av mellomversjoner uten behandling.

### PDF og dokumentpakke

Når oppgaven behandles, genererer jobben refusjons-PDF fra refusjonens grunnlag, uten utbetalingstidspunkt. Vi lagrer ikke et separat snapshot av PDF-data ved innsending. Forutsetningen er at relevant grunnlag er stabilt etter innsending. Dette må bevises i tester før arkiv-PDF-en godkjennes.

En vellykket generert PDF lagres varig før Dokarkiv-kallet. Senere arkiveringsforsøk gjenbruker samme PDF-bytes. PDF-feil før et dokument er lagret kan føre til nytt genereringsforsøk. Senere utbetaling skal ikke føre til ny PDF eller oppdatering av Dokarkiv.

Refusjons-PDF og alle refererte vedlegg sendes samlet som dokumentpakke. Journalpost-id og arkivkvittering lagres ved bekreftet arkivering. Eksterne kall skal ikke holde innsendingens transaksjon eller radlås åpen.

## Alternativer vurdert

| Alternativ | Fordeler | Ulemper og vurdering |
| --- | --- | --- |
| Varig databaseoppgave (valgt) | Oppgave og innsending kan lagres atomisk. Køen overlever omstart, og behandling kan innføres etter oppgaveopprettelsen. | Krever oppgavestatus, overvåking, håndtering av avbrudd og beskyttelse mot duplikater. |
| Synkron PDF-generering og Dokarkiv-overføring ved innsending | Innsendingskallet kan vente på arkivkvitteringen. | Binder innsending til eksterne tjenesters svartid og tilgjengelighet. En databasetransaksjon gjør ikke Dokarkiv-kallet atomisk med lokal lagring. |
| Starte arkivering etter commit uten varig oppgave | Færre tabeller og ingen kø som må forvaltes. | Prosessfeil kan etterlate en innsendt refusjon uten arkivering eller varig registrering av gjenstående arbeid. |
| Ikke innføre arkivering | Ingen ny jobb eller integrasjon. | Oppfyller ikke den planlagte flyten for dokumentasjon og etterkontroll før full produksjonssetting. |

## Vurderinger

| Perspektiv | Vurdering og grunnlag |
| --- | --- |
| Arkitektur | Oppgaveopprettelse er atomisk med innsending, mens eksterne operasjoner er skilt ut. Dette gjenbruker eksisterende database og mønsteret for scheduled jobber uten nye Kafka-topics. Oppgaven skal ikke opprettes først etter commit. |
| Sikkerhet og personvern | PDF og vedlegg kan inneholde sensitive personopplysninger. De skal ikke logges eller eksponeres gjennom oppgave-API-er. Auth og nødvendige metadata til Dokarkiv og det eksterne oppgavesystemet er ikke valgt; de må følge verifisert kontrakt før integrasjonen aktiveres. |
| Plattform | Spring `@Scheduled` og ShedLock gjenbrukes. ShedLock alene sikrer ikke varig fremdrift eller fravær av duplikater. Kølengde, eldste oppgave og behandlingsfeil må overvåkes. Runtime-oppførselen er ikke testet i planarbeidet. |
| Migrasjon og endringssikkerhet | Oppgaveopprettelse og behandling kan innføres hver for seg. Tidligere opprettede `KLAR`-oppgaver må kunne behandles av den senere jobben. Unik refusjonskobling og transaksjonstester skal hindre duplikatoppgaver og delvis innsending. Rollback må bevare køen og ikke tillate innsending uten nødvendig oppgaveopprettelse. |
| Brukeropplevelse | Arbeidsgiver slipper å vente på PDF-generering og arkivering ved innsending. Saksbehandler utfører etterkontroll senere i eget tempo. Innsendingskvittering er ikke arkivkvittering eller godkjenning av utgiftene. Flyten er vurdert som plan; ingen frontend eller ekstern oppgaveliste er prøvd. |

## Konsekvenser og åpne integrasjonsvalg

Arkivering skjer etter innsending, og køen kan vokse når en avhengighet er utilgjengelig. Løsningen må tåle feil både før og etter eksterne tjenester har mottatt dokumentene. Det må skilles mellom nye forsøk som er trygge og forsøk som ellers kan opprette duplikater.

Den tekniske arkiveringsoppgaven er ikke saksbehandlerens kontrolloppgave. Den senere Dokarkiv-integrasjonen skal også opprette sak/oppgave i et eksternt system for etterkontroll. Mottaker, metadata, auth, tidspunkt, kvittering og ferdigstatus ved delvis suksess avklares i integrasjonsleveransen. Denne ADR-en velger ingen konkret kontrakt eller idempotensmekanisme.

Uten PDF-datasnapshot er dokumentets riktighet avhengig av stabilt grunnlag frem til første generering. Mapperens nullbeløpsgren og senere statusendringer må testes. Utregning for inkluderingstilskudd er en separat oppgave; den blokkerer ikke oppgaveopprettelse, men PDF-innholdet må verifiseres før arkivering.

Etterkontroll blokkerer ikke utbetaling. Beløpsgrenser og vurdering av økonomisk risiko ligger utenfor denne beslutningen. Lokal oppbevaring og eventuell sletting av vedlegg og arkiv-PDF etter bekreftet arkivering må dokumenteres før produksjon.

Aktiveringssperre, størrelsesgrenser, tabellfelter og batchrekkefølge beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md). Uavklarte revisjoner og produksjonsdetaljer godkjennes ikke gjennom denne ADR-en.

## Aksjonspunkter

- [ ] Team Tiltak implementerer unik oppgave per refusjon, dokumentreferanser og atomisk opprettelse i alle relevante innsendingsveier.
- [ ] Team Tiltak tester rollback ved oppgavefeil og samtidig innsending, opplasting og sletting.
- [ ] Team Tiltak verifiserer stabilt PDF-innhold uten utbetalingsdato og varig gjenbruk av PDF ved nye arkiveringsforsøk.
- [ ] Team Tiltak avklarer Dokarkiv-kontrakt og opprettelse av sak eller oppgave i eksternt system med integrasjonseierne før behandling implementeres.
- [ ] Team Tiltak spesifiserer og tester varig status, avbrutt behandling og delvis suksess uten duplikatarkivering eller duplikatoppgaver.
- [ ] Team Tiltak etablerer kø- og feilmetrikker og verifiserer at eksisterende `KLAR`-oppgaver behandles før produksjonsaktivering.

## Grunnlag

- [Arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md), særlig avsnittene om innsending, arkiveringsoppgave, PDF og etterkontroll.
- [RefusjonService](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/refusjon/RefusjonService.kt).
- [RefusjonTilPDFMapper](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/dokgen/RefusjonTilPDFMapper.kt).
- [StatusJobb](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/refusjon/StatusJobb.kt) og [ShedLockConfiguration](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/ShedLockConfiguration.kt).

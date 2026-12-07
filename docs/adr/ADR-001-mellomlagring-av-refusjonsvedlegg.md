# ADR-001: Mellomlagring av refusjonsvedlegg i PostgreSQL

Dato: 2026-12-07.

Status: Godkjent som avgrenset arkitekturbeslutning i planarbeidet. Ikke en produksjonsgodkjenning.

Beslutningstakere: team Tiltak.

## Kontekst

Arbeidsgiver skal kunne laste opp vedlegg til en refusjon og slette dem før innsending. Vedleggene er ment for kvitteringer, men både innhold og filnavn kan inneholde sensitive personopplysninger. En påbegynt refusjon blir ikke nødvendigvis sendt inn.

Teamet opplyser at Dokarkiv støtter umiddelbar opplasting av vedlegg. Det er derimot ikke avklart om vi kan bestille sletting av disse vedleggene. Tidlig overføring kan derfor etterlate filer som aldri blir tilknyttet et dokument, også når arbeidsgiver har slettet vedlegget fra refusjonsutkastet. Dokarkivs slettemuligheter er ikke verifisert i planarbeidet.

Tjenesten har allerede PostgreSQL på Nais, men ingen eksisterende objektlagring for vedlegg. Ved innsending skal vedleggene låses. Senere skal de arkiveres sammen med en generert PDF av refusjonen.

## Beslutning

Vi mellomlagrer vedlegg i eksisterende PostgreSQL-database frem til arkivering, fremfor å sende dem til Dokarkiv når arbeidsgiver laster dem opp.

Opplastingskallet er synkront og venter på filvalidering, virusskann og lagringscommit. Bare filer med godkjent skanneresultat lagres. Metadata og rå filbytes lagres atomisk i separate tabeller. Filinnhold lagres som PostgreSQL-typen `bytea`. Metadataoppslag skal ikke hente filinnhold.

Arbeidsgiver kan slette vedlegg før innsending. Innsending låser vedleggene permanent. Arbeidsgiver og saksbehandler kan liste metadata med eksisterende refusjonstilgang, men får ingen nedlasting i denne leveransen.

Overføring til Dokarkiv skjer etter innsending gjennom oppgaven beskrevet i [ADR-002](ADR-002-asynkron-arkivering-av-refusjoner.md). Lokal sletting etter bekreftet arkivering avklares separat. Mellomlagring er ikke en beslutning om ubegrenset oppbevaring av lokale kopier.

## Alternativer vurdert

| Alternativ | Fordeler | Ulemper og vurdering |
| --- | --- | --- |
| PostgreSQL-mellomlagring (valgt) | Gjenbruker eksisterende infrastruktur. Gir transaksjoner og kontroll over sletting av utkastvedlegg. | Øker database-, WAL- og backupvolum. Vi må håndtere minnebruk og lokal oppbevaring. |
| Objektlagring | Holder filinnhold utenfor databasen og reduserer veksten i database-, WAL- og backupvolum. | Kodebasen har ingen eksisterende infrastruktur eller integrasjon for denne typen lagring. Alternativet krever nye lagringsressurser og kode for lagring, tilgang og sletting. Vi velger det derfor bort nå. |
| Direkte opplasting til Dokarkiv | Kan fjerne behovet for lokal mellomlagring av opplastede filer. | Slettemuligheter og livsløpet for ubrukte vedlegg er uavklart. Oppfyller ikke sikkert behovet for sletting før innsending. |
| Ikke innføre vedleggsstøtte | Ingen ny lagring eller integrasjon. | Arbeidsgiver kan ikke levere dokumentasjonen som den nye refusjonsflyten krever. |

Objektlagring ble omtalt som S3 i vurderingen. [Nais-dokumentasjonen](https://docs.nais.io/persistence/) beskriver derimot [Google Cloud Storage (GCS)](https://docs.nais.io/persistence/buckets/) som objektlagring på GCP. Begrunnelsen for å velge bort objektlagring er manglende eksisterende infrastruktur og integrasjon i denne kodebasen, ikke manglende plattformstøtte.

## Vurderinger

| Perspektiv | Vurdering og grunnlag |
| --- | --- |
| Arkitektur | Eksisterende PostgreSQL gjenbrukes. Separate metadata- og innholdstabeller avgrenser lesing av store filer. Valget kan revurderes uavhengig av hvordan arkiveringsjobben kjøres. |
| Sikkerhet og personvern | Eksisterende TokenX-/Entra ID-flyt og refusjonstilgang gjenbrukes, inkludert diskresjonskodekontroll. Dokumenter og filnavn skal ikke logges. Metadataoppslag får manuell audit gjennom eksisterende `AuditLogger`. Databaseaudit og applikasjonsbrukerens unntak håndteres i eksisterende kontrollrammeverk for økonomisystemer. Dette er ikke etterprøvd i planarbeidet. |
| Plattform | `.nais/nais.yml` angir PostgreSQL 16 og utgående tilgang til ClamAV i `nais-system`. Antivirusklienten bruker `ByteArray`, så filgrense og begrenset skannekapasitet er nødvendig. Filstørrelse, svartid og samlet lagringsvolum må måles. Tilgang i kjørende miljø, last og kapasitet er ikke verifisert i planarbeidet. |
| Migrasjon og endringssikkerhet | Dette er en ny vedleggsflyt, ikke flytting av eksisterende filer. Nye Flyway-migrasjoner skal ikke endre eksisterende API- eller Kafka-payloads. PostgreSQL-tester må bevise binærmapping og atomisk lagring. Rollback må bevare lagrede vedlegg og hindre at uferdig innsendingsflyt aktiveres. |
| Brukeropplevelse | Synkront svar bekrefter ferdig lagring, ikke bare mottak. Sletting før innsending er mulig uten å avhenge av Dokarkivs slettemuligheter. Virus eller skannefeil krever ny opplasting. Arbeidsflyten er vurdert som plan; ingen frontend er prøvd. |

## Konsekvenser og avgrensninger

Vi beholder kontroll over vedlegg mens refusjonen er et utkast, men tar ansvar for kapasitet, tilgangsstyring og oppbevaring i egen database. Ingen grense på antall vedlegg er avtalt nå. Filgrensen begrenser ikke total lagringsvekst.

Validering og antivirus beviser ikke at kvitteringer er ekte eller at utgifter er berettigede. Etterkontroll og beløpsgrenser er separate oppgaver. Denne beslutningen godkjenner ikke finansiell risikotoleranse eller produksjonsaktivering.

Tiltakstypekontroll, eksakte størrelsesgrenser og utviklingsbatcher beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md). De siste revisjonene av aktiveringssperre og størrelsesmargin er ikke godkjent gjennom denne ADR-en.

Valget kan revurderes hvis Dokarkiv får et dokumentert livsløp for midlertidige vedlegg, inkludert sletting, eller dersom målt databasevekst tilsier en annen lagringsløsning.

## Aksjonspunkter

- [ ] Team Tiltak implementerer skann før lagring, separate tabeller og PostgreSQL-tester for uendret filinnhold ved lagring og lesing, samt atomisk sletting.
- [ ] Team Tiltak tester refusjonstilgang og permanent lås, inkludert samtidig opplasting, sletting og innsending.
- [ ] Team Tiltak etablerer filgrenser, begrenset skannekapasitet og metrikker for svartid, filstørrelse og lagringsvolum.
- [ ] Team Tiltak dokumenterer håndtering av lokale kopier som ikke lenger trengs, også for refusjoner som aldri sendes inn.
- [ ] Team Tiltak verifiserer Dokarkivs kontrakt i den senere integrasjonen og vurderer beslutningen på nytt hvis slettemulighetene endrer forutsetningene.

## Grunnlag

- [Arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md), særlig avsnittene om mellomlagring, tilgang, sikkerhet og kontrollrammeverket.
- [AntivirusClient](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/antivirus/AntivirusClient.kt).
- [Nais-manifestet](../../.nais/nais.yml).
- [AuditLoggingAspect](../../src/main/kotlin/no/nav/arbeidsgiver/tiltakrefusjon/audit/AuditLoggingAspect.kt).

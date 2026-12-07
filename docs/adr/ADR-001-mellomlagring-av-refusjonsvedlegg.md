# ADR-001: Mellomlagring av refusjonsvedlegg i PostgreSQL

Dato: 2026-12-07.

Status: Godkjent arkitekturbeslutning. Produksjonsaktivering krever verifikasjon av den samlede løsningen.

Beslutningstakere: Team Tiltak.

## Kontekst

Arbeidsgiver skal kunne laste opp vedlegg til en refusjon og slette dem før innsending. Vedleggene er ment for kvitteringer, men både innhold og filnavn kan inneholde sensitive personopplysninger. En påbegynt refusjon blir ikke nødvendigvis sendt inn.

Dokarkiv støtter umiddelbar opplasting av vedlegg, men sletting av opplastede filer som ikke er knyttet til en journalpost er uavklart. Tidlig overføring kan derfor etterlate ubrukte filer når arbeidsgiver sletter et vedlegg eller aldri sender inn refusjonen.

`tiltak-refusjon-api` har PostgreSQL på Nais, men ingen eksisterende integrasjon for objektlagring.

## Beslutning

Vi mellomlagrer vedlegg i eksisterende PostgreSQL-database frem til arkivering, fremfor å sende dem til Dokarkiv når arbeidsgiver laster dem opp.

Opplastingskallet venter på filvalidering, virusskann og lagringscommit. Metadata og rå filbytes lagres atomisk i separate tabeller. Filinnhold lagres som `bytea`, og metadataoppslag skal ikke hente filinnhold.

Arbeidsgiver kan slette vedlegg før innsending. Innsending låser vedleggene permanent. Arbeidsgiver og saksbehandler kan liste metadata med eksisterende refusjonstilgang; nedlasting er ikke del av leveransen.

Overføring til Dokarkiv skjer etter innsending gjennom en journalføringsjobb i databasekøen beskrevet i [ADR-002](ADR-002-asynkron-arkivering-av-refusjoner.md).

## Alternativer vurdert

| Alternativ | Fordeler | Ulemper og vurdering |
| --- | --- | --- |
| PostgreSQL-mellomlagring (valgt) | Gjenbruker eksisterende infrastruktur. Gir transaksjoner og kontroll over sletting av utkastvedlegg. | Øker database-, WAL- og backupvolum. Vi må håndtere minnebruk og lokal oppbevaring. |
| [Objektlagring](https://docs.nais.io/persistence/buckets/) | Holder filinnhold utenfor databasen og reduserer veksten i database-, WAL- og backupvolum. | Krever lagringsressurser og kodeintegrasjon som ikke finnes i kodebasen i dag. |
| Direkte opplasting til Dokarkiv | Kan fjerne behovet for lokal mellomlagring av opplastede filer. | Slettemuligheter og livsløpet for ubrukte vedlegg er uavklart. Oppfyller ikke sikkert behovet for sletting før innsending. |

## Konsekvenser

- Arbeidsgiver får bekreftet lagring i opplastingskallet og kan slette utkastvedlegg uten å avhenge av Dokarkivs slettemuligheter.
- Vi må håndtere databasevekst, skannekapasitet og oppbevaring av potensielt sensitive filer. Filgrensen begrenser ikke total lagringsvekst.
- Eksisterende refusjonstilgang og audit gjenbrukes. Filinnhold og filnavn skal ikke havne i driftslogger.
- Ny lagring krever migrasjoner og PostgreSQL-tester. Rollback må bevare vedlegg og ikke åpne en uferdig innsendingsflyt.

Oppbevaring og sletting av lokale kopier avklares både for arkiverte dokumenter og refusjoner som aldri sendes inn. Validering og antivirus er ikke kontroll av om utgiftene er berettigede.

Gjennomføring, sikkerhetskontroller og foreslåtte filgrenser beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md).

Valget kan revurderes hvis Dokarkiv får et dokumentert livsløp for midlertidige vedlegg, inkludert sletting, eller dersom målt databasevekst tilsier en annen lagringsløsning.

## Aksjonspunkter

- [ ] Team Tiltak implementerer og verifiserer lagringsflyten etter arbeidsdokumentets delleveranser.
- [ ] Team Tiltak avklarer oppbevaring og sletting av lokale kopier.
- [ ] Team Tiltak avklarer Dokarkivs livsløp for ubrukte dokumentfiler før eventuell revurdering av lagringsvalget.

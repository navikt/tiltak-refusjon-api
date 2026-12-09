# ADR-001: Mellomlagring av refusjonsvedlegg i PostgreSQL

Dato: 2026-12-07.

Sist oppdatert: 2026-12-09.

Status: Godkjent arkitekturbeslutning. Produksjonsaktivering krever verifikasjon av den samlede løsningen.

Beslutningstakere: Team Tiltak.

## Kontekst

Arbeidsgiver skal kunne laste opp vedlegg til en refusjon og slette dem før innsending. Vedleggene er ment for kvitteringer, men både innhold og filnavn kan inneholde sensitive personopplysninger. En påbegynt refusjon blir ikke nødvendigvis sendt inn.

Teamet bak Dokarkiv opplyser at det separate filopplastings-API-et er under utvikling. De planlegger automatisk sletting etter 30 dager av dokumentfiler som ikke er knyttet til et dokument.

Refusjonsfrister kan utsettes til tre måneder. Direkte opplasting ville derfor kreve håndtering av at filer blir slettet før innsending, og at arbeidsgiver må laste dem opp på nytt. Muligheten for å bestille sletting når arbeidsgiver fjerner et utkastvedlegg er fortsatt uavklart.

`tiltak-refusjon-api` har PostgreSQL på Nais, men ingen eksisterende integrasjon for objektlagring.

## Beslutning

Vi mellomlagrer vedlegg i eksisterende PostgreSQL-database frem til arkivering, fremfor å sende dem til Dokarkiv når arbeidsgiver laster dem opp.

Opplastingskallet venter på filvalidering, virusskann og lagringscommit. Metadata og rå filbytes lagres atomisk i separate tabeller. Filinnhold lagres som `bytea`, og metadataoppslag skal ikke hente filinnhold.

Arbeidsgiver kan slette vedlegg før innsending. Innsending låser vedleggene permanent. Arbeidsgiver og saksbehandler kan liste metadata med eksisterende refusjonstilgang; nedlasting er ikke del av leveransen.

Overføring til Dokarkiv skjer etter innsending gjennom en journalføringsjobb i databasekøen beskrevet i [ADR-002](ADR-002-asynkron-journalforing-med-databaseko.md).

Etter bekreftet journalføring av PDF og alle vedlegg sletter vi mellomlagret filinnhold, inkludert arkiv-PDF-en, og beholder metadata og journalpostreferanser. Prosessen som setter refusjonen til `UTGÅTT`, rydder også mellomlagret filinnhold og beholder metadata.

## Alternativer vurdert

| Alternativ | Fordeler | Ulemper og vurdering |
| --- | --- | --- |
| PostgreSQL-mellomlagring (valgt) | Gjenbruker eksisterende infrastruktur. Gir transaksjoner og kontroll over sletting av utkastvedlegg. | Øker database-, WAL- og backupvolum. Vi må håndtere minnebruk og oppbevaring av mellomlagret filinnhold. |
| [Objektlagring](https://docs.nais.io/persistence/buckets/) | Holder filinnhold utenfor databasen og reduserer veksten i database-, WAL- og backupvolum. | Krever lagringsressurser og kodeintegrasjon som ikke finnes i kodebasen i dag. |
| Direkte opplasting til Dokarkiv | Kan fjerne behovet for mellomlagring i `tiltak-refusjon-api`. | Filopplastings-API-et er under utvikling. Planlagt 30-dagersopprydding er kortere enn utsatt refusjonsfrist og kan kreve ny opplasting fra arbeidsgiver. Sletting på bestilling er uavklart. |

## Konsekvenser

- Arbeidsgiver får bekreftet lagring i opplastingskallet og kan slette utkastvedlegg uten å avhenge av Dokarkivs slettemuligheter.
- Vi må håndtere databasevekst, skannekapasitet og oppbevaring av potensielt sensitive filer. Filgrensen begrenser ikke total lagringsvekst.
- Eksisterende refusjonstilgang og audit gjenbrukes. Filinnhold og filnavn skal ikke havne i driftslogger.
- Ny lagring krever migrasjoner og PostgreSQL-tester. Rollback må bevare vedlegg og ikke åpne en uferdig innsendingsflyt.

Opprydding blir en del av løsningen, ikke en valgfri senere forbedring. Metadata beholdes selv om mellomlagret filinnhold slettes. Oppbevaring av metadata avklares separat. Validering og antivirus er ikke kontroll av om utgiftene er berettigede.

Gjennomføring, sikkerhetskontroller og foreslåtte filgrenser beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md).

Valget kan revurderes hvis Dokarkiv får et dokumentert livsløp som dekker refusjonsfristene og sletting av utkastvedlegg, eller dersom målt databasevekst tilsier en annen lagringsløsning.

## Aksjonspunkter

- [ ] Team Tiltak implementerer og verifiserer lagringsflyten etter arbeidsdokumentets delleveranser.
- [ ] Team Tiltak implementerer opprydding av mellomlagret filinnhold etter bekreftet journalføring og som del av prosessen som setter refusjonen til `UTGÅTT`, med bevarte metadata.
- [ ] Team Tiltak avklarer Dokarkivs livsløp for ubrukte dokumentfiler før eventuell revurdering av lagringsvalget.

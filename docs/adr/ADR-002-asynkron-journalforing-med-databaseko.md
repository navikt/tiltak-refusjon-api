# ADR-002: Asynkron journalføring med databasekø

Dato: 2026-12-07.

Sist oppdatert: 2026-12-09.

Status: Godkjent arkitekturbeslutning. Integrasjonskontrakt og produksjonsaktivering avklares separat.

Beslutningstakere: Team Tiltak.

## Kontekst

Innsendte refusjoner av tiltakstyper med vedleggsstøtte skal arkiveres med en generert refusjons-PDF og alle vedleggene. Først gjelder dette inkluderingstilskudd. Filene mellomlagres som beskrevet i [ADR-001](ADR-001-mellomlagring-av-refusjonsvedlegg.md).

PDF-generering og Dokarkiv-overføring er eksterne operasjoner som kan feile eller ta tid. Refusjonsinnsending skal ikke være avhengig av at disse tjenestene svarer, men en vellykket innsending må etterlate et varig grunnlag for senere arkivering.

`tiltak-refusjon-api` bruker allerede databasetransaksjoner og Spring `@Scheduled` med ShedLock.

## Beslutning

Ved innsending oppretter `tiltak-refusjon-api` én journalføringsjobb i PostgreSQL, i samme transaksjon som refusjonen sendes inn. Journalføringsjobben er et køelement som venter på behandling, ikke en saksbehandleroppgave.

Journalføringsjobben refererer til refusjonen og alle godkjente, lagrede vedlegg ved innsending. Vedleggene låses permanent. Hvis journalføringsjobben eller dokumentreferansene ikke kan lagres, rulles også innsendingen tilbake. Kravet gjelder tiltakstyper med vedleggsstøtte og relevante innsendingsveier, inkludert null- og minusbeløp. Øvrige tiltakstyper beholder dagens oppførsel.

En planlagt bakgrunnsjobb med `@Scheduled` henter journalføringsjobber fra køen og behandler dem utenfor innsendingstransaksjonen. Førsteversjonen kan opprette journalføringsjobber i status `KLAR` uten behandling i dev. Hele arkiveringsflyten må være verifisert før produksjonsaktivering.

### PDF og dokumentpakke

Når en journalføringsjobb behandles, genererer bakgrunnsjobben refusjons-PDF fra refusjonens grunnlag, uten utbetalingstidspunkt. Vi lagrer ikke et separat snapshot av PDF-data ved innsending. Forutsetningen er at relevant grunnlag er stabilt etter innsending. Dette må bevises i tester før arkiv-PDF-en godkjennes.

Arkiv-PDF-en mellomlagres i databasen før Dokarkiv-kallet og gjenbrukes ved nye forsøk. PDF-feil før et dokument er lagret kan føre til nytt genereringsforsøk. Når refusjonen blir utbetalt genereres ikke ny PDF, og Dokarkiv skal ikke oppdateres.

Vi bruker Dokarkivs API for å sende refusjons-PDF og alle vedlegg i ett samlet journalføringskall, fremfor separat filopplasting og senere tilknytning. Målet er at Dokarkiv behandler dokumentpakken som én transaksjon. De konkrete garantiene verifiseres mot integrasjonskontrakten før implementering. Eksterne kall skal ikke holde innsendingens transaksjon eller radlås åpen.

Etter bekreftet journalføring lagres journalpost-id og kvittering som dekker hele dokumentpakken. Deretter slettes mellomlagret filinnhold, inkludert arkiv-PDF-en, mens metadata og journalpostreferanser beholdes. Feil eller ukjent utfall gir ikke grunnlag for sletting. Timeout kan bety at journalføringen lyktes selv om svaret mangler; nye forsøk må fortsatt håndteres uten duplikater.

## Alternativer vurdert

| Alternativ | Fordeler | Ulemper og vurdering |
| --- | --- | --- |
| Databasekø med journalføringsjobber (valgt) | Journalføringsjobb og innsending kan lagres atomisk. Køen overlever omstart, og behandling kan innføres etter køen. | Krever behandlingsstatus, overvåking, håndtering av avbrudd og beskyttelse mot duplikater. |
| Synkron PDF-generering og Dokarkiv-overføring ved innsending | Innsendingskallet kan vente på arkivkvitteringen. | Binder innsending til eksterne tjenesters svartid og tilgjengelighet. En databasetransaksjon gjør ikke Dokarkiv-kallet atomisk med lokal lagring. |
| Starte arkivering etter commit uten databasekø | Færre tabeller og ingen kø som må forvaltes. | Prosessfeil kan etterlate en innsendt refusjon uten arkivering eller varig registrering av gjenstående arbeid. |

## Konsekvenser og åpne integrasjonsvalg

- Arbeidsgiver slipper å vente på PDF-generering og arkivering. Innsendingskvitteringen er ikke en arkivkvittering eller godkjenning av utgiftene.
- Køen overlever omstart og kan innføres før bakgrunnsjobben som behandler den.
- Kølengde, eldste journalføringsjobb og behandlingsfeil må overvåkes. ShedLock alene hindrer ikke duplikater etter avbrudd eller delvis suksess.
- Migrasjoner og rollback må bevare køen. Tidligere opprettede journalføringsjobber i status `KLAR` skal kunne behandles av senere versjoner.
- PDF og vedlegg kan inneholde sensitive opplysninger og skal ikke logges. Auth og nødvendige mottakermetadata må følge den verifiserte integrasjonskontrakten.

Den senere Dokarkiv-integrasjonen skal også opprette en etterkontrolloppgave i et eksternt system for saksbehandlere. Dette er noe annet enn journalføringsjobben i databasekøen. Mottaker, metadata, auth, tidspunkt, kvittering og ferdigstatus ved delvis suksess avklares i integrasjonsleveransen. Denne ADR-en velger ingen konkret kontrakt eller idempotensmekanisme.

PDF-generering uten snapshot forutsetter stabilt grunnlag etter innsending. Testene og PDF-støtten for inkluderingstilskudd beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md).

Etterkontroll blokkerer ikke utbetaling. Beløpsgrenser og vurdering av økonomisk risiko ligger utenfor denne beslutningen. Opprydding ved utgått refusjon følger [ADR-001](ADR-001-mellomlagring-av-refusjonsvedlegg.md). Oppryddingen må ikke slette filinnhold som trengs av en uavklart journalføringsjobb.

## Aksjonspunkter

- [ ] Team Tiltak implementerer og tester atomisk opprettelse av journalføringsjobb og stabilt PDF-innhold.
- [ ] Team Tiltak verifiserer kontrakten for samlet journalføring og tester avbrudd, ukjent utfall og ekstern oppgaveopprettelse uten duplikater.
- [ ] Team Tiltak tester sletting av mellomlagret filinnhold etter bekreftet journalføring, også ved krasj før lokal kvittering eller opprydding er fullført.
- [ ] Team Tiltak verifiserer behandling av eksisterende journalføringsjobber og overvåking før produksjonsaktivering.

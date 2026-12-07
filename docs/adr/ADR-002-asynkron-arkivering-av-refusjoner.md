# ADR-002: Asynkron arkivering gjennom en varig databaseoppgave

Dato: 2026-12-07.

Status: Godkjent arkitekturbeslutning. Integrasjonskontrakt og produksjonsaktivering avklares separat.

Beslutningstakere: team Tiltak.

## Kontekst

Innsendte refusjoner av tiltakstyper med vedleggsstøtte skal arkiveres med en generert refusjons-PDF og alle vedleggene. Først gjelder dette inkluderingstilskudd. Filene mellomlagres som beskrevet i [ADR-001](ADR-001-mellomlagring-av-refusjonsvedlegg.md).

PDF-generering og Dokarkiv-overføring er eksterne operasjoner som kan feile eller ta tid. Refusjonsinnsending skal ikke være avhengig av at disse tjenestene svarer, men en vellykket innsending må etterlate et varig grunnlag for senere arkivering.

`tiltak-refusjon-api` bruker allerede databasetransaksjoner og Spring `@Scheduled` med ShedLock.

## Beslutning

Vi oppretter én varig, teknisk arkiveringsoppgave i PostgreSQL i samme transaksjon som innsendingen av en refusjon med vedleggsstøtte.

Oppgaven refererer til refusjonen og alle godkjente, lagrede vedlegg ved innsending. Vedleggene låses permanent. Hvis oppgaven eller dokumentreferansene ikke kan lagres, rulles også innsendingen tilbake. Kravet gjelder relevante innsendingsveier, inkludert null- og minusbeløp. Øvrige tiltakstyper beholder dagens oppførsel.

En scheduled jobb behandler oppgavene utenfor innsendingstransaksjonen. Førsteversjonen kan opprette oppgaver i status `KLAR` uten behandling i dev. Hele arkiveringsflyten må være verifisert før produksjonsaktivering.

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

## Konsekvenser og åpne integrasjonsvalg

- Arbeidsgiver slipper å vente på PDF-generering og arkivering. Innsendingskvitteringen er ikke en arkivkvittering eller godkjenning av utgiftene.
- Køen overlever omstart og gjør det mulig å innføre oppgaveopprettelse før behandling.
- Kølengde, eldste oppgave og behandlingsfeil må overvåkes. ShedLock alene hindrer ikke duplikater etter avbrudd eller delvis suksess.
- Migrasjoner og rollback må bevare køen. Tidligere opprettede `KLAR`-oppgaver skal kunne behandles av senere versjoner.
- PDF og vedlegg kan inneholde sensitive opplysninger og skal ikke logges. Auth og nødvendige mottakermetadata må følge den verifiserte integrasjonskontrakten.

Den tekniske arkiveringsoppgaven er ikke saksbehandlerens kontrolloppgave. Den senere Dokarkiv-integrasjonen skal også opprette sak/oppgave i et eksternt system for etterkontroll. Mottaker, metadata, auth, tidspunkt, kvittering og ferdigstatus ved delvis suksess avklares i integrasjonsleveransen. Denne ADR-en velger ingen konkret kontrakt eller idempotensmekanisme.

PDF-generering uten snapshot forutsetter stabilt grunnlag etter innsending. Testene og PDF-støtten for inkluderingstilskudd beskrives i [arbeidsdokumentet](../vedlegg-til-refusjon-arbeidsdokument.md).

Etterkontroll blokkerer ikke utbetaling. Beløpsgrenser og vurdering av økonomisk risiko ligger utenfor denne beslutningen. Lokal oppbevaring og eventuell sletting av vedlegg og arkiv-PDF etter bekreftet arkivering må dokumenteres før produksjon.

## Aksjonspunkter

- [ ] Team Tiltak implementerer og tester atomisk oppgaveopprettelse og stabilt PDF-innhold.
- [ ] Team Tiltak avklarer integrasjonskontrakt og tester avbrudd, nye forsøk og delvis suksess uten duplikater.
- [ ] Team Tiltak verifiserer behandling av eksisterende oppgaver og overvåking før produksjonsaktivering.

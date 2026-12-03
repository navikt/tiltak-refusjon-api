package no.nav.arbeidsgiver.tiltakrefusjon.varsling

import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.Refusjon
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.RefusjonRepository
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.RefusjonStatus
import no.nav.arbeidsgiver.tiltakrefusjon.utils.Now
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.LocalDate

@Service
@ConditionalOnProperty("tiltak-refusjon.kafka.enabled")
class VarslingService(
    val refusjonRepository: RefusjonRepository,
    val varslingRepository: VarslingRepository,
    val refusjonVarselProducer: RefusjonVarselProducer,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun sendRevarsler() {
        val refusjoner = refusjonRepository.findAllByStatus(RefusjonStatus.KLAR_FOR_INNSENDING)
        for (refusjon in refusjoner) {
            if (refusjon.tiltakstype().utbetalesAutomatisk()) {
                logger.error("Refusjon ${refusjon.id} av tiltakstype ${refusjon.tiltakstype()} skal ikke ha manuell godkjenning")
                continue;
            }

            val varslerForRefusjon = varslingRepository.findAllByRefusjonId(refusjon.id)
            val kortTidTilRefusjonenGårUt = refusjon.fristForGodkjenning.isBefore(Now.localDate().plusWeeks(2))
            val finnesIngenRevarslerForRefusjon = varslerForRefusjon.none { it.varselType === VarselType.REVARSEL }
            val finnesIngenFerskVarsling = dagerSidenForrigeVarsel(varslerForRefusjon) > 3

            if (kortTidTilRefusjonenGårUt && finnesIngenRevarslerForRefusjon && finnesIngenFerskVarsling) {
                sendVarsel(refusjon, VarselType.REVARSEL)
            }
        }
    }

    fun sendKlarVarsler() {
        val forrigeMåned = LocalDate.now().minusMonths(1).month;
        val refusjoner = refusjonRepository.findAllByStatus(RefusjonStatus.KLAR_FOR_INNSENDING)
        var antallSendteVarsler = 0
        for (refusjon in refusjoner) {
            if (refusjon.tiltakstype().utbetalesAutomatisk()) {
                logger.error("Refusjon ${refusjon.id} av tiltakstype ${refusjon.tiltakstype()} skal ikke ha manuell godkjenning")
                continue;
            }
            val varslerForRefusjon = varslingRepository.findAllByRefusjonId(refusjon.id)

            if (varslerForRefusjon.none { it.varselType === VarselType.KLAR} && forrigeMåned.equals(refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.tilskuddTom.month)) {
                sendVarsel(refusjon, VarselType.KLAR)
                antallSendteVarsler++
                continue;
            }
        }
        logger.info("Cron jobb ferdig kjørt. Sendt ${antallSendteVarsler} varsler")
    }

    /**
     * Sender KLAR-varsel på nytt for refusjoner som har fått KLAR-varsel, men ikke revarsel, og som arbeidsgiver ikke har åpnet.
     * Returnerer id-ene det ble (eller ville blitt, ved dryRun) sendt varsel for.
     */
    fun resendKlarVarsel(dryRun: Boolean): List<String> {
        val refusjoner = refusjonRepository.hentUåpnedeRefusjonerMedKlarVarselUtenRevarsel()
            .filter { !it.tiltakstype().utbetalesAutomatisk() }
        logger.info("Fant {} refusjoner som skal få KLAR-varsel på nytt (dryRun={})", refusjoner.size, dryRun)
        if (!dryRun) {
            refusjoner.forEach {
                sendVarsel(it, VarselType.KLAR)
            }
        }
        return refusjoner.map { it.id }
    }

    fun dagerSidenForrigeVarsel(varslinger: List<Varsling>): Long {
        val nyesteVarsling = varslinger.maxByOrNull { it.varselTidspunkt } ?: return Long.MAX_VALUE
        return Duration.between(nyesteVarsling.varselTidspunkt, Now.localDateTime()).toDays()
    }

    private fun sendVarsel(refusjon: Refusjon, varselType: VarselType) {
        refusjonVarselProducer.sendVarsel(
            varselType = varselType,
            refusjonId = refusjon.id,
            tilskuddsperiodeId = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.tilskuddsperiodeId,
            avtaleId = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.avtaleId,
            fristForGodkjenning = refusjon.fristForGodkjenning,
            avtaleNr = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.avtaleNr,
            løpenummer = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.løpenummer,
            tilskuddFom = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.tilskuddFom,
            tilskuddTom = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.tilskuddTom,
            resendingsnummer = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.resendingsnummer,
            korreksjonsnummer = null
        )
    }
}

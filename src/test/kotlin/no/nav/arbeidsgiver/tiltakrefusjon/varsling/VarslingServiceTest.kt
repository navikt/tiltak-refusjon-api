package no.nav.arbeidsgiver.tiltakrefusjon.varsling

import no.nav.arbeidsgiver.tiltakrefusjon.enRefusjon
import no.nav.arbeidsgiver.tiltakrefusjon.enVarsling
import no.nav.arbeidsgiver.tiltakrefusjon.etTilskuddsgrunnlag
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.RefusjonRepository
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.RefusjonStatus
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.Tiltakstype
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.kafka.core.KafkaTemplate
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class VarslingServiceTest {
    private val refusjonRepositoryMock = mock<RefusjonRepository>()
    private val varslingRepositoryMock = mock<VarslingRepository>()
    private val kafkaTemplate = mock<KafkaTemplate<String, RefusjonVarselMelding>>()
    private lateinit var refusjonVarselProducer: RefusjonVarselProducer

    @BeforeEach
    fun init() {
        refusjonVarselProducer = RefusjonVarselProducer(kafkaTemplate, varslingRepositoryMock)
        whenever(kafkaTemplate.send(any(), any(), any())).thenReturn(java.util.concurrent.CompletableFuture.completedFuture(mock()))
    }

    @Test
    fun `testing av at varsling ikke blir sendt`() {
        val varslingService = VarslingService(refusjonRepositoryMock, varslingRepositoryMock, refusjonVarselProducer)

        val enRefusjon = enRefusjon()
        enRefusjon.status = RefusjonStatus.KLAR_FOR_INNSENDING

        whenever(refusjonRepositoryMock.findAllByStatus(RefusjonStatus.KLAR_FOR_INNSENDING)).thenReturn(listOf(enRefusjon))
        whenever(varslingRepositoryMock.findAllByRefusjonId(enRefusjon.id)).thenReturn(listOf(
            enVarsling(),
            enVarsling(VarselType.REVARSEL)
        ))

        varslingService.sendKlarVarsler()

        org.mockito.Mockito.verify(varslingRepositoryMock, org.mockito.Mockito.never()).save(argThat { varselType == VarselType.KLAR })
    }

    @Test
    fun `testing av at varsling klar blir sendt`() {
        val varslingService = VarslingService(refusjonRepositoryMock, varslingRepositoryMock, refusjonVarselProducer)

        val enRefusjon = enRefusjon()
        enRefusjon.status = RefusjonStatus.KLAR_FOR_INNSENDING

        whenever(refusjonRepositoryMock.findAllByStatus(RefusjonStatus.KLAR_FOR_INNSENDING)).thenReturn(listOf(enRefusjon))
        whenever(varslingRepositoryMock.findAllByRefusjonId(enRefusjon.id)).thenReturn(emptyList())

        varslingService.sendKlarVarsler()

        verify(varslingRepositoryMock).save(any())
    }

    @Test
    fun `resend KLAR-varsel sender for alle refusjoner fra spørringen, men ikke ved dryRun`() {
        val varslingService = VarslingService(refusjonRepositoryMock, varslingRepositoryMock, refusjonVarselProducer)
        val refusjon = enRefusjon().apply { status = RefusjonStatus.KLAR_FOR_INNSENDING }
        whenever(refusjonRepositoryMock.hentUåpnedeRefusjonerMedKlarVarselUtenRevarsel()).thenReturn(listOf(refusjon))

        assertThat(varslingService.resendKlarVarsel(dryRun = true)).containsExactly(refusjon.id)
        verify(varslingRepositoryMock, never()).save(any())

        assertThat(varslingService.resendKlarVarsel(dryRun = false)).containsExactly(refusjon.id)
        verify(varslingRepositoryMock).save(argThat { refusjonId == refusjon.id && varselType == VarselType.KLAR })
    }

    @Test
    fun `resend KLAR-varsel hopper over tiltakstyper som utbetales automatisk`() {
        val varslingService = VarslingService(refusjonRepositoryMock, varslingRepositoryMock, refusjonVarselProducer)
        val vtao = enRefusjon(etTilskuddsgrunnlag(Tiltakstype.VTAO)).apply { status = RefusjonStatus.KLAR_FOR_INNSENDING }
        val mentor = enRefusjon(etTilskuddsgrunnlag(Tiltakstype.MENTOR)).apply { status = RefusjonStatus.KLAR_FOR_INNSENDING }
        whenever(refusjonRepositoryMock.hentUåpnedeRefusjonerMedKlarVarselUtenRevarsel()).thenReturn(listOf(vtao, mentor))

        assertThat(varslingService.resendKlarVarsel(dryRun = false)).isEmpty()
        verify(varslingRepositoryMock, never()).save(any())
    }
}

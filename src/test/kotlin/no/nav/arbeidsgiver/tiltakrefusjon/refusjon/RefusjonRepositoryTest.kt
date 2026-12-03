package no.nav.arbeidsgiver.tiltakrefusjon.refusjon

import no.nav.arbeidsgiver.tiltakrefusjon.enRefusjon
import no.nav.arbeidsgiver.tiltakrefusjon.utils.Now
import no.nav.arbeidsgiver.tiltakrefusjon.varsling.VarselType
import no.nav.arbeidsgiver.tiltakrefusjon.varsling.Varsling
import no.nav.arbeidsgiver.tiltakrefusjon.varsling.VarslingRepository
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("local")
class RefusjonRepositoryTest(
    @Autowired
    val refusjonRepository: RefusjonRepository,
    @Autowired
    val varslingRepository: VarslingRepository,
) {
    @Test
    fun `finn refusjon fra tilskuddsperiodeId`() {
        val refusjon = enRefusjon()
        val id = refusjon.refusjonsgrunnlag.tilskuddsgrunnlag.tilskuddsperiodeId;
        refusjonRepository.save(refusjon)

        val lagretRefusjon =
            refusjonRepository.findAllByRefusjonsgrunnlag_Tilskuddsgrunnlag_TilskuddsperiodeId(id).elementAtOrNull(0) ?: fail("Fant ikke refusjon");
        assertThat(lagretRefusjon).isEqualTo(refusjon)
    }

    @Test
    fun `henter uåpnede refusjoner som har fått KLAR-varsel men ikke revarsel`() {
        fun lagre(
            refusjon: Refusjon = enRefusjon(),
            varsler: List<VarselType> = listOf(VarselType.KLAR),
            åpnet: Boolean = false,
        ): String {
            refusjon.status = RefusjonStatus.KLAR_FOR_INNSENDING
            if (åpnet) refusjon.åpnetFørsteGang = Now.instant()
            refusjonRepository.save(refusjon)
            varsler.forEach { varslingRepository.save(Varsling(refusjon.id, it, Now.localDateTime())) }
            return refusjon.id
        }

        val skalMed = lagre()
        val harRevarsel = lagre(varsler = listOf(VarselType.KLAR, VarselType.REVARSEL))
        val utenKlarVarsel = lagre(varsler = emptyList())
        val åpnet = lagre(åpnet = true)

        val ider = refusjonRepository.hentUåpnedeRefusjonerMedKlarVarselUtenRevarsel().map { it.id }

        assertThat(ider).contains(skalMed)
        assertThat(ider).doesNotContain(harRevarsel, utenKlarVarsel, åpnet)
    }

}
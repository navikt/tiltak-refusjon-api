package no.nav.arbeidsgiver.tiltakrefusjon.altinn

import no.nav.arbeidsgiver.tiltakrefusjon.Feilkode
import no.nav.arbeidsgiver.tiltakrefusjon.FeilkodeException
import no.nav.arbeidsgiver.tiltakrefusjon.utils.flatUtHierarki
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Service
class AltinnTilgangsstyringService(
    val altinnTilgangsstyringProperties: AltinnTilgangsstyringProperties,
    @Qualifier("påVegneAvArbeidsgiverAltinn3RestClient")
    val restClientAltinn3: RestClient
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val ALTINN_2_ADRESSESPERRE = "${altinnTilgangsstyringProperties.adressesperreServiceCode}:${altinnTilgangsstyringProperties.adressesperreServiceEdition}"
    private val ALTINN_3_ADRESSESPERRE = "nav_tiltak_adressesperre"

    fun hentTilganger(): AltinnTilganger {
        val tilganger = heltAltinnTilganger()
        return AltinnTilganger(
            organisasjoner = tilganger.tilGammeltFormat(),
            adresseSperretilganger = tilganger
                .filter { it.altinn3Tilganger.contains(ALTINN_3_ADRESSESPERRE) || it.altinn2Tilganger.contains(ALTINN_2_ADRESSESPERRE) }
                .tilGammeltFormat()
        )
    }

    fun heltAltinnTilganger(): List<AltinnTilgang> {
        val altinnTilgangerRequest = AltinnTilgangerRequest(
            filter = Filter(
                altinn3Tilganger = setOf("nav_tiltak_tiltaksrefusjon"),
                inkluderSlettede = false
            )
        )
        val response = kallAltinn3(altinnTilgangerRequest)
        return flatUtHierarki(response)
    }

    fun kallAltinn3(altinnTilgangerRequest: AltinnTilgangerRequest): List<AltinnTilgang> {
        val response = try {
            restClientAltinn3.post()
                .uri(altinnTilgangsstyringProperties.arbeidsgiverAltinnTilgangerUri)
                .body(altinnTilgangerRequest)
                .retrieve()
                .body<AltinnTilgangerResponse>()?.hierarki ?: emptyList()
        } catch (exception: RuntimeException) {
            logger.error("Feil ved henting av Altinn-tilganger fra arbeidsgiver-altinn-tilganger", exception)
            throw FeilkodeException(Feilkode.ALTINN)
        }
        return response
    }
}

data class AltinnTilganger(
    val organisasjoner: Set<Organisasjon>,
    val adresseSperretilganger: Set<Organisasjon>,
)

private fun List<AltinnTilgang>.tilGammeltFormat(): Set<Organisasjon> =
    this.flatMap { org ->
        listOf(
            Organisasjon(
                organizationNumber = org.orgnr,
                name = org.navn,
                organizationForm = org.organisasjonsform,
                type = "Enterprise",
                status = if (org.erSlettet) "Inactive" else "Active",
                parentOrganizationNumber = null
            )
        ) + org.underenheter.map { underenhet ->
            Organisasjon(
                organizationNumber = underenhet.orgnr,
                name = underenhet.navn,
                organizationForm = underenhet.organisasjonsform,
                type = "Business",
                status = if (underenhet.erSlettet) "Inactive" else "Active",
                parentOrganizationNumber = org.orgnr
            )
        }
    }.toSet()

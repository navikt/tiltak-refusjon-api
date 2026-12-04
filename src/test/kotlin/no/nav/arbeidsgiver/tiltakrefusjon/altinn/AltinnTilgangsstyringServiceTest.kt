package no.nav.arbeidsgiver.tiltakrefusjon.altinn

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import org.springframework.http.HttpMethod
import java.net.URI

class AltinnTilgangsstyringServiceTest {

    @Test
    fun `hentTilganger henter organisasjoner og adressesperretilganger med ett kall`() {
        val restClientBuilder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(restClientBuilder).build()
        val properties = AltinnTilgangsstyringProperties(
            arbeidsgiverAltinnTilgangerUri = URI("http://localhost/altinn-tilganger"),
            inntektsmeldingServiceCode = 4936,
            inntektsmeldingServiceEdition = 1,
            adressesperreServiceCode = 5516,
            adressesperreServiceEdition = 7,
        )
        val service = AltinnTilgangsstyringService(properties, restClientBuilder.build())
        val responseFraAltinn3 =
            "{\"isError\":false,\"hierarki\":[{\"orgnr\":\"811306312\",\"altinn3Tilganger\":[\"nav_tiltak_tiltaksrefusjon\",\"nav_tiltak_adressesperre\"],\"altinn2Tilganger\":[\"4936:1\"],\"underenheter\":[{\"orgnr\":\"811306622\",\"altinn3Tilganger\":[\"nav_tiltak_tiltaksrefusjon\",\"nav_tiltak_adressesperre\"],\"altinn2Tilganger\":[\"4936:1\"],\"underenheter\":[],\"navn\":\"DAVIK OG EIDSLANDET\",\"organisasjonsform\":\"BEDR\",\"erSlettet\":false}],\"navn\":\"DAVIK OG HORTEN\",\"organisasjonsform\":\"AS\",\"erSlettet\":false},{\"orgnr\":\"911306312\",\"altinn3Tilganger\":[\"nav_tiltak_tiltaksrefusjon\"],\"altinn2Tilganger\":[\"4936:1\"],\"underenheter\":[{\"orgnr\":\"911306622\",\"altinn3Tilganger\":[\"nav_tiltak_tiltaksrefusjon\"],\"altinn2Tilganger\":[\"4936:1\"],\"underenheter\":[],\"navn\":\"ANNEN UNDERENHET\",\"organisasjonsform\":\"BEDR\",\"erSlettet\":false}],\"navn\":\"ANNEN BEDRIFT\",\"organisasjonsform\":\"AS\",\"erSlettet\":false}],\"orgNrTilTilganger\":{},\"tilgangTilOrgNr\":{}}"

        server.expect(requestTo("http://localhost/altinn-tilganger"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(responseFraAltinn3, MediaType.APPLICATION_JSON))

        val tilganger = service.hentTilganger()

        assertThat(tilganger.organisasjoner).hasSize(4)
        assertThat(tilganger.adresseSperretilganger.map { it.organizationNumber })
            .containsExactlyInAnyOrder("811306312", "811306622")
        server.verify()
    }
}

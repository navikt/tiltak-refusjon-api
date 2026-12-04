package no.nav.arbeidsgiver.tiltakrefusjon.okonomi

import no.nav.arbeidsgiver.tiltakrefusjon.okonomi.response.KontoregisterResponse
import no.nav.arbeidsgiver.tiltakrefusjon.utils.ConditionalOnPropertyNotEmpty
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body
import java.util.*

/*
* SLACK: PO-UTBETALING - GITHUB https://github.com/navikt/sokos-kontoregister
* */
@Service
@ConditionalOnPropertyNotEmpty("tiltak-refusjon.kontoregister.uri")
class KontoregisterServiceImpl(
    val properties: KontoregisterProperties,
    @Qualifier("sokosRestClient") val restClient: RestClient,
) : KontoregisterService {

    val log: Logger = LoggerFactory.getLogger(javaClass)
    override fun hentBankkontonummer(bedriftNr: String): String? {
        val url = "${properties.uri}/{bedriftNr}"
        try {
            val responseMedKontonummerTilBedrift =
                restClient.get()
                    .uri(url, mapOf("bedriftNr" to bedriftNr))
                    .header("Nav-Consumer-Id", properties.consumerId)
                    .header("Nav-Call-Id", UUID.randomUUID().toString())
                    .retrieve()
                    .body<KontoregisterResponse>()
            return responseMedKontonummerTilBedrift?.kontonr
        } catch (e: HttpClientErrorException.NotFound) {
            log.info("Fant ikke kontonummer for bedrift {} i kontoregister", bedriftNr)
        } catch (e: RestClientException) {
            log.warn("Kontoregister kall feiler", e)
        }
        return null
    }
}

package no.nav.arbeidsgiver.tiltakrefusjon.norg

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Service
@Profile("dev-gcp", "prod-gcp")
class NorgServiceImp(
    private val noAuthRestClient: RestClient,
    private val properties: NorgProperties
) : NorgService {
    val log: Logger = LoggerFactory.getLogger(javaClass)

    override fun hentEnhetNavn(enhet: String): String? {
        val uri = properties.uri + "/enhet/{enhet}"
        try {
            val norgResponse = noAuthRestClient.get()
                .uri(uri, mapOf("enhet" to enhet))
                .retrieve()
                .body<NorgEnhetResponse>()
            return norgResponse?.navn
        } catch (e: Exception) {
            log.error("Kall mot Norg feilet", e)
            return null
        }
    }
}

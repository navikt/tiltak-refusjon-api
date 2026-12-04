package no.nav.arbeidsgiver.tiltakrefusjon.antivirus

import io.micrometer.core.instrument.MeterRegistry
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.toEntity
import java.net.URI
import java.net.http.HttpClient
import java.time.Duration

@Configuration
class AntivirusConfiguration {
    /**
     * HTTP-klient for antivirusskanning.
     *
     * Eksplisitte tidsavbrudd tilpasset små filer.
     * Read timeout inkluderer både opplasting og venting på skanneresultatet.
     */
    @Bean
    fun antivirusRestClient(restClientBuilder: RestClient.Builder): RestClient =
        antivirusRestClientBuilder(restClientBuilder).build()

    internal fun antivirusRestClientBuilder(
        restClientBuilder: RestClient.Builder = RestClient.builder(),
    ): RestClient.Builder {
        val httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply {
            setReadTimeout(Duration.ofSeconds(30))
        }
        return restClientBuilder.clone().requestFactory(requestFactory)
    }
}

@Service
class AntivirusClient(
    @param:Value("\${tiltak-refusjon.antivirus.uri}") private val uri: URI,
    @param:Qualifier("antivirusRestClient") private val restClient: RestClient,
    private val meterRegistry: MeterRegistry,
) {
    fun skann(fil: ByteArray): AntivirusResultat {
        return try {
            val response = restClient.put()
                .uri(uri)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .accept(MediaType.APPLICATION_JSON)
                .body(fil)
                .retrieve()
                .toEntity<Array<ClamavSvar>>()
            if (!response.statusCode.is2xxSuccessful) {
                throw RestClientResponseException(
                    "Uventet HTTP-status fra antivirus",
                    response.statusCode.value(),
                    response.statusCode.toString(),
                    response.headers,
                    null,
                    null
                )
            }
            val svar = response.body?.singleOrNull() ?: throw RestClientException("Ugyldig svar fra antivirus")
            if (svar.result == "ERROR" || svar.error.isNotEmpty()) {
                throw SkannefeilException(svar.error)
            }
            val resultat = when (svar.result) {
                "OK" if svar.virus.isEmpty() -> AntivirusResultat.OK
                "FOUND" if svar.virus.isNotBlank() -> AntivirusResultat.VIRUS
                else -> throw RestClientException("Ugyldig svar fra antivirus")
            }
            meterRegistry.counter("refusjon.antivirus", "resultat", resultat.name).increment()
            resultat
        } catch (e: Exception) {
            meterRegistry.counter("refusjon.antivirus", "resultat", "FEIL").increment()
            throw e
        }
    }

    private data class ClamavSvar(val result: String, val virus: String, val error: String)
}

enum class AntivirusResultat { OK, VIRUS }

class SkannefeilException(val skannefeil: String) : RuntimeException("Antivirusskanningen feilet")

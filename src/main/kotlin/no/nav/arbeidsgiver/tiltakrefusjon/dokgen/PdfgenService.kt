package no.nav.arbeidsgiver.tiltakrefusjon.dokgen

import io.micrometer.core.instrument.MeterRegistry
import no.nav.arbeidsgiver.tiltakrefusjon.pdf.RefusjonTilPDF
import no.nav.arbeidsgiver.tiltakrefusjon.refusjon.Refusjon
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body

@Service
class PdfgenService(
    private val pdfgenProperties: PdfgenProperties,
    private val meterRegistry: MeterRegistry,
    private val noAuthRestClient: RestClient
) {
    fun refusjonPdf(refusjon: Refusjon): ByteArray {
        val refusjonTilPDF : RefusjonTilPDF = RefusjonTilPDFMapper.tilPDFdata(refusjon)

        return try {
            val uri = requireNotNull(pdfgenProperties.uri) { "URL til pdfgen mengler" }
            val bytes: ByteArray = noAuthRestClient.post()
                .uri("${uri}/tiltak-refusjon/tiltak-refusjon")
                .contentType(MediaType.APPLICATION_JSON)
                .body(refusjonTilPDF)
                .retrieve()
                .body<ByteArray>()
                ?: throw IllegalStateException("pdfgen returnerte null")
            meterRegistry.counter("refusjon.pdf.ok").increment()
            bytes
        } catch (e: RestClientException) {
            meterRegistry.counter("refusjon.pdf.feil").increment()
            throw e
        }
    }
}

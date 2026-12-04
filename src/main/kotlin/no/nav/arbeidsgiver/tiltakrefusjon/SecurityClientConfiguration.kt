package no.nav.arbeidsgiver.tiltakrefusjon

import no.nav.security.token.support.client.core.ClientProperties
import no.nav.security.token.support.client.core.oauth2.OAuth2AccessTokenService
import no.nav.security.token.support.client.spring.ClientConfigurationProperties
import no.nav.security.token.support.client.spring.oauth2.EnableOAuth2Client
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.web.client.RestClient


@Configuration
@EnableOAuth2Client(cacheEnabled = true)
class SecurityClientConfiguration(
        val restClientBuilder: RestClient.Builder,
        val clientConfigurationProperties: ClientConfigurationProperties,
        val oAuth2AccessTokenService: OAuth2AccessTokenService
) {
    @Autowired
    private val environment: Environment? = null

    @Bean
    fun påVegneAvArbeidsgiverAltinn3RestClient() = restClientForRegistration("tokenx-altinn-3")

    @Bean
    fun sokosRestClient() = restClientForRegistration("sokos-kontoregister")

    @Bean
    fun ikompRestClient() = restClientForRegistration("ikomp")

    @Bean fun noAuthRestClient(): RestClient = restClientBuilder.clone().build()

    private fun restClientForRegistration(registration: String): RestClient {
        val erDevEllerProd = environment?.activeProfiles?.any {
            env -> env.equals("dev-gcp") || env.equals("prod-gcp")
        } ?: false

        if (!erDevEllerProd) {
            return restClientBuilder.clone().build()
        }

        val clientProperties: ClientProperties = clientConfigurationProperties.registration[registration]
            ?: throw RuntimeException("could not find oauth2 client config for $registration")

        return restClientBuilder.clone()
                .requestInterceptor(bearerTokenInterceptor(clientProperties, oAuth2AccessTokenService))
                .build()
    }

    private fun bearerTokenInterceptor(
            clientProperties: ClientProperties,
            oAuth2AccessTokenService: OAuth2AccessTokenService
    ): ClientHttpRequestInterceptor {
        return ClientHttpRequestInterceptor { request: HttpRequest, body: ByteArray, execution: ClientHttpRequestExecution ->
            val response = oAuth2AccessTokenService.getAccessToken(clientProperties)
            request.headers.setBearerAuth(response.access_token!!)
            execution.execute(request, body)
        }
    }
}

package com.yh.chamota.config

import io.netty.handler.ssl.SslContextBuilder
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.http.client.reactive.ReactorClientHttpConnector
import org.springframework.web.reactive.function.client.WebClient
import reactor.netty.http.client.HttpClient
import java.io.File

/**
 * 앱인토스 API mTLS WebClient 설정
 * prod 프로필에서만 활성화
 */
@Configuration
@Profile("prod")
class TossApiConfig {

    @Value("\${toss.api.base-url}")
    private lateinit var baseUrl: String

    @Value("\${toss.api.cert-path}")
    private lateinit var certPath: String

    @Value("\${toss.api.key-path}")
    private lateinit var keyPath: String

    @Bean
    fun tossApiClient(): WebClient {
        val sslContext = SslContextBuilder.forClient()
            .keyManager(File(certPath), File(keyPath))
            .build()

        val httpClient = HttpClient.create()
            .secure { spec -> spec.sslContext(sslContext) }

        return WebClient.builder()
            .baseUrl(baseUrl)
            .clientConnector(ReactorClientHttpConnector(httpClient))
            .build()
    }
}

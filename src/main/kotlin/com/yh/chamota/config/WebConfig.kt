package com.yh.chamota.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebConfig(
    @Value("\${chamota.cors.allowed-origins:http://localhost:5173}")
    private val allowedOrigins: String
) : WebMvcConfigurer {
    override fun addCorsMappings(registry: CorsRegistry) {
        val origins = allowedOrigins.split(",").map { it.trim() }.toTypedArray()
        val mapping = registry.addMapping("/api/**")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*")

        if (origins.singleOrNull() == "*") {
            mapping.allowedOrigins("*").allowCredentials(false)
        } else {
            mapping.allowedOrigins(*origins).allowCredentials(true)
        }
    }
}

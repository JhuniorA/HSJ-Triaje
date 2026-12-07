package com.hospital.sanjose.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

import com.hospital.sanjose.client.SqlGptClient;
import com.hospital.sanjose.client.TriajeAiClient;

@Configuration
public class AiClientConfig {
    @Bean
    RestTemplate aiRestTemplate(
            @Value("${ai.service.base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(60));
        RestTemplate restTemplate = new RestTemplate(requestFactory);
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory(baseUrl));
        return restTemplate;
    }

    @Bean
    TriajeAiClient triajeAiClient(
            RestTemplate aiRestTemplate,
            @Value("${ai.service.token:}") String serviceToken) {
        return new TriajeAiClient(aiRestTemplate, serviceToken);
    }

    @Bean
    SqlGptClient sqlGptClient(
            RestTemplate aiRestTemplate,
            @Value("${ai.service.token:}") String serviceToken) {
        return new SqlGptClient(aiRestTemplate, serviceToken);
    }
}

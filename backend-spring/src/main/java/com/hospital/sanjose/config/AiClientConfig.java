package com.hospital.sanjose.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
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
    @Qualifier("sqlGptRestTemplate")
    RestTemplate sqlGptRestTemplate(
            @Value("${ai.service.base-url}") String baseUrl,
            @Value("${ai.service.connect-timeout:2s}") Duration connectTimeout,
            @Value("${ai.service.sqlgpt-read-timeout:60s}") Duration readTimeout) {
        return createRestTemplate(baseUrl, connectTimeout, readTimeout);
    }

    @Bean
    @Qualifier("triageRestTemplate")
    RestTemplate triageRestTemplate(
            @Value("${ai.service.base-url}") String baseUrl,
            @Value("${ai.service.connect-timeout:2s}") Duration connectTimeout,
            @Value("${ai.service.triage-read-timeout:8s}") Duration readTimeout) {
        return createRestTemplate(baseUrl, connectTimeout, readTimeout);
    }

    private static RestTemplate createRestTemplate(
            String baseUrl, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        RestTemplate restTemplate = new RestTemplate(requestFactory);
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory(baseUrl));
        return restTemplate;
    }

    @Bean
    TriajeAiClient triajeAiClient(
            @Qualifier("triageRestTemplate") RestTemplate restTemplate,
            @Value("${ai.service.token:}") String serviceToken) {
        return new TriajeAiClient(restTemplate, serviceToken);
    }

    @Bean
    SqlGptClient sqlGptClient(
            @Qualifier("sqlGptRestTemplate") RestTemplate restTemplate,
            @Value("${ai.service.token:}") String serviceToken) {
        return new SqlGptClient(restTemplate, serviceToken);
    }
}

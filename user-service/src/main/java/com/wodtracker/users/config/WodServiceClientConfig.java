package com.wodtracker.users.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** HTTP client for the internal API of wod-service, with explicit timeouts so a hung call cannot block deletes. */
@Configuration(proxyBeanMethods = false)
public class WodServiceClientConfig {

    @Bean
    public RestClient wodServiceRestClient(RestClient.Builder builder, WodServiceProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        return builder.baseUrl(properties.url()).requestFactory(requestFactory).build();
    }
}

package com.example.paymentService.AI_Backend_Client;

//import com.netflix.discovery.DiscoveryClient;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;

@Configuration
public class BackendClient {

    @Autowired
    private ApplicationContext applicationContext;

    private static DiscoveryClient discoveryClient = null;
    private final RestClient restClient;

    public BackendClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        BackendClient.discoveryClient = discoveryClient;
        restClient = restClientBuilder.build();
    }

    public static URI getBackendUri() {

        List<ServiceInstance> instances =
                discoveryClient.getInstances("demo");

        if (instances.isEmpty()) {
            throw new IllegalStateException(
                    "Backend service is currently unavailable"
            );
        }

        return instances.get(0).getUri();
    }

    @Bean
    public RestClient getRestClient() {
        return restClient;
    }
}

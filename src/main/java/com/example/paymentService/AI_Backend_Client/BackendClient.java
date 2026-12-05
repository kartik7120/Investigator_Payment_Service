package com.example.paymentService.AI_Backend_Client;

//import com.netflix.discovery.DiscoveryClient;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class BackendClient {

    private final DiscoveryClient discoveryClient;
    private final RestClient restClient;

    public BackendClient(DiscoveryClient discoveryClient, RestClient.Builder restClientBuilder) {
        this.discoveryClient = discoveryClient;
        restClient = restClientBuilder.build();
    }

    @Bean("demoServiceInstance")
    public ServiceInstance getBackendServiceInstance() {

        return discoveryClient.getInstances("demo").get(0);
    }

    @Bean
    public RestClient getRestClient() {
        return restClient;
    }
}

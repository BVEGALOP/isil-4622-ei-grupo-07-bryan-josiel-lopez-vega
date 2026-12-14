package com.isil.edu.pe.pedidos.reportes.config;

import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configura el cliente HTTP RestClient para consumir el contrato interno de revisiones
 * expuesto por pedidos-service. Soporta resolución balanceada por Eureka (http://pedidos-service)
 * o URL directa configurable (por ejemplo, http://localhost:8085) mediante PEDIDOS_API_URL.
 */
@Configuration
public class PedidosHttpConfig {

  @Bean("loadBalancedRestClientBuilder")
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder() {
    return RestClient.builder();
  }

  @Bean("pedidosApiRestClient")
  public RestClient pedidosApiRestClient(
      @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder loadBalancedBuilder,
      @Value("${pedidos.api.base-url:http://pedidos-service}") String baseUrl,
      @Value("${pedidos.api.connect-timeout-ms:2000}") long connectTimeoutMs,
      @Value("${pedidos.api.read-timeout-ms:5000}") long readTimeoutMs) {

    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
    factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

    URI uri = URI.create(baseUrl);
    String host = uri.getHost();
    boolean esDirectoLocal = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
    RestClient.Builder builder = esDirectoLocal ? RestClient.builder() : loadBalancedBuilder;

    return builder
        .baseUrl(baseUrl)
        .requestFactory(factory)
        .build();
  }
}

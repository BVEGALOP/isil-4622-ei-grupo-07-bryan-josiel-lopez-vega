package com.isil.edu.pe.pedidos.reportes.config;

import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configura el cliente HTTP RestClient para consumir el contrato interno de revisiones
 * expuesto por pedidos-service. Aplica LoadBalancerInterceptor únicamente a este cliente
 * (sin alterar el RestClient.Builder usado por Eureka Client) cuando el destino es un
 * nombre lógico de servicio (http://pedidos-service), o HTTP directo para localhost/127.0.0.1.
 */
@Configuration
public class PedidosHttpConfig {

  @Bean("pedidosApiRestClient")
  public RestClient pedidosApiRestClient(
      ObjectProvider<LoadBalancerInterceptor> loadBalancerInterceptorProvider,
      @Value("${pedidos.api.base-url:http://pedidos-service}") String baseUrl,
      @Value("${pedidos.api.connect-timeout-ms:2000}") long connectTimeoutMs,
      @Value("${pedidos.api.read-timeout-ms:5000}") long readTimeoutMs) {

    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
    factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

    URI uri = URI.create(baseUrl);
    String host = uri.getHost();
    boolean esDirectoLocal = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);

    RestClient.Builder builder = RestClient.builder()
        .baseUrl(baseUrl)
        .requestFactory(factory);

    if (!esDirectoLocal) {
      LoadBalancerInterceptor interceptor = loadBalancerInterceptorProvider.getIfAvailable();
      if (interceptor != null) {
        builder.requestInterceptor(interceptor);
      }
    }

    return builder.build();
  }
}

package com.careeragent.matching.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiMatchingClient {

    @Value("${openai.api-key}")
    private String apiKey;

    @Value("${openai.embedding-model:text-embedding-3-large}")
    private String embeddingModel;

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @CircuitBreaker(name = "openai-job-embeddings", fallbackMethod = "generateEmbeddingFallback")
    @Retry(name = "openai-job-embeddings")
    public Mono<float[]> generateJobEmbedding(String jobText, UUID jobId, BiConsumer<Boolean, float[]> callback) {
        Map<String, Object> requestBody = Map.of(
                "model", embeddingModel,
                "input", jobText,
                "dimensions", 1536
        );

        return webClient.post()
                .uri("https://api.openai.com/v1/embeddings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(20))
                .flatMap(response -> {
                    try {
                        JsonNode root = objectMapper.readTree(response);
                        JsonNode embedding = root.path("data").get(0).path("embedding");
                        
                        float[] embeddingArray = new float[embedding.size()];
                        for (int i = 0; i < embedding.size(); i++) {
                            embeddingArray[i] = (float) embedding.get(i).asDouble();
                        }

                        callback.accept(true, embeddingArray);
                        return Mono.just(embeddingArray);
                    } catch (Exception e) {
                        log.error("Failed to parse embedding response for job: {}", jobId, e);
                        callback.accept(false, null);
                        return Mono.error(e);
                    }
                })
                .onErrorResume(WebClientResponseException.class, ex -> {
                    log.error("OpenAI Embedding API error: {} - {}", ex.getStatusCode(), ex.getResponseBodyAsString());
                    callback.accept(false, null);

                    if (ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                        return Mono.error(new RuntimeException("Rate limit exceeded. Please try again later."));
                    }
                    return Mono.error(ex);
                });
    }

    public Mono<float[]> generateEmbeddingFallback(String jobText, UUID jobId, 
                                                   BiConsumer<Boolean, float[]> callback,
                                                   Exception ex) {
        log.warn("OpenAI circuit breaker triggered for job embeddings, using fallback. Error: {}", ex.getMessage());
        callback.accept(false, null);
        return Mono.just(new float[1536]);
    }
}

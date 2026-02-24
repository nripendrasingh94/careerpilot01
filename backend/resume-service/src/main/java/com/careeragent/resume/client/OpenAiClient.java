package com.careeragent.resume.client;

import com.careeragent.resume.entity.AiUsageLog;
import com.careeragent.resume.entity.Resume;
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
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class OpenAiClient {

    @Value("${openai.api-key}")
    private String apiKey;

    @Value("${openai.model:gpt-4}")
    private String model;

    @Value("${openai.embedding-model:text-embedding-3-large}")
    private String embeddingModel;

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    private static final String PARSE_RESUME_PROMPT = """
            Parse the following resume text and extract structured information.
            Return ONLY a valid JSON object with this exact structure:
            {
                "fullName": "string",
                "email": "string",
                "phone": "string",
                "location": "string",
                "summary": "string",
                "yearsOfExperience": number,
                "experiences": [
                    {
                        "company": "string",
                        "title": "string",
                        "location": "string",
                        "startDate": "string",
                        "endDate": "string",
                        "current": boolean,
                        "description": "string",
                        "achievements": ["string"]
                    }
                ],
                "education": [
                    {
                        "institution": "string",
                        "degree": "string",
                        "field": "string",
                        "startDate": "string",
                        "endDate": "string",
                        "gpa": "string"
                    }
                ],
                "skills": ["string"],
                "certifications": ["string"]
            }
            
            Resume text:
            """;

    @CircuitBreaker(name = "openai-parse", fallbackMethod = "parseResumeFallback")
    @Retry(name = "openai-parse")
    public Mono<Resume.ParsedResumeData> parseResume(String resumeText, UUID userId, UUID tenantId, BiConsumer<AiUsageLog, Resume.ParsedResumeData> callback) {
        Instant start = Instant.now();
        String requestId = UUID.randomUUID().toString();

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", "You are a resume parsing assistant. Extract structured data from resumes."),
                        Map.of("role", "user", "content", PARSE_RESUME_PROMPT + resumeText)
                ),
                "response_format", Map.of("type", "json_object"),
                "temperature", 0.1
        );

        return webClient.post()
                .uri("https://api.openai.com/v1/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(30))
                .flatMap(response -> {
                    long latency = Duration.between(start, Instant.now()).toMillis();
                    try {
                        JsonNode root = objectMapper.readTree(response);
                        JsonNode choices = root.path("choices");
                        if (choices.isEmpty()) {
                            return Mono.error(new RuntimeException("No completion choices returned"));
                        }

                        String content = choices.get(0).path("message").path("content").asText();
                        Resume.ParsedResumeData parsedData = objectMapper.readValue(content, Resume.ParsedResumeData.class);

                        // Log AI usage
                        JsonNode usage = root.path("usage");
                        AiUsageLog usageLog = new AiUsageLog();
                        usageLog.setTenantId(tenantId);
                        usageLog.setUserId(userId);
                        usageLog.setFeature("resume_parsing");
                        usageLog.setModel(model);
                        usageLog.setInputTokens(usage.path("prompt_tokens").asInt());
                        usageLog.setOutputTokens(usage.path("completion_tokens").asInt());
                        usageLog.setCostEstimate(calculateCost(usageLog.getInputTokens(), usageLog.getOutputTokens(), model));
                        usageLog.setSuccess(true);
                        usageLog.setRequestId(requestId);
                        usageLog.setLatencyMs(latency);

                        callback.accept(usageLog, parsedData);

                        return Mono.just(parsedData);
                    } catch (Exception e) {
                        log.error("Failed to parse OpenAI response", e);
                        return Mono.error(e);
                    }
                })
                .onErrorResume(WebClientResponseException.class, ex -> {
                    log.error("OpenAI API error: {} - {}", ex.getStatusCode(), ex.getResponseBodyAsString());
                    
                    // Log failed usage
                    AiUsageLog usageLog = new AiUsageLog();
                    usageLog.setTenantId(tenantId);
                    usageLog.setUserId(userId);
                    usageLog.setFeature("resume_parsing");
                    usageLog.setModel(model);
                    usageLog.setSuccess(false);
                    usageLog.setErrorMessage(ex.getStatusCode() + ": " + ex.getMessage());
                    usageLog.setRequestId(requestId);
                    usageLog.setLatencyMs(Duration.between(start, Instant.now()).toMillis());
                    callback.accept(usageLog, null);

                    if (ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                        return Mono.error(new RuntimeException("Rate limit exceeded. Please try again later."));
                    }
                    return Mono.error(ex);
                });
    }

    @CircuitBreaker(name = "openai-embeddings", fallbackMethod = "generateEmbeddingFallback")
    @Retry(name = "openai-embeddings")
    public Mono<float[]> generateEmbedding(String text, UUID userId, UUID tenantId, BiConsumer<AiUsageLog, float[]> callback) {
        Instant start = Instant.now();
        String requestId = UUID.randomUUID().toString();

        Map<String, Object> requestBody = Map.of(
                "model", embeddingModel,
                "input", text,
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
                    long latency = Duration.between(start, Instant.now()).toMillis();
                    try {
                        JsonNode root = objectMapper.readTree(response);
                        JsonNode embedding = root.path("data").get(0).path("embedding");
                        
                        float[] embeddingArray = new float[embedding.size()];
                        for (int i = 0; i < embedding.size(); i++) {
                            embeddingArray[i] = (float) embedding.get(i).asDouble();
                        }

                        // Log AI usage
                        JsonNode usage = root.path("usage");
                        AiUsageLog usageLog = new AiUsageLog();
                        usageLog.setTenantId(tenantId);
                        usageLog.setUserId(userId);
                        usageLog.setFeature("embedding_generation");
                        usageLog.setModel(embeddingModel);
                        usageLog.setInputTokens(usage.path("prompt_tokens").asInt());
                        usageLog.setTotalTokens(usage.path("total_tokens").asInt());
                        usageLog.setCostEstimate(calculateEmbeddingCost(usageLog.getTotalTokens()));
                        usageLog.setSuccess(true);
                        usageLog.setRequestId(requestId);
                        usageLog.setLatencyMs(latency);

                        callback.accept(usageLog, embeddingArray);

                        return Mono.just(embeddingArray);
                    } catch (Exception e) {
                        log.error("Failed to parse embedding response", e);
                        return Mono.error(e);
                    }
                })
                .onErrorResume(WebClientResponseException.class, ex -> {
                    log.error("OpenAI Embedding API error: {} - {}", ex.getStatusCode(), ex.getResponseBodyAsString());
                    
                    AiUsageLog usageLog = new AiUsageLog();
                    usageLog.setTenantId(tenantId);
                    usageLog.setUserId(userId);
                    usageLog.setFeature("embedding_generation");
                    usageLog.setModel(embeddingModel);
                    usageLog.setSuccess(false);
                    usageLog.setErrorMessage(ex.getStatusCode() + ": " + ex.getMessage());
                    usageLog.setRequestId(requestId);
                    usageLog.setLatencyMs(Duration.between(start, Instant.now()).toMillis());
                    callback.accept(usageLog, null);

                    return Mono.error(ex);
                });
    }

    // Fallback methods
    public Mono<Resume.ParsedResumeData> parseResumeFallback(String resumeText, UUID userId, UUID tenantId, 
                                                              BiConsumer<AiUsageLog, Resume.ParsedResumeData> callback,
                                                              Exception ex) {
        log.warn("OpenAI circuit breaker triggered for resume parsing, using fallback. Error: {}", ex.getMessage());
        
        // Log the fallback
        AiUsageLog usageLog = new AiUsageLog();
        usageLog.setTenantId(tenantId);
        usageLog.setUserId(userId);
        usageLog.setFeature("resume_parsing_fallback");
        usageLog.setModel("fallback");
        usageLog.setSuccess(false);
        usageLog.setErrorMessage("Circuit breaker fallback: " + ex.getMessage());
        callback.accept(usageLog, null);

        // Return empty parsed data as fallback
        return Mono.just(new Resume.ParsedResumeData());
    }

    public Mono<float[]> generateEmbeddingFallback(String text, UUID userId, UUID tenantId,
                                                   BiConsumer<AiUsageLog, float[]> callback,
                                                   Exception ex) {
        log.warn("OpenAI circuit breaker triggered for embeddings, using fallback. Error: {}", ex.getMessage());
        
        AiUsageLog usageLog = new AiUsageLog();
        usageLog.setTenantId(tenantId);
        usageLog.setUserId(userId);
        usageLog.setFeature("embedding_generation_fallback");
        usageLog.setModel("fallback");
        usageLog.setSuccess(false);
        usageLog.setErrorMessage("Circuit breaker fallback: " + ex.getMessage());
        callback.accept(usageLog, null);

        // Return zero vector as fallback
        return Mono.just(new float[1536]);
    }

    private BigDecimal calculateCost(int inputTokens, int outputTokens, String model) {
        // Pricing per 1K tokens (as of 2024)
        BigDecimal inputPrice = model.contains("gpt-4") ? new BigDecimal("0.03") : new BigDecimal("0.0015");
        BigDecimal outputPrice = model.contains("gpt-4") ? new BigDecimal("0.06") : new BigDecimal("0.002");
        
        BigDecimal inputCost = inputPrice.multiply(BigDecimal.valueOf(inputTokens)).divide(BigDecimal.valueOf(1000));
        BigDecimal outputCost = outputPrice.multiply(BigDecimal.valueOf(outputTokens)).divide(BigDecimal.valueOf(1000));
        
        return inputCost.add(outputCost);
    }

    private BigDecimal calculateEmbeddingCost(int tokens) {
        // text-embedding-3-large: $0.13 per 1M tokens
        return new BigDecimal("0.00013").multiply(BigDecimal.valueOf(tokens)).divide(BigDecimal.valueOf(1000));
    }
}

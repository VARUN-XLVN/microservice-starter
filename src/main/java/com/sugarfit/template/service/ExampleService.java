package com.sugarfit.template.service;

import com.sugarfit.template.dto.ExampleRequest;
import com.sugarfit.template.dto.ExampleResponse;
import com.sugarfit.template.entity.ExampleRequestEntity;
import com.sugarfit.template.exception.BusinessException;
import com.sugarfit.template.repository.ExampleRequestRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Circuit breaker states (configured in application.yml under resilience4j.circuitbreaker):
 *   CLOSED    — normal operation, all calls go through
 *   OPEN      — failure threshold exceeded, calls short-circuit to processFallback immediately
 *   HALF-OPEN — limited probe calls let through to test recovery before re-closing
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ExampleService {

    private static final String CIRCUIT_BREAKER_NAME = "exampleService";

    private final ExampleRequestRepository repository;

    @CircuitBreaker(name = CIRCUIT_BREAKER_NAME, fallbackMethod = "processFallback")
    @Transactional
    public ExampleResponse process(ExampleRequest request) {
        String requestId = MDC.get("requestId");

        log.info("Processing request for userId={} value={}", request.getUserId(), request.getValue());

        if (request.getUserId() == null || request.getUserId().isBlank()) {
            throw new BusinessException("userId must not be blank");
        }

        ExampleRequestEntity entity = ExampleRequestEntity.builder()
                .userId(request.getUserId())
                .value(request.getValue())
                .build();

        repository.save(entity);

        log.info("Persisted example request — requestId={} userId={} entityId={}",
                requestId, request.getUserId(), entity.getId());

        return ExampleResponse.builder()
                .status("SUCCESS")
                .requestId(requestId)
                .build();
    }

    // Fallback signature must match process() plus a trailing Throwable parameter
    public ExampleResponse processFallback(ExampleRequest request, Throwable throwable) {
        String requestId = MDC.get("requestId");
        log.warn("Circuit breaker fallback triggered for userId={} requestId={} reason={}",
                request.getUserId(), requestId, throwable.getMessage());
        return ExampleResponse.builder()
                .status("FALLBACK")
                .requestId(requestId)
                .build();
    }
}

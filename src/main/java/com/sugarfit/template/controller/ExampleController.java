package com.sugarfit.template.controller;

import com.sugarfit.template.dto.ExampleRequest;
import com.sugarfit.template.dto.ExampleResponse;
import com.sugarfit.template.service.ExampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/example")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Example", description = "Example processor endpoints")
public class ExampleController {

    private final ExampleService exampleService;

    @PostMapping
    @Operation(summary = "Process an example request",
               description = "Validates, persists, and acknowledges the request payload")
    public ResponseEntity<ExampleResponse> process(@Valid @RequestBody ExampleRequest request) {
        log.debug("Received POST /example for userId={}", request.getUserId());
        ExampleResponse response = exampleService.process(request);
        return ResponseEntity.ok(response);
    }
}

package com.sugarfit.template.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExampleRequest {

    @NotBlank(message = "userId must not be blank")
    private String userId;

    @Min(value = 1, message = "value must be at least 1")
    private int value;
}

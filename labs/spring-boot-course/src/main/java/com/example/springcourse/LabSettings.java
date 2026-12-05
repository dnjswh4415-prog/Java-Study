package com.example.springcourse;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.*;
@ConfigurationProperties("lab") @Validated
public record LabSettings(@Min(1) @Max(100) int maxPageSize,@NotBlank String demoPassword){}

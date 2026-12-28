package com.ejez.trama.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "trama.auditoria")
public record AuditoriaProperties(
        @NotNull @DecimalMin("0.00") BigDecimal toleranciaRedondeoArs,
        @NotNull @DecimalMin("0.00") BigDecimal topeFleteSimbolicoArs) {}

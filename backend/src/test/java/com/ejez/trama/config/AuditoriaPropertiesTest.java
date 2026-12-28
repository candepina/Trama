package com.ejez.trama.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class AuditoriaPropertiesTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner()
                    .withUserConfiguration(TestConfig.class)
                    .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void bindsDefaultValuesFromApplicationYmlAsBigDecimal() {
        contextRunner.run(
                context -> {
                    assertThat(context).hasSingleBean(AuditoriaProperties.class);
                    AuditoriaProperties props = context.getBean(AuditoriaProperties.class);
                    assertThat(props.toleranciaRedondeoArs())
                            .isEqualByComparingTo(new BigDecimal("0.05"));
                    assertThat(props.topeFleteSimbolicoArs())
                            .isEqualByComparingTo(new BigDecimal("1.00"));
                });
    }

    @Test
    void bindsCustomOverridesAsBigDecimal() {
        contextRunner
                .withPropertyValues(
                        "trama.auditoria.tolerancia-redondeo-ars=0.10",
                        "trama.auditoria.tope-flete-simbolico-ars=2.50")
                .run(
                        context -> {
                            AuditoriaProperties props = context.getBean(AuditoriaProperties.class);
                            assertThat(props.toleranciaRedondeoArs())
                                    .isEqualByComparingTo(new BigDecimal("0.10"));
                            assertThat(props.topeFleteSimbolicoArs())
                                    .isEqualByComparingTo(new BigDecimal("2.50"));
                        });
    }

    @Test
    void failsValidationWhenValuesAreNegative() {
        contextRunner
                .withPropertyValues(
                        "trama.auditoria.tolerancia-redondeo-ars=-0.01",
                        "trama.auditoria.tope-flete-simbolico-ars=1.00")
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AuditoriaProperties.class)
    static class TestConfig {}
}

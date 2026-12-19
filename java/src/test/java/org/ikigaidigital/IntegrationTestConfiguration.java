package org.ikigaidigital;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

@TestConfiguration(proxyBeanMethods = false)
class IntegrationTestConfiguration {

    /** The same tag as in compose.yaml. */
    private static final String POSTGRES_IMAGE = "postgres:17.9-alpine";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }

    /** 2031-01-15 in Singapore but still 2031-01-14 in UTC, so the zone matters as well. */
    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(Instant.parse("2031-01-14T17:00:00Z"), ZoneId.of("Asia/Singapore"));
    }
}

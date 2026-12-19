package com.enterprise.tfx.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.config.ClockConfig;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class OutboxRelayWiringTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    StubInfraConfig.class,
                    ClockConfig.class,
                    LoggingOutboxEventPublisher.class,
                    OutboxRelayService.class
            );

    @Test
    void registersLoggingPublisherByDefaultAndWiresOutboxRelayService() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(OutboxEventPublisher.class);
            assertThat(context.getBean(OutboxEventPublisher.class)).isInstanceOf(LoggingOutboxEventPublisher.class);
            assertThat(context).hasSingleBean(OutboxRelayService.class);
        });
    }

    @Test
    void customOutboxEventPublisherBeanOverridesFallbackRegardlessOfRegistrationOrder() {
        CustomPublisherConfig.INVOCATIONS.set(0);
        contextRunner
                .withUserConfiguration(CustomPublisherConfig.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(OutboxEventPublisher.class))
                            .isSameAs(CustomPublisherConfig.CUSTOM_PUBLISHER);

                    OutboxEventRepository repo = context.getBean(OutboxEventRepository.class);
                    OutboxEventEntity sample = new OutboxEventEntity(
                            UUID.randomUUID(), "FX_DEAL", UUID.randomUUID(), "FxDealBooked", 1,
                            Map.of("dealRef", "FXS-001"), "trace-1", Instant.parse("2026-12-19T08:00:00Z")
                    );
                    when(repo.claimPendingBatch(ArgumentMatchers.any(), ArgumentMatchers.anyInt()))
                            .thenReturn(List.of(sample));

                    OutboxRelayBatchResult result = context.getBean(OutboxRelayService.class).processNextBatch();
                    assertThat(result.published()).isEqualTo(1);
                    assertThat(CustomPublisherConfig.INVOCATIONS.get()).isEqualTo(1);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(OutboxRelayProperties.class)
    static class StubInfraConfig {

        @Bean
        OutboxEventRepository outboxEventRepository() {
            return mock(OutboxEventRepository.class);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new PlatformTransactionManager() {
                @Override
                public TransactionStatus getTransaction(TransactionDefinition definition) {
                    return new SimpleTransactionStatus();
                }

                @Override
                public void commit(TransactionStatus status) {
                }

                @Override
                public void rollback(TransactionStatus status) {
                }
            };
        }

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomPublisherConfig {
        static final AtomicInteger INVOCATIONS = new AtomicInteger();
        static final OutboxEventPublisher CUSTOM_PUBLISHER = message -> INVOCATIONS.incrementAndGet();

        @Bean
        OutboxEventPublisher customOutboxEventPublisher() {
            return CUSTOM_PUBLISHER;
        }
    }
}

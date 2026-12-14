package com.enterprise.tfx.common.observability;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.logging.LogFile;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.logback.LogbackLoggingSystem;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.mock.env.MockEnvironment;

class LoggingConfigurationTest {

    private static final String SAMPLE_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final LogbackLoggingSystem loggingSystem =
            new LogbackLoggingSystem(LoggingConfigurationTest.class.getClassLoader());

    @AfterEach
    void restoreTestLogging() {
        MDC.clear();
        loggingSystem.cleanUp();
        loggingSystem.initialize(
                new LoggingInitializationContext(new MockEnvironment()),
                "classpath:logback-test.xml",
                null
        );
    }

    @Test
    void builtInSpringBootConfigWritesDailyRollingEcsJsonFile(@TempDir Path tempDir) throws Exception {
        Path logFilePath = tempDir.resolve("tfx-backend.log");
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.application.name", "tfx-backend")
                .withProperty("logging.file.name", logFilePath.toAbsolutePath().toString())
                .withProperty("logging.structured.format.console", "ecs")
                .withProperty("logging.structured.format.file", "ecs")
                .withProperty("logging.logback.rollingpolicy.max-file-size", "50MB")
                .withProperty("logging.logback.rollingpolicy.max-history", "30")
                .withProperty("logging.logback.rollingpolicy.total-size-cap", "2GB");

        initializeDefaults(env);

        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);

        ConsoleAppender<ILoggingEvent> consoleAppender =
                (ConsoleAppender<ILoggingEvent>) root.getAppender("CONSOLE");
        RollingFileAppender<ILoggingEvent> fileAppender =
                (RollingFileAppender<ILoggingEvent>) root.getAppender("FILE");

        assertThat(consoleAppender).isNotNull();
        assertThat(consoleAppender.getEncoder()).isInstanceOf(StructuredLogEncoder.class);
        assertThat(fileAppender).isNotNull();
        assertThat(fileAppender.getEncoder()).isInstanceOf(StructuredLogEncoder.class);
        assertThat(fileAppender.getRollingPolicy()).isInstanceOf(SizeAndTimeBasedRollingPolicy.class);

        SizeAndTimeBasedRollingPolicy<?> policy = (SizeAndTimeBasedRollingPolicy<?>) fileAppender.getRollingPolicy();
        assertThat(policy.getFileNamePattern()).endsWith(".%d{yyyy-MM-dd}.%i.gz");
        assertThat(policy.getMaxHistory()).isEqualTo(30);

        MDC.put("traceId", SAMPLE_TRACE_ID);
        try {
            LoggerFactory.getLogger("com.enterprise.tfx.logging.Probe").info("singleFileEcsProbe");
        } finally {
            MDC.clear();
        }
        loggingSystem.getShutdownHandler().run();

        List<String> lines = Files.readAllLines(logFilePath).stream().filter(s -> !s.isBlank()).toList();
        assertThat(lines).isNotEmpty();
        JsonNode entry = objectMapper.readTree(lines.get(lines.size() - 1));
        assertThat(entry.path("message").asText()).isEqualTo("singleFileEcsProbe");
        assertThat(entry.path("log.level").asText()).isEqualTo("INFO");
        assertThat(entry.path("service.name").asText()).isEqualTo("tfx-backend");
        assertThat(entry.path("traceId").asText()).isEqualTo(SAMPLE_TRACE_ID);
        assertThat(entry.path("@timestamp").asText()).isNotBlank();
    }

    @Test
    void emptyLogFilePropertyDisablesFileAppenderForContainers(@TempDir Path tempDir) throws Exception {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.application.name", "tfx-backend")
                .withProperty("logging.file.name", "")
                .withProperty("logging.structured.format.console", "ecs")
                .withProperty("logging.structured.format.file", "ecs");

        initializeDefaults(env);

        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);

        assertThat(root.getAppender("CONSOLE")).isInstanceOf(ConsoleAppender.class);
        assertThat(root.getAppender("FILE")).isNull();
        try (var files = Files.list(tempDir)) {
            assertThat(files).isEmpty();
        }
    }

    private void initializeDefaults(MockEnvironment env) {
        // Test the exact Spring Boot 3.4 default Logback initialization path (without logback-test.xml override).
        loggingSystem.cleanUp();
        loggingSystem.beforeInitialize();
        LogbackLoggingSystem systemWithDefaults = new LogbackLoggingSystem(LoggingConfigurationTest.class.getClassLoader()) {
            @Override
            protected String[] getStandardConfigLocations() {
                return new String[0];
            }
        };
        systemWithDefaults.initialize(new LoggingInitializationContext(env), null, LogFile.get(env));
    }
}

package com.enterprise.tfx.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring scheduling separately from {@code TfxApplication} so test slices
 * and environments can disable background jobs via {@code tfx.scheduling.enabled=false}.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
        prefix = "tfx.scheduling",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class SchedulingConfig {
}

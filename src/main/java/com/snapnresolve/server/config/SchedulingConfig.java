package com.snapnresolve.server.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on @Scheduled jobs (used by AiClient to keep the AI service awake online).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

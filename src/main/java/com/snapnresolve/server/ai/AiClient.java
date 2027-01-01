package com.snapnresolve.server.ai;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.snapnresolve.server.complaint.Complaint;

/**
 * Talks to the Python AI service (the ai-service folder).
 *
 * Settings (in .env on the laptop, or in Render online):
 *   SNR_AI_URL   e.g. http://localhost:8001  (empty = do not use the AI, only keyword rules)
 *   SNR_AI_KEY   the same secret the AI service has, sent in the X-AI-Key header
 *
 * If the AI does not answer in time, analyze() returns null and the
 * server uses the keyword rules instead, so reporting a problem never breaks.
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final RestClient rest;   // null when SNR_AI_URL is empty
    private final String key;

    public AiClient(@Value("${snr.ai.url:}") String url,
                    @Value("${snr.ai.key:}") String key,
                    @Value("${snr.ai.timeout-seconds:25}") int timeoutSeconds) {
        this.key = key == null ? "" : key.trim();
        String base = url == null ? "" : url.trim();
        if (base.isEmpty()) {
            this.rest = null;
            log.info("AI service is not set (SNR_AI_URL is empty): complaints will use the keyword rules");
            return;
        }
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));   // Render's free plan can take ~30 s to wake up
        this.rest = RestClient.builder().baseUrl(base).requestFactory(factory).build();
        log.info("AI service: {}", base);
    }

    public boolean isEnabled() {
        return rest != null;
    }

    /** Ask the AI about one complaint. Returns null if the AI is off or does not answer. */
    public AiResult analyze(String description, String spot, List<Complaint> candidates) {
        if (rest == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("description", description);
        body.put("spot", spot == null ? "" : spot);
        body.put("candidates", candidates.stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("description", c.getDescription());
            m.put("spot", c.getSpot() == null ? "" : c.getSpot());
            m.put("category", c.getCategory());
            return m;
        }).toList());

        try {
            return rest.post()
                    .uri("/analyze")
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (!key.isEmpty()) {
                            h.set("X-AI-Key", key);
                        }
                    })
                    .body(body)
                    .retrieve()
                    .body(AiResult.class);
        } catch (RestClientException e) {
            log.warn("AI service did not answer ({}), using the keyword rules", e.getMessage());
            return null;
        }
    }

    /**
     * When the server starts, wake the AI up in the background.
     * Online (Render free plan) a sleeping service answers "502" until it has started,
     * which takes 1-2 minutes, so we keep trying every 15 seconds for up to 3 minutes.
     * Until then, new complaints use the keyword rules.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void wakeUpAi() {
        if (rest == null) {
            return;
        }
        Thread thread = new Thread(() -> {
            for (int attempt = 1; attempt <= 12; attempt++) {
                if (ping()) {
                    log.info("AI service is awake");
                    return;
                }
                try {
                    Thread.sleep(15_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            log.warn("AI service did not wake up in 3 minutes: complaints use the keyword rules until it does");
        }, "ai-wake-up");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Every 10 minutes while this server is running, say hello to the AI.
     * Render puts a free service to sleep after 15 minutes without visitors,
     * so this keeps the AI awake for as long as the server itself is being used.
     */
    @Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public void keepAiAwake() {
        if (rest != null && !ping()) {
            log.warn("AI service did not answer the keep-awake call");
        }
    }

    private boolean ping() {
        try {
            rest.get().uri("/health").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }
}

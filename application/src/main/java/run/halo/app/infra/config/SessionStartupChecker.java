package run.halo.app.infra.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * At application startup, check and log whether a ReactiveSessionRepository is present
 * and (if Redis is available) give a quick count of session keys to help verification.
 */
@Component
public class SessionStartupChecker implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(SessionStartupChecker.class);

    private final ApplicationContext context;

    private final ObjectProvider<org.springframework.session.ReactiveSessionRepository> sessionRepoProvider;

    private final ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider;

    public SessionStartupChecker(ApplicationContext context,
                                 ObjectProvider<org.springframework.session.ReactiveSessionRepository> sessionRepoProvider,
                                 ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider) {
        this.context = context;
        this.sessionRepoProvider = sessionRepoProvider;
        this.redisTemplateProvider = redisTemplateProvider;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        try {
            var store = System.getProperty("halo.session.store");
            if (store == null) {
                store = context.getEnvironment().getProperty("halo.session.store", "inmemory");
            }
            log.info("halo.session.store = {}", store);

            var repo = sessionRepoProvider.getIfAvailable();
            if (repo != null) {
                log.info("ReactiveSessionRepository present: {}", repo.getClass().getName());
            } else {
                log.info("No ReactiveSessionRepository bean found in ApplicationContext.");
            }

            var redis = redisTemplateProvider.getIfAvailable();
            if (redis != null) {
                // best-effort check for typical Spring Session key prefix
                try {
                    redis.keys("spring:session:sessions:*")
                        .count()
                        .defaultIfEmpty(0L)
                        .flatMap(count -> Mono.fromRunnable(() -> log.info("Detected {} Spring Session keys in Redis (pattern spring:session:sessions:*)", count)))
                        .subscribe();
                } catch (Exception e) {
                    log.debug("Failed to query Redis for session keys: {}", e.getMessage());
                }
            } else {
                log.info("No ReactiveStringRedisTemplate available (Redis likely not configured).");
            }
        } catch (Exception e) {
            log.warn("SessionStartupChecker failed: {}", e.getMessage());
        }
    }
}

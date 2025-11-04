package run.halo.app.infra.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.ReactiveRedisOperations;

/**
 * Try to register the official Spring Session Redis Reactive repository at runtime
 * when `halo.session.store=redis` and ReactiveRedisOperations is available.
 *
 * We use reflection to avoid compile-time coupling so the feature is optional.
 */
@Configuration
@ConditionalOnProperty(name = "halo.session.store", havingValue = "redis")
public class SpringSessionRegistrar {

    private static final Logger log = LoggerFactory.getLogger(SpringSessionRegistrar.class);

    @Bean(name = "redisReactiveSessionRepository")
    @org.springframework.context.annotation.Primary
    @Role(org.springframework.beans.factory.config.BeanDefinition.ROLE_APPLICATION)
    public org.springframework.session.ReactiveSessionRepository<?> reactive_session_repository(
        org.springframework.context.ApplicationContext ctx) {

        ReactiveRedisOperations<?, ?> redisOps = null;
        // prefer the primary reactiveRedisTemplate, fall back to reactiveStringRedisTemplate
        if (ctx.containsBean("reactiveRedisTemplate")) {
            try {
                redisOps = (ReactiveRedisOperations<?, ?>) ctx.getBean("reactiveRedisTemplate");
            } catch (Exception ignored) {
            }
        }
        if (redisOps == null && ctx.containsBean("reactiveStringRedisTemplate")) {
            try {
                redisOps = (ReactiveRedisOperations<?, ?>) ctx.getBean("reactiveStringRedisTemplate");
            } catch (Exception ignored) {
            }
        }

        if (redisOps == null) {
            log.info("ReactiveRedisOperations bean not available; skipping Redis-backed Spring Session registration.");
            return null;
        }

        try {
            Class<?> repoClass = null;
            String repoClassName = "org.springframework.session.data.redis.ReactiveRedisOperationsSessionRepository";
            try {
                // try context class loader first
                repoClass = Class.forName(repoClassName, true, Thread.currentThread().getContextClassLoader());
            } catch (ClassNotFoundException ex) {
                // fallback to system/default loader
                repoClass = Class.forName(repoClassName);
            }
            var ctor = repoClass.getConstructor(org.springframework.data.redis.core.ReactiveRedisOperations.class);
            var repoInstance = ctor.newInstance(redisOps);

            try {
                var setMethod = repoClass.getMethod("setDefaultMaxInactiveInterval", int.class);
                setMethod.invoke(repoInstance, 1800);
            } catch (NoSuchMethodException ignored) {
                // ignore
            }

            log.info("Registered ReactiveRedisOperationsSessionRepository from spring-session-data-redis.");
            return (org.springframework.session.ReactiveSessionRepository<?>) repoInstance;
        } catch (ClassNotFoundException e) {
            // spring-session-data-redis not on classpath: ignore but log for debugging
            log.info("spring-session-data-redis not present on classpath; using in-memory session repository.");
            return null;
        } catch (Exception e) {
            log.warn("Failed to create ReactiveRedisOperationsSessionRepository: {}", e.toString());
            log.debug("ReactiveRedisOperationsSessionRepository creation error", e);
            return null;
        }
    }

}

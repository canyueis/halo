package run.halo.app.infra.config;

/**
 * Placeholder class kept for compatibility. We intentionally do not reference
 * spring-session-data-redis types directly here to avoid compile-time coupling.
 * The actual ReactiveSessionRepository (if any) will be discovered via
 * ApplicationContext and used by WebServerSecurityConfig when `halo.session.store=redis`.
 */
public class SessionRedisConfig {

}

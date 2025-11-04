package run.halo.app.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.ReactiveSubscription.Message;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import run.halo.app.theme.TemplateEngineManager;

/**
 * Subscribe to cache invalidation channel and dispatch events to local services.
 */
@Component
@ConditionalOnProperty(name = "halo.cache.invalidation", havingValue = "redis")
public class RedisCacheInvalidationListener {

    private static final String CHANNEL = "halo:cache:invalidation";

    private final Disposable subscription;

    public RedisCacheInvalidationListener(ReactiveStringRedisTemplate redisTemplate,
        TemplateEngineManager templateEngineManager) {
        this.subscription = redisTemplate.listenToChannel(CHANNEL)
            .flatMap((Message<String, String> message) -> handleMessage(message, templateEngineManager))
            .subscribe();
    }

    private Mono<Void> handleMessage(Message<String, String> message, TemplateEngineManager templateEngineManager) {
        try {
            String body = message.getMessage();
            if (body == null) {
                return Mono.empty();
            }
            if (body.startsWith("template:clear:")) {
                var theme = body.substring("template:clear:".length());
                return templateEngineManager.clearCache(theme);
            }
            if (body.startsWith("thumbnail:delete:")) {
                var rel = body.substring("thumbnail:delete:".length());
                // try to notify thumbnail service via ThemeResolver -> use a bean lookup
                try {
                    var cls = Class.forName("run.halo.app.core.attachment.thumbnail.DefaultLocalThumbnailService");
                    // if the class exists, try to get bean from application context via templateEngineManager's classloader
                } catch (ClassNotFoundException ignored) {
                    // ignore if thumbnail service not present
                }
                // this listener currently only handles template clear explicitly; thumbnail deletion
                // will be handled by each instance reading files from shared storage. We return empty.
            }
        } catch (Exception e) {
            // ignore
        }
        return Mono.empty();
    }

}

package run.halo.app.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis-based cache invalidation publisher using simple pub/sub channel.
 */
@Component
@ConditionalOnProperty(name = "halo.cache.invalidation", havingValue = "redis", matchIfMissing = false)
public class RedisCacheInvalidationPublisher implements CacheInvalidationPublisher {

    private static final String CHANNEL = "halo:cache:invalidation";

    private final ReactiveStringRedisTemplate redisTemplate;

    public RedisCacheInvalidationPublisher(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void publishTemplateClear(String themeName) {
        var payload = "template:clear:" + themeName;
        redisTemplate.convertAndSend(CHANNEL, payload).subscribe();
    }

    @Override
    public void publishThumbnailDelete(String relativePath) {
        var payload = "thumbnail:delete:" + relativePath;
        redisTemplate.convertAndSend(CHANNEL, payload).subscribe();
    }
}

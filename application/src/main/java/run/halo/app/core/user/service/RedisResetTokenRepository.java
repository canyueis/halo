package run.halo.app.core.user.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Redis-backed ResetTokenRepository implementation.
 */
@Component
@ConditionalOnProperty(name = "halo.reset-token.store", havingValue = "redis")
public class RedisResetTokenRepository implements ResetTokenRepository {

    private static final String PREFIX = "halo:reset-token:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisResetTokenRepository(ReactiveStringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> save(ResetToken resetToken) {
        try {
            var json = objectMapper.writeValueAsString(resetToken);
            return redisTemplate.opsForValue()
                .set(PREFIX + resetToken.tokenHash(), json, Duration.between(java.time.Instant.now(), resetToken.expiresAt()))
                .then();
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }

    @Override
    public Mono<ResetToken> findByTokenHash(String tokenHash) {
        return redisTemplate.opsForValue().get(PREFIX + tokenHash)
            .flatMap(json -> {
                try {
                    return Mono.just(objectMapper.readValue(json, ResetToken.class));
                } catch (JsonProcessingException e) {
                    return Mono.empty();
                }
            });
    }

    @Override
    public Mono<Void> removeByTokenHash(String tokenHash) {
        return redisTemplate.delete(PREFIX + tokenHash).then();
    }
}

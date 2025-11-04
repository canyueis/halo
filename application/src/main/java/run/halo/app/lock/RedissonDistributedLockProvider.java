package run.halo.app.lock;

import java.util.concurrent.locks.ReadWriteLock;
import org.redisson.api.RReadWriteLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Redisson-backed distributed ReadWriteLock provider.
 */
@Component
@ConditionalOnProperty(name = "halo.lock.provider", havingValue = "redisson")
public class RedissonDistributedLockProvider implements DistributedLockProvider {

    private final RedissonClient redissonClient;

    public RedissonDistributedLockProvider(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @Override
    public ReadWriteLock getLock(String key) {
        RReadWriteLock rrw = redissonClient.getReadWriteLock("halo:lock:" + key);
        return new RedissonReadWriteLockWrapper(rrw);
    }
}

package run.halo.app.lock;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import org.redisson.api.RLock;
import org.redisson.api.RReadWriteLock;

/**
 * Adapter to expose Redisson RReadWriteLock as java.util.concurrent.locks.ReadWriteLock.
 */
class RedissonReadWriteLockWrapper implements ReadWriteLock {

    private final RReadWriteLock delegate;

    RedissonReadWriteLockWrapper(RReadWriteLock delegate) {
        this.delegate = delegate;
    }

    @Override
    public Lock readLock() {
        return new RLockAdapter(delegate.readLock());
    }

    @Override
    public Lock writeLock() {
        return new RLockAdapter(delegate.writeLock());
    }

    static class RLockAdapter implements Lock {

        private final RLock rLock;

        RLockAdapter(RLock rLock) {
            this.rLock = rLock;
        }

        @Override
        public void lock() {
            rLock.lock();
        }

        @Override
        public void lockInterruptibly() throws InterruptedException {
            rLock.lockInterruptibly();
        }

        @Override
        public boolean tryLock() {
            return rLock.tryLock();
        }

        @Override
        public boolean tryLock(long time, TimeUnit unit) throws InterruptedException {
            return rLock.tryLock(time, unit);
        }

        @Override
        public void unlock() {
            rLock.unlock();
        }

        @Override
        public Condition newCondition() {
            throw new UnsupportedOperationException("Condition is not supported for Redisson locks");
        }
    }
}

package run.halo.app.lock;

import java.util.concurrent.locks.ReadWriteLock;

/**
 * Abstraction for providing a ReadWriteLock for a given key in distributed environment.
 */
public interface DistributedLockProvider {

    /**
     * Return a ReadWriteLock for the given key.
     *
     * @param key lock key
     * @return ReadWriteLock implementation
     */
    ReadWriteLock getLock(String key);
}

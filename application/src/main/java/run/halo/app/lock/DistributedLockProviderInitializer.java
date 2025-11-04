package run.halo.app.lock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Initialize the DistributedLockProviderHolder on application startup if a provider exists.
 */
@Component
public class DistributedLockProviderInitializer {

    public DistributedLockProviderInitializer(ObjectProvider<DistributedLockProvider> provider) {
        var p = provider.getIfAvailable();
        if (p != null) {
            DistributedLockProviderHolder.set(p);
        }
    }
}

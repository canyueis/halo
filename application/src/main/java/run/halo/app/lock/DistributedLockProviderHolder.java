package run.halo.app.lock;

/**
 * Holder for a global DistributedLockProvider. Default is null (no distributed locks).
 */
public final class DistributedLockProviderHolder {

    private static volatile DistributedLockProvider provider;

    private DistributedLockProviderHolder() {
    }

    public static DistributedLockProvider get() {
        return provider;
    }

    public static void set(DistributedLockProvider p) {
        provider = p;
    }
}

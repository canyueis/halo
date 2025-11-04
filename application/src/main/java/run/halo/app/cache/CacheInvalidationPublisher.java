package run.halo.app.cache;

/**
 * Simple abstraction to publish cache invalidation events across instances.
 */
public interface CacheInvalidationPublisher {

    /**
     * Publish template cache clear event for given theme name.
     */
    void publishTemplateClear(String themeName);

    /**
     * Publish thumbnail deletion event for given relative path.
     */
    void publishThumbnailDelete(String relativePath);

}

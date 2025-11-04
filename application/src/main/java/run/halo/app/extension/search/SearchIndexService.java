package run.halo.app.extension.search;

import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;

/**
 * Simple abstraction for search index operations. Implementations may push to Elasticsearch,
 * OpenSearch or other external search engine.
 */
public interface SearchIndexService {

    Mono<Void> indexPost(Post post);

    Mono<Void> removePost(String postName);

}

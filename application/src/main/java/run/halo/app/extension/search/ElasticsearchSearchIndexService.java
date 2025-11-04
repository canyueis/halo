package run.halo.app.extension.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.elasticsearch.core.ReactiveElasticsearchOperations;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;

/**
 * Elasticsearch-backed SearchIndexService implemented with Spring Data Reactive
 * Elasticsearch operations. Index name and mappings are minimal and can be
 * extended as needed.
 */
@Component
@ConditionalOnProperty(name = "halo.search.backend", havingValue = "elasticsearch")
public class ElasticsearchSearchIndexService implements SearchIndexService {

    private final ReactiveElasticsearchOperations operations;
    private final ObjectMapper objectMapper;

    public ElasticsearchSearchIndexService(ReactiveElasticsearchOperations operations,
                                           ObjectMapper objectMapper) {
        this.operations = operations;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> indexPost(Post post) {
        try {
            var doc = PostDocument.fromPost(post);
            return operations.save(doc)
                .then();
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

    @Override
    public Mono<Void> removePost(String postName) {
        return operations.delete(postName, PostDocument.class)
            .then();
    }
}


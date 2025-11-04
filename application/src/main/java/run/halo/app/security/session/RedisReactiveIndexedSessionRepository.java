package run.halo.app.security.session;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.session.MapSession;
import org.springframework.session.ReactiveMapSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.ReactiveFindByIndexNameSessionRepository;
import org.springframework.session.IndexResolver;
import org.springframework.session.DelegatingIndexResolver;
import org.springframework.session.PrincipalNameIndexResolver;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * A Redis-backed ReactiveIndexedSessionRepository minimal implementation.
 * This is a lightweight implementation that stores serialized MapSession JSON and
 * maintains principal name index sets and per-session index set for cleanup.
 */
@ConditionalOnProperty(name = "halo.session.store", havingValue = "redis")
public class RedisReactiveIndexedSessionRepository implements
    ReactiveIndexedSessionRepository<MapSession> {

    private static final String PREFIX = "halo:sessions:";
    private static final String INDEX_PREFIX = "halo:session:index:"; // index:{indexName}:{indexValue} -> set(sessionId)
    private static final String SESSION_INDEXES = "halo:session:indexes:"; // session:{sessionId} -> set(indexKeyStrings)

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    final IndexResolver<MapSession> indexResolver =
        new DelegatingIndexResolver<>(new PrincipalNameIndexResolver<>(PRINCIPAL_NAME_INDEX_NAME));

    public RedisReactiveIndexedSessionRepository(ReactiveStringRedisTemplate redisTemplate,
        ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    private java.time.Duration defaultMaxInactiveInterval = java.time.Duration.ofSeconds(1800);

    public void setDefaultMaxInactiveInterval(java.time.Duration interval) {
        this.defaultMaxInactiveInterval = interval;
    }

    @Override
    public Mono<MapSession> createSession() {
        MapSession session = new MapSession();
        session.setMaxInactiveInterval(this.defaultMaxInactiveInterval);
        return Mono.just(session);
    }

    @Override
    public Mono<Void> save(MapSession session) {
        try {
            String json = objectMapper.writeValueAsString(session);
            var key = PREFIX + session.getId();
            var ttl = session.getMaxInactiveInterval();
            var ops = redisTemplate.opsForValue().set(key, json, ttl != null ? ttl : defaultMaxInactiveInterval);
            // update indexes: compute index keys and maintain sets
            Map<String, String> indexEntries = new HashMap<>();
            indexResolver.resolveIndexesFor(session).forEach((n, v) -> indexEntries.put(n, v));
            Mono<Void> updateIndexes = Mono.empty();
            if (!indexEntries.isEmpty()) {
                var indexKeyStrings = indexEntries.entrySet().stream()
                    .map(e -> e.getKey() + "::" + e.getValue()).collect(Collectors.toSet());
                // add sessionId to each index set and record session's index keys
                for (var e : indexEntries.entrySet()) {
                    var idxKey = INDEX_PREFIX + e.getKey() + ":" + e.getValue();
                    redisTemplate.opsForSet().add(idxKey, session.getId()).subscribe();
                }
                redisTemplate.opsForSet().add(SESSION_INDEXES + session.getId(), indexKeyStrings.toArray(new String[0]))
                    .subscribe();
            }
            return ops.then();
        } catch (JsonProcessingException ex) {
            return Mono.error(ex);
        }
    }

    @Override
    public Mono<MapSession> findById(String id) {
        return redisTemplate.opsForValue().get(PREFIX + id)
            .flatMap(json -> {
                try {
                    var session = objectMapper.readValue(json, MapSession.class);
                    return Mono.just(session);
                } catch (JsonProcessingException e) {
                    return Mono.empty();
                }
            });
    }

    @Override
    public Mono<Void> deleteById(String id) {
        var sessionKey = PREFIX + id;
        var sessionIndexesKey = SESSION_INDEXES + id;
        return redisTemplate.opsForSet().members(sessionIndexesKey)
            .collectList()
            .flatMap(list -> {
                var removeMembers = Flux.fromIterable(list)
                    .flatMap(idx -> {
                        // idx expected as indexName::indexValue
                        var parts = idx.split("::", 2);
                        if (parts.length != 2) {
                            return Mono.empty();
                        }
                        var idxKey = INDEX_PREFIX + parts[0] + ":" + parts[1];
                        return redisTemplate.opsForSet().remove(idxKey, id).then();
                    }).then();
                return removeMembers.then(redisTemplate.delete(sessionKey)).then(redisTemplate.delete(sessionIndexesKey)).then();
            });
    }

    @Override
    public Mono<Map<String, MapSession>> findByIndexNameAndIndexValue(String indexName,
        String indexValue) {
        var idxKey = INDEX_PREFIX + indexName + ":" + indexValue;
        return redisTemplate.opsForSet().members(idxKey)
            .flatMap(id -> redisTemplate.opsForValue().get(PREFIX + id)
                .flatMap(json -> {
                    try {
                        var session = objectMapper.readValue(json, MapSession.class);
                        return Mono.just(session);
                    } catch (JsonProcessingException e) {
                        return Mono.empty();
                    }
                }))
            .collectMap(Session::getId, s -> s);
    }

    @Override
    public Mono<Map<String, MapSession>> findByPrincipalName(String principalName) {
        return findByIndexNameAndIndexValue(PRINCIPAL_NAME_INDEX_NAME, principalName);
    }
}

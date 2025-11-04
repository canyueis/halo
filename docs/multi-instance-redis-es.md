# 多实例部署快速验证（Redis + Elasticsearch 示例）

下面给出一个最小的 docker-compose 示例用于在本地验证多实例部署下的会话共享与搜索索引功能。此示例包含：MySQL、Redis、Elasticsearch 和两个 Halo 实例。

注意：该示例用于开发/验证目的，生产环境请根据安全与性能要求做额外配置（网络、认证、持久化、资源限制）。

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: halo
    ports:
      - 3306:3306
    volumes:
      - mysql-data:/var/lib/mysql

  redis:
    image: redis:7
    ports:
      - 6379:6379

  elasticsearch:
    image: docker.elastic.co/elasticsearch/elasticsearch:8.10.2
    environment:
      - discovery.type=single-node
      - xpack.security.enabled=false
      - "ES_JAVA_OPTS=-Xms512m -Xmx512m"
    ulimits:
      memlock:
        soft: -1
        hard: -1
    ports:
      - 9200:9200
    volumes:
      - es-data:/usr/share/elasticsearch/data

  halo-1:
    image: halo-dev/halo:local
    depends_on:
      - mysql
      - redis
      - elasticsearch
    environment:
      - SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/halo?useSSL=false&characterEncoding=UTF-8
      - SPRING_DATASOURCE_USERNAME=root
      - SPRING_DATASOURCE_PASSWORD=root
      - SPRING_REDIS_HOST=redis
      - SPRING_REDIS_PORT=6379
      - HALO_SESSION_STORE=redis
      - HALO_SEARCH_BACKEND=elasticsearch
    ports:
      - 8091:8091

  halo-2:
    image: halo-dev/halo:local
    depends_on:
      - mysql
      - redis
      - elasticsearch
    environment:
      - SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/halo?useSSL=false&characterEncoding=UTF-8
      - SPRING_DATASOURCE_USERNAME=root
      - SPRING_DATASOURCE_PASSWORD=root
      - SPRING_REDIS_HOST=redis
      - SPRING_REDIS_PORT=6379
      - HALO_SESSION_STORE=redis
      - HALO_SEARCH_BACKEND=elasticsearch
    ports:
      - 8092:8091

volumes:
  mysql-data:
  es-data:
```

启动后验证要点：

- 启用 Redis 会话：设置环境变量 `HALO_SESSION_STORE=redis`（或在 `application.yml` 中配置 `halo.session.store=redis`）。
- 确认 Spring Session bean：应用启动日志中应有 `ReactiveSessionRepository present: ...` 的信息（由 `SessionStartupChecker` 打印）。
- 检查 Redis 的会话 key：

```bash
# 列出 Spring Session 键
redis-cli keys "spring:session:sessions:*"
```

- 发布文章后在 Elasticsearch 中查询索引：

```bash
# 查询 ES 索引中的文档数量（假设 indexName=halo-posts）
curl -s http://localhost:9200/halo-posts/_count | jq
```

常见问题：
- 如果 `ReactiveSessionRepository` 未注册，可能是缺少 `spring-session-data-redis` 依赖或没有配置 Redis 连接。请确保依赖存在并在运行时 classpath 可见。
- 如果在 Redis 中看不到 session keys，检查 `spring.session` 前缀是否被改写（项目或 Spring Boot 配置），以及应用是否成功连接到 Redis。

下一步：我可以自动化一个小脚本在容器中检查 bean/keys（可选），或继续把 Spring Session 切换的验证步骤做成单元/集成脚本。请告诉我你更偏好哪种方式。

快速 smoke-test 脚本（推荐）

仓库包含一个方便的脚本 `scripts/smoke/run_smoke.sh`，会执行以下动作：

- 使用 `./gradlew :application:bootJar` 构建 jar
- 使用根目录 `Dockerfile` 构建镜像 `halo-smoke:local`
- 使用 `docs/docker-compose-smoke.yml` 启动 Redis + Halo 单实例（会传入 `HALO_SESSION_STORE=redis`）
- 打印 `halo` 容器启动日志片段并在 Redis 上查询 `spring:session:sessions:*` 键

运行（在有 Docker/Docker Compose 权限的环境下）：

```bash
chmod +x scripts/smoke/run_smoke.sh
./scripts/smoke/run_smoke.sh
```

如果你希望我在仓库中把这个 smoke 流程进一步自动化（例如：自动检查日志中是否出现 `ReactiveSessionRepository present` 的信息，或自动启动第二个 Halo 实例做跨实例会话验证），我也可以接着实现。
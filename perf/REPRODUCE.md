# 复现三组商品列表压测

使用专用数据库和 Redis，保留 Flyway 初始化的 9 款腕表、2 个仓库。脚本比较原课程版、聚合 SQL 版、聚合 SQL + Redis 版。后两组使用同一个 JAR，通过 `STORE_CATALOG_CACHE_ENABLED` 切换。压测读取的是完整商品列表，JMeter 对响应中的腕表名称做断言，脚本还要求三种配置首次返回的 JSON 字节完全相同。

## 环境

JDK 17、Docker、Maven、Python 3、Apache JMeter 5.6.3。为 `JAVA_HOME` 设置 JDK 根目录，命令在 Montclaire 2.0 的根目录执行。原版 JAR 来自课程作业的 `mvn -pl store-app -am package`。

```bash
mvn -B verify
export BASELINE_JAR="/path/to/original/store-app/target/store-app-0.0.1-SNAPSHOT.jar"
export JMETER="/path/to/apache-jmeter-5.6.3/bin/jmeter"
export DB_CONTAINER="montclaire-benchmark-db" STORE_DB_PORT=25432 REDIS_PORT=26379
docker run -d --name "$DB_CONTAINER" -p "127.0.0.1:$STORE_DB_PORT:5432" \
  -e POSTGRES_USER=store -e POSTGRES_PASSWORD=store -e POSTGRES_DB=store_db \
  postgres:16 -c shared_preload_libraries=pg_stat_statements
docker run -d --name montclaire-benchmark-redis -p "127.0.0.1:$REDIS_PORT:6379" redis:7-alpine
until docker exec "$DB_CONTAINER" pg_isready -U store -d store_db; do sleep 1; done
docker exec "$DB_CONTAINER" psql -U store -d store_db -c 'CREATE EXTENSION IF NOT EXISTS pg_stat_statements'
bash perf/compare.sh data/bench-001
```

每次使用新的空输出目录。三个变体依次独占同一业务端口，默认 28080；指标端口默认 29091。脚本每组启动一次 Store，依次测试 50、100、500 个闭环虚拟用户。每档先用同等并发预热 10 秒，再正式采样 60 秒（含 5 秒升压）。三组均关闭异步订单处理与配送监听。两个改造版本均关闭业务限流，以便从同一台压测机测量目录读取能力。正常运行的 Store 默认开限流。

## 数据口径

- `*.jtl` 是 JMeter 的逐请求 CSV。P95 是全部正式样本耗时的 nearest-rank 第 95 百分位；平均耗时包含失败样本。QPS 使用请求总数除以第一条请求开始到最后一条请求完成的秒数。
- `*.json` 保存汇总。错误包含 HTTP、传输和断言失败。成功数等于 `samples - errors`。
- `sql` 是两次快照之间，以商品表或库存表为 FROM 的 SELECT 调用总数，由独立 PostgreSQL 的 `pg_stat_statements` 计数。用它除以成功请求数，得到每次成功浏览的商品及库存 SQL 数量。Cookie、会话与其他表不在这个指标中。若并发运行别的目录调用，计数会受到影响。
- Redis 命中率按正式采样前后的商品缓存计数器差值计算。预热、静态资源、支付、下单与图片传输均不计入请求样本。

结束后可以停止本次创建的两个专用容器：

```bash
docker stop "$DB_CONTAINER" montclaire-benchmark-redis
```

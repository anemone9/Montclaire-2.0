# Montclaire 2.0 · 多仓腕表商城

Java 后端个人改造项目，基于 COMP5348 小组作业 Montclaire Online Store。前端继续使用原来的九款腕表、商品图和 React 页面。个人版本围绕一个实际问题展开：买家刷新商品列表时，如何减少数据库往返，同时看到刚被其他订单预留的库存？

**实测结果**　100 并发、每组 60 秒的本机腕表列表测试中，课程原版、聚合 SQL 版、聚合 SQL + Redis 版分别达到 **1,576、4,131、5,729 请求/秒**，P95 分别为 **104、51、32 ms**。三组均无失败样本。

- [性能报告、环境与复现步骤](perf/REPORT.md)
- [功能验收记录](docs/验证记录.md)
- [个人贡献与简历文案](docs/个人贡献与简历.md)
- [课程原版说明及团队分工](docs/course/README-original.md)

## 后端结构

```mermaid
flowchart LR
    UI[腕表商城 React] --> API[Store / Spring Boot]
    API -->|商品资料、Session、限流| R[(Redis)]
    API -->|库存汇总、结算价格、订单事务| DB[(PostgreSQL)]
    API -->|支付与派单| S[Bank、DeliveryCo]
    S -->|配送事件| MQ[RabbitMQ]
    API <-->|消费配送事件、发送通知| MQ
    MQ --> E[EmailService]
    P[Prometheus] -->|抓取指标| API
    G[Grafana] --> P
```

| 业务 | 个人版本的实现 | 入口 |
|---|---|---|
| 商品列表、详情 | Cache Aside 缓存 ID、品名与展示价格。列表用一次分组查询汇总所有仓的可售量；详情只聚合指定商品。有商品无库存行时返回 0。 | [商品查询](store-app/src/main/java/com/comp4348/store/orderinitiation/service/ProductCatalogService.java) |
| 热点与不存在的商品 | 单 JVM 内用 64 组锁合并并发重建；正常条目 TTL 为 240–360 秒，空结果 20–30 秒。Redis 读取失败时回源。 | [资料缓存](store-app/src/main/java/com/comp4348/store/orderinitiation/service/ProductMetadataCache.java) |
| 调价一致性 | 拥有 CATALOG_ADMIN 角色的用户可调用 PUT /api/admin/products/{id}/price。事务提交后同步删除列表、详情及回填凭据；慢读者写缓存前必须通过 Lua 校验。 | [调价事务](store-app/src/main/java/com/comp4348/store/orderinitiation/service/ProductPriceService.java) · [条件回填](store-app/src/main/resources/publish-catalog.lua) |
| 跨实例登录与限流 | Spring Session Redis 共享登录态和 CSRF 会话。固定窗口限流覆盖登录（10 次/IP/分钟）、商品读（30 次/IP/秒）、下单（5 次/账号/分钟）。超额返回 429 和 Retry-After。 | [请求策略](store-app/src/main/java/com/comp4348/store/config/ApiRateLimits.java) · [Lua 计数](store-app/src/main/resources/rate-limit.lua) |
| 监控与回归 | Actuator 暴露 Prometheus 指标，Grafana 展示列表吞吐、缓存命中率、429 速率和数据库连接。Maven 回归覆盖原有交易链路，额外的真实中间件测试覆盖两个 Store 实例。 | [监控配置](ops/) · [双实例回归](scripts/verify-redis.py) |

下单时，Store 在数据库事务中读取价格、按固定顺序锁定商品库存行并预留库存。Redis 中的展示价格可以在短时间内滞后；客户端无法用展示价格覆盖订单金额。若数据库提交后进程退出或 Redis 删除失败，已缓存的价格可能保留到 TTL 结束。回填凭据解决的是失效成功后的旧值回写。Redis 故障时匿名商品浏览可以回源；登录及已有会话依赖 Redis。限流按应用看到的客户端地址计数，本地部署直接连接 Store。

## 启动个人版本

需要 JDK 17、Maven 和 Docker Compose。在项目根目录运行：

```bash
mvn -B verify
docker compose --profile backend --profile monitoring up --build -d
cd frontend
npm ci
npm run dev
```

Vite 页面使用 http://localhost:5173，Store 使用 http://localhost:8080。课程演示顾客为 `customer`，密码为 `COMP5348`。该账号默认只有顾客权限。管理员调价测试会在独立数据库中创建临时管理员。

打开 http://localhost:3000 查看名为 **Montclaire Store** 的 Grafana 仪表盘，本地首次登录使用 Grafana 默认初始账号 `admin/admin`。Prometheus 位于 http://localhost:9090，Store 的指标端点位于 http://localhost:9091/actuator/prometheus。启动后先浏览几次商品，再等待抓取周期。停止环境使用 `docker compose --profile backend --profile monitoring down`。

也可以只运行 `docker compose up -d` 启动 PostgreSQL、RabbitMQ 和 Redis，然后执行 `bash scripts/run-local.sh` 在本机启动四个 Java 服务。前端摄影素材位于现有工作副本的 `frontend/reference/`，原作业将其排除在 Git 之外。

## 验证

```bash
mvn -B verify
python3 scripts/verify-redis.py
```

第二条命令启动临时数据库、Redis 和两个 Store JVM，并用同一个浏览器会话依次访问两个实例，完成登录、调价、下单、跨实例限流和注销。还会关闭临时 Redis，验证匿名浏览回源。测试退出时清理自己的容器和进程。原有支付、配送、退款、出库和消息重试的课程贡献详见原版说明。

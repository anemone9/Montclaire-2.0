---
title: Montclaire 2.0 · 多仓腕表商城
---
# Montclaire 2.0

基于 COMP5348 团队商城的个人后端改造。九款腕表由两个仓库供货，客户刷新列表时可以看到最新可售量。商品名称与展示价格由 Redis 缓存，预留库存和下单计价由 PostgreSQL 事务处理。

## 商品列表实测

| 实现 | 每次浏览的商品及库存 SQL | 成功请求/秒 | P95 |
|---|---:|---:|---:|
| 课程原版 | 10 | 1,576 | 104 ms |
| 聚合库存 SQL | 2 | 4,131 | 51 ms |
| 聚合 SQL + Redis | 1 | 5,729 | 32 ms |

Apple M5 本机 JMeter 测试，每组 100 并发、预热 10 秒、采样 60 秒。三组均无失败样本。测试期间关闭单 IP 限流。[九组数据与测试条件](https://github.com/anemone9/Montclaire-2.0/blob/main/perf/REPORT.md)

## 后端实现

- 商品缓存支持随机过期、空结果缓存与并发重建控制。调价事务提交后清除缓存，Lua 校验回填凭据，防止慢查询重新写入旧价格。
- 两个 Store 实例共享 Redis 会话和限流计数。真实中间件测试覆盖跨实例登录、注销、库存变动和 Redis 故障时的匿名浏览。
- 本地 Docker Compose 可启动交易链路、Prometheus 和 Grafana，仓库提供部署步骤和回归脚本。

[查看源码和运行说明](https://github.com/anemone9/Montclaire-2.0) · [后端验证记录](https://github.com/anemone9/Montclaire-2.0/blob/main/docs/验证记录.md)

# Member B：支付、配送请求与故障恢复

本实现位于 `member-b/payment-failure-recovery`，基于 A 的 `origin/xuantao/member-a-order-initiation`。
B 的成功路径最终停在 `DISPATCHED`。C 仍需实现配送状态落库、取货/运输/送达通知及丢件处理。
`DeliveryStatusListener` 原先是抛异常的占位代码，因此现在默认不启动它；消息保留在持久化队列里，等 C 完成后再设置 `store.delivery-tracking.enabled=true`。
前端分支尚未合入；本指南用真实 HTTP API 演示，不依赖前端模拟数据。

## 1. 启动

需要 JDK 17+、Maven 3.9+、Docker Desktop 和 Python 3（演示脚本只用标准库）。
在仓库根目录执行：

```bash
mvn clean install
export DELIVERY_LOSS_PROBABILITY=0
export STORE_DISPATCH_DELAY_SECONDS=10
docker compose up -d
```

等待 `docker compose ps` 显示 PostgreSQL 和 RabbitMQ healthy，然后：

```bash
bash scripts/run-local.sh
```

该脚本启动四个 JAR，日志位于 `data/logs/`。另开一个终端查看日志：

```bash
tail -f data/logs/store-app.log data/logs/bank-service.log
```

四个服务日志都出现 `Started` 后，在另一个终端运行：

```bash
python3 scripts/demo-member-b.py happy
```

默认地址：Store `8080`、Bank `8081`、DeliveryCo `8082`、EmailService 是日志消费者，没有 HTTP 接口。
RabbitMQ 管理页面为 `http://localhost:15672`，用户名和密码均为 `guest`。
按 Ctrl+C 停止启动脚本所创建的四个 Java 服务。基础设施用 `docker compose stop` 停止，数据保留。

如果希望从 IDEA 启动，分别运行四个模块的主类，或在四个终端运行：

```bash
mvn -pl bank-service spring-boot:run
mvn -pl deliveryco-service spring-boot:run
mvn -pl emailservice spring-boot:run
mvn -pl store-app spring-boot:run
```

Bank/DeliveryCo 使用文件 H2，不再在每次启动后重置。默认文件路径相对于启动工作目录；运行脚本在仓库根目录启动，文件在 `data/bank.mv.db` 和 `data/delivery.mv.db`。
固定一种启动方式/工作目录，或者设置绝对路径 `BANK_DB_URL`、`DELIVERY_DB_URL`，避免切换启动方式时误用不同数据库。
Postgres 由 Flyway 初始化，包含 `customer / COMP5348`、商品和多仓库库存；Bank 首次初始化提供 `customer-1` 余额 1000 和 `store` 余额 0。

### 已有其他程序占用端口

不用停止其他项目。例如本机已有 5432 和 8080 被占用，可以使用：

```bash
export STORE_DB_PORT=55432
export RABBIT_PORT=5673
export RABBIT_MANAGEMENT_PORT=15673
export STORE_HTTP_PORT=8180
export BANK_HTTP_PORT=8181
export DELIVERY_HTTP_PORT=8182
export EMAIL_HTTP_PORT=8183
export DELIVERY_LOSS_PROBABILITY=0
export STORE_DISPATCH_DELAY_SECONDS=10
docker compose up -d
bash scripts/run-local.sh
```

对应演示命令：

```bash
python3 scripts/demo-member-b.py happy \
  --store http://localhost:8180 --bank http://localhost:8181 --delivery http://localhost:8182
```

所有示例中的 scenario 都可以使用相同三个 URL 参数。

## 2. 正常处理逻辑

1. A 在一个数据库事务里创建订单、分配一个或多个仓库、预留库存，订单变为 `STOCK_RESERVED`。
2. B 每秒扫描尚未创建处理任务的预留订单，写入 `processing_task`。订单本身就是持久化交接点，即使创建任务前 Store 重启，也会再次扫描到订单。
3. 工作线程领取任务：先锁订单，再锁任务行；生成一个 30 秒的租约和唯一 token。同一任务的有效租约只允许一个工作线程领取。
4. 在短事务内，把订单改成 `PAYMENT_PENDING`，创建唯一的 `Payment(PENDING)`；提交后才调用 Bank，避免网络请求长时间占用库存锁。
5. Bank 根据 `Idempotency-Key: order:<id>:payment` 保存转账回执；回执与账户余额变化在同一事务里提交。重复的相同请求返回原结果；同一键但金额或账户不同则返回 409。
6. 银行确认成功后，B 在一个事务内保存回执、标记支付成功、把订单改为 `PAYMENT_CONFIRMED`，任务进入 `DISPATCH`。
7. 等待可配置的发货延迟（默认 3 秒，演示推荐 10 秒），给取消操作留出窗口。B 与取消逻辑使用相同订单锁，只有其中一个能先取得订单；B 将状态改为 `DISPATCHING` 后，客户不能再取消。
8. B 构造包含收货地址、各仓库商品及数量的配送请求。DeliveryCo 用订单 ID 作为唯一业务键，保存请求和进度；重复请求返回成功，不创建第二份配送。
9. 收到 DeliveryCo 的成功响应后，调用 A 的 `OrderWorkflowService.confirmDispatch()`，在一个事务里最终扣减库存、清除预留量、改成 `DISPATCHED` 并完成任务。

```mermaid
sequenceDiagram
    participant A as A / Order API
    participant DB as Store DB
    participant B as B / Worker
    participant Bank
    participant Delivery as DeliveryCo
    A->>DB: 创建订单 + 预留库存
    B->>DB: 创建/领取持久化任务
    B->>Bank: 转账（固定 payment key）
    Bank-->>B: 持久化转账结果
    B->>DB: Payment 成功 + PAYMENT_CONFIRMED
    B->>DB: 领取发货权限 / DISPATCHING
    B->>Delivery: 地址 + 各仓库商品数量
    Delivery-->>B: 持久化接受 / 202
    B->>DB: 最终扣库存 + DISPATCHED + DONE
```

`ProcessingWorker` 只调度；`TaskCoordinator` 负责事务和状态；`BankClient`、`DeliveryCoClient` 负责有超时的 REST 调用。
状态转换和库存算术统一使用 A 的 `OrderWorkflowService`。

## 3. 两个主要故障场景

### 场景一：银行暂时不可用，恢复后继续处理

```bash
python3 scripts/demo-member-b.py bank-outage
```

脚本先把 Bank 改为 `UNAVAILABLE`，然后下单。Bank 返回 503，B 记录失败次数、原因和下一次重试时间。
此时订单维持 `PAYMENT_PENDING`，库存保持预留，客户余额不变，也不会发送配送请求。
脚本读到失败记录后恢复 Bank，B 使用同一个幂等键重试，最终走到 `DISPATCHED`。
脚本验证一次扣款、一份配送、库存已最终扣减。

人工操作开关：

```bash
curl -s http://localhost:8081/simulation/mode \
  -H 'Content-Type: application/json' -d '{"mode":"UNAVAILABLE"}'
curl -s http://localhost:8081/simulation/mode \
  -H 'Content-Type: application/json' -d '{"mode":"NORMAL"}'
```

也可以真正停止 Bank，然后再次启动；它使用持久化 H2，余额与幂等回执仍然存在。
如果 Store 也重启，任务/订单会从 Postgres 恢复；崩溃时尚未完成的租约最多等 30 秒失效后重新领取。

### 场景二：操作已成功，但响应丢失，重复请求不会重复执行

银行版本：

```bash
python3 scripts/demo-member-b.py bank-response-loss
```

Bank 完成扣款并提交回执后，模拟一次 504。
B 无法确定是否扣款，保留订单和库存，重试相同的 `order:<id>:payment`。
Bank 返回已保存的回执，所以不会再次扣款。查看 Bank 日志会看到 `committed` 和 `replay`。

同一机制也适用于配送：

```bash
python3 scripts/demo-member-b.py delivery-response-loss
```

DeliveryCo 先持久化接受配送，再模拟一次 504。B 暂时维持 `DISPATCHING` 和预留库存，重试相同的配送请求。
DeliveryCo 返回已有记录。B 只进行一次库存最终扣减。

这两个场景体现部分组件不可用时的恢复，以及不确定结果下的幂等重试。
`LOSE_RESPONSE_ONCE` 是提交之后返回 504 的模拟开关；真实网络断线也会产生同类未知结果。

## 4. 取消、退款及失败通知

```bash
python3 scripts/demo-member-b.py cancel
```

脚本等待付款成功，在配送请求发送前取消，验证客户余额恢复、库存预留释放且没有配送记录。
启动 Store 时推荐设置 `STORE_DISPATCH_DELAY_SECONDS=10`，方便观察和操作。

- 客户取消通过 `POST /api/orders/{id}/cancel`，由登录会话确认订单所属人。
- A 的共享规则恢复库存；B 将退款放进持久化任务。
- 如果付款请求正在进行，取消不会假设“尚未扣款”。先用原 payment key 核实最终结果；若实际已扣款，再退款，绝不重新打开取消订单。
- 退款是逆向转账，用独立键 `order:<id>:refund`，所以退款重试也不会多次退钱。
- 明确的银行业务拒绝（如余额不足）会取消订单、释放库存并生成取消通知。
- 明确拒绝的配送请求（400/422）会恢复库存并安排退款；网络超时/5xx 保留状态重试，避免实际已配送却错误恢复库存。
- 取消、退款成功或退款明确失败的通知，在状态更新的同一事务里写入 `integration_email_outbox`。发送器等待 RabbitMQ publisher confirm，并检查是否成功路由；RabbitMQ 不可用时留在表中稍后发送。
- EmailService 打印邮件日志，不实际发邮件。消息发布是至少一次语义：发布成功后、标记已发布前崩溃时，日志可能重复。这里不宣称邮件恰好一次；C 可按 message ID 做持久化去重。
- 退款明确被拒绝时，支付保持 `SUCCEEDED`，订单保持 `CANCELLED`，任务显示 `BLOCKED` 并发出退款失败通知，需人工核查；不会虚报退款成功。未知结果会重试，明确拒绝回执不使用同一键强行再次扣款。

C 可以在明确失败（例如丢件）后先调用 `OrderWorkflowService.cancelAfterFailure(id)`，再调用 `RefundService.refund(order)` 或 `TaskCoordinator.enqueueRefund(id)`，使用相同的退款机制。
C 仍需完成自己的配送状态、丢件逻辑以及取货/运输/送达通知。

## 5. 查看运行证据

需要登录会话的客户 API：

| API | 用途 |
|---|---|
| `GET /api/auth/csrf` | 获取当前 CSRF token |
| `POST /api/auth/login` | 登录，登录后再次获取 CSRF token |
| `GET /api/products` | 商品与可用数量 |
| `POST /api/orders` | 下单：`productId`、`quantity`、`deliveryAddress` |
| `GET /api/orders/{id}` | 订单状态、库存状态与分配 |
| `GET /api/orders/{id}/processing` | 任务阶段、尝试次数、下一次重试、错误、支付状态 |
| `POST /api/orders/{id}/cancel` | 取消自己尚未发送配送请求的订单 |

Python 演示脚本已处理 Cookie、会话轮换和 CSRF。浏览器前端对接时应使用 `credentials: 'include'`，并为写请求携带最新 CSRF token。

模拟服务提供本地演示接口：

```bash
curl -s http://localhost:8081/simulation/accounts
curl -s http://localhost:8081/simulation/transfers
curl -s http://localhost:8082/simulation/deliveries
```

查询 Store 数据库（只读）：

```bash
docker compose exec postgres psql -U store -d store_db -c \
  "SELECT id,status,stock_status FROM orders ORDER BY id;"
docker compose exec postgres psql -U store -d store_db -c \
  "SELECT order_id,status,amount,bank_reference FROM payment ORDER BY order_id;"
docker compose exec postgres psql -U store -d store_db -c \
  "SELECT * FROM processing_task ORDER BY order_id;"
docker compose exec postgres psql -U store -d store_db -c \
  "SELECT warehouse_id,product_id,quantity_on_hand,quantity_reserved FROM warehouse_stock;"
```

队列 `delivery.status.queue` 中的配送事件会等待 C 完成消费者。该队列的积累不代表 B 的支付/发货失败。

## 6. 设计理由与限制（报告可据此展开）

- ORM/JPA 访问业务数据，Flyway 管理 Store 表结构；没有业务层手写 SQL。数据库行锁与事务保护订单、支付、库存一致性。
- 数据库任务队列负责 A → B 的可靠交接，REST 与超时用于 Bank/DeliveryCo，RabbitMQ 用于配送状态和邮件。不是把同步 HTTP 的异常简单重试几次后丢掉订单。
- 外部调用不在 Store 数据库事务内；事务不能跨 REST 原子提交。因此使用持久化任务、外部幂等回执和补偿退款达成最终一致性。
- Store 重启后的任务恢复依赖数据库；银行和配送服务的去重也持久化，进程内 Set 不够。
- 任务有租约和 token，过期工作线程的结果不能覆盖新线程结果。远程幂等键处理仍可能发生的并发重复调用。
- 重试间隔指数增长，最多 30 秒；连接与响应超时分别为 2 秒。暂时故障不限次数重试，避免未知扣款结果被直接当失败。
- 明确的配置/契约类 4xx（除了 408/429）显示 `BLOCKED`，保留证据等待核查；不会无限重复错误参数或擅自发货。
- 可用性取舍：银行不可用时下单仍可保存，但付款和发货等待恢复；库存预留可能较久，客户可取消。未来可加预留期限，不过必须先核实在途支付结果。
- 模拟服务控制接口只用于本地作业演示，未实现生产管理员认证。重要业务数据持久化；故障开关属于可重设的模拟配置。
- 持久化不能代替幂等：不能只删除 Bank 数据库而保留 Store 待处理任务，否则会丢失去重凭据。重复演示会真实消耗库存和余额；脚本不会自动删除或重置任何数据。

## 7. 验证与课程交付

```bash
mvn test
```

本次已验证：`mvn clean install` 通过 54 个测试；真实四服务 + PostgreSQL/RabbitMQ 联调通过正常跨仓订单、银行宕机恢复、银行响应丢失、配送响应丢失、取消退款五个脚本场景。另通过实际四服务重启验证：银行不可用时保存的待付款任务在重启后自动恢复，原有转账/配送记录保留，无重复扣款或配送。

新增测试覆盖真实 PostgreSQL 事务/锁、付款拒绝、宕机恢复、响应丢失、多仓库配送请求、租约隔离、库存扣减、取消与晚到付款、退款故障；Bank/DeliveryCo 的数据库集成测试验证并发重复请求和提交后响应丢失。

仍需整个小组完成：前端对接、C 的配送生命周期、ERD、少于 15 页的报告、课程指定 GitHub 仓库及贡献记录、AI Tools Usage Form、演示和个人问答。
不要把本指南直接当成报告；每个人应能解释并检查自己系统的数据与日志。

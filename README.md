# PolicyMind

PolicyMind 是一个可配置的信息监测平台。一个监测任务可组合多个信息源、关键词、执行计划与分类规则；系统收集候选页面、提取正文、去重、存档，并留下可追溯的通知记录。

## V1 范围

- Spring Boot 管理 API：配置与持久化的唯一权威入口。
- Python Agent：按计划执行采集、提取、去重、分类和通知编排。
- 内置轻量管理界面（由 Spring Boot 提供）。
- MySQL 8 与 Redis 7 的本地 Docker 运行环境。
- Firecrawl 作为可选采集提供方；密钥仅从运行环境读取，不写入仓库。

## 目录

| 目录 | 职责 |
| --- | --- |
| `backend/` | Spring Boot 管理 API、网页界面与数据持久化 |
| `agent/` | Python 采集与处理 Worker |
| `sql/` | 版本化 MySQL 架构和种子数据 |
| `docs/` | 架构与实施记录 |

## 下一步

当前已完成 V1 的架构约束、数据模型、本地服务编排、任务配置与 Agent 写入闭环。Firecrawl 采集使用官方 v2 Search API；采集器默认检索最近 1 个月信息。访问 `http://localhost:8080` 可查看关键词命中、Firecrawl 实时余额、每日执行时间，并可发起一次手动采集。采集服务会常驻运行，按任务配置的 `Asia/Shanghai` 时间执行；手动采集会进入队列再由采集服务领取。手动采集会消耗 Firecrawl 额度。

# V1 架构

## 设计约束

1. **配置即业务逻辑**：信息源、关键词、计划、分类与通知阈值均为数据，不固化在代码分支中。
2. **Agent 负责编排，技能负责能力**：`search`、`extract`、`deduplicate`、`classify`、`notify` 具有独立输入输出契约，可替换实现。
3. **API 拥有持久状态**：Java 服务是 source、task 与 article 的唯一权威；Python Agent 通过内部 API 汇报执行结果。
4. **先确定性去重，后语义去重**：规范化 URL 的哈希阻止重复采集；内容哈希识别更新和镜像页面。

```mermaid
flowchart LR
  UI[管理界面] --> API[Spring Boot API]
  API --> DB[(MySQL)]
  API --> Cache[(Redis)]
  Agent[Python Agent] -->|读取启用任务| API
  Agent --> Search[检索技能]
  Search --> FC[Firecrawl]
  Agent --> Extract[提取技能]
  Agent --> Dedup[去重技能]
  Dedup --> API
  Agent --> Classify[分类技能]
  Agent --> Notify[通知技能]
```

## 迭代边界

V1 启动不依赖 LLM、向量数据库、MCP 服务或消息队列。Firecrawl 密钥为可选运行时配置；后续接入不会改变任务与文章的核心数据模型。

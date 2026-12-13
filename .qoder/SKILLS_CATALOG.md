# 技能与规则目录清单

> 💡 此文件由 AI 或开发者手动维护，记录当前分支可用的技能和规则。
> 
> **多分支维护策略**：
> - master 分支：维护基础框架的技能和规则
> - feature/oc 分支：继承 master + 添加 OC 专属技能和规则
> - feature/oc-boot3 分支：继承 master(boot3) + 添加 OC 专属技能和规则

## 当前版本信息

- **框架版本**：mldong 2.0
- **SpringBoot 版本**：2.7.18
- **最后更新**：2026-12-13
- **文档版本**：v1.5.0

---

## 技能清单（Skills）

### 基础技能（所有分支共享）

| 技能名称 | 路径 | 版本 | 说明 |
|---------|------|------|------|
| create-table | skills/create-table/ | v1.0 | 数据库建表规范 |
| crud | skills/crud/ | v1.0 | CRUD 代码生成 |
| excel-import-export | skills/excel-import-export/ | v1.1 | Excel 导入导出 |
| dict-config | skills/dict-config/ | v1.1 | 数据字典配置 |
| data-permission | skills/data-permission/ | v1.1 | 数据权限配置 |
| redis-cache | skills/redis-cache/ | v1.0 | Redis 缓存配置 |
| task-scheduler | skills/task-scheduler/ | v1.0 | 定时任务配置 |
| api-provider | skills/api-provider/ | v1.0 | 跨模块 API 接口定义 |
| optimize-schema | skills/optimize-schema/ | v1.0 | Schema 关联优化 |
| workflow-designer | skills/workflow-designer/ | v2.0 | jeeflow 流程设计器 JSON 生成 |
| workflow-extension | skills/workflow-extension/ | v2.0 | jeeflow 扩展类（Handler/Interceptor/Decision） |
| workflow-persist | skills/workflow-persist/ | v2.0 | jeeflow 流程数据入库 |

### OC 专属技能（仅 feature/oc 分支）

> 💡 以下为付费版本 OC（订单支付中心）专属技能

| 技能名称 | 路径 | 版本 | 说明 |
|---------|------|------|------|
| payment-export | skills/_oc/payment-export/ | v1.0 | 支付单导出 |
| order-workflow | skills/_oc/order-workflow/ | v1.0 | 订单工作流 |
| invoice-generate | skills/_oc/invoice-generate/ | v1.0 | 发票生成 |

---

## 规则清单（Rules）

### 基础规则（所有分支共享）

| 规则文件 | 版本 | 说明 |
|---------|------|------|
| code-generation-rules.md | v1.3 | 代码生成规则（9条规则） |
| controller-rules.md | v1.4 | Controller 层规范 |
| service-rules.md | v1.0 | Service 层规范 |
| mapper-rules.md | v1.0 | Mapper 层规范 |
| dto-vo-rules.md | v1.4 | DTO/VO 层规范 |
| security-rules.md | v1.0 | 安全与权限规范 |
| workflow-rules.md | v2.0 | jeeflow 工作流扩展与发起规范 |

### OC 专属规则（仅 feature/oc 分支）

> 💡 以下为付费版本 OC（订单支付中心）专属规则

| 规则文件 | 版本 | 说明 |
|---------|------|------|
| payment-rules.md | v1.0 | 支付业务规则 |
| order-rules.md | v1.0 | 订单业务规则 |
| settlement-rules.md | v1.0 | 结算业务规则 |

---

## 版本历史

### v1.5.0 (2026-05-15)

- ✅ 新增 optimize-schema 技能
- ✅ 增强字段智能推断功能 (SchemaFieldInferUtil)

### v1.4.0 (2026-05-14)

- ✅ 新增 api-provider 技能
- ✅ 更新 code-generation-rules（新增规则8）
- ✅ 更新 controller-rules、dto-vo-rules（添加 Boot2/Boot3 版本差异说明）

### v1.3.0 (2026-05-13)

- ✅ 新增 api-provider 技能
- ✅ 更新 code-generation-rules（新增规则8）

### v1.2.0 (2026-05-13)

- ✅ 新增 task-scheduler 技能

### v1.1.0 (2026-05-13)

- ✅ 新增 redis-cache 技能
- ✅ 优化 excel-import-export、dict-config、data-permission 技能
- ✅ 更新 code-generation-rules（新增规则4-7）

### v1.0.0 (2026-05-13)

- ✅ 初始版本：5个技能 + 6个规则文件

---

## 使用说明

### 何时更新此文件

1. **新增技能/规则**：添加新的技能或规则文件后，更新对应清单
2. **删除技能/规则**：移除废弃的技能或规则
3. **版本升级**：更新技能/规则的版本号

### 合并策略

**master → feature/oc 合并时**：

```bash
# 1. 基础技能清单：接受 master 的版本
# 2. OC 专属技能清单：保留 feature/oc 的版本
# 3. 使用 git merge 的 -X theirs 策略处理冲突
git merge master -X theirs

# 4. 合并后检查 SKILLS_CATALOG.md，确保两部分内容都保留
```

**手动合并示例**：

```markdown
## 技能清单（Skills）

### 基础技能（所有分支共享）
<!-- 从 master 合并的内容 -->
| create-table | skills/create-table/ | v1.0 | 数据库建表规范 |

### OC 专属技能（仅 feature/oc 分支）
<!-- feature/oc 独立维护的内容 -->
| payment-export | skills/_oc/payment-export/ | v1.0 | 支付单导出 |
```

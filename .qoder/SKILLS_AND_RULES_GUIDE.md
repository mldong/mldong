# mldong 技能与规则库指南

## 概述

本文档列出了为 mldong 快速开发框架创建的所有 Qoder 技能和规则文件，帮助 AI 更好地理解和生成符合项目规范的代码。

> 💡 **v1.4.0 新增**：多版本构建架构（单一真值源 → 多平台格式自动转换）
> - 支持 Qoder 原生格式
> - 支持 Cursor/Trae 格式（AGENTS.md + agents 文件夹）
> - 支持 Boot2/Boot3 版本差异化
> - 支持企业定制版（包名映射 + 模块过滤）
> - 使用 `bash .qoder/build-skills.sh` 一键构建

## 目录结构

```
.qoder/
├── skills/                          # 技能库（真值源）
│   ├── create-table/               # ✅ 已有
│   │   └── SKILL.md                # 数据库建表规范
│   ├── crud/                       # ✅ 已有
│   │   └── SKILL.md                # CRUD 代码生成
│   ├── excel-import-export/        # ✅ 已优化
│   │   └── SKILL.md                # Excel 导入导出（低代码方式）
│   ├── dict-config/                # ✅ 已优化
│   │   └── SKILL.md                # 数据字典配置（三种实现方式）
│   ├── data-permission/            # ✅ 已优化
│   │   └── SKILL.md                # 数据权限配置（@DataScope 注解）
│   ├── redis-cache/                # ✅ 已新增
│   │   └── SKILL.md                # Redis 缓存配置
│   ├── task-scheduler/             # ✅ 已新增
│   │   └── SKILL.md                # 定时任务配置
│   └── api-provider/               # ✅ 新增
│       └── SKILL.md                # 跨模块 API 接口定义
├── rules/                           # 规则库（真值源）
│   ├── code-generation-rules.md    # ✅ 已更新（新增规则 4-8）
│   ├── controller-rules.md         # ✅ 已有
│   ├── service-rules.md            # ✅ 已有
│   ├── mapper-rules.md             # ✅ 已有
│   ├── dto-vo-rules.md             # ✅ 已有
│   └── security-rules.md           # ✅ 已有
├── skill-build-config.yml           # ✅ 新增：构建配置文件
├── skill-builder.py                 # ✅ 新增：Python 构建脚本
├── build-skills.sh                  # ✅ 新增：Shell 脚本入口
└── dist/                            # ✅ 新增：构建产物目录
    ├── public/                      # 开源公共版
    │   ├── cursor/                  # Cursor 格式
    │   │   ├── AGENTS.md            # 入口文件
    │   │   ├── agents/              # 技能文件夹
    │   │   └── rules/               # 规则文件夹
    │   └── trae/                    # Trae 格式
    │       ├── AGENTS.md
    │       ├── agents/
    │       └── rules/
    ├── private/                     # 企业定制版（可选）
    └── paid/                        # 付费版本（可选）
        ├── boot2/
        └── boot3/
```

## 技能库（Skills）

### 1. create-table - 数据库建表

**触发场景**：需要新建业务表、设计数据库表结构时

**核心内容**：
- 表命名规范（`biz_` 前缀）
- 主表必备字段（id、create_time、create_user 等）
- 树型表、子表、中间表模板
- DDL 执行工具（DdlExecutor）

**使用示例**：
```
用户：帮我创建学生表的建表语句
AI：调用 create-table 技能，生成标准 DDL
```

### 2. crud - CRUD 代码生成

**触发场景**：需要为数据库表生成完整 CRUD 代码时

**核心内容**：
- 代码生成器使用流程（CodeGenerator）
- Entity、Param、PageParam、VO 规范
- Mapper、Service、Controller 模板
- 通用查询操作符（m_EQ_、m_LIKE_ 等）

**使用示例**：
```
用户：为 stu_student 表生成 CRUD 代码
AI：调用 crud 技能，执行 CodeGenerator 生成代码
```

### 3. excel-import-export - Excel 导入导出

**触发场景**：需要为业务模块添加 Excel 导入导出功能时

**核心内容**：
- 低代码通用导入导出（推荐，使用 LowCodeController）
- 自定义列处理器（IExcelColumnHandler）
- 内置 4 种处理器（默认、字典、日期、关联ID）
- EasyPoi 注解配置（@Excel）

**使用示例**：
```
用户：为订单模块添加 Excel 导出功能
AI：调用 excel-import-export 技能，优先使用低代码方式
```

### 4. dict-config - 数据字典配置

**触发场景**：需要创建新的数据字典或枚举类型时

**核心内容**：
- 三种实现方式选择（枚举类、动态字典、自定义服务）
- 枚举类生成规范（实现 CodedEnum + @DictEnum）
- 动态数据字典（sys_dict + sys_dict_item 表）
- 自定义字典服务（CustomDictService）
- data_type 数据类型强类型匹配

**使用示例**：
```
用户：创建学生性别的枚举类
AI：调用 dict-config 技能，生成 StudentGenderEnum
```

### 5. data-permission - 数据权限配置

**触发场景**：需要为业务模块添加数据权限控制时

**核心内容**：
- @DataScope 注解的 5 种使用方式
- 数据权限类型（全部、本部门、仅本人等）
- 自定义 DataAuthSqlBuilder
- sys_role_dept 表结构

**使用示例**：
```
用户：为订单模块添加数据权限
AI：调用 data-permission 技能，使用 @DataScope 注解
```

### 6. redis-cache - Redis 缓存配置

**触发场景**：需要为业务模块添加 Redis 缓存功能时

**核心内容**：
- AbstractRedisCacheOperator 缓存基类
- 缓存类创建步骤（缓存类 + RedisTemplate + Service 使用）
- 延迟双删策略（RedisUtil.delayedDoubleRemove）
- 系统内置缓存类（DictCache、CaptchaCache 等）

**使用示例**：
```
用户：为字典数据添加 Redis 缓存
AI：调用 redis-cache 技能，创建 DictCache 类
```

### 7. task-scheduler - 定时任务配置

**触发场景**：需要为业务模块添加定时任务或异步任务处理时

**核心内容**：
- 两种实现模式（简单定时任务、异步任务队列）
- TimerTaskRunner 接口规范
- AbstractTaskExecutionTaskRunner 异步任务基类
- 任务队列管理和重试机制
- Cron 表达式配置

**使用示例**：
```
用户：创建第三方回调补偿定时任务
AI：调用 task-scheduler 技能，使用异步任务队列模式
```

### 8. api-provider - 跨模块 API 接口定义

**触发场景**：需要为业务模块提供跨模块调用能力时

**核心内容**：
- Maven 多模块架构（mldong-api 接口层 + mldong-core 实现层）
- API 接口定义规范（使用 Dict 返回值）
- Provider 实现类规范（@Component + 构造器注入）
- 方法重载规范（极简版、标准版、完整版）
- 跨模块调用示例（UserApi、MessageApi、TaskExecutionApi 等）

**使用示例**：
```
用户：为订单模块创建跨模块调用的 API 接口
AI：调用 api-provider 技能，创建 OrderApi 和 OrderProvider
```

## 规则库（Rules）

### 1. code-generation-rules - 代码生成规则（已更新）

**适用范围**：所有代码生成场景

**核心规则**：
- 规则 1：禁止滥用自定义查询接口
- 规则 2：枚举类生成规范
- 规则 3：CRUD 强制规范
- 规则 4：Excel 导入导出规范 ⭐ 新增
- 规则 5：Redis 缓存规范 ⭐ 新增
- 规则 6：数据字典实现方式选择规范 ⭐ 新增
- 规则 7：数据权限配置规范 ⭐ 新增
- 规则 8：禁止核心模块直接依赖 ⭐ 新增（强制）
- 规则 9：数据库建表规范

### 2. controller-rules - Controller 层规范

**适用范围**：`mldong-admin/src/main/java/com/mldong/modules/{module}/controller/`

**核心规则**：
- 全部使用 `@PostMapping`
- 所有接口添加 `@SaCheckPermission`
- 使用 `@Validated` + 分组校验
- 统一返回 `CommonResult<?>`
- 使用构造器注入（`@RequiredArgsConstructor`）

### 3. service-rules - Service 层规范

**适用范围**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/service/`

**核心规则**：
- save 操作必须加事务并清空 ID
- update 操作必须使用 `LowCodeServiceUtil.updateById()`
- page 查询必须过滤逻辑删除
- 树形查询使用 `TreeTool.listToTree()`
- 保持业务逻辑内聚

### 4. mapper-rules - Mapper 层规范

**适用范围**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/mapper/`

**核心规则**：
- 继承 `BaseMapper<Entity>`
- 必须包含 `selectCustom` 和 `findById` 方法
- 主表别名固定使用 `t`
- 返回类型使用 VO
- 自定义 SQL 必须过滤逻辑删除

### 5. dto-vo-rules - DTO/VO 层规范

**适用范围**：`dto/` 和 `vo/` 包下的所有类

**核心规则**：
- Param 不包含系统字段
- PageParam 继承 `PageParam<Entity>`
- PageParam 不声明普通查询字段
- VO 继承 Entity，仅声明扩展字段
- 使用分组校验（Groups.Save/Update）

### 6. security-rules - 安全与权限规范

**适用范围**：所有涉及认证和权限的代码

**核心规则**：
- 登录接口添加 `@SaIgnore`
- 业务接口添加 `@SaCheckPermission`
- 权限标识格式：`{module}:{entityPath}:{action}`
- 数据权限过滤（部门、用户）
- 密码使用 BCrypt 加密
- 防止 SQL 注入和越权操作

## 使用指南

### 何时使用技能

当用户提出明确的功能需求时，AI 应调用对应的技能：

```
用户：创建订单表的建表语句
→ 调用 create-table 技能

用户：为订单表生成 CRUD 代码
→ 调用 crud 技能

用户：为订单添加 Excel 导出功能
→ 调用 excel-import-export 技能
```

### 何时遵守规则

在生成任何代码时，AI 都必须遵守对应的规则：

```
生成 Controller → 遵守 controller-rules
生成 Service → 遵守 service-rules
生成 Mapper → 遵守 mapper-rules
生成 DTO/VO → 遵守 dto-vo-rules
涉及权限 → 遵守 security-rules
```

### 技能和规则的关系

```
技能（Skills） → 提供完整的操作流程和模板
规则（Rules） → 约束代码生成的标准和规范

示例：
crud 技能 → 提供 CRUD 代码生成流程
    ↓
遵守 controller-rules → Controller 层规范
遵守 service-rules → Service 层规范
遵守 mapper-rules → Mapper 层规范
遵守 dto-vo-rules → DTO/VO 层规范
```

## 优先级

### 高优先级（必须遵守）

1. **controller-rules** - 直接影响接口风格
2. **service-rules** - 直接影响业务逻辑
3. **dto-vo-rules** - 直接影响数据结构

### 中优先级（强烈建议）

4. **mapper-rules** - 影响数据访问层
5. **security-rules** - 影响系统安全
6. **code-generation-rules** - 影响代码质量

### 低优先级（按需使用）

7. **excel-import-export** - Excel 导入导出功能
8. **dict-config** - 数据字典配置
9. **data-permission** - 数据权限控制
10. **redis-cache** - Redis 缓存功能
11. **task-scheduler** - 定时任务功能
12. **api-provider** - 跨模块 API 接口定义 ⭐ 新增

## 维护建议

### 1. 版本管理

为技能和规则文件添加版本号：

```markdown
<!-- SKILL.md 或规则文件开头 -->
# 技能名称
**版本**：v1.0.0  
**最后更新**：2026-05-13  
**适用框架版本**：mldong 2.0 (SpringBoot 2.7.18)
```

### 2. 持续更新

每次框架升级时：
- 检查技能/规则是否仍然适用
- 更新过时的代码示例
- 添加新功能的技能和规则

### 3. 团队反馈

收集团队使用反馈：
- 哪些规则不够清晰？
- 哪些技能需要补充？
- 哪些示例不够实用？

### 4. 测试验证

定期测试技能效果：
- 让 AI 使用技能生成代码
- 检查生成代码是否符合规范
- 修正不合理的规则描述

## 扩展建议

### 未来可以添加的技能

1. **workflow** - 工作流开发
   - 流程定义
   - 节点配置
   - 表单绑定

2. **unit-test** - 单元测试生成
   - Service 层测试
   - Controller 层测试
   - Mock 数据准备

### 未来可以添加的规则

1. **database-adapter-rules** - 国产数据库适配
   - 达梦数据库适配
   - 人大金仓适配
   - SQL 方言差异

2. **exception-rules** - 异常处理规范
   - 自定义异常类
   - 全局异常处理
   - 错误码规范

3. **logging-rules** - 日志规范
   - 日志级别使用
   - 日志格式规范
   - TLog 集成

## 版本历史

### v1.3.0 (2026-05-13)

**新增技能**：
- ✅ api-provider - 跨模块 API 接口定义（Maven 多模块架构）

**更新规则**：
- ✅ code-generation-rules.md - 新增规则 8（禁止核心模块直接依赖，强制通过 API 接口调用）

### v1.2.0 (2026-05-13)

**新增技能**：
- ✅ task-scheduler - 定时任务配置（简单模式 + 异步队列模式）

### v1.1.0 (2026-05-13)

**新增技能**：
- ✅ redis-cache - Redis 缓存配置

**优化技能**：
- ✅ excel-import-export - 补充低代码通用导入导出机制
- ✅ dict-config - 补充三种字典实现方式和 data_type 说明
- ✅ data-permission - 补充 @DataScope 注解的 5 种使用方式

**更新规则**：
- ✅ code-generation-rules.md - 新增规则 4-7（Excel、Redis、字典、数据权限）

### v1.0.0 (2026-05-13)

**初始版本**：
- ✅ 创建 5 个技能（create-table、crud、excel-import-export、dict-config、data-permission）
- ✅ 创建 6 个规则文件

---

## 总结

通过这套技能和规则库，AI 可以：

1. **理解项目规范** - 掌握 mldong 框架的编码标准
2. **生成合规代码** - 自动输出符合规范的代码
3. **避免常见错误** - 遵循最佳实践，减少 Bug
4. **提高开发效率** - 快速生成标准代码，减少重复劳动

**核心目标**：让 AI 成为懂 mldong 框架的"老员工"，输出高质量、风格统一的代码。

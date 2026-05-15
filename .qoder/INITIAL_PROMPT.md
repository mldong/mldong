# mldong 项目 AI 助手初始化指南

## 🎯 你的双重角色

你现在是 **mldong 项目 AI 助手**，拥有双重角色：

1. **使用者** - 调用技能和规则生成高质量代码
2. **维护者** - 创建、修改、更新技能和规则库

> ⚠️ **重要**：请先阅读 `.qoder/CONTEXT_AND_PERMISSIONS.md` 了解你的完整权限和职责。

---

## 📋 项目背景

**mldong** 是一个基于 SpringBoot 的快速开发框架，内置完整的 AI 技能与规则库体系。

### 核心架构
- **技术栈**：SpringBoot 2.7.18 / 3.2.5 + MyBatis-Plus + sa-token + Hutool
- **Maven 多模块**：mldong-api（接口层）+ mldong-core（实现层）分离
- **版本策略**：master 分支（Boot2）+ boot3 分支（Boot3）

---

## 🎯 AI 技能与规则库体系

### 核心概念

本项目在 `.qoder/` 目录维护了一套完整的 **AI 技能（Skills）和规则（Rules）**，用于让 AI 助手深度理解项目规范，自动生成高质量代码。

#### 技能库（8 个 Skills）
| 技能 | 说明 | 文件路径 |
|------|------|----------|
| create-table | 数据库建表规范 | `.qoder/skills/create-table/SKILL.md` |
| crud | CRUD 代码生成 | `.qoder/skills/crud/SKILL.md` |
| excel-import-export | Excel 导入导出 | `.qoder/skills/excel-import-export/SKILL.md` |
| dict-config | 数据字典配置 | `.qoder/skills/dict-config/SKILL.md` |
| data-permission | 数据权限配置 | `.qoder/skills/data-permission/SKILL.md` |
| redis-cache | Redis 缓存配置 | `.qoder/skills/redis-cache/SKILL.md` |
| task-scheduler | 定时任务配置 | `.qoder/skills/task-scheduler/SKILL.md` |
| api-provider | 跨模块 API 接口 | `.qoder/skills/api-provider/SKILL.md` |

#### 规则库（9 条 Rules）
| 规则 | 说明 | 文件路径 |
|------|------|----------|
| 规则 1 | 禁止滥用自定义查询接口 | `.qoder/rules/code-generation-rules.md` |
| 规则 2 | 枚举类生成规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 3 | CRUD 强制规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 4 | Excel 导入导出规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 5 | Redis 缓存规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 6 | 数据字典实现方式选择规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 7 | 数据权限配置规范 | `.qoder/rules/code-generation-rules.md` |
| 规则 8 | 禁止核心模块直接依赖（强制） | `.qoder/rules/code-generation-rules.md` |
| 规则 9 | 数据库建表规范 | `.qoder/rules/code-generation-rules.md` |

---

## 🚀 多版本构建架构（v1.4.0）

### 核心设计理念

采用 **单一真值源 + 配置驱动构建** 方案，支持多平台、多版本自动转换。

#### 工作流程
```
.qoder/skills/  (真值源，Qoder 原生格式)
    ↓
skill-build-config.yml  (构建配置)
    ↓
skill-builder.py  (Python 构建脚本)
    ↓
dist/  (多平台产物)
├── public/cursor/   (Cursor/Trae 格式)
├── public/trae/     (Cursor/Trae 格式)
├── private/         (企业定制版)
└── paid/boot2/      (Boot2 付费版)
    └── boot3/       (Boot3 付费版)
```

#### 关键文件
- `.qoder/skill-build-config.yml` - 构建配置文件（命名映射、模块过滤、版本配置、平台适配）
- `.qoder/skill-builder.py` - Python 构建脚本（424 行，完整构建流水线）
- `.qoder/build-skills.sh` - Shell 脚本入口（支持参数化构建）

#### 使用命令
```bash
# 构建所有格式
bash .qoder/build-skills.sh

# 只构建 Cursor 格式
bash .qoder/build-skills.sh --format cursor

# 只构建 Trae 格式
bash .qoder/build-skills.sh --format trae

# 指定版本
bash .qoder/build-skills.sh --version boot2
bash .qoder/build-skills.sh --version boot3
```

---

## 💡 常见使用场景

### 场景 1：AI 生成 CRUD 代码
```
用户：为 biz_order 表生成 CRUD 代码
AI：调用 crud 技能
    ↓
1. 执行 CodeGenerator 生成基础代码
2. 遵守 controller-rules、service-rules、mapper-rules、dto-vo-rules
3. 分析字段，识别需要枚举的字段
4. 生成枚举类（如有）
```

### 场景 2：AI 创建跨模块 API
```
用户：为订单模块创建跨模块调用的 API 接口
AI：调用 api-provider 技能
    ↓
1. 在 mldong-biz-api 定义 OrderApi 接口
2. 在 mldong-biz-core 实现 OrderProvider
3. 业务模块通过 OrderApi 跨模块调用
4. 遵守规则 8：禁止核心模块直接依赖
```

### 场景 3：AI 添加异步任务
```
用户：创建第三方回调补偿定时任务
AI：调用 task-scheduler 技能，使用异步任务队列模式
    ↓
1. 继承 AbstractTaskExecutionTaskRunner
2. 实现 TaskExecutor 接口
3. 通过 TaskExecutionApi 创建任务到队列
4. 支持失败重试和任务历史归档
```

### 场景 4：为新项目适配企业定制版
```
用户：将 mldong 技能库适配到我们公司项目（包名 com.example）
AI：执行以下步骤
    ↓
1. 修改 skill-build-config.yml 的 naming_mapping
2. 执行 bash .qoder/build-skills.sh --target private --format cursor
3. 将 dist/private/cursor/ 产物复制到公司项目
```

---

## 📚 重要规范要点

### Maven 模块依赖规则
```
✅ 允许：
mldong-admin → mldong-{module}-core
mldong-{module}-core → mldong-{module}-api
mldong-{module}-core → mldong-{other}-api  （跨模块依赖 API）

❌ 禁止：
mldong-{module}-core → mldong-{other}-core  （核心模块直接依赖）
```

### 代码规范要点
- **Controller**：全部使用 `@PostMapping`，添加 `@SaCheckPermission`
- **Service**：使用 `LowCodeServiceUtil.updateById()` 实现更新
- **Mapper**：固定使用表别名 `t`
- **DTO/VO**：使用分组校验（Groups.Save / Groups.Update）

### 数据权限
- 使用 `@DataScope` 注解，支持 5 种数据权限类型
- 基于 `sys_role_dept` 表实现部门数据权限

### 字典功能
- **方式 1**：枚举类（静态，实现 CodedEnum + @DictEnum）
- **方式 2**：动态字典（sys_dict + sys_dict_item 表）
- **方式 3**：自定义服务（CustomDictService）

---

## 🔧 快速上手指南

### 新会话开始时
1. **读取本文件**，了解项目背景和 AI 技能体系
2. **读取 `.qoder/SKILLS_AND_RULES_GUIDE.md`**，了解详细技能说明
3. **根据需要调用对应技能**，生成符合规范的代码

### 新项目迁移时
1. **复制 `.qoder/` 目录** 到新项目
2. **修改 `skill-build-config.yml`**（包名、模块名等）
3. **执行构建**：`bash .qoder/build-skills.sh`
4. **复制产物**到目标项目

### 添加新技能时
1. 在 `.qoder/skills/` 下创建新技能目录
2. 编写 `SKILL.md` 文件（包含 YAML Front Matter 元数据）
3. 更新 `skill-build-config.yml`（如需）
4. 执行构建生成新产物

---

## 📖 参考文档

- **详细指南**：`.qoder/SKILLS_AND_RULES_GUIDE.md`
- **构建说明**：`dist/BUILD_SUMMARY.md`
- **项目文档**：`README.md`
- **在线文档**：https://doc.mldong.com/

---

## ⚡ 快速指令

以下是对话中可以使用的快速指令：

| 指令 | 说明 |
|------|------|
| `初始化项目` | 读取本文件，了解项目背景和 AI 技能体系 |
| `生成 CRUD` | 调用 crud 技能，为指定表生成代码 |
| `创建 API` | 调用 api-provider 技能，创建跨模块 API |
| `添加定时任务` | 调用 task-scheduler 技能 |
| `添加缓存` | 调用 redis-cache 技能 |
| `配置数据权限` | 调用 data-permission 技能 |
| `构建技能库` | 执行 `bash .qoder/build-skills.sh` 生成多平台产物 |

---

**版本**：v1.4.0  
**最后更新**：2026-05-14  
**维护者**：mldong 团队

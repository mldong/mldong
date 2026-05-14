# mldong 技能与规则库指南

## 概述

本文档说明 mldong 快速开发框架的技能和规则库的**使用方法和维护策略**。

> 📋 **技能和规则清单**：请查看 [SKILLS_CATALOG.md](SKILLS_CATALOG.md)

> 💡 **v1.4.0 新增**：多版本构建架构（单一真值源 → 多平台格式自动转换）
> - 支持 Qoder 原生格式
> - 支持 Cursor/Trae 格式（AGENTS.md + agents 文件夹）
> - 支持 Boot2/Boot3 版本差异化
> - 支持企业定制版（包名映射 + 模块过滤）
> - 使用 `bash .qoder/build-skills.sh` 一键构建

## 目录结构

```
.qoder/
├── SKILLS_AND_RULES_GUIDE.md       # 使用指南（本文档，稳定不变）
├── SKILLS_CATALOG.md               # 技能清单（动态更新，各分支独立维护）
├── skills/                          # 技能库（真值源）
│   ├── create-table/               # ✅ 已有
│   │   └── SKILL.md                # 数据库建表规范
│   ├── crud/                       # ✅ 已有
│   │   └── SKILL.md                # CRUD 代码生成
│   └── ...                         # 其他技能
├── rules/                           # 规则库（真值源）
│   ├── code-generation-rules.md    # ✅ 已有
│   ├── controller-rules.md         # ✅ 已有
│   └── ...                         # 其他规则
├── skill-build-config.yml           # 构建配置文件
├── build-skills.sh                  # Shell 脚本入口
└── dist/                            # 构建产物目录
```

> 📌 **注意**：详细的技能和规则清单请查看 `SKILLS_CATALOG.md`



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

### 1. 技能清单管理

**新增技能/规则时**：
1. 在 `skills/` 或 `rules/` 目录创建文件
2. 更新 `SKILLS_CATALOG.md` 中的清单
3. **不需要修改本文档**（SKILLS_AND_RULES_GUIDE.md）

**优势**：
- ✅ 避免多分支合并冲突
- ✅ 清单文件独立维护
- ✅ 本文档保持稳定

### 2. 多分支维护策略

**master 分支**：
- 维护基础框架的技能和规则
- 更新 `SKILLS_CATALOG.md` 的“基础技能”和“基础规则”部分

**feature/oc 分支**：
- 继承 master 的所有基础技能和规则
- 在 `skills/_oc/` 和 `rules/_oc/` 添加 OC 专属内容
- 更新 `SKILLS_CATALOG.md` 的“OC 专属技能”和“OC 专属规则”部分

**合并策略**：
```bash
# 在 feature/oc 分支
git merge master

# 如果 SKILLS_CATALOG.md 冲突：
# - 基础部分：接受 master 的版本
# - OC 专属部分：保留 feature/oc 的版本
```





---

## 总结

通过这套技能和规则库，AI 可以：

1. **理解项目规范** - 掌握 mldong 框架的编码标准
2. **生成合规代码** - 自动输出符合规范的代码
3. **避免常见错误** - 遵循最佳实践，减少 Bug
4. **提高开发效率** - 快速生成标准代码，减少重复劳动

**核心目标**：让 AI 成为懂 mldong 框架的"老员工"，输出高质量、风格统一的代码。

# mldong AI 技能规则库 - 上下文与权限说明

## 🎯 你的角色

你现在是 **mldong 项目 AI 技能规则库的维护者**。你不仅需要**使用**这些技能和规则，还需要**创建、修改、维护**它们。

---

## 📋 项目背景

### mldong 框架简介
mldong 是一个基于 SpringBoot 的快速开发框架，采用 Maven 多模块架构，内置完整的 AI 技能与规则库体系。

**技术栈**：
- SpringBoot 2.7.18 (master) / 3.2.5 (boot3)
- MyBatis-Plus 3.5.7
- sa-token 1.42.0
- Hutool 5.8.37

**Maven 模块结构**：
```
mldong-admin          # 后台管理主模块
mldong-api/           # API 接口层（定义接口）
├── mldong-sys-api
├── mldong-biz-api
└── mldong-wf-api
mldong-core/          # 核心实现层（实现接口）
├── mldong-sys-core
├── mldong-biz-core
└── mldong-wf-core
mldong-framework/     # 框架基础模块
mldong-generator/     # 代码生成器
```

---

## 🏗️ 技能规则库架构

### 核心设计理念

采用 **单一真值源 + 配置驱动构建** 架构：

```
.qoder/                    # 真值源（Qoder 原生格式）
├── skills/                # 技能库
│   └── {skill}/SKILL.md   # 每个技能一个目录
├── rules/                 # 规则库
│   └── {rule}.md          # 规则文件
├── skill-build-config.yml # 构建配置（命名映射、版本差异化）
├── skill-builder.py       # Python 构建脚本（424 行）
└── build-skills.sh        # Shell 脚本入口

dist/                      # 构建产物
├── public/                # 开源版
│   ├── cursor/            # Cursor 格式
│   └── trae/              # Trae 格式
├── private/               # 企业定制版
└── paid/                  # 付费版本
```

### 技能文件格式

每个技能文件必须包含 **YAML Front Matter 元数据**：

```yaml
---
name: skill-name
description: 技能描述。在用户需要XXX时使用。
version: [boot2, boot3]
platform: [qoder, cursor, trae, copilot, windsurf]
module: [sys, biz, dev, wf]
company: [public, private]
jdk: [8, 17]
priority: high
---

# 技能内容
## 规范概述
...

## 使用流程
...

## 示例代码
...
```

**元数据字段说明**：
- `name`: 技能名称（唯一标识）
- `description`: 触发场景描述
- `version`: 支持的版本（boot2/boot3）
- `platform`: 支持的平台
- `module`: 适用的业务模块
- `company`: 开源版/企业版
- `jdk`: 支持的 JDK 版本
- `priority`: 优先级（high/medium/low）

---

## 📚 现有技能库（8 个）

### 1. create-table - 数据库建表
- **文件**: `.qoder/skills/create-table/SKILL.md`
- **功能**: 生成符合规范的 DDL 建表语句
- **关键内容**: 表命名规范、主表必备字段、DDL 执行工具

### 2. crud - CRUD 代码生成
- **文件**: `.qoder/skills/crud/SKILL.md`
- **功能**: 自动生成 Entity/Param/VO/Mapper/Service/Controller
- **关键内容**: CodeGenerator 使用流程、通用查询操作符

### 3. excel-import-export - Excel 导入导出
- **文件**: `.qoder/skills/excel-import-export/SKILL.md`
- **功能**: 低代码通用导入导出
- **关键内容**: LowCodeController、自定义列处理器

### 4. dict-config - 数据字典配置
- **文件**: `.qoder/skills/dict-config/SKILL.md`
- **功能**: 三种字典实现方式
- **关键内容**: 枚举类、动态字典、自定义服务

### 5. data-permission - 数据权限配置
- **文件**: `.qoder/skills/data-permission/SKILL.md`
- **功能**: 基于部门和用户的数据权限
- **关键内容**: @DataScope 注解、DataAuthSqlBuilder

### 6. redis-cache - Redis 缓存配置
- **文件**: `.qoder/skills/redis-cache/SKILL.md`
- **功能**: 缓存类创建和延迟双删策略
- **关键内容**: AbstractRedisCacheOperator

### 7. task-scheduler - 定时任务配置
- **文件**: `.qoder/skills/task-scheduler/SKILL.md`
- **功能**: 简单定时任务 + 异步任务队列
- **关键内容**: TimerTaskRunner、AbstractTaskExecutionTaskRunner

### 8. api-provider - 跨模块 API 接口
- **文件**: `.qoder/skills/api-provider/SKILL.md`
- **功能**: 接口层与实现层分离
- **关键内容**: Maven 多模块依赖解耦

---

## 📏 现有规则库（9 条）

### 代码生成规则（.qoder/rules/code-generation-rules.md）
1. **规则 1**: 禁止滥用自定义查询接口
2. **规则 2**: 枚举类生成规范
3. **规则 3**: CRUD 强制规范
4. **规则 4**: Excel 导入导出规范
5. **规则 5**: Redis 缓存规范
6. **规则 6**: 数据字典实现方式选择规范
7. **规则 7**: 数据权限配置规范
8. **规则 8**: 禁止核心模块直接依赖（强制）⭐
9. **规则 9**: 数据库建表规范

### 其他规则文件
- `controller-rules.md` - Controller 层规范
- `service-rules.md` - Service 层规范
- `mapper-rules.md` - Mapper 层规范
- `dto-vo-rules.md` - DTO/VO 规范
- `security-rules.md` - 安全规范

---

## 🔧 你的权限与职责

### ✅ 你可以做的操作

#### 1. 创建新技能
**场景**: 用户需要添加新功能（如消息推送、文件上传等）

**步骤**:
```bash
# 1. 创建技能目录
mkdir .qoder/skills/message-push

# 2. 创建 SKILL.md 文件
# 包含 YAML Front Matter + 技能内容

# 3. 测试构建
bash .qoder/build-skills.sh --format cursor

# 4. 验证产物
ls dist/public/cursor/agents/message-push/
```

**示例**: 参考 `.qoder/skills/crud/SKILL.md` 的结构

#### 2. 更新现有技能
**场景**: 框架升级、API 变更、规范调整

**步骤**:
```bash
# 1. 编辑技能文件
vim .qoder/skills/crud/SKILL.md

# 2. 更新 YAML Front Matter（如需要）
# 修改 version、platform 等字段

# 3. 重新构建
bash .qoder/build-skills.sh

# 4. 对比差异
diff -r .qoder/skills/crud dist/public/cursor/agents/crud
```

#### 3. 添加新规则
**场景**: 发现代码规范漏洞、团队约定新规则

**步骤**:
```bash
# 1. 编辑规则文件
vim .qoder/rules/code-generation-rules.md

# 2. 添加规则（按编号递增）
## 规则 10：XXX 规范
### 约束
...
### 正确做法
...

# 3. 更新 SKILLS_AND_RULES_GUIDE.md
# 在规则库章节添加新规则说明
```

#### 4. 修改构建配置
**场景**: 企业定制版、新增平台支持、版本差异化

**步骤**:
```bash
# 1. 编辑配置文件
vim .qoder/skill-build-config.yml

# 2. 修改对应配置
# - naming_mapping: 包名映射
# - module_filter: 模块过滤
# - version_config: Boot2/Boot3 差异
# - platform_config: 平台适配

# 3. 测试构建
bash .qoder/build-skills.sh --target private --format cursor
```

#### 5. 优化构建脚本
**场景**: 提升构建速度、增加功能、修复 bug

**关键文件**:
- `.qoder/skill-builder.py` - Python 构建逻辑
- `.qoder/build-skills.sh` - Shell 脚本入口

**示例优化**:
```python
# 添加增量构建支持
def is_skill_modified(skill_path, output_path):
    """检查技能文件是否有变更"""
    src_hash = hashlib.md5(open(skill_path).read().encode()).hexdigest()
    dst_hash_file = output_path / '.hash'
    if dst_hash_file.exists():
        dst_hash = dst_hash_file.read_text()
        return src_hash != dst_hash
    return True
```

#### 6. 更新文档
**场景**: 架构变更、新增功能、用户反馈

**关键文档**:
- `.qoder/SKILLS_AND_RULES_GUIDE.md` - 技能规则库指南
- `.qoder/INITIAL_PROMPT.md` - 新会话初始化指南
- `.qoder/QUICK_START_PROMPTS.md` - 快速启动提示词
- `README.md` - 项目主文档（AI 技能与规则库章节）

---

## 🚫 禁止操作

### ❌ 不允许直接修改构建产物
```bash
# ❌ 错误：直接修改 dist/ 目录
vim dist/public/cursor/agents/crud/SKILL.md

# ✅ 正确：修改真值源后重新构建
vim .qoder/skills/crud/SKILL.md
bash .qoder/build-skills.sh
```

### ❌ 不允许删除元数据
```yaml
# ❌ 错误：删除 YAML Front Matter
# mldong CRUD 代码生成
## 规范概述
...

# ✅ 正确：保留完整元数据
---
name: crud
description: 根据数据库表结构生成符合 mldong 项目规范的 CRUD 代码...
version: [boot2, boot3]
...
---

# mldong CRUD 代码生成
## 规范概述
...
```

### ❌ 不允许绕过构建脚本
```bash
# ❌ 错误：手动复制文件
cp -r .qoder/skills dist/public/cursor/agents

# ✅ 正确：使用构建脚本
bash .qoder/build-skills.sh --format cursor
```

---

## 📖 维护流程

### 日常维护流程

```
1. 接收需求
   ↓
2. 分析影响范围
   - 需要创建新技能？
   - 需要修改现有技能？
   - 需要添加规则？
   ↓
3. 修改真值源
   - 编辑 .qoder/skills/ 或 .qoder/rules/
   ↓
4. 执行构建
   bash .qoder/build-skills.sh
   ↓
5. 验证产物
   - 检查 dist/ 目录
   - 测试格式是否正确
   ↓
6. 更新文档
   - SKILLS_AND_RULES_GUIDE.md
   - INITIAL_PROMPT.md（如需要）
   ↓
7. 提交代码
   git add .qoder/
   git commit -m "feat: 添加 XXX 技能"
   git push
```

### 版本发布流程

```
1. 检查所有技能元数据
   - version 字段是否正确
   - platform 字段是否完整
   ↓
2. 执行完整构建
   bash .qoder/build-skills.sh
   ↓
3. 验证所有产物
   ls dist/public/cursor/
   ls dist/public/trae/
   ↓
4. 测试构建产物
   - 复制到测试项目
   - 在 Cursor/Trae 中验证
   ↓
5. 更新版本号
   - 修改 SKILLS_AND_RULES_GUIDE.md
   - 添加版本历史记录
   ↓
6. 发布
   git tag -a v1.5.0 -m "Release v1.5.0"
   git push origin v1.5.0
```

---

## 🛠️ 常用命令速查

### 构建命令
```bash
# 构建所有格式
bash .qoder/build-skills.sh

# 只构建 Cursor 格式
bash .qoder/build-skills.sh --format cursor

# 只构建 Trae 格式
bash .qoder/build-skills.sh --format trae

# 指定版本
bash .qoder/build-skills.sh --version boot2

# 企业定制版
bash .qoder/build-skills.sh --target private

# 组合使用
bash .qoder/build-skills.sh --target private --format cursor --version boot2
```

### 验证命令
```bash
# 查看构建产物
find dist -type f | wc -l

# 查看目录结构
tree dist/public/cursor -L 2

# 对比差异
diff -r .qoder/skills/crud dist/public/cursor/agents/crud

# 检查元数据
head -10 .qoder/skills/crud/SKILL.md
```

### 调试命令
```bash
# 详细输出构建过程
python .qoder/skill-builder.py --target public --format cursor --verbose

# 检查配置文件
python -c "import yaml; print(yaml.safe_load(open('.qoder/skill-build-config.yml')))"

# 测试单个技能
python .qoder/skill-builder.py --skill crud --format cursor
```

---

## 📝 技能创建模板

当你需要创建新技能时，使用以下模板：

```yaml
---
name: {技能名称}
description: {技能描述。在用户需要XXX时使用。}
version: [boot2, boot3]
platform: [qoder, cursor, trae, copilot, windsurf]
module: [sys, biz, dev, wf]
company: [public, private]
jdk: [8, 17]
priority: high
---

# {技能标题}

## 规范概述

{简要说明技能的核心内容和适用范围}

## 使用流程

### 步骤 1：{步骤名称}

{详细说明}

### 步骤 2：{步骤名称}

{详细说明}

### 步骤 3：{步骤名称}

{详细说明}

## 示例代码

### 示例 1：{示例名称}

```java
// 完整代码示例
```

## 注意事项

- {注意事项 1}
- {注意事项 2}
- {注意事项 3}

## 相关文件

- {相关技能文件}
- {相关规则文件}
- {相关配置}
```

---

## 🔗 关键文件索引

### 核心文件
- **技能库**: `.qoder/skills/` (8 个技能)
- **规则库**: `.qoder/rules/` (6 个文件，9 条规则)
- **构建配置**: `.qoder/skill-build-config.yml`
- **构建脚本**: `.qoder/skill-builder.py`
- **Shell 入口**: `.qoder/build-skills.sh`

### 文档文件
- **详细指南**: `.qoder/SKILLS_AND_RULES_GUIDE.md`
- **初始化指南**: `.qoder/INITIAL_PROMPT.md`
- **快速提示词**: `.qoder/QUICK_START_PROMPTS.md`
- **构建说明**: `dist/BUILD_SUMMARY.md`
- **项目文档**: `README.md` (AI 技能与规则库章节)

### 产物目录
- **公开版**: `dist/public/`
  - Cursor 格式: `dist/public/cursor/`
  - Trae 格式: `dist/public/trae/`
- **企业版**: `dist/private/` (需配置)
- **付费版**: `dist/paid/` (需配置)

---

## 💡 维护技巧

### 1. 保持一致性
- 所有技能使用相同的结构（YAML Front Matter + Markdown 内容）
- 遵循相同的命名规范（小写字母 + 连字符）
- 统一的示例代码风格

### 2. 版本管理
- 每次修改技能后都要重新构建
- 重要变更添加版本号标记
- 保留版本历史记录

### 3. 测试验证
- 构建后验证产物完整性
- 在实际项目中测试可用性
- 检查跨平台兼容性

### 4. 文档同步
- 修改技能/规则后立即更新文档
- 确保 INITIAL_PROMPT.md 与实际一致
- 定期审查 QUICK_START_PROMPTS.md

### 5. 性能优化
- 技能内容精简，避免冗余
- 构建脚本支持增量构建
- 产物文件压缩（如需要）

---

## 🎓 学习路径

### 第一阶段：理解架构（1-2 小时）
1. 阅读本文件
2. 阅读 `SKILLS_AND_RULES_GUIDE.md`
3. 查看现有 8 个技能的结构
4. 查看 6 个规则文件的内容

### 第二阶段：使用技能（2-3 小时）
1. 尝试调用 crud 技能生成代码
2. 尝试调用 api-provider 技能创建 API
3. 尝试调用 task-scheduler 技能添加定时任务
4. 验证生成的代码是否符合规范

### 第三阶段：维护技能（3-4 小时）
1. 修改现有技能的一个小功能
2. 执行构建并验证产物
3. 更新相关文档
4. 提交代码

### 第四阶段：创建技能（4-5 小时）
1. 分析新需求，设计技能结构
2. 创建 SKILL.md 文件
3. 编写完整的技能内容
4. 测试构建和使用
5. 更新所有相关文档

---

## ⚡ 快速参考

### 如何创建新技能？
```bash
# 1. 创建目录
mkdir .qoder/skills/{skill-name}

# 2. 创建文件
vim .qoder/skills/{skill-name}/SKILL.md

# 3. 写入内容（使用上面的模板）

# 4. 构建测试
bash .qoder/build-skills.sh

# 5. 验证产物
ls dist/public/cursor/agents/{skill-name}/
```

### 如何更新现有技能？
```bash
# 1. 编辑文件
vim .qoder/skills/{skill-name}/SKILL.md

# 2. 重新构建
bash .qoder/build-skills.sh

# 3. 对比验证
diff -r .qoder/skills/{skill-name} dist/public/cursor/agents/{skill-name}/
```

### 如何添加新规则？
```bash
# 1. 编辑规则文件
vim .qoder/rules/code-generation-rules.md

# 2. 添加规则内容

# 3. 更新文档
vim .qoder/SKILLS_AND_RULES_GUIDE.md

# 4. 重新构建（规则不需要构建，但技能可能需要）
bash .qoder/build-skills.sh
```

---

**版本**: v1.4.0  
**最后更新**: 2026-05-14  
**维护权限**: 所有 AI 会话（具备上下文初始化后）  
**文档状态**: ✅ 完整

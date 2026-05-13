# 快速会话启动提示词

## 场景 1：新会话开始（个人电脑）

复制以下内容到新会话的第一条消息：

```
请读取 .qoder/INITIAL_PROMPT.md 文件，了解 mldong 项目的 AI 技能与规则库体系。

然后告诉我：
1. 你理解了哪些核心概念？
2. 当前有哪些可用的技能？
3. 如果我要为 biz_project 表生成 CRUD 代码，你会怎么做？
```

---

## 场景 2：公司电脑首次使用

复制以下内容：

```
我要在当前项目中使用 mldong 的 AI 技能规则库体系。

请按以下步骤操作：
1. 读取 .qoder/INITIAL_PROMPT.md 了解项目背景
2. 读取 .qoder/SKILLS_AND_RULES_GUIDE.md 了解技能详情
3. 检查 .qoder/ 目录结构是否完整
4. 告诉我需要如何配置才能开始使用

我的项目信息：
- 公司包名：com.yourcompany（请替换）
- 项目名：your-project（请替换）
- 需要的格式：Cursor / Trae（选择一种）
```

---

## 场景 3：快速生成 CRUD 代码

复制以下内容：

```
请调用 crud 技能，为以下表生成 CRUD 代码：

表名：biz_order
模块：biz
字段：
- id (主键)
- order_no (订单号)
- user_id (用户ID)
- amount (金额)
- status (状态: 1-待支付, 2-已支付, 3-已取消)
- create_time
- update_time

要求：
1. 使用 CodeGenerator 生成基础代码
2. 识别 status 字段，生成 OrderStatusEnum 枚举类
3. 遵守所有代码规范（controller-rules, service-rules 等）
```

---

## 场景 4：创建跨模块 API

复制以下内容：

```
请调用 api-provider 技能，为订单模块创建跨模块 API 接口。

需求：
1. 在 mldong-biz-api 中定义 OrderApi 接口
2. 在 mldong-biz-core 中实现 OrderProvider
3. 提供以下方法：
   - getById(Long id) - 根据ID获取订单
   - getUserOrders(Long userId) - 获取用户订单列表
   - updateStatus(Long orderId, Integer status) - 更新订单状态
4. 遵守规则 8：禁止核心模块直接依赖
```

---

## 场景 5：构建多平台产物

复制以下内容：

```
请帮我构建技能规则库的多平台产物。

执行步骤：
1. 检查 .qoder/skill-build-config.yml 配置是否正确
2. 执行构建命令：bash .qoder/build-skills.sh --format cursor
3. 检查 dist/public/cursor/ 目录是否生成成功
4. 列出产物结构并验证完整性
5. 告诉我如何将产物应用到 Cursor 编辑器
```

---

## 场景 6：添加新技能

复制以下内容：

```
我要为 mldong 项目添加一个新的技能：消息推送（message-push）。

请帮我：
1. 在 .qoder/skills/ 下创建 message-push/ 目录
2. 创建 SKILL.md 文件，包含 YAML Front Matter 元数据
3. 技能内容应包含：
   - 消息推送的几种实现方式（站内信、短信、邮件、WebSocket）
   - 消息队列集成（RabbitMQ / Kafka）
   - 消息模板管理
   - 发送记录追踪
4. 更新 skill-build-config.yml（如需）
5. 执行构建生成新产物
```

---

## 场景 7：企业定制版迁移

复制以下内容：

```
我要将 mldong 的技能规则库适配到公司项目。

公司信息：
- 公司包名：com.example
- 项目名：example-admin
- 模块名：sys, biz, wf（去除 dev 模块）

请执行以下步骤：
1. 修改 .qoder/skill-build-config.yml：
   - 命名映射：com.mldong → com.example
   - 模块过滤：移除 dev 相关技能
   - 项目名替换：mldong → example
2. 执行构建：bash .qoder/build-skills.sh --target private --format cursor
3. 检查 dist/private/cursor/ 产物
4. 生成迁移说明文档
```

---

## 💡 使用技巧

### 1. 保存这些提示词
将这些提示词保存到你的笔记软件（如 Notion、Obsidian），需要时快速复制。

### 2. 自定义提示词
根据你的实际需求，修改提示词中的参数（表名、模块名、包名等）。

### 3. 组合使用
可以组合多个场景，例如：
```
先初始化项目 → 生成 CRUD 代码 → 添加数据权限 → 构建多平台产物
```

### 4. 团队共享
将这些提示词放在团队共享文档中，让所有成员都能快速上手。

---

## 📋 检查清单

使用技能规则库前，确保：

- [ ] 已安装 Git Bash（Windows）或终端（Mac/Linux）
- [ ] 已安装 Python 3.x（用于构建脚本）
- [ ] 已安装 PyYAML：`pip3 install pyyaml`
- [ ] `.qoder/` 目录结构完整
- [ ] 已读取 `.qoder/INITIAL_PROMPT.md`

---

**提示**：如果是第一次使用，建议先从"场景 1"开始，让 AI 了解项目背景后再进行后续操作。

## [⭐提问前，先看看这里⭐](https://gitee.com/mldong/mldong/issues)
除默认的mysql数据库，框架已适配以下国产数据库：
* [达梦](https://doc.mldong.com/mldong/db-adapter/dameng.html)
* [神州通用](https://doc.mldong.com/mldong/db-adapter/shouzhoutongyong.html)
* [人大金仓](https://doc.mldong.com/mldong/db-adapter/rendajincang.html)
## ⚡ 一键部署
使用以下命令在 Linux 服务器上快速启动应用（需已安装 Docker 和 docker-compose）。
### mldong-boot2（Java8 + SpringBoot2 版·含工作流引擎）
```bash
curl -fsSL https://www.mldong.com/deploy/mldong-boot2/deploy.sh | bash
```
✅ 自动下载配置并启动后端 + MySQL + Redis + Nginx 前端

🌐 访问地址：http://你的服务器IP:20080
### mldong-boot3（Java17 + SpringBoot3 版·含工作流引擎）
```bash
curl -fsSL https://www.mldong.com/deploy/mldong-boot3/deploy.sh | bash
```
✅ 自动下载配置并启动后端 + MySQL + Redis + Nginx 前端

🌐 访问地址：http://你的服务器IP:20080
## 相关项目 
- [SpringBoot3.x 版本](https://gitee.com/mldong/mldong/tree/boot3/)
- [前端工程](https://gitee.com/mldong/mldong-vue)
- [vben5版前端](https://gitee.com/mldong/mldong-vben5)
- [演示地址-旧版](https://www.mldong.com/?nav=onlinedemo-0) 
- [演示地址-pro版](https://www.mldong.com/?nav=onlinedemo-10) 
- [文档地址](https://doc.mldong.com/)
- [文档地址-pro版](https://doc.mldong.com/mldong/front-pro/pro-explain.html) 
- [Flask版后端](https://gitee.com/mldong666/mldong-python)
- [FastAPI版后端](https://gitee.com/mldong/mldong-fastapi)
- [GoLang版后端](https://gitee.com/mldong/mldong-goframe)

演示环境账号密码：admin/123456

本地环境账号密码：superAdmin/123456

## 框架介绍
| 框架 | 版本     | 备注 | 
| --- |--------| --- | 
| SpringBoot | 2.7.18 | web框架 | 
| Mybatis-Plus | 3.5.7  | ORM框架 |
| sa-token | 1.42.0 | 权限认证 |
| Hutool | 5.8.37 | 工具包 | 
| knife4j | 2.0.7  | 接口文档 | 
| x-file-storage-spring | 2.1.0  | 文件上传 | 
| tlog | 1.5.1  | 日志记录 |
| easypoi | 4.2.0  | excel导入导出 |
| minio | 8.4.3  | 文件存储 |
| xxl-job | 2.4.0  | 分布式任务调度 |

## AI 技能与规则库

mldong 框架内置了完整的 **Qoder AI 技能与规则库**，让 AI 成为懂框架的“老员工”，自动输出高质量、符合项目规范的代码。

> 💡 **Qoder 是什么？**
> 
> Qoder 是一款强大的 AI 编程助手，支持自定义技能和规则，让 AI 深度理解你的项目规范和架构设计。
> 
> 🔗 官方网站：https://qoder.com  
> 📖 使用文档：https://docs.qoder.com

> 🚀 **v1.4.0 新增：多版本构建架构**
> 
> 采用**单一真值源 + 配置驱动构建**方案，支持多平台、多版本自动转换：
> - **真值源**：所有技能和规则统一维护在 `.qoder/` 目录
> - **多平台适配**：Qoder 原生格式 → Cursor/Trae 格式自动转换
> - **版本差异化**：Boot2/Boot3 版本内容自动筛选和替换
> - **企业定制**：包名映射、模块过滤、内容定制
> - **一键构建**：`bash .qoder/build-skills.sh` 自动生成所有版本

### 📚 技能库（Skills）

| 技能 | 说明 | 触发场景 |
|------|------|----------|
| **create-table** | 数据库建表规范 | 需要新建业务表、设计数据库表结构时 |
| **crud** | CRUD 代码生成 | 需要为数据库表生成完整 CRUD 代码时 |
| **excel-import-export** | Excel 导入导出 | 需要为业务模块添加 Excel 导入导出功能时 |
| **dict-config** | 数据字典配置 | 需要创建新的数据字典或枚举类型时 |
| **data-permission** | 数据权限配置 | 需要为业务模块添加数据权限控制时 |
| **redis-cache** | Redis 缓存配置 | 需要为业务模块添加 Redis 缓存功能时 |
| **task-scheduler** | 定时任务配置 | 需要为业务模块添加定时任务或异步任务处理时 |
| **api-provider** | 跨模块 API 接口定义 | 需要为业务模块提供跨模块调用能力时 |

### 📏 规则库（Rules）

| 规则 | 说明 | 适用范围 |
|------|------|----------|
| **规则 1** | 禁止滥用自定义查询接口 | 所有 CRUD 代码生成 |
| **规则 2** | 枚举类生成规范 | 字段包含固定选项时 |
| **规则 3** | CRUD 强制规范 | 所有 CRUD 代码生成 |
| **规则 4** | Excel 导入导出规范 | Excel 功能开发 |
| **规则 5** | Redis 缓存规范 | 缓存功能开发 |
| **规则 6** | 数据字典实现方式选择规范 | 字典功能开发 |
| **规则 7** | 数据权限配置规范 | 数据权限控制开发 |
| **规则 8** | 禁止核心模块直接依赖（强制） | Maven 多模块开发 |
| **规则 9** | 数据库建表规范 | 数据库表设计 |

### 🎯 核心特性

**1. 依赖解耦**
- Maven 多模块架构（mldong-api 接口层 + mldong-core 实现层）
- 禁止核心模块直接依赖，强制通过 API 接口调用
- 支持独立编译和部署

**2. 代码规范**
- Controller 层统一使用 @PostMapping
- Service 层使用 LowCodeServiceUtil.updateById()
- Mapper 层固定使用表别名 `t`
- DTO/VO 层使用分组校验

**3. 开发效率**
- 低代码通用导入导出（LowCodeController）
- 通用查询操作符（m_EQ_、m_LIKE_ 等）
- 代码生成器自动生成基础代码
- AI 技能快速生成标准代码

**4. 企业级功能**
- 基于部门和用户的数据权限控制（@DataScope）
- Redis 缓存延迟双删策略
- 异步任务队列管理和重试机制
- 定时任务后台动态控制

### 💡 使用示例

**示例 1：AI 生成 CRUD 代码**
```
用户：为 stu_student 表生成 CRUD 代码
AI：调用 crud 技能，执行 CodeGenerator 生成代码
    ↓
遵守 controller-rules、service-rules、mapper-rules、dto-vo-rules
```

**示例 2：AI 创建跨模块 API**
```
用户：为订单模块创建跨模块调用的 API 接口
AI：调用 api-provider 技能
    ↓
在 mldong-biz-api 定义 OrderApi 接口
在 mldong-biz-core 实现 OrderProvider
业务模块通过 UserApi、MessageApi 跨模块调用
```

**示例 3：AI 添加异步任务**
```
用户：创建第三方回调补偿定时任务
AI：调用 task-scheduler 技能，使用异步任务队列模式
    ↓
继承 AbstractTaskExecutionTaskRunner
实现 TaskExecutor 接口
通过 TaskExecutionApi 创建任务到队列
支持失败重试和任务历史归档
```

### 📖 详细文档

完整的技能和规则库文档位于 `.qoder/` 目录下：

```
.qoder/
├── SKILLS_AND_RULES_GUIDE.md      # 技能与规则库指南
├── skills/                        # 技能库（8 个技能）
│   ├── create-table/SKILL.md
│   ├── crud/SKILL.md
│   ├── excel-import-export/SKILL.md
│   ├── dict-config/SKILL.md
│   ├── data-permission/SKILL.md
│   ├── redis-cache/SKILL.md
│   ├── task-scheduler/SKILL.md
│   └── api-provider/SKILL.md
├── rules/                         # 规则库（6 个规则文件）
│   ├── code-generation-rules.md   # 代码生成规则（9 条规则）
│   ├── controller-rules.md
│   ├── service-rules.md
│   ├── mapper-rules.md
│   ├── dto-vo-rules.md
│   └── security-rules.md
├── skill-build-config.yml         # 构建配置文件
├── skill-builder.py               # Python 构建脚本
└── build-skills.sh                # Shell 脚本入口
```

### 🛠️ 多平台适配

mldong 技能规则库支持多种 AI 编辑器格式：

| 平台 | 格式 | 构建命令 |
|------|------|----------|
| **Qoder** | `.qoder/skills/` + `.qoder/rules/` | 原生格式，无需构建 |
| **Cursor** | `AGENTS.md` + `agents/` + `rules/` | `bash .qoder/build-skills.sh --format cursor` |
| **Trae** | `AGENTS.md` + `agents/` + `rules/` | `bash .qoder/build-skills.sh --format trae` |

**使用示例**：

```bash
# 构建所有格式
bash .qoder/build-skills.sh

# 只构建 Cursor 格式
bash .qoder/build-skills.sh --format cursor

# 构建产物位于 dist/ 目录
ls dist/public/cursor/
# AGENTS.md  agents/  rules/
```

> 📘 更多详细说明请查看：[.qoder/SKILLS_AND_RULES_GUIDE.md](.qoder/SKILLS_AND_RULES_GUIDE.md)

### 🛡️ 维护者文档

如果你是技能规则库的**维护者**（创建、修改、更新技能），请阅读：

- **[CONTEXT_AND_PERMISSIONS.md](.qoder/CONTEXT_AND_PERMISSIONS.md)** - 完整上下文与权限说明
- **[INITIAL_PROMPT.md](.qoder/INITIAL_PROMPT.md)** - 新会话初始化指南
- **[QUICK_START_PROMPTS.md](.qoder/QUICK_START_PROMPTS.md)** - 快速启动提示词（7 个使用场景 + 4 个维护场景）

## 功能清单

- [ ] 系统设置
	- [x] 用户管理
        - [x] 扮演用户
        - [x] 重置密码
        - [x] 授权角色
    - [x] 在线用户
        - [x] 详情
        - [x] 踢下线
        - [x] 强制注销
	- [x] 角色管理
        - [x] 授权菜单
        - [x] 成员管理
	- [x] 菜单管理
	- [x] 前端路由
        - [x] 同步路由清单
	- [x] 部门管理
	- [x] 岗位管理
    - [x] 数据字典
    - [x] 参数配置
    - [x] 登录日志
    - [ ] 系统日志
	- [ ] 系统通知
- [ ] 工作流程
	- [x] 流程设计
        - [x] 流程设计
        - [x] 表单设计
        - [x] 部署流程
        - [ ] 导出流程
        - [ ] 导入流程
    - [x] 流程定义
	- [x] 发起申请
	- [x] 我发起的
	- [x] 我的待办
      - [x] 同意
      - [x] 拒绝
      - [x] 退回上一步
      - [x] 退回发起人
      - [x] 跳转
      - [x] 转办
      - [x] 委托
      - [x] 抄送
      - [ ] 转发
      - [ ] 加签
      - [ ] 减签
	- [x] 我的已办
	- [x] 我的抄送
- [ ] 在线开发
    - [x] 模型分组
    - [x] 数据模型
        - [x] 导入数据库表
        - [x] 查看元数据
        - [x] 模型字段管理
        - [ ] 在线预览
## 目录结构
```lua
├── mldong-[18080] 后台管理模块主启动模块
	├── com.mldong.config  启动配置
	└── com.mldong.modules  控制层模块
├── mldong-api  API包
    ├── mldong-biz-api  业务模块API包
    ├── mldong-sys-api  系统管理API包
    └── mldong-wf-api 工作流API包
├── mldong-app[18081]  app端主启动模块
	├── com.mldong.config  启动配置
	└── com.mldong.modules  控制层模块
├── mldong-core  业务相关
	├── mldong-biz-core  业务模块核心代码
    ├── mldong-sys-core  系统管理核心代码
		├── com.mldong.config  配置
		└── com.mldong.modules.sys
			├── dto dto层，入参
			├── entity 实体层-该模块不可手动修改，由代码生成工具生成
			├── enums 枚举
			├── excel 导入/导出excel实体
			├── mapper 执久层
			├── provider mldong-api包的实现
			├── service 业务逻辑层
			├── tasks 定时任务
			├── util 工具 
			└── vo VO层，返回实体
	└── mldong-wf-core  工作流核心代码
├── mldong-fremawork  框架
	└── mldong-base  基础模块
	
├── mldong-generator  代码生成器
	├── src/main/java/com/mldong/genertor/CodeGenerator.java 代码生成器主类
	└── src/main/resources
		├── templates 代码生成模板
		└── gencode.setting 代码生成配置文件
	
```

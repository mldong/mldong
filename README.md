## [⭐提问前，先看看这里⭐](https://gitee.com/mldong/mldong/issues)
除默认的mysql数据库，框架已适配以下国产数据库：
* [达梦](https://doc.mldong.com/mldong/db-adapter/dameng.html)
* [神州通用](https://doc.mldong.com/mldong/db-adapter/shouzhoutongyong.html)
* [人大金仓](https://doc.mldong.com/mldong/db-adapter/rendajincang.html)

## 跨系统单点登录（SSO，2026-12-16 起）

本分支已内置跨系统单点登录：签发方已登录用户取一次性签名票据，接收方前端 `/auth/sso` 落地页调 `POST /sys/sso/exchange` 兑换本系统 `token` + `refreshToken`（HS256 JWT，Redis `SET NX EX` 一次性消费，不共享 Redis、不复用 `SA_TOKEN_JWT_SECRET_KEY`）；一期不做单点登出 / 反向免登。

- 配置：`sys_config` 两个默认分组项 `SSO_ENABLED`（默认 `false`）+ `SSO_CONFIG`（JSON，不含密钥），均环境变量优先；`sys_config.content` 已改 `text`，存量库增量脚本 `mldong-website/docs/mysql/upgrade/2026-12-16_sso_config.sql`。
- 密钥走环境变量：优先 `SSO_VERIFY_KEY_{对端编码大写，非字母数字转下划线}`，缺失回落全局 `SSO_VERIFY_KEY`。
- 端点：`POST /sys/sso/ticket`（需登录）、`POST /sys/sso/exchange`（`@SaIgnore` + `g.ignoreUrlList`）；错误码 `10041012~10041022`。
- 文档与契约：`docs/auth/01-认证授权指南.md` §14、`docs/2026-12-16-mldong-sso-plan.md`、`docs/contract-tests/base/01-认证与个人中心.md` UC-0114；双实例契约测试 `contract_runner.py --with-sso ...`。

## 工作流引擎（2026-12-13 起）

本分支的工作流已由 **jeeflow 集成版**接管（`jeeflow-java 1.8.66`）：`mldong-wf-api` / `mldong-wf-core` 收敛为转发 `JeeflowFacade` 的薄层，数据仍落 `wf_process_*` 同表结构。

| 路径 | 状态 | 入口 |
|---|---|---|
| jeeflow 集成版（主推） | 随 `master` 正常迭代 | 本文档、`jeeflow-*` 一键包、vben5-jeeflow 前端 |
| 内置版 | **归档于 2026-12-13，不再接收修复/特性** | gitee `archive/builtin-master-20261213`（仅历史参考，可继续自行使用） |

- **分支说明**：

  | 分支 | 版本 | 说明 |
  |---|---|---|
  | `master` | Java 8 + Spring Boot 2 | boot2 版本（jeeflow 集成） |
  | `boot3` | Java 17 + Spring Boot 3 | boot3 版本（jeeflow 集成） |
  | `boot4` | Java 21 + Spring Boot 4 | 暂未开源，请联系作者 |

  内置版不再保留维护分支，旧一键包已从官网下架（旧目录若仍可访问，也不再维护或重新构建）。
- **升级须知**：
  - 数据：沿用 `wf_process_*` 同表结构，本次切换不需要 DDL 变更；
  - 接口：内置版独有的代码生成类接口（`processDesignHis/*`、`processTaskActor/*`）已移除，请按 jeeflow 契约调用（[接口规范](https://jeeflow-doc.mldong.com/spec/06-facade.html)）；
  - 前端：请使用 [mldong-vben5-jeeflow](https://github.com/mldong/mldong-vben5-jeeflow)，内置 wf 视图不再更新；
  - 语义差异（设计删除、已办归属等）以 jeeflow 契约为准。
- **文档与演示**：[jeeflow 规范](https://jeeflow-doc.mldong.com) ｜ [流程演示](https://flow.mldong.com) ｜ [pro 演示](https://flow-pro.mldong.com) ｜ [vben5-jeeflow 演示](https://vben5-jeeflow.mldong.com)
- **历史教程与付费源码**：内置版源码永久停在归档分支，可继续使用，但不再接收修复与特性；问题请走 jeeflow 线。

## ⚡ 一键部署
使用以下命令在 Linux 服务器上快速启动应用（需已安装 Docker 和 docker-compose）。
### mldong-boot2（Java8 + SpringBoot2 · jeeflow 版）
```bash
curl -fsSL https://www.mldong.com/deploy/mldong-boot2-jeeflow/deploy.sh | bash
```
✅ 自动下载配置并启动后端 + MySQL + Redis + Nginx 前端

🌐 访问地址：http://你的服务器IP:22080
### mldong-boot3（Java17 + SpringBoot3 · jeeflow 版）
```bash
curl -fsSL https://www.mldong.com/deploy/mldong-boot3-jeeflow/deploy.sh | bash
```
✅ 自动下载配置并启动后端 + MySQL + Redis + Nginx 前端

🌐 访问地址：http://你的服务器IP:22180

### 数据库初始化种子（与一键部署同源）
一键部署的库由种子镜像 `mldong/mysql:mldong-plus-jeeflow` 预置；手工起库或导入现有 MySQL 时，使用官网种子件（与一键部署、jeeflow-pro 演示站同一份数据）：
- [mldong-plus-jeeflow.sql](https://www.mldong.com/sql/mldong-plus-jeeflow.sql)
- [mldong-plus-jeeflow.sql.gz](https://www.mldong.com/sql/mldong-plus-jeeflow.sql.gz)

## 相关项目 
- [SpringBoot3.x 版本](https://gitee.com/mldong/mldong/tree/boot3/)
- [前端工程](https://gitee.com/mldong/mldong-vue)
- [vben5版前端](https://gitee.com/mldong/mldong-vben5)
- [vben5-jeeflow 前端](https://github.com/mldong/mldong-vben5-jeeflow)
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
| jeeflow | 1.8.66 | 工作流引擎（集成版） |
| Hutool | 5.8.37 | 工具包 | 
| knife4j | 2.0.7  | 接口文档 | 
| x-file-storage-spring | 2.1.0  | 文件上传 | 
| tlog | 1.5.1  | 日志记录 |
| easypoi | 4.2.0  | excel导入导出 |
| minio | 8.4.3  | 文件存储 |
| xxl-job | 2.4.0  | 分布式任务调度 |

## 🤖 AI 辅助开发

mldong 框架内置了完整的 AI 技能与规则库，让 AI 成为懂框架的"老员工"，自动输出高质量、符合项目规范的代码。

👉 **开发者请查看**：[.qoder/handbook/README.md](.qoder/handbook/README.md) - AI 技能使用指南 + 常见问题集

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
    - [x] 定时任务
    - [x] 定时任务
    - [x] 任务执行记录
	- [x] 日志管理
      - [x] 访问日志
      - [x] 操作日志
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
      - [x] 转发
      - [x] 加签
      - [x] 减签
	- [x] 我的已办
	- [x] 我的抄送
    - [x] 我的委托
- [x] 在线开发
    - [x] 模型分组
    - [x] 数据模型
        - [x] 导入数据库表
        - [x] 查看元数据
        - [x] 模型字段管理
        - [x] 在线预览
## 目录结构
```lua
├── mldong-[28082] 后台管理模块主启动模块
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
	└── mldong-wf-core  工作流转发层（转发 JeeflowFacade）
├── mldong-fremawork  框架
	└── mldong-base  基础模块
	
├── mldong-generator  代码生成器
	├── src/main/java/com/mldong/genertor/CodeGenerator.java 代码生成器主类
	└── src/main/resources
		├── templates 代码生成模板
		└── gencode.setting 代码生成配置文件
	
```

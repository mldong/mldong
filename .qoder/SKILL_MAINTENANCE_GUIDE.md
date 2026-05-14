# mldong 技能规则库维护指南

## 📋 核心原则

### 双分支维护策略

- **master 分支**：主要维护 `.qoder/` 的地方 ✅
- **boot3 分支**：也提交 `.qoder/` 到版本库，但不手动修改
- **同步方式**：从 master 同步到 boot3，保持内容一致
- **优势**：切换分支时无需手动删除/复制文件，Git 自动处理

### 维护规则

1. ✅ **只在 master 分支编辑** `.qoder/` 目录
2. ✅ **boot3 分支的 `.qoder/` 通过同步更新**，不手动修改
3. ✅ **同步后立即提交**，保持版本库同步
4. ✅ **两个分支的 `.qoder/` 内容保持一致**

---

## 🔄 同步流程

### 场景 1：首次同步（boot3 已有 .qoder）

```bash
# 在 master 分支执行
cd /d/mldong/opensource/mldong
bash .qoder/sync-to-boot3.sh
```

**脚本会自动完成**：
1. ✅ 构建 boot3 版本的技能规则产物
2. ✅ 切换到 boot3 分支
3. ✅ 备份现有的 `.qoder/`（如果有）
4. ✅ 从 master 复制 `.qoder/`
5. ✅ 提交到 boot3 分支
6. ✅ 询问是否返回 master 分支

### 场景 2：后续更新

```bash
# 1. 在 master 分支修改技能规则
# 例如：修改 .qoder/skills/crud/SKILL.md

# 2. 提交到 master
git add .qoder/
git commit -m "feat(qoder): 更新 crud 技能"
git push

# 3. 同步到 boot3
bash .qoder/sync-to-boot3.sh

# 4. 推送到 boot3 分支
cd boot3分支（如果脚本没有自动返回）
git push
```

---

## 📁 目录结构

### master 分支

```
.qoder/                          ✅ 维护在这里
├── skills/                      # 8 个技能
│   ├── api-provider/SKILL.md
│   ├── create-table/SKILL.md
│   ├── crud/SKILL.md
│   ├── data-permission/SKILL.md
│   ├── dict-config/SKILL.md
│   ├── excel-import-export/SKILL.md
│   ├── redis-cache/SKILL.md
│   └── task-scheduler/SKILL.md
├── rules/                       # 6 个规则
│   ├── code-generation-rules.md
│   ├── controller-rules.md
│   ├── dto-vo-rules.md
│   ├── mapper-rules.md
│   ├── security-rules.md
│   └── service-rules.md
├── skill-build-config.yml       # 构建配置
├── skill-builder.py             # Python 构建脚本
├── build-skills.sh              # Shell 脚本入口
├── sync-to-boot3.sh             # 同步脚本（新增）
├── CONTEXT_AND_PERMISSIONS.md   # 维护者权限文档
├── INITIAL_PROMPT.md            # 初始化指南
└── QUICK_START_PROMPTS.md       # 快速启动提示词

dist/                            ❌ 不提交（在 .gitignore 中）
└── public/
    ├── cursor/                  # Cursor 格式产物
    └── trae/                    # Trae 格式产物
```

### boot3 分支

```
.qoder/                          ✅ 从 master 同步，提交到版本库
├── skills/                      # 与 master 相同
├── rules/                       # 与 master 相同
└── ...                          # 其他文件与 master 相同

dist/                            ❌ 不提交
```

**注意**：boot3 分支的 `.qoder/` 也提交到版本库，这样可以：
- 切换分支时无需手动删除/复制文件
- Git 自动处理版本差异
- 使用更便捷

---

## 🛠️ 构建命令

### 构建所有版本

```bash
# 构建所有目标、所有格式、所有版本
bash .qoder/build-skills.sh
```

### 构建特定版本

```bash
# 只构建 boot2 版本
bash .qoder/build-skills.sh --version boot2

# 只构建 boot3 版本
bash .qoder/build-skills.sh --version boot3
```

### 构建特定格式

```bash
# 构建 Cursor 格式
bash .qoder/build-skills.sh --format cursor

# 构建 Trae 格式
bash .qoder/build-skills.sh --format trae

# 构建 Qoder 原生格式
bash .qoder/build-skills.sh --format qoder
```

### 构建特定目标

```bash
# 构建开源公共版
bash .qoder/build-skills.sh --target public

# 构建企业定制版
bash .qoder/build-skills.sh --target private
```

---

## 📝 版本差异化配置

### skill-build-config.yml

```yaml
version_config:
  boot2:
    jdk_version: 8
    springboot_version: "2.7.18"
    content_replacements:
      "jakarta.": "javax."
      "SpringBoot 3": "SpringBoot 2.7.18"
      "JDK 17": "JDK 8"
  
  boot3:
    jdk_version: 17
    springboot_version: "3.2.5"
    content_replacements:
      "javax.": "jakarta."
      "SpringBoot 2.7.18": "SpringBoot 3.2.5"
      "JDK 8": "JDK 17"
```

### 自动替换规则

构建脚本会自动处理以下差异：

| 内容 | Boot2 | Boot3 |
|------|-------|-------|
| 包名 | `javax.servlet` | `jakarta.servlet` |
| SpringBoot | `2.7.18` | `3.2.5` |
| JDK | `8` | `17` |
| Swagger | `@Api` | `@Tag` (SpringDoc) |

---

## ⚠️ 注意事项

### ✅ 允许的操作

1. **在 master 分支修改 `.qoder/` 目录**
   ```bash
   # 修改技能文件
   vim .qoder/skills/crud/SKILL.md
   
   # 提交
   git add .qoder/
   git commit -m "feat(qoder): 更新 crud 技能"
   ```

2. **使用同步脚本更新 boot3**
   ```bash
   bash .qoder/sync-to-boot3.sh
   ```

3. **查看构建产物**
   ```bash
   ls dist/public/cursor/
   ```

### ❌ 禁止的操作

1. **在 boot3 分支手动修改 `.qoder/`**
   ```bash
   # ❌ 错误
   git checkout boot3
   vim .qoder/skills/crud/SKILL.md  # 不要这样做！
   ```

2. **直接修改构建产物**
   ```bash
   # ❌ 错误
   vim dist/public/cursor/agents/crud/SKILL.md  # 不要这样做！
   ```

3. **提交 dist/ 目录**
   ```bash
   # ❌ 错误（已在 .gitignore 中）
   git add dist/
   ```

---

## 🔍 验证同步结果

### 检查 master 分支

```bash
git checkout master
git status .qoder/
# 应该显示：nothing to commit, working tree clean
```

### 检查 boot3 分支

```bash
git checkout boot3
git log --oneline -5 -- .qoder/
# 应该看到最新的同步提交
```

### 验证构建产物

```bash
# 构建 boot3 版本
bash .qoder/build-skills.sh --version boot3

# 检查产物
ls dist/public/cursor/agents/
# 应该看到 8 个技能文件夹

# 验证包名替换
grep -r "jakarta" dist/public/cursor/agents/ | head -5
# 应该看到 jakarta.* 包名（Boot3 版本）
```

---

## 📚 相关文档

- **[CONTEXT_AND_PERMISSIONS.md](CONTEXT_AND_PERMISSIONS.md)** - 维护者权限与职责
- **[INITIAL_PROMPT.md](INITIAL_PROMPT.md)** - 新会话初始化指南
- **[QUICK_START_PROMPTS.md](QUICK_START_PROMPTS.md)** - 快速启动提示词
- **[SKILLS_AND_RULES_GUIDE.md](SKILLS_AND_RULES_GUIDE.md)** - 技能与规则库指南

---

## 🎯 常见问题

### Q1: 如果 master 和 boot3 的 .qoder 冲突怎么办？

**A**: 使用同步脚本会自动处理：
```bash
bash .qoder/sync-to-boot3.sh
```

脚本会：
1. 备份 boot3 的现有 `.qoder/`
2. 从 master 覆盖
3. 提交到 boot3

### Q2: 同步后 boot3 的构建产物在哪里？

**A**: 在 `dist/public/` 目录下：
```bash
# Cursor 格式
dist/public/cursor/

# Trae 格式
dist/public/trae/
```

注意：`dist/` 在 `.gitignore` 中，不会被提交。

### Q3: 如何只更新技能文件，不同步到 boot3？

**A**: 直接在 master 分支修改并提交：
```bash
git add .qoder/skills/
git commit -m "feat(qoder): 更新技能文件"
git push

# 需要时再同步到 boot3
bash .qoder/sync-to-boot3.sh
```

### Q4: 同步脚本执行失败怎么办？

**A**: 检查以下几点：
1. 是否在 master 分支执行？
2. `.qoder/` 目录是否存在？
3. 是否有未提交的更改？

手动同步：
```bash
# 切换到 boot3
git checkout boot3

# 从 master 复制
git checkout master -- .qoder/

# 提交
git add .qoder/
git commit -m "chore(qoder): sync from master"
```

---

## 📞 技术支持

如有问题，请查阅：
- 项目文档：[README.md](../README.md)
- 技能指南：[SKILLS_AND_RULES_GUIDE.md](SKILLS_AND_RULES_GUIDE.md)
- 构建配置：[skill-build-config.yml](skill-build-config.yml)

---

**最后更新**: 2026-05-14  
**维护者**: mldong  
**版本**: v1.0.0

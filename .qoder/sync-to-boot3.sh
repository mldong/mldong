#!/bin/bash

# ============================================
# mldong 技能规则库同步脚本
# 用途：从 master 分支同步 .qoder 到 boot3 分支
# ============================================

set -e

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

print_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查当前分支
current_branch=$(git branch --show-current)
if [ "$current_branch" != "master" ]; then
    print_error "必须在 master 分支执行此脚本！"
    print_info "当前分支: $current_branch"
    exit 1
fi

print_info "=========================================="
print_info "mldong 技能规则库同步工具"
print_info "=========================================="
print_info "从 master 同步 .qoder 到 boot3 分支"
echo ""

# 检查 .qoder 目录是否存在
if [ ! -d ".qoder" ]; then
    print_error ".qoder 目录不存在！"
    exit 1
fi

# 构建 boot3 版本产物
print_info "步骤 1: 构建 boot3 版本技能规则..."
bash .qoder/build-skills.sh --target public --format cursor --version boot3
print_info "✅ 构建完成"
echo ""

# 备份 boot3 分支的 .qoder（如果存在）
print_info "步骤 2: 切换到 boot3 分支..."
git checkout boot3

# 如果 boot3 已有 .qoder，先备份
if [ -d ".qoder" ]; then
    print_warning "检测到 boot3 分支已有 .qoder 目录"
    print_info "正在备份到 .qoder.backup..."
    rm -rf .qoder.backup
    mv .qoder .qoder.backup
    print_info "✅ 备份完成"
fi

# 从 master 复制 .qoder
print_info "步骤 3: 从 master 分支复制 .qoder..."
git checkout master -- .qoder/
print_info "✅ 复制完成"

# 清理临时备份
if [ -d ".qoder.backup" ]; then
    print_info "步骤 4: 清理备份..."
    rm -rf .qoder.backup
    print_info "✅ 清理完成"
fi

# 提交到 boot3 分支
print_info "步骤 5: 提交到 boot3 分支..."
git add .qoder/
git commit -m "chore(qoder): sync .qoder from master branch

同步内容：
- 8 个技能文件（skills/）
- 6 个规则文件（rules/）
- 构建配置文件（skill-build-config.yml）
- 构建脚本（build-skills.sh, skill-builder.py）
- 维护者文档（CONTEXT_AND_PERMISSIONS.md, INITIAL_PROMPT.md, QUICK_START_PROMPTS.md）

注意：.qoder 目录统一在 master 分支维护，boot3 分支仅通过此脚本同步。
" || print_warning "没有需要提交的内容"

print_info "✅ 提交完成"
echo ""

# 构建产物提示
print_info "=========================================="
print_info "✅ 同步完成！"
print_info "=========================================="
echo ""
print_info "构建产物位置："
print_info "  dist/public/cursor/  (Cursor 格式)"
print_info "  dist/public/trae/    (Trae 格式)"
echo ""
print_warning "注意："
print_warning "  - .qoder/ 目录已同步到 boot3 分支"
print_warning "  - dist/ 目录在 .gitignore 中，不会被提交"
print_warning "  - 如需使用，请手动复制构建产物"
echo ""

# 返回 master 分支
print_info "是否返回 master 分支？(y/n)"
read -r response
if [[ "$response" =~ ^[Yy]$ ]]; then
    git checkout master
    print_info "✅ 已返回 master 分支"
fi

print_info ""
print_info "🎉 全部完成！"

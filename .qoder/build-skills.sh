#!/bin/bash
# mldong 技能规则库构建脚本入口
# 用法: ./build-skills.sh [target] [format] [version]

set -e

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 打印带颜色的消息
print_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查 Python 是否安装
check_python() {
    if ! command -v python3 &> /dev/null; then
        print_error "Python3 未安装，请先安装 Python 3.6+"
        exit 1
    fi
    
    PYTHON_VERSION=$(python3 --version 2>&1 | awk '{print $2}')
    print_info "Python 版本: $PYTHON_VERSION"
}

# 检查依赖
check_dependencies() {
    print_info "检查依赖..."
    
    # 检查 PyYAML
    if ! python3 -c "import yaml" 2>/dev/null; then
        print_warning "PyYAML 未安装，正在安装..."
        pip3 install pyyaml -q
    fi
    
    print_success "依赖检查完成"
}

# 显示帮助
show_help() {
    echo "mldong 技能规则库构建脚本"
    echo ""
    echo "用法: ./build-skills.sh [选项]"
    echo ""
    echo "选项:"
    echo "  --target <目标>      构建目标 (default: all)"
    echo "                       可选值: public, private, paid_boot2, paid_boot3, all"
    echo ""
    echo "  --format <格式>      输出格式 (default: all)"
    echo "                       可选值: qoder, cursor, trae, all"
    echo ""
    echo "  --version <版本>     版本 (default: all)"
    echo "                       可选值: boot2, boot3, all"
    echo ""
    echo "  --config <配置文件>  配置文件路径 (default: .qoder/skill-build-config.yml)"
    echo ""
    echo "  --help               显示此帮助信息"
    echo ""
    echo "示例:"
    echo "  # 构建所有目标、所有格式、所有版本"
    echo "  ./build-skills.sh"
    echo ""
    echo "  # 只构建开源通用版的 Cursor 格式"
    echo "  ./build-skills.sh --target public --format cursor"
    echo ""
    echo "  # 构建 Boot2 付费版的 Qoder 格式"
    echo "  ./build-skills.sh --target paid_boot2 --format qoder --version boot2"
    echo ""
}

# 主函数
main() {
    print_info "=========================================="
    print_info "mldong 技能规则库构建工具"
    print_info "=========================================="
    echo ""
    
    # 解析参数
    TARGET="all"
    FORMAT="all"
    VERSION="all"
    CONFIG=".qoder/skill-build-config.yml"
    
    while [[ $# -gt 0 ]]; do
        case $1 in
            --target)
                TARGET="$2"
                shift 2
                ;;
            --format)
                FORMAT="$2"
                shift 2
                ;;
            --version)
                VERSION="$2"
                shift 2
                ;;
            --config)
                CONFIG="$2"
                shift 2
                ;;
            --help|-h)
                show_help
                exit 0
                ;;
            *)
                print_error "未知参数: $1"
                show_help
                exit 1
                ;;
        esac
    done
    
    # 检查环境
    check_python
    check_dependencies
    
    # 检查配置文件
    if [ ! -f "$CONFIG" ]; then
        print_error "配置文件不存在: $CONFIG"
        exit 1
    fi
    
    print_info "配置: target=$TARGET, format=$FORMAT, version=$VERSION"
    print_info "配置文件: $CONFIG"
    echo ""
    
    # 执行构建
    print_info "开始构建..."
    echo ""
    
    python3 .qoder/skill-builder.py \
        --target "$TARGET" \
        --format "$FORMAT" \
        --version "$VERSION" \
        --config "$CONFIG"
    
    EXIT_CODE=$?
    
    if [ $EXIT_CODE -eq 0 ]; then
        echo ""
        print_success "=========================================="
        print_success "构建成功！"
        print_success "=========================================="
        echo ""
        print_info "产物位置: dist/"
        echo ""
        
        # 显示产物结构
        if [ -d "dist" ]; then
            print_info "产物结构:"
            tree dist -L 3 -I '__pycache__' 2>/dev/null || ls -la dist/
        fi
    else
        print_error "构建失败，退出码: $EXIT_CODE"
        exit $EXIT_CODE
    fi
}

# 执行主函数
main "$@"

#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
mldong 技能规则库构建脚本
单一真值源，多版本差异化构建
支持：Qoder, Cursor, Trae, Copilot, Windsurf 等多平台
"""

import json
import os
import re
import yaml
import shutil
import argparse
import logging
from pathlib import Path
from datetime import datetime
from typing import Dict, List, Optional, Tuple

# 配置日志
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


class SkillBuilder:
    """技能构建器"""
    
    def __init__(self, config_path: str = '.qoder/skill-build-config.yml'):
        """初始化构建器"""
        self.config_path = Path(config_path)
        self.config = self._load_config()
        self.source_path = Path(self.config['source']['path'])
        
        logger.info(f"配置加载成功: {self.config_path}")
        logger.info(f"真值源路径: {self.source_path}")
    
    def _load_config(self) -> Dict:
        """加载配置文件"""
        if not self.config_path.exists():
            raise FileNotFoundError(f"配置文件不存在: {self.config_path}")
        
        with open(self.config_path, 'r', encoding='utf-8') as f:
            return yaml.safe_load(f)
    
    def build(self, target: str = 'all', format: str = 'all', version: str = 'all'):
        """主构建流程"""
        logger.info("=" * 60)
        logger.info("开始构建技能规则库")
        logger.info("=" * 60)
        
        # 解析目标
        targets = self._parse_targets(target)
        formats = self._parse_formats(format)
        versions = self._parse_versions(version)
        
        # 构建每个组合
        for t in targets:
            for f in formats:
                for v in versions:
                    if t in ['paid_boot2', 'paid_boot3']:
                        # 付费版本有固定的 version
                        v = t.replace('paid_', '')
                        self._build_target(t, f, v)
                    else:
                        self._build_target(t, f, v)
        
        logger.info("=" * 60)
        logger.info("✅ 构建完成！")
        logger.info("=" * 60)
    
    def _parse_targets(self, target: str) -> List[str]:
        """解析目标参数"""
        if target == 'all':
            return ['public', 'private', 'enterprise', 'paid_boot2', 'paid_boot3']
        return [target]
    
    def _parse_formats(self, format: str) -> List[str]:
        """解析格式参数"""
        if format == 'all':
            return ['qoder', 'cursor', 'trae']
        return [format]
    
    def _parse_versions(self, version: str) -> List[str]:
        """解析版本参数"""
        if version == 'all':
            return ['boot2', 'boot3']
        return [version]
    
    def _build_target(self, target: str, format: str, version: str):
        """构建特定目标"""
        logger.info(f"\n🔨 构建: target={target}, format={format}, version={version}")
        
        # 1. 加载技能文件
        skills = self._load_skills()
        rules = self._load_rules()
        
        # 2. 应用过滤规则
        if target == 'private' or target == 'enterprise':
            skills = self._apply_module_filter(skills)
            rules = self._apply_rule_filter(rules)
            skills = self._apply_naming_mapping(skills)
            rules = self._apply_naming_mapping_rules(rules)
        
        if version in ['boot2', 'boot3']:
            skills = self._apply_version_config(skills, version)
            rules = self._apply_version_config_rules(rules, version)
        
        # 3. 格式转换
        if format in ['cursor', 'trae', 'continue','copilot', 'windsurf', 'cline']:
            skills = self._convert_to_platform_format(skills, format)
            rules = self._convert_rules_to_platform_format(rules, format)
        
        # 4. 输出产物
        output_path = self._get_output_path(target, format, version)
        self._write_skills(skills, output_path, format)
        self._write_rules(rules, output_path, format)
        
        # 5. 生成入口文件（如果需要）
        if format in ['cursor', 'trae', 'copilot', 'windsurf', 'cline']:
            self._generate_entry_file(skills, rules, output_path, format)
        
        logger.info(f"✅ 构建成功: {output_path}")
    
    def _load_skills(self) -> List[Dict]:
        """加载所有技能文件"""
        skills = []
        skills_dir = self.source_path / 'skills'
        
        if not skills_dir.exists():
            logger.warning(f"技能目录不存在: {skills_dir}")
            return skills
        
        for skill_dir in sorted(skills_dir.iterdir()):
            if skill_dir.is_dir():
                skill_file = skill_dir / 'SKILL.md'
                if skill_file.exists():
                    content = skill_file.read_text(encoding='utf-8')
                    metadata, body = self._parse_frontmatter(content)
                    
                    skills.append({
                        'name': skill_dir.name,
                        'path': skill_file,
                        'content': content,
                        'body': body,
                        'metadata': metadata
                    })
                    logger.debug(f"加载技能: {skill_dir.name}")
        
        logger.info(f"已加载 {len(skills)} 个技能文件")
        return skills
    
    def _load_rules(self) -> List[Dict]:
        """加载所有规则文件"""
        rules = []
        rules_dir = self.source_path / 'rules'
        
        if not rules_dir.exists():
            logger.warning(f"规则目录不存在: {rules_dir}")
            return rules
        
        for rule_file in sorted(rules_dir.iterdir()):
            if rule_file.is_file() and rule_file.suffix == '.md':
                content = rule_file.read_text(encoding='utf-8')
                rules.append({
                    'name': rule_file.stem,
                    'path': rule_file,
                    'content': content
                })
                logger.debug(f"加载规则: {rule_file.name}")
        
        logger.info(f"已加载 {len(rules)} 个规则文件")
        return rules
    
    def _parse_frontmatter(self, content: str) -> Tuple[Dict, str]:
        """解析 YAML Front Matter"""
        match = re.match(r'^---\n(.*?)\n---\n(.*)', content, re.DOTALL)
        
        if match:
            try:
                metadata = yaml.safe_load(match.group(1))
                body = match.group(2)
                return metadata or {}, body
            except yaml.YAMLError as e:
                logger.warning(f"YAML 解析失败: {e}")
                return {}, content
        else:
            return {}, content
    
    def _apply_module_filter(self, skills: List[Dict]) -> List[Dict]:
        """应用模块过滤"""
        filter_config = self.config.get('module_filter', {})
        exclude_skills = filter_config.get('exclude_skills', [])
        
        filtered = []
        for skill in skills:
            if skill['name'] not in exclude_skills:
                filtered.append(skill)
            else:
                logger.info(f"过滤技能: {skill['name']}")
        
        return filtered
    
    def _apply_rule_filter(self, rules: List[Dict]) -> List[Dict]:
        """应用规则文件过滤"""
        filter_config = self.config.get('module_filter', {})
        exclude_rules = filter_config.get('exclude_rules', [])
        
        filtered = []
        for rule in rules:
            if rule['name'] not in exclude_rules:
                filtered.append(rule)
            else:
                logger.info(f"过滤规则: {rule['name']}")
        
        return filtered
    
    def _apply_naming_mapping(self, skills: List[Dict]) -> List[Dict]:
        """应用命名映射"""
        mapping = self.config.get('naming_mapping', {})
        
        # 1. 包名前缀替换
        package_prefix = mapping.get('package_prefix', {})
        for old_prefix, new_prefix in package_prefix.items():
            # 自动生成子包名替换（com.mldong -> cn.gxiit, com.mldong.modules -> cn.gxiit.modules）
            for old, new in [(old_prefix, new_prefix), 
                            (f"{old_prefix}.modules", f"{new_prefix}.modules"),
                            (f"{old_prefix}.base", f"{new_prefix}.base"),
                            (f"{old_prefix}.util", f"{new_prefix}.util"),
                            (f"{old_prefix}.validation", f"{new_prefix}.validation"),
                            (f"{old_prefix}.annotation", f"{new_prefix}.annotation")]:
                # 生成路径格式替换
                old_path = old.replace('.', '/')
                new_path = new.replace('.', '/')
                
                for skill in skills:
                    content = skill['content']
                    content = content.replace(old, new)
                    content = content.replace(old_path, new_path)
                    skill['content'] = content
        
        # 2. 模块名前缀替换
        module_prefix = mapping.get('module_prefix', {})
        for old_prefix, new_prefix in module_prefix.items():
            for skill in skills:
                content = skill['content']
                content = content.replace(old_prefix, new_prefix)
                skill['content'] = content
        
        # 3. 全局文本替换
        global_replacements = mapping.get('global_replacements', {})
        for old, new in global_replacements.items():
            for skill in skills:
                content = skill['content']
                content = content.replace(old, new)
                skill['content'] = content
        
        # 重新解析 body
        for skill in skills:
            _, skill['body'] = self._parse_frontmatter(skill['content'])
            
        logger.info("已应用命名映射")
        return skills
    
    def _apply_naming_mapping_rules(self, rules: List[Dict]) -> List[Dict]:
        """应用命名映射到规则文件"""
        mapping = self.config.get('naming_mapping', {})
        
        # 1. 包名前缀替换
        package_prefix = mapping.get('package_prefix', {})
        for old_prefix, new_prefix in package_prefix.items():
            # 自动生成子包名替换
            for old, new in [(old_prefix, new_prefix), 
                            (f"{old_prefix}.modules", f"{new_prefix}.modules"),
                            (f"{old_prefix}.base", f"{new_prefix}.base"),
                            (f"{old_prefix}.util", f"{new_prefix}.util"),
                            (f"{old_prefix}.validation", f"{new_prefix}.validation"),
                            (f"{old_prefix}.annotation", f"{new_prefix}.annotation")]:
                # 生成路径格式替换
                old_path = old.replace('.', '/')
                new_path = new.replace('.', '/')
                
                for rule in rules:
                    content = rule['content']
                    content = content.replace(old, new)
                    content = content.replace(old_path, new_path)
                    rule['content'] = content
        
        # 2. 模块名前缀替换
        module_prefix = mapping.get('module_prefix', {})
        for old_prefix, new_prefix in module_prefix.items():
            for rule in rules:
                content = rule['content']
                content = content.replace(old_prefix, new_prefix)
                rule['content'] = content
        
        # 3. 全局文本替换
        global_replacements = mapping.get('global_replacements', {})
        for old, new in global_replacements.items():
            for rule in rules:
                content = rule['content']
                content = content.replace(old, new)
                rule['content'] = content
        
        logger.info("已应用规则命名映射")
        return rules
    
    def _apply_version_config(self, skills: List[Dict], version: str) -> List[Dict]:
        """应用版本配置"""
        version_config = self.config.get('version_config', {}).get(version, {})
        remove_skills = version_config.get('remove_skills', [])
        content_replacements = version_config.get('content_replacements', {})
        
        filtered = []
        for skill in skills:
            # 检查是否需要移除
            if skill['name'] in remove_skills:
                logger.info(f"移除技能（版本 {version}）: {skill['name']}")
                continue
            
            # 应用内容替换
            if content_replacements:
                content = skill['content']
                for old, new in content_replacements.items():
                    content = content.replace(old, new)
                skill['content'] = content
                _, skill['body'] = self._parse_frontmatter(content)
            
            filtered.append(skill)
        
        # 添加专属技能
        exclusive_skills = version_config.get('exclusive_skills', [])
        for exclusive in exclusive_skills:
            exclusive_file = self.source_path / f'skills-exclusive/{version}/{exclusive}/SKILL.md'
            if exclusive_file.exists():
                content = exclusive_file.read_text(encoding='utf-8')
                metadata, body = self._parse_frontmatter(content)
                filtered.append({
                    'name': exclusive,
                    'path': exclusive_file,
                    'content': content,
                    'body': body,
                    'metadata': metadata
                })
                logger.info(f"添加专属技能（版本 {version}）: {exclusive}")
        
        return filtered
    
    def _apply_version_config_rules(self, rules: List[Dict], version: str) -> List[Dict]:
        """应用版本配置到规则文件"""
        version_config = self.config.get('version_config', {}).get(version, {})
        content_replacements = version_config.get('content_replacements', {})
        
        for rule in rules:
            if content_replacements:
                content = rule['content']
                for old, new in content_replacements.items():
                    content = content.replace(old, new)
                rule['content'] = content
        
        return rules
    
    def _convert_to_platform_format(self, skills: List[Dict], platform: str) -> List[Dict]:
        """转换为平台特定格式"""
        platform_config = self.config.get('platform_config', {}).get(platform, {})
        keep_frontmatter = platform_config.get('keep_frontmatter', False)
        
        for skill in skills:
            if not keep_frontmatter:
                # 剥离 YAML Front Matter
                skill['content'] = skill['body']
        
        return skills
    
    def _convert_rules_to_platform_format(self, rules: List[Dict], platform: str) -> List[Dict]:
        """转换规则文件为平台格式"""
        platform_config = self.config.get('platform_config', {}).get(platform, {})
        keep_frontmatter = platform_config.get('keep_frontmatter', False)
        file_extension = platform_config.get('file_extension', '.md')
        
        for rule in rules:
            # 更新文件扩展名
            rule['extension'] = file_extension
            if (platform == 'cursor' or platform == 'trae' or platform == 'continue') and keep_frontmatter:
                # Cursor/Trae 格式：转换 trigger 字段（两者格式相同）
                content = rule['content']
                
                # 转换 trigger 字段：always_on → alwaysApply: true
                if 'trigger: always_on' in content:
                    content = content.replace('trigger: always_on', 'alwaysApply: true')
                elif 'trigger: manual' in content:
                    # 移除 trigger: manual 行，如果已有 alwaysApply 字段则不重复添加
                    content = content.replace('trigger: manual\n', '')
                    if 'alwaysApply:' not in content:
                        content = content.replace('---\n', '---\nalwaysApply: false\n', 1)
                elif 'trigger: glob' in content:
                    # 转换 trigger: glob → alwaysApply: false
                    content = content.replace('trigger: glob', 'alwaysApply: false')
                    
                    # 读取 Qoder 的 glob 字段（单数）并转换为 Cursor/Trae 的 globs 字段（复数，字符串格式）
                    import re
                    glob_match = re.search(r'glob:\s*(.+)', content)
                    if glob_match:
                        glob_value = glob_match.group(1).strip()
                        # Qoder 的 glob 字段直接转换为 Cursor/Trae 的 globs 字段（保持字符串格式）
                        path_list = [path.strip(' "\'') for path in glob_value.split(',')]
                        json_array_str = json.dumps(path_list, ensure_ascii=False)
                        if platform == 'continue':
                            content = re.sub(
                                r'glob:\s*.+',
                                f'globs: {json_array_str}',
                                content
                            )
                        else:
                            # 替换 glob 字段为 globs 字段（单数→复数）
                            content = re.sub(
                                r'glob:\s*.+',
                                f'globs: {glob_value}',
                                content
                            )
                elif 'trigger: model_decision' in content:
                    # 移除 trigger: model_decision 行，如果已有 alwaysApply 字段则不重复添加
                    content = content.replace('trigger: model_decision\n', '')
                    if 'alwaysApply:' not in content:
                        content = content.replace('---\n', '---\nalwaysApply: false\n', 1)
                
                rule['content'] = content
        
        return rules
    
    def _get_output_path(self, target: str, format: str, version: str) -> Path:
        """获取输出路径"""
        output_config = self.config.get('output', {}).get(target, {})
        base_path = Path(output_config.get('path', 'dist'))
        
        if target in ['paid_boot2', 'paid_boot3']:
            return base_path
        else:
            return base_path / format
    
    def _write_skills(self, skills: List[Dict], output_path: Path, format: str):
        """写入技能文件"""
        platform_config = self.config.get('platform_config', {}).get(format, {})
        skill_dir = platform_config.get('skill_dir', 'skills')
        
        if skill_dir:
            skills_output = output_path / skill_dir
        else:
            skills_output = output_path
        
        skills_output.mkdir(parents=True, exist_ok=True)
        
        for skill in skills:
            if skill_dir:
                skill_file = skills_output / skill['name'] / 'SKILL.md'
            else:
                skill_file = skills_output / f"{skill['name']}.md"
            
            skill_file.parent.mkdir(parents=True, exist_ok=True)
            skill_file.write_text(skill['content'], encoding='utf-8')
            logger.debug(f"写入技能: {skill_file}")
    
    def _write_rules(self, rules: List[Dict], output_path: Path, format: str):
        """写入规则文件"""
        platform_config = self.config.get('platform_config', {}).get(format, {})
        rules_dir = platform_config.get('rules_dir', 'rules')
        file_extension = platform_config.get('file_extension', '.md')
        
        if rules_dir:
            rules_output = output_path / rules_dir
            rules_output.mkdir(parents=True, exist_ok=True)
            
            for rule in rules:
                # 使用配置的文件扩展名
                rule_file = rules_output / f"{rule['name']}{file_extension}"
                rule_file.write_text(rule['content'], encoding='utf-8')
                logger.debug(f"写入规则: {rule_file}")
    
    def _generate_entry_file(self, skills: List[Dict], rules: List[Dict], 
                            output_path: Path, format: str):
        """生成入口文件（AGENTS.md 等）"""
        platform_config = self.config.get('platform_config', {}).get(format, {})
        entry_file = platform_config.get('entry_file')
        
        if not entry_file:
            return
        
        entry_path = output_path / entry_file
        
        # 生成入口文件内容
        content = self._generate_entry_content(skills, rules, format)
        entry_path.write_text(content, encoding='utf-8')
        logger.info(f"生成入口文件: {entry_path}")
    
    def _generate_entry_content(self, skills: List[Dict], rules: List[Dict], 
                               format: str) -> str:
        """生成入口文件内容"""
        lines = [
            "# AI Agents - mldong 快速开发框架",
            "",
            "## 项目概述",
            "",
            "mldong 是一个基于 SpringBoot 的快速开发框架，内置完整的 AI 技能与规则库。",
            "",
            "## 可用技能",
            ""
        ]
        
        # 添加技能列表
        for skill in skills:
            metadata = skill.get('metadata', {})
            description = metadata.get('description', skill['name'])
            
            if format in ['cursor', 'trae']:
                lines.append(f"- [{skill['name']}]({skill['name']}/SKILL.md) - {description}")
            else:
                lines.append(f"- [{skill['name']}]({skill['name']}.md) - {description}")
        
        lines.append("")
        lines.append("## 开发规范")
        lines.append("")
        lines.append("详细规范请查看 rules 目录下的规则文件。")
        lines.append("")
        lines.append(f"## 生成时间")
        lines.append("")
        lines.append(f"- 生成时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        lines.append("")
        
        return "\n".join(lines)


def main():
    """主函数"""
    parser = argparse.ArgumentParser(description='mldong 技能规则库构建脚本')
    parser.add_argument('--target', default='all', 
                       help='构建目标: public, private, paid_boot2, paid_boot3, all')
    parser.add_argument('--format', default='all',
                       help='输出格式: qoder, cursor, trae, all')
    parser.add_argument('--version', default='all',
                       help='版本: boot2, boot3, all')
    parser.add_argument('--config', default='.qoder/skill-build-config.yml',
                       help='配置文件路径')
    
    args = parser.parse_args()
    
    try:
        builder = SkillBuilder(args.config)
        builder.build(args.target, args.format, args.version)
    except Exception as e:
        logger.error(f"构建失败: {e}", exc_info=True)
        return 1
    
    return 0


if __name__ == '__main__':
    exit(main())

#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
mldong 技能规则库构建脚本
单一真值源，多版本差异化构建
支持：Qoder, Cursor, Trae, Copilot, Windsurf 等多平台
"""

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
            return ['public', 'private', 'paid_boot2', 'paid_boot3']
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
        if target == 'private':
            skills = self._apply_module_filter(skills)
            skills = self._apply_naming_mapping(skills)
        
        if version in ['boot2', 'boot3']:
            skills = self._apply_version_config(skills, version)
            rules = self._apply_version_config_rules(rules, version)
        
        # 3. 格式转换
        if format in ['cursor', 'trae', 'copilot', 'windsurf', 'cline']:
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
    
    def _apply_naming_mapping(self, skills: List[Dict]) -> List[Dict]:
        """应用命名映射"""
        mapping = self.config.get('naming_mapping', {})
        package_mapping = mapping.get('packages', {})
        module_mapping = mapping.get('modules', {})
        
        for skill in skills:
            content = skill['content']
            
            # 替换包名
            for old, new in package_mapping.items():
                content = content.replace(old, new)
            
            # 替换模块名
            for old, new in module_mapping.items():
                content = content.replace(old, new)
            
            skill['content'] = content
            # 重新解析 body
            _, skill['body'] = self._parse_frontmatter(content)
        
        logger.info(f"已应用命名映射")
        return skills
    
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
        
        for rule in rules:
            if not keep_frontmatter:
                # 剥离 YAML Front Matter（如 trigger: always_on）
                _, body = self._parse_frontmatter(rule['content'])
                rule['content'] = body
        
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
        
        if rules_dir:
            rules_output = output_path / rules_dir
            rules_output.mkdir(parents=True, exist_ok=True)
            
            for rule in rules:
                rule_file = rules_output / f"{rule['name']}.md"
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

#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
批量为技能文件添加/更新 YAML Front Matter 元数据
"""

import os
import re
from pathlib import Path

# 技能元数据配置
SKILLS_METADATA = {
    'create-table': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz', 'dev', 'wf'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'high'
    },
    'crud': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz', 'dev', 'wf'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'high'
    },
    'excel-import-export': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'medium'
    },
    'dict-config': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz', 'dev', 'wf'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'medium'
    },
    'data-permission': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'medium'
    },
    'redis-cache': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz', 'dev', 'wf'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'medium'
    },
    'task-scheduler': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'medium'
    },
    'api-provider': {
        'version': ['boot2', 'boot3'],
        'platform': ['qoder', 'cursor', 'trae', 'copilot', 'windsurf'],
        'module': ['sys', 'biz', 'dev', 'wf'],
        'company': ['public', 'private'],
        'jdk': ['8', '17'],
        'priority': 'high'
    }
}

def add_metadata_to_skill(skill_path, metadata):
    """为技能文件添加元数据"""
    skill_file = Path(skill_path) / 'SKILL.md'
    
    if not skill_file.exists():
        print(f"⚠️  文件不存在: {skill_file}")
        return False
    
    content = skill_file.read_text(encoding='utf-8')
    
    # 检查是否已有 YAML Front Matter
    match = re.match(r'^---\n(.*?)\n---\n(.*)', content, re.DOTALL)
    
    if match:
        # 已有 Front Matter，提取现有内容
        existing_meta = match.group(1)
        body = match.group(2)
        
        # 解析现有的 name 和 description
        name_match = re.search(r'name: (.+)', existing_meta)
        desc_match = re.search(r'description: (.+)', existing_meta)
        
        if name_match and desc_match:
            name = name_match.group(1).strip()
            description = desc_match.group(1).strip()
            
            # 构建新的 Front Matter
            new_frontmatter = f"""---
name: {name}
description: {description}
version: {metadata['version']}
platform: {metadata['platform']}
module: {metadata['module']}
company: {metadata['company']}
jdk: {metadata['jdk']}
priority: {metadata['priority']}
---
"""
            
            # 写回文件
            new_content = new_frontmatter + body
            skill_file.write_text(new_content, encoding='utf-8')
            print(f"✅ 已更新: {skill_file.name}")
            return True
    else:
        print(f"⚠️  未找到 Front Matter: {skill_file}")
        return False

def main():
    """主函数"""
    skills_dir = Path('.qoder/skills')
    
    if not skills_dir.exists():
        print(f"❌ 技能目录不存在: {skills_dir}")
        return
    
    print("开始为技能文件添加元数据...\n")
    
    success_count = 0
    for skill_name, metadata in SKILLS_METADATA.items():
        skill_path = skills_dir / skill_name
        if add_metadata_to_skill(skill_path, metadata):
            success_count += 1
    
    print(f"\n✅ 完成！成功更新 {success_count}/{len(SKILLS_METADATA)} 个技能文件")

if __name__ == '__main__':
    main()

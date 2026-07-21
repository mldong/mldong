# filepath: e2e/conftest.py
"""E2E pytest 顶层 conftest

提供 fixture:
    - e2e_db: 数据库连接(每个测试 case 复用)
    - _sys_message_e2e_setup: 自动初始化/清理 sys_message 测试数据(session 级,autouse)

环境变量(读取自 .env 或 shell):
    E2E_DB_HOST / E2E_DB_PORT / E2E_DB_USER / E2E_DB_PASSWORD / E2E_DB_NAME

注意:
    - 当前阶段主要是 DB 层 e2e(直接 SQL,不走 HTTP),验证 sys_message 多端已读独立改造
    - 后续启服务跑 HTTP e2e 时,仿照 mldong-wat/e2e/conftest.py 增加 bs_client fixture
"""

from __future__ import annotations

import os
import logging
from pathlib import Path

import pytest


logger = logging.getLogger(__name__)


# --------------------------------------------------------------------------- #
# 环境变量读取
# --------------------------------------------------------------------------- #

def _env(key: str, default: str | None = None, *, required: bool = False) -> str:
    val = os.environ.get(key, default)
    if required and (val is None or val == ""):
        pytest.exit(f"环境变量 {key} 未设置,无法运行 E2E")
    return val  # type: ignore[return-value]


@pytest.fixture(scope="session")
def e2e_db_name() -> str:
    """e2e 测试库名(默认 mldong_test)"""
    return _env("E2E_DB_NAME", "mldong_test", required=True)


# --------------------------------------------------------------------------- #
# DB fixture:每个 test 自动初始化 sys_message 测试数据
# --------------------------------------------------------------------------- #

@pytest.fixture(autouse=True)
def _sys_message_e2e_setup(e2e_db_name: str) -> None:
    """每个测试 case 前自动重置 sys_message 测试数据,保证幂等

    派单: docs/framework-issues/2026-07-21-app-baseline-pre-requisites.md § 三 DEP-3
    """
    from helpers.db import exec_sql_script, fetch_all

    # 先用 fetch_all 验证 sys_message 表存在(避免空表跑 SQL 报错)
    tables = fetch_all("SHOW TABLES LIKE 'sys_message'", db=e2e_db_name)
    if not tables:
        pytest.fail(
            f"数据库 {e2e_db_name} 没有 sys_message 表。"
            f"请先手动建表(参考 doc/sql/upgrade/add_sys_message_index.sql 或 mldong-plus1.0.sql 的 sys_message 建表段)"
        )

    sql_path = Path(__file__).parent / "sql" / "sys_message_e2e_init.sql"
    if not sql_path.exists():
        pytest.fail(f"测试数据 SQL 不存在: {sql_path}")

    sql_text = sql_path.read_text(encoding="utf-8")
    try:
        exec_sql_script(sql_text, db=e2e_db_name)
        logger.info("sys_message 测试数据初始化完成")
    except Exception as e:
        pytest.fail(f"sys_message 测试数据初始化失败: {e}")

    yield  # 跑测试 case


# --------------------------------------------------------------------------- #
# 测试日志
# --------------------------------------------------------------------------- #

@pytest.fixture(autouse=True)
def _log_test_name(request: pytest.FixtureRequest) -> None:
    logger.info("▶ %s", request.node.name)
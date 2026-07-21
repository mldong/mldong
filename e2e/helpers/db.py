"""e2e 数据库工具"""
from __future__ import annotations

import os
from pathlib import Path

import pymysql


def _env(key: str, default: str | None = None, *, required: bool = False) -> str:
    val = os.environ.get(key, default)
    if required and (val is None or val == ""):
        raise RuntimeError(f"环境变量 {key} 未设置")
    return val  # type: ignore[return-value]


def get_connection(*, db: str | None = None):
    """拿一个 PyMySQL 连接

    环境变量:
        E2E_DB_HOST     默认 192.168.1.160
        E2E_DB_PORT     默认 3306
        E2E_DB_USER     默认 root
        E2E_DB_PASSWORD 默认 8Eli#gr#AUk
        E2E_DB_NAME     默认 mldong_test
    """
    return pymysql.connect(
        host=_env("E2E_DB_HOST", "192.168.1.160"),
        port=int(_env("E2E_DB_PORT", "3306")),
        user=_env("E2E_DB_USER", "root"),
        password=_env("E2E_DB_PASSWORD", "8Eli#gr#AUk"),
        database=db or _env("E2E_DB_NAME", "mldong_test"),
        charset="utf8mb4",
        autocommit=False,
    )


def exec_sql_script(sql_text: str, *, db: str | None = None) -> None:
    """执行一段 SQL 脚本(支持多语句)

    用法:exec_sql_script(Path("e2e/sql/init.sql").read_text(encoding="utf-8"))
    """
    conn = get_connection(db=db)
    try:
        with conn.cursor() as cur:
            for stmt in sql_text.split(";"):
                stmt = stmt.strip()
                if not stmt or stmt.startswith("--"):
                    continue
                cur.execute(stmt)
        conn.commit()
    finally:
        conn.close()


def fetch_all(sql: str, params: tuple | dict | None = None, *, db: str | None = None) -> list[dict]:
    """查多条,返 list[dict]"""
    conn = get_connection(db=db)
    try:
        with conn.cursor(pymysql.cursors.DictCursor) as cur:
            cur.execute(sql, params or ())
            return list(cur.fetchall())
    finally:
        conn.close()


def execute(sql: str, params: tuple | dict | None = None, *, db: str | None = None) -> int:
    """执行单条 SQL,返受影响行数"""
    conn = get_connection(db=db)
    try:
        with conn.cursor() as cur:
            n = cur.execute(sql, params or ())
        conn.commit()
        return n
    finally:
        conn.close()
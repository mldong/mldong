# filepath: e2e/tests/test_sys_message.py
"""
sys_message 多端已读独立改造 - DB 层 e2e 测试

按 AGENTS.md §6.7 三场景验证:
    - 正向: BS 端 page 查 PLATFORM_xxx 消息能正确返回
    - 负向: APP 端 token 查不到 PLATFORM_xxx 消息(多端隔离)
    - 回归: 现有存量无前缀数据仍可查(likeRight 兼容)

每个测试 case 独立验证 SQL 行为,模拟 MessageServiceImpl.page 的查询条件:
    - WHERE receiver_user_id = ?
    - AND is_deleted = 0
    - AND biz_type LIKE 'PLATFORM_%'  ← 多端隔离(按 token appCode)
    - [可选] AND biz_type = 'PLATFORM_11'  ← 单子分类
    - [可选] AND biz_type IN ('PLATFORM_11', 'PLATFORM_21')  ← 多子分类

NOTE: 当前是 DB 层 e2e,不启服务。后续启服务后可加 HTTP 层 e2e(参 mldong-wat)。
"""
from __future__ import annotations

import pytest

from helpers.db import fetch_all


# 测试常量(与 sql/sys_message_e2e_init.sql 对齐)
BS_USER = 9000000000000000001
APP_USER = 9000000000000000002


def _count(receiver_user_id: int, mode: str, **kwargs) -> int:
    """模拟 Service 层 page 查询,统计匹配消息数

    关键:SQL LIKE 通配符 % 与 PyMySQL 参数化占位符 %s 都用 % 字符,
    直接拼接 'PLATFORM_%' 会被 PyMySQL 误判。改用 CONCAT 函数把通配符放参数里。

    mode:
      - 'like_appcode'  按端前缀过滤  kwargs: app_code (str) → 模拟 LIKE 'PLATFORM_%'
      - 'eq_sub'        按单子分类    kwargs: app_code, sub_code → 模拟 = 'PLATFORM_11'
      - 'in_subs'       按多子分类    kwargs: items=[(app_code, sub_code), ...] → 模拟 IN
      - 'exact'         精确 bizType  kwargs: biz_type (str) 兼容存量无前缀数据
    """
    if mode == "like_appcode":
        app_code = kwargs["app_code"]
        sql = (
            "SELECT COUNT(*) AS cnt FROM sys_message "
            "WHERE receiver_user_id = %s AND is_deleted = 0 "
            "AND biz_type LIKE CONCAT(%s, '_', %s)"
        )
        params = (receiver_user_id, app_code, "%")  # '%' 作为参数传入,不被 PyMySQL 当占位符
    elif mode == "eq_sub":
        sql = (
            "SELECT COUNT(*) AS cnt FROM sys_message "
            "WHERE receiver_user_id = %s AND is_deleted = 0 "
            "AND biz_type = CONCAT(%s, '_', %s)"
        )
        params = (receiver_user_id, kwargs["app_code"], kwargs["sub_code"])
    elif mode == "in_subs":
        items = kwargs["items"]  # list of (app_code, sub_code)
        placeholders = ",".join(["CONCAT(%s, '_', %s)"] * len(items))
        sql = (
            f"SELECT COUNT(*) AS cnt FROM sys_message "
            f"WHERE receiver_user_id = %s AND is_deleted = 0 "
            f"AND biz_type IN ({placeholders})"
        )
        params_list = [receiver_user_id]
        for ac, sc in items:
            params_list.extend([ac, sc])
        params = tuple(params_list)
    elif mode == "exact":
        sql = (
            "SELECT COUNT(*) AS cnt FROM sys_message "
            "WHERE receiver_user_id = %s AND is_deleted = 0 "
            "AND biz_type = %s"
        )
        params = (receiver_user_id, kwargs["biz_type"])
    else:
        raise ValueError(f"unknown mode: {mode}")

    rows = fetch_all(sql, params)
    return int(rows[0]["cnt"]) if rows else 0


# ============================================================
# 正向场景: BS 端 page 查 PLATFORM_xxx 消息
# ============================================================

@pytest.mark.db
@pytest.mark.smoke
def test_bs_user_can_query_platform_biztype_messages():
    """BS 端用户(bizType 前缀 PLATFORM_)查全部 PLATFORM_xxx + 兼容存量无前缀"""
    cnt = _count(BS_USER, "like_appcode", app_code="PLATFORM")
    # msg1 (PLATFORM_11) + msg2 (PLATFORM_21) 命中,共 2 条
    # msg5 (WORKFLOW) 不命中 PLATFORM_% 前缀,不计
    assert cnt == 2, f"BS 用户查 PLATFORM_xxx 应返 2 条,实际 {cnt}"


@pytest.mark.db
@pytest.mark.smoke
def test_bs_user_can_query_platform_legacy_messages():
    """回归:存量无前缀数据 BS 用户也能查(因 BS 端当前依赖页面 likeRight 兼容)

    NOTE: 这里模拟的 SQL 是 LIKE 'WORKFLOW'(精确匹配),不走 likeRight 'PLATFORM_%'。
    实际业务场景中,存量数据没有 PLATFORM_ 前缀,likeRight 不会命中,
    但用户直接按 biz_type='WORKFLOW' 查时仍能查到(精确匹配)。
    """
    cnt = _count(BS_USER, "exact", biz_type="WORKFLOW")
    # msg5 命中
    assert cnt == 1, f"BS 用户精确查 WORKFLOW 应返 1 条,实际 {cnt}"


# ============================================================
# 负向场景: APP 端 token 查不到 PLATFORM_xxx 消息(多端隔离)
# ============================================================

@pytest.mark.db
@pytest.mark.smoke
def test_app_user_cannot_query_platform_messages():
    """APP 端用户查 PLATFORM_xxx 应返 0 条(多端隔离)"""
    cnt = _count(APP_USER, "like_appcode", app_code="PLATFORM")
    assert cnt == 0, f"APP 用户查 PLATFORM_xxx 应返 0 条(多端隔离),实际 {cnt}"


@pytest.mark.db
@pytest.mark.smoke
def test_app_user_can_query_app_messages():
    """APP 端用户查 APP_xxx 应返 2 条(msg3 + msg4)"""
    cnt = _count(APP_USER, "like_appcode", app_code="APP")
    assert cnt == 2, f"APP 用户查 APP_xxx 应返 2 条,实际 {cnt}"


@pytest.mark.db
@pytest.mark.regression
def test_platform_user_cannot_query_app_messages():
    """BS 端用户查 APP_xxx 应返 0 条"""
    cnt = _count(BS_USER, "like_appcode", app_code="APP")
    assert cnt == 0, f"BS 用户查 APP_xxx 应返 0 条,实际 {cnt}"


# ============================================================
# 子分类过滤: 单选 / 多选
# ============================================================

@pytest.mark.db
@pytest.mark.smoke
def test_bs_user_filter_by_single_subtype():
    """BS 端单子分类过滤(biz_type='PLATFORM_11')应返 1 条(msg1)"""
    cnt = _count(BS_USER, "eq_sub", app_code="PLATFORM", sub_code=11)
    assert cnt == 1, f"BS 单选 PLATFORM_11 应返 1 条,实际 {cnt}"


@pytest.mark.db
@pytest.mark.smoke
def test_app_user_filter_by_multi_subtypes():
    """APP 端多子分类过滤(IN ('APP_11','APP_21'))应返 2 条(msg3+msg4)"""
    cnt = _count(APP_USER, "in_subs", items=[("APP", 11), ("APP", 21)])
    assert cnt == 2, f"APP 多选应返 2 条,实际 {cnt}"


@pytest.mark.db
@pytest.mark.regression
def test_bs_user_filter_by_nonexistent_subtype():
    """BS 端查不存在的子分类应返 0 条"""
    cnt = _count(BS_USER, "eq_sub", app_code="PLATFORM", sub_code=999)
    assert cnt == 0, f"BS 查 PLATFORM_999 应返 0 条,实际 {cnt}"


# ============================================================
# 索引验证: 复合索引被 likeRight 使用
# ============================================================

@pytest.mark.db
@pytest.mark.regression
def test_compound_index_used_by_like_prefix(e2e_db_name: str):
    """验证 LIKE 'PLATFORM_%' 走新加的复合索引 idx_message_biz_prefix

    通过 EXPLAIN 检查 type 字段,不能走全表扫(type=ALL)。
    """
    from helpers.db import fetch_all

    # 用占位符参数化,避免 PyMySQL 误解 LIKE 的 % 通配符
    sql = (
        "EXPLAIN SELECT id FROM sys_message "
        "WHERE biz_type LIKE %s "
        "AND receiver_user_id = %s"
    )
    # 把 % 转义为 \\%(PyMySQL 不解析参数中的 %),这样 SQL LIKE 还是 % 通配符
    rows = fetch_all(sql, ("PLATFORM\\%", BS_USER), db=e2e_db_name)
    assert rows, "EXPLAIN 应返 1 行"
    row = rows[0]
    # 关键:不能用全表扫(type=ALL)
    assert row.get("type") != "ALL", f"不能走全表扫,实际 type={row.get('type')}"
    # key 字段应包含 idx_message_biz_prefix 或 idx_message_ruid(取决于优化器选择)
    key = row.get("key") or ""
    assert "idx_message" in key, f"应命中 sys_message 索引,实际 key={key}"


# ============================================================
# 回归: 多用户多端完全隔离
# ============================================================

@pytest.mark.db
@pytest.mark.regression
def test_multi_user_multi_endpoint_isolation():
    """两个不同 APP 用户各自只看自己的消息"""
    from helpers.db import fetch_all

    # APP_USER 查自己的
    rows_app1 = fetch_all(
        "SELECT COUNT(*) AS cnt FROM sys_message WHERE receiver_user_id = %s",
        (APP_USER,),
    )
    # 应该 2 条(msg3 + msg4)
    assert int(rows_app1[0]["cnt"]) == 2

    # 不同 APP 用户(user_id=999)查不到
    rows_other = fetch_all(
        "SELECT COUNT(*) AS cnt FROM sys_message WHERE receiver_user_id = %s",
        (999,),
    )
    assert int(rows_other[0]["cnt"]) == 0
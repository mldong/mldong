package com.mldong.context.constant;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;

/**
 * 系统参数配置上下文
 * @author mldong
 * @date 2023/9/21
 */
public class ConstantContext {
    /**
     * 所有的常量，可以增删改查
     */
    private static final Dict CONSTANTS_HOLDER = Dict.create();

    /**
     * 添加系统常量
     * @param code
     * @param value
     */
    public static void putConstant(String code, Object value) {
        if (ObjectUtil.hasEmpty(code)) {
            return;
        }
        // 空值＝撤掉常量。旧写法把空值当"没传"直接 return，于是把参数的值改成空串后，
        // 库里已清空、内存快照仍是旧值（白名单/开关撤不掉，只能重启）；置空与删除应同义，
        // 且 /sys/config 的 save/update 与每分钟的配置刷新任务都走这个口，置空后能即时回落默认。
        if (ObjectUtil.hasEmpty(value)) {
            CONSTANTS_HOLDER.remove(code);
            return;
        }
        CONSTANTS_HOLDER.put(code, value);
    }

    /**
     * 删除常量，系统常量无法删除，在sysConfig已判断
     * @param code
     */
    public static void deleteConstant(String code) {
        if (ObjectUtil.hasEmpty(code)) {
            return;
        }
        CONSTANTS_HOLDER.remove(code);
    }

    /**
     * 获取系统常量本身
     * @return
     */
    public static Dict me() {
        return CONSTANTS_HOLDER;
    }
}

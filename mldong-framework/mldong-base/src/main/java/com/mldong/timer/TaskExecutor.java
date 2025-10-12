package com.mldong.timer;

import cn.hutool.core.lang.Dict;

/**
 * 任务执行接口
 */
public interface TaskExecutor {
    boolean execute(Long bizId, Dict ext);
}

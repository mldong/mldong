package com.mldong.base;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

public interface ICheckUniqueCustomQuery<T>{
    QueryWrapper<T> query(QueryWrapper<T> queryWrapper);
}
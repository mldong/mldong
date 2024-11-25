package com.mldong.modules.sys.service;


import com.mldong.modules.sys.vo.MachineVO;

/**
 *
 * 系统属性监控service接口
 * @author mldong
 * @date 2022-01-07
 */
public interface MachineService {

    /**
     * 系统属性监控
     *
     * @return 系统属性结果集
     */
    MachineVO info();
}

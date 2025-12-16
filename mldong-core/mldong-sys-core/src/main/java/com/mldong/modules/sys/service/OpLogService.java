package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.OpLogPageParam;
import com.mldong.modules.sys.dto.OpLogParam;
import com.mldong.modules.sys.vo.OpLogVO;
import com.mldong.modules.sys.entity.OpLog;
import com.baomidou.mybatisplus.extension.service.IService;
/**
 * <p>
 * 系统操作日志表 服务类
 * </p>
 *
 * @author mldong
 * @since 2025-12-16
 */
public interface OpLogService extends IService<OpLog> {
    /**
    * 添加系统操作日志表
    * @param param
    * @return
    */
    boolean save(OpLogParam param);

    /**
    * 更新系统操作日志表
    * @param param
    * @return
    */
    boolean update(OpLogParam param);

    /**
    * 自定义分页查询系统操作日志表
    * @param param
    * @return
    */
    CommonPage<OpLogVO> page(OpLogPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    OpLogVO findById(Long id);
}

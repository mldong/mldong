package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.SmsLogPageParam;
import com.mldong.modules.sys.dto.SmsLogParam;
import com.mldong.modules.sys.vo.SmsLogVO;
import com.mldong.modules.sys.entity.SmsLog;
import com.baomidou.mybatisplus.extension.service.IService;
/**
 * <p>
 * 短信发送日志 服务类
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
public interface SmsLogService extends IService<SmsLog> {
    /**
    * 添加短信发送日志
    * @param param
    * @return
    */
    boolean save(SmsLogParam param);

    /**
    * 更新短信发送日志
    * @param param
    * @return
    */
    boolean update(SmsLogParam param);

    /**
    * 自定义分页查询短信发送日志
    * @param param
    * @return
    */
    CommonPage<SmsLogVO> page(SmsLogPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    SmsLogVO findById(Long id);

    /**
     * 记录待发送日志
     */
    Long recordPending(Long taskId, String phone, Integer bizType, String provider, String content, String clientIp);

    /**
     * 回填 taskId（与 recordPending 同事务,失败回滚）
     */
    boolean updateTaskId(Long logId, Long taskId);

    /**
     * 标记发送成功
     */
    boolean recordSuccess(Long id, String provider, String content, Integer costMs);

    /**
     * 标记发送失败
     */
    boolean recordFailed(Long id, String errorMsg, String provider, String content, Integer costMs);
}

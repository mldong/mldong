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
 * @since 2026-07-22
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
     * 记录待发送日志(SmsServiceImpl 在限流通过/验证码生成后调用)
     */
    Long recordPending(Long taskId, String phone, Integer bizType, String provider, String content, String clientIp);

    /**
     * 回填 task_id(SmsServiceImpl 在 addTaskToQueue 之后调用)
     */
    boolean updateTaskId(Long logId, Long taskId);

    /**
     * 标记发送成功(SmsTaskExecutor 在 sender.send() 返回成功后调用)
     */
    boolean recordSuccess(Long id, String provider, String content, Integer costMs);

    /**
     * 标记发送失败(SmsTaskExecutor 在 sender.send() 抛异常时调用)
     */
    boolean recordFailed(Long id, String errorMsg, String provider, String content, Integer costMs);
}
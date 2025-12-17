package com.mldong.modules.sys.tasks;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.HexUtil;
import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.log.LogParam;
import com.mldong.log.impl.DefaultLogStore;
import com.mldong.modules.sys.entity.OpLog;
import com.mldong.modules.sys.service.OpLogService;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;

/**
 * @author mldong
 * @date 2025/12/17
 */
@Component
@RequiredArgsConstructor
public class WriteLogToDbTaskRunner implements TimerTaskRunner {
    private final DefaultLogStore logStore;
    private final OpLogService opLogService;
    @Override
    public void action() {
        BlockingQueue<LogParam> logQueue = logStore.getLogQueue();
        int batchSize = 500; // 批量处理大小

        // 持续处理直到队列为空或处理完所有数据
        while (!logQueue.isEmpty()) {
            List<OpLog> batchLogs = new ArrayList<>(batchSize);
            int currentBatchSize = Math.min(logQueue.size(), batchSize);

            // 从队列中取出当前批次的日志数据
            for (int i = 0; i < currentBatchSize; i++) {
                LogParam logParam = logQueue.poll();
                if (logParam != null) {
                    OpLog log = convertToOpLog(logParam);
                    // 生成签名
                    log.setSignValue(generateSignature(log));
                    batchLogs.add(log);
                }
            }

            // 批量保存到数据库
            if (!batchLogs.isEmpty()) {
                opLogService.saveBatch(batchLogs);
            }

            // 如果当前批次小于设定的批次大小，说明已经处理完所有数据，跳出循环
            if (currentBatchSize < batchSize) {
                break;
            }
        }
    }


    /**
     * 将 LogParam 转换为 OpLog
     * @param logParam 日志参数
     * @return OpLog 对象
     */
    private OpLog convertToOpLog(LogParam logParam) {
        OpLog log = new OpLog();
        log.setName(logParam.getName());
        log.setOpType(Convert.toByte(logParam.getOpType().getCode()));
        log.setSuccess(logParam.getSuccess());
        log.setMessage(logParam.getMessage());
        log.setIp(logParam.getIp());
        log.setLocation("");
        log.setBrowser(logParam.getBrowser());
        log.setOs(logParam.getOs());
        log.setUrl(logParam.getUrl());
        log.setClassName(logParam.getClassName());
        log.setMethodName(logParam.getMethodName());
        log.setReqMethod(logParam.getRequestMethod());
        log.setParam(logParam.getParams());
        log.setResult(logParam.getResData());
        log.setOpTime(logParam.getStartTime());
        log.setAccount(logParam.getUserName());
        log.setPlayUserAccount(logParam.getPlayUserAccount());
        log.setRequestNo(logParam.getRequestNo());
        log.setSignValue(""); // 签名将在保存前生成
        return log;
    }



    @Override
    public String getCron() {
        // 每3秒执行一次
        return "0/3 * * * * ?";
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "日志持久化";
    }


    /**
     * 为日志数据生成签名
     * @param opLog 日志数据Map
     * @return 签名字符串
     */
    private String generateSignature(OpLog opLog) {
        Map<String, Object> logData = BeanUtil.beanToMap(opLog);
        // 复制数据并移除id字段
        Map<String, Object> dataToSign = new HashMap<>();
        for (Map.Entry<String, Object> entry : logData.entrySet()) {
            if (!"id".equals(entry.getKey())) {
                dataToSign.put(entry.getKey(), entry.getValue());
            }
        }

        // 按键排序以确保一致性
        List<Map.Entry<String, Object>> sortedEntries = new ArrayList<>(dataToSign.entrySet());
        sortedEntries.sort(Map.Entry.comparingByKey());

        // 创建待签名字符串
        StringBuilder signStringBuilder = new StringBuilder();
        for (int i = 0; i < sortedEntries.size(); i++) {
            if (i > 0) {
                signStringBuilder.append("&");
            }
            Map.Entry<String, Object> entry = sortedEntries.get(i);
            signStringBuilder.append(entry.getKey()).append("=").append(entry.getValue());
        }

        String signString = signStringBuilder.toString();

        // 获取密钥
        String secretKey = ConstantContextHolder.getSysConfigWithDefault("OP_LOG_SECRET_KEY", String.class, "123456");

        // 生成HMAC-SHA256签名
        HMac hMac = new HMac(HmacAlgorithm.HmacSHA256, secretKey.getBytes());
        byte[] hashBytes = hMac.digest(signString);

        // 转换为十六进制字符串
        return HexUtil.encodeHexStr(hashBytes);
    }

}

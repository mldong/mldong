package com.mldong.log;

import lombok.Data;

import java.util.Date;

@Data
public class LogParam {
    private String name; // 日志名称
    private Long userId;//	当前用户ID
    private String userName	;//	当前用户名
    private String requestMethod; // 请求方式
    private String requestNo	;//	当前请求编号
    private String ip	;//客户端ip
    private String browser;//	客户端浏览器信息
    private String os; //	客户端操作系统信息
    private String url ;//	请求地址;//
    private Date startTime	;//	请求开始时间
    private String params	;//	请求参数
    private String resData	;//	响应数据
    private Date endTime	;//	结束时间
    private Long time	;//	请求响应时间
    private String playUserAccount; // 扮演用户账号
    private OpLogTypeEnum opType; // 操作类型
    private String success; // 操作结果Y成功,N失败
    private String message;
    private String className;// 类名
    private String methodName;
}
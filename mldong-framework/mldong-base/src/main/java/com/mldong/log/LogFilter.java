package com.mldong.log;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.auth.LoginUser;
import com.mldong.consts.CommonConstant;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.properties.GlobalProperties;
import com.mldong.util.HttpServletUtil;
import com.mldong.web.LoginUserHolder;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.dromara.hutool.http.server.servlet.ServletUtil;
import org.dromara.hutool.http.useragent.UserAgent;
import org.dromara.hutool.http.useragent.UserAgentUtil;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;
import org.springframework.util.AntPathMatcher;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public class LogFilter implements Filter {
    private static final AntPathMatcher antPathMatcher = new AntPathMatcher();
    private final List<String> whiteList = new ArrayList<>();
    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        Filter.super.init(filterConfig);
        GlobalProperties environment = SpringUtil.getBean(GlobalProperties.class);
        // 获取白名单列表
        if (environment.getLog()!=null && environment.getLog().getWhiteList()!=null) {
            whiteList.addAll(environment.getLog().getWhiteList());
        }
        // 或者获取逗号分隔的字符串
        String whiteStr = ConstantContextHolder.getSysConfigWithDefault("OP_LOG_WHITE_LIST",String.class,"");
        if (StrUtil.isNotEmpty(whiteStr)) {
            String[] strArray = whiteStr.split(",");
            whiteList.addAll(Arrays.stream(strArray).map(String::trim).collect(Collectors.toList()));
        }
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        String uri = request.getRequestURI();
        String requestMethod = request.getMethod();
        String body = "";
        LogParam logParam = new LogParam();
        logParam.setSuccess("Y");
        logParam.setMessage("成功");
        try{
            if(CollectionUtil.isNotEmpty(whiteList) && whiteList.stream().anyMatch(s -> antPathMatcher.match(s,uri))) {
                filterChain.doFilter(servletRequest, servletResponse); // 不记录日志
            } else {
                log.debug("log-doFilter");
                // 基础信息
                logParam.setStartTime(new Date());
                logParam.setUrl(uri);
                logParam.setRequestMethod(requestMethod);
                // User-Agent 信息
                String ip = ServletUtil.getClientIP(HttpServletUtil.getRequest());
                logParam.setIp(ip);
                String userAgentStr = HttpServletUtil.getRequest().getHeader(CommonConstant.USER_AGENT);
                UserAgent userAgent = UserAgentUtil.parse(userAgentStr);
                if(userAgent!=null) {
                    logParam.setBrowser(userAgent.getBrowser().getName());
                    logParam.setOs(userAgent.getOs().getName());
                }
                logParam.setRequestNo(StrUtil.uuid());
                // 登录用户信息
                LoginUser loginUser = LoginUserHolder.me();
                if(loginUser!=null){
                    logParam.setUserId(loginUser.getId());
                    logParam.setUserName(loginUser.getUserName());
                    if(ObjectUtil.isNotEmpty(loginUser.getExt())){
                        logParam.setPlayUserAccount(loginUser.getExt().getStr(CommonConstant.USER_EXT_PLAYER_ACCOUNT));
                    }
                } else {
                    if("/sys/login".equalsIgnoreCase(uri)){
                        if(JSONUtil.isTypeJSON( body)){
                            JSONObject bodyObj = JSONUtil.parseObj(body);
                            logParam.setUserName(bodyObj.getStr("userName",bodyObj.getStr("mobilePhone")));
                        }
                    }
                }
                // 设置路由信息
                // 设置操作类型
                logParam.setOpType(getOpLogType(uri));
                if(StrUtil.isEmpty(logParam.getUserName())){
                    logParam.setUserName("unknown");
                }
                if(StrUtil.isEmpty(body)){
                    body = buildQueryStringFromParameterMap( request);
                }
                logParam.setParams(body);
                LogRequestWrapper logRequestWrapper = new LogRequestWrapper(request);
                body = logRequestWrapper.getBody();
                logParam.setParams(body);
                // 在响应头中添加 requestNo
                response.setHeader("request-no", logParam.getRequestNo());
                LogHolder.set(logParam);
                filterChain.doFilter(logRequestWrapper, servletResponse);
                logParam.setEndTime(new Date());
                logParam.setTime(logParam.getEndTime().getTime()-logParam.getStartTime().getTime());
                if(StrUtil.isNotEmpty(logParam.getParams()) && JSONUtil.isTypeJSON(logParam.getParams())){
                    // 对指定key进行脱敏处理
                    String desensitizedParams = desensitizeJsonParams(logParam.getParams());
                    logParam.setParams(desensitizedParams);
                }
            }
        } catch (Exception e){
            logParam.setSuccess("N");
            logParam.setMessage(e.getMessage());
            ServiceException.throwBiz(99999999,e.getMessage());
        } finally {
            // 写入日志
            LogHolder.writeLog();
            LogHolder.remove();
        }



    }
    /**
     * 获取参数
     * @param request
     * @return
     */
    private String buildQueryStringFromParameterMap(HttpServletRequest request) {
        Map<String, String[]> parameterMap = request.getParameterMap();
        if (parameterMap.isEmpty()) {
            return "";
        }

        StringBuilder queryString = new StringBuilder();
        for (Map.Entry<String, String[]> entry : parameterMap.entrySet()) {
            String key = entry.getKey();
            String[] values = entry.getValue();

            if (values != null) {
                for (String value : values) {
                    if (queryString.length() > 0) {
                        queryString.append("&");
                    }
                    queryString.append(key).append("=").append(value);
                }
            }
        }

        return queryString.toString();
    }

    /**
     * 获取操作类型
     * @param uri
     * @return
     */
    private OpLogTypeEnum getOpLogType(String uri) {
        // 使用通配符规则
        for (OpLogTypeEnum value : OpLogTypeEnum.values()) {
            String configKey = "OP_LOG_URI_PATTERN_" + value.getCode();
            String configUris = ConstantContextHolder.getSysConfig(configKey, String.class, false);
            if(StrUtil.isNotEmpty(configUris)){
                String [] configUriArr = configUris.split(",");
                if(Arrays.stream(configUriArr).anyMatch(item->antPathMatcher.match(item, uri))){
                    return value;
                };
            }
        }
        // 登录操作
        if (StrUtil.containsAnyIgnoreCase(uri, "login", "register", "signup")) {
            return OpLogTypeEnum.LOGIN;
        }
        // 查询操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "list", "query", "get", "find","page","tree","detail")) {
            return OpLogTypeEnum.QUERY;
        }
        // 新增操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "add", "save", "create")) {
            return OpLogTypeEnum.ADD;
        }
        // 更新操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "edit", "update", "modify")) {
            return OpLogTypeEnum.UPDATE;
        }
        // 删除操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "delete", "remove", "del")) {
            return OpLogTypeEnum.DELETE;
        }
        // 登出操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "logout")) {
            return OpLogTypeEnum.LOGOUT;
        }
        // 上传操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "upload")) {
            return OpLogTypeEnum.UPLOAD;
        }
        // 下载操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "download")) {
            return OpLogTypeEnum.DOWNLOAD;
        }
        // 导出操作
        else if (StrUtil.containsAnyIgnoreCase(uri, "export")) {
            return OpLogTypeEnum.EXPORT;
        }

        // 默认操作类型
        return OpLogTypeEnum.OTHER;
    }

    @Override
    public void destroy() {
        Filter.super.destroy();
        this.whiteList.clear();
    }
    /**
     * 对JSON参数中的敏感字段进行脱敏处理
     * @param jsonParams 原始JSON参数字符串
     * @return 脱敏后的JSON参数字符串
     */
    private String desensitizeJsonParams(String jsonParams) {
        try {
            JSONObject jsonObject = JSONUtil.parseObj(jsonParams);
            // 获取需要脱敏的字段配置
            String sensitiveFields = ConstantContextHolder.getSysConfigWithDefault("OP_LOG_SENSITIVE_FIELDS", String.class, "password,mobilePhone,idCard,cardNo,phone,mobile");
            Set<String> sensitiveFieldSet = Arrays.stream(sensitiveFields.split(","))
                    .map(String::trim)
                    .collect(Collectors.toSet());

            // 递归处理JSON对象中的敏感字段
            desensitizeJsonObject(jsonObject, sensitiveFieldSet);

            return jsonObject.toString();
        } catch (Exception e) {
            log.warn("Failed to desensitize JSON params", e);
            return jsonParams; // 出错时返回原始参数
        }
    }

    /**
     * 递归处理JSON对象中的敏感字段（适配新版Hutool）
     * @param jsonObject JSON对象
     * @param sensitiveFields 敏感字段集合
     */
    private void desensitizeJsonObject(org.dromara.hutool.json.JSONObject jsonObject, Set<String> sensitiveFields) {
        // 使用新版Hutool的遍历方式
        for (String key : jsonObject.keySet()) {
            Object value = jsonObject.getObj(key);

            if (sensitiveFields.contains(key.toLowerCase())) {
                if (value instanceof String) {
                    jsonObject.putAllValue(Dict.of().set(key,desensitizeStringValue((String) value)));
                }
            } else if (value instanceof org.dromara.hutool.json.JSONObject) {
                desensitizeJsonObject((org.dromara.hutool.json.JSONObject) value, sensitiveFields);
            } else if (value instanceof org.dromara.hutool.json.JSONArray) {
                org.dromara.hutool.json.JSONArray jsonArray = (org.dromara.hutool.json.JSONArray) value;
                for (int i = 0; i < jsonArray.size(); i++) {
                    Object item = jsonArray.getObj(i);
                    if (item instanceof org.dromara.hutool.json.JSONObject) {
                        desensitizeJsonObject((org.dromara.hutool.json.JSONObject) item, sensitiveFields);
                    }
                }
            }
        }
    }


    /**
     * 对字符串值进行脱敏处理
     * @param value 原始值
     * @return 脱敏后的值
     */
    private String desensitizeStringValue(String value) {
        if (StrUtil.isEmpty(value)) {
            return value;
        }

        return StrUtil.hide(value, 1, value.length() - 1);
    }

}

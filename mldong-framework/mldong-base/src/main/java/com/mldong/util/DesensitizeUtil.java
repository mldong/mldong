package com.mldong.util;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.PhoneUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.base.LabelValueVO;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.web.LoginUserHolder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 数据脱敏工具类
 */
public class DesensitizeUtil {

    private DesensitizeUtil() {}

    /**
     * 对 LabelValueVO 列表进行脱敏处理
     *
     * @param voList 结果列表
     * @param desensitizeFields 需要脱敏的字段列表（驼峰命名）
     */
    public static void desensitizeLabelValueList(List<LabelValueVO> voList, List<String> desensitizeFields) {
        if (voList == null || voList.isEmpty() || desensitizeFields == null || desensitizeFields.isEmpty()) {
            return;
        }

        voList.forEach(vo -> {
            // 对 label 脱敏
            if (desensitizeFields.contains("label")) {
                vo.setLabel(desensitizeMobilePhone(vo.getLabel()));
            }

            // 对 value 脱敏
            if (desensitizeFields.contains("value")) {
                vo.setValue(desensitizeMobilePhone(Convert.toStr(vo.getValue())));
            }

            // 对扩展字段脱敏
            if (vo.getExt() != null && !vo.getExt().isEmpty()) {
                desensitizeFields.forEach(field -> {
                    if (!"label".equals(field) && !"value".equals(field) && vo.getExt().containsKey(field)) {
                        String value = Convert.toStr(vo.getExt().get(field));
                        if (StrUtil.isNotEmpty(value)) {
                            vo.getExt().put(field, desensitizeByType(field, value));
                        }
                    }
                });
            }
        });
    }

    /**
     * 根据字段类型进行脱敏
     */
    private static String desensitizeByType(String fieldName, String value) {
        if (StrUtil.isEmpty(value)) {
            return value;
        }

        String lowerFieldName = fieldName.toLowerCase();

        // 手机号
        if (lowerFieldName.contains("mobile") || lowerFieldName.contains("phone") || lowerFieldName.contains("tel")) {
            return desensitizeMobilePhone(value);
        }

        // 身份证号
        if (lowerFieldName.contains("idcard") || lowerFieldName.contains("id_number") || lowerFieldName.contains("id_card")) {
            return desensitizeIdCard(value);
        }

        // 邮箱
        if (lowerFieldName.contains("email") || lowerFieldName.contains("mail")) {
            return desensitizeEmail(value);
        }

        // 银行卡号
        if (lowerFieldName.contains("bank") || lowerFieldName.contains("account")) {
            return desensitizeBankCard(value);
        }

        // 地址
        if (lowerFieldName.contains("address") || lowerFieldName.contains("addr")) {
            return desensitizeAddress(value);
        }

        // 默认脱敏
        return desensitizeDefault(value);
    }

    /**
     * 手机号脱敏：138****1234
     */
    public static String desensitizeMobilePhone(String phone) {
        if (StrUtil.isEmpty(phone)) {
            return phone;
        }
        try {
            return PhoneUtil.hideBetween(phone).toString();
        } catch (Exception e) {
            // 如果格式不正确，使用通用脱敏
            if (phone.length() >= 7) {
                return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
            }
            return "****";
        }
    }

    /**
     * 身份证号脱敏：110101********1234
     */
    public static String desensitizeIdCard(String idCard) {
        if (StrUtil.isEmpty(idCard)) {
            return idCard;
        }
        if (idCard.length() >= 10) {
            return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
        }
        return "***********";
    }

    /**
     * 邮箱脱敏：zh***@example.com
     */
    public static String desensitizeEmail(String email) {
        if (StrUtil.isEmpty(email)) {
            return email;
        }
        int atIndex = email.indexOf("@");
        if (atIndex > 2) {
            return email.substring(0, 2) + "***" + email.substring(atIndex);
        }
        return "***" + email;
    }

    /**
     * 银行卡号脱敏：6222************3456
     */
    public static String desensitizeBankCard(String bankCard) {
        if (StrUtil.isEmpty(bankCard)) {
            return bankCard;
        }
        if (bankCard.length() >= 8) {
            return bankCard.substring(0, 4) + "********" + bankCard.substring(bankCard.length() - 4);
        }
        return "********";
    }

    /**
     * 地址脱敏：北京市朝阳区***
     */
    public static String desensitizeAddress(String address) {
        if (StrUtil.isEmpty(address)) {
            return address;
        }
        if (address.length() > 10) {
            return address.substring(0, 10) + "***";
        }
        return address;
    }


    /**
     * 默认脱敏：前2后2
     */
    public static String desensitizeDefault(String value) {
        if (StrUtil.isEmpty(value)) {
            return value;
        }
        if (value.length() >= 4) {
            return value.substring(0, 2) + "***" + value.substring(value.length() - 2);
        }
        return "***";
    }


    /**
     * 应用脱敏处理
     */
    public static void applyDesensitization(List<LabelValueVO> voList, String tableName,
                                            String labelKey, String valueKey, String extFieldNames) {
        if (voList == null || voList.isEmpty()) {
            return;
        }
        if(LoginUserHolder.me().isSuperAdmin() || StpUtil.hasRole("SENSITIVE_DATA")) {
            // 超级管理员或拥有敏感数据权限的用户不需要进行脱敏处理
            return ;
        }

        // 从系统配置中读取脱敏字段（格式：mobile_phone,id_card,email）
        String configKey = "DESENSITIZE_FIELDS_" + tableName.toUpperCase();
        String configValue = ConstantContextHolder.getSysConfig(configKey, String.class, false);

        if (StrUtil.isEmpty(configValue)) {
            configKey = "DESENSITIZE_FIELDS_" + "SYS_"+tableName.toUpperCase();
            configValue = ConstantContextHolder.getSysConfig(configKey, String.class, false);
            if(StrUtil.isEmpty(configValue)){
                return;
            }
        }

        // 解析配置，转换为驼峰命名
        List<String> desensitizeFields = Arrays.stream(configValue.split(","))
                .map(String::trim)
                .filter(StrUtil::isNotEmpty)
                .map(StrUtil::toCamelCase)
                .collect(Collectors.toList());
        if (desensitizeFields.isEmpty()) {
            return;
        }

        // 如果 labelKey 或 valueKey 在脱敏字段列表中，也需要处理
        List<String> allFields = new ArrayList<>(desensitizeFields);
        if (desensitizeFields.contains(labelKey) && !allFields.contains("label")) {
            allFields.add("label");
        }
        if (desensitizeFields.contains(valueKey) &&!allFields.contains("value")) {
            allFields.add("value");
        }

        // 添加扩展字段
        if (StrUtil.isNotEmpty(extFieldNames)) {
            Arrays.stream(extFieldNames.split(","))
                    .map(String::trim)
                    .filter(StrUtil::isNotEmpty)
                    .forEach(field -> {
                        String camelField = StrUtil.toCamelCase(field);
                        if (desensitizeFields.contains(camelField) && !allFields.contains(camelField)) {
                            allFields.add(camelField);
                        }
                    });
        }
        // 执行脱敏
        DesensitizeUtil.desensitizeLabelValueList(voList, allFields);
    }
}

package com.mldong.modules.sys.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 *
 * 系统属性结果集
 * @author mldong
 * @date 2022-01-07
 */
@Data
public class MachineVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 系统信息
     */
    private OsInfoVO sysOsInfo;

    /**
     * Java信息
     */
    private JavaInfoVO sysJavaInfo;

    /**
     * JVM内存信息
     */
    private JvmMemInfoVO sysJvmMemInfo;

    /**
     * 系统信息内部类
     *
     * @author mldong
     * @date 2022-01-07
     */
    @NoArgsConstructor
    @Data
    public static class OsInfoVO {

        /**
         * 系统名称
         */
        private String osName;

        /**
         * 系统架构
         */
        private String osArch;

        /**
         * 系统版本
         */
        private String osVersion;

        /**
         * 主机名称
         */
        private String osHostName;

        /**
         * 主机ip地址
         */
        private String osHostAddress;

    }

    /**
     * JVM信息内部类
     *
     * @author mldong
     * @date 2022-01-07
     */
    @NoArgsConstructor
    @Data
    public static class JavaInfoVO {

        /**
         * 虚拟机名称
         */
        private String jvmName;

        /**
         * 虚拟机版本
         */
        private String jvmVersion;

        /**
         * 虚拟机供应商
         */
        private String jvmVendor;

        /**
         * java名称
         */
        private String javaName;

        /**
         * java版本
         */
        private String javaVersion;

    }

    /**
     * JVM内存信息
     *
     * @author mldong
     * @date 2022-01-07
     */
    @NoArgsConstructor
    @Data
    public static class JvmMemInfoVO {

        /**
         * 最大内存
         */
        private String jvmMaxMemory;

        /**
         * 可用内存
         */
        private String jvmUsableMemory;

        /**
         * 总内存
         */
        private String jvmTotalMemory;

        /**
         * 已使用内存
         */
        private String jvmUsedMemory;

        /**
         * 空余内存
         */
        private String jvmFreeMemory;

        /**
         * 使用率
         */
        private String jvmMemoryUsedRate;
    }
}

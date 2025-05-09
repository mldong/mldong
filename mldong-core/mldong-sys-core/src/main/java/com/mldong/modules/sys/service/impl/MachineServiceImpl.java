package com.mldong.modules.sys.service.impl;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import com.mldong.modules.sys.service.MachineService;
import com.mldong.modules.sys.vo.MachineVO;
import org.dromara.hutool.extra.management.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
/**
 *
 * 系统属性监控service接口实现类
 * @author mldong
 * @date 2022-01-07
 */
@Service
public class MachineServiceImpl implements MachineService {

    @Override
    public MachineVO info() {

        JvmInfo jvmInfo = ManagementUtil.getJvmInfo();
        JavaRuntimeInfo javaRuntimeInfo = ManagementUtil.getJavaRuntimeInfo();
        OsInfo osInfo = ManagementUtil.getOsInfo();
        HostInfo hostInfo = ManagementUtil.getHostInfo();
        RuntimeInfo runtimeInfo = ManagementUtil.getRuntimeInfo();
        //系统属性结果集
        MachineVO sysMachineResult = new MachineVO();

        //系统信息
        MachineVO.OsInfoVO sysOsInfo = new MachineVO.OsInfoVO();
        sysOsInfo.setOsName(osInfo.getName());
        sysOsInfo.setOsArch(osInfo.getArch());
        sysOsInfo.setOsVersion(osInfo.getVersion());
        sysOsInfo.setOsHostName(hostInfo.getName());
        sysOsInfo.setOsHostAddress(hostInfo.getAddress());
        sysMachineResult.setSysOsInfo(sysOsInfo);

        //Java信息
        MachineVO.JavaInfoVO sysJavaInfo = new MachineVO.JavaInfoVO();
        sysJavaInfo.setJvmName(jvmInfo.getName());
        sysJavaInfo.setJvmVersion(jvmInfo.getVersion());
        sysJavaInfo.setJvmVendor(jvmInfo.getVendor());
        sysJavaInfo.setJavaName(javaRuntimeInfo.getName());
        sysJavaInfo.setJavaVersion(javaRuntimeInfo.getVersion());
        sysMachineResult.setSysJavaInfo(sysJavaInfo);

        //jvm内存信息
        MachineVO.JvmMemInfoVO sysJvmMemInfo = new MachineVO.JvmMemInfoVO();
        sysJvmMemInfo.setJvmMaxMemory(FileUtil.readableFileSize(runtimeInfo.getMaxMemory()));
        sysJvmMemInfo.setJvmUsableMemory(FileUtil.readableFileSize(runtimeInfo.getUsableMemory()));
        sysJvmMemInfo.setJvmTotalMemory(FileUtil.readableFileSize(runtimeInfo.getTotalMemory()));
        sysJvmMemInfo.setJvmFreeMemory(FileUtil.readableFileSize(runtimeInfo.getFreeMemory()));
        BigDecimal usedMemory = NumberUtil.sub(new BigDecimal(runtimeInfo.getTotalMemory()), new BigDecimal(runtimeInfo.getFreeMemory()));
        sysJvmMemInfo.setJvmUsedMemory(FileUtil.readableFileSize(usedMemory.longValue()));
        BigDecimal rate = NumberUtil.div(usedMemory, runtimeInfo.getTotalMemory());
        String usedRate = new DecimalFormat("#.00").format(NumberUtil.mul(rate, 100)) + "%";
        sysJvmMemInfo.setJvmMemoryUsedRate(usedRate);
        sysMachineResult.setSysJvmMemInfo(sysJvmMemInfo);
        return sysMachineResult;
    }
}

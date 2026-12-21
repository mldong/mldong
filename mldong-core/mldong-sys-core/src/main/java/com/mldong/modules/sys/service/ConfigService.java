package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.ConfigPageParam;
import com.mldong.modules.sys.dto.ConfigParam;
import com.mldong.modules.sys.vo.ConfigVO;
import com.mldong.modules.sys.entity.Config;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 配置 服务类
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
public interface ConfigService extends IService<Config> {
  /**
  * 添加配置
  * @param param
  * @return
  */
  boolean save(ConfigParam param);

  /**
  * 更新配置
  * @param param
  * @return
  */
  boolean update(ConfigParam param);

  /**
  * 自定义分页查询配置
  * @param param
  * @return
  */
  CommonPage<ConfigVO> page(ConfigPageParam param);
  /**
  * 通过id查询
  * @param id
  * @return
  */
  ConfigVO findById(Long id);

  /**
  * 通过唯一编码查询
  * @param code
  * @return
  */
  ConfigVO findByCode(String code);

  /**
  * 按唯一编码更新配置内容
  * @param code
  * @param content
  * @return
  */
  boolean updateSingleContent(String code, String content);
}

package com.mldong.modules.sys.dto;


import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
public class TaskExecutionQueueDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String taskName;

    private String springBeanName;

    private Long bizId;

    private Integer taskState;

    private Date latestExecutionTime;

    private Integer allowMaxErrorCount;

    private Integer errorCount;

    private String errorReason;

    private String variable;


}

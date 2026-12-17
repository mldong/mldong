package com.mldong.sso;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 取票返回
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SsoTicketResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private String ticket;
    private String url;
}

package com.mldong.log;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
    * @author mldong
    * @date 2025/12/17
*/

@Data
public class LogProperties {
    private List<String> whiteList = new ArrayList<>();
    private String whiteStr;
}

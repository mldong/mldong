package com.mldong;

import org.dromara.x.file.storage.spring.EnableFileStorage;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * @author mldong
 * @date 2023/9/20
 */
@SpringBootApplication
@EnableFileStorage
public class MldongAdminApplication {
    public static void main(String[] args) {
        SpringApplication.run(MldongAdminApplication.class, args);
    }
}

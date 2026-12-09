package com.anchoros;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.anchoros")
public class AnchorOsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnchorOsApplication.class, args);
    }
}

package com.anchoros;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan(value = "com.anchoros", markerInterface = BaseMapper.class)
public class AnchorOsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnchorOsApplication.class, args);
    }
}

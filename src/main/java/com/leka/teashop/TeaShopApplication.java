package com.leka.teashop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TeaShopApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeaShopApplication.class, args);
    }
}

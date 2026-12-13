package com.enterprise.tfx;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TfxApplication {

    public static void main(String[] args) {
        SpringApplication.run(TfxApplication.class, args);
    }
}

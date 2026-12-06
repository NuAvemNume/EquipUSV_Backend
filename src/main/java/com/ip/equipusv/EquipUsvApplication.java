
package com.ip.equipusv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EquipUsvApplication {

    public static void main(String[] args) {
        SpringApplication.run(EquipUsvApplication.class, args);
    }
}

package com.ip.equipusv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.mail")
public record NotificationMailProperties(
        @DefaultValue("EquipUSV <no-reply@equipusv.local>") String from
) {}

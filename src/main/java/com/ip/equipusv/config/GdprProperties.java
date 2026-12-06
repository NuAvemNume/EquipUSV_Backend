package com.ip.equipusv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.gdpr")
public record GdprProperties(
        @DefaultValue("1.0") String agreementVersion,
        String agreementUrl
) {}

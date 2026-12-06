package com.ip.equipusv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("app.email-verification")
public record EmailVerificationProperties(
        @DefaultValue("15m") Duration codeTtl,
        @DefaultValue("60s") Duration resendCooldown,
        @DefaultValue("5") int maxAttempts
) {}

package com.ip.equipusv.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** E-mails are sent on a background thread so SMTP latency never blocks API responses. */
@Configuration
@EnableAsync
public class AsyncConfig {
}

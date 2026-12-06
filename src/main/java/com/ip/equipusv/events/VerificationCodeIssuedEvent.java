package com.ip.equipusv.events;

import java.time.Instant;

public record VerificationCodeIssuedEvent(
        String email,
        String name,
        String code,
        Instant expiresAt
) {}

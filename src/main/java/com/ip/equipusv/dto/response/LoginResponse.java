package com.ip.equipusv.dto.response;

public record LoginResponse(
        String token,
        String tokenType,
        boolean emailVerified
) {}


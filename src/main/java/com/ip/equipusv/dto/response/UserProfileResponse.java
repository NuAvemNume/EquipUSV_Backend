package com.ip.equipusv.dto.response;

import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String name,
        String email,
        boolean emailVerified
) {}
package com.ip.equipusv.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReservationRequest(

        @NotNull(message = "Start date and time is required")
        @Schema(type = "string", example = "2026-11-15T10:00:00")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime startDate,

        @NotNull(message = "End date and time is required")
        @Schema(type = "string", example = "2026-11-15T14:00:00")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime endDate,

        @NotNull(message = "Equipment ID is required")
        UUID equipmentId

) {}

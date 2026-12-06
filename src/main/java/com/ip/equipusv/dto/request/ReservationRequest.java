package com.ip.equipusv.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReservationRequest(

        @NotNull(message = "Start date and time is required")
        @Schema(type = "string", example = "2026-11-15T00:00:00", description = "Start of the first reserved calendar day, in the EquipUSV local timezone")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime startDate,

        @NotNull(message = "End date and time is required")
        @Schema(type = "string", example = "2026-11-16T00:00:00", description = "Exclusive end boundary at midnight after the last reserved calendar day")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime endDate,

        @NotNull(message = "Equipment ID is required")
        UUID equipmentId,

        @Schema(example = "true", description = "Must be true when creating a reservation: the borrower accepts the GDPR agreement")
        Boolean gdprAccepted,

        @Size(max = 50)
        @Schema(example = "1.0", description = "Optional: the GDPR agreement version shown to the borrower; must match the current version")
        String gdprAgreementVersion

) {}

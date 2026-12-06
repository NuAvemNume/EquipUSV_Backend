package com.ip.equipusv.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ip.equipusv.enums.ReservationStatus;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime startDate,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime endDate,
        ReservationStatus status,
        UUID userId,
        String borrowerName,
        UUID equipmentId,
        String equipmentName,
        String gdprAgreementVersion,
        Instant gdprAcceptedAt
) {}

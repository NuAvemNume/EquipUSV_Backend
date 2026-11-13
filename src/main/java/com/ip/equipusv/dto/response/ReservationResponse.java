package com.ip.equipusv.dto.response;

import com.ip.equipusv.enums.ReservationStatus;

import java.time.LocalDate;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        LocalDate startDate,
        LocalDate endDate,
        ReservationStatus status,
        UUID userId,
        UUID equipmentId
) {}

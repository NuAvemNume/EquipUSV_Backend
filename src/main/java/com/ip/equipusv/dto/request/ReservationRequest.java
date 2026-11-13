package com.ip.equipusv.dto.request;

import com.ip.equipusv.enums.ReservationStatus;

import java.time.LocalDate;
import java.util.UUID;

public record ReservationRequest(
        LocalDate startDate,
        LocalDate endDate,
        ReservationStatus status,
        UUID userId,
        UUID equipmentId
) {}

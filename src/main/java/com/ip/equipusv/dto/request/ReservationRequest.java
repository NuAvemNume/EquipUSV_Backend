package com.ip.equipusv.dto.request;

import com.ip.equipusv.enums.ReservationStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record ReservationRequest(

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        @NotNull(message = "User ID is required")
        UUID userId,

        @NotNull(message = "Equipment ID is required")
        UUID equipmentId

) {}

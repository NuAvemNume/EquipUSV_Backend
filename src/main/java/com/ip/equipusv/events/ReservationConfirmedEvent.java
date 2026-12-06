package com.ip.equipusv.events;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Immutable snapshot of a confirmed reservation, taken inside the transaction that created it. */
public record ReservationConfirmedEvent(
        UUID reservationId,
        String borrowerEmail,
        String borrowerName,
        UUID equipmentId,
        String equipmentName,
        String equipmentCategory,
        String equipmentDescription,
        LocalDate firstDay,
        LocalDate lastDay,
        long days,
        String gdprAgreementVersion,
        Instant gdprAcceptedAt
) {}

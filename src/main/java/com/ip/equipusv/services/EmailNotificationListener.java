package com.ip.equipusv.services;

import com.ip.equipusv.events.ReservationConfirmedEvent;
import com.ip.equipusv.events.VerificationCodeIssuedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Turns domain events into e-mails. Listeners run only after the originating transaction
 * commits, so no e-mail is sent for a registration or reservation that was rolled back.
 */
@Component
@RequiredArgsConstructor
public class EmailNotificationListener {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Europe/Bucharest");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss z").withZone(DISPLAY_ZONE);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm z").withZone(DISPLAY_ZONE);

    private final EmailService emailService;

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onVerificationCodeIssued(VerificationCodeIssuedEvent event) {
        String body = """
                Hello %s,

                Your EquipUSV verification code is:

                    %s

                The code expires at %s. Enter it in EquipUSV to verify your e-mail address.
                You can request a new code from the verification screen if this one expires.

                If you did not create an EquipUSV account, you can ignore this e-mail.

                EquipUSV
                """.formatted(event.name(), event.code(), TIME_FORMAT.format(event.expiresAt()));

        emailService.send(event.email(), "Your EquipUSV verification code", body);
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onReservationConfirmed(ReservationConfirmedEvent event) {
        String description = event.equipmentDescription() == null || event.equipmentDescription().isBlank()
                ? "-"
                : event.equipmentDescription();

        String body = """
                Hello %s,

                Your reservation has been confirmed.

                RESERVATION
                  Reservation ID: %s
                  First day:      %s
                  Last day:       %s
                  Duration:       %d day(s)
                  Status:         CONFIRMED

                EQUIPMENT
                  Name:           %s
                  Category:       %s
                  Equipment ID:   %s
                  Description:    %s

                GDPR CONSENT
                  You accepted the EquipUSV personal data processing agreement (GDPR) for this reservation.
                  Agreement version: %s
                  Accepted at:       %s (%s)
                  Accepted by:       %s <%s>

                Please return the equipment by the end of the last reserved day.

                EquipUSV
                """.formatted(
                event.borrowerName(),
                event.reservationId(),
                DAY_FORMAT.format(event.firstDay()),
                DAY_FORMAT.format(event.lastDay()),
                event.days(),
                event.equipmentName(),
                event.equipmentCategory(),
                event.equipmentId(),
                description,
                event.gdprAgreementVersion(),
                TIMESTAMP_FORMAT.format(event.gdprAcceptedAt()),
                event.gdprAcceptedAt(),
                event.borrowerName(),
                event.borrowerEmail()
        );

        emailService.send(
                event.borrowerEmail(),
                "EquipUSV reservation confirmed: " + event.equipmentName(),
                body
        );
    }
}

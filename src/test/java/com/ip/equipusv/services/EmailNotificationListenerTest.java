package com.ip.equipusv.services;

import com.ip.equipusv.events.ReservationConfirmedEvent;
import com.ip.equipusv.events.VerificationCodeIssuedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailNotificationListenerTest {

    @Mock
    private EmailService emailService;

    @InjectMocks
    private EmailNotificationListener listener;

    @Test
    void verificationEmail_shouldContainCode() {
        listener.onVerificationCodeIssued(new VerificationCodeIssuedEvent(
                "user@example.com", "Ana", "123456", Instant.parse("2026-12-05T10:15:00Z")));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(eq("user@example.com"), eq("Your EquipUSV verification code"), body.capture());
        assertThat(body.getValue()).contains("Hello Ana", "123456", "12:15");
    }

    @Test
    void reservationEmail_shouldContainReservationEquipmentAndGdprProof() {
        UUID reservationId = UUID.randomUUID();
        UUID equipmentId = UUID.randomUUID();

        listener.onReservationConfirmed(new ReservationConfirmedEvent(
                reservationId,
                "user@example.com",
                "Ana",
                equipmentId,
                "Oscilloscope",
                "ELECTRONICS",
                "4-channel digital oscilloscope",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 12),
                3,
                "1.0",
                Instant.parse("2026-12-05T10:00:00Z")
        ));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(
                eq("user@example.com"),
                eq("EquipUSV reservation confirmed: Oscilloscope"),
                body.capture()
        );
        assertThat(body.getValue()).contains(
                reservationId.toString(),
                equipmentId.toString(),
                "10.12.2026",
                "12.12.2026",
                "3 day(s)",
                "Oscilloscope",
                "ELECTRONICS",
                "4-channel digital oscilloscope",
                "Agreement version: 1.0",
                "05.12.2026 12:00:00",
                "2026-12-05T10:00:00Z"
        );
    }
}


package com.ip.equipusv.services;

import com.ip.equipusv.config.GdprProperties;
import com.ip.equipusv.dto.request.ReservationRequest;
import com.ip.equipusv.dto.response.ReservationResponse;
import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.EquipmentStatus;
import com.ip.equipusv.enums.ReservationStatus;
import com.ip.equipusv.events.ReservationConfirmedEvent;
import com.ip.equipusv.mappers.ReservationMapper;
import com.ip.equipusv.repositories.EquipmentRepository;
import com.ip.equipusv.repositories.ReservationRepository;
import com.ip.equipusv.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ReservationService reservationService;

    private User user;
    private Equipment equipment;
    private Authentication authentication;

    private final UUID userId = UUID.randomUUID();
    private final UUID equipmentId = UUID.randomUUID();

    private final ZoneId reservationZone = ZoneId.of("Europe/Bucharest");

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(
                reservationRepository,
                userRepository,
                equipmentRepository,
                reservationMapper,
                new GdprProperties("1.0", null),
                eventPublisher
        );

        user = new User();
        user.setId(userId);
        user.setName("Test User");
        user.setEmail("user@test.com");
        user.setPassword("password123");
        user.setEmailVerified(true);

        equipment = new Equipment();
        equipment.setId(equipmentId);
        equipment.setName("Test Equipment");
        equipment.setStatus(EquipmentStatus.AVAILABLE);
        equipment.setMaxBorrowDays(14);

        authentication = new UsernamePasswordAuthenticationToken(
                "user@test.com",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }

    // CREATE RESERVATION

    @Test
    void createReservation_shouldCreateReservationSuccessfully() {
        LocalDateTime start = today();
        LocalDateTime end = start.plusDays(2);

        ReservationRequest request = new ReservationRequest(
                start,
                end,
                equipmentId,
                true,
                null
        );

        Reservation reservation = new Reservation();
        reservation.setStartDate(start);
        reservation.setEndDate(end);
        ReservationResponse response = createResponse(start, end);

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        when(equipmentRepository.findByIdForUpdate(equipmentId))
                .thenReturn(Optional.of(equipment));

        when(reservationRepository.existsOverdueReservation(
                eq(equipmentId),
                eq(ReservationStatus.CONFIRMED),
                any(LocalDateTime.class)
        )).thenReturn(false);

        when(reservationRepository.existsOverlappingReservation(
                eq(equipmentId),
                eq(ReservationStatus.CONFIRMED),
                eq(start),
                eq(end)
        )).thenReturn(false);

        when(reservationMapper.toEntity(request)).thenReturn(reservation);

        when(reservationRepository.save(reservation)).thenReturn(reservation);

        when(reservationMapper.toResponse(reservation)).thenReturn(response);

        ReservationResponse result =
                reservationService.createReservation(request, authentication);

        assertNotNull(result);
        assertEquals(response, result);

        assertEquals(user, reservation.getUser());
        assertEquals(equipment, reservation.getEquipment());
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals("1.0", reservation.getGdprAgreementVersion());
        assertNotNull(reservation.getGdprAcceptedAt());

        verify(reservationRepository).save(reservation);

        ArgumentCaptor<ReservationConfirmedEvent> event =
                ArgumentCaptor.forClass(ReservationConfirmedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertEquals("user@test.com", event.getValue().borrowerEmail());
        assertEquals("Test Equipment", event.getValue().equipmentName());
        assertEquals(start.toLocalDate(), event.getValue().firstDay());
        assertEquals(end.toLocalDate().minusDays(1), event.getValue().lastDay());
        assertEquals(2, event.getValue().days());
        assertEquals("1.0", event.getValue().gdprAgreementVersion());
        assertEquals(reservation.getGdprAcceptedAt(), event.getValue().gdprAcceptedAt());
    }

    @Test
    void createReservation_shouldRejectUnverifiedEmail() {
        user.setEmailVerified(false);

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(createRequest(1), authentication)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(equipmentRepository, eventPublisher);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void createReservation_shouldRequireGdprAcceptance() {
        LocalDateTime start = today();
        ReservationRequest request = new ReservationRequest(
                start, start.plusDays(1), equipmentId, false, null);

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(equipmentRepository, eventPublisher);
    }

    @Test
    void createReservation_shouldRejectOutdatedGdprAgreementVersion() {
        LocalDateTime start = today();
        ReservationRequest request = new ReservationRequest(
                start, start.plusDays(1), equipmentId, true, "0.9");

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(equipmentRepository, eventPublisher);
    }

    @Test
    void createReservation_shouldThrowNotFoundWhenUserDoesNotExist() {
        ReservationRequest request = createRequest(1);

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(equipmentRepository);
    }

    @Test
    void createReservation_shouldThrowNotFoundWhenEquipmentDoesNotExist() {
        ReservationRequest request = createRequest(1);

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        when(equipmentRepository.findByIdForUpdate(equipmentId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void createReservation_shouldRejectDatesInThePast() {
        LocalDateTime start = today().minusDays(1);
        LocalDateTime end = start.plusDays(2);

        ReservationRequest request = new ReservationRequest(
                start,
                end,
                equipmentId,
                true,
                null
        );

        prepareUserAndEquipment();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(reservationMapper);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void createReservation_shouldRejectDatesThatAreNotAtMidnight() {
        LocalDateTime start = today().plusHours(10);
        LocalDateTime end = today().plusDays(2);

        ReservationRequest request = new ReservationRequest(
                start,
                end,
                equipmentId,
                true,
                null
        );

        prepareUserAndEquipment();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(request, authentication)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createReservation_shouldRejectUnavailableEquipment() {
        equipment.setStatus(
                Arrays.stream(EquipmentStatus.values())
                        .filter(status -> status != EquipmentStatus.AVAILABLE)
                        .findFirst()
                        .orElseThrow()
        );

        prepareUserAndEquipment();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(
                        createRequest(1),
                        authentication
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void createReservation_shouldRejectReservationExceedingMaximumBorrowDays() {
        equipment.setMaxBorrowDays(2);

        prepareUserAndEquipment();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(
                        createRequest(3),
                        authentication
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createReservation_shouldRejectEquipmentWithOverdueReservation() {
        prepareUserAndEquipment();

        when(reservationRepository.existsOverdueReservation(
                eq(equipmentId),
                eq(ReservationStatus.CONFIRMED),
                any(LocalDateTime.class)
        )).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(
                        createRequest(1),
                        authentication
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void createReservation_shouldRejectOverlappingReservation() {
        prepareUserAndEquipment();

        when(reservationRepository.existsOverdueReservation(
                eq(equipmentId),
                eq(ReservationStatus.CONFIRMED),
                any(LocalDateTime.class)
        )).thenReturn(false);

        when(reservationRepository.existsOverlappingReservation(
                eq(equipmentId),
                eq(ReservationStatus.CONFIRMED),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(
                        createRequest(1),
                        authentication
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verify(reservationRepository, never()).save(any());
    }

    // GET RESERVATIONS

    @Test
    void getAllReservations_shouldReturnAllReservations() {
        Reservation reservation = new Reservation();
        ReservationResponse response = createResponse(today(), today().plusDays(1));

        when(reservationRepository.findAll())
                .thenReturn(List.of(reservation));

        when(reservationMapper.toResponse(reservation))
                .thenReturn(response);

        List<ReservationResponse> result =
                reservationService.getAllReservations();

        assertEquals(1, result.size());
        assertEquals(response, result.get(0));
    }

    @Test
    void getMyReservations_shouldReturnAuthenticatedUsersReservations() {
        Reservation reservation = new Reservation();
        ReservationResponse response = createResponse(today(), today().plusDays(1));

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        when(reservationRepository.findByUserId(userId))
                .thenReturn(List.of(reservation));

        when(reservationMapper.toResponse(reservation))
                .thenReturn(response);

        List<ReservationResponse> result =
                reservationService.getMyReservations(authentication);

        assertEquals(1, result.size());
        assertEquals(response, result.get(0));

        verify(reservationRepository).findByUserId(userId);
    }

    @Test
    void getMyReservationHistory_shouldReturnCompletedAndCancelledReservations() {
        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        when(reservationRepository.findByUserIdAndStatusIn(
                eq(userId),
                eq(List.of(
                        ReservationStatus.COMPLETED,
                        ReservationStatus.CANCELLED
                ))
        )).thenReturn(List.of());

        List<ReservationResponse> result =
                reservationService.getMyReservationHistory(authentication);

        assertTrue(result.isEmpty());

        verify(reservationRepository).findByUserIdAndStatusIn(
                userId,
                List.of(
                        ReservationStatus.COMPLETED,
                        ReservationStatus.CANCELLED
                )
        );
    }

    @Test
    void getReservationById_shouldRejectAccessByAnotherUser() {
        UUID reservationId = UUID.randomUUID();

        User anotherUser = new User();
        anotherUser.setId(UUID.randomUUID());

        Reservation reservation = new Reservation();
        reservation.setUser(anotherUser);

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));

        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.getReservationById(
                        reservationId,
                        authentication
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void getReservationById_shouldAllowAdminAccess() {
        UUID reservationId = UUID.randomUUID();

        Reservation reservation = new Reservation();
        reservation.setUser(user);

        Authentication adminAuthentication =
                new UsernamePasswordAuthenticationToken(
                        "admin@test.com",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                );

        ReservationResponse response =
                createResponse(today(), today().plusDays(1));

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));

        when(reservationMapper.toResponse(reservation))
                .thenReturn(response);

        ReservationResponse result =
                reservationService.getReservationById(
                        reservationId,
                        adminAuthentication
                );

        assertEquals(response, result);

        verifyNoInteractions(userRepository);
    }

    // AVAILABLE EQUIPMENT

    @Test
    void getAvailableEquipmentIds_shouldReturnOnlyEquipmentWithinBorrowLimit() {
        Equipment shortBorrowEquipment = new Equipment();
        shortBorrowEquipment.setId(UUID.randomUUID());
        shortBorrowEquipment.setMaxBorrowDays(1);

        Equipment longBorrowEquipment = new Equipment();
        longBorrowEquipment.setId(UUID.randomUUID());
        longBorrowEquipment.setMaxBorrowDays(5);

        when(reservationRepository.findByStatus(ReservationStatus.CONFIRMED))
                .thenReturn(List.of());

        when(equipmentRepository.findByStatus(EquipmentStatus.AVAILABLE))
                .thenReturn(List.of(
                        shortBorrowEquipment,
                        longBorrowEquipment
                ));

        List<UUID> result = reservationService.getAvailableEquipmentIds(
                LocalDate.now(reservationZone),
                LocalDate.now(reservationZone).plusDays(1)
        );

        assertEquals(1, result.size());
        assertEquals(longBorrowEquipment.getId(), result.get(0));
    }

    @Test
    void getAvailableEquipmentIds_shouldRejectEndDateBeforeStartDate() {
        LocalDate start = LocalDate.now(reservationZone).plusDays(2);
        LocalDate end = start.minusDays(1);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.getAvailableEquipmentIds(start, end)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    // DELETE RESERVATION

    @Test
    void deleteReservation_shouldDeleteExistingReservation() {
        UUID reservationId = UUID.randomUUID();
        Reservation reservation = new Reservation();

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));

        reservationService.deleteReservation(reservationId);

        verify(reservationRepository).delete(reservation);
    }

    @Test
    void deleteReservation_shouldThrowNotFoundWhenReservationDoesNotExist() {
        UUID reservationId = UUID.randomUUID();

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.deleteReservation(reservationId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(reservationRepository, never()).delete(any());
    }

    // UPDATE RESERVATION STATUS

    @Test
    void updateReservationStatus_shouldUpdateStatus() {
        UUID reservationId = UUID.randomUUID();
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.CONFIRMED);

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));

        when(reservationRepository.save(reservation))
                .thenReturn(reservation);

        ReservationResponse response =
                createResponse(today(), today().plusDays(1));

        when(reservationMapper.toResponse(reservation))
                .thenReturn(response);

        ReservationResponse result =
                reservationService.updateReservationStatus(
                        reservationId,
                        ReservationStatus.COMPLETED
                );

        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        assertEquals(response, result);

        verify(reservationRepository).save(reservation);
    }

    @Test
    void updateReservationStatus_shouldRejectReconfirmingCancelledReservation() {
        UUID reservationId = UUID.randomUUID();
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.CANCELLED);

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.updateReservationStatus(
                        reservationId,
                        ReservationStatus.CONFIRMED
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
        verify(reservationRepository, never()).save(any());
    }

    // UPDATE RESERVATION

    @Test
    void updateReservation_shouldRejectNonConfirmedReservation() {
        UUID reservationId = UUID.randomUUID();
        Reservation reservation = new Reservation();
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.COMPLETED);
        reservation.setStartDate(today().plusDays(3));

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));
        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.updateReservation(
                        reservationId,
                        createRequest(1),
                        authentication
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(equipmentRepository);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void updateReservation_shouldRejectReservationThatAlreadyStarted() {
        UUID reservationId = UUID.randomUUID();
        Reservation reservation = new Reservation();
        reservation.setUser(user);
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setStartDate(today().minusDays(5));
        reservation.setEndDate(today().minusDays(1));

        when(reservationRepository.findById(reservationId))
                .thenReturn(Optional.of(reservation));
        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.updateReservation(
                        reservationId,
                        createRequest(1),
                        authentication
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(equipmentRepository);
        verify(reservationRepository, never()).save(any());
    }

    // HELPER METHODS

    private LocalDateTime today() {
        return LocalDate.now(reservationZone).atStartOfDay();
    }

    private ReservationRequest createRequest(int durationDays) {
        LocalDateTime start = today();

        return new ReservationRequest(
                start,
                start.plusDays(durationDays),
                equipmentId,
                true,
                null
        );
    }

    private ReservationResponse createResponse(
            LocalDateTime start,
            LocalDateTime end
    ) {
        return new ReservationResponse(
                UUID.randomUUID(),
                start,
                end,
                ReservationStatus.CONFIRMED,
                userId,
                "Test User",
                equipmentId,
                "1.0",
                null
        );
    }

    private void prepareUserAndEquipment() {
        when(userRepository.findByEmail("user@test.com"))
                .thenReturn(Optional.of(user));

        when(equipmentRepository.findByIdForUpdate(equipmentId))
                .thenReturn(Optional.of(equipment));
    }
}


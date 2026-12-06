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
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class ReservationService {

    private static final ZoneId RESERVATION_ZONE = ZoneId.of("Europe/Bucharest");

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;
    private final ReservationMapper reservationMapper;
    private final GdprProperties gdprProperties;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ReservationResponse createReservation(
            ReservationRequest request,
            Authentication authentication
    ) {
        User user = getAuthenticatedUser(authentication);
        requireVerifiedEmail(user);
        String gdprAgreementVersion = requireGdprAcceptance(request);

        Equipment equipment = getEquipmentForReservation(request.equipmentId());

        validateReservation(request, equipment, null);

        Reservation reservation = reservationMapper.toEntity(request);
        reservation.setUser(user);
        reservation.setEquipment(equipment);
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setGdprAgreementVersion(gdprAgreementVersion);
        reservation.setGdprAcceptedAt(Instant.now());

        Reservation saved = reservationRepository.save(reservation);
        eventPublisher.publishEvent(toConfirmedEvent(saved));

        return reservationMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> getAllReservations() {
        return reservationRepository.findAll()
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> getAvailableEquipmentIds(LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);

        LocalDateTime requestedStart = startDate.atStartOfDay();
        LocalDateTime requestedEnd = endDate.plusDays(1).atStartOfDay();
        LocalDateTime now = LocalDateTime.now(RESERVATION_ZONE);
        Set<UUID> unavailableEquipmentIds = new HashSet<>();

        for (Reservation reservation : reservationRepository.findByStatus(ReservationStatus.CONFIRMED)) {
            boolean overdue = !reservation.getEndDate().isAfter(now);
            boolean overlaps = reservation.getStartDate().isBefore(requestedEnd)
                    && reservation.getEndDate().isAfter(requestedStart);
            if (overdue || overlaps) {
                unavailableEquipmentIds.add(reservation.getEquipment().getId());
            }
        }

        long requestedDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        return equipmentRepository.findByStatus(EquipmentStatus.AVAILABLE).stream()
                .filter(equipment -> requestedDays <= equipment.getMaxBorrowDays())
                .filter(equipment -> !unavailableEquipmentIds.contains(equipment.getId()))
                .map(Equipment::getId)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> getMyReservations(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);

        return reservationRepository.findByUserId(user.getId())
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> getMyReservationHistory(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);

        return reservationRepository.findByUserIdAndStatusIn(
                        user.getId(),
                        List.of(ReservationStatus.COMPLETED, ReservationStatus.CANCELLED)
                )
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservationById(UUID id, Authentication authentication) {
        Reservation reservation = getReservation(id);

        checkOwnership(reservation, authentication);

        return reservationMapper.toResponse(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> getReservationsByEquipmentId(UUID equipmentId) {
        return reservationRepository.findByEquipmentId(equipmentId)
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional
    public ReservationResponse updateReservation(
            UUID id,
            ReservationRequest request,
            Authentication authentication
    ) {
        Reservation reservation = getReservation(id);

        checkOwnership(reservation, authentication);

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only confirmed reservations can be modified"
            );
        }

        if (!reservation.getStartDate().isAfter(LocalDateTime.now(RESERVATION_ZONE))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Reservations that have already started cannot be modified"
            );
        }

        Equipment equipment = getEquipmentForReservation(request.equipmentId());

        validateReservation(request, equipment, id);

        reservation.setStartDate(request.startDate());
        reservation.setEndDate(request.endDate());
        reservation.setEquipment(equipment);

        return reservationMapper.toResponse(reservationRepository.save(reservation));
    }

    @Transactional
    public void deleteReservation(UUID id) {
        Reservation reservation = getReservation(id);
        reservationRepository.delete(reservation);
    }

    @Transactional
    public ReservationResponse updateReservationStatus(UUID id, ReservationStatus status) {
        Reservation reservation = getReservation(id);

        if (reservation.getStatus() != ReservationStatus.CONFIRMED
                || status == ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only confirmed reservations can change status, to COMPLETED or CANCELLED"
            );
        }

        reservation.setStatus(status);
        return reservationMapper.toResponse(reservationRepository.save(reservation));
    }

    private User getAuthenticatedUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Authenticated user not found"
                ));
    }

    private void requireVerifiedEmail(User user) {
        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Verify your e-mail address before making reservations"
            );
        }
    }

    /** Returns the agreement version being accepted, which is always the current one. */
    private String requireGdprAcceptance(ReservationRequest request) {
        if (!Boolean.TRUE.equals(request.gdprAccepted())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You must accept the GDPR agreement to make a reservation"
            );
        }

        String currentVersion = gdprProperties.agreementVersion();
        if (request.gdprAgreementVersion() != null
                && !request.gdprAgreementVersion().equals(currentVersion)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The GDPR agreement has changed; review and accept version " + currentVersion
            );
        }

        return currentVersion;
    }

    private ReservationConfirmedEvent toConfirmedEvent(Reservation reservation) {
        User user = reservation.getUser();
        Equipment equipment = reservation.getEquipment();
        LocalDate firstDay = reservation.getStartDate().toLocalDate();
        LocalDate endExclusive = reservation.getEndDate().toLocalDate();

        return new ReservationConfirmedEvent(
                reservation.getId(),
                user.getEmail(),
                user.getName(),
                equipment.getId(),
                equipment.getName(),
                equipment.getCategory() == null ? null : equipment.getCategory().name(),
                equipment.getDescription(),
                firstDay,
                endExclusive.minusDays(1),
                ChronoUnit.DAYS.between(firstDay, endExclusive),
                reservation.getGdprAgreementVersion(),
                reservation.getGdprAcceptedAt()
        );
    }

    private void checkOwnership(Reservation reservation, Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));

        if (isAdmin) {
            return;
        }

        User authenticatedUser = getAuthenticatedUser(authentication);

        if (!reservation.getUser().getId().equals(authenticatedUser.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to access this reservation"
            );
        }
    }

    private Reservation getReservation(UUID id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reservation not found with id " + id
                ));
    }

    /** Row-locks the equipment so two concurrent requests cannot double-book it. */
    private Equipment getEquipmentForReservation(UUID equipmentId) {
        return equipmentRepository.findByIdForUpdate(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment not found with id " + equipmentId
                ));
    }

    /**
     * Reservations are whole calendar days: startDate is midnight of the first day,
     * endDate is the exclusive midnight after the last day.
     */
    private void validateReservation(
            ReservationRequest request,
            Equipment equipment,
            UUID reservationId
    ) {
        LocalDate startDay = request.startDate().toLocalDate();
        LocalDate endDay = request.endDate().toLocalDate();

        if (startDay.isBefore(LocalDate.now(RESERVATION_ZONE))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation dates cannot be in the past"
            );
        }

        if (!request.startDate().toLocalTime().equals(LocalTime.MIDNIGHT)
                || !request.endDate().toLocalTime().equals(LocalTime.MIDNIGHT)
                || !request.endDate().isAfter(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservations must cover complete calendar days"
            );
        }

        if (equipment.getStatus() != EquipmentStatus.AVAILABLE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is not available for reservation"
            );
        }

        long durationDays = ChronoUnit.DAYS.between(startDay, endDay);
        if (durationDays > equipment.getMaxBorrowDays()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation exceeds the maximum borrowing period of "
                            + equipment.getMaxBorrowDays() + " days"
            );
        }

        LocalDateTime now = LocalDateTime.now(RESERVATION_ZONE);
        boolean alreadyOverdue = reservationId == null
                ? reservationRepository.existsOverdueReservation(
                        equipment.getId(), ReservationStatus.CONFIRMED, now)
                : reservationRepository.existsOverdueReservationExcludingId(
                        equipment.getId(), ReservationStatus.CONFIRMED, now, reservationId);
        if (alreadyOverdue) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment has an overdue reservation and must be marked returned first"
            );
        }

        boolean alreadyReserved = reservationId == null
                ? reservationRepository.existsOverlappingReservation(
                        equipment.getId(),
                        ReservationStatus.CONFIRMED,
                        request.startDate(),
                        request.endDate())
                : reservationRepository.existsOverlappingReservationExcludingId(
                        equipment.getId(),
                        ReservationStatus.CONFIRMED,
                        request.startDate(),
                        request.endDate(),
                        reservationId);

        if (alreadyReserved) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is already reserved for this period"
            );
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null
                || startDate.isBefore(LocalDate.now(RESERVATION_ZONE))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation dates must start today or later"
            );
        }
        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date must be the same as or later than start date"
            );
        }
    }
}

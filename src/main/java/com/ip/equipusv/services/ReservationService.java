package com.ip.equipusv.services;

import com.ip.equipusv.dto.request.ReservationRequest;
import com.ip.equipusv.dto.response.ReservationResponse;
import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.enums.EquipmentStatus;
import com.ip.equipusv.enums.ReservationStatus;
import com.ip.equipusv.mappers.ReservationMapper;
import com.ip.equipusv.repositories.ReservationRepository;
import com.ip.equipusv.repositories.UserRepository;
import com.ip.equipusv.repositories.EquipmentRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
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

    @Transactional
    public ReservationResponse createReservation(
            ReservationRequest request,
            Authentication authentication)
    {
        User user = getAuthenticatedUser(authentication);
        Equipment equipment = getEquipment(request.equipmentId());

        validateReservation(request, equipment, null);

        Reservation reservation = reservationMapper.toEntity(request);
        reservation.setUser(user);
        reservation.setEquipment(equipment);
        reservation.setStatus(ReservationStatus.CONFIRMED);

        return reservationMapper.toResponse(
                reservationRepository.save(reservation)
        );
    }

    public List<ReservationResponse> getAllReservations() {
        return reservationRepository.findAll()
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional
    public List<UUID> getAvailableEquipmentIds(LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);

        LocalDate today = LocalDate.now(RESERVATION_ZONE);
        Set<UUID> unavailableEquipmentIds = new HashSet<>();

        for (Reservation reservation : reservationRepository.findByStatus(ReservationStatus.CONFIRMED)) {
            boolean overdue = reservation.getEndDate().isBefore(today);
            boolean overlaps = !reservation.getStartDate().isAfter(endDate)
                    && !reservation.getEndDate().isBefore(startDate);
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

    public List<ReservationResponse> getMyReservations(
            Authentication authentication
    ) {
        User user = getAuthenticatedUser(authentication);

        return reservationRepository.findByUserId(user.getId())
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public List<ReservationResponse> getMyReservationHistory(
            Authentication authentication
    ) {
        User user = getAuthenticatedUser(authentication);

        return reservationRepository.findByUserIdAndStatusIn(
                        user.getId(),
                        List.of(
                                ReservationStatus.COMPLETED,
                                ReservationStatus.CANCELLED
                        )
                )
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public ReservationResponse getReservationById(
            UUID id,
            Authentication authentication
    ) {
        Reservation reservation = getReservation(id);

        checkOwnership(reservation, authentication);

        return reservationMapper.toResponse(reservation);
    }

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

        Equipment equipment = getEquipment(request.equipmentId());

        validateReservation(request, equipment, id);

        reservation.setStartDate(request.startDate());
        reservation.setEndDate(request.endDate());
        reservation.setEquipment(equipment);

        return reservationMapper.toResponse(
                reservationRepository.save(reservation)
        );
    }

    public void deleteReservation(UUID id) {
        Reservation reservation = getReservation(id);
        reservationRepository.delete(reservation);
    }

    private User getAuthenticatedUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Authenticated user not found"
                ));
    }

    private void checkOwnership(
            Reservation reservation,
            Authentication authentication
    ) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN")
                );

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

    private Equipment getEquipment(UUID equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment not found with id " + equipmentId
                ));
    }

    private void validateReservation(
            ReservationRequest request,
            Equipment equipment,
            UUID reservationId
    ) {
        if (request.startDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date cannot be in the past"
            );
        }

        if (request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date cannot be before start date"
            );
        }

        if (equipment.getStatus() == EquipmentStatus.BROKEN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is broken and cannot be reserved"
            );
        }

        long borrowDays = ChronoUnit.DAYS.between(
                request.startDate(),
                request.endDate()
        ) + 1;

        if (borrowDays > equipment.getMaxBorrowDays()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation exceeds the maximum borrowing period"
            );
        }

        boolean alreadyReserved;

        if (reservationId == null) {
            alreadyReserved = reservationRepository
                    .existsByEquipmentIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                            equipment.getId(),
                            ReservationStatus.CONFIRMED,
                            request.endDate(),
                            request.startDate()
                    );
        } else {
            alreadyReserved = reservationRepository
                    .existsByEquipmentIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualAndIdNot(
                            equipment.getId(),
                            ReservationStatus.CONFIRMED,
                            request.endDate(),
                            request.startDate(),
                            reservationId
                    );
        }

        if (alreadyReserved) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is already reserved for this period"
            );
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || startDate.isBefore(LocalDate.now(RESERVATION_ZONE))) {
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
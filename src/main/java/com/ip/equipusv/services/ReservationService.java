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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class ReservationService {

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

    public ReservationResponse updateReservationStatus(UUID id, ReservationStatus status) {
        Reservation reservation = getReservation(id);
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
        if (request.startDate().isBefore(LocalDateTime.now().minusMinutes(2))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date and time cannot be in the past"
            );
        }

        if (!request.endDate().isAfter(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date and time must be after start date and time"
            );
        }

        if (equipment.getStatus() == EquipmentStatus.BROKEN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is broken and cannot be reserved"
            );
        }

        Duration duration = Duration.between(request.startDate(), request.endDate());
        long totalMinutes = duration.toMinutes();

        if (totalMinutes < 120) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Minimum reservation duration is 2 hours"
            );
        }

        long maxAllowedMinutes = equipment.getMaxBorrowDays() * 24L * 60L;
        if (totalMinutes > maxAllowedMinutes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation exceeds the maximum borrowing period of " + equipment.getMaxBorrowDays() + " days"
            );
        }

        boolean alreadyReserved;

        if (reservationId == null) {
            alreadyReserved = reservationRepository.existsOverlappingReservation(
                    equipment.getId(),
                    ReservationStatus.CONFIRMED,
                    request.startDate(),
                    request.endDate()
            );
        } else {
            alreadyReserved = reservationRepository.existsOverlappingReservationExcludingId(
                    equipment.getId(),
                    ReservationStatus.CONFIRMED,
                    request.startDate(),
                    request.endDate(),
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
}
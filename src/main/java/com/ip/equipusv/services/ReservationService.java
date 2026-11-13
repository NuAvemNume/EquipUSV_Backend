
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
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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
    public ReservationResponse createReservation(ReservationRequest request) {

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

        User user = getUser(request.userId());
        Equipment equipment = getEquipment(request.equipmentId());

        if (equipment.getStatus() != EquipmentStatus.AVAILABLE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is not available"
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

        boolean alreadyReserved =
                reservationRepository
                        .existsByEquipmentIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                equipment.getId(),
                                ReservationStatus.CONFIRMED,
                                request.endDate(),
                                request.startDate()
                        );

        if (alreadyReserved) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Equipment is already reserved for this period"
            );
        }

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

    public ReservationResponse getReservationById(UUID id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Reservation not found with id " + id));

        return reservationMapper.toResponse(reservation);
    }

    public List<ReservationResponse> getReservationsByUserId(UUID userId) {
        return reservationRepository.findByUserId(userId)
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public List<ReservationResponse> getReservationsByEquipmentId(UUID equipmentId) {
        return reservationRepository.findByEquipmentId(equipmentId)
                .stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public ReservationResponse updateReservation(UUID id, ReservationRequest request) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Reservation not found with id " + id));
        reservationMapper.updateEntity(request, reservation);
        reservation.setUser(getUser(request.userId()));
        reservation.setEquipment(getEquipment(request.equipmentId()));
        return reservationMapper.toResponse(reservationRepository.save(reservation));
    }

    public void deleteReservation(UUID id) {
        if (!reservationRepository.existsById(id)) {
            throw new RuntimeException(
                    "Reservation not found with id " + id);
        }
        reservationRepository.deleteById(id);
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id " + userId));
    }

    private Equipment getEquipment(UUID equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new RuntimeException("Equipment not found with id " + equipmentId));
    }
}

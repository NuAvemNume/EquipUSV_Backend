
package com.ip.equipusv.services;


import com.ip.equipusv.dto.request.ReservationRequest;
import com.ip.equipusv.dto.response.ReservationResponse;
import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.mappers.ReservationMapper;
import com.ip.equipusv.repositories.ReservationRepository;
import com.ip.equipusv.repositories.UserRepository;
import com.ip.equipusv.repositories.EquipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;
    private final ReservationMapper reservationMapper;

    public ReservationResponse createReservation(ReservationRequest request) {
        Reservation reservation = reservationMapper.toEntity(request);
        reservation.setUser(
                userRepository.findById(request.userId())
                        .orElseThrow(() -> new RuntimeException("User not found"))
        );
        reservation.setEquipment(
                equipmentRepository.findById(request.equipmentId())
                        .orElseThrow(() -> new RuntimeException("Equipment not found"))
        );
        return reservationMapper.toResponse(
                reservationRepository.save(reservation));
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
        reservation.setUser(
                userRepository.findById(request.userId())
                        .orElseThrow(() -> new RuntimeException("User not found"))
        );
        reservation.setEquipment(
                equipmentRepository.findById(request.equipmentId())
                        .orElseThrow(() -> new RuntimeException("Equipment not found"))
        );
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

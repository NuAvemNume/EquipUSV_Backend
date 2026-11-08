package com.ip.equipusv.services;

import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.repositories.ReservationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;

    public ReservationService(ReservationRepository reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    // CREATE
    public Reservation createReservation(Reservation reservation) {
        // You could add validation here (e.g., checking if start date is before end date, or if equipment is available)
        return reservationRepository.save(reservation);
    }

    // READ (All)
    public List<Reservation> getAllReservations() {
        return reservationRepository.findAll();
    }

    // READ (By ID)
    public Optional<Reservation> getReservationById(UUID id) {
        return reservationRepository.findById(id);
    }

    // READ (By User ID)
    public List<Reservation> getReservationsByUserId(UUID userId) {
        return reservationRepository.findByUserId(userId);
    }

    // READ (By Equipment ID)
    public List<Reservation> getReservationsByEquipmentId(UUID equipmentId) {
        return reservationRepository.findByEquipmentId(equipmentId);
    }

    // UPDATE
    public Reservation updateReservation(UUID id, Reservation updatedDetails) {
        return reservationRepository.findById(id).map(existingReservation -> {
            existingReservation.setStartDate(updatedDetails.getStartDate());
            existingReservation.setEndDate(updatedDetails.getEndDate());
            existingReservation.setStatus(updatedDetails.getStatus());
            existingReservation.setUser(updatedDetails.getUser());
            existingReservation.setEquipment(updatedDetails.getEquipment());
            return reservationRepository.save(existingReservation);
        }).orElseThrow(() -> new RuntimeException("Reservation not found with id " + id));
    }

    // DELETE
    public void deleteReservation(UUID id) {
        if (!reservationRepository.existsById(id)) {
            throw new RuntimeException("Reservation not found with id " + id);
        }
        reservationRepository.deleteById(id);
    }
}
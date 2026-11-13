package com.ip.equipusv.repositories;

import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    List<Reservation> findByUserId(UUID userId);

    List<Reservation> findByUserIdAndStatusIn(
            UUID userId,
            List<ReservationStatus> statuses
    );

    List<Reservation> findByEquipmentId(UUID equipmentId);

    List<Reservation> findByStatus(ReservationStatus status);

    boolean existsByEquipmentIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            UUID equipmentId,
            ReservationStatus status,
            LocalDate requestedEndDate,
            LocalDate requestedStartDate
    );

    boolean existsByEquipmentIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualAndIdNot(
            UUID equipmentId,
            ReservationStatus status,
            LocalDate requestedEndDate,
            LocalDate requestedStartDate,
            UUID reservationId
    );
}
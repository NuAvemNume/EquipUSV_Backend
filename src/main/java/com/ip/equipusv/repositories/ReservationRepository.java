package com.ip.equipusv.repositories;

import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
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

    @Query("""
        SELECT COUNT(r) > 0 FROM Reservation r
        WHERE r.equipment.id = :equipmentId
          AND r.status = :status
          AND r.endDate <= :now
    """)
    boolean existsOverdueReservation(
            @Param("equipmentId") UUID equipmentId,
            @Param("status") ReservationStatus status,
            @Param("now") LocalDateTime now
    );

    @Query("""
        SELECT COUNT(r) > 0 FROM Reservation r
        WHERE r.equipment.id = :equipmentId
          AND r.status = :status
          AND r.endDate <= :now
          AND r.id <> :reservationId
    """)
    boolean existsOverdueReservationExcludingId(
            @Param("equipmentId") UUID equipmentId,
            @Param("status") ReservationStatus status,
            @Param("now") LocalDateTime now,
            @Param("reservationId") UUID reservationId
    );

    @Query("""
        SELECT COUNT(r) > 0 FROM Reservation r
        WHERE r.equipment.id = :equipmentId
          AND r.status = :status
          AND r.startDate < :requestedEndDate
          AND r.endDate > :requestedStartDate
    """)
    boolean existsOverlappingReservation(
            @Param("equipmentId") UUID equipmentId,
            @Param("status") ReservationStatus status,
            @Param("requestedStartDate") LocalDateTime requestedStartDate,
            @Param("requestedEndDate") LocalDateTime requestedEndDate
    );

    @Query("""
        SELECT COUNT(r) > 0 FROM Reservation r
        WHERE r.equipment.id = :equipmentId
          AND r.status = :status
          AND r.startDate < :requestedEndDate
          AND r.endDate > :requestedStartDate
          AND r.id <> :reservationId
    """)
    boolean existsOverlappingReservationExcludingId(
            @Param("equipmentId") UUID equipmentId,
            @Param("status") ReservationStatus status,
            @Param("requestedStartDate") LocalDateTime requestedStartDate,
            @Param("requestedEndDate") LocalDateTime requestedEndDate,
            @Param("reservationId") UUID reservationId
    );
}

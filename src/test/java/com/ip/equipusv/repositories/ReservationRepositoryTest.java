
package com.ip.equipusv.repositories;

import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.entity.Reservation;
import com.ip.equipusv.entity.User;
import com.ip.equipusv.enums.EquipmentCategory;
import com.ip.equipusv.enums.EquipmentStatus;
import com.ip.equipusv.enums.ReservationStatus;
import com.ip.equipusv.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ReservationRepositoryTest {

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EquipmentRepository equipmentRepository;

    private User user;
    private Equipment equipment;
    private LocalDateTime startDate;
    private LocalDateTime endDate;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPassword("password123");
        user.setRole(Role.USER);
        user = userRepository.save(user);

        equipment = new Equipment();
        equipment.setName("Test Laptop");
        equipment.setDescription("Laptop used for repository tests");
        equipment.setCategory(EquipmentCategory.COMPUTERS);
        equipment.setStatus(EquipmentStatus.AVAILABLE);
        equipment.setMaxBorrowDays(14);
        equipment = equipmentRepository.save(equipment);

        startDate = LocalDateTime.of(2030, 1, 10, 0, 0);
        endDate = LocalDateTime.of(2030, 1, 15, 0, 0);
    }

    private Reservation createReservation(
            ReservationStatus status,
            LocalDateTime start,
            LocalDateTime end
    ) {
        Reservation reservation = new Reservation();
        reservation.setUser(user);
        reservation.setEquipment(equipment);
        reservation.setStatus(status);
        reservation.setStartDate(start);
        reservation.setEndDate(end);

        return reservationRepository.saveAndFlush(reservation);
    }

    @Test
    void findByUserId_shouldReturnOnlyUserReservations() {
        createReservation(ReservationStatus.CONFIRMED, startDate, endDate);

        List<Reservation> reservations =
                reservationRepository.findByUserId(user.getId());

        assertThat(reservations).hasSize(1);
        assertThat(reservations.get(0).getUser().getId())
                .isEqualTo(user.getId());
    }

    @Test
    void findByUserIdAndStatusIn_shouldReturnOnlyMatchingStatuses() {
        createReservation(ReservationStatus.CONFIRMED, startDate, endDate);
        createReservation(
                ReservationStatus.CANCELLED,
                startDate.plusDays(10),
                endDate.plusDays(10)
        );

        List<Reservation> reservations =
                reservationRepository.findByUserIdAndStatusIn(
                        user.getId(),
                        List.of(ReservationStatus.CANCELLED)
                );

        assertThat(reservations).hasSize(1);
        assertThat(reservations.get(0).getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void findByEquipmentId_shouldReturnEquipmentReservations() {
        createReservation(ReservationStatus.CONFIRMED, startDate, endDate);

        List<Reservation> reservations =
                reservationRepository.findByEquipmentId(equipment.getId());

        assertThat(reservations).hasSize(1);
        assertThat(reservations.get(0).getEquipment().getId())
                .isEqualTo(equipment.getId());
    }

    @Test
    void findByStatus_shouldReturnOnlyMatchingReservations() {
        createReservation(ReservationStatus.CONFIRMED, startDate, endDate);
        createReservation(
                ReservationStatus.COMPLETED,
                startDate.plusDays(10),
                endDate.plusDays(10)
        );

        List<Reservation> reservations =
                reservationRepository.findByStatus(ReservationStatus.CONFIRMED);

        assertThat(reservations).hasSize(1);
        assertThat(reservations.get(0).getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void existsOverdueReservation_shouldReturnTrueWhenConfirmedReservationIsOverdue() {
        LocalDateTime now = LocalDateTime.now();

        createReservation(
                ReservationStatus.CONFIRMED,
                now.minusDays(5),
                now.minusDays(1)
        );

        boolean result = reservationRepository.existsOverdueReservation(
                equipment.getId(),
                ReservationStatus.CONFIRMED,
                now
        );

        assertThat(result).isTrue();
    }

    @Test
    void existsOverdueReservation_shouldReturnFalseWhenReservationIsNotOverdue() {
        LocalDateTime now = LocalDateTime.now();

        createReservation(
                ReservationStatus.CONFIRMED,
                now.plusDays(1),
                now.plusDays(3)
        );

        boolean result = reservationRepository.existsOverdueReservation(
                equipment.getId(),
                ReservationStatus.CONFIRMED,
                now
        );

        assertThat(result).isFalse();
    }

    @Test
    void existsOverdueReservationExcludingId_shouldIgnoreSpecifiedReservation() {
        LocalDateTime now = LocalDateTime.now();

        Reservation reservation = createReservation(
                ReservationStatus.CONFIRMED,
                now.minusDays(5),
                now.minusDays(1)
        );

        boolean result = reservationRepository.existsOverdueReservationExcludingId(
                equipment.getId(),
                ReservationStatus.CONFIRMED,
                now,
                reservation.getId()
        );

        assertThat(result).isFalse();
    }

    @Test
    void existsOverlappingReservation_shouldReturnTrueWhenPeriodsOverlap() {
        createReservation(
                ReservationStatus.CONFIRMED,
                LocalDateTime.of(2030, 1, 12, 0, 0),
                LocalDateTime.of(2030, 1, 14, 0, 0)
        );

        boolean result = reservationRepository.existsOverlappingReservation(
                equipment.getId(),
                ReservationStatus.CONFIRMED,
                startDate,
                endDate
        );

        assertThat(result).isTrue();
    }

    @Test
    void existsOverlappingReservation_shouldReturnFalseWhenPeriodsAreAdjacent() {
        createReservation(
                ReservationStatus.CONFIRMED,
                LocalDateTime.of(2030, 1, 15, 0, 0),
                LocalDateTime.of(2030, 1, 17, 0, 0)
        );

        boolean result = reservationRepository.existsOverlappingReservation(
                equipment.getId(),
                ReservationStatus.CONFIRMED,
                startDate,
                endDate
        );

        assertThat(result).isFalse();
    }

    @Test
    void existsOverlappingReservationExcludingId_shouldIgnoreSpecifiedReservation() {
        Reservation reservation = createReservation(
                ReservationStatus.CONFIRMED,
                LocalDateTime.of(2030, 1, 12, 0, 0),
                LocalDateTime.of(2030, 1, 14, 0, 0)
        );

        boolean result =
                reservationRepository.existsOverlappingReservationExcludingId(
                        equipment.getId(),
                        ReservationStatus.CONFIRMED,
                        startDate,
                        endDate,
                        reservation.getId()
                );

        assertThat(result).isFalse();
    }
}

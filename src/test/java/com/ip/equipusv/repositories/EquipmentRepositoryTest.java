
package com.ip.equipusv.repositories;

import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.enums.EquipmentCategory;
import com.ip.equipusv.enums.EquipmentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class EquipmentRepositoryTest {

    @Autowired
    private EquipmentRepository equipmentRepository;

    private Equipment equipment;

    @BeforeEach
    void setUp() {
        equipment = new Equipment();
        equipment.setName("Test Laptop");
        equipment.setDescription("Laptop used for repository tests");
        equipment.setCategory(EquipmentCategory.COMPUTERS);
        equipment.setStatus(EquipmentStatus.AVAILABLE);
        equipment.setMaxBorrowDays(14);

        equipmentRepository.save(equipment);
    }

    @Test
    void findByCategory_shouldReturnOnlyEquipmentWithMatchingCategory() {
        Equipment peripheral = new Equipment();
        peripheral.setName("Test Mouse");
        peripheral.setDescription("Wireless mouse");
        peripheral.setCategory(EquipmentCategory.PERIPHERALS);
        peripheral.setStatus(EquipmentStatus.AVAILABLE);
        peripheral.setMaxBorrowDays(14);

        equipmentRepository.save(peripheral);

        List<Equipment> result =
                equipmentRepository.findByCategory(EquipmentCategory.COMPUTERS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCategory())
                .isEqualTo(EquipmentCategory.COMPUTERS);
    }

    @Test
    void findByStatus_shouldReturnOnlyEquipmentWithMatchingStatus() {
        equipment.setStatus(EquipmentStatus.BORROWED);
        equipmentRepository.save(equipment);

        Equipment availableEquipment = new Equipment();
        availableEquipment.setName("Test Keyboard");
        availableEquipment.setDescription("Mechanical keyboard");
        availableEquipment.setCategory(EquipmentCategory.PERIPHERALS);
        availableEquipment.setStatus(EquipmentStatus.AVAILABLE);
        availableEquipment.setMaxBorrowDays(14);

        equipmentRepository.save(availableEquipment);

        List<Equipment> result =
                equipmentRepository.findByStatus(EquipmentStatus.AVAILABLE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus())
                .isEqualTo(EquipmentStatus.AVAILABLE);
    }

    @Test
    void findByIdForUpdate_shouldReturnEquipmentWhenIdExists() {
        Optional<Equipment> result =
                equipmentRepository.findByIdForUpdate(equipment.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Test Laptop");
    }

    @Test
    void findByIdForUpdate_shouldReturnEmptyWhenIdDoesNotExist() {
        Optional<Equipment> result =
                equipmentRepository.findByIdForUpdate(
                        java.util.UUID.randomUUID()
                );

        assertThat(result).isEmpty();
    }
}

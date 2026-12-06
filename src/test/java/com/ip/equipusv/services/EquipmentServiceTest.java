
package com.ip.equipusv.services;

import com.ip.equipusv.dto.request.EquipmentBatchRequest;
import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.enums.EquipmentCategory;
import com.ip.equipusv.enums.EquipmentStatus;
import com.ip.equipusv.repositories.EquipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @InjectMocks
    private EquipmentService equipmentService;

    private Equipment equipment;
    private UUID equipmentId;

    @BeforeEach
    void setUp() {
        equipmentId = UUID.randomUUID();

        equipment = new Equipment();
        equipment.setName("Test Laptop");
        equipment.setDescription("Laptop used for tests");
        equipment.setCategory(EquipmentCategory.COMPUTERS);
        equipment.setStatus(EquipmentStatus.AVAILABLE);
        equipment.setMaxBorrowDays(14);
    }

    @Test
    void createEquipment_shouldSaveEquipment() {
        when(equipmentRepository.save(equipment)).thenReturn(equipment);

        Equipment result = equipmentService.createEquipment(equipment);

        assertThat(result).isEqualTo(equipment);
        verify(equipmentRepository).save(equipment);
    }

    @Test
    void createEquipmentBatch_shouldCreateRequestedNumberOfUnits() {
        EquipmentBatchRequest request = new EquipmentBatchRequest(
                "Test Laptop",
                "Laptop used for tests",
                EquipmentCategory.COMPUTERS,
                EquipmentStatus.AVAILABLE,
                14,
                null,
                3
        );
        when(equipmentRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<Equipment> result = equipmentService.createEquipmentBatch(request);

        assertThat(result).hasSize(3);
        assertThat(result).allSatisfy(unit -> {
            assertThat(unit.getName()).isEqualTo("Test Laptop");
            assertThat(unit.getDescription()).isEqualTo("Laptop used for tests");
            assertThat(unit.getCategory()).isEqualTo(EquipmentCategory.COMPUTERS);
            assertThat(unit.getStatus()).isEqualTo(EquipmentStatus.AVAILABLE);
            assertThat(unit.getMaxBorrowDays()).isEqualTo(14);
        });

        verify(equipmentRepository).saveAll(anyList());
    }

    @Test
    void getAllEquipments_shouldReturnAllEquipment() {
        when(equipmentRepository.findAll()).thenReturn(List.of(equipment));

        List<Equipment> result = equipmentService.getAllEquipments();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(equipment);
    }

    @Test
    void getEquipmentById_shouldReturnEquipmentWhenIdExists() {
        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.of(equipment));

        Equipment result = equipmentService.getEquipmentById(equipmentId);

        assertThat(result).isEqualTo(equipment);
    }

    @Test
    void getEquipmentById_shouldThrowNotFoundWhenIdDoesNotExist() {
        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> equipmentService.getEquipmentById(equipmentId))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void updateEquipment_shouldUpdateExistingEquipment() {
        Equipment updatedDetails = new Equipment();
        updatedDetails.setName("Updated Laptop");
        updatedDetails.setDescription("Updated description");
        updatedDetails.setCategory(EquipmentCategory.ELECTRONICS);
        updatedDetails.setStatus(EquipmentStatus.BORROWED);
        updatedDetails.setMaxBorrowDays(7);

        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.of(equipment));
        when(equipmentRepository.save(any(Equipment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Equipment result = equipmentService.updateEquipment(equipmentId, updatedDetails);

        assertThat(result.getName()).isEqualTo("Updated Laptop");
        assertThat(result.getDescription()).isEqualTo("Updated description");
        assertThat(result.getCategory()).isEqualTo(EquipmentCategory.ELECTRONICS);
        assertThat(result.getStatus()).isEqualTo(EquipmentStatus.BORROWED);
        assertThat(result.getMaxBorrowDays()).isEqualTo(7);

        verify(equipmentRepository).save(equipment);
    }

    @Test
    void updateEquipment_shouldThrowNotFoundWhenIdDoesNotExist() {
        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                equipmentService.updateEquipment(equipmentId, equipment))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);

        verify(equipmentRepository, never()).save(any(Equipment.class));
    }

    @Test
    void deleteEquipment_shouldDeleteWhenIdExists() {
        when(equipmentRepository.existsById(equipmentId)).thenReturn(true);

        equipmentService.deleteEquipment(equipmentId);

        verify(equipmentRepository).deleteById(equipmentId);
    }

    @Test
    void deleteEquipment_shouldThrowNotFoundWhenIdDoesNotExist() {
        when(equipmentRepository.existsById(equipmentId)).thenReturn(false);

        assertThatThrownBy(() -> equipmentService.deleteEquipment(equipmentId))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);

        verify(equipmentRepository, never()).deleteById(equipmentId);
    }
}

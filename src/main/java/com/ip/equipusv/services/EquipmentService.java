package com.ip.equipusv.services;

import com.ip.equipusv.dto.request.EquipmentBatchRequest;
import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.repositories.EquipmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    public Equipment createEquipment(Equipment equipment) {
        return equipmentRepository.save(equipment);
    }

    @Transactional
    public List<Equipment> createEquipmentBatch(EquipmentBatchRequest request) {
        List<Equipment> units = new ArrayList<>(request.quantity());
        for (int index = 0; index < request.quantity(); index++) {
            Equipment equipment = new Equipment();
            equipment.setName(request.name());
            equipment.setDescription(request.description());
            equipment.setCategory(request.category());
            equipment.setStatus(request.status());
            equipment.setMaxBorrowDays(request.maxBorrowDays());
            equipment.setImageData(request.imageData());
            units.add(equipment);
        }
        return equipmentRepository.saveAll(units);
    }

    public List<Equipment> getAllEquipments() {
        return equipmentRepository.findAll();
    }

    public Equipment getEquipmentById(UUID id) {
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment not found with id " + id));
    }

    public Equipment updateEquipment(UUID id, Equipment updatedDetails) {
        return equipmentRepository.findById(id).map(existingEquipment -> {
            existingEquipment.setName(updatedDetails.getName());
            existingEquipment.setDescription(updatedDetails.getDescription());
            existingEquipment.setCategory(updatedDetails.getCategory());
            existingEquipment.setStatus(updatedDetails.getStatus());
            existingEquipment.setMaxBorrowDays(updatedDetails.getMaxBorrowDays());
            existingEquipment.setImageData(updatedDetails.getImageData());
            return equipmentRepository.save(existingEquipment);
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment not found."));
    }

    public void deleteEquipment(UUID id) {
        if (!equipmentRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment not found.");
        }
        equipmentRepository.deleteById(id);
    }
}

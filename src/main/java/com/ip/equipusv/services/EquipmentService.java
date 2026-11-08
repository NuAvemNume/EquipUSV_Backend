package com.ip.equipusv.services;

import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.repositories.EquipmentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    // CREATE
    public Equipment createEquipment(Equipment equipment) {
        return equipmentRepository.save(equipment);
    }

    // READ (All)
    public List<Equipment> getAllEquipments() {
        return equipmentRepository.findAll();
    }

    // READ (By ID)
    public Optional<Equipment> getEquipmentById(UUID id) {
        return equipmentRepository.findById(id);
    }

    // UPDATE
    public Equipment updateEquipment(UUID id, Equipment updatedDetails) {
        return equipmentRepository.findById(id).map(existingEquipment -> {
            existingEquipment.setName(updatedDetails.getName());
            existingEquipment.setDescription(updatedDetails.getDescription());
            existingEquipment.setCategory(updatedDetails.getCategory());
            existingEquipment.setStatus(updatedDetails.getStatus());
            return equipmentRepository.save(existingEquipment);
        }).orElseThrow(() -> new RuntimeException("Equipment not found with id " + id));
    }

    // DELETE
    public void deleteEquipment(UUID id) {
        if (!equipmentRepository.existsById(id)) {
            throw new RuntimeException("Equipment not found with id " + id);
        }
        equipmentRepository.deleteById(id);
    }
}
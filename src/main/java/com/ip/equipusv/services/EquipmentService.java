package com.ip.equipusv.services;

import com.ip.equipusv.entity.Equipment;
import com.ip.equipusv.repositories.EquipmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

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

    public List<Equipment> getAllEquipments() {
        return equipmentRepository.findAll();
    }

    public Equipment updateEquipment(UUID id, Equipment updatedDetails) {
        return equipmentRepository.findById(id).map(existingEquipment -> {
            existingEquipment.setName(updatedDetails.getName());
            existingEquipment.setDescription(updatedDetails.getDescription());
            existingEquipment.setCategory(updatedDetails.getCategory());
            existingEquipment.setStatus(updatedDetails.getStatus());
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

package com.ip.equipusv.mappers;

import com.ip.equipusv.dto.request.ReservationRequest;
import com.ip.equipusv.dto.response.ReservationResponse;
import com.ip.equipusv.entity.Reservation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface ReservationMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "equipment", ignore = true)
    @Mapping(target = "gdprAgreementVersion", ignore = true)
    @Mapping(target = "gdprAcceptedAt", ignore = true)
    Reservation toEntity(ReservationRequest request);

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "borrowerName", source = "user.name")
    @Mapping(target = "equipmentId", source = "equipment.id")
    @Mapping(target = "equipmentName", source = "equipment.name")
    ReservationResponse toResponse(Reservation reservation);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "equipment", ignore = true)
    @Mapping(target = "gdprAgreementVersion", ignore = true)
    @Mapping(target = "gdprAcceptedAt", ignore = true)
    void updateEntity(ReservationRequest request, @MappingTarget Reservation reservation);
}
package com.ip.equipusv.mappers;

import com.ip.equipusv.dto.request.ReservationRequest;
import com.ip.equipusv.dto.response.ReservationResponse;
import com.ip.equipusv.entity.Reservation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface ReservationMapper {

    @Mapping(target = "user.id", source = "userId")
    @Mapping(target = "equipment.id", source = "equipmentId")
    Reservation toEntity(ReservationRequest request);

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "equipmentId", source = "equipment.id")
    ReservationResponse toResponse(Reservation reservation);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user.id", source = "userId")
    @Mapping(target = "equipment.id", source = "equipmentId")
    void updateEntity(ReservationRequest request, @MappingTarget Reservation reservation);
}
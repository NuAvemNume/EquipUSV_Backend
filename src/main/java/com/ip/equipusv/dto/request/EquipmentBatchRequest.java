package com.ip.equipusv.dto.request;

import com.ip.equipusv.enums.EquipmentCategory;
import com.ip.equipusv.enums.EquipmentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EquipmentBatchRequest(
        @NotBlank
        @Size(min = 2, max = 100)
        String name,

        @Size(max = 1000)
        String description,

        @NotNull
        EquipmentCategory category,

        @NotNull
        EquipmentStatus status,

        @NotNull
        @Min(1)
        @Max(14)
        Integer maxBorrowDays,

        @Size(max = 2_000_000)
        String imageData,

        @NotNull
        @Min(1)
        @Max(100)
        Integer quantity
) {
}

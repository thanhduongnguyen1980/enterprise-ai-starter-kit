package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.DeskEntity;
import java.util.UUID;

public record DeskDetailResponse(
        UUID deskId,
        String code,
        String name,
        String legalEntityCode,
        String status
) {
    public static DeskDetailResponse from(DeskEntity desk) {
        return new DeskDetailResponse(
                desk.getDeskId(),
                desk.getCode(),
                desk.getName(),
                desk.getLegalEntityCode(),
                desk.getStatus()
        );
    }
}

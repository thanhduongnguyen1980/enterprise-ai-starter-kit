package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.UserSortField;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.util.UUID;

public record UserSearchCriteria(
        String query,
        String username,
        String email,
        UserStatus status,
        String roleCode,
        UUID deskId,
        UserSortField sortBy,
        boolean ascending,
        int page,
        int size
) {
}

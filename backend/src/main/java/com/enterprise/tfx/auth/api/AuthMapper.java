package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.AuthTokenResult;
import com.enterprise.tfx.auth.application.UserProfileView;
import com.enterprise.tfx.auth.application.UserSessionView;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public LoginResponse toLoginResponse(AuthTokenResult result) {
        return new LoginResponse(
                result.accessToken(),
                "Bearer",
                result.expiresInSeconds(),
                toUserProfileResponse(result.user())
        );
    }

    public UserProfileResponse toUserProfileResponse(UserProfileView profile) {
        List<DeskSummaryResponse> desks = profile.desks().stream()
                .map(d -> new DeskSummaryResponse(d.deskId(), d.code(), d.name()))
                .toList();
        return new UserProfileResponse(
                profile.userId(),
                profile.username(),
                profile.fullName(),
                profile.roles(),
                profile.authorities(),
                desks
        );
    }

    public UserSessionResponse toUserSessionResponse(UserSessionView session) {
        return new UserSessionResponse(
                session.sessionId(),
                session.status().name(),
                session.issuedAtUtc(),
                session.expiresAtUtc(),
                session.clientIpMasked(),
                session.userAgentSummary(),
                session.current()
        );
    }
}

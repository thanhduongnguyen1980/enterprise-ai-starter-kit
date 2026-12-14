package com.enterprise.tfx.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.PageResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class AuditQueryServiceTest {

    @Test
    void searchesAuditEventsAndRejectsInvalidTimeWindowOrPageSize() {
        AuditEventQueryRepository repository = mock(AuditEventQueryRepository.class);
        AuditQueryService service = new AuditQueryService(repository);

        Instant from = Instant.parse("2026-12-15T00:00:00Z");
        Instant to = Instant.parse("2026-12-15T12:00:00Z");

        assertThatThrownBy(() -> service.searchAuditEvents("USER", null, null, null, to, from, 0, 20))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("fromUtc");

        assertThatThrownBy(() -> service.searchAuditEvents("USER", null, null, null, from, to, 0, 101))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("pagination");

        AuditEventEntity entity = new AuditEventEntity(
                UUID.randomUUID(),
                Instant.parse("2026-12-15T04:00:00Z"),
                "admin01",
                "SYSTEM_ADMIN",
                "USER_CREATED",
                "USER",
                "u-1",
                "SUCCESS",
                "trace-1",
                Map.of("username", "trader_new")
        );
        when(repository.search(eq("USER"), eq("u-1"), any(), any(), eq(from), eq(to), eq(PageRequest.of(0, 20))))
                .thenReturn(new PageImpl<>(List.of(entity), PageRequest.of(0, 20), 1L));

        PageResponse<AuditEventResponse> page = service.searchAuditEvents("USER", "u-1", null, null, from, to, 0, 20);
        assertThat(page.totalElements()).isEqualTo(1L);
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).action()).isEqualTo("USER_CREATED");
    }
}

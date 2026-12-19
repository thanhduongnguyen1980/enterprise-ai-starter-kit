package com.enterprise.tfx;

import static org.assertj.core.api.Assertions.assertThat;

import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.DeskRepository;
import com.enterprise.tfx.limit.infrastructure.CounterpartyLimitRepository;
import com.enterprise.tfx.limit.infrastructure.LimitBreachEventRepository;
import com.enterprise.tfx.limit.infrastructure.LimitUtilizationRepository;
import com.enterprise.tfx.auth.infrastructure.PermissionRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.idempotency.IdempotencyRecordRepository;
import com.enterprise.tfx.common.outbox.OutboxEventRepository;
import com.enterprise.tfx.fxdeal.infrastructure.ContractualCashflowRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealLegRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealRepository;
import com.enterprise.tfx.fxdeal.infrastructure.TradeEventRepository;
import com.enterprise.tfx.referencedata.infrastructure.BookRepository;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyPairRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyRepository;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepository;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Verifies JPQL query hygiene across Spring Data repositories without requiring a live database:
 * - Zero hardcoded fully-qualified package names in JPQL (safe enum/package refactoring)
 * - Every named JPQL parameter (:name) matches an explicit @Param("name") method parameter
 * - Convenience default methods delegate with the expected enum constants
 */
class RepositoryJpqlContractTest {

    private static final Pattern NAMED_PARAM_PATTERN = Pattern.compile(":([a-zA-Z][a-zA-Z0-9_]*)");

    @Test
    void allRepositoryJpqlQueriesAvoidHardcodedPackageNamesAndBindAllNamedParameters() {
        List<Class<?>> repositories = List.of(
                UserRepository.class,
                UserSessionRepository.class,
                RoleRepository.class,
                PermissionRepository.class,
                DeskRepository.class,
                IdempotencyRecordRepository.class,
                OutboxEventRepository.class,
                CurrencyRepository.class,
                CurrencyPairRepository.class,
                BookRepository.class,
                CounterpartyRepository.class,
                HolidayCalendarRepository.class,
                FxDealRepository.class,
                FxDealLegRepository.class,
                ContractualCashflowRepository.class,
                TradeEventRepository.class,
                CounterpartyLimitRepository.class,
                LimitUtilizationRepository.class,
                LimitBreachEventRepository.class
        );

        int inspectedQueries = 0;
        for (Class<?> repo : repositories) {
            for (Method method : repo.getDeclaredMethods()) {
                Query query = method.getAnnotation(Query.class);
                if (query == null) {
                    continue;
                }
                inspectedQueries++;
                String jpql = query.value();
                assertThat(jpql)
                        .as("JPQL on %s#%s must not hardcode com.enterprise.tfx package names", repo.getSimpleName(), method.getName())
                        .doesNotContain("com.enterprise.tfx.");

                Set<String> declaredParams = new HashSet<>();
                for (Parameter param : method.getParameters()) {
                    Param paramAnnotation = param.getAnnotation(Param.class);
                    if (paramAnnotation != null) {
                        declaredParams.add(paramAnnotation.value());
                    }
                }

                Matcher matcher = NAMED_PARAM_PATTERN.matcher(jpql);
                Set<String> referencedParams = new HashSet<>();
                while (matcher.find()) {
                    referencedParams.add(matcher.group(1));
                }

                assertThat(referencedParams)
                        .as("Named JPQL params on %s#%s must all be bound via @Param", repo.getSimpleName(), method.getName())
                        .isSubsetOf(declaredParams);
            }
        }

        assertThat(inspectedQueries).isGreaterThanOrEqualTo(5);
    }

    @Test
    void repositoryDefaultConvenienceMethodsDelegateWithActiveEnumConstants() {
        UserRepository userRepo = Mockito.mock(UserRepository.class, Mockito.CALLS_REAL_METHODS);
        Mockito.doReturn(2L).when(userRepo).countUsersByRoleCodeAndStatus("SYSTEM_ADMIN", UserStatus.ACTIVE);
        assertThat(userRepo.countActiveUsersByRoleCode("SYSTEM_ADMIN")).isEqualTo(2L);
        Mockito.verify(userRepo).countUsersByRoleCodeAndStatus("SYSTEM_ADMIN", UserStatus.ACTIVE);

        UserSessionRepository sessionRepo = Mockito.mock(UserSessionRepository.class, Mockito.CALLS_REAL_METHODS);
        UUID sessionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-16T00:00:00Z");

        Mockito.doReturn(true)
                .when(sessionRepo)
                .existsSessionForUserWithStatus(sessionId, SessionStatus.ACTIVE, UserStatus.ACTIVE, now);
        assertThat(sessionRepo.existsActiveSessionForActiveUser(sessionId, now)).isTrue();

        Mockito.doReturn(3L)
                .when(sessionRepo)
                .countSessionsByUserIdAndStatus(userId, SessionStatus.ACTIVE, now);
        assertThat(sessionRepo.countActiveSessionsByUserId(userId, now)).isEqualTo(3L);
    }
}

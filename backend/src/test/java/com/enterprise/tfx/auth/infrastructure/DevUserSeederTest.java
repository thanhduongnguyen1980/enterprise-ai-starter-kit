package com.enterprise.tfx.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

class DevUserSeederTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-14T08:00:00Z");
    private static final String RAW_PASSWORD = "Synthetic#2026Login!";

    @Test
    void seedsNineSyntheticUsersWithOneEncodedPasswordAndExpectedAssociations() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        DeskRepository deskRepository = mock(DeskRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(userRepository.existsByUsernameIgnoreCase(anyString())).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn("encoded-password");
        when(roleRepository.findByCode(anyString())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return Optional.of(new RoleEntity(UUID.randomUUID(), code, code));
        });
        when(deskRepository.findByCode(anyString())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return Optional.of(new DeskEntity(UUID.randomUUID(), code, code, "TFX", "ACTIVE", FIXED_NOW));
        });

        DevUserSeeder seeder = new DevUserSeeder(
                authProperties(RAW_PASSWORD),
                userRepository,
                roleRepository,
                deskRepository,
                passwordEncoder,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        seeder.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository, times(9)).save(userCaptor.capture());
        List<UserEntity> savedUsers = userCaptor.getAllValues();
        assertThat(savedUsers).extracting(UserEntity::getUsername).containsExactly(
                "trader_hcm01",
                "trader_hcm02",
                "supervisor_hcm01",
                "trader_hn01",
                "supervisor_hn01",
                "risk_mo01",
                "bo_ops01",
                "auditor01",
                "admin01"
        );
        assertThat(savedUsers).allSatisfy(user -> {
            assertThat(user.getPasswordHash()).isEqualTo("encoded-password");
            assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
            assertThat(user.getRoles()).hasSize(1);
        });
        assertThat(savedUsers.subList(0, 5)).allSatisfy(user -> assertThat(user.getDesks()).hasSize(1));
        assertThat(savedUsers.subList(5, 9)).allSatisfy(user -> assertThat(user.getDesks()).isEmpty());
        verify(passwordEncoder).encode(RAW_PASSWORD);
        verify(roleRepository, times(9)).findByCode(anyString());
        verify(deskRepository, times(5)).findByCode(anyString());
    }

    @Test
    void rejectsInvalidPasswordBeforeAccessingRepositoriesOrEncoder() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        DeskRepository deskRepository = mock(DeskRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        DevUserSeeder seeder = new DevUserSeeder(
                authProperties(""),
                userRepository,
                roleRepository,
                deskRepository,
                passwordEncoder,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TFX_DEV_SEED_PASSWORD");

        verifyNoInteractions(userRepository, roleRepository, deskRepository, passwordEncoder);
    }

    @Test
    void skipsExistingUsersWithoutResolvingTheirRolesOrDesks() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        DeskRepository deskRepository = mock(DeskRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(userRepository.existsByUsernameIgnoreCase(anyString())).thenReturn(true);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn("encoded-password");
        DevUserSeeder seeder = new DevUserSeeder(
                authProperties(RAW_PASSWORD),
                userRepository,
                roleRepository,
                deskRepository,
                passwordEncoder,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        seeder.run(new DefaultApplicationArguments(new String[0]));

        verify(userRepository, times(9)).existsByUsernameIgnoreCase(anyString());
        verify(userRepository, never()).save(any(UserEntity.class));
        verifyNoInteractions(roleRepository, deskRepository);
    }

    private static AuthProperties authProperties(String password) {
        return new AuthProperties(
                null,
                null,
                null,
                null,
                0,
                null,
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                new AuthProperties.DevSeedProperties(true, password)
        );
    }
}

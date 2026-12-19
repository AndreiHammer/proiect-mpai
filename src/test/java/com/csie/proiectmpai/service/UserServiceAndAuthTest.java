package com.csie.proiectmpai.service;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.dto.UserSummaryDto;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.form.RegistrationForm;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.utils.PaginationUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceAndAuthTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private UserService userService;
    private CustomUserDetailsService customUserDetailsService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(userRepository, passwordEncoder);
        customUserDetailsService = new CustomUserDetailsService(userRepository);
    }

    @Test
    void registerCustomerEncodesPasswordNormalizesEmailAndAssignsCustomerRole() {
        RegistrationForm form = RegistrationForm.builder()
                .username("  john_doe  ")
                .email("  John.Doe@Example.COM ")
                .fullName("  John Doe  ")
                .password("secret123")
                .confirmPassword("secret123")
                .build();

        when(userRepository.existsByUsernameIgnoreCase("john_doe")).thenReturn(false);
        when(userRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        User saved = userService.registerCustomer(form);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User persisted = captor.getValue();

        assertThat(saved.getId()).isEqualTo(42L);
        assertThat(persisted.getUsername()).isEqualTo("john_doe");
        assertThat(persisted.getEmail()).isEqualTo("john.doe@example.com");
        assertThat(persisted.getFullName()).isEqualTo("John Doe");
        assertThat(persisted.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(persisted.isEnabled()).isTrue();
        assertThat(persisted.getPasswordHash()).isNotEqualTo("secret123");
        assertThat(passwordEncoder.matches("secret123", persisted.getPasswordHash())).isTrue();
    }

    @Test
    void registerCustomerRejectsDuplicateUsernameOrEmail() {
        RegistrationForm form = RegistrationForm.builder()
                .username("andreiciocan")
                .email("andrei.ciocan@example.com")
                .fullName("Andrei Ciocan")
                .password("secret123")
                .confirmPassword("secret123")
                .build();

        when(userRepository.existsByUsernameIgnoreCase("andreiciocan")).thenReturn(true);
        assertThatThrownBy(() -> userService.registerCustomer(form))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Username");

        when(userRepository.existsByUsernameIgnoreCase("andreiciocan")).thenReturn(false);
        when(userRepository.existsByEmail("andrei.ciocan@example.com")).thenReturn(true);
        assertThatThrownBy(() -> userService.registerCustomer(form))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Email");

        when(userRepository.existsByEmail("andrei.ciocan@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("unique constraint"));
        assertThatThrownBy(() -> userService.registerCustomer(form))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void loadUserByUsernameReturnsCustomUserDetailsWithRoleAuthority() {
        User admin = User.builder()
                .id(1L)
                .username("admin")
                .email("admin@mpaishop.ro")
                .fullName("Store Administrator")
                .passwordHash("$2a$10$hash")
                .role(UserRole.ADMIN)
                .enabled(true)
                .build();
        when(userRepository.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(admin));

        UserDetails details = customUserDetailsService.loadUserByUsername("  ADMIN  ");

        assertThat(details).isInstanceOf(CustomUserDetails.class);
        CustomUserDetails custom = (CustomUserDetails) details;
        assertThat(custom.getUserId()).isEqualTo(1L);
        assertThat(custom.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(custom.isAdmin()).isTrue();
        assertThat(custom.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void loadUserByUsernameThrowsWhenMissing() {
        when(userRepository.findByUsernameIgnoreCase("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customUserDetailsService.loadUserByUsername("unknown"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void auditAwareResolvesAuthenticatedUsernameAndFallsBackWhenAnonymousOrEmpty() {
        AuditAware auditAware = new AuditAware();
        try {
            SecurityContextHolder.clearContext();
            assertThat(auditAware.getCurrentAuditor()).contains("MPAI_DB_AUDITOR");

            SecurityContextHolder.getContext().setAuthentication(
                    new AnonymousAuthenticationToken(
                            "key",
                            "anonymousUser",
                            List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
            assertThat(auditAware.getCurrentAuditor()).contains("MPAI_DB_AUDITOR");

            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            "andreiciocan",
                            "n/a",
                            List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))));
            assertThat(auditAware.getCurrentAuditor()).contains("andreiciocan");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void getAllCustomersPageableNormalizesPageableAndMapsSummaryDtos() {
        User c1 = User.builder().id(10L).username("alice").fullName("Alice A").email("alice@example.com").build();
        User c2 = User.builder().id(11L).username("bob").fullName("Bob B").email("bob@example.com").build();

        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "id"));
        when(userRepository.findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(c1, c2), inv.getArgument(1), 2));

        Page<UserSummaryDto> page = userService.getAllCustomers(oversizedAndSorted);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(userRepository).findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
        assertThat(page.getContent()).extracting(UserSummaryDto::getUsername)
                .containsExactly("alice", "bob");
    }

    @Test
    void getAllCustomersDropdownBoundsQueryToDropdownLimit() {
        User c1 = User.builder().id(10L).username("alice").fullName("Alice A").email("alice@example.com").build();
        when(userRepository.findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(c1), inv.getArgument(1), 1));

        List<UserSummaryDto> customers = userService.getAllCustomers();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(userRepository).findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue()).isEqualTo(PaginationUtils.dropdownLimit());
        assertThat(customers).extracting(UserSummaryDto::getUsername).containsExactly("alice");
    }
}

package com.travel.user.repository;

import com.travel.user.entity.User;
import com.travel.user.enums.Role;
import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    String ADMIN_ACCOUNT_FILTER = """
            from User u
            where u.deletedAt is null
              and (lower(u.email) like :pattern escape '!' or lower(u.fullName) like :pattern escape '!')
            """;

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByDeletedAtIsNull();

    long countByDeletedAtIsNullAndCreatedAtBetween(Instant since, Instant until);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.email = :email")
    Optional<User> lockByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.googleSubject = :subject")
    Optional<User> lockByGoogleSubject(String subject);

    @Query(value = """
            select u.id as id, u.fullName as fullName, u.email as email, u.role as role,
                   u.lockedAt as lockedAt, u.emailVerifiedAt as emailVerifiedAt,
                   u.sessionVersion as sessionVersion, u.createdAt as createdAt
            """ + ADMIN_ACCOUNT_FILTER + "order by u.createdAt desc, u.id asc",
            countQuery = "select count(u) " + ADMIN_ACCOUNT_FILTER)
    Page<AdminAccountRow> findAdminAccounts(String pattern, Pageable pageable);

    @Query("select count(u) " + ADMIN_ACCOUNT_FILTER)
    long countAdminAccounts(String pattern);

    interface AdminAccountRow {
        UUID getId();

        String getFullName();

        String getEmail();

        Role getRole();

        Instant getLockedAt();

        Instant getEmailVerifiedAt();

        long getSessionVersion();

        Instant getCreatedAt();
    }

    // Avoid loading password hashes for every authenticated request.
    Optional<AuthState> findAuthStateById(UUID id);

    interface AuthState {
        String getEmail();

        Instant getEmailVerifiedAt();

        Instant getDeletedAt();

        Instant getLockedAt();

        com.travel.user.enums.Role getRole();

        long getSessionVersion();
    }
}

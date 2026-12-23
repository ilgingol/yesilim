package com.yesilim.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRole(Role role);

    long countByCreatedAtGreaterThanEqual(java.time.Instant since);

    java.util.List<AppUser> findAllByOrderByCreatedAtDesc();
}

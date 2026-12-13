package com.shiftmate.repository;

import com.shiftmate.domain.Role;
import com.shiftmate.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    List<User> findByRole(Role role);

    List<User> findAllByOrderByCreatedAtDesc();
}

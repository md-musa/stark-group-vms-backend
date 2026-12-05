package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    List<User> findAllByOrderByCreatedAtAsc();
}

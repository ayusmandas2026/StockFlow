package com.stockflow.auth.repository;

import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}

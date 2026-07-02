package com.restaurent.restro.config;

import com.restaurent.restro.entity.Role;
import com.restaurent.restro.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initRoles(RoleRepository roleRepository) {
        return args -> {
            ensureRole(roleRepository, "ROLE_USER");
            ensureRole(roleRepository, "ROLE_ADMIN");
        };
    }

    private void ensureRole(RoleRepository roleRepository, String roleName) {
        if (!roleRepository.existsByName(roleName)) {
            roleRepository.save(new Role(roleName));
        }
    }
}

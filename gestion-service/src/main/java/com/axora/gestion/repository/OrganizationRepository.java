package com.axora.gestion.repository;

import com.axora.gestion.entity.Organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrganizationRepository
        extends JpaRepository<Organization, UUID> {

    boolean existsByName(String name);

    List<Organization> findAllByIdIn(List<UUID> ids);
}
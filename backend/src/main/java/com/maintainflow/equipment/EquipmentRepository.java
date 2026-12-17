package com.maintainflow.equipment;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for equipment. Search and filter queries are added by the equipment module.
 */
public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    Optional<Equipment> findByCode(String code);

    boolean existsByCode(String code);
}

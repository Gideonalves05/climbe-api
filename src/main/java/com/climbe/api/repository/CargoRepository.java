package com.climbe.api.repository;

import com.climbe.api.model.Cargo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CargoRepository extends JpaRepository<Cargo, Integer> {
    Optional<Cargo> findByNomeCargo(String nomeCargo);
}

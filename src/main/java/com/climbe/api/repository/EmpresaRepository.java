package com.climbe.api.repository;

import com.climbe.api.model.Empresa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmpresaRepository extends JpaRepository<Empresa, Integer> {
    Optional<Empresa> findByEmail(String email);
    List<Empresa> findByStatus(String status);
}

package com.climbe.api.repository;

import com.climbe.api.model.Relatorio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RelatorioRepository extends JpaRepository<Relatorio, Integer> {
    Optional<Relatorio> findByContratoId(Integer contratoId);
}

package com.climbe.api.repository;

import com.climbe.api.model.Planilha;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanilhaRepository extends JpaRepository<Planilha, Integer> {

    List<Planilha> findByContratoIdOrderByDataCriacaoAsc(Integer contratoId);

    Optional<Planilha> findByIdAndContratoId(Integer id, Integer contratoId);
}

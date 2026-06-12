package com.climbe.api.repository;

import com.climbe.api.model.Reuniao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReuniaoRepository extends JpaRepository<Reuniao, Integer> {
    List<Reuniao> findByEmpresaIdOrderByDataDesc(Integer empresaId);
    List<Reuniao> findAllByOrderByDataDesc();
    List<Reuniao> findByContratoIdOrderByDataDescHoraDesc(Integer contratoId);
    Optional<Reuniao> findByIdAndContratoId(Integer id, Integer contratoId);
}

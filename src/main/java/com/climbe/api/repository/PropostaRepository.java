package com.climbe.api.repository;

import com.climbe.api.model.Proposta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PropostaRepository extends JpaRepository<Proposta, Integer> {
    List<Proposta> findByEmpresaIdOrderByDataCriacaoDesc(Integer empresaId);
    List<Proposta> findAllByOrderByDataCriacaoDesc();
    List<Proposta> findByEmpresaIdAndStatusInOrderByDataCriacaoDesc(Integer empresaId, List<String> statuses);
}

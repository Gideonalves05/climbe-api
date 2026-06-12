package com.climbe.api.repository;

import com.climbe.api.model.CadastroEmpresa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CadastroEmpresaRepository extends JpaRepository<CadastroEmpresa, Integer> {
    Optional<CadastroEmpresa> findByContratoId(Integer contratoId);
    List<CadastroEmpresa> findAllByOrderByDataCriacaoDesc();
    List<CadastroEmpresa> findByStatusOrderByDataCriacaoDesc(String status);
    List<CadastroEmpresa> findByContratoPropostaEmpresaIdOrderByDataCriacaoDesc(Integer empresaId);
}

package com.climbe.api.repository;

import com.climbe.api.model.Documento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentoRepository extends JpaRepository<Documento, Integer> {
    List<Documento> findByCadastroEmpresaIdOrderByDataEnvioDesc(Integer cadastroEmpresaId);
    List<Documento> findByCadastroEmpresaIdAndValidadoIn(Integer cadastroEmpresaId, List<String> validados);
}

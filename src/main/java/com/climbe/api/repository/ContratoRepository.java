package com.climbe.api.repository;

import com.climbe.api.model.Contrato;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ContratoRepository extends JpaRepository<Contrato, Integer> {
    List<Contrato> findAllByOrderByDataCriacaoDesc();
    Optional<Contrato> findByPropostaId(Integer propostaId);
    List<Contrato> findByPropostaEmpresaIdOrderByDataCriacaoDesc(Integer empresaId);
    List<Contrato> findByPropostaEmpresaIdAndStatusInOrderByDataCriacaoDesc(Integer empresaId, List<String> statuses);

    List<Contrato> findByDataConfirmacaoIsNotNullOrderByDataConfirmacaoDesc();

    List<Contrato> findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(Integer empresaId);

    List<Contrato> findByDataConfirmacaoIsNotNullAndProfissionalResponsavelIdOrderByDataConfirmacaoDesc(Integer usuarioId);

    @Query("SELECT DISTINCT c FROM Contrato c JOIN c.equipe u " +
           "WHERE c.dataConfirmacao IS NOT NULL AND u.id = :usuarioId " +
           "ORDER BY c.dataConfirmacao DESC")
    List<Contrato> findConfirmadosByEquipeUsuarioId(@Param("usuarioId") Integer usuarioId);
}

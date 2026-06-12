package com.climbe.api.repository;

import com.climbe.api.model.PlanilhaBackup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlanilhaBackupRepository extends JpaRepository<PlanilhaBackup, Integer> {

    Optional<PlanilhaBackup> findFirstByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId);

    List<PlanilhaBackup> findByPlanilhaIdOrderByDataBackupDesc(Integer planilhaId);

    @Modifying
    @Query("DELETE FROM PlanilhaBackup pb WHERE pb.planilha.id = :planilhaId")
    void deleteByPlanilhaId(@Param("planilhaId") Integer planilhaId);
}

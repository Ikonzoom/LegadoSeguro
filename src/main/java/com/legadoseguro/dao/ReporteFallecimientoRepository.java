package com.legadoseguro.dao;

import com.legadoseguro.model.*;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface ReporteFallecimientoRepository extends JpaRepository<ReporteFallecimiento, Integer> {

    Optional<ReporteFallecimiento> findFirstByReportanteIdOrderByIdDesc(Integer idBeneficiario);

    @Query("select r from ReporteFallecimiento r order by case when r.estado = 'PENDIENTE' then 0 else 1 end, r.fechaReporte desc")
    List<ReporteFallecimiento> todosPrimeroPendientes();

    long countByEstado(String estado);
}

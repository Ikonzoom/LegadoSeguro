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

public interface ConfirmacionBeneficiarioRepository extends JpaRepository<ConfirmacionBeneficiario, Integer> {

    List<ConfirmacionBeneficiario> findByProcesoId(Integer idProceso);

    List<ConfirmacionBeneficiario> findByProcesoIdAndBeneficiarioId(Integer idProceso, Integer idBeneficiario);

    @Query("select count(distinct c.beneficiario.id) from ConfirmacionBeneficiario c where c.proceso.id = :id and c.resultado = 'CONFIRMADA'")
    long herederosQueConfirmaron(@Param("id") Integer idProceso);

    @Query("select count(c) > 0 from ConfirmacionBeneficiario c where c.beneficiario.id = :id and c.proceso.fechaFin is null")
    boolean enProcesoAbierto(@Param("id") Integer idBeneficiario);

    @Query("select p from ProcesoLiberacion p where p.estado <> 'CANCELADO' and exists (select 1 from ConfirmacionBeneficiario c where c.proceso = p and c.beneficiario.id in :ids) order by p.id desc")
    List<ProcesoLiberacion> procesosDe(@Param("ids") Collection<Integer> idsBeneficiario);

    @Query("select distinct c.beneficiario from ConfirmacionBeneficiario c where c.proceso.id = :id")
    List<Beneficiario> herederosDelProceso(@Param("id") Integer idProceso);
}

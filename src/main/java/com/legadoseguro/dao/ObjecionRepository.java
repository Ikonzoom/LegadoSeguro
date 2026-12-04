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

public interface ObjecionRepository extends JpaRepository<Objecion, Integer> {

    List<Objecion> findByProcesoIdOrderByFechaDesc(Integer idProceso);

    boolean existsByProcesoIdAndEstado(Integer idProceso, String estado);

    boolean existsByProcesoIdAndBeneficiarioIdAndEstado(Integer idProceso, Integer idBeneficiario, String estado);

    List<Objecion> findByProcesoIdAndEstado(Integer idProceso, String estado);

    @Query("select o from Objecion o order by case when o.estado = 'ABIERTA' then 0 else 1 end, o.fecha desc")
    List<Objecion> todasPrimeroAbiertas();

    long countByEstado(String estado);
}

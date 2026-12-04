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

public interface ValidacionExternaRepository extends JpaRepository<ValidacionExterna, Integer> {

    boolean existsByProcesoId(Integer idProceso);

    Optional<ValidacionExterna> findFirstByProcesoId(Integer idProceso);

    @Query("select v from ValidacionExterna v where lower(v.validador.correo) = lower(:correo) order by case when v.resultado = 'PENDIENTE' then 0 else 1 end, v.id desc")
    List<ValidacionExterna> delValidador(@Param("correo") String correo);
}

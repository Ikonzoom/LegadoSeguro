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

public interface ParteLlaveRepository extends JpaRepository<ParteLlave, ParteLlave.Clave> {

    List<ParteLlave> findByCajaId(Integer idCaja);

    List<ParteLlave> findByBeneficiarioId(Integer idBeneficiario);

    @Modifying
    @Query("delete from ParteLlave p where p.caja.id = :id")
    void borrarDeLaCaja(@Param("id") Integer idCaja);
}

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

public interface EntidadFinancieraRepository extends JpaRepository<EntidadFinanciera, Integer> {

    @Query("select e from EntidadFinanciera e where e.estado = 'ACTIVO' and (e.creador is null or e.creador.id = :id) order by e.nombre")
    List<EntidadFinanciera> visiblesPara(@Param("id") Integer idUsuario);

    boolean existsByNombreIgnoreCase(String nombre);
}

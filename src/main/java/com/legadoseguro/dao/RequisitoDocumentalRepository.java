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

public interface RequisitoDocumentalRepository extends JpaRepository<RequisitoDocumental, Integer> {

    @Query("select distinct r from RequisitoDocumental r left join fetch r.tipos where r.estado = 'ACTIVO'")
    List<RequisitoDocumental> activosConTipos();

    @Query("select distinct r from RequisitoDocumental r left join fetch r.tipos order by r.estado, r.obligatorio desc, r.nombre")
    List<RequisitoDocumental> catalogo();

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);

    boolean existsByNombreIgnoreCase(String nombre);
}

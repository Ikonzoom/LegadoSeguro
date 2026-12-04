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

public interface ComprobanteSerieRepository extends JpaRepository<ComprobanteSerie, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ComprobanteSerie s where s.serie = :serie")
    Optional<ComprobanteSerie> bloquear(@Param("serie") String serie);
}

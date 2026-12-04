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

public interface ActivoBeneficiarioRepository extends JpaRepository<ActivoBeneficiario, ActivoBeneficiario.Clave> {

    @Query("select ab from ActivoBeneficiario ab where ab.activo.id = :id and ab.estado = 'ACTIVO' and ab.beneficiario.estado = 'ACTIVO' order by ab.prioridad")
    List<ActivoBeneficiario> herederosDelActivo(@Param("id") Integer idActivo);

    @Query("select ab from ActivoBeneficiario ab where ab.beneficiario.id = :id and ab.estado = 'ACTIVO' and ab.activo.estado = 'ACTIVO' order by ab.activo.nombre")
    List<ActivoBeneficiario> activosDelHeredero(@Param("id") Integer idBeneficiario);

    @Query("select ab from ActivoBeneficiario ab where ab.activo.usuario.id = :id and ab.estado = 'ACTIVO' and ab.activo.estado = 'ACTIVO' and ab.beneficiario.estado = 'ACTIVO'")
    List<ActivoBeneficiario> asignacionesDelPropietario(@Param("id") Integer idUsuario);

    @Query("select coalesce(max(ab.prioridad), 0) from ActivoBeneficiario ab where ab.activo.id = :id")
    int maxPrioridad(@Param("id") Integer idActivo);

    @Modifying
    @Query("delete from ActivoBeneficiario ab where ab.activo.id = :id")
    void borrarDelActivo(@Param("id") Integer idActivo);

    @Modifying
    @Query("delete from ActivoBeneficiario ab where ab.beneficiario.id = :id")
    void borrarDelHeredero(@Param("id") Integer idBeneficiario);
}

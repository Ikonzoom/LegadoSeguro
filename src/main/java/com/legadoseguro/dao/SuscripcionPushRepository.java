package com.legadoseguro.dao;

import com.legadoseguro.model.SuscripcionPush;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SuscripcionPushRepository extends JpaRepository<SuscripcionPush, Integer> {

    Optional<SuscripcionPush> findByEndpoint(String endpoint);

    List<SuscripcionPush> findByUsuarioId(Integer idUsuario);

    List<SuscripcionPush> findByCorreoHerederoIgnoreCase(String correo);
}

package com.legadoseguro.dao;

import com.legadoseguro.model.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    boolean existsByCorreoIgnoreCase(String correo);

    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    List<Usuario> findByDni(String dni);

    List<Usuario> findAllByOrderByFechaRegistroDesc();
}

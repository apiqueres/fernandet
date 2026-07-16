package com.fernandet.carta.postre;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostreRepository extends JpaRepository<Postre, Long> {

    List<Postre> findByActivoTrueOrderByOrdenAsc();

    List<Postre> findAllByOrderByOrdenAsc();
}

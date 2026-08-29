package com.drawguess.backend.round;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoundRepository extends JpaRepository<Round, Long> {

    List<Round> findByRoomIdOrderByStartedAtAsc(Long roomId);
}

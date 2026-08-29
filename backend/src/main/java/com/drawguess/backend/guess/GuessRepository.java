package com.drawguess.backend.guess;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface GuessRepository extends JpaRepository<Guess, Long> {

    List<Guess> findByRoundIdOrderByGuessedAtAsc(Long roundId);
}

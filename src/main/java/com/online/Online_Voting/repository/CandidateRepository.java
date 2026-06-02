package com.online.Online_Voting.repository;

import com.online.Online_Voting.entity.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {
    List<Candidate> findByElectionId(Long electionId);
    Optional<Candidate> findByEmail(String email);
    boolean existsByPartySymbolAndElectionId(String partySymbol, Long electionId);
}

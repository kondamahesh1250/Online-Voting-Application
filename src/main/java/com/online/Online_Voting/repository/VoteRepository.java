package com.online.Online_Voting.repository;

import com.online.Online_Voting.entity.Vote;
import com.online.Online_Voting.entity.Voter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VoteRepository extends JpaRepository<Vote, Long> {
    long countByCandidateId(Long candidateId);
    List<Vote> findByElectionId(Long electionId);
    boolean existsByVoterIdAndElectionId(Long voterId, Long electionId);
}

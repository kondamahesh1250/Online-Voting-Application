package com.online.Online_Voting.repository;

import com.online.Online_Voting.entity.Election;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ElectionRepository extends JpaRepository<Election, Long> {
    List<Election> findByActiveTrue();
    @Query("SELECT e FROM Election e WHERE e.active = true AND e.constituency LIKE %:constituency%")
    List<Election> findActiveByConstituency(@Param("constituency") String constituency);

}


package com.online.Online_Voting.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
public class Candidate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String photo; // URL or file path to the candidate's photo
    private String email;
//    private String password;
    private String voterId;
    private String aadhar;
    private String constituency;
    private String partySymbol;
    private String electionType; // MLA / Sarpanch

    @ManyToOne
    @JoinColumn(name = "election_id")
    private Election election;
}

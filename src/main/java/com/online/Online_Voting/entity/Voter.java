package com.online.Online_Voting.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
public class Voter {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String password;
    private String voterId;
    private String aadhar;
    private String constituency;
    private String photoUrl;
    private String voterIdFileUrl;
    private String aadharFileUrl;
    private boolean approved = false;
    private boolean voted = false;
}


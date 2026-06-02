package com.online.Online_Voting.controller;

import com.online.Online_Voting.entity.Candidate;
import com.online.Online_Voting.entity.Election;
import com.online.Online_Voting.entity.Vote;
import com.online.Online_Voting.entity.Voter;
import com.online.Online_Voting.repository.CandidateRepository;
import com.online.Online_Voting.repository.ElectionRepository;
import com.online.Online_Voting.repository.VoteRepository;
import com.online.Online_Voting.repository.VoterRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpSession;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.*;

@Controller
@RequestMapping("/voter")
public class VoterController {

    @Autowired
    private VoterRepository voterRepo;
    @Autowired
    private CandidateRepository candidateRepo;
    @Autowired
    private VoteRepository voteRepo;
    @Autowired
    private ElectionRepository electionRepo;
    @Autowired
    private PasswordEncoder passwordEncoder;

    // Registration Page
    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("voter", new Voter());
        return "voter-register";
    }

    // Register Voter (with optional photo)
    @PostMapping("/register")
    public String register(@ModelAttribute Voter voter,
                           @RequestParam("photo") MultipartFile photo,
                           @RequestParam("voterphoto") MultipartFile voterIdFile,
                           @RequestParam("aadharphoto") MultipartFile aadharFile) throws IOException {

        voter.setPassword(passwordEncoder.encode(voter.getPassword()));

        // Base upload folder
        String baseUploadDir = System.getProperty("user.dir") + "/uploads/voter-documents/";
        File baseDir = new File(baseUploadDir);
        if (!baseDir.exists()) baseDir.mkdirs();

        // --- Upload voter photo ---
        if (!photo.isEmpty()) {
            String fileName = UUID.randomUUID() + "_" + photo.getOriginalFilename();
            Path path = Paths.get(baseUploadDir + fileName);
            Files.write(path, photo.getBytes());
            voter.setPhotoUrl("/uploads/voter-documents/" + fileName);
        }

        // --- Upload voter ID file ---
        if (!voterIdFile.isEmpty()) {
            String fileName = UUID.randomUUID() + "_" + voterIdFile.getOriginalFilename();
            Path path = Paths.get(baseUploadDir + fileName);
            Files.write(path, voterIdFile.getBytes());
            voter.setVoterIdFileUrl("/uploads/voter-documents/" + fileName);
        }

        // --- Upload Aadhar file ---
        if (!aadharFile.isEmpty()) {
            String fileName = UUID.randomUUID() + "_" + aadharFile.getOriginalFilename();
            Path path = Paths.get(baseUploadDir + fileName);
            Files.write(path, aadharFile.getBytes());
            voter.setAadharFileUrl("/uploads/voter-documents/" + fileName);
        }

        // Default voter status
        voter.setApproved(false);
        voter.setVoted(false);

        voterRepo.save(voter);

        return "redirect:/voter/login?registered=true";
    }

    // Login Page
    @GetMapping("/login")
    public String loginPage() {
        return "voter-login";
    }

    // Login Submit
    @PostMapping("/login")
    public String login(@RequestParam String voterId,
                        @RequestParam String password,
                        HttpSession session) {

        Optional<Voter> voterOpt = voterRepo.findByVoterId(voterId);

        if (voterOpt.isPresent() && passwordEncoder.matches(password, voterOpt.get().getPassword())) {
            Voter voter = voterOpt.get();

            session.setAttribute("voter", voter);
            return "redirect:/voter/vote";
        }

        return "redirect:/voter/login?error=true";
    }

    // Logout
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/voter/login?logout=true";
    }

    // Voting Page
    @GetMapping("/vote")
    public String showVotePage(Model model, HttpSession session) {
        Voter voter = (Voter) session.getAttribute("voter");
        if (voter == null) return "redirect:/voter/login";

        if (!voter.isApproved()) {
            model.addAttribute("msg", "Your registration is not approved yet.");
            return "voter-status";
        }

        // Fetch active elections for voter's constituency
        List<Election> elections = electionRepo.findActiveByConstituency(voter.getConstituency());
        if (elections.isEmpty()) {
            model.addAttribute("msg", "No active election available for your constituency.");
            return "voter-status";
        }

        // Filter out elections already voted by this voter
        List<Election> remainingElections = new ArrayList<>();
        for (Election e : elections) {
            boolean alreadyVoted = voteRepo.existsByVoterIdAndElectionId(voter.getId(), e.getId());
            if (!alreadyVoted) {
                remainingElections.add(e);
            }
        }

        // If no elections left to vote
        if (remainingElections.isEmpty()) {
            voter.setVoted(true);
            voterRepo.save(voter);
            model.addAttribute("msg", "You have already cast all your votes.");
            return "voter-status";
        }

        // Map only the remaining elections to their candidates
        Map<Election, List<Candidate>> electionCandidatesMap = new LinkedHashMap<>();
        for (Election e : remainingElections) {
            List<Candidate> candidates = candidateRepo.findByElectionId(e.getId());
            if (!candidates.isEmpty()) {
                electionCandidatesMap.put(e, candidates);
            }
        }

        if (electionCandidatesMap.isEmpty()) {
            model.addAttribute("msg", "No candidates available for your constituency.");
            return "voter-status";
        }

        model.addAttribute("electionCandidatesMap", electionCandidatesMap);
        return "voter-vote";
    }


    // Cast Vote
    @PostMapping("/vote/{candidateId}")
    public String castVote(@PathVariable Long candidateId, HttpSession session, Model model) {
        Voter voter = (Voter) session.getAttribute("voter");
        if (voter == null) return "redirect:/voter/login";

        if (!voter.isApproved()) {
            model.addAttribute("msg", "Not eligible to vote.");
            return "voter-status";
        }

        Candidate candidate = candidateRepo.findById(candidateId).orElseThrow();
        Election election = candidate.getElection();
        LocalDate today = LocalDate.now();

        if (election == null || today.isBefore(election.getElectionDate()) || today.isAfter(election.getElectionDate())) {
            model.addAttribute("msg", "Election is not active.");
            return "voter-status";
        }

        // Prevent duplicate vote for this election
        if (voteRepo.existsByVoterIdAndElectionId(voter.getId(), election.getId())) {
            model.addAttribute("msg", "You already voted in this election.");
            return "voter-status";
        }

        // Save the vote
        Vote vote = new Vote();
        vote.setCandidate(candidate);
        vote.setVoter(voter);
        vote.setElection(election);
        voteRepo.save(vote);

        // Optional: check if voted in all elections
        boolean hasVotedInAll = electionRepo.findActiveByConstituency(voter.getConstituency())
                .stream()
                .allMatch(e -> voteRepo.existsByVoterIdAndElectionId(voter.getId(), e.getId()));

        if (hasVotedInAll) {
            voter.setVoted(true);
            voterRepo.save(voter);
        }

        session.setAttribute("voter", voter);

        model.addAttribute("msg", "Vote cast successfully for " + election.getElectionName() + ".");
        return "vote-success";
    }

}

package com.online.Online_Voting.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.online.Online_Voting.entity.Candidate;
import com.online.Online_Voting.entity.Election;
import com.online.Online_Voting.entity.Voter;
import com.online.Online_Voting.repository.CandidateRepository;
import com.online.Online_Voting.repository.ElectionRepository;
import com.online.Online_Voting.repository.VoteRepository;
import com.online.Online_Voting.repository.VoterRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminController {
    @Autowired
    private CandidateRepository candidateRepo;
    @Autowired
    private VoterRepository voterRepo;
    @Autowired
    private VoteRepository voteRepo;
    @Autowired
    private ElectionRepository electionRepo;
    @Autowired
    private JavaMailSender mailSender;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping("/login")
    public String showLogin() {
        return "admin-login";
    }

    @PostMapping("/login")
    public String adminLogin(@RequestParam String email,
                             @RequestParam String password,
                             RedirectAttributes redirectAttributes,
                             Model model) {
        // Hardcoded admin credentials (you can replace with DB logic)
        if ("admin".equals(email) && "admin".equals(password)) {
            redirectAttributes.addFlashAttribute("msg", "Login Successful!");
            return "redirect:/admin/dashboard";
        } else {
            model.addAttribute("error", "Invalid credentials");
            return "admin-login";
        }
    }

    @GetMapping("/logout")
    public String logout(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("logoutMsg", "Logout Successful!");
        return "redirect:/admin/login";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) throws JsonProcessingException {
        model.addAttribute("candidates", candidateRepo.findAll());
        model.addAttribute("voters", voterRepo.findAll());
        model.addAttribute("elections", electionRepo.findAll());

        Map<String, List<String>> constituencyPartiesMap = new HashMap<>();
        candidateRepo.findAll().forEach(c -> {
            constituencyPartiesMap
                    .computeIfAbsent(c.getConstituency(), k -> new ArrayList<>())
                    .add(c.getPartySymbol());
        });

        // Election → Constituency Map
        Map<Long, List<String>> electionConstituencyMap = new HashMap<>();
        for (Election e : electionRepo.findAll()) {
            if (e.getConstituency() != null) {
                electionConstituencyMap.put(
                        e.getId(),
                        Arrays.asList(e.getConstituency().split(","))
                );
            }
        }

        ObjectMapper mapper = new ObjectMapper();
        String electionConstituencyMapJson = mapper.writeValueAsString(electionConstituencyMap);
        model.addAttribute("electionConstituencyMapJson", electionConstituencyMapJson);
        model.addAttribute("constituencyPartiesMap", constituencyPartiesMap);

        return "admin-dashboard";
    }


    // Create election
    @PostMapping("/create-election")
    public String createElection(@RequestParam String electionName,
                                 @RequestParam String type,
                                 @RequestParam("constituency[]") List<String> constituencies,
                                 RedirectAttributes redirectAttributes) {
        Election election = new Election();
        election.setElectionName(electionName);
        election.setType(type);

        String constituencyString = String.join(", ", constituencies);
        election.setConstituency(constituencyString);
        electionRepo.save(election);
        redirectAttributes.addFlashAttribute("msg", "Election created successfully!");
        return "redirect:/admin/dashboard";
    }

    // Start election
    @PostMapping("/start-election/{id}")
    public String startElection(@PathVariable Long id) {
        Election election = electionRepo.findById(id).orElseThrow();
        election.setActive(true);
        electionRepo.save(election);
        return "redirect:/admin/dashboard";
    }

    // End election
    @PostMapping("/end-election/{id}")
    public String endElection(@PathVariable Long id) {
        Election election = electionRepo.findById(id).orElseThrow();
        election.setActive(false);
        electionRepo.save(election);
        return "redirect:/admin/dashboard";
    }


    // Register candidate
    @PostMapping("/register-candidate")
    public String registerCandidate(@RequestParam("photo") MultipartFile photo,
                                    @RequestParam String name,
                                    @RequestParam String email,
                                    @RequestParam String voterId,
                                    @RequestParam String aadhar,
                                    @RequestParam String constituency,
                                    @RequestParam String partySymbol,
                                    @RequestParam Long electionId,
                                    RedirectAttributes redirectAttributes) throws IOException {

        if (candidateRepo.existsByPartySymbolAndElectionId(partySymbol, electionId)) {
            redirectAttributes.addFlashAttribute("msg", "Party already has a candidate in this election!");
            return "redirect:/admin/dashboard";
        }

        Candidate c = new Candidate();

        if (!photo.isEmpty()) {
            String fileName = UUID.randomUUID() + "_" + photo.getOriginalFilename();
            String uploadDir = System.getProperty("user.dir") + "/uploads/candidate-photos/";
            File uploadPath = new File(uploadDir);
            if (!uploadPath.exists()) uploadPath.mkdirs();

            Path path = Paths.get(uploadDir, fileName);
            Files.write(path, photo.getBytes());
            c.setPhoto("/uploads/candidate-photos/" + fileName);
        }

        // Set candidate details
        c.setName(name);
        c.setEmail(email);
        c.setVoterId(voterId);
        c.setAadhar(aadhar);
        c.setConstituency(constituency);
        c.setPartySymbol(partySymbol);

        // Get election and its type
        Election election = electionRepo.findById(electionId).orElseThrow();
        c.setElection(election);
        c.setElectionType(election.getType()); // 👈 set type automatically

        candidateRepo.save(c);

        redirectAttributes.addFlashAttribute("msg", "Candidate registered successfully!");
        return "redirect:/admin/dashboard";
    }


    // View Voter details
    @GetMapping("/view-voter/{id}")
    public String viewVoter(@PathVariable Long id, Model model) {
        Voter voter = voterRepo.findById(id).orElseThrow();
        model.addAttribute("voter", voter);
        return "view-voter";
    }

    // Approve voter
    @GetMapping("/approve-voter/{id}")
    public String approveVoter(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Voter v = voterRepo.findById(id).orElseThrow();
        v.setApproved(true);
        voterRepo.save(v);
        redirectAttributes.addFlashAttribute("msg", "Voter approved successfully!");
        return "redirect:/admin/dashboard";
    }

    // Reject voter
    @GetMapping("/reject-voter/{id}")
    public String rejectVoter(@PathVariable Long id, RedirectAttributes redirectAttributes) {
//        voterRepo.deleteById(id);
        Voter v = voterRepo.findById(id).orElseThrow();
        v.setApproved(false);
        voterRepo.save(v);
        redirectAttributes.addFlashAttribute("msg", "Voter rejected and removed!");
        return "redirect:/admin/dashboard";
    }

    // Show results for an election
    @GetMapping("/results/{electionId}")
    public String showResults(@PathVariable Long electionId, Model model) {
        Election election = electionRepo.findById(electionId).orElseThrow();
        List<Candidate> candidates = candidateRepo.findByElectionId(electionId);

        // Prepare results map
        List<Map<String, Object>> results = new ArrayList<>();
        long totalVotes = 0;
        for (Candidate c : candidates) {
            long count = voteRepo.countByCandidateId(c.getId());
            Map<String, Object> row = new HashMap<>();
            row.put("candidate", c);
            row.put("votes", count);
            results.add(row);
            totalVotes += count;
        }

        model.addAttribute("election", election);
        model.addAttribute("results", results);
        model.addAttribute("totalVotes", totalVotes);
        return "admin-results";
    }

//    public void sendHtmlMail(String to, String name, String tempPass) throws MessagingException {
//        MimeMessage message = mailSender.createMimeMessage();
//        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
//
//        helper.setTo(to);
//        helper.setSubject("Candidate Login Password");
//
//        // HTML content
//        String htmlContent = "<!DOCTYPE html>" +
//                "<html>" +
//                "<head><title>Candidate Account Created</title></head>" +
//                "<body style='font-family: Arial, sans-serif; padding: 20px; background-color: #f5f5f5;'>" +
//                "<h2 style='color:#007bff;'>Online Voting System</h2>" +
//                "<p>Dear <strong>" + name + "</strong>,</p>" +
//                "<p>Your candidate account has been created successfully.</p>" +
//                "<p><strong>Your Login Password:</strong> " + tempPass + "</p>" +
////            "<p>Please log in and change it after first login.</p>" +
//                "<br>" +
//                "<p>Regards,<br>Online Voting System Team</p>" +
//                "<hr style='border:none; border-top:1px solid #ccc;'>" +
//                "<p style='font-size:12px; color:gray;'>This is an automated message. Please do not reply.</p>" +
//                "</body></html>";
//
//        helper.setText(htmlContent, true); // true = HTML
//
//        mailSender.send(message);
//    }
}


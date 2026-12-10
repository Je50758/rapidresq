package com.disaster.service;

import com.disaster.dto.*;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.*;
import com.disaster.repository.MissingPersonRepository;
import com.disaster.repository.PersonSightingRepository;
import com.disaster.repository.ReunificationClaimRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Missing-person registry and family reunification.
 *
 * <p>Privacy rules:</p>
 * <ul>
 *   <li>Public lists and details never show the reporter, claim contacts or
 *       unverified sightings.</li>
 *   <li>Contact exchange needs a staff decision.</li>
 *   <li>DECEASED and CLOSED cases are staff-only.</li>
 * </ul>
 */
@Service
public class MissingPersonService {

    private static final Logger log = LoggerFactory.getLogger(MissingPersonService.class);
    public static final int MAX_PAGE_SIZE = 50;

    private final MissingPersonRepository personRepository;
    private final PersonSightingRepository sightingRepository;
    private final ReunificationClaimRepository claimRepository;
    private final AlertService alertService;

    private int personCounter = 1000;
    private int sightingCounter = 1000;
    private int claimCounter = 1000;

    @Autowired
    public MissingPersonService(MissingPersonRepository personRepository,
                                PersonSightingRepository sightingRepository,
                                ReunificationClaimRepository claimRepository,
                                AlertService alertService) {
        this.personRepository = personRepository;
        this.sightingRepository = sightingRepository;
        this.claimRepository = claimRepository;
        this.alertService = alertService;
    }

    // -------------------------------------------------------------
    // Cases
    // -------------------------------------------------------------

    public synchronized MissingPerson create(User user, MissingPersonRequest req) {
        MissingPerson p = new MissingPerson();
        p.setId(nextPersonId());
        p.setReportedBy(user.getUsername());
        p.setFullName(req.getFullName().trim());
        p.setAge(req.getAge());
        p.setGender(req.getGender());
        p.setDescription(req.getDescription() != null ? req.getDescription().trim() : "");
        p.setLastSeenLocation(req.getLastSeenLocation().trim());
        p.setLastSeenAt(req.getLastSeenAt());
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        MissingPerson saved = personRepository.save(p);

        alertService.publish("MISSING_PERSON",
                "Missing person reported: " + saved.getFullName(),
                "Last seen at " + saved.getLastSeenLocation() + ". Case " + saved.getId() + ".",
                "WARNING", saved.getId());
        log.info("Missing-person case {} opened by {}", saved.getId(), user.getUsername());
        return saved;
    }

    public MissingPerson get(String id) {
        return personRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Missing-person case not found: " + id));
    }

    /** Public registry: no reporter, no closed or deceased cases. */
    public PageResponse<MissingPersonResponse> publicPage(int page, int size, String status, String q) {
        validatePaging(page, size);
        List<MissingPerson> all;
        MissingPersonStatus filter = status == null || status.isBlank() ? null : parseStatus(status);
        if (filter == null) {
            all = personRepository.findAllByOrderByCreatedAtDesc().stream()
                    .filter(p -> p.getStatus().isPublic()).toList();
        } else if (filter.isPublic()) {
            all = personRepository.findByStatusInOrderByCreatedAtDesc(List.of(filter));
        } else {
            all = List.of();
        }
        all = filterByText(all, q);

        List<MissingPersonResponse> items = slice(all, page, size).stream()
                .map(p -> MissingPersonResponse.from(p, false)).toList();
        return new PageResponse<>(items, page, size, all.size(), "createdAt,desc");
    }

    /** Staff registry: every state plus the reporter. */
    public PageResponse<MissingPersonResponse> staffPage(int page, int size, String status, String q) {
        validatePaging(page, size);
        List<MissingPerson> all;
        if (status == null || status.isBlank()) {
            all = personRepository.findAllByOrderByCreatedAtDesc();
        } else {
            all = personRepository.findByStatusInOrderByCreatedAtDesc(List.of(parseStatus(status)));
        }
        all = filterByText(all, q);
        List<MissingPersonResponse> items = slice(all, page, size).stream()
                .map(p -> MissingPersonResponse.from(p, true)).toList();
        return new PageResponse<>(items, page, size, all.size(), "createdAt,desc");
    }

    public synchronized MissingPerson updateStatus(String id, String rawStatus, String note, User actor) {
        MissingPerson p = get(id);
        MissingPersonStatus target = parseStatus(rawStatus);
        boolean owner = p.getReportedBy() != null && p.getReportedBy().equalsIgnoreCase(actor.getUsername());
        boolean staff = actor.getRole() == Role.ADMIN || actor.getRole() == Role.RESPONSE_TEAM;

        if (!owner && !staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the reporter, an administrator or a response team may update this case.");
        }
        if ((target == MissingPersonStatus.DECEASED || target == MissingPersonStatus.CLOSED) && !staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only staff may close a case or record a death.");
        }
        if (target == MissingPersonStatus.DECEASED && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("A note is required when recording a death.");
        }
        if (target == MissingPersonStatus.MISSING && p.getStatus() == MissingPersonStatus.FOUND_SAFE && !staff) {
            throw new IllegalArgumentException("A found case can only be reopened by staff.");
        }

        p.setStatus(target);
        p.setResolutionNote(note);
        p.setUpdatedAt(LocalDateTime.now());
        if (target == MissingPersonStatus.FOUND_SAFE || target == MissingPersonStatus.CLOSED) {
            p.setResolvedAt(LocalDateTime.now());
        }
        MissingPerson saved = personRepository.save(p);

        alertService.publish("MISSING_UPDATE",
                "Case " + saved.getId() + ": " + saved.getFullName() + " → " + target.name().replace('_', ' '),
                (note != null && !note.isBlank() ? note : "Updated by " + actor.getUsername() + "."),
                target == MissingPersonStatus.FOUND_SAFE ? "SUCCESS" : "INFO", saved.getId());
        return saved;
    }

    // -------------------------------------------------------------
    // Sightings
    // -------------------------------------------------------------

    public List<SightingResponse> publicSightings(String personId) {
        get(personId);
        return sightingRepository.findByPersonIdAndStateOrderByCreatedAtDesc(personId, SightingState.VERIFIED)
                .stream().map(s -> SightingResponse.from(s, false)).toList();
    }

    public List<SightingResponse> staffSightings(String personId) {
        get(personId);
        return sightingRepository.findByPersonIdOrderByCreatedAtDesc(personId)
                .stream().map(s -> SightingResponse.from(s, true)).toList();
    }

    public synchronized PersonSighting addSighting(String personId, User user, SightingRequest req) {
        MissingPerson p = get(personId);
        if (p.getStatus() == MissingPersonStatus.CLOSED || p.getStatus() == MissingPersonStatus.DECEASED) {
            throw new IllegalArgumentException("This case is closed; no new sightings are accepted.");
        }
        PersonSighting s = new PersonSighting();
        s.setId(nextSightingId());
        s.setPersonId(personId);
        s.setReportedBy(user.getUsername());
        s.setLocation(req.getLocation().trim());
        s.setDescription(req.getDescription() != null ? req.getDescription().trim() : "");
        s.setSeenAt(req.getSeenAt());
        s.setCreatedAt(LocalDateTime.now());
        PersonSighting saved = sightingRepository.save(s);

        if (p.getStatus() == MissingPersonStatus.MISSING) {
            p.setStatus(MissingPersonStatus.SIGHTED);
            p.setUpdatedAt(LocalDateTime.now());
            personRepository.save(p);
        }
        alertService.publish("MISSING_SIGHTING",
                "Possible sighting of " + p.getFullName(),
                "Reported at " + saved.getLocation() + ". Awaiting staff checks.",
                "WARNING", p.getId());
        return saved;
    }

    public synchronized PersonSighting decideSighting(String personId, String sightingId,
                                                      String rawState, User actor) {
        get(personId);
        PersonSighting s = sightingRepository.findById(sightingId)
                .orElseThrow(() -> new ResourceNotFoundException("Sighting not found: " + sightingId));
        if (!s.getPersonId().equals(personId)) {
            throw new IllegalArgumentException("Sighting " + sightingId + " does not belong to case " + personId + ".");
        }
        SightingState target;
        try {
            target = SightingState.valueOf(rawState.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Unknown sighting state: " + rawState);
        }
        if (target == SightingState.PENDING) {
            throw new IllegalArgumentException("A sighting can only be verified or dismissed.");
        }
        s.setState(target);
        return sightingRepository.save(s);
    }

    // -------------------------------------------------------------
    // Reunification claims
    // -------------------------------------------------------------

    public synchronized ReunificationClaim addClaim(String personId, User user, ClaimRequest req) {
        MissingPerson p = get(personId);
        if (p.getStatus() == MissingPersonStatus.DECEASED || p.getStatus() == MissingPersonStatus.CLOSED) {
            throw new IllegalArgumentException("This case is closed; claims are no longer accepted.");
        }
        boolean duplicate = claimRepository.findByPersonIdOrderByCreatedAtDesc(personId).stream()
                .anyMatch(c -> c.getState() == ClaimState.PENDING
                        && c.getClaimant().equalsIgnoreCase(user.getUsername()));
        if (duplicate) {
            throw new IllegalArgumentException("You already have a pending claim for this person.");
        }
        ReunificationClaim c = new ReunificationClaim();
        c.setId(nextClaimId());
        c.setPersonId(personId);
        c.setClaimant(user.getUsername());
        c.setRelationship(req.getRelationship().trim());
        c.setMessage(req.getMessage() != null ? req.getMessage().trim() : "");
        c.setContactPhone(req.getContactPhone().trim());
        c.setCreatedAt(LocalDateTime.now());
        ReunificationClaim saved = claimRepository.save(c);

        alertService.publish("REUNIFICATION_CLAIM",
                "Reunification claim for " + p.getFullName(),
                "A person says they are the " + saved.getRelationship() + ". Staff review needed.",
                "WARNING", p.getId());
        return saved;
    }

    /** Reporter and staff can see claims; the public cannot. */
    public List<ClaimResponse> claimsFor(String personId, User actor) {
        MissingPerson p = get(personId);
        boolean owner = p.getReportedBy() != null && p.getReportedBy().equalsIgnoreCase(actor.getUsername());
        boolean staff = actor.getRole() == Role.ADMIN || actor.getRole() == Role.RESPONSE_TEAM;
        if (!owner && !staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the reporter or staff may read reunification claims.");
        }
        return claimRepository.findByPersonIdOrderByCreatedAtDesc(personId).stream()
                .map(ClaimResponse::from).toList();
    }

    public synchronized ReunificationClaim decideClaim(String personId, String claimId,
                                                       String rawState, String note, User actor) {
        MissingPerson p = get(personId);
        ReunificationClaim c = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found: " + claimId));
        if (!c.getPersonId().equals(personId)) {
            throw new IllegalArgumentException("Claim " + claimId + " does not belong to case " + personId + ".");
        }
        if (c.getState() != ClaimState.PENDING) {
            throw new IllegalArgumentException("This claim is already " + c.getState().name() + ".");
        }
        ClaimState target;
        try {
            target = ClaimState.valueOf(rawState.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Unknown claim state: " + rawState);
        }
        if (target == ClaimState.PENDING) {
            throw new IllegalArgumentException("A claim can only be approved or rejected.");
        }

        c.setState(target);
        c.setDecidedBy(actor.getUsername());
        c.setDecidedAt(LocalDateTime.now());
        c.setDecisionNote(note);
        ReunificationClaim saved = claimRepository.save(c);

        if (target == ClaimState.APPROVED && p.getStatus().isOpen()) {
            p.setStatus(MissingPersonStatus.FOUND_SAFE);
            p.setResolutionNote(note != null && !note.isBlank() ? note : "Reunified through an approved claim.");
            p.setResolvedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            personRepository.save(p);
        }
        alertService.publish("REUNIFICATION",
                "Reunification claim " + target.name().toLowerCase(Locale.ROOT) + ": " + p.getFullName(),
                "Case " + p.getId() + ". Staff will contact both sides.",
                target == ClaimState.APPROVED ? "SUCCESS" : "INFO", p.getId());
        return saved;
    }

    // -------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------

    private void validatePaging(int page, int size) {
        if (page < 0) throw new IllegalArgumentException("page must be 0 or more.");
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
    }

    private <T> List<T> slice(List<T> all, int page, int size) {
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return all.subList(from, to);
    }

    private List<MissingPerson> filterByText(List<MissingPerson> list, String q) {
        if (q == null || q.isBlank()) return list;
        String needle = q.trim().toLowerCase(Locale.ROOT);
        return list.stream()
                .filter(p -> p.getFullName().toLowerCase(Locale.ROOT).contains(needle)
                        || p.getLastSeenLocation().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing(MissingPerson::getCreatedAt).reversed())
                .toList();
    }

    private MissingPersonStatus parseStatus(String raw) {
        try {
            return MissingPersonStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Unknown missing-person status: " + raw);
        }
    }

    private String nextPersonId() {
        String id;
        do { personCounter++; id = "MP-" + personCounter; } while (personRepository.existsById(id));
        return id;
    }

    private String nextSightingId() {
        String id;
        do { sightingCounter++; id = "SGT-" + sightingCounter; } while (sightingRepository.existsById(id));
        return id;
    }

    private String nextClaimId() {
        String id;
        do { claimCounter++; id = "CLM-" + claimCounter; } while (claimRepository.existsById(id));
        return id;
    }
}

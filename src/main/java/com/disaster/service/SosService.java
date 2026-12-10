package com.disaster.service;

import com.disaster.dto.SosRequestDto;
import com.disaster.exceptions.InvalidIncidentException;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.ResponseTeam;
import com.disaster.models.Role;
import com.disaster.models.SosRequest;
import com.disaster.models.SosStatus;
import com.disaster.models.User;
import com.disaster.repository.ResponseTeamRepository;
import com.disaster.repository.SosRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * SOS module: citizen assistance requests with an enforced lifecycle.
 *
 * <p>Rules:</p>
 * <ul>
 *   <li>A request always belongs to the signed-in user.</li>
 *   <li>Only administrators and response teams may move a request forward.</li>
 *   <li>The owner may cancel before a unit is assigned.</li>
 *   <li>Assignment needs a real response unit; rejection needs a reason.</li>
 * </ul>
 */
@Service
public class SosService {

    private static final Logger log = LoggerFactory.getLogger(SosService.class);

    private final SosRequestRepository sosRepository;
    private final ResponseTeamRepository responseTeamRepository;
    private final AlertService alertService;

    private int counter = 1000;

    @Autowired
    public SosService(SosRequestRepository sosRepository,
                      ResponseTeamRepository responseTeamRepository,
                      AlertService alertService) {
        this.sosRepository = sosRepository;
        this.responseTeamRepository = responseTeamRepository;
        this.alertService = alertService;
    }

    public synchronized SosRequest create(User user, SosRequestDto dto) {
        SosRequest request = new SosRequest();
        String id = nextId();
        request.setId(id);
        request.setUsername(user.getUsername());
        request.setCategory(dto.getCategory());
        request.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : "");
        request.setLocation(dto.getLocation().trim());
        request.setAffectedPeople(dto.getAffectedPeople());
        request.setLatitude(dto.getLatitude() != null ? dto.getLatitude() : 0);
        request.setLongitude(dto.getLongitude() != null ? dto.getLongitude() : 0);
        request.setStatus(SosStatus.SUBMITTED);
        request.setCreatedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());
        SosRequest saved = sosRepository.save(request);

        alertService.publish("SOS_CREATED",
                "SOS: " + saved.getCategory().getLabel(),
                saved.getUsername() + " asked for help at " + saved.getLocation() + " (" + saved.getAffectedPeople() + " affected).",
                saved.getCategory() == com.disaster.models.SosCategory.MEDICAL ? "CRITICAL" : "WARNING",
                saved.getId());
        log.info("🆘 SOS {} created by {} at {}", saved.getId(), saved.getUsername(), saved.getLocation());
        return saved;
    }

    public SosRequest get(String id) {
        return sosRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SOS request not found: " + id));
    }

    public List<SosRequest> listForUser(String username) {
        return sosRepository.findByUsernameOrderByCreatedAtDesc(username);
    }

    public List<SosRequest> listActive() {
        return sosRepository.findByStatusNotInOrderByCreatedAtDesc(
                List.of(SosStatus.RESOLVED, SosStatus.REJECTED, SosStatus.CANCELLED));
    }

    public List<SosRequest> listAll() {
        return sosRepository.findAll();
    }

    /** Staff transition. Unknown or out-of-order moves are rejected with 400. */
    public synchronized SosRequest changeStatus(String id, SosStatus target, String note, String teamId, User actor) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.RESPONSE_TEAM) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators or response teams may update SOS status.");
        }
        SosRequest request = get(id);
        SosStatus current = request.getStatus();

        if (target == current) {
            throw new IllegalArgumentException("SOS " + id + " is already " + current.name() + ".");
        }
        if (!current.nextStaffStates().contains(target)) {
            throw new IllegalArgumentException("Cannot move SOS " + id + " from " + current.name() + " to " + target.name() + ".");
        }
        if (target == SosStatus.REJECTED && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("A reason is required when rejecting an SOS request.");
        }
        if (target == SosStatus.ASSIGNED) {
            if (teamId == null || teamId.isBlank()) {
                throw new IllegalArgumentException("A response team is required to assign an SOS request.");
            }
            ResponseTeam team = responseTeamRepository.findById(teamId)
                    .orElseThrow(() -> new IllegalArgumentException("Response team not found: " + teamId));
            request.setAssignedTeamId(team.getId());
            request.setAssignedTeamName(team.getName());
        }

        request.setStatus(target);
        request.setStatusNote(note);
        request.setUpdatedAt(LocalDateTime.now());
        if (target == SosStatus.RESOLVED) {
            request.setResolvedAt(LocalDateTime.now());
        }
        SosRequest saved = sosRepository.save(request);

        alertService.publish("SOS_STATUS",
                "SOS " + saved.getId() + " → " + target.name().replace('_', ' '),
                "Status updated by " + actor.getUsername() + "." + (note != null && !note.isBlank() ? " Note: " + note : ""),
                target == SosStatus.RESOLVED ? "SUCCESS" : "INFO", saved.getId());
        return saved;
    }

    /** Owner cancellation before a unit is assigned. */
    public synchronized SosRequest cancel(String id, User actor) {
        SosRequest request = get(id);
        boolean owner = request.getUsername().equalsIgnoreCase(actor.getUsername());
        boolean staff = actor.getRole() == Role.ADMIN;
        if (!owner && !staff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own SOS request.");
        }
        SosStatus status = request.getStatus();
        if (status != SosStatus.SUBMITTED && status != SosStatus.UNDER_REVIEW && status != SosStatus.VERIFIED) {
            throw new IllegalArgumentException("SOS " + id + " can no longer be cancelled in state " + status.name() + ".");
        }
        request.setStatus(SosStatus.CANCELLED);
        request.setStatusNote("Cancelled by " + actor.getUsername());
        request.setUpdatedAt(LocalDateTime.now());
        SosRequest saved = sosRepository.save(request);

        alertService.publish("SOS_STATUS", "SOS " + saved.getId() + " cancelled",
                "Cancelled by " + actor.getUsername() + ".", "INFO", saved.getId());
        return saved;
    }

    private String nextId() {
        String id;
        do {
            counter++;
            id = "SOS-" + counter;
        } while (sosRepository.existsById(id));
        return id;
    }

    public static SosStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("status is required.");
        }
        try {
            return SosStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown SOS status: " + raw);
        }
    }
}

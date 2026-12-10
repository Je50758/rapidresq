package com.disaster.service;

import com.disaster.exceptions.InvalidIncidentException;
import com.disaster.models.DonationRecord;
import com.disaster.models.Incident;
import com.disaster.models.MissionReport;
import com.disaster.models.ReliefNeed;
import com.disaster.repository.DonationRecordRepository;
import com.disaster.repository.MissionReportRepository;
import com.disaster.repository.ReliefNeedRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Relief module: campaign creation after resolution, donations, donor registry
 * and mission-report reads. Donor PII is encrypted before it is stored.
 */
@Service
public class ReliefService {

    private static final Logger log = LoggerFactory.getLogger(ReliefService.class);

    private final ReliefNeedRepository reliefNeedRepository;
    private final DonationRecordRepository donationRecordRepository;
    private final MissionReportRepository missionReportRepository;
    private final EncryptionService encryptionService;

    private int reliefCounter = 1;

    @Autowired
    public ReliefService(ReliefNeedRepository reliefNeedRepository,
                         DonationRecordRepository donationRecordRepository,
                         MissionReportRepository missionReportRepository,
                         EncryptionService encryptionService) {
        this.reliefNeedRepository = reliefNeedRepository;
        this.donationRecordRepository = donationRecordRepository;
        this.missionReportRepository = missionReportRepository;
        this.encryptionService = encryptionService;
    }

    /** Creates the rehabilitation campaign that follows an incident resolution. */
    public synchronized void createReliefNeedForResolvedIncident(Incident incident) {
        String needId = "RELIEF-" + String.format("%03d", reliefCounter++);
        while (reliefNeedRepository.existsById(needId)) {
            needId = "RELIEF-" + String.format("%03d", reliefCounter++);
        }

        double targetFunding = Math.max(30000.0, incident.getInjuredCount() * 12000.0 + 20000.0);
        int targetPackages = Math.max(25, incident.getInjuredCount() * 10 + 15);

        String packageDesc;
        switch (incident.getDisasterType()) {
            case FIRE -> packageDesc = "Burn Injury Medication & Emergency Shelter Tarpaulins";
            case FLOOD -> packageDesc = "Water Purification Kits & Dry Food Rations";
            case ACCIDENT -> packageDesc = "Emergency Trauma Surgery & Blood Transfusion Supplies";
            case EARTHQUAKE -> packageDesc = "Rubble Clearing Helmets & Family Relief Tents";
            default -> packageDesc = "General Emergency Relief Packs";
        }

        ReliefNeed need = new ReliefNeed(
                needId,
                incident.getId(),
                incident.getLocation(),
                incident.getDisasterType(),
                "Post-disaster community rehabilitation for incident " + incident.getId() + " at " + incident.getLocation(),
                targetFunding,
                packageDesc,
                targetPackages
        );

        reliefNeedRepository.save(need);
        log.info("❤️ [POST-DISASTER RELIEF DRIVE CREATED] {}", need);
    }

    public synchronized DonationRecord donateToNeed(String needId, DonationRecord donation,
                                                    String donorPhone, String donorAddress,
                                                    String paymentChannel, boolean anonymous)
            throws InvalidIncidentException {
        ReliefNeed need = reliefNeedRepository.findById(needId)
                .orElseThrow(() -> new InvalidIncidentException("Relief campaign not found: " + needId));

        if (donation == null) {
            throw new InvalidIncidentException("Donation payload cannot be null.");
        }
        if (donation.getAmountBDT() <= 0) {
            throw new InvalidIncidentException("Donation amount must be greater than zero.");
        }
        if (donation.getDonationId() == null || donation.getDonationId().isEmpty()
                || donationRecordRepository.existsById(donation.getDonationId())) {
            donation.setDonationId("DON-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        }
        donation.setReliefNeedId(needId);

        // Sensitive donor PII is encrypted at rest (AES-256-GCM) and never exposed publicly
        donation.setDonorPhoneEnc(encryptionService.encrypt(donorPhone));
        donation.setDonorAddressEnc(encryptionService.encrypt(donorAddress));
        donation.setPaymentChannel(paymentChannel);
        donation.setAnonymous(anonymous);

        DonationRecord savedDonation = donationRecordRepository.save(donation);
        need.recordDonation(savedDonation);
        reliefNeedRepository.save(need);

        return savedDonation;
    }

    /**
     * ADMIN-ONLY donor registry: every donation with fully decrypted contact details.
     * Callers must enforce role checks before invoking.
     */
    public List<Map<String, Object>> getDonorRegistry() {
        List<Map<String, Object>> registry = new ArrayList<>();
        for (DonationRecord d : donationRecordRepository.findAll()) {
            registry.add(d.toAdminJson(
                    encryptionService.decrypt(d.getDonorPhoneEnc()),
                    encryptionService.decrypt(d.getDonorAddressEnc())
            ));
        }
        registry.sort((a, b) -> String.valueOf(b.get("formattedTimestamp"))
                .compareTo(String.valueOf(a.get("formattedTimestamp"))));
        return registry;
    }

    public List<DonationRecord> getAllDonations() {
        return donationRecordRepository.findAll();
    }

    public List<ReliefNeed> getAllReliefNeeds() {
        return reliefNeedRepository.findAll();
    }

    public ReliefNeed getReliefNeedById(String id) {
        return reliefNeedRepository.findById(id).orElse(null);
    }

    /** Public transparency list of all mission reports (community report). */
    public List<MissionReport> getPublicMissionReports() {
        return missionReportRepository.findAllByOrderByGeneratedAtDesc();
    }

    public List<MissionReport> getAllMissionReports() {
        return missionReportRepository.findAllByOrderByGeneratedAtDesc();
    }

    public List<MissionReport> getMissionReportsForIncident(String incidentId) {
        return missionReportRepository.findByIncidentId(incidentId);
    }
}

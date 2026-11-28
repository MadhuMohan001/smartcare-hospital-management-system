package com.smartcare.service;

import com.smartcare.dto.request.PatientProfileRequest;
import com.smartcare.dto.response.PatientClinicalSummaryResponse;
import com.smartcare.dto.response.PatientResponse;
import com.smartcare.entity.Patient;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;

    public PatientService(
            PatientRepository patientRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository
    ) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional
    public PatientResponse getCurrentProfile(Authentication authentication) {
        User user = currentPatient(authentication);
        return toPatientResponse(getOrCreateProfile(user));
    }

    @Transactional(readOnly = true)
    public Object getProfileById(Long patientId, Authentication authentication) {
        User user = currentUser(authentication);
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));

        if (user.getRole() == UserRole.ROLE_ADMIN || patient.getUser().getId().equals(user.getId())) {
            return toPatientResponse(patient);
        }

        if (user.getRole() == UserRole.ROLE_DOCTOR
                && appointmentRepository.existsByPatient_IdAndDoctor_User_Email(patientId, user.getEmail())) {
            return new PatientClinicalSummaryResponse(
                    patient.getId(),
                    patient.getUser().getFullName(),
                    patient.getDateOfBirth(),
                    patient.getGender()
            );
        }
        throw new AccessDeniedException("You are not allowed to view this patient.");
    }

    @Transactional
    public PatientResponse updateCurrentProfile(
            Authentication authentication,
            PatientProfileRequest request
    ) {
        Patient patient = getOrCreateProfile(currentPatient(authentication));
        update(patient, request);
        return toPatientResponse(patientRepository.save(patient));
    }

    @Transactional
    public PatientResponse updateProfileById(
            Long patientId,
            PatientProfileRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));
        update(patient, request);
        return toPatientResponse(patientRepository.save(patient));
    }

    @Transactional
    public void deactivatePatient(Long patientId, Authentication authentication) {
        requireAdmin(authentication);
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found."));
        patient.getUser().setActive(false);
    }

    private Patient getOrCreateProfile(User user) {
        return patientRepository.findByUser_Id(user.getId())
                .orElseGet(() -> patientRepository.save(new Patient(user)));
    }

    private User currentPatient(Authentication authentication) {
        User user = currentUser(authentication);
        if (user.getRole() != UserRole.ROLE_PATIENT) {
            throw new AccessDeniedException("Patient access is required.");
        }
        return user;
    }

    private User currentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private static void requireAdmin(Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new AccessDeniedException("Administrator access is required.");
        }
    }

    private static void update(Patient patient, PatientProfileRequest request) {
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender());
        patient.setAddress(request.address());
        patient.setEmergencyContact(request.emergencyContact());
    }

    private static PatientResponse toPatientResponse(Patient patient) {
        User user = patient.getUser();
        return new PatientResponse(
                patient.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                patient.getDateOfBirth(),
                patient.getGender(),
                patient.getAddress(),
                patient.getEmergencyContact()
        );
    }
}

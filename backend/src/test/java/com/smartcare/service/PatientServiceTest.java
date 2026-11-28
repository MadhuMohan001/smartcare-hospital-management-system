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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @InjectMocks
    private PatientService patientService;

    @Test
    void retrievesAndUpdatesOwnProfile() {
        User user = user(11L, "patient@example.com", UserRole.ROLE_PATIENT);
        Patient patient = patient(7L, user);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(patientRepository.findByUser_Id(user.getId())).thenReturn(Optional.of(patient));
        when(patientRepository.save(patient)).thenReturn(patient);

        PatientResponse profile = patientService.getCurrentProfile(authentication(user.getEmail()));
        assertEquals(7L, profile.id());
        assertEquals("patient@example.com", profile.email());

        PatientResponse updated = patientService.updateCurrentProfile(
                authentication(user.getEmail()),
                new PatientProfileRequest(
                        LocalDate.of(1990, 1, 1),
                        "female",
                        "10 Main Street",
                        "555-0101"
                )
        );

        assertEquals(LocalDate.of(1990, 1, 1), updated.dateOfBirth());
        assertEquals("10 Main Street", updated.address());
        verify(patientRepository).save(patient);
    }

    @Test
    void deniesOtherPatientsAndOnlyReturnsAssignedClinicalSummaryToDoctor() {
        User owner = user(11L, "owner@example.com", UserRole.ROLE_PATIENT);
        User doctor = user(22L, "doctor@example.com", UserRole.ROLE_DOCTOR);
        Patient patient = patient(7L, owner);
        when(userRepository.findByEmail(doctor.getEmail())).thenReturn(Optional.of(doctor));
        User otherUser = user(33L, "other@example.com", UserRole.ROLE_PATIENT);
        when(userRepository.findByEmail(otherUser.getEmail())).thenReturn(Optional.of(otherUser));
        when(patientRepository.findById(7L)).thenReturn(Optional.of(patient));
        when(appointmentRepository.existsByPatient_IdAndDoctor_User_Email(7L, doctor.getEmail()))
                .thenReturn(true);

        Object profile = patientService.getProfileById(7L, authentication(doctor.getEmail()));

        PatientClinicalSummaryResponse summary = assertInstanceOf(
                PatientClinicalSummaryResponse.class,
                profile
        );
        assertEquals("owner@example.com", owner.getEmail());
        assertEquals("Patient One", summary.fullName());
        assertThrows(
                AccessDeniedException.class,
                () -> patientService.getProfileById(7L, authentication("other@example.com"))
        );
    }

    @Test
    void createsMissingProfileForExistingPatientAccount() {
        User user = user(11L, "patient@example.com", UserRole.ROLE_PATIENT);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(patientRepository.findByUser_Id(user.getId())).thenReturn(Optional.empty());
        when(patientRepository.save(org.mockito.ArgumentMatchers.any(Patient.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PatientResponse response = patientService.getCurrentProfile(authentication(user.getEmail()));

        assertEquals(user.getId(), response.userId());
        verify(patientRepository).save(org.mockito.ArgumentMatchers.any(Patient.class));
    }

    @Test
    void rejectsUnknownProfileId() {
        User admin = adminUser();
        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.of(admin));
        when(patientRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> patientService.getProfileById(404L, authentication("admin@example.com"))
        );
    }

    @Test
    void patientAdministrationOperationsRequireAdminAuthority() {
        Authentication patientAuthentication = new UsernamePasswordAuthenticationToken(
                "patient@example.com",
                null,
                List.of(new SimpleGrantedAuthority(UserRole.ROLE_PATIENT.name()))
        );
        PatientProfileRequest request = new PatientProfileRequest(null, null, null, null);

        assertThrows(
                AccessDeniedException.class,
                () -> patientService.updateProfileById(7L, request, patientAuthentication)
        );
        assertThrows(
                AccessDeniedException.class,
                () -> patientService.deactivatePatient(7L, patientAuthentication)
        );
    }

    private static User user(Long id, String email, UserRole role) {
        String fullName = role == UserRole.ROLE_DOCTOR ? "Doctor One" : "Patient One";
        User user = new User(fullName, email, "encoded-password", "555-0101");
        user.setRole(role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static User adminUser() {
        User admin = user(5L, "admin@example.com", UserRole.ROLE_ADMIN);
        return admin;
    }

    private static Patient patient(Long id, User user) {
        Patient patient = new Patient(user);
        ReflectionTestUtils.setField(patient, "id", id);
        patient.setDateOfBirth(LocalDate.of(1990, 1, 1));
        patient.setGender("female");
        patient.setAddress("10 Main Street");
        patient.setEmergencyContact("555-0101");
        return patient;
    }

    private static Authentication authentication(String email) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn(email);
        return authentication;
    }

}

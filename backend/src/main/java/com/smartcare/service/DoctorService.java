package com.smartcare.service;

import com.smartcare.dto.request.DoctorCreateRequest;
import com.smartcare.dto.request.DoctorProfileUpdateRequest;
import com.smartcare.dto.request.DoctorRequest;
import com.smartcare.dto.response.DoctorResponse;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.DepartmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(
            DoctorRepository doctorRepository,
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.doctorRepository = doctorRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> getDoctors(Pageable pageable) {
        return doctorRepository.findActiveDoctors(pageable).map(DoctorService::toResponse);
    }

    @Transactional(readOnly = true)
    public DoctorResponse getDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findActiveDoctorById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        return toResponse(doctor);
    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> getDoctorsByDepartment(Long departmentId, Pageable pageable) {
        requireActiveDepartment(departmentId);
        return doctorRepository.findActiveDoctorsByDepartmentId(departmentId, pageable)
                .map(DoctorService::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> searchDoctors(String name, Long departmentId, Pageable pageable) {
        if (departmentId != null) {
            requireActiveDepartment(departmentId);
        }
        String normalizedName = name == null || name.isBlank() ? null : name.trim();
        return doctorRepository.searchActiveDoctors(normalizedName, departmentId, pageable)
                .map(DoctorService::toResponse);
    }

    @Transactional(readOnly = true)
    public DoctorResponse getCurrentDoctor(Authentication authentication) {
        User user = currentDoctorUser(authentication);
        Doctor doctor = doctorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found."));
        if (!doctor.isAvailable()) {
            throw new ResourceNotFoundException("Doctor profile not found.");
        }
        return toResponse(doctor);
    }

    @Transactional
    public DoctorResponse createDoctor(DoctorCreateRequest request, Authentication authentication) {
        requireAdmin(authentication);
        DoctorRequest profile = request.profile();
        String email = normalizeEmail(profile.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        Department department = requireActiveDepartment(profile.departmentId());
        User user = new User(
                profile.fullName().trim(),
                email,
                passwordEncoder.encode(request.initialPassword()),
                normalizeText(profile.phoneNumber())
        );
        user.setRole(UserRole.ROLE_DOCTOR);
        User savedUser = userRepository.save(user);

        Doctor doctor = new Doctor(savedUser, department);
        applyProfile(doctor, profile);
        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public DoctorResponse updateDoctor(
            Long doctorId,
            DoctorRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        Department department = requireActiveDepartment(request.departmentId());
        User user = doctor.getUser();
        String email = normalizeEmail(request.email());
        if (!email.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailIgnoreCaseAndIdNot(email, user.getId())) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPhoneNumber(normalizeText(request.phoneNumber()));
        doctor.setDepartment(department);
        applyProfile(doctor, request);
        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public DoctorResponse updateCurrentDoctor(
            DoctorProfileUpdateRequest request,
            Authentication authentication
    ) {
        User user = currentDoctorUser(authentication);
        Doctor doctor = doctorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found."));
        user.setFullName(request.fullName().trim());
        user.setPhoneNumber(normalizeText(request.phoneNumber()));
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualification(normalizeText(request.qualification()));
        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public void deactivateDoctor(Long doctorId, Authentication authentication) {
        requireAdmin(authentication);
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        doctor.setAvailable(false);
        doctor.getUser().setActive(false);
    }

    private Department requireActiveDepartment(Long id) {
        return departmentRepository.findById(id)
                .filter(Department::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
    }

    private User currentDoctorUser(Authentication authentication) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getRole() != UserRole.ROLE_DOCTOR) {
            throw new AccessDeniedException("Doctor access is required.");
        }
        return user;
    }

    private static void requireAdmin(Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new AccessDeniedException("Administrator access is required.");
        }
    }

    private static void applyProfile(Doctor doctor, DoctorRequest request) {
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualification(normalizeText(request.qualification()));
        doctor.setExperienceYears(request.experienceYears());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setAverageConsultationMinutes(request.averageConsultationMinutes());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static DoctorResponse toResponse(Doctor doctor) {
        return new DoctorResponse(
                doctor.getId(),
                doctor.getUser().getId(),
                doctor.getUser().getFullName(),
                doctor.getDepartment().getId(),
                doctor.getSpecialization(),
                doctor.getQualification(),
                doctor.getExperienceYears(),
                doctor.getConsultationFee(),
                doctor.getAverageConsultationMinutes(),
                doctor.isAvailable()
        );
    }
}

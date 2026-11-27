package com.smartcare.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestDtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void rejectsInvalidRegistrationEmail() {
        UserRegistrationRequest request =
                new UserRegistrationRequest("Taylor Patient", "not-an-email", "password", null);

        assertViolation(request, "email");
    }

    @Test
    void rejectsBlankRegistrationPassword() {
        UserRegistrationRequest request =
                new UserRegistrationRequest("Taylor Patient", "taylor@example.com", " ", null);

        assertViolation(request, "password");
    }

    @Test
    void rejectsMissingDoctorIdOnAppointmentRequest() {
        AppointmentRequest request =
                new AppointmentRequest(null, LocalDate.now(), LocalTime.of(10, 0), "Consultation");

        assertViolation(request, "doctorId");
    }

    @Test
    void rejectsNegativeConsultationFee() {
        DoctorRequest request = new DoctorRequest(
                "Taylor Doctor",
                "doctor@example.com",
                null,
                1L,
                "Cardiology",
                null,
                0,
                new BigDecimal("-0.01"),
                30
        );

        assertViolation(request, "consultationFee");
    }

    @Test
    void acceptsAppointmentForCurrentDate() {
        AppointmentRequest request =
                new AppointmentRequest(1L, LocalDate.now(), LocalTime.of(10, 0), "Consultation");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void acceptsPatientBornOnCurrentDate() {
        PatientProfileRequest request = new PatientProfileRequest(LocalDate.now(), null, null, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    private <T> void assertViolation(T request, String propertyName) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals(propertyName)));
    }
}

package com.smartcare.exception;

import com.smartcare.dto.request.UserRegistrationRequest;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ExceptionTestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void resourceNotFoundReturns404() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Department not found."))
                .andExpect(jsonPath("$.path").value("/test/not-found"));
    }

    @Test
    void duplicateResourceReturns409() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void badRequestReturns400() throws Exception {
        mockMvc.perform(get("/test/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void validationErrorsReturnFieldMessages() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "",
                                  "email": "not-an-email",
                                  "password": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.fullName").value("Full name is required."))
                .andExpect(jsonPath("$.validationErrors.email").value("Email must be valid."))
                .andExpect(jsonPath("$.validationErrors.password").value("Password is required."));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed or invalid request body."));
    }

    @Test
    void typeMismatchReturns400WithoutRejectedValue() throws Exception {
        mockMvc.perform(get("/test/type/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'id'."));
    }

    @Test
    void dataIntegrityViolationReturnsSafeConflict() throws Exception {
        mockMvc.perform(get("/test/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The request conflicts with existing data."))
                .andExpect(content().string(not(containsString("Internal constraint and SQL details."))));
    }

    @Test
    void unexpectedExceptionReturnsSafe500() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(content().string(not(containsString("Sensitive internal details."))));
    }

    @RestController
    static class ExceptionTestController {

        @GetMapping("/test/not-found")
        ResponseEntity<Void> notFound() {
            throw new ResourceNotFoundException("Department not found.");
        }

        @GetMapping("/test/duplicate")
        ResponseEntity<Void> duplicate() {
            throw new DuplicateResourceException("A resource with these details already exists.");
        }

        @GetMapping("/test/bad-request")
        ResponseEntity<Void> badRequest() {
            throw new BadRequestException("The request is invalid.");
        }

        @PostMapping("/test/validation")
        ResponseEntity<Void> validate(@Valid @RequestBody UserRegistrationRequest request) {
            return ResponseEntity.ok().build();
        }

        @GetMapping("/test/type/{id}")
        ResponseEntity<Void> typeMismatch(@PathVariable("id") Long id) {
            return ResponseEntity.ok().build();
        }

        @GetMapping("/test/integrity")
        ResponseEntity<Void> integrityViolation() {
            throw new DataIntegrityViolationException("Internal constraint and SQL details.");
        }

        @GetMapping("/test/unexpected")
        ResponseEntity<Void> unexpected() {
            throw new IllegalStateException("Sensitive internal details.");
        }
    }
}

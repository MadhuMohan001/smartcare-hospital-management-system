package com.smartcare.security;

import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.repository.DoctorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QueueWebSocketAuthorizationInterceptorTest {

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private DoctorRepository doctorRepository;

    private QueueWebSocketAuthorizationInterceptor interceptor;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        interceptor = new QueueWebSocketAuthorizationInterceptor(
                jwtTokenService,
                userDetailsService,
                doctorRepository
        );
    }

    @Test
    void authenticatesStompConnectFromBearerToken() {
        UserDetails details = userDetails("patient@example.com", "ROLE_PATIENT");
        when(jwtTokenService.extractSubject("signed-token")).thenReturn(Optional.of("patient@example.com"));
        when(userDetailsService.loadUserByUsername("patient@example.com")).thenReturn(details);
        Message<byte[]> message = frame(StompCommand.CONNECT, accessor ->
                accessor.addNativeHeader("Authorization", "Bearer signed-token"));

        Message<?> result = interceptor.preSend(message, mock(MessageChannel.class));

        assertSame(message, result);
        assertNotNull(StompHeaderAccessor.getAccessor(result, StompHeaderAccessor.class).getUser());
    }

    @Test
    void patientCanSubscribeOnlyToOwnQueueDestination() {
        var authentication = authentication("patient@example.com", "ROLE_PATIENT");
        Message<byte[]> allowed = frame(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination("/user/queue/my");
            accessor.setUser(authentication);
        });
        Message<byte[]> other = frame(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination("/user/other@example.com/queue/my");
            accessor.setUser(authentication);
        });

        interceptor.preSend(allowed, mock(MessageChannel.class));
        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(other, mock(MessageChannel.class))
        );
    }

    @Test
    void doctorCanSubscribeOnlyToAssignedQueue() {
        User doctorUser = new User("Doctor", "doctor@example.com", "hash", null);
        ReflectionTestUtils.setField(doctorUser, "id", 12L);
        Doctor doctor = new Doctor(doctorUser, new Department("Cardiology", null));
        ReflectionTestUtils.setField(doctor, "id", 44L);
        when(doctorRepository.findByUser_Email("doctor@example.com")).thenReturn(Optional.of(doctor));
        var authentication = authentication("doctor@example.com", "ROLE_DOCTOR");
        Message<byte[]> ownQueue = frame(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination("/topic/queues/44");
            accessor.setUser(authentication);
        });
        Message<byte[]> otherQueue = frame(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination("/topic/queues/45");
            accessor.setUser(authentication);
        });

        interceptor.preSend(ownQueue, mock(MessageChannel.class));
        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(otherQueue, mock(MessageChannel.class))
        );
    }

    @Test
    void adminsCanMonitorSanitizedDoctorQueuesButCannotSendClientMessages() {
        var authentication = authentication("admin@example.com", "ROLE_ADMIN");
        Message<byte[]> subscription = frame(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination("/topic/queues/44");
            accessor.setUser(authentication);
        });
        Message<byte[]> clientSend = frame(StompCommand.SEND, accessor -> {
            accessor.setDestination("/topic/queues/44");
            accessor.setUser(authentication);
        });

        interceptor.preSend(subscription, mock(MessageChannel.class));
        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(clientSend, mock(MessageChannel.class))
        );
    }

    @Test
    void rejectsMissingOrInvalidJwtOnConnect() {
        Message<byte[]> noToken = frame(StompCommand.CONNECT, accessor -> {
        });
        Message<byte[]> invalidToken = frame(StompCommand.CONNECT, accessor ->
                accessor.addNativeHeader("Authorization", "Bearer invalid"));
        when(jwtTokenService.extractSubject("invalid")).thenReturn(Optional.empty());

        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(noToken, mock(MessageChannel.class))
        );
        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(invalidToken, mock(MessageChannel.class))
        );
    }

    @Test
    void rejectsDisabledAccountsDuringConnect() {
        UserDetails disabledUser = org.springframework.security.core.userdetails.User
                .withUsername("inactive@example.com")
                .password("not-used-by-websocket")
                .authorities("ROLE_PATIENT")
                .disabled(true)
                .build();
        when(jwtTokenService.extractSubject("disabled-token")).thenReturn(Optional.of("inactive@example.com"));
        when(userDetailsService.loadUserByUsername("inactive@example.com")).thenReturn(disabledUser);
        Message<byte[]> connect = frame(StompCommand.CONNECT, accessor ->
                accessor.addNativeHeader("Authorization", "Bearer disabled-token"));

        assertThrows(
                AccessDeniedException.class,
                () -> interceptor.preSend(connect, mock(MessageChannel.class))
        );
    }

    private static Message<byte[]> frame(
            StompCommand command,
            Consumer<StompHeaderAccessor> configure
    ) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        configure.accept(accessor);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static UserDetails userDetails(String username, String role) {
        return org.springframework.security.core.userdetails.User.withUsername(username)
                .password("not-used-by-websocket")
                .authorities(role)
                .build();
    }

    private static UsernamePasswordAuthenticationToken authentication(String username, String role) {
        return new UsernamePasswordAuthenticationToken(
                username,
                null,
                List.of(new SimpleGrantedAuthority(role))
        );
    }
}

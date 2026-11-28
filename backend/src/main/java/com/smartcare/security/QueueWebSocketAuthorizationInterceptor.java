package com.smartcare.security;

import com.smartcare.repository.DoctorRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class QueueWebSocketAuthorizationInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String PATIENT_QUEUE_DESTINATION = "/user/queue/my";
    private static final Pattern DOCTOR_QUEUE_DESTINATION =
            Pattern.compile("^/topic/queues/([1-9][0-9]*)$");

    private final JwtTokenService jwtTokenService;
    private final UserDetailsService userDetailsService;
    private final DoctorRepository doctorRepository;

    public QueueWebSocketAuthorizationInterceptor(
            JwtTokenService jwtTokenService,
            UserDetailsService userDetailsService,
            DoctorRepository doctorRepository
    ) {
        this.jwtTokenService = jwtTokenService;
        this.userDetailsService = userDetailsService;
        this.doctorRepository = doctorRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            throw new MessageDeliveryException(message, "Invalid WebSocket message.");
        }
        if (accessor.getCommand() == null) {
            return message;
        }

        if (accessor.getCommand() == StompCommand.CONNECT) {
            authenticate(accessor);
        } else if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
            authorizeSubscription(accessor);
        } else if (accessor.getCommand() == StompCommand.SEND) {
            throw new AccessDeniedException("Client messages are not accepted on queue destinations.");
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String authorization = accessor.getFirstNativeHeader("Authorization");
        if (authorization == null
                || authorization.length() <= BEARER_PREFIX.length()
                || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            throw new AccessDeniedException("WebSocket authentication failed.");
        }

        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        String email = jwtTokenService.extractSubject(token)
                .orElseThrow(() -> new AccessDeniedException("WebSocket authentication failed."));
        try {
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);
            if (!userDetails.isEnabled()) {
                throw new AccessDeniedException("WebSocket authentication failed.");
            }
            accessor.setUser(new UsernamePasswordAuthenticationToken(
                    userDetails,
                    null,
                    userDetails.getAuthorities()
            ));
        } catch (UsernameNotFoundException exception) {
            throw new AccessDeniedException("WebSocket authentication failed.");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (!(principal instanceof Authentication authentication)
                || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("WebSocket authentication is required.");
        }

        String destination = accessor.getDestination();
        if (PATIENT_QUEUE_DESTINATION.equals(destination)) {
            requireAuthority(authentication, "ROLE_PATIENT");
            return;
        }

        Matcher queueMatcher = destination == null
                ? null
                : DOCTOR_QUEUE_DESTINATION.matcher(destination);
        if (queueMatcher == null || !queueMatcher.matches()) {
            throw new AccessDeniedException("You are not allowed to subscribe to this queue.");
        }

        if (hasAuthority(authentication, "ROLE_ADMIN")) {
            return;
        }
        requireAuthority(authentication, "ROLE_DOCTOR");
        Long requestedDoctorId = Long.valueOf(queueMatcher.group(1));
        boolean ownsDoctorProfile = doctorRepository.findByUser_Email(authentication.getName())
                .map(doctor -> doctor.getId().equals(requestedDoctorId))
                .orElse(false);
        if (!ownsDoctorProfile) {
            throw new AccessDeniedException("You are not allowed to subscribe to this queue.");
        }
    }

    private static void requireAuthority(Authentication authentication, String authority) {
        if (!hasAuthority(authentication, authority)) {
            throw new AccessDeniedException("You are not allowed to subscribe to this queue.");
        }
    }

    private static boolean hasAuthority(Authentication authentication, String expectedAuthority) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(expectedAuthority::equals);
    }
}

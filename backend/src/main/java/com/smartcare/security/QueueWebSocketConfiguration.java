package com.smartcare.security;

import com.smartcare.config.FrontendCorsProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class QueueWebSocketConfiguration implements WebSocketMessageBrokerConfigurer {

    private final QueueWebSocketAuthorizationInterceptor authorizationInterceptor;
    private final FrontendCorsProperties frontendCorsProperties;

    public QueueWebSocketConfiguration(
            QueueWebSocketAuthorizationInterceptor authorizationInterceptor,
            FrontendCorsProperties frontendCorsProperties
    ) {
        this.authorizationInterceptor = authorizationInterceptor;
        this.frontendCorsProperties = frontendCorsProperties;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(frontendCorsProperties.originList().toArray(String[]::new));
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authorizationInterceptor);
    }
}
